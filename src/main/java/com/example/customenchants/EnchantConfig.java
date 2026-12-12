package com.example.customenchants;

import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumSet;
import java.util.Set;

public class EnchantConfig {
    public boolean enabled;
    public String displayName;
    public String color;
    public int maxLevel;
    public boolean inTable;
    public boolean inLoot;
    public boolean inTrades;
    public int weight;
    public int radiusPerLevel;   // ★ для магнита

    public int size = 3;
    public int depth = 2;
    public boolean breakAll = true;
    public Set<Material> breakable = EnumSet.noneOf(Material.class);
    public int maxLogs = 300;

    public static EnchantConfig load(JavaPlugin plugin, String path, String defaultName, String defaultColor) {
        EnchantConfig c = new EnchantConfig();
        c.enabled       = plugin.getConfig().getBoolean(path + ".enabled", true);
        c.displayName   = plugin.getConfig().getString(path + ".display-name", defaultName);
        c.color         = plugin.getConfig().getString(path + ".color", defaultColor);
        c.maxLevel      = Math.max(1, plugin.getConfig().getInt(path + ".max-level", 1));
        c.inTable       = plugin.getConfig().getBoolean(path + ".in-enchanting-table", true);
        c.inLoot        = plugin.getConfig().getBoolean(path + ".in-loot", true);
        c.inTrades      = plugin.getConfig().getBoolean(path + ".in-trades", true);
        c.weight        = Math.max(1, plugin.getConfig().getInt(path + ".weight", 2));
        c.radiusPerLevel= Math.max(0, plugin.getConfig().getInt(path + ".radius-per-level", 0));
        c.size          = Math.max(1, plugin.getConfig().getInt(path + ".size", 3));
        c.depth         = Math.max(1, plugin.getConfig().getInt(path + ".depth", 2));
        c.maxLogs       = Math.max(1, plugin.getConfig().getInt(path + ".max-logs", 300));

        var list = plugin.getConfig().getStringList(path + ".breakable");
        if (list.isEmpty() || (list.size() == 1 && list.get(0).equals("*"))) {
            c.breakAll = true;
        } else {
            c.breakAll = false;
            for (String s : list) {
                Material m = Material.matchMaterial(s.trim());
                if (m != null) c.breakable.add(m);
            }
        }
        return c;
    }

    public boolean canBreak(Material type) { return breakAll || breakable.contains(type); }
}