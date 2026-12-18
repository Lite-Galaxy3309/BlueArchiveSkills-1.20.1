package com.minecraftwork.bluearchiveskills.skill;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/** 一次技能释放的时间轴载体：每 tick 调用 {@link Skill#tick}。 */
public final class Cast implements Runnable {

    private final BlueArchiveSkills plugin;
    private final Player player;
    private final Skill skill;
    private final BukkitTask task;
    private int tick;
    private boolean closed;

    Cast(BlueArchiveSkills plugin, Player player, Skill skill) {
        this.plugin = plugin;
        this.player = player;
        this.skill = skill;
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this, 0L, 1L);
    }

    @Override
    public void run() {
        if (closed) {
            return;
        }
        if (!player.isOnline() || player.isDead()) {
            close();
            return;
        }
        boolean more;
        try {
            more = skill.tick(this, tick++);
        } catch (Throwable failure) {
            plugin.getLogger().severe("Skill " + skill.id() + " failed at tick " + tick + ": " + failure);
            failure.printStackTrace();
            more = false;
        }
        if (!more) {
            close();
        }
    }

    /** 中断或结束；幂等。 */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        task.cancel();
        try {
            skill.finished(this);
        } catch (Throwable failure) {
            plugin.getLogger().warning("Skill " + skill.id() + " cleanup failed: " + failure);
        }
    }

    public Player player() {
        return player;
    }

    public Skill skill() {
        return skill;
    }

    public int tick() {
        return tick;
    }

    public boolean isClosed() {
        return closed;
    }
}
