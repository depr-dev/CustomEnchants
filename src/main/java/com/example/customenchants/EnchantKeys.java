package com.example.customenchants;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.Nullable;

public final class EnchantKeys {
    public static final String NAMESPACE = "customenchants";
    public static final NamespacedKey BULLDOZER  = new NamespacedKey(NAMESPACE, "bulldozer");
    public static final NamespacedKey LUMBERJACK = new NamespacedKey(NAMESPACE, "lumberjack");
    public static final NamespacedKey MAGNET     = new NamespacedKey(NAMESPACE, "magnet");     // ★
    public static final NamespacedKey AUTOSMELT  = new NamespacedKey(NAMESPACE, "autosmelt");  // ★

    private EnchantKeys() {}

    @Nullable
    public static Enchantment get(NamespacedKey key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
    }
}