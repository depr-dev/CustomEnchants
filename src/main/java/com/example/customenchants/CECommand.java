package com.example.customenchants;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class CECommand implements CommandExecutor, TabCompleter {

    private final CustomEnchants plugin;

    public CECommand(CustomEnchants plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, @NotNull String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage(Component.text("Только для игроков", NamedTextColor.RED)); return true; }
        if (!p.hasPermission("customenchants.admin")) { p.sendMessage(Component.text("Нет прав", NamedTextColor.RED)); return true; }

        if (a.length == 0) {
            p.sendMessage(Component.text("── Кастомные зачарования ──", NamedTextColor.AQUA));
            boolean any = false;
            for (var e : plugin.configs().entrySet()) {
                if (!e.getValue().enabled) continue;
                any = true;
                TextColor col = switch (e.getKey()) {
                    case "bulldozer" -> NamedTextColor.GOLD;
                    case "lumberjack" -> NamedTextColor.GREEN;
                    case "magnet" -> NamedTextColor.AQUA;
                    case "autosmelt" -> NamedTextColor.RED;
                    default -> NamedTextColor.WHITE;
                };
                p.sendMessage(Component.text("• " + e.getValue().displayName, col)
                        .append(Component.text("  /" + e.getKey() + "  (макс. ур. " + e.getValue().maxLevel + ")", NamedTextColor.GRAY)));
            }
            if (!any) p.sendMessage(Component.text("(все кастомные выключены в конфиге)", NamedTextColor.GRAY));

            boolean fileButNoReg = false;
            for (String k : plugin.configs().keySet()) {
                if (plugin.datapackEnchantFileExists(k) && !plugin.ourEnchantInRegistry(k)) { fileButNoReg = true; break; }
            }
            if (fileButNoReg) {
                p.sendMessage(Component.text("⚠ Файлы чаров на диске ЕСТЬ, но ваниль их не подхватила в этом запуске. " +
                        "Сделай ПОЛНЫЙ рестарт сервера (stop -> start) ЕЩЁ РАЗ, папку datapacks НЕ удаляй - и чары появятся.", NamedTextColor.RED));
            }

            if (!plugin.vanillaLevels().isEmpty()) {
                p.sendMessage(Component.text("── Ванильные с повышенным лимитом ──", NamedTextColor.AQUA));
                plugin.vanillaLevels().forEach((k, v) -> p.sendMessage(
                        Component.text("• " + k.getKey(), NamedTextColor.YELLOW)
                                .append(Component.text("  макс. ур. " + v, NamedTextColor.GRAY))));
            }
            p.sendMessage(Component.text("Выдать: /ce give <чар> [ур]   Книга: /ce book <чар> [ур]   Снять: /ce give <чар> 0   Диагностика: /ce status", NamedTextColor.YELLOW));
            return true;
        }

        if (a[0].equalsIgnoreCase("status")) {
            p.sendMessage(Component.text("── Диагностика чаров ──", NamedTextColor.AQUA));
            for (String k : plugin.configs().keySet()) {
                boolean file = plugin.datapackEnchantFileExists(k);
                boolean reg = plugin.ourEnchantInRegistry(k);
                TextColor col = (file && reg) ? NamedTextColor.GREEN : NamedTextColor.RED;
                p.sendMessage(Component.text("• " + k + ": ", col)
                        .append(Component.text("файл=" + (file ? "ДА" : "НЕТ") + "  реестр=" + (reg ? "ДА" : "НЕТ"), NamedTextColor.WHITE)));
            }
            p.sendMessage(Component.text("Норма: везде файл=ДА и реестр=ДА. файл=ДА/реестр=НЕТ -> рестарт БЕЗ удаления папки.", NamedTextColor.YELLOW));
            return true;
        }

        if (a[0].equalsIgnoreCase("reload")) {
            plugin.reloadAll();
            p.sendMessage(Component.text("Конфиг перечитан, пак перезаписан на диск. Ванильные лимиты - сразу. Свои чары - нужен рестарт сервера (stop->start).", NamedTextColor.GREEN));
            return true;
        }

        if (a[0].equalsIgnoreCase("give")) {
            if (a.length < 2) { p.sendMessage(Component.text("Укажи чар: /ce give <имя> [уровень]", NamedTextColor.YELLOW)); return true; }
            Resolved r = resolve(a[1]);
            if (r == null) { p.sendMessage(Component.text("Нет такого чара: " + a[1] + "  (свой чар? смотри /ce status)", NamedTextColor.RED)); return true; }
            if (r.ourDisabled) { p.sendMessage(Component.text("Этот кастомный чар выключен в конфиге", NamedTextColor.RED)); return true; }

            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType() == Material.AIR) { p.sendMessage(Component.text("Держи предмет в руке", NamedTextColor.RED)); return true; }

            int lvl = r.max;
            if (a.length >= 3) { try { lvl = Integer.parseInt(a[2]); } catch (NumberFormatException ignored) {} }

            if (lvl <= 0) {
                if (hand.getEnchantmentLevel(r.ench) > 0) {
                    hand.removeEnchantment(r.ench);
                    p.sendMessage(Component.text("Снято: " + r.label, NamedTextColor.GRAY));
                } else {
                    p.sendMessage(Component.text("На предмете нет чара " + r.label, NamedTextColor.YELLOW));
                }
                return true;
            }

            if (r.our && !isSuitable(r.ourKey, hand)) {
                String need = switch (r.ourKey) {
                    case "bulldozer" -> "кирку или лопату";
                    case "lumberjack" -> "топор";
                    default -> "подходящий предмет";
                };
                p.sendMessage(Component.text("Этот чар можно наложить только на " + need, NamedTextColor.RED));
                return true;
            }

            lvl = Math.max(1, Math.min(r.max, lvl));
            try {
                hand.addUnsafeEnchantment(r.ench, lvl);
            } catch (Exception ex) {
                p.sendMessage(Component.text("Не удалось наложить чар: " + ex.getMessage(), NamedTextColor.RED));
                return true;
            }
            p.sendMessage(Component.text("Зачаровано: " + r.label + " " + toRoman(lvl), NamedTextColor.LIGHT_PURPLE));
            if (!r.our && !r.ench.canEnchantItem(hand)) {
                p.sendMessage(Component.text("⚠ Ванильно этот чар не рассчитан на такой предмет - наложено принудительно.", NamedTextColor.YELLOW));
            }
            return true;
        }

        if (a[0].equalsIgnoreCase("book")) {
            if (a.length < 2) { p.sendMessage(Component.text("Укажи чар: /ce book <имя> [уровень]", NamedTextColor.YELLOW)); return true; }
            Resolved r = resolve(a[1]);
            if (r == null) { p.sendMessage(Component.text("Нет такого чара: " + a[1], NamedTextColor.RED)); return true; }
            if (r.ourDisabled) { p.sendMessage(Component.text("Этот кастомный чар выключен в конфиге", NamedTextColor.RED)); return true; }

            int lvl = r.max;
            if (a.length >= 3) { try { lvl = Integer.parseInt(a[2]); } catch (NumberFormatException ignored) {} }
            if (lvl <= 0) { p.sendMessage(Component.text("Уровень книги должен быть ≥ 1", NamedTextColor.RED)); return true; }
            lvl = Math.max(1, Math.min(r.max, lvl));

            ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
            try {
                EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
                meta.addStoredEnchant(r.ench, lvl, true);
                book.setItemMeta(meta);
            } catch (Exception ex) {
                p.sendMessage(Component.text("Не удалось создать книгу: " + ex.getMessage(), NamedTextColor.RED));
                return true;
            }
            var leftover = p.getInventory().addItem(book);
            leftover.values().forEach(drop -> p.getWorld().dropItemNaturally(p.getLocation(), drop));
            p.sendMessage(Component.text("Выдана книга: " + r.label + " " + toRoman(lvl), NamedTextColor.LIGHT_PURPLE));
            return true;
        }

        p.sendMessage(Component.text("Неизвестная подкоманда. Используй /ce, /ce give, /ce book, /ce reload, /ce status", NamedTextColor.RED));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender s, @NotNull Command c, @NotNull String l, @NotNull String[] a) {
        if (a.length == 1) return List.of("give", "book", "reload", "status");
        if (a.length == 2 && (a[0].equalsIgnoreCase("give") || a[0].equalsIgnoreCase("book"))) {
            List<String> r = new ArrayList<>();
            plugin.configs().forEach((k, v) -> { if (v.enabled) r.add(k); });
            plugin.vanillaLevels().forEach((k, v) -> r.add(k.getKey()));
            return r;
        }
        if (a.length == 3 && (a[0].equalsIgnoreCase("give") || a[0].equalsIgnoreCase("book"))) {
            int max = maxFor(a[1]);
            if (max <= 0) return List.of();
            List<String> r = new ArrayList<>();
            if (a[0].equalsIgnoreCase("give")) r.add("0");
            for (int i = 1; i <= max; i++) r.add(String.valueOf(i));
            return r;
        }
        return List.of();
    }

    private Resolved resolve(String in) {
        String name = in.toLowerCase();
        NamespacedKey key;
        if (name.contains(":")) {
            key = NamespacedKey.fromString(name);
        } else if (plugin.configs().containsKey(name)) {
            key = new NamespacedKey(EnchantKeys.NAMESPACE, name);
        } else {
            key = NamespacedKey.minecraft(name);
        }
        if (key == null) return null;
        Enchantment ench = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
        if (ench == null) return null;

        Resolved r = new Resolved();
        r.ench = ench;
        r.key = key;
        boolean isOur = key.getNamespace().equals(EnchantKeys.NAMESPACE) && plugin.configs().containsKey(key.getKey());
        r.our = isOur;
        if (isOur) {
            EnchantConfig cc = plugin.configs().get(key.getKey());
            r.ourDisabled = !cc.enabled;
            r.max = cc.maxLevel;
            r.label = cc.displayName;
            r.ourKey = key.getKey();
        } else {
            r.max = plugin.vanillaLevels().getOrDefault(key, ench.getMaxLevel());
            r.label = key.getKey();
        }
        return r;
    }

    private int maxFor(String in) {
        Resolved r = resolve(in);
        return r == null ? 0 : r.max;
    }

    private boolean isSuitable(String ourKey, ItemStack item) {
        String t = item.getType().name();
        if (ourKey.equals("bulldozer")) return t.endsWith("_PICKAXE") || t.endsWith("_SHOVEL");
        if (ourKey.equals("lumberjack")) return t.endsWith("_AXE");
        return true;
    }

    private String toRoman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            case 6 -> "VI"; case 7 -> "VII"; case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> String.valueOf(n);
        };
    }

    private static class Resolved {
        Enchantment ench;
        NamespacedKey key;
        boolean our;
        boolean ourDisabled;
        int max;
        String label;
        String ourKey;
    }
}