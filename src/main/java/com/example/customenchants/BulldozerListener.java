package com.example.customenchants;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public class BulldozerListener implements Listener {

    private final EnchantConfig cfg;

    public BulldozerListener(EnchantConfig cfg) { this.cfg = cfg; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!cfg.enabled) return;
        Player p = event.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;

        ItemStack tool = p.getInventory().getItemInMainHand();
        if (!isDiggingTool(tool)) return;

        Enchantment ench = EnchantKeys.get(EnchantKeys.BULLDOZER);
        if (ench == null || tool.getEnchantmentLevel(ench) <= 0) return;
        if (p.isSneaking()) return; // Shift = точечный режим

        Block center = event.getBlock();
        if (!cfg.canBreak(center.getType())) return;

        Vector dir = p.getLocation().getDirection().normalize();
        BlockFace face = dominant(dir);
        Axis a1, a2;
        switch (face) {
            case UP, DOWN -> { a1 = Axis.X; a2 = Axis.Z; }
            case EAST, WEST -> { a1 = Axis.Y; a2 = Axis.Z; }
            default -> { a1 = Axis.X; a2 = Axis.Y; }
        }

        int half = cfg.size / 2;
        int dx = face.getModX(), dy = face.getModY(), dz = face.getModZ();

        for (int depth = 0; depth < cfg.depth; depth++) {
            for (int a = -half; a <= half; a++) {
                for (int b = -half; b <= half; b++) {
                    if (depth == 0 && a == 0 && b == 0) continue;
                    int ox = a * a1.x + b * a2.x + depth * dx;
                    int oy = a * a1.y + b * a2.y + depth * dy;
                    int oz = a * a1.z + b * a2.z + depth * dz;
                    breakSafely(center.getRelative(ox, oy, oz), tool); // ★ плавит весь дроп
                }
            }
        }
    }

    private void breakSafely(Block b, ItemStack tool) {
        if (b.getType() == Material.AIR) return;
        if (b.getType().getHardness() < 0) return;
        if (!cfg.canBreak(b.getType())) return;
        AutoSmeltListener.breakAndMaybeSmelt(b, tool); // ★ вместо голого breakNaturally
    }

    private boolean isDiggingTool(ItemStack it) {
        if (it == null) return false;
        String t = it.getType().name();
        return t.endsWith("_PICKAXE") || t.endsWith("_SHOVEL");
    }

    private BlockFace dominant(Vector d) {
        double ax = Math.abs(d.getX()), ay = Math.abs(d.getY()), az = Math.abs(d.getZ());
        if (ay >= ax && ay >= az) return d.getY() > 0 ? BlockFace.UP : BlockFace.DOWN;
        if (ax >= az) return d.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        return d.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    private enum Axis {
        X(1,0,0), Y(0,1,0), Z(0,0,1);
        final int x,y,z; Axis(int x,int y,int z){this.x=x;this.y=y;this.z=z;}
    }
}