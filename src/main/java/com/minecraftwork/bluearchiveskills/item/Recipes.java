package com.minecraftwork.bluearchiveskills.item;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import org.bukkit.NamespacedKey;

import java.util.ArrayList;
import java.util.List;

/**
 * 本插件自己的配方注册表。
 *
 * <p>枪械与弹药的配方现在统一由 GunSystem 维护，这里只保留给
 * 未来"非枪械类道具"使用的空壳，避免其它代码引用不到。</p>
 */
public final class Recipes {

    private static final List<NamespacedKey> KEYS = new ArrayList<>();

    private Recipes() {
    }

    public static void register(BlueArchiveSkills plugin) {
        unregister(plugin);
        // 目前所有武器/弹药配方都在 GunSystem 里，无需在此注册。
    }

    public static void unregister(BlueArchiveSkills plugin) {
        for (NamespacedKey key : KEYS) {
            plugin.getServer().removeRecipe(key);
        }
        KEYS.clear();
    }
}
