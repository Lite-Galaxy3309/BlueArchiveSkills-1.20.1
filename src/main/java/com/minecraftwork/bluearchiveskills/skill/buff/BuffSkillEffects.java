package com.minecraftwork.bluearchiveskills.skill.buff;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Per-character particle performances for the damage + buff EX batch.
 *
 * <p>Each student gets a distinct silhouette instead of the same generic ring:</p>
 * <ul>
 *   <li>Shiroko: cyan drone scan ring, crosshair, four electric beams</li>
 *   <li>Serika: gold muzzle sparks, radial bullet trails</li>
 *   <li>Mutsuki: red artillery markers, falling shells, multiple blasts</li>
 *   <li>Hoshino: golden hex shield, expanding shockwave rings, totem burst</li>
 * </ul>
 */
final class BuffSkillEffects {

    private BuffSkillEffects() {
    }

    static void charge(Player player, int tick, String id, Location target,
                       double radius, Color color, int chargeTicks) {
        World world = player.getWorld();
        Location feet = player.getLocation();
        switch (id) {
            case "shiroko" -> shirokoCharge(world, feet, target, tick, color);
            case "serika" -> serikaCharge(world, player, feet, target, tick, color);
            case "mutsuki" -> mutsukiCharge(world, target, tick, chargeTicks, radius, color);
            case "hoshino" -> hoshinoCharge(world, feet, tick, color);
            case "wakamo" -> wakamoCharge(world, feet, target, tick, color);
            case "cherino" -> cherinoCharge(world, feet, target, tick, color);
            case "shun" -> shunCharge(world, feet, target, tick, color);
            default -> ring(world, feet.clone().add(0, 1.0D, 0), 1.2D, 12, color, 0.0D, 0.8F);
        }
    }

    static void impact(Player player, Location target, String id, double radius, Color color) {
        World world = player.getWorld();
        switch (id) {
            case "shiroko" -> shirokoImpact(world, target, radius, color);
            case "serika" -> serikaImpact(world, target, radius, color);
            case "mutsuki" -> mutsukiImpact(world, target, radius, color);
            case "hoshino" -> hoshinoImpact(world, player.getLocation(), target, radius, color);
            case "wakamo" -> wakamoImpact(world, target, radius, color);
            case "cherino" -> cherinoImpact(world, target, radius, color);
            case "shun" -> shunImpact(world, target, radius, color);
            default -> {
                world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
                ring(world, target, radius, 24, color, 0.2D, 1.0F);
            }
        }
        sound(player, id);
    }

    static void recover(Player player, int tick, String id, Location target,
                        double radius, Color color) {
        World world = player.getWorld();
        Location feet = player.getLocation().add(0, 0.8D, 0);
        switch (id) {
            case "shiroko" -> {
                world.spawnParticle(Particle.END_ROD, feet, 2, 0.3D, 0.5D, 0.3D, 0.01D);
                world.spawnParticle(Particle.REDSTONE, feet, 2, 0.4D, 0.2D, 0.4D, 0.0D,
                        new Particle.DustOptions(color, 0.6F));
            }
            case "serika" -> {
                world.spawnParticle(Particle.SMOKE_NORMAL, feet, 2, 0.3D, 0.35D, 0.3D, 0.01D);
                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.CRIT, feet, 3, 0.4D, 0.3D, 0.4D, 0.02D);
                }
            }
            case "mutsuki" -> {
                world.spawnParticle(Particle.SMOKE_NORMAL, target, 4, radius / 3, 0.6D, radius / 3, 0.02D);
                if (tick % 5 == 0) {
                    world.spawnParticle(Particle.FLAME, target, 2, radius / 3, 0.2D, radius / 3, 0.01D);
                }
            }
            case "hoshino" -> {
                world.spawnParticle(Particle.END_ROD, feet, 2, 0.4D, 0.5D, 0.4D, 0.01D);
                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.HEART, feet, 1, 0.4D, 0.4D, 0.4D, 0.0D);
                }
            }
            case "wakamo" -> {
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, feet, 2, 0.4D, 0.5D, 0.4D, 0.01D);
                dust(world, feet, color, 2, 0.4D, 0.7F);
            }
            case "cherino" -> {
                world.spawnParticle(Particle.SMOKE_NORMAL, target, 4, radius / 3, 0.6D, radius / 3, 0.02D);
                if (tick % 4 == 0) {
                    world.spawnParticle(Particle.FLAME, target, 2, radius / 3, 0.2D, radius / 3, 0.01D);
                }
            }
            case "shun" -> {
                world.spawnParticle(Particle.CLOUD, feet, 3, 0.5D, 0.4D, 0.5D, 0.01D);
                if (tick % 3 == 0) {
                    world.spawnParticle(Particle.END_ROD, feet, 2, 0.4D, 0.5D, 0.4D, 0.01D);
                }
            }
            default -> world.spawnParticle(Particle.SMOKE_NORMAL, feet, 2, 0.3D, 0.3D, 0.3D, 0.01D);
        }
    }

    // ------------------------------------------------------------------
    // Shiroko
    // ------------------------------------------------------------------

    private static void shirokoCharge(World world, Location feet, Location target,
                                      int tick, Color color) {
        Location ringCenter = feet.clone().add(0, 2.1D, 0);
        double phase = tick * 0.35D;
        for (int i = 0; i < 12; i++) {
            double angle = phase + i * Math.PI / 6.0D;
            Location point = ringCenter.clone().add(Math.cos(angle) * 1.0D, 0.0D, Math.sin(angle) * 1.0D);
            dust(world, point, color, 1, 0.02D, 0.8F);
        }
        // Three rotating scan lines under the drone ring.
        for (int arm = 0; arm < 3; arm++) {
            double angle = -phase * 1.4D + arm * Math.PI * 2.0D / 3.0D;
            for (int i = 1; i <= 4; i++) {
                Location point = feet.clone().add(Math.cos(angle) * i * 0.35D, 0.9D + i * 0.3D,
                        Math.sin(angle) * i * 0.35D);
                world.spawnParticle(Particle.ELECTRIC_SPARK, point, 1, 0.02D, 0.02D, 0.02D, 0.0D);
            }
        }
        if (tick % 5 == 0) {
            crosshair(world, target, color, 1.1D);
            world.spawnParticle(Particle.ENCHANTMENT_TABLE, target, 4, 0.6D, 0.4D, 0.6D, 0.02D);
        }
    }

    private static void shirokoImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.SONIC_BOOM, target, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
        for (int beam = 0; beam < 4; beam++) {
            double angle = beam * Math.PI / 2.0D;
            Vector direction = new Vector(Math.cos(angle), 0.08D, Math.sin(angle));
            line(world, target, target.clone().add(direction.multiply(radius * 1.8D)),
                    Particle.END_ROD, 0.35D, 1);
            line(world, target, target.clone().add(direction.multiply(radius * 1.2D)),
                    Particle.ELECTRIC_SPARK, 0.5D, 1);
        }
        dustSphere(world, target, radius, color, 40, 0.9F);
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 30, radius / 2, 0.8D, radius / 2, 0.12D);
    }

    // ------------------------------------------------------------------
    // Serika
    // ------------------------------------------------------------------

    private static void serikaCharge(World world, Player player, Location feet, Location target,
                                     int tick, Color color) {
        ring(world, feet.clone().add(0, 0.15D, 0), 1.1D, 16, color, 0.0D, 0.7F);
        Location muzzle = player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(1.0D));
        world.spawnParticle(Particle.CRIT, muzzle, 5, 0.08D, 0.08D, 0.08D, 0.05D);
        if (tick % 3 == 0) {
            world.spawnParticle(Particle.FLAME, muzzle, 2, 0.05D, 0.05D, 0.05D, 0.01D);
            crosshair(world, target, color, 0.9D);
        }
        for (int i = 0; i < 3; i++) {
            double angle = tick * 0.5D + i * Math.PI * 2.0D / 3.0D;
            Location point = feet.clone().add(Math.cos(angle) * 0.7D, 0.3D + i * 0.35D,
                    Math.sin(angle) * 0.7D);
            dust(world, point, color, 1, 0.02D, 0.7F);
        }
    }

    private static void serikaImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.SWEEP_ATTACK, target, 1, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI * 2.0D / 12.0D;
            Location end = target.clone().add(Math.cos(angle) * radius * 1.5D, 0.15D,
                    Math.sin(angle) * radius * 1.5D);
            line(world, target, end, Particle.CRIT, 0.35D, 1);
            dust(world, end, color, 3, 0.08D, 1.0F);
        }
        dustSphere(world, target, radius, color, 28, 0.8F);
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 24, radius / 2, 0.5D, radius / 2, 0.1D);
    }

    // ------------------------------------------------------------------
    // Mutsuki
    // ------------------------------------------------------------------

    private static void mutsukiCharge(World world, Location target, int tick, int chargeTicks,
                                      double radius, Color color) {
        double progress = Math.min(1.0D, tick / (double) Math.max(1, chargeTicks));
        circle(world, target, 1.4D, 16, color, 0.05D, 0.7F);
        circle(world, target, radius * 0.65D, 24, color, 0.05D, 0.6F);
        circle(world, target, radius, 32, color, 0.05D, 0.5F);
        crosshair(world, target, color, radius * 0.8D);
        // Falling artillery shell: starts high above the marker.
        Location shell = target.clone().add(0, 9.0D - progress * 8.0D, 0);
        world.spawnParticle(Particle.FLAME, shell, 2, 0.08D, 0.08D, 0.08D, 0.01D);
        world.spawnParticle(Particle.SMOKE_NORMAL, shell, 4, 0.1D, 0.2D, 0.1D, 0.01D);
        if (tick % 4 == 0) {
            world.spawnParticle(Particle.CLOUD, target, 2, 0.3D, 0.1D, 0.3D, 0.01D);
        }
    }

    private static void mutsukiImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.EXPLOSION_HUGE, target, 1, 0, 0, 0, 0);
        for (int i = 0; i < 5; i++) {
            double angle = i * Math.PI * 2.0D / 5.0D;
            Location point = target.clone().add(Math.cos(angle) * radius * 0.7D, 0.2D,
                    Math.sin(angle) * radius * 0.7D);
            world.spawnParticle(Particle.EXPLOSION_LARGE, point, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.FLAME, point, 8, 0.4D, 0.3D, 0.4D, 0.04D);
            world.spawnParticle(Particle.SMOKE_NORMAL, point, 12, 0.5D, 0.5D, 0.5D, 0.04D);
            dust(world, point, color, 8, 0.4D, 1.0F);
        }
        dustSphere(world, target, radius, color, 36, 1.0F);
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 30, radius / 2, 0.8D, radius / 2, 0.12D);
    }

    // ------------------------------------------------------------------
    // Hoshino
    // ------------------------------------------------------------------

    private static void hoshinoCharge(World world, Location feet, int tick, Color color) {
        Location center = feet.clone().add(0, 1.0D, 0);
        double phase = tick * 0.15D;
        // Hexagonal barrier around the caster.
        Location[] vertices = new Location[6];
        for (int i = 0; i < 6; i++) {
            double angle = phase + i * Math.PI / 3.0D;
            vertices[i] = center.clone().add(Math.cos(angle) * 1.5D, 0.2D, Math.sin(angle) * 1.5D);
        }
        for (int i = 0; i < 6; i++) {
            Location from = vertices[i];
            Location to = vertices[(i + 1) % 6];
            line(world, from, to, Particle.END_ROD, 0.4D, 1);
            dust(world, from, color, 2, 0.04D, 1.0F);
        }
        for (int i = 0; i < 4; i++) {
            double angle = -phase * 2.0D + i * Math.PI / 2.0D;
            Location point = center.clone().add(Math.cos(angle) * 0.8D, 0.9D + i * 0.25D,
                    Math.sin(angle) * 0.8D);
            world.spawnParticle(Particle.SPELL_INSTANT, point, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        if (tick % 6 == 0) {
            world.spawnParticle(Particle.TOTEM, center, 4, 0.8D, 0.8D, 0.8D, 0.02D);
        }
    }

    private static void hoshinoImpact(World world, Location caster, Location target,
                                      double radius, Color color) {
        world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
        for (int ringIndex = 0; ringIndex < 3; ringIndex++) {
            double ringRadius = radius * (0.5D + ringIndex * 0.35D);
            ring(world, target, ringRadius, 32, color, 0.15D, 0.9F);
            world.spawnParticle(Particle.END_ROD, target, 12, ringRadius / 2, 0.3D,
                    ringRadius / 2, 0.03D);
        }
        dustSphere(world, target, radius, color, 36, 1.0F);
        world.spawnParticle(Particle.TOTEM, target, 50, radius / 2, 1.2D, radius / 2, 0.1D);
        world.spawnParticle(Particle.HEART, caster.clone().add(0, 1.5D, 0), 3, 0.3D, 0.3D, 0.3D, 0.0D);
        ring(world, caster.clone().add(0, 1.0D, 0), 1.8D, 24, color, 0.1D, 1.0F);
    }

    // ------------------------------------------------------------------
    // Wakamo
    // ------------------------------------------------------------------

    private static void wakamoCharge(World world, Location feet, Location target,
                                     int tick, Color color) {
        Location center = feet.clone().add(0, 2.0D, 0);
        ring(world, center, 1.1D, 16, color, 0.0D, 0.8F);
        for (int i = 0; i < 6; i++) {
            double angle = tick * 0.25D + i * Math.PI / 3.0D;
            Location point = center.clone().add(Math.cos(angle) * 0.85D, 0.4D,
                    Math.sin(angle) * 0.85D);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, point, 1, 0.04D, 0.04D, 0.04D, 0.0D);
        }
        if (tick % 4 == 0) {
            crosshair(world, target, color, 1.2D);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, target, 3, 0.5D, 0.3D, 0.5D, 0.01D);
        }
    }

    private static void wakamoImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI * 2.0D / 16.0D;
            Location end = target.clone().add(Math.cos(angle) * radius * 1.7D, 0.2D,
                    Math.sin(angle) * radius * 1.7D);
            line(world, target, end, Particle.REDSTONE, 0.35D, color, 0.8F);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, end, 2, 0.08D, 0.08D, 0.08D, 0.01D);
        }
        dustSphere(world, target, radius, color, 32, 0.9F);
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 28, radius / 2, 0.8D, radius / 2, 0.12D);
    }

    // ------------------------------------------------------------------
    // Cherino
    // ------------------------------------------------------------------

    private static void cherinoCharge(World world, Location feet, Location target,
                                      int tick, Color color) {
        ring(world, feet.clone().add(0, 1.0D, 0), 1.4D, 18, color, 0.0D, 0.9F);
        for (int i = 0; i < 5; i++) {
            double angle = i * Math.PI * 2.0D / 5.0D;
            Location point = target.clone().add(Math.cos(angle) * 1.2D, 0.15D,
                    Math.sin(angle) * 1.2D);
            dust(world, point, color, 2, 0.05D, 1.0F);
            world.spawnParticle(Particle.FLAME, point, 1, 0.02D, 0.05D, 0.02D, 0.0D);
        }
        if (tick % 5 == 0) {
            crosshair(world, target, color, 1.4D);
            world.spawnParticle(Particle.TOTEM, feet.clone().add(0, 1.6D, 0), 3,
                    0.5D, 0.4D, 0.5D, 0.02D);
        }
    }

    private static void cherinoImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.EXPLOSION_HUGE, target, 1, 0, 0, 0, 0);
        for (int i = 0; i < 3; i++) {
            double angle = i * Math.PI * 2.0D / 3.0D;
            Location point = target.clone().add(Math.cos(angle) * radius * 0.6D, 0.2D,
                    Math.sin(angle) * radius * 0.6D);
            world.spawnParticle(Particle.EXPLOSION_LARGE, point, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.FLAME, point, 10, 0.4D, 0.3D, 0.4D, 0.04D);
        }
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI * 2.0D / 12.0D;
            Location end = target.clone().add(Math.cos(angle) * radius * 1.4D, 0.15D,
                    Math.sin(angle) * radius * 1.4D);
            line(world, target, end, Particle.REDSTONE, 0.4D, color, 0.7F);
        }
        dustSphere(world, target, radius, color, 34, 1.0F);
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 30, radius / 2, 0.7D, radius / 2, 0.12D);
    }

    // ------------------------------------------------------------------
    // Shun
    // ------------------------------------------------------------------

    private static void shunCharge(World world, Location feet, Location target,
                                   int tick, Color color) {
        double phase = tick * 0.55D;
        for (int i = 0; i < 18; i++) {
            double angle = phase + i * Math.PI * 2.0D / 18.0D;
            double radius = 1.0D + 0.25D * Math.sin(tick * 0.3D + i);
            Location point = feet.clone().add(Math.cos(angle) * radius, 0.4D + i * 0.05D,
                    Math.sin(angle) * radius);
            dust(world, point, color, 1, 0.02D, 0.7F);
        }
        if (tick % 5 == 0) {
            world.spawnParticle(Particle.SWEEP_ATTACK, target, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.CLOUD, feet.clone().add(0, 0.4D, 0), 3,
                    0.4D, 0.2D, 0.4D, 0.02D);
        }
    }

    private static void shunImpact(World world, Location target, double radius, Color color) {
        world.spawnParticle(Particle.SWEEP_ATTACK, target, 2, 0, 0, 0, 0);
        world.spawnParticle(Particle.EXPLOSION_LARGE, target, 1, 0, 0, 0, 0);
        // Spiral shockwave.
        for (int i = 0; i < 30; i++) {
            double angle = i * 1.2D;
            double r = radius * (i / 30.0D);
            Location point = target.clone().add(Math.cos(angle) * r, 0.15D + i * 0.03D,
                    Math.sin(angle) * r);
            dust(world, point, color, 2, 0.03D, 0.9F);
            if (i % 4 == 0) {
                world.spawnParticle(Particle.END_ROD, point, 1, 0.02D, 0.02D, 0.02D, 0.0D);
            }
        }
        world.spawnParticle(Particle.FIREWORKS_SPARK, target, 24, radius / 2, 0.6D, radius / 2, 0.1D);
        world.spawnParticle(Particle.CLOUD, target, 12, radius / 2, 0.3D, radius / 2, 0.03D);
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static void sound(Player player, String id) {
        Location location = player.getLocation();
        switch (id) {
            case "shiroko" -> {
                player.getWorld().playSound(location, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8F, 1.5F);
                player.getWorld().playSound(location, Sound.BLOCK_BEACON_ACTIVATE, 0.8F, 1.6F);
            }
            case "serika" -> {
                player.getWorld().playSound(location, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.0F, 1.4F);
                player.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.7F, 1.4F);
            }
            case "mutsuki" -> {
                player.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 1.2F, 0.8F);
                player.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, 0.6F, 1.8F);
            }
            case "hoshino" -> {
                player.getWorld().playSound(location, Sound.BLOCK_BELL_RESONATE, 1.0F, 0.8F);
                player.getWorld().playSound(location, Sound.ITEM_TOTEM_USE, 0.8F, 1.2F);
            }
            case "wakamo" -> {
                player.getWorld().playSound(location, Sound.ENTITY_FOX_SCREECH, 1.0F, 0.8F);
                player.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.8F, 1.2F);
            }
            case "cherino" -> {
                player.getWorld().playSound(location, Sound.ENTITY_RAVAGER_ROAR, 0.9F, 0.9F);
                player.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, 0.7F, 1.6F);
            }
            case "shun" -> {
                player.getWorld().playSound(location, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.2F);
                player.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.7F, 1.4F);
            }
            default -> player.getWorld().playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 0.9F, 1.2F);
        }
    }

    private static void ring(World world, Location center, double radius, int points,
                             Color color, double y, float size) {
        for (int i = 0; i < points; i++) {
            double angle = i * Math.PI * 2.0D / points;
            Location point = center.clone().add(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
            dust(world, point, color, 1, 0.02D, size);
        }
    }

    private static void circle(World world, Location center, double radius, int points,
                               Color color, double y, float size) {
        ring(world, center, radius, points, color, y, size);
    }

    private static void crosshair(World world, Location center, Color color, double length) {
        world.spawnParticle(Particle.END_ROD, center, 1, 0, 0, 0, 0);
        line(world, center.clone().add(-length, 0.05D, 0), center.clone().add(length, 0.05D, 0),
                Particle.REDSTONE, 0.25D, color, 0.6F);
        line(world, center.clone().add(0, 0.05D, -length), center.clone().add(0, 0.05D, length),
                Particle.REDSTONE, 0.25D, color, 0.6F);
    }

    private static void dustSphere(World world, Location center, double radius,
                                   Color color, int count, float size) {
        for (int i = 0; i < count; i++) {
            double theta = Math.random() * Math.PI * 2.0D;
            double phi = Math.acos(2.0D * Math.random() - 1.0D);
            double x = Math.sin(phi) * Math.cos(theta) * radius * Math.random();
            double y = Math.cos(phi) * radius * 0.6D * Math.random();
            double z = Math.sin(phi) * Math.sin(theta) * radius * Math.random();
            dust(world, center.clone().add(x, y, z), color, 1, 0.02D, size);
        }
    }

    private static void line(World world, Location from, Location to, Particle particle,
                             double step, int countPerStep) {
        Vector direction = to.toVector().subtract(from.toVector());
        double length = direction.length();
        if (length <= 0.01D) {
            return;
        }
        direction.normalize();
        for (double traveled = 0.0D; traveled <= length; traveled += step) {
            world.spawnParticle(particle, from.clone().add(direction.clone().multiply(traveled)),
                    countPerStep, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    private static void line(World world, Location from, Location to, Particle particle,
                             double step, Color color, float size) {
        Vector direction = to.toVector().subtract(from.toVector());
        double length = direction.length();
        if (length <= 0.01D) {
            return;
        }
        direction.normalize();
        for (double traveled = 0.0D; traveled <= length; traveled += step) {
            Location point = from.clone().add(direction.clone().multiply(traveled));
            dust(world, point, color, 1, 0.02D, size);
        }
    }

    private static void dust(World world, Location location, Color color, int count,
                             double spread, float size) {
        world.spawnParticle(Particle.REDSTONE, location, count, spread, spread, spread, 0.0D,
                new Particle.DustOptions(color, size));
    }
}
