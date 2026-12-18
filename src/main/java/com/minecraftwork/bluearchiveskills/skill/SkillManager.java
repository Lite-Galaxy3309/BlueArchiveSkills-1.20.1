package com.minecraftwork.bluearchiveskills.skill;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 技能注册表、释放互斥与冷却。 */
public final class SkillManager {

    private final BlueArchiveSkills plugin;
    private final Map<String, Skill> skills = new LinkedHashMap<>();
    private final Map<UUID, Cast> active = new HashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    public SkillManager(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    public void register(Skill skill) {
        skills.put(skill.id().toLowerCase(Locale.ROOT), skill);
    }

    public Skill get(String id) {
        return id == null ? null : skills.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<Skill> all() {
        return skills.values();
    }

    public int size() {
        return skills.size();
    }

    /**
     * 释放技能。
     *
     * @return true 表示已开始时间轴；false 表示技能不存在、正在释放或冷却中
     */
    public boolean cast(Player player, String id) {
        Skill skill = get(id);
        if (skill == null) {
            player.sendActionBar(Component.text("未知技能: " + id, NamedTextColor.RED));
            return false;
        }
        UUID uuid = player.getUniqueId();
        if (active.containsKey(uuid)) {
            player.sendActionBar(Component.text("技能释放中", NamedTextColor.RED));
            return false;
        }
        String denial = skill.denyReason(player);
        if (denial != null) {
            player.sendActionBar(Component.text(denial, NamedTextColor.RED));
            return false;
        }
        long now = System.currentTimeMillis();
        Map<String, Long> perSkill = cooldowns.computeIfAbsent(uuid, key -> new HashMap<>());
        Long until = perSkill.get(skill.id());
        if (until != null && until > now) {
            long seconds = (until - now + 999L) / 1000L;
            player.sendActionBar(Component.text("冷却中: " + seconds + "s", NamedTextColor.GRAY));
            return false;
        }
        perSkill.put(skill.id(), now + skill.cooldownSeconds() * 1000L);
        Cast cast = new Cast(plugin, player, skill);
        active.put(uuid, cast);
        try {
            skill.begin(cast);
        } catch (Throwable failure) {
            plugin.getLogger().severe("Skill " + skill.id() + " begin failed: " + failure);
            failure.printStackTrace();
            cast.close();
            return false;
        }
        return true;
    }

    /** 中断玩家当前释放（退出、死亡、重载）。 */
    public void cancel(Player player) {
        if (player == null) {
            return;
        }
        Cast cast = active.get(player.getUniqueId());
        if (cast != null) {
            cast.close();
        }
    }

    /** 由 {@link Cast} 的收尾回调调用。 */
    public void finished(Player player) {
        if (player != null) {
            active.remove(player.getUniqueId());
        }
    }

    public boolean isCasting(Player player) {
        return player != null && active.containsKey(player.getUniqueId());
    }

    /** 剩余冷却秒数；0 表示可释放。 */
    public int remainingCooldown(Player player, String id) {
        Map<String, Long> perSkill = cooldowns.get(player.getUniqueId());
        if (perSkill == null) {
            return 0;
        }
        Long until = perSkill.get(id.toLowerCase(Locale.ROOT));
        if (until == null) {
            return 0;
        }
        long remaining = until - System.currentTimeMillis();
        return remaining <= 0 ? 0 : (int) ((remaining + 999L) / 1000L);
    }

    /** 插件禁用/重载：停止所有时间轴。 */
    public void shutdown() {
        for (Cast cast : new ArrayList<>(active.values())) {
            cast.close();
        }
        active.clear();
    }
}
