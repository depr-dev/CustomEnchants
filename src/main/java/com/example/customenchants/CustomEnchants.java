package com.example.customenchants;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.SmokingRecipe;

import java.io.BufferedReader;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CustomEnchants extends JavaPlugin implements Listener {

    private final Map<String, EnchantConfig> configs = new LinkedHashMap<>();
    private final Map<NamespacedKey, Integer> vanillaLevels = new HashMap<>();
    private final Map<Material, ItemStack> smeltMap = new HashMap<>();
    private DatapackGenerator generator;

    @Override
    public void onLoad() {
        prepareConfig();
        loadConfigs();
        generator = new DatapackGenerator(this, configs);
        Path datapacks = defaultWorldDatapacks();
        if (datapacks != null) {
            generator.generateInto(datapacks);
            getLogger().info("Датапак подготовлен заранее в " + datapacks);
        }
    }

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(new BulldozerListener(configs.get("bulldozer")), this);
        getServer().getPluginManager().registerEvents(new LumberjackListener(configs.get("lumberjack")), this);
        getServer().getPluginManager().registerEvents(new AutoSmeltListener(this), this);
        getServer().getPluginManager().registerEvents(new VanillaBookMergeListener(this), this);
        getServer().getPluginManager().registerEvents(new ReinforcedDeepslateListener(), this);
        getServer().getPluginManager().registerEvents(this, this);

        var cmd = getCommand("ce");
        if (cmd != null) { cmd.setExecutor(new CECommand(this)); cmd.setTabCompleter(new CECommand(this)); }

        getServer().getWorlds().forEach(generator::generate);
        buildSmeltMap();
        new MagnetTask(this).runTaskTimer(this, 10L, 10L);
        getLogger().info("CustomEnchants загружен (1.21.4+). Команды: /ce, /ce give, /ce book, /ce reload, /ce status");
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        getServer().getWorlds().forEach(generator::generate);
        buildSmeltMap();
        if (EnchantKeys.get(EnchantKeys.BULLDOZER) == null) {
            getLogger().warning("Свои чары НЕ в реестре после загрузки. Это НОРМАЛЬНО при первом запуске после создания пака: сделай stop->start ЕЩЁ РАЗ (папку НЕ удаляй) - и они появятся.");
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) { generator.generate(event.getWorld()); }

    public Map<String, EnchantConfig> configs() { return configs; }
    public Map<NamespacedKey, Integer> vanillaLevels() { return vanillaLevels; }
    public Map<Material, ItemStack> smeltMap() { return smeltMap; }
    public File configFile() { return new File(getDataFolder(), "config.yml"); }

    public boolean datapackEnchantFileExists(String key) {
        try {
            Path container = Bukkit.getWorldContainer().toPath();
            Path f = container.resolve(readLevelName(container))
                    .resolve("datapacks").resolve("customenchants_pack")
                    .resolve("data").resolve(EnchantKeys.NAMESPACE)
                    .resolve("enchantment").resolve(key + ".json");
            return Files.exists(f);
        } catch (Exception e) { return false; }
    }

    public boolean ourEnchantInRegistry(String key) {
        return EnchantKeys.get(new NamespacedKey(EnchantKeys.NAMESPACE, key)) != null;
    }

    public void reloadAll() {
        reloadConfig();
        loadConfigs();
        generator = new DatapackGenerator(this, configs);
        getServer().getWorlds().forEach(generator::generate);
        buildSmeltMap();
    }

    @SuppressWarnings("deprecation")
    public void buildSmeltMap() {
        smeltMap.clear();
        try {
            Iterator<Recipe> it = Bukkit.recipeIterator();
            while (it.hasNext()) {
                Recipe r = it.next();
                ItemStack result = null; Material input = null;
                if (r instanceof FurnaceRecipe fr)  { result = fr.getResult(); input = fr.getInput().getType(); }
                else if (r instanceof BlastingRecipe br) { result = br.getResult(); input = br.getInput().getType(); }
                else if (r instanceof SmokingRecipe sr)  { result = sr.getResult(); input = sr.getInput().getType(); }
                else if (r instanceof CampfireRecipe cr) { result = cr.getResult(); input = cr.getInput().getType(); }
                if (result != null && input != null && result.getType() != Material.AIR) {
                    smeltMap.putIfAbsent(input, result);
                }
            }
        } catch (Throwable t) {
            getLogger().warning("Не удалось построить карту автоплавки: " + t.getMessage());
        }
        getLogger().info("Карта автоплавки построена: " + smeltMap.size() + " рецептов");
    }

    /** ★ Палка с мерцанием через рефлексию (setEnchantmentGlintOverride есть в 1.21.4+). */
    public ItemStack createWand() {
        ItemStack wand = new ItemStack(Material.STICK);
        ItemMeta m = wand.getItemMeta();
        m.setDisplayName(ChatColor.GOLD + "Enchant Wand");
        m.setLore(List.of(ChatColor.GRAY + "Use on enchanted book"));
        m.getPersistentDataContainer().set(new NamespacedKey(this, "wand"), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);

        // Пробуем setEnchantmentGlintOverride (1.21.4+); если нет - просто без мерцания
        try {
            var method = ItemMeta.class.getMethod("setEnchantmentGlintOverride", Boolean.class);
            method.invoke(m, Boolean.TRUE);
        } catch (Exception ignored) {
            // старый билд без мерцания - не критично
        }

        wand.setItemMeta(m);
        return wand;
    }

    private void prepareConfig() {
        saveDefaultConfig();
        FileConfiguration c = getConfig();
        boolean ch = false;
        ch |= setIfAbsent(c, "enchants.bulldozer.enabled", true);
        ch |= setIfAbsent(c, "enchants.bulldozer.display-name", "Bulldozer");
        ch |= setIfAbsent(c, "enchants.bulldozer.color", "gold");
        ch |= setIfAbsent(c, "enchants.bulldozer.max-level", 1);
        ch |= setIfAbsent(c, "enchants.bulldozer.in-enchanting-table", true);
        ch |= setIfAbsent(c, "enchants.bulldozer.in-loot", true);
        ch |= setIfAbsent(c, "enchants.bulldozer.in-trades", true);
        ch |= setIfAbsent(c, "enchants.bulldozer.weight", 2);
        ch |= setIfAbsent(c, "enchants.bulldozer.size", 3);
        ch |= setIfAbsent(c, "enchants.bulldozer.depth", 2);
        ch |= setIfAbsent(c, "enchants.lumberjack.enabled", true);
        ch |= setIfAbsent(c, "enchants.lumberjack.display-name", "Lumberjack");
        ch |= setIfAbsent(c, "enchants.lumberjack.color", "green");
        ch |= setIfAbsent(c, "enchants.lumberjack.max-level", 1);
        ch |= setIfAbsent(c, "enchants.lumberjack.in-enchanting-table", true);
        ch |= setIfAbsent(c, "enchants.lumberjack.in-loot", true);
        ch |= setIfAbsent(c, "enchants.lumberjack.in-trades", true);
        ch |= setIfAbsent(c, "enchants.lumberjack.weight", 2);
        ch |= setIfAbsent(c, "enchants.lumberjack.max-logs", 300);
        ch |= setIfAbsent(c, "enchants.magnet.enabled", true);
        ch |= setIfAbsent(c, "enchants.magnet.display-name", "Magnet");
        ch |= setIfAbsent(c, "enchants.magnet.color", "aqua");
        ch |= setIfAbsent(c, "enchants.magnet.max-level", 3);
        ch |= setIfAbsent(c, "enchants.magnet.in-enchanting-table", true);
        ch |= setIfAbsent(c, "enchants.magnet.in-loot", true);
        ch |= setIfAbsent(c, "enchants.magnet.in-trades", true);
        ch |= setIfAbsent(c, "enchants.magnet.weight", 2);
        ch |= setIfAbsent(c, "enchants.magnet.radius-per-level", 4);
        ch |= setIfAbsent(c, "enchants.autosmelt.enabled", true);
        ch |= setIfAbsent(c, "enchants.autosmelt.display-name", "AutoSmelt");
        ch |= setIfAbsent(c, "enchants.autosmelt.color", "red");
        ch |= setIfAbsent(c, "enchants.autosmelt.max-level", 1);
        ch |= setIfAbsent(c, "enchants.autosmelt.in-enchanting-table", true);
        ch |= setIfAbsent(c, "enchants.autosmelt.in-loot", true);
        ch |= setIfAbsent(c, "enchants.autosmelt.in-trades", true);
        ch |= setIfAbsent(c, "enchants.autosmelt.weight", 2);
        if (ch) { saveConfig(); getLogger().info("В config.yml добавлены ключи: " + configFile().getAbsolutePath()); }
    }

    private boolean setIfAbsent(FileConfiguration c, String path, Object def) {
        if (!c.contains(path)) { c.set(path, def); return true; } return false;
    }

    private void loadConfigs() {
        configs.clear();
        configs.put("bulldozer",  EnchantConfig.load(this, "enchants.bulldozer",  "Bulldozer",  "gold"));
        configs.put("lumberjack", EnchantConfig.load(this, "enchants.lumberjack", "Lumberjack", "green"));
        configs.put("magnet",     EnchantConfig.load(this, "enchants.magnet",     "Magnet",     "aqua"));
        configs.put("autosmelt",  EnchantConfig.load(this, "enchants.autosmelt",  "AutoSmelt",  "red"));

        vanillaLevels.clear();
        var reg = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
        for (Enchantment e : reg) {
            if (e.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)) {
                vanillaLevels.put(e.getKey(), e.getMaxLevel() + 2);
            }
        }
        ConfigurationSection sec = getConfig().getConfigurationSection("vanilla-levels");
        if (sec != null) {
            for (String raw : sec.getKeys(false)) {
                int val = sec.getInt(raw, 0);
                if (val <= 0) continue;
                NamespacedKey nk = raw.contains(":") ? NamespacedKey.fromString(raw.toLowerCase())
                        : NamespacedKey.minecraft(raw.toLowerCase());
                if (nk == null || reg.get(nk) == null) { getLogger().warning("vanilla-levels: '" + raw + "' пропущен"); continue; }
                vanillaLevels.put(nk, val);
            }
        }

        getLogger().info("===== CustomEnchants (1.21.4+) =====");
        configs.forEach((k, cc) -> getLogger().info("  [" + k + "] '" + cc.displayName + "' max=" + cc.maxLevel + " enabled=" + cc.enabled));
        getLogger().info("  vanilla-levels (авто +2, всего): " + vanillaLevels.size());
        getLogger().info("====================================");
    }

    private Path defaultWorldDatapacks() {
        try {
            Path container = Bukkit.getWorldContainer().toPath();
            return container.resolve(readLevelName(container)).resolve("datapacks");
        } catch (Exception e) { getLogger().warning("Не удалось определить папку датапаков: " + e.getMessage()); return null; }
    }

    private String readLevelName(Path container) {
        Path props = container.resolve("server.properties");
        if (Files.exists(props)) {
            try (BufferedReader r = Files.newBufferedReader(props)) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("level-name=")) {
                        String v = line.substring("level-name=".length()).trim();
                        if (!v.isEmpty()) return v;
                    }
                }
            } catch (Exception ignored) {}
        }
        return "world";
    }
}