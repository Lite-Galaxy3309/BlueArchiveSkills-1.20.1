package com.minecraftwork.bluearchiveskills.compat;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * 动画后端工厂。
 *
 * <p><b>本类不 import 任何 ProtocolLib 类型。</b>协议后端用反射加载，
 * 因此 ProtocolLib 缺失时不会触发 {@code NoClassDefFoundError}。
 * 反射失败（版本不匹配、API 变动）时回退到原生后端并打印一次告警。</p>
 */
public final class AnimationBridge {

    private AnimationBridge() {
    }

    public static AnimationBackend create(BlueArchiveSkills plugin) {
        String mode = plugin.getConfig().getString("animation.mode", "auto");
        mode = mode == null ? "auto" : mode.toLowerCase(Locale.ROOT);

        boolean present = Bukkit.getPluginManager().getPlugin("ProtocolLib") != null;

        if ("vanilla".equals(mode)) {
            return new VanillaBackend(plugin);
        }
        if (!present) {
            if ("protocol".equals(mode)) {
                plugin.getLogger().warning("animation.mode=protocol but ProtocolLib is not installed; using vanilla backend.");
            }
            return new VanillaBackend(plugin);
        }
        try {
            Class<?> type = Class.forName("com.minecraftwork.bluearchiveskills.compat.ProtocolBackend");
            return (AnimationBackend) type.getConstructor(BlueArchiveSkills.class).newInstance(plugin);
        } catch (Throwable failure) {
            plugin.getLogger().warning("ProtocolLib backend unavailable (" + failure + "); using vanilla backend.");
            return new VanillaBackend(plugin);
        }
    }

    /** 给 /bas animation 用：当前是否安装了 ProtocolLib。 */
    public static boolean protocolLibPresent() {
        return Bukkit.getPluginManager().getPlugin("ProtocolLib") != null;
    }

    /** 便捷方法：玩家是否在线（供后端做安全校验）。 */
    static boolean online(Player player) {
        return player != null && player.isOnline();
    }
}
