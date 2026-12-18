package com.minecraftwork.bluearchiveskills.skill.mika;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** 未花「Kyrie Eleison」的粒子造型：白金圣光 + 羽毛 + 天使翼。 */
public final class MikaEffects {

    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(0xF2D48A), 1.0F);
    private static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(0xFFF6E8), 0.85F);
    private static final Particle.DustOptions PINK = new Particle.DustOptions(Color.fromRGB(0xF7B5D2), 0.8F);
    private static final Particle.DustOptions HOLY = new Particle.DustOptions(Color.fromRGB(0xFFE9A8), 1.4F);

    private MikaEffects() {
    }

    /** 头顶圣环（金色，带轻微倾斜）。 */
    public static void halo(Player player, double spin, double strength) {
        if (strength <= 0.01D) {
            return;
        }
        Location base = player.getEyeLocation().add(0.0D, 0.45D, 0.0D);
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double tilt = Math.toRadians(-14.0D);
        double radius = (0.5D + 0.06D * Math.sin(spin)) * (0.7D + 0.3D * strength);
        int points = 26;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + spin;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = -z * Math.sin(tilt);
            double zz = z * Math.cos(tilt);
            Location point = base.clone().add(
                    x * Math.cos(yaw) - zz * Math.sin(yaw),
                    y,
                    x * Math.sin(yaw) + zz * Math.cos(yaw));
            point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 3 == 0 ? WHITE : GOLD);
        }
        if (((int) (spin * 10)) % 3 == 0) {
            base.getWorld().spawnParticle(Particle.END_ROD, base, 1, 0.18D, 0.05D, 0.18D, 0.0D);
        }
    }

    /** 天使翼：向上张开的白色羽翼。 */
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
                double spread = 0.3D + t * (1.9D * open + 0.2D);
                double height = 1.45D + t * (1.1D * open) + Math.sin(t * Math.PI) * 0.25D;
                double back = -(0.3D + t * 1.2D * open);
                double localX = side * spread;
                Location point = base.clone().add(
                        localX * Math.cos(yaw) - back * Math.sin(yaw),
                        height,
                        localX * Math.sin(yaw) + back * Math.cos(yaw));
                Particle.DustOptions dust = t > 0.85D ? HOLY : (i % 3 == 0 ? WHITE : PINK);
                point.getWorld().spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, dust);
                if (i == segments) {
                    point.getWorld().spawnParticle(Particle.END_ROD, point, 1, 0.02D, 0.02D, 0.02D, 0.0D);
                }
            }
        }
    }

    /** 蓄力时脚下与周身的圣光。 */
    public static void charging(Player player, int tick, double strength) {
        World world = player.getWorld();
        Location base = player.getLocation();
        int points = 26;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + tick * 0.05D;
            double radius = 1.4D + 0.4D * Math.sin(tick * 0.2D + i);
            Location point = base.clone().add(Math.cos(angle) * radius, 0.06D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? GOLD : WHITE);
        }
        world.spawnParticle(Particle.END_ROD, base.clone().add(0, 0.4D + (tick % 6) * 0.15D, 0), 1, 0.2D, 0.1D, 0.2D, 0.0D);
        world.spawnParticle(Particle.CHERRY_LEAVES, base.clone().add(0, 2.0D, 0), 1, 1.2D, 0.4D, 1.2D, 0.01D);
    }

    /** 目标点的光柱。 */
    public static void pillar(Location center, double height, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int rings = (int) Math.max(6.0D, height * 2.0D);
        for (int i = 0; i < rings; i++) {
            double y = i * 0.5D;
            double r = 1.4D * (1.0D - (double) i / rings) + 0.2D;
            int points = 12;
            for (int k = 0; k < points; k++) {
                double angle = Math.PI * 2.0D * k / points + tick * 0.12D;
                Location point = center.clone().add(Math.cos(angle) * r, y, Math.sin(angle) * r);
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
                if (k % 2 == 0) {
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, HOLY);
                }
            }
        }
    }

    /** 爆炸：白金核心 + 冲击环 + 羽毛。 */
    public static void detonation(Location center, double radius, double progress) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        double shell = radius * Math.max(0.15D, progress);
        int points = 64;
        for (int i = 0; i < points; i++) {
            double y = 1.0D - 2.0D * i / points;
            double r = Math.sqrt(Math.max(0.0D, 1.0D - y * y));
            double phi = i * 2.399963D;
            Location point = center.clone().add(Math.cos(phi) * r * shell, y * shell * 0.7D, Math.sin(phi) * r * shell);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 3 == 0 ? HOLY : WHITE);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            }
        }
        for (int i = 0; i < 30; i++) {
            double angle = Math.PI * 2.0D * i / 30;
            Location point = center.clone().add(Math.cos(angle) * shell, 0.1D, Math.sin(angle) * shell);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? GOLD : PINK);
        }
        world.spawnParticle(Particle.EXPLOSION_LARGE, center, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.SMOKE_LARGE, center, 8, radius * 0.4D, 0.5D, radius * 0.4D, 0.02D);
        world.spawnParticle(Particle.CHERRY_LEAVES, center.clone().add(0, 2.0D, 0), 24, radius * 0.8D, 1.0D, radius * 0.8D, 0.02D);
    }

    /** 收尾的羽毛飘落。 */
    public static void feathers(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        world.spawnParticle(Particle.CHERRY_LEAVES, center.clone().add(0, 2.4D + (tick % 4) * 0.2D, 0), 3,
                radius * 0.7D, 0.5D, radius * 0.7D, 0.01D);
        world.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.4D, 0), 1, radius * 0.3D, 0.2D, radius * 0.3D, 0.0D);
    }

    /** 目标点：视线方块命中点或前方地面。 */
    public static Location target(Player player, double range) {
        var hit = player.getTargetBlockExact((int) range);
        if (hit != null) {
            return hit.getLocation().add(0.5D, 1.0D, 0.5D);
        }
        Location point = player.getLocation().add(player.getLocation().getDirection().multiply(range * 0.6D));
        int y = point.getWorld().getHighestBlockYAt(point.getBlockX(), point.getBlockZ());
        point.setY(Math.max(point.getY(), y + 1.0D));
        return point;
    }
}
