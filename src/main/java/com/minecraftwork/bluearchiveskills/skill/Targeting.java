package com.minecraftwork.bluearchiveskills.skill;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 定点施放模式（渚 / 爱丽丝）。
 *
 * <p>操作：</p>
 * <ol>
 *   <li>手持对应武器，<b>潜行 + 左键</b>进入选点模式。</li>
 *   <li>转动视角选择<b>朝向</b>（只取 X/Z，忽略 Y）。</li>
 *   <li><b>滚轮</b>调整距离（每格 1 格）。</li>
 *   <li><b>左键</b>确认并释放；<b>潜行 + 左键</b>取消。</li>
 * </ol>
 *
 * <p>预览是一条从枪口抛向落点的抛物线，落点处显示技能范围圈。</p>
 */
public final class Targeting {

    private static final Color PREVIEW = Color.fromRGB(0x9BE8FF);
    private static final Particle.DustOptions PREVIEW_DUST = new Particle.DustOptions(PREVIEW, 0.9F);

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, Pending> pending = new HashMap<>();

    public Targeting(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    public void start() {
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    public void shutdown() {
        sessions.clear();
        pending.clear();
    }

    // ------------------------------------------------------------------
    // 会话
    // ------------------------------------------------------------------

    /** 进入选点模式。mode 由配置 {@code skills.<id>.targeting-mode} 决定。 */
    public void begin(Player player, String skillId) {
        double min = plugin.getConfig().getDouble("targeting.min-distance", 4.0D);
        double max = plugin.getConfig().getDouble("targeting.max-distance", 24.0D);
        double distance = Math.max(min, Math.min(max, plugin.getConfig().getDouble("targeting.start-distance", 10.0D)));
        String mode = plugin.getConfig().getString("skills." + skillId + ".targeting-mode", "parabola");
        sessions.put(player.getUniqueId(), new Session(skillId, mode, distance, min, max));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.7F, 1.6F);
        player.sendActionBar(Component.text(
                "line".equalsIgnoreCase(mode) || "direction".equalsIgnoreCase(mode)
                        ? "Aiming: turn to aim, left-click = cast"
                        : "Aiming: scroll = distance, left-click = cast",
                NamedTextColor.AQUA));
    }

    public boolean isActive(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public String skillId(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? null : session.skillId;
    }

    public void cancel(Player player) {
        if (sessions.remove(player.getUniqueId()) != null) {
            player.sendActionBar(Component.text("Aiming cancelled", NamedTextColor.GRAY));
        }
    }

    /** 滚轮调整距离（仅抛物线模式）。 */
    public void adjust(Player player, int delta) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (!"parabola".equalsIgnoreCase(session.mode)) {
            player.sendActionBar(Component.text("Direction mode: turn to aim", NamedTextColor.AQUA));
            return;
        }
        session.distance = Math.max(session.min, Math.min(session.max, session.distance + delta));
        player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.4F, 1.4F);
        player.sendActionBar(Component.text("Distance: " + (int) session.distance, NamedTextColor.AQUA));
    }

    /** 确认选点：保存待释放目标并结束预览。 */
    public Location confirm(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) {
            return null;
        }
        Location target = targetOf(player, session);
        pending.put(player.getUniqueId(), new Pending(session.skillId, target));
        return target;
    }

    /**
     * 技能释放时取用选点结果。
     *
     * @return 本次释放锁定的目标点；没有选点时返回 null（技能使用默认逻辑）
     */
    public Location pending(Player player, String skillId) {
        Pending value = pending.remove(player.getUniqueId());
        if (value == null || !value.skillId.equalsIgnoreCase(skillId)) {
            return null;
        }
        return value.location;
    }

    // ------------------------------------------------------------------
    // 预览
    // ------------------------------------------------------------------

    private void tick() {
        if (sessions.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Session> entry : new HashMap<>(sessions).entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            Session session = entry.getValue();
            if (player == null || !player.isOnline() || player.isDead()) {
                sessions.remove(entry.getKey());
                continue;
            }
            render(player, session);
        }
    }

    private void render(Player player, Session session) {
        Location target = targetOf(player, session);
        Location muzzle = player.getEyeLocation();
        World world = muzzle.getWorld();
        if (world == null) {
            return;
        }
        Vector delta = target.clone().add(0, 0.4D, 0).toVector().subtract(muzzle.toVector());
        double distance = delta.length();
        if (distance < 0.5D) {
            return;
        }
        boolean line = !"parabola".equalsIgnoreCase(session.mode);
        double apex = line ? 0.0D : Math.min(2.5D, 0.35D + distance * 0.12D);
        int steps = line ? 40 : 22;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Location point = muzzle.clone().add(delta.clone().multiply(t));
            if (!line) {
                point.add(0.0D, Math.sin(Math.PI * t) * apex, 0.0D);
            }
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, PREVIEW_DUST);
            if (i % (line ? 8 : 5) == 0) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            }
        }
        if (line) {
            // 只在末端放一个准星，不画范围圈：爱丽丝打的是直线。
            world.spawnParticle(Particle.END_ROD, target.clone().add(0, 0.5D, 0), 3, 0.06D, 0.06D, 0.06D, 0.0D);
            for (int i = 0; i < 4; i++) {
                double angle = Math.PI / 2.0D * i;
                Location point = target.clone().add(Math.cos(angle) * 0.5D, 0.5D, Math.sin(angle) * 0.5D);
                world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, PREVIEW_DUST);
            }
            return;
        }
        // 抛物线模式：落点范围圈
        double radius = plugin.getConfig().getDouble("skills." + session.skillId + ".radius", 5.0D);
        int ring = 26;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2.0D * i / ring;
            Location point = target.clone().add(Math.cos(angle) * radius, 0.06D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, PREVIEW_DUST);
        }
        world.spawnParticle(Particle.END_ROD, target.clone().add(0, 0.5D, 0), 1, 0.05D, 0.1D, 0.05D, 0.0D);
    }

    /** 只取 X/Z：方向由视角 yaw 决定，Y 不参与。 */
    private Location targetOf(Player player, Session session) {
        double distance = "parabola".equalsIgnoreCase(session.mode)
                ? session.distance
                : plugin.getConfig().getDouble("skills." + session.skillId + ".range", 48.0D);
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double x = player.getLocation().getX() - Math.sin(yaw) * distance;
        double z = player.getLocation().getZ() + Math.cos(yaw) * distance;
        World world = player.getWorld();
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        double y = player.getLocation().getY();
        if (world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            y = world.getHighestBlockYAt(blockX, blockZ) + 1.0D;
            y = Math.max(player.getLocation().getY() - 4.0D, Math.min(player.getLocation().getY() + 4.0D, y));
        }
        return new Location(world, x, y, z);
    }

    private static final class Session {
        final String skillId;
        final String mode;
        double distance;
        final double min;
        final double max;

        Session(String skillId, String mode, double distance, double min, double max) {
            this.skillId = skillId;
            this.mode = mode;
            this.distance = distance;
            this.min = min;
            this.max = max;
        }
    }

    private static final class Pending {
        final String skillId;
        final Location location;

        Pending(String skillId, Location location) {
            this.skillId = skillId;
            this.location = location;
        }
    }
}
