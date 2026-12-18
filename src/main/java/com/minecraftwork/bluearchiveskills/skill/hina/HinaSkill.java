package com.minecraftwork.bluearchiveskills.skill.hina;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Cast;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 空崎ヒナ 必杀技「終幕：イシュ・ボシェテ」。
 *
 * <p>原作要点与实现对应：</p>
 * <ul>
 *   <li><b>站桩输出</b>：全程不给玩家上抛/悬浮，双翼向下张开、翼爪插地，靠粒子表现固定。</li>
 *   <li><b>细长扇形 + 10 次命中判定</b>：扫射阶段共 {@code hits} 次判定，每次判定
 *       重新扫描扇形，所以后进入扇形的目标也会被打到（与原作一致）。</li>
 *   <li><b>枪口横扫</b>：视觉上枪口在 ±{@code sweep-degrees} 内来回扫，伤害判定仍覆盖整个扇形。</li>
 *   <li><b>弹药联动</b>：每次判定消耗 {@code ammo-per-hit} 发 destroyer 弹匣；打空则只放动画。</li>
 * </ul>
 *
 * <p>时间轴默认 24 + 12 + 60 + 12 + 12 = 120 tick（6 秒），全部可在 config.yml 调整。</p>
 */
public final class HinaSkill implements Skill {

    /** 原作会拆掩体；默认关闭，开启时只破坏这些"可破坏掩体"材质，避免误拆建筑。 */
    private static final Set<Material> SOFT_COVER = EnumSet.of(
            Material.OAK_LEAVES, Material.SPRUCE_LEAVES, Material.BIRCH_LEAVES, Material.JUNGLE_LEAVES,
            Material.ACACIA_LEAVES, Material.DARK_OAK_LEAVES, Material.MANGROVE_LEAVES, Material.CHERRY_LEAVES,
            Material.GLASS, Material.GLASS_PANE, Material.OAK_PLANKS, Material.SPRUCE_PLANKS,
            Material.BIRCH_PLANKS, Material.JUNGLE_PLANKS, Material.ACACIA_PLANKS, Material.DARK_OAK_PLANKS);

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Settings> settings = new HashMap<>();
    /** 是否在每次判定前清零目标的受伤无敌帧（否则 10 次判定会被原版吞掉大半）。 */
    private boolean zeroInvulnerabilityTicks = true;

    public HinaSkill(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "hina";
    }

    @Override
    public String displayName() {
        return "Sorasaki Hina - Denouement: Ishbosheth";
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills.hina.cooldown-seconds", 75);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills.hina.require-gun", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            // 没有 GunSystem 就没有弩与弹药体系，放行。
            return null;
        }
        if (!plugin.guns().isHolding(player, weaponId())) {
            return "Requires The End: Destroyer in hand";
        }
        int cost = plugin.getConfig().getInt("skills.hina.ammo-stack-cost", 64);
        if (cost > 0 && !plugin.guns().hasAmmoStack(player, weaponId(), cost)) {
            return "Requires " + cost + "x " + plugin.guns().bulletName(weaponId());
        }
        return null;
    }

    @Override
    public void begin(Cast cast) {
        Player player = cast.player();
        Settings config = Settings.load(plugin);
        settings.put(player.getUniqueId(), config);
        this.zeroInvulnerabilityTicks = config.zeroInvulnerability;

        // 释放即消耗一组对应弹药；denyReason 已保证数量足够，这里只是真正扣除。
        if (config.ammoStackCost > 0 && plugin.guns() != null && plugin.guns().isAvailable()) {
            plugin.guns().consumeAmmoStack(player, weaponId(), config.ammoStackCost);
        }

        plugin.animation().begin(player, id());
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9F, 0.55F);
        player.sendActionBar(Component.text(config.title, NamedTextColor.LIGHT_PURPLE));
        HinaEffects.footRing(player, 0.6D);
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
        if (afterCharge < config.aimTicks) {
            aim(player, tick, afterCharge, config);
            return true;
        }
        int afterAim = afterCharge - config.aimTicks;
        if (afterAim < config.barrageTicks) {
            barrage(player, tick, afterAim, config);
            return true;
        }
        int afterBarrage = afterAim - config.barrageTicks;
        if (afterBarrage < config.finalTicks) {
            finale(player, tick, afterBarrage, config);
            return true;
        }
        recover(player, tick, afterBarrage - config.finalTicks, config);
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

    private void charge(Player player, int tick, Settings config) {
        double progress = (double) tick / Math.max(1, config.chargeTicks);
        double spin = tick * 0.12D;
        HinaEffects.halo(player, spin, 0.4D + 0.6D * progress);
        HinaEffects.wings(player, spin, progress * 0.55D);
        HinaEffects.aura(player, spin, 0.45D);
        if (tick % 6 == 0) {
            HinaEffects.footRing(player, 0.5D + progress * 1.1D);
        }
        if (tick % 5 == 0) {
            HinaEffects.groundShockwave(player.getLocation(),
                    (1.0D + progress * 2.2D) * config.intensity, tick);
        }
        if (tick % 4 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.55F, 0.6F + tick * 0.012F);
        }
        if (tick == 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.55F, 1.5F);
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.35F, 0.7F);
            HinaEffects.groundShockwave(player.getLocation(), 3.0D * config.intensity, 0);
        }
    }

    private void aim(Player player, int tick, int phaseTick, Settings config) {
        double spin = tick * 0.2D;
        HinaEffects.halo(player, spin, 1.0D);
        HinaEffects.wings(player, spin, 1.0D);
        HinaEffects.aura(player, spin, 0.6D);
        HinaEffects.converge(player);
        if (phaseTick == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8F, 1.2F);
        }
        if (phaseTick % 3 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5F, 1.2F + phaseTick * 0.05F);
        }
    }

    private void barrage(Player player, int tick, int phaseTick, Settings config) {
        HinaEffects.halo(player, tick * 0.25D, 1.0D);
        HinaEffects.wings(player, tick * 0.25D, 1.0D);
        HinaEffects.aura(player, tick * 0.25D, 0.75D);

        double progress = (double) phaseTick / Math.max(1, config.barrageTicks);
        double sweep = (progress * 2.0D - 1.0D) * config.sweepDegrees;
        Vector direction = rotateYaw(player.getLocation().getDirection(), sweep);
        int rays = (int) Math.max(3.0D, Math.round(6.0D * config.intensity));
        HinaEffects.volley(player, direction, config.fanLength, config.fanHalfAngle, rays);

        if (phaseTick % 2 == 0) {
            HinaEffects.muzzleFlash(player);
            player.playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.35F, 1.35F);
        }

        int hits = Math.max(1, config.hits);
        int interval = Math.max(1, config.barrageTicks / hits);
        if (phaseTick % interval != 0) {
            return;
        }
        // 每次命中判定都在扇形内重新取点：表现"后进入扇形的目标也会被打到"。
        for (int i = 0; i < 4; i++) {
            Location impact = HinaEffects.fanPoint(player, config.fanLength, config.fanHalfAngle);
            HinaEffects.impact(impact, 1.3D * config.intensity, phaseTick);
            HinaEffects.groundShockwave(impact, 1.2D * config.intensity, phaseTick + i * 3);
            if (config.lightning && i == 0) {
                HinaEffects.lightningAt(impact);
            }
            if (config.breakCover) {
                breakCover(impact);
            }
        }
        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.45F, 0.65F);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 0.35F, 1.4F);
        plugin.animation().impact(player, (float) Math.min(1.5D, config.intensity));

        if (config.noDamage) {
            return;
        }
        damageFan(player, config.hitDamage, config.fanLength, config.fanHalfAngle, config.knockback);
    }

    private void finale(Player player, int tick, int phaseTick, Settings config) {
        double progress = (double) (phaseTick + 1) / Math.max(1, config.finalTicks);
        Location center = player.getLocation().add(0.0D, 1.0D, 0.0D);
        HinaEffects.burst(center, config.finalRadius, progress);
        HinaEffects.pillar(player.getLocation(), 4.5D, tick);
        HinaEffects.groundShockwave(player.getLocation(), config.finalRadius * progress * config.intensity, tick);
        HinaEffects.halo(player, tick * 0.35D, 1.0D);
        HinaEffects.wings(player, tick * 0.35D, 1.0D);
        if (phaseTick == 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 0.55F);
            player.playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0F, 0.7F);
            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.5F, 0.8F);
            plugin.animation().impact(player, 1.6F);
            if (config.lightning) {
                for (int i = 0; i < 5; i++) {
                    HinaEffects.lightningAt(HinaEffects.fanPoint(player, config.fanLength, config.fanHalfAngle));
                }
            }
            if (!config.noDamage) {
                damageFan(player, config.finalDamage, config.fanLength, config.fanHalfAngle, config.knockback * 1.4D);
            }
            for (int i = 0; i < 6; i++) {
                HinaEffects.impact(HinaEffects.fanPoint(player, config.fanLength, config.fanHalfAngle),
                        1.7D * config.intensity, tick);
            }
        }
    }

    private void recover(Player player, int tick, int phaseTick, Settings config) {
        double fade = 1.0D - (double) phaseTick / Math.max(1, config.recoverTicks);
        HinaEffects.halo(player, tick * 0.1D, fade * 0.9D);
        HinaEffects.wings(player, tick * 0.1D, fade * 0.6D);
        HinaEffects.aura(player, tick * 0.1D, fade * 0.45D);
        if (phaseTick == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.7F, 0.8F);
        }
        if (phaseTick == config.recoverTicks - 1) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.6F, 0.9F);
        }
    }

    // ------------------------------------------------------------------
    // 伤害与掩体
    // ------------------------------------------------------------------

    private void damageFan(Player player, double damage, double length, double halfAngle, double knockback) {
        if (damage <= 0.0D) {
            return;
        }
        Vector look = player.getLocation().getDirection().setY(0.0D);
        if (look.lengthSquared() < 1.0E-4D) {
            return;
        }
        look.normalize();
        double cosLimit = Math.cos(Math.toRadians(halfAngle));
        Location origin = player.getLocation();
        for (Entity candidate : origin.getWorld().getNearbyEntities(origin, length + 2.0D, 6.0D, length + 2.0D,
                entity -> entity instanceof LivingEntity
                        && !(entity instanceof org.bukkit.entity.ArmorStand)
                        && !entity.equals(player))) {
            if (!(candidate instanceof LivingEntity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) candidate;
            if (target.isDead() || !target.isValid() || target instanceof org.bukkit.entity.ArmorStand) {
                continue;
            }
            if (target instanceof Player && ((Player) target).getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            Vector offset = target.getLocation().toVector().subtract(origin.toVector());
            if (Math.abs(offset.getY()) > 5.0D) {
                continue;
            }
            offset.setY(0.0D);
            if (offset.lengthSquared() < 0.04D) {
                continue;
            }
            if (look.dot(offset.normalize()) < cosLimit) {
                continue;
            }
            // 1.20.1 的受伤无敌帧是 10t，而本技能每 6t 判定一次；
            // 不清零会让第 2 次之后的命中被原版吃掉。
            if (zeroInvulnerabilityTicks) {
                target.setNoDamageTicks(0);
            }
            target.damage(damage, player);
            push(target, origin, knockback);
        }
    }

    private void push(LivingEntity target, Location origin, double strength) {
        if (strength <= 0.0D) {
            return;
        }
        Vector away = target.getLocation().toVector().subtract(origin.toVector());
        away.setY(0.0D);
        if (away.lengthSquared() < 1.0E-4D) {
            return;
        }
        away.normalize().multiply(strength).setY(0.2D);
        target.setVelocity(target.getVelocity().add(away));
    }

    private void breakCover(Location impact) {
        Block block = impact.getBlock();
        if (SOFT_COVER.contains(block.getType())) {
            block.breakNaturally();
        }
    }

    /** 把水平朝向绕 Y 轴旋转指定角度（度），用于枪口横扫。 */
    private static Vector rotateYaw(Vector direction, double degrees) {
        double radians = Math.toRadians(degrees);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double x = direction.getX() * cos - direction.getZ() * sin;
        double z = direction.getX() * sin + direction.getZ() * cos;
        return new Vector(x, direction.getY(), z);
    }

    // ------------------------------------------------------------------
    // 配置快照
    // ------------------------------------------------------------------

    /** 一次释放使用的配置快照，避免每 tick 反复读 config。 */
    private static final class Settings {
        final String title;
        final String subtitle;
        final int chargeTicks;
        final int aimTicks;
        final int barrageTicks;
        final int finalTicks;
        final int recoverTicks;
        final int hits;
        final double hitDamage;
        final double fanLength;
        final double fanHalfAngle;
        final double sweepDegrees;
        final double finalDamage;
        final double finalRadius;
        final double knockback;
        final boolean noDamage;
        /** true = 每次判定前清零受伤无敌帧，保证 10 次命中都真正结算。 */
        final boolean zeroInvulnerability;
        final boolean breakCover;
        /** 演出强度倍率：同时放大弹幕密度、冲击波半径与光柱高度。 */
        final double intensity;
        /** 落点是否附带纯视觉闪电。 */
        final boolean lightning;
        /** 释放一次消耗的对应弹药数量（一组 = 64）；0 = 不消耗。 */
        final int ammoStackCost;

        private Settings(BlueArchiveSkills plugin) {
            var config = plugin.getConfig();
            String path = "skills.hina.";
            this.title = config.getString(path + "title", "Denouement: Ishbosheth");
            this.subtitle = config.getString(path + "subtitle", "Sorasaki Hina");
            this.chargeTicks = Math.max(1, config.getInt(path + "charge-ticks", 24));
            this.aimTicks = Math.max(1, config.getInt(path + "aim-ticks", 12));
            this.barrageTicks = Math.max(1, config.getInt(path + "barrage-ticks", 60));
            this.finalTicks = Math.max(1, config.getInt(path + "final-ticks", 12));
            this.recoverTicks = Math.max(1, config.getInt(path + "recover-ticks", 12));
            this.hits = Math.max(1, config.getInt(path + "hits", 10));
            this.hitDamage = config.getDouble(path + "hit-damage", 12.0D);
            this.fanLength = config.getDouble(path + "fan-length", 20.0D);
            this.fanHalfAngle = config.getDouble(path + "fan-half-angle", 25.0D);
            this.sweepDegrees = config.getDouble(path + "sweep-degrees", 25.0D);
            this.finalDamage = config.getDouble(path + "final-damage", 60.0D);
            this.finalRadius = config.getDouble(path + "final-radius", 6.0D);
            this.knockback = config.getDouble(path + "knockback", 0.45D);
            this.noDamage = config.getBoolean(path + "no-damage", false);
            this.zeroInvulnerability = config.getBoolean(path + "zero-invulnerability", true);
            this.breakCover = config.getBoolean(path + "break-cover", false);
            this.intensity = Math.max(0.5D, Math.min(2.0D, config.getDouble(path + "intensity", 1.0D)));
            this.lightning = config.getBoolean(path + "lightning", true);
            this.ammoStackCost = Math.max(0, config.getInt(path + "ammo-stack-cost", 64));
        }

        static Settings load(BlueArchiveSkills plugin) {
            return new Settings(plugin);
        }

        int total() {
            return chargeTicks + aimTicks + barrageTicks + finalTicks + recoverTicks;
        }

        double intensity(int tick) {
            if (tick < chargeTicks) {
                return 0.3D + 0.25D * tick / Math.max(1, chargeTicks);
            }
            if (tick < chargeTicks + aimTicks) {
                return 0.65D;
            }
            if (tick < chargeTicks + aimTicks + barrageTicks) {
                return 0.95D;
            }
            if (tick < chargeTicks + aimTicks + barrageTicks + finalTicks) {
                return 1.0D;
            }
            int recoverTick = tick - (chargeTicks + aimTicks + barrageTicks + finalTicks);
            return Math.max(0.0D, 1.0D - (double) recoverTick / Math.max(1, recoverTicks));
        }
    }
}
