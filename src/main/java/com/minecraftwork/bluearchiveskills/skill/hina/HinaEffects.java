package com.minecraftwork.bluearchiveskills.skill.hina;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 日奈必杀技「終幕：イシュ・ボシェテ」的粒子造型库。
 *
 * <p>配色按原作设定走紫罗兰，而不是红色：</p>
 * <ul>
 *   <li>外环高光 {@code #C77DFF}</li>
 *   <li>主体紫 {@code #8A2BE2}</li>
 *   <li>顶部锯齿环的紫黑 {@code #2A0A3A}</li>
 *   <li>枪口白热 {@code #F3E8FF}</li>
 * </ul>
 *
 * <p>所有形状都在"玩家局部坐标系"里生成：+Z 为玩家朝向，+X 为右手侧，
 * 再按玩家 yaw 旋转到世界坐标，因此转头时整个演出跟着转。</p>
 */
public final class HinaEffects {

    private static final Color CORE_COLOR = Color.fromRGB(0x8A2BE2);
    private static final Color BRIGHT_COLOR = Color.fromRGB(0xC77DFF);
    private static final Color DARK_COLOR = Color.fromRGB(0x2A0A3A);
    private static final Color MUZZLE_COLOR = Color.fromRGB(0xF3E8FF);

    private static final Particle.DustOptions CORE = new Particle.DustOptions(CORE_COLOR, 1.05F);
    private static final Particle.DustOptions BRIGHT = new Particle.DustOptions(BRIGHT_COLOR, 0.8F);
    private static final Particle.DustOptions DARK = new Particle.DustOptions(DARK_COLOR, 1.6F);
    private static final Particle.DustOptions MUZZLE = new Particle.DustOptions(MUZZLE_COLOR, 0.6F);

    private HinaEffects() {
    }

    // ------------------------------------------------------------------
    // 三环光环（紫黑锯齿环 + 黑环 + 发光紫环）
    // ------------------------------------------------------------------

    /**
     * 头顶三环光环：外环上下相交旋转、内环反向旋转，两侧各有一根尖刺，
     * 中心向下的紫色锥体用少量粒子示意。
     *
     * @param spin  累计旋转角（弧度），由调用方按时间轴推进
     * @param strength 0~1，控制半径与亮度
     */
    public static void halo(Player player, double spin, double strength) {
        if (strength <= 0.01D) {
            return;
        }
        Location base = player.getEyeLocation().add(0.0D, 0.46D, 0.0D);
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double tilt = Math.toRadians(-16.0D);
        double scale = 0.72D + 0.28D * strength;

        ring(base, yaw, tilt, 0.74D * scale, spin, 30, BRIGHT, 0);
        ring(base, yaw, tilt, 0.62D * scale, -spin * 0.7D, 24, DARK, 1);
        ring(base, yaw, tilt, 0.52D * scale, spin * 1.4D, 20, CORE, 2);

        // 3 点 / 9 点方向的两根尖刺
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 4; i++) {
                double r = 0.74D * scale + i * 0.055D;
                double x = side * r;
                double z = 0.0D;
                Location point = base.clone().add(
                        x * Math.cos(yaw) - z * Math.sin(yaw),
                        -z * Math.sin(tilt),
                        x * Math.sin(yaw) + z * Math.cos(yaw));
                point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, BRIGHT);
            }
        }

        // 中心向下的紫色锥体
        for (int i = 0; i < 3; i++) {
            Location point = base.clone().add(0.0D, -0.08D - i * 0.07D, 0.0D);
            point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0.02D, 0, 0.02D, 0, DARK);
        }
        if (((int) (spin * 10)) % 3 == 0) {
            base.getWorld().spawnParticle(Particle.END_ROD, base, 1, 0.2D, 0.04D, 0.2D, 0.0D);
        }
    }

    private static void ring(Location base, double yaw, double tilt, double radius, double spin,
                             int points, Particle.DustOptions dust, int layer) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + spin;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            // 锯齿：最外层每隔一个点抬高一点，模拟原作上缘的齿状结构
            double saw = layer == 0 && (i % 2 == 0) ? 0.035D : 0.0D;
            double y = -z * Math.sin(tilt) + saw;
            double zz = z * Math.cos(tilt);
            Location point = base.clone().add(
                    x * Math.cos(yaw) - zz * Math.sin(yaw),
                    y,
                    x * Math.sin(yaw) + zz * Math.cos(yaw));
            point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, dust);
        }
    }

    // ------------------------------------------------------------------
    // 翼：贴地张开的骨翼，翼爪插进地面
    // ------------------------------------------------------------------

    /**
     * 身后的蝠翼：从肩后向下张开，翼尖插到地面附近（原作站桩开火时翼爪固定身体）。
     *
     * @param open 0~1，0 = 收拢，1 = 完全展开
     */
    public static void wings(Player player, double spin, double open) {
        if (open <= 0.01D) {
            return;
        }
        Location base = player.getLocation();
        double yaw = Math.toRadians(player.getLocation().getYaw());
        int segments = 14;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i <= segments; i++) {
                double t = (double) i / segments;
                // 肩后向外、向下，翼尖落到地面
                double spread = 0.25D + t * (1.55D * open + 0.2D);
                double height = 1.55D - t * (1.45D * open) + Math.sin(t * Math.PI) * 0.25D;
                double back = -(0.25D + t * 0.75D);
                double sway = Math.sin(spin + i * 0.45D) * 0.05D;
                double localX = side * spread;
                double localZ = back + sway;
                Location point = base.clone().add(
                        localX * Math.cos(yaw) - localZ * Math.sin(yaw),
                        height,
                        localX * Math.sin(yaw) + localZ * Math.cos(yaw));
                Particle.DustOptions dust = t > 0.88D ? BRIGHT : (i % 3 == 0 ? CORE : DARK);
                point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, dust);
                if (i == segments && t > 0.5D) {
                    // 翼爪：贴近地面的一小簇火花
                    Location claw = base.clone().add(
                            localX * Math.cos(yaw) - localZ * Math.sin(yaw),
                            0.08D,
                            localX * Math.sin(yaw) + localZ * Math.cos(yaw));
                    claw.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, claw, 2, 0.05D, 0.05D, 0.05D, 0.01D);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 身体周围 / 脚下
    // ------------------------------------------------------------------

    public static void aura(Player player, double spin, double strength) {
        if (strength <= 0.01D) {
            return;
        }
        Location base = player.getLocation();
        int points = 18;
        for (int i = 0; i < points; i++) {
            double progress = (double) i / points;
            double angle = progress * Math.PI * 4.0D + spin * 1.6D;
            double radius = 0.55D + 0.16D * Math.sin(spin * 2.0D + i);
            double height = progress * (2.0D * strength);
            Location point = base.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
            point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, DARK);
        }
    }

    /** 脚下扩散的紫色尘环（翼爪固定身体时扬起的地面反馈）。 */
    public static void footRing(Player player, double radius) {
        Location base = player.getLocation();
        World world = base.getWorld();
        if (world == null) {
            return;
        }
        int points = 22;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            Location point = base.clone().add(Math.cos(angle) * radius, 0.06D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? CORE : BRIGHT);
        }
        world.spawnParticle(Particle.SMOKE_LARGE, base.clone().add(0, 0.1D, 0), 2, radius * 0.5D, 0.05D, radius * 0.5D, 0.01D);
    }

    /** 抬枪蓄能：向枪口汇聚的粒子。 */
    public static void converge(Player player) {
        Location muzzle = muzzle(player);
        Vector direction = player.getLocation().getDirection();
        for (int i = 0; i < 6; i++) {
            double back = 0.6D + Math.random() * 0.9D;
            Location point = muzzle.clone().subtract(direction.clone().multiply(back))
                    .add((Math.random() - 0.5D) * 0.4D, (Math.random() - 0.5D) * 0.4D, (Math.random() - 0.5D) * 0.4D);
            point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, BRIGHT);
        }
        muzzle.getWorld().spawnParticle(Particle.END_ROD, muzzle, 1, 0.02D, 0.02D, 0.02D, 0.0D);
    }

    // ------------------------------------------------------------------
    // 弹道 / 命中 / 收尾
    // ------------------------------------------------------------------

    /**
     * 一次命中判定的紫色弹幕：从枪口沿 {@code direction} 呈细长扇形喷出多条射线。
     *
     * @param yield 单次判定的射线数量
     */
    public static void volley(Player player, Vector direction, double length, double spreadDegrees, int rays) {
        Location muzzle = muzzle(player);
        World world = muzzle.getWorld();
        if (world == null) {
            return;
        }
        double baseYaw = Math.atan2(-direction.getX(), direction.getZ());
        for (int ray = 0; ray < rays; ray++) {
            double offset = Math.toRadians((Math.random() * 2.0D - 1.0D) * spreadDegrees * 0.35D);
            double angle = baseYaw + offset;
            double dx = -Math.sin(angle);
            double dz = Math.cos(angle);
            int steps = (int) Math.round(length / 1.45D);
            for (int step = 1; step <= steps; step++) {
                double distance = step * 1.45D;
                Location point = muzzle.clone().add(dx * distance, -0.02D * distance, dz * distance);
                world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, step % 3 == 0 ? BRIGHT : CORE);
                if (step % 5 == 0) {
                    world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
                }
            }
        }
        world.spawnParticle(Particle.FLAME, muzzle, 2, 0.05D, 0.05D, 0.05D, 0.01D);
        world.spawnParticle(Particle.REDSTONE, muzzle, 3, 0.06D, 0.06D, 0.06D, 0.02D, MUZZLE);
    }

    /** 落点冲击：紫色圆环 + 烟尘 + 火花 + 火环。 */
    public static void impact(Location impact, double radius, int tick) {
        World world = impact.getWorld();
        if (world == null) {
            return;
        }
        int points = 14;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + tick * 0.2D;
            Location point = impact.clone().add(Math.cos(angle) * radius, 0.05D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? CORE : BRIGHT);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.FLAME, point.clone().add(0, 0.1D, 0), 1, 0, 0, 0, 0.01D);
            }
        }
        world.spawnParticle(Particle.SMOKE_LARGE, impact.clone().add(0, 0.2D, 0), 2, radius * 0.3D, 0.15D, radius * 0.3D, 0.01D);
        world.spawnParticle(Particle.ELECTRIC_SPARK, impact.clone().add(0, 0.3D, 0), 3, 0.2D, 0.2D, 0.2D, 0.04D);
        if (radius >= 1.4D) {
            world.spawnParticle(Particle.EXPLOSION_LARGE, impact.clone().add(0, 0.4D, 0), 1, 0, 0, 0, 0);
        }
    }

    /** 地面冲击波：双层扩散圆环 + 扬尘，用于蓄力与每波命中。 */
    public static void groundShockwave(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = 26;
        for (int layer = 0; layer < 2; layer++) {
            double r = radius * (0.72D + 0.28D * layer);
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2.0D * i / points + tick * 0.09D + layer * 0.12D;
                Location point = center.clone().add(Math.cos(angle) * r, 0.06D + layer * 0.14D, Math.sin(angle) * r);
                world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, layer == 0 ? DARK : BRIGHT);
                if (i % 3 == 0) {
                    world.spawnParticle(Particle.FLAME, point, 1, 0, 0, 0, 0.01D);
                }
            }
        }
        world.spawnParticle(Particle.SMOKE_LARGE, center.clone().add(0, 0.12D, 0), 3, radius * 0.45D, 0.05D, radius * 0.45D, 0.01D);
    }

    /** 垂直光柱：收尾阶段从地面升起的光幕。 */
    public static void pillar(Location center, double height, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int rings = (int) Math.max(4.0D, height * 2.0D);
        for (int i = 0; i < rings; i++) {
            double y = i * 0.5D;
            double r = 0.9D * (1.0D - (double) i / rings) + 0.18D;
            int points = 10;
            for (int k = 0; k < points; k++) {
                double angle = Math.PI * 2.0D * k / points + tick * 0.18D;
                Location point = center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
                if (k % 2 == 0) {
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, BRIGHT);
                }
            }
        }
    }

    /** 纯视觉闪电：不点火、不造成伤害。 */
    public static void lightningAt(Location location) {
        World world = location.getWorld();
        if (world != null) {
            world.strikeLightningEffect(location);
        }
    }

    /** 收尾齐射的爆发：向外膨胀的球壳 + 地面双环 + 烟柱。 */
    public static void burst(Location center, double radius, double progress) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = 72;
        double shell = radius * Math.max(0.15D, progress);
        for (int i = 0; i < points; i++) {
            double y = 1.0D - 2.0D * i / points;
            double r = Math.sqrt(Math.max(0.0D, 1.0D - y * y));
            double phi = i * 2.399963D;
            Location point = center.clone().add(Math.cos(phi) * r * shell, y * shell * 0.7D, Math.sin(phi) * r * shell);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 3 == 0 ? BRIGHT : CORE);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.FLAME, point, 1, 0, 0, 0, 0);
            }
            if (i % 6 == 0) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            }
        }
        // 地面冲击环（两层，随进度扩散）
        Location ground = center.clone();
        ground.setY(center.getWorld().getHighestBlockYAt(center.getBlockX(), center.getBlockZ()) + 1.0D);
        for (int layer = 0; layer < 2; layer++) {
            double ringRadius = shell * (0.8D + 0.35D * layer) + 0.4D;
            int ringPoints = 34;
            for (int i = 0; i < ringPoints; i++) {
                double angle = Math.PI * 2.0D * i / ringPoints;
                Location point = ground.clone().add(Math.cos(angle) * ringRadius, 0.05D, Math.sin(angle) * ringRadius);
                world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, layer == 0 ? DARK : BRIGHT);
                if (i % 3 == 0) {
                    world.spawnParticle(Particle.FLAME, point, 1, 0, 0, 0, 0.01D);
                }
            }
        }
        world.spawnParticle(Particle.EXPLOSION_LARGE, center, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION_HUGE, ground.clone().add(0, 0.5D, 0), 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.SMOKE_LARGE, ground, 10, radius * 0.4D, 0.6D, radius * 0.4D, 0.02D);
    }

    /** 枪口焰。 */
    public static void muzzleFlash(Player player) {
        Location muzzle = muzzle(player);
        World world = muzzle.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.FLAME, muzzle, 2, 0.04D, 0.04D, 0.04D, 0.005D);
        world.spawnParticle(Particle.REDSTONE, muzzle, 3, 0.05D, 0.05D, 0.05D, 0.02D, MUZZLE);
    }

    /** 枪口位置（沿视线前移并略向下，贴近持枪姿势）。 */
    public static Location muzzle(Player player) {
        return player.getEyeLocation()
                .add(player.getLocation().getDirection().multiply(0.85D))
                .add(0.0D, -0.22D, 0.0D);
    }

    /**
     * 在玩家前方扇形范围内随机取一个地面落点。
     *
     * <p>目标区块未加载时退化为玩家脚下同一高度，避免为了特效强制加载区块。</p>
     */
    public static Location fanPoint(Player player, double length, double halfAngleDegrees) {
        World world = player.getWorld();
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double spread = Math.toRadians(halfAngleDegrees) * (Math.random() * 2.0D - 1.0D);
        double angle = yaw + spread;
        double distance = 4.0D + Math.random() * Math.max(1.0D, length - 4.0D);
        double x = player.getLocation().getX() - Math.sin(angle) * distance;
        double z = player.getLocation().getZ() + Math.cos(angle) * distance;
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        double y = player.getLocation().getY() - 1.0D;
        if (world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            y = world.getHighestBlockYAt(blockX, blockZ) + 1.0D;
            y = Math.max(player.getLocation().getY() - 3.0D, Math.min(player.getLocation().getY() + 4.0D, y));
        }
        return new Location(world, x, y, z);
    }
}
