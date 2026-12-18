package com.minecraftwork.bluearchiveskills.compat;

import org.bukkit.entity.Player;

/**
 * 技能动画后端。
 *
 * <p>两套实现必须表现一致，只在"运镜能力"上有差别：</p>
 * <ul>
 *   <li>{@link VanillaBackend}：只用 Bukkit 粒子、音效、标题。</li>
 *   <li>{@code ProtocolBackend}：额外使用 ProtocolLib 做 FOV 变焦与第三人称运镜，
 *       更接近原作的演出镜头。该实现只在 ProtocolLib 真正安装时才会被加载。</li>
 * </ul>
 */
public interface AnimationBackend {

    /** 后端名称，用于日志与 /bas animation 显示。 */
    String name();

    /** 技能开始：标题、音效、运镜与变焦准备。 */
    void begin(Player player, String skillId);

    /** 每 tick 调用；{@code intensity} 为 0~1 的演出强度，用于镜头抖动/变焦插值。 */
    void frame(Player player, int tick, double intensity);

    /** 技能结束（含中断、退出、死亡）：必须幂等地还原所有客户端状态。 */
    void end(Player player);

    /**
     * 命中冲击反馈：扫射每次判定、收尾爆发时调用。
     *
     * <p>原生后端没有镜头能力，默认空实现；ProtocolLib 后端用它做
     * FOV 脉冲与镜头推拉，让每一发都有"打到身上"的重量感。</p>
     */
    default void impact(Player player, float strength) {
    }

    /** 插件卸载时调用，逐个还原在线玩家。 */
    default void shutdown() {
    }
}
