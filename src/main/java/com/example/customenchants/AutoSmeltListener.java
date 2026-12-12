package com.example.customenchants;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class AutoSmeltListener implements Listener {

    private final CustomEnchants plugin;
    private static final Map<Material, ItemStack> SMELT = buildHardcoded();

    public AutoSmeltListener(CustomEnchants plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        EnchantConfig cfg = plugin.configs().get("autosmelt");
        if (cfg == null || !cfg.enabled) return;
        Player p = event.getPlayer();
        if (p == null || p.getGameMode() == GameMode.CREATIVE) return;
        ItemStack tool = p.getInventory().getItemInMainHand();
        if (tool == null || tool.getType() == Material.AIR) return;
        if (!hasAutosmelt(tool) || hasSilk(tool)) return;
        for (Item item : event.getItems()) smeltItem(item);
    }

    // Ломание плагином (бульдозер/лесоруб): плавит дроп И метит его для магнита, если в руке магнит.
    public static void breakAndMaybeSmelt(Block block, ItemStack tool) {
        if (block == null || block.getType() == Material.AIR) return;
        boolean smelt = hasAutosmelt(tool) && !hasSilk(tool);
        boolean magnet = hasMagnet(tool);
        if (!smelt && !magnet) { block.breakNaturally(tool); return; }

        Location c = block.getLocation().add(0.5, 0.5, 0.5);
        Set<UUID> before = new HashSet<>();
        for (Entity e : block.getWorld().getNearbyEntities(c, 1.5, 1.5, 1.5))
            if (e instanceof Item) before.add(e.getUniqueId());

        block.breakNaturally(tool);

        for (Entity e : block.getWorld().getNearbyEntities(c, 1.5, 1.5, 1.5)) {
            if (!(e instanceof Item it)) continue;
            if (before.contains(it.getUniqueId())) continue;
            if (magnet) it.getPersistentDataContainer().set(MagnetTask.MAGNET_LOOT, PersistentDataType.BYTE, (byte) 1);
            if (smelt) smeltItem(it);
        }
    }

    private static void smeltItem(Item item) {
        ItemStack d = item.getItemStack();
        ItemStack s = SMELT.get(d.getType());
        if (s == null) return;
        ItemStack out = s.clone();
        out.setAmount(Math.min(out.getAmount() * d.getAmount(), out.getMaxStackSize()));
        item.setItemStack(out);
    }

    private static boolean hasAutosmelt(ItemStack tool) {
        Enchantment e = EnchantKeys.get(EnchantKeys.AUTOSMELT);
        return e != null && tool.getEnchantmentLevel(e) > 0;
    }
    private static boolean hasSilk(ItemStack tool) {
        Enchantment e = EnchantKeys.get(NamespacedKey.minecraft("silk_touch"));
        return e != null && tool.getEnchantmentLevel(e) > 0;
    }
    private static boolean hasMagnet(ItemStack tool) {
        Enchantment e = EnchantKeys.get(EnchantKeys.MAGNET);
        return e != null && tool.getEnchantmentLevel(e) > 0;
    }

    private static Map<Material, ItemStack> buildHardcoded() {
        Map<Material, ItemStack> m = new HashMap<>();
        put(m, Material.COBBLESTONE, Material.STONE);
        put(m, Material.STONE, Material.SMOOTH_STONE);
        put(m, Material.COBBLED_DEEPSLATE, Material.DEEPSLATE);
        put(m, Material.BASALT, Material.SMOOTH_BASALT);
        put(m, Material.CLAY, Material.TERRACOTTA);
        put(m, Material.CLAY_BALL, Material.BRICK);
        put(m, Material.SAND, Material.GLASS);
        put(m, Material.RED_SAND, Material.GLASS);
        put(m, Material.WET_SPONGE, Material.SPONGE);
        put(m, Material.CACTUS, Material.GREEN_DYE);
        put(m, Material.KELP, Material.DRIED_KELP);
        put(m, Material.CHORUS_FRUIT, Material.POPPED_CHORUS_FRUIT);
        put(m, Material.NETHERRACK, Material.NETHER_BRICK);
        put(m, Material.IRON_ORE, Material.IRON_INGOT);
        put(m, Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT);
        put(m, Material.RAW_IRON, Material.IRON_INGOT);
        put(m, Material.GOLD_ORE, Material.GOLD_INGOT);
        put(m, Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT);
        put(m, Material.RAW_GOLD, Material.GOLD_INGOT);
        put(m, Material.NETHER_GOLD_ORE, Material.GOLD_INGOT);
        put(m, Material.COPPER_ORE, Material.COPPER_INGOT);
        put(m, Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT);
        put(m, Material.RAW_COPPER, Material.COPPER_INGOT);
        put(m, Material.NETHER_QUARTZ_ORE, Material.QUARTZ);
        put(m, Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
        put(m, Material.LAPIS_ORE, Material.LAPIS_LAZULI);
        put(m, Material.DEEPSLATE_LAPIS_ORE, Material.LAPIS_LAZULI);
        put(m, Material.DIAMOND_ORE, Material.DIAMOND);
        put(m, Material.DEEPSLATE_DIAMOND_ORE, Material.DIAMOND);
        put(m, Material.REDSTONE_ORE, Material.REDSTONE);
        put(m, Material.DEEPSLATE_REDSTONE_ORE, Material.REDSTONE);
        put(m, Material.COAL_ORE, Material.COAL);
        put(m, Material.DEEPSLATE_COAL_ORE, Material.COAL);
        put(m, Material.EMERALD_ORE, Material.EMERALD);
        put(m, Material.DEEPSLATE_EMERALD_ORE, Material.EMERALD);
        for (Material log : Tag.LOGS.getValues()) put(m, log, Material.CHARCOAL);
        return m;
    }

    private static void put(Map<Material, ItemStack> m, Material from, Material to) { m.put(from, new ItemStack(to)); }
}