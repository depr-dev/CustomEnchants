package com.example.customenchants;

import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DatapackGenerator {

    private final JavaPlugin plugin;
    private final Map<String, EnchantConfig> configs;

    public DatapackGenerator(JavaPlugin plugin, Map<String, EnchantConfig> configs) {
        this.plugin = plugin;
        this.configs = configs;
    }

    public void generate(World world) {
        build(world.getWorldFolder().toPath().resolve("datapacks"), world.getName());
    }

    public void generateInto(Path datapacksDir) {
        String label = datapacksDir.getParent() != null ? datapacksDir.getParent().getFileName().toString() : "?";
        build(datapacksDir, label);
    }

    private void build(Path datapacksDir, String worldLabel) {
        try {
            Path root = datapacksDir.resolve("customenchants_pack");
            Path data = root.resolve("data");
            String ns = EnchantKeys.NAMESPACE;

            // ★ min_format=57 (1.21.4) .. max_format=108 (26.2+). Один пак на весь диапазон.
            write(root.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":61," +
                            "\"supported_formats\":{\"min_inclusive\":57,\"max_inclusive\":108}," +
                            "\"description\":\"CustomEnchants (auto-generated)\"}}");

            write(data.resolve(ns).resolve("tags").resolve("item").resolve("bulldozer_tools.json"),
                    tagJsonReq(List.of("#minecraft:pickaxes", "#minecraft:shovels")));
            write(data.resolve(ns).resolve("tags").resolve("item").resolve("autosmelt_tools.json"),
                    tagJsonReq(List.of("#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels", "#minecraft:hoes")));

            putEnchant(data, ns, "bulldozer",  "#" + ns + ":bulldozer_tools");
            putEnchant(data, ns, "lumberjack", "#minecraft:axes");
            putEnchant(data, ns, "autosmelt",  "#" + ns + ":autosmelt_tools");
            putEnchant(data, ns, "magnet",     "#minecraft:enchantable/durability");

            Path tagDir = data.resolve("minecraft").resolve("tags").resolve("enchantment");
            write(tagDir.resolve("in_enchanting_table.json"), tagJsonReq(collect("inTable")));
            write(tagDir.resolve("on_random_loot.json"),      tagJsonReq(collect("inLoot")));
            write(tagDir.resolve("non_treasure.json"),        tagJsonReq(collect("inLoot")));
            write(tagDir.resolve("tradeable.json"),           tagJsonReq(collect("inTrades")));

            plugin.getLogger().info("Датапак customenchants_pack обновлён (" + worldLabel + ")");
        } catch (IOException e) {
            plugin.getLogger().severe("Не удалось сгенерировать датапак: " + e.getMessage());
        }
    }

    private void putEnchant(Path data, String ns, String key, String supported) throws IOException {
        EnchantConfig c = configs.get(key);
        if (c == null || !c.enabled) return;
        write(data.resolve(ns).resolve("enchantment").resolve(key + ".json"), enchantJson(c, supported));
    }

    private List<String> collect(String field) {
        List<String> r = new ArrayList<>();
        String ns = EnchantKeys.NAMESPACE;
        for (var e : configs.entrySet()) {
            EnchantConfig c = e.getValue();
            if (c == null || !c.enabled) continue;
            boolean add = switch (field) {
                case "inTable"  -> c.inTable;
                case "inLoot"   -> c.inLoot;
                case "inTrades" -> c.inTrades;
                default -> false;
            };
            if (add) r.add(ns + ":" + e.getKey());
        }
        return r;
    }

    private String enchantJson(EnchantConfig c, String supportedItems) {
        return "{\n" +
                "  \"description\":{\"text\":\"" + esc(c.displayName) + "\",\"color\":\"" + esc(c.color) + "\",\"italic\":false},\n" +
                "  \"supported_items\":\"" + supportedItems + "\",\n" +
                "  \"weight\":" + c.weight + ",\n" +
                "  \"max_level\":" + c.maxLevel + ",\n" +
                "  \"min_cost\":{\"base\":15,\"per_level_above_first\":9},\n" +
                "  \"max_cost\":{\"base\":65,\"per_level_above_first\":9},\n" +
                "  \"anvil_cost\":4,\n" +
                "  \"slots\":[\"hand\"]\n" +
                "}";
    }

    private String tagJsonReq(List<String> ids) {
        StringBuilder sb = new StringBuilder("{\"values\":[");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"id\":\"").append(ids.get(i)).append("\",\"required\":false}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private String esc(String s) { return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\""); }

    private void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }
}