package com.minecraftwork.bluearchiveskills.skill;

import org.bukkit.entity.Player;

/**
 * 一个可释放的必杀技。
 *
 * <p>生命周期：{@link #begin} → 每 tick {@link #tick} → {@link #finished}。
 * {@code tick} 返回 {@code false} 表示时间轴结束，框架会自动收尾。</p>
 */
public interface Skill {

    /** 技能 ID（小写），对应 /bas cast 的参数与配置节点。 */
    String id();

    /** 展示名称。 */
    String displayName();

    /**
     * 该技能对应的武器/GunSystem 条目 ID。
     *
     * <p>默认等于 {@link #id()}：技能、武器、弹药都按角色名统一命名
     * （例如日奈的 {@code hina}、{@code hina_bullet}），后续加人不需要再改桥接层。</p>
     */
    default String weaponId() {
        return id();
    }

    /** 冷却秒数。 */
    int cooldownSeconds();

    /** 释放开始：读配置、放标题、准备后端。 */
    void begin(Cast cast);

    /** 每 tick 推进时间轴；返回 false 结束。 */
    boolean tick(Cast cast, int tick);

    /** 收尾：无论正常结束还是被中断都会调用，必须幂等。 */
    void finished(Cast cast);

    /**
     * 释放前置检查。
     *
     * @return null 表示可以释放；否则返回给玩家看的拒绝原因（ActionBar）
     */
    default String denyReason(Player player) {
        return null;
    }

    /** 便捷访问：当前释放者。 */
    default Player player(Cast cast) {
        return cast.player();
    }
}
