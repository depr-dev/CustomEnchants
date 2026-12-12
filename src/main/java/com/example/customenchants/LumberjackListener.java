package com.example.customenchants;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Set;

public class LumberjackListener implements Listener {

    private final EnchantConfig cfg;

    public LumberjackListener(EnchantConfig cfg) { this.cfg = cfg; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!cfg.enabled) return;
        Player p = event.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;

        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!isAxe(tool)) return;

        Enchantment ench = EnchantKeys.get(EnchantKeys.LUMBERJACK);
        if (ench == null || tool.getEnchantmentLevel(ench) <= 0) return;
        if (p.isSneaking()) return; // Shift = точечный режим

        Block origin = event.getBlock();
        Material logType = origin.getType();
        if (!Tag.LOGS.isTagged(logType)) return;

        Set<Block> seen = new HashSet<>();
        Queue<Block> q = new LinkedList<>();
        q.add(origin); seen.add(origin);

        while (!q.isEmpty() && seen.size() < cfg.maxLogs) {
            Block cur = q.poll();
            for (int x = -1; x <= 1; x++)
                for (int y = -1; y <= 1; y++)
                    for (int z = -1; z <= 1; z++) {
                        if (x == 0 && y == 0 && z == 0) continue;
                        Block n = cur.getRelative(x, y, z);
                        if (seen.contains(n) || n.getType() != logType) continue;
                        seen.add(n); q.add(n);
                    }
        }

        for (Block b : seen) {
            if (!b.equals(origin)) AutoSmeltListener.breakAndMaybeSmelt(b, tool); // ★ плавит брёвна
        }
    }

    private boolean isAxe(ItemStack it) {
        return it != null && it.getType().name().endsWith("_AXE");
    }
}