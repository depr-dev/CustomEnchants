package com.example.customenchants;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class VanillaBookMergeListener implements Listener {

    private final CustomEnchants plugin;

    public VanillaBookMergeListener(CustomEnchants plugin) { this.plugin = plugin; }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareAnvilEvent event) {
        Map<NamespacedKey, Integer> caps = plugin.vanillaLevels();
        if (caps.isEmpty()) return;

        AnvilInventory inv = (AnvilInventory) event.getInventory();
        ItemStack left = inv.getItem(0);
        ItemStack right = inv.getItem(1);

        boolean lBook = isEnchantedBook(left);
        boolean rBook = isEnchantedBook(right);
        boolean bookBook = lBook && rBook;
        boolean itemBook = !lBook && rBook && left != null && left.getType() != Material.AIR;
        if (!bookBook && !itemBook) return;

        Map<Enchantment, Integer> L = lBook ? stored(left) : direct(left);
        Map<Enchantment, Integer> R = stored(right);

        boolean touchesCap = false;
        for (Enchantment e : R.keySet()) if (caps.containsKey(e.getKey())) { touchesCap = true; break; }
        if (!touchesCap) return;

        Map<Enchantment, Integer> merged = new LinkedHashMap<>(L);
        for (var e : R.entrySet()) {
            Enchantment ench = e.getKey();
            int j = e.getValue();

            boolean conflict = false;
            for (Enchantment m : merged.keySet()) {
                if (m.equals(ench)) continue;
                if (ench.conflictsWith(m)) { conflict = true; break; }
            }
            if (conflict) continue;

            // ★ При ковке на ПРЕДМЕТ переносим только применимые чары (лесоруб на кирку больше не пролезет).
            if (itemBook && !ench.canEnchantItem(left)) continue;

            Integer i = merged.get(ench);
            int cap = caps.getOrDefault(ench.getKey(), ench.getMaxLevel());
            int lvl;
            if (i == null) {
                lvl = j;
            } else {
                lvl = i + j; // совпадающие = сумма (3+3=6), обрезка по потолку
            }
            lvl = Math.min(lvl, cap);
            merged.put(ench, lvl);
        }

        ItemStack result;
        if (bookBook) {
            result = new ItemStack(Material.ENCHANTED_BOOK);
            EnchantmentStorageMeta meta = (EnchantmentStorageMeta) result.getItemMeta();
            for (var e : merged.entrySet()) meta.addStoredEnchant(e.getKey(), e.getValue(), true);
            result.setItemMeta(meta);
        } else {
            result = left.clone();
            for (var e : merged.entrySet()) result.addUnsafeEnchantment(e.getKey(), e.getValue());
        }
        event.setResult(result);
    }

    private boolean isEnchantedBook(ItemStack it) { return it != null && it.getType() == Material.ENCHANTED_BOOK; }

    private Map<Enchantment, Integer> stored(ItemStack book) {
        if (book.getItemMeta() instanceof EnchantmentStorageMeta m) return new HashMap<>(m.getStoredEnchants());
        return new HashMap<>();
    }

    private Map<Enchantment, Integer> direct(ItemStack item) { return new HashMap<>(item.getEnchantments()); }
}