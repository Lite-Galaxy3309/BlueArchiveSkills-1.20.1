package com.minecraftwork.bluearchiveskills.skill.nagisa;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * 桐藤ナギサ「Time On Target」的粒子造型库。
 *
 * <p>原作画面：白金色茶会 + 身后 L118 榴弹炮齐射 + 20 发同时弹着。
 * 因此配色走象牙白 / 金 / 粉百合，爆炸部分用橙白核心 + 黑烟。</p>
 */
public final class NagisaEffects {

    private static final Color IVORY_COLOR = Color.fromRGB(0xF3E9D2);
    private static final Color GOLD_COLOR = Color.fromRGB(0xE8C66A);
    private static final Color PINK_COLOR = Color.fromRGB(0xF2A6C0);
    private static final Color BLAST_COLOR = Color.fromRGB(0xFF8A3D);
    private static final Color SOOT_COLOR = Color.fromRGB(0x2E241C);

    private static final Particle.DustOptions IVORY = new Particle.DustOptions(IVORY_COLOR, 0.9F);
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(GOLD_COLOR, 1.0F);
    private static final Particle.DustOptions PINK = new Particle.DustOptions(PINK_COLOR, 0.85F);
    private static final Particle.DustOptions BLAST = new Particle.DustOptions(BLAST_COLOR, 1.2F);
    private static final Particle.DustOptions SOOT = new Particle.DustOptions(SOOT_COLOR, 1.6F);

    private NagisaEffects() {
    }

    // ------------------------------------------------------------------
    // 茶会：地面白金色圆环 + 花瓣 + 蒸汽
    // ------------------------------------------------------------------

    /** 脚边的茶会圆环，radius 随时间放大；strength 控制亮度。 */
    public static void teaTable(Player player, double spin, double radius, double strength) {
        if (strength <= 0.01D) {
            return;
        }
        Location base = player.getLocation();
        World world = base.getWorld();
        if (world == null) {
            return;
        }
        int points = 30;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + spin;
            Location point = base.clone().add(Math.cos(angle) * radius, 0.06D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 3 == 0 ? GOLD : IVORY);
            if (i % 5 == 0) {
                world.spawnParticle(Particle.CHERRY_LEAVES, point.clone().add(0, 0.25D, 0), 0, 0, 0, 0, 0.02D);
            }
        }
        // 内圈
        for (int i = 0; i < 14; i++) {
            double angle = -Math.PI * 2.0D * i / 14 - spin * 1.3D;
            Location point = base.clone().add(Math.cos(angle) * radius * 0.55D, 0.05D, Math.sin(angle) * radius * 0.55D);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, PINK);
        }
    }

    /** 手中的茶杯：一点白金光与升腾的热气。 */
    public static void teacup(Player player) {
        Location hand = player.getLocation().add(
                player.getLocation().getDirection().multiply(0.45D)).add(0.0D, 1.05D, 0.0D);
        World world = hand.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.REDSTONE, hand, 2, 0.04D, 0.04D, 0.04D, 0.01D, IVORY);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, hand.clone().add(0, 0.15D, 0), 1, 0.02D, 0.03D, 0.02D, 0.005D);
    }

    // ------------------------------------------------------------------
    // 炮击：身后炮位、坠落弹道、弹着
    // ------------------------------------------------------------------

    /** 身后一排榴弹炮的炮口焰（纯视觉，玩家身后 3~6 格、左右各 4 格）。 */
    public static void howitzers(Player player, double spin, int tick) {
        World world = player.getWorld();
        if (world == null) {
            return;
        }
        Vector backward = player.getLocation().getDirection().setY(0).normalize().multiply(-1);
        Vector right = new Vector(-backward.getZ(), 0, backward.getX());
        Location base = player.getLocation();
        for (int i = -2; i <= 2; i++) {
            Location gun = base.clone()
                    .add(backward.clone().multiply(4.0D + Math.abs(i) * 0.4D))
                    .add(right.clone().multiply(i * 1.6D))
                    .add(0.0D, 1.0D, 0.0D);
            if (tick % 3 == 0) {
                world.spawnParticle(Particle.FLAME, gun, 2, 0.05D, 0.05D, 0.05D, 0.01D);
                world.spawnParticle(Particle.SMOKE_LARGE, gun, 1, 0.05D, 0.05D, 0.05D, 0.01D);
                world.spawnParticle(Particle.REDSTONE, gun, 1, 0.03D, 0.03D, 0.03D, 0.01D, BLAST);
            }
            if (i == 0 && tick % 6 == 0) {
                world.spawnParticle(Particle.FIREWORKS_SPARK, gun.clone().add(0, 0.3D, 0), 2, 0.1D, 0.1D, 0.1D, 0.02D);
            }
        }
    }

    /** 一发炮弹从高空落向落点：竖直的象牙白/火焰拖尾。 */
    public static void shellFall(Location impact, int tick, double height) {
        World world = impact.getWorld();
        if (world == null) {
            return;
        }
        int steps = (int) Math.round(height);
        for (int i = 0; i <= steps; i += 2) {
            Location point = impact.clone().add(0, height - i, 0)
                    .add((Math.random() - 0.5D) * 0.12D, 0, (Math.random() - 0.5D) * 0.12D);
            world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            if (i % 6 == 0) {
                world.spawnParticle(Particle.FLAME, point, 1, 0, 0, 0, 0.01D);
            }
        }
        // 下落时的气流
        world.spawnParticle(Particle.REDSTONE, impact.clone().add(0, 0.6D, 0), 4, 0.3D, 0.3D, 0.3D, 0.02D, BLAST);
    }

    /** 弹着：橙白核心 + 黑烟 + 金色碎屑 + 地面尘环。 */
    public static void impact(Location impact, double radius) {
        World world = impact.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION_LARGE, impact, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.FLASH, impact.clone().add(0, 0.6D, 0), 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.SMOKE_LARGE, impact.clone().add(0, 0.4D, 0), 6, radius * 0.35D, 0.4D, radius * 0.35D, 0.02D);
        world.spawnParticle(Particle.REDSTONE, impact.clone().add(0, 0.3D, 0), 8, radius * 0.3D, 0.3D, radius * 0.3D, 0.03D, BLAST);
        world.spawnParticle(Particle.FLAME, impact, 5, 0.3D, 0.2D, 0.3D, 0.02D);
        world.spawnParticle(Particle.FIREWORKS_SPARK, impact.clone().add(0, 0.5D, 0), 6, 0.4D, 0.3D, 0.4D, 0.04D);
        int ring = 16;
        for (int i = 0; i < ring; i++) {
            double angle = Math.PI * 2.0D * i / ring;
            Location point = impact.clone().add(Math.cos(angle) * radius, 0.05D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? SOOT : GOLD);
        }
    }

    // ------------------------------------------------------------------
    // 目标圈 / 状态提示 / 收尾
    // ------------------------------------------------------------------

    /** 地面目标圈：象牙白外环 + 金色刻度 + 粉色花瓣。 */
    public static void targetCircle(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = 36;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            Location point = center.clone().add(Math.cos(angle) * radius, 0.05D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 6 == 0 ? GOLD : IVORY);
            if (i % 9 == 0) {
                world.spawnParticle(Particle.CHERRY_LEAVES, point.clone().add(0, 0.2D, 0), 0, 0, 0, 0, 0.01D);
            }
        }
        if (tick % 4 == 0) {
            world.spawnParticle(Particle.REDSTONE, center.clone().add(0, 0.1D, 0), 3, radius * 0.2D, 0.05D, radius * 0.2D, 0.01D, PINK);
        }
    }

    /** 减防标记：目标头顶的碎裂金光。 */
    public static void armorBreak(LivingEntity target) {
        World world = target.getWorld();
        Location at = target.getLocation().add(0, target.getHeight() + 0.4D, 0);
        world.spawnParticle(Particle.ENCHANTMENT_TABLE, at, 8, 0.3D, 0.2D, 0.3D, 0.4D);
        world.spawnParticle(Particle.REDSTONE, at, 4, 0.2D, 0.1D, 0.2D, 0.02D, GOLD);
    }

    /** 收尾：余烟与飘落的花瓣。 */
    public static void coda(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.SMOKE_LARGE, center.clone().add(0, 0.4D, 0), 2, radius * 0.5D, 0.3D, radius * 0.5D, 0.01D);
        world.spawnParticle(Particle.CHERRY_LEAVES, center.clone().add(0, 1.2D + (tick % 3) * 0.15D, 0), 2,
                radius * 0.5D, 0.4D, radius * 0.5D, 0.01D);
    }

    /** 从高空压下来的金色光柱，标记炮击区域。 */
    public static void skyBeam(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int columns = 5;
        int steps = 9;
        for (int i = 0; i < columns; i++) {
            double angle = Math.PI * 2.0D * i / columns + tick * 0.04D;
            double offset = radius * (i % 2 == 0 ? 0.85D : 0.45D);
            Location top = center.clone().add(Math.cos(angle) * offset, 18.0D, Math.sin(angle) * offset);
            Location bottom = center.clone().add(Math.cos(angle) * offset, 0.2D, Math.sin(angle) * offset);
            Vector direction = bottom.toVector().subtract(top.toVector());
            for (int s = 0; s <= steps; s++) {
                Location point = top.clone().add(direction.clone().multiply((double) s / steps));
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
                if (s % 3 == 0) {
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, GOLD);
                }
            }
        }
    }

    /** 地面冲击环：向外扩散的尘环 + 金色碎屑。 */
    public static void shockRing(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = 30;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + tick * 0.05D;
            Location point = center.clone().add(Math.cos(angle) * radius, 0.08D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? GOLD : IVORY);
            if (i % 4 == 0) {
                world.spawnParticle(Particle.SMOKE_LARGE, point.clone().add(0, 0.2D, 0), 1, 0.05D, 0.05D, 0.05D, 0.01D);
            }
        }
    }

    /** 收尾齐射：最大爆炸 + 花瓣雨 + 尘幕。 */
    public static void finaleSalute(Location center, double radius) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.EXPLOSION_HUGE, center.clone().add(0, 0.5D, 0), 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION_LARGE, center.clone().add(0, 1.2D, 0), 2, radius * 0.3D, 0.4D, radius * 0.3D, 0);
        world.spawnParticle(Particle.SMOKE_LARGE, center, 20, radius * 0.6D, 1.2D, radius * 0.6D, 0.03D);
        world.spawnParticle(Particle.REDSTONE, center.clone().add(0, 0.8D, 0), 24, radius * 0.7D, 0.8D, radius * 0.7D, 0.04D, BLAST);
        world.spawnParticle(Particle.FIREWORKS_SPARK, center.clone().add(0, 1.0D, 0), 30, radius * 0.8D, 1.0D, radius * 0.8D, 0.08D);
        world.spawnParticle(Particle.CHERRY_LEAVES, center.clone().add(0, 3.0D, 0), 30, radius, 1.0D, radius, 0.02D);
        world.spawnParticle(Particle.FLAME, center, 12, radius * 0.5D, 0.3D, radius * 0.5D, 0.02D);
    }

    /** 取玩家视线前方的目标点：优先取方块命中点，否则取视线前方距离。 */
    public static Location targetPoint(Player player, double range) {
        var hit = player.getTargetBlockExact((int) range);
        if (hit != null) {
            return hit.getLocation().add(0.5D, 1.0D, 0.5D);
        }
        Vector direction = player.getLocation().getDirection();
        Location point = player.getLocation().add(direction.clone().multiply(range * 0.6D));
        int blockY = point.getWorld().getHighestBlockYAt(point.getBlockX(), point.getBlockZ());
        point.setY(Math.max(point.getY(), blockY + 1.0D));
        return point;
    }
}
