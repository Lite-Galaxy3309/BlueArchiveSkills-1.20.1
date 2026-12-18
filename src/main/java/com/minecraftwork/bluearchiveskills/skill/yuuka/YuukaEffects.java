package com.minecraftwork.bluearchiveskills.skill.yuuka;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** 优香「Q.E.D.」的粒子造型：六边形护盾 + 计算符文 + I.F.F. 射线。 */
public final class YuukaEffects {

    private static final Particle.DustOptions BLUE = new Particle.DustOptions(Color.fromRGB(0x6FB7FF), 1.0F);
    private static final Particle.DustOptions CYAN = new Particle.DustOptions(Color.fromRGB(0x9BE8FF), 0.85F);
    private static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(0xF2FBFF), 0.7F);

    private YuukaEffects() {
    }

    /** 六边形护盾：三层六边形在身体周围旋转。 */
    public static void barrier(Player player, int tick, double strength) {
        if (strength <= 0.01D) {
            return;
        }
        World world = player.getWorld();
        Location base = player.getLocation();
        for (int layer = 0; layer < 3; layer++) {
            double radius = (0.9D + layer * 0.22D) * (0.8D + 0.2D * strength);
            double height = 0.9D + layer * 0.45D;
            double spin = tick * (layer % 2 == 0 ? 0.06D : -0.08D);
            int sides = 6;
            int perSide = 3;
            for (int side = 0; side < sides; side++) {
                double a0 = Math.PI * 2.0D * side / sides + spin;
                double a1 = Math.PI * 2.0D * (side + 1) / sides + spin;
                double x0 = Math.cos(a0) * radius, z0 = Math.sin(a0) * radius;
                double x1 = Math.cos(a1) * radius, z1 = Math.sin(a1) * radius;
                for (int i = 0; i <= perSide; i++) {
                    double t = (double) i / perSide;
                    Location point = base.clone().add(x0 + (x1 - x0) * t, height, z0 + (z1 - z0) * t);
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0,
                            layer == 0 ? BLUE : (i % 2 == 0 ? CYAN : WHITE));
                }
            }
        }
        if (tick % 6 == 0) {
            world.spawnParticle(Particle.ENCHANTMENT_TABLE, base.clone().add(0, 1.2D, 0), 3, 0.7D, 0.5D, 0.7D, 0.4D);
        }
        // 半球形护盾罩：每 4 tick 补一层稀疏的穹顶轮廓，观感更完整。
        if (tick % 4 == 0) {
            for (int ring = 1; ring <= 3; ring++) {
                double phi = Math.PI * ring / 8.0D;
                double r = 1.35D * Math.sin(phi);
                double y = 1.05D + 1.35D * Math.cos(phi);
                for (int k = 0; k < 8; k++) {
                    double theta = Math.PI * 2.0D * k / 8.0D + tick * 0.05D;
                    Location point = base.clone().add(Math.cos(theta) * r, y, Math.sin(theta) * r);
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, CYAN);
                }
            }
        }
    }

    /** 部署瞬间的地面冲击环。 */
    public static void deploy(Location center, double radius, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        int points = 30;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points;
            Location point = center.clone().add(Math.cos(angle) * radius, 0.08D, Math.sin(angle) * radius);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, i % 2 == 0 ? BLUE : WHITE);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0, 0.6D, 0), 6, radius * 0.5D, 0.3D, radius * 0.5D, 0.0D);
    }

    /** 护盾生效期间的淡白色环：低调地表示"盾还在"。 */
    public static void shieldRing(Player player, int tick) {
        World world = player.getWorld();
        Location base = player.getLocation();
        int points = 16;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + tick * 0.02D;
            Location point = base.clone().add(Math.cos(angle) * 1.15D, 1.0D, Math.sin(angle) * 1.15D);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, WHITE);
        }
        if (tick % 8 == 0) {
            world.spawnParticle(Particle.END_ROD, base.clone().add(0, 1.0D, 0), 1, 0.9D, 0.1D, 0.9D, 0.0D);
        }
    }

    /** I.F.F. 射线：从玩家指向目标，命中处爆出计算符文。 */
    public static void iff(Player player, Location target) {
        World world = player.getWorld();
        if (world == null) {
            return;
        }
        Vector direction = target.clone().add(0, 1.0D, 0).toVector()
                .subtract(player.getEyeLocation().toVector());
        double length = direction.length();
        if (length < 0.1D) {
            return;
        }
        int steps = (int) Math.max(6, length * 3);
        for (int i = 0; i <= steps; i++) {
            Location point = player.getEyeLocation().clone().add(direction.clone().multiply((double) i / steps));
            world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.REDSTONE, point, 1, 0.05D, 0.05D, 0.05D, 0, CYAN);
            }
        }
        world.spawnParticle(Particle.ENCHANTMENT_TABLE, target.clone().add(0, 1.0D, 0), 10,
                0.3D, 0.3D, 0.3D, 0.5D);
        world.spawnParticle(Particle.ELECTRIC_SPARK, target.clone().add(0, 1.0D, 0), 6,
                0.2D, 0.2D, 0.2D, 0.05D);
    }
}
