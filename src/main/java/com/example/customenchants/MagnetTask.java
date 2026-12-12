package com.example.customenchants;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

public class MagnetTask extends BukkitRunnable implements Listener {

    // общая метка "этот дроп выбит игроком при ломании блока" - её читает и AutoSmeltListener
    public static final NamespacedKey MAGNET_LOOT = new NamespacedKey(EnchantKeys.NAMESPACE, "magnet_loot");

    private final CustomEnchants plugin;
    private final NamespacedKey dropKey = new NamespacedKey(EnchantKeys.NAMESPACE, "player_dropped"); // Q
    private final NamespacedKey skipKey = new NamespacedKey(EnchantKeys.NAMESPACE, "magnet_skip");     // не влезло

    public MagnetTask(CustomEnchants plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onPlayerDrop(PlayerDropItemEvent event) {
        event.getItemDrop().getPersistentDataContainer().set(dropKey, PersistentDataType.BYTE, (byte) 1);
    }

    // Игрок сам сломал блок (не лист-распад, не взрыв) и в руке магнит -> метим его дроп.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockDrop(BlockDropItemEvent event) {
        Player p = event.getPlayer();
        if (p == null) return; // лист рассыпался сам / взрыв -> player null -> НЕ метим
        Enchantment ench = EnchantKeys.get(EnchantKeys.MAGNET);
        if (ench == null || p.getInventory().getItemInMainHand().getEnchantmentLevel(ench) <= 0) return;
        for (Item it : event.getItems()) {
            it.getPersistentDataContainer().set(MAGNET_LOOT, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @Override
    public void run() {
        EnchantConfig cfg = plugin.configs().get("magnet");
        if (cfg == null || !cfg.enabled) return;
        Enchantment ench = EnchantKeys.get(EnchantKeys.MAGNET);
        if (ench == null) return;

        for (Player p : plugin.getServer().getOnlinePlayers()) {
            int level = p.getInventory().getItemInMainHand().getEnchantmentLevel(ench); // только главная рука
            if (level <= 0) continue;

            int radius = Math.max(1, level * Math.max(1, cfg.radiusPerLevel));
            Location loc = p.getLocation();
            Location target = loc.clone().add(0, 1, 0);
            double r2 = (double) radius * radius;

            for (Entity e : p.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
                if (e instanceof Item it) {
                    PersistentDataContainer pdc = it.getPersistentDataContainer();
                    if (pdc.has(dropKey, PersistentDataType.BYTE)) continue;      // выброшено Q
                    if (pdc.has(skipKey, PersistentDataType.BYTE)) continue;      // мусор, что не влез
                    if (!pdc.has(MAGNET_LOOT, PersistentDataType.BYTE)) continue; // ★ не твоё ломание -> мимо
                    if (e.getLocation().distanceSquared(loc) > r2) continue;
                    if (!canPickup(p, it.getItemStack())) { pdc.set(skipKey, PersistentDataType.BYTE, (byte) 1); continue; }
                    e.teleport(target);
                } else if (e instanceof ExperienceOrb) {
                    if (e.getLocation().distanceSquared(loc) > r2) continue;
                    e.teleport(target); // опыт - как раньше, по руке
                }
            }
        }
    }

    private boolean canPickup(Player p, ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return false;
        int need = item.getAmount();
        for (ItemStack slot : p.getInventory().getStorageContents()) {
            if (slot == null || slot.getType() == Material.AIR) return true;
            if (slot.isSimilar(item) && slot.getAmount() + need <= slot.getMaxStackSize()) return true;
        }
        return false;
    }
}