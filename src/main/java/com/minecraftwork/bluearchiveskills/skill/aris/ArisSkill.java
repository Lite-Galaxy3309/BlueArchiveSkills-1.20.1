package com.minecraftwork.bluearchiveskills.skill.aris;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Cast;
import com.minecraftwork.bluearchiveskills.skill.Skill;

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
 * 天童アリス 必杀技「光の剣」。
 *
 * <p>原作数据：6 费、<b>直线贯穿</b>、311%~591% 攻击力，按"充能层数"放大
 * 1.5 倍或 2 倍（满层约 1182%），发射后充能清零。</p>
 *
 * <p>本实现的对应关系：</p>
 * <ul>
 *   <li>充能阶段（{@code charge-ticks}）模拟"能量充填"：三环收束、枪口球状蓄能。</li>
 *   <li>开火瞬间沿视线打出一条 <b>48 格、半径 2.0</b> 的贯穿光束，
 *       路径上所有实体各吃一次伤害（贯穿，不衰减）。</li>
 *   <li>伤害取满层倍率对应的量级：{@code damage: 240}。</li>
 * </ul>
 */
public final class ArisSkill implements Skill {

    // 颜色对象只创建一次，避免每 tick 在循环里反复分配。
    private static final org.bukkit.Particle.DustOptions AURA_CYAN =
            new org.bukkit.Particle.DustOptions(Color.fromRGB(0x7FE7FF), 1.0F);
    private static final org.bukkit.Particle.DustOptions AURA_VIOLET =
            new org.bukkit.Particle.DustOptions(Color.fromRGB(0x8A6BFF), 1.0F);
    private static final org.bukkit.Particle.DustOptions BEAM_SHELL =
            new org.bukkit.Particle.DustOptions(Color.fromRGB(0xB9F4FF), 1.3F);
    private static final org.bukkit.Particle.DustOptions CHARGE_CORE =
            new org.bukkit.Particle.DustOptions(Color.fromRGB(0x7FE7FF), 0.9F);

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Settings> settings = new HashMap<>();

    public ArisSkill(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "aris";
    }

    @Override
    public String displayName() {
        return "Tendou Aris - Light Sword";
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills.aris.cooldown-seconds", 75);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills.aris.require-cannon", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            return null;
        }
        return plugin.guns().isHolding(player, weaponId()) ? null : "Requires Sword of Light in hand";
    }

    @Override
    public void begin(Cast cast) {
        Player player = cast.player();
        Settings loaded = Settings.load(plugin);
        // 选点模式只提供"朝向"：把落点方向压平到 X/Z（忽略 Y），作为光束方向。
        Location picked = plugin.targeting().pending(player, id());
        if (picked != null) {
            Vector flat = picked.toVector().subtract(player.getLocation().toVector()).setY(0.0D);
            if (flat.lengthSquared() > 0.01D) {
                loaded.fixedDirection = flat.normalize();
            }
        }
        settings.put(player.getUniqueId(), loaded);
        plugin.animation().begin(player, id());
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9F, 1.4F);
        player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.6F, 1.2F);
        player.sendActionBar(Component.text("Light Sword", NamedTextColor.AQUA));
    }

    @Override
    public boolean tick(Cast cast, int tick) {
        Player player = cast.player();
        Settings config = settings.get(player.getUniqueId());
        if (config == null) {
            return false;
        }
        if (tick >= config.total()) {
            return false;
        }
        plugin.animation().frame(player, tick, config.intensity(tick));

        if (tick < config.chargeTicks) {
            charge(player, tick, config);
            return true;
        }
        int afterCharge = tick - config.chargeTicks;
        if (afterCharge < config.beamTicks) {
            beam(player, tick, afterCharge, config);
            return true;
        }
        afterglow(player, tick, config);
        return true;
    }

    @Override
    public void finished(Cast cast) {
        Player player = cast.player();
        settings.remove(player.getUniqueId());
        plugin.animation().end(player);
        plugin.skills().finished(player);
    }

    // ------------------------------------------------------------------
    // 阶段
    // ------------------------------------------------------------------

    /** 直线贯穿光束：路径上的实体各吃一次伤害（朝向只看 X/Z）。 */
    private void fireBeam(Player player, Settings config) {
        Vector direction = config.fixedDirection != null
                ? config.fixedDirection.clone()
                : player.getLocation().getDirection().normalize();
        World world = player.getWorld();
        Location origin = player.getEyeLocation().add(direction.clone().multiply(0.8D));
        java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
        int steps = (int) Math.round(config.range / 0.45D);
        for (int i = 0; i <= steps; i++) {
            double distance = i * 0.45D;
            Location point = origin.clone().add(direction.clone().multiply(distance));
            world.spawnParticle(Particle.END_ROD, point, 1, 0, 0, 0, 0);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0, AURA_CYAN);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.REDSTONE, point, 1, 0.12D, 0.12D, 0.12D, 0, AURA_VIOLET);
            }
            for (org.bukkit.entity.Entity candidate : world.getNearbyEntities(point,
                    config.radius, config.radius, config.radius,
                    entity -> entity instanceof org.bukkit.entity.LivingEntity
                            && !(entity instanceof org.bukkit.entity.ArmorStand)
                            && !entity.equals(player))) {
                if (!(candidate instanceof org.bukkit.entity.LivingEntity)) {
                    continue;
                }
                org.bukkit.entity.LivingEntity target = (org.bukkit.entity.LivingEntity) candidate;
                if (!hit.add(target.getUniqueId())) {
                    continue;
                }
                target.setNoDamageTicks(0);
                target.damage(config.damage, player);
            }
        }
        world.playSound(origin, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.8F, 1.4F);
        world.spawnParticle(Particle.EXPLOSION_LARGE,
                origin.clone().add(direction.clone().multiply(config.range)), 1, 0, 0, 0, 0);
    }

    private void charge(Player player, int tick, Settings config) {
        double progress = (double) tick / Math.max(1, config.chargeTicks);
        double spin = tick * 0.22D;
        rings(player, tick, spin, 1.0D + progress * 0.8D, 0.4D + progress * 0.6D);
        converge(player, progress);
        if (tick % 4 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.5F, (float) (1.2D + progress * 0.8D));
        }
    }

    private void beam(Player player, int tick, int phaseTick, Settings config) {
        if (phaseTick == 0) {
            // 大光束：中心主束 + 外壳，用 3 条平行光束加粗观感
            fireBeam(player, config);
            Vector direction = config.fixedDirection != null ? config.fixedDirection.clone()
                : player.getLocation().getDirection().normalize();
            Vector right = new Vector(-direction.getZ(), 0, direction.getX()).normalize();
            World world = player.getWorld();
            Location origin = player.getEyeLocation().add(direction.clone().multiply(0.8D));
            for (int i = -1; i <= 1; i++) {
                if (i == 0) {
                    continue;
                }
                Location offsetOrigin = origin.clone().add(right.clone().multiply(i * 0.35D));
                for (double d = 0; d <= config.range; d += 0.6D) {
                    Location point = offsetOrigin.clone().add(direction.clone().multiply(d));
                    world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0,
                            BEAM_SHELL);
                }
            }
            player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0F, 1.0F);
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7F, 1.3F);
            plugin.animation().impact(player, 1.6F);
        }
        // 持续余辉
        Vector direction = config.fixedDirection != null ? config.fixedDirection.clone()
                : player.getLocation().getDirection().normalize();
        Location origin = player.getEyeLocation().add(direction.clone().multiply(0.8D));
        for (double d = 0; d <= config.range; d += 2.0D) {
            Location point = origin.clone().add(direction.clone().multiply(d));
            point.getWorld().spawnParticle(Particle.END_ROD, point, 1, 0.05D, 0.05D, 0.05D, 0.01D);
        }
    }

    private void afterglow(Player player, int tick, Settings config) {
        Location muzzle = player.getEyeLocation();
        muzzle.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, muzzle, 1, 0.05D, 0.05D, 0.05D, 0.005D);
        rings(player, tick, tick * 0.1D, 1.2D, 0.25D);
    }

    // ------------------------------------------------------------------
    // 粒子
    // ------------------------------------------------------------------

    private void rings(Player player, int tick, double spin, double radius, double strength) {
        World world = player.getWorld();
        Location base = player.getLocation();
        for (int ring = 0; ring < 3; ring++) {
            double r = radius * (1.0D - ring * 0.22D);
            double height = 1.0D + ring * 0.35D;
            int points = 24;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2.0D * i / points + spin * (ring % 2 == 0 ? 1 : -1);
                Location point = base.clone().add(Math.cos(angle) * r, height, Math.sin(angle) * r);
                world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0,
                        ring == 0 ? AURA_CYAN : AURA_VIOLET);
            }
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(0, 1.2D, 0), (int) Math.max(1, strength * 3),
                0.4D, 0.5D, 0.4D, 0.03D);
    }

    private void converge(Player player, double progress) {
        World world = player.getWorld();
        Location muzzle = player.getEyeLocation().add(player.getLocation().getDirection().multiply(0.8D));
        int points = 10;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0D * i / points + progress * 6.0D;
            double radius = 1.6D * (1.0D - progress);
            Location point = muzzle.clone().add(Math.cos(angle) * radius, Math.sin(angle) * radius, 0);
            world.spawnParticle(Particle.REDSTONE, point, 1, 0, 0, 0, 0,
                    CHARGE_CORE);
        }
        world.spawnParticle(Particle.END_ROD, muzzle, 1, 0.03D, 0.03D, 0.03D, 0.0D);
    }

    // ------------------------------------------------------------------
    // 配置
    // ------------------------------------------------------------------

    private static final class Settings {
        final String title;
        final int chargeTicks;
        final int beamTicks;
        final int recoverTicks;
        final double range;
        final double radius;
        final double damage;
        /** 选点模式给出的水平朝向；null = 用玩家视线。 */
        Vector fixedDirection;

        private Settings(BlueArchiveSkills plugin) {
            var config = plugin.getConfig();
            String path = "skills.aris.";
            this.title = config.getString(path + "title", "Light Sword");
            this.chargeTicks = Math.max(1, config.getInt(path + "charge-ticks", 30));
            this.beamTicks = Math.max(1, config.getInt(path + "beam-ticks", 10));
            this.recoverTicks = Math.max(1, config.getInt(path + "recover-ticks", 10));
            this.range = Math.max(4.0D, config.getDouble(path + "range", 48.0D));
            this.radius = Math.max(0.5D, config.getDouble(path + "radius", 2.0D));
            this.damage = config.getDouble(path + "damage", 240.0D);
        }

        static Settings load(BlueArchiveSkills plugin) {
            return new Settings(plugin);
        }

        int total() {
            return chargeTicks + beamTicks + recoverTicks;
        }

        double intensity(int tick) {
            if (tick < chargeTicks) {
                return 0.4D + 0.5D * tick / Math.max(1, chargeTicks);
            }
            if (tick < chargeTicks + beamTicks) {
                return 1.0D;
            }
            return 0.4D;
        }
    }
}
