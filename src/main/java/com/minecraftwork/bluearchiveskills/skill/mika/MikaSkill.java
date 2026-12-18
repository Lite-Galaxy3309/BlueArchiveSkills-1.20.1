package com.minecraftwork.bluearchiveskills.skill.mika;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Cast;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 聖園ミカ 必杀技「Kyrie Eleison」。
 *
 * <p>原作：COST 6，延迟约 3.6 秒后在圆形范围内引爆，造成 810%~1540%
 * 攻击力伤害；伤害按目标<b>当前生命值</b>再乘 1~2 倍（血越满倍率越高）。</p>
 *
 * <p>实现：蓄力 72 tick（3.6s）期间天使翼展开、圣环旋转、目标点光柱聚集；
 * 引爆时对半径 7 内敌人结算伤害，并按目标当前 HP 比例放大（上限 1.8 倍）。</p>
 */
public final class MikaSkill implements Skill {

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Settings> settings = new HashMap<>();

    public MikaSkill(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "mika";
    }

    @Override
    public String displayName() {
        return "Misono Mika - Kyrie Eleison";
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills.mika.cooldown-seconds", 80);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills.mika.require-gun", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            return null;
        }
        if (!plugin.guns().isHolding(player, weaponId())) {
            return "Requires Quis ut Deus in hand";
        }
        int cost = plugin.getConfig().getInt("skills.mika.ammo-stack-cost", 32);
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
        if (config.ammoStackCost > 0 && plugin.guns() != null && plugin.guns().isAvailable()) {
            plugin.guns().consumeAmmoStack(player, weaponId(), config.ammoStackCost);
        }
        plugin.animation().begin(player, id());
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.9F, 0.7F);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5F, 1.6F);
        player.sendActionBar(Component.text(config.title, NamedTextColor.LIGHT_PURPLE));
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
        if (afterCharge < config.detonateTicks) {
            detonate(player, tick, afterCharge, config);
            return true;
        }
        MikaEffects.feathers(config.target(player), config.radius, tick);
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
        MikaEffects.halo(player, tick * 0.18D, 0.4D + 0.6D * progress);
        MikaEffects.wings(player, tick * 0.12D, progress);
        MikaEffects.charging(player, tick, progress);
        MikaEffects.pillar(config.target(player), 5.0D * progress, tick);
        if (tick % 6 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.5F, (float) (0.8D + progress));
        }
        if (tick == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8F, 1.2F);
        }
    }

    private void detonate(Player player, int tick, int phaseTick, Settings config) {
        Location target = config.target(player);
        double progress = (double) (phaseTick + 1) / Math.max(1, config.detonateTicks);
        MikaEffects.detonation(target, config.radius, progress);
        MikaEffects.wings(player, tick * 0.2D, 1.0D);
        MikaEffects.halo(player, tick * 0.25D, 1.0D);
        if (phaseTick != 0) {
            return;
        }
        player.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 0.6F);
        player.playSound(target, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9F, 0.7F);
        player.playSound(target, Sound.ITEM_TRIDENT_THUNDER, 0.8F, 0.6F);
        plugin.animation().impact(player, 1.6F);
        if (!config.noDamage) {
            damage(player, target, config);
        }
    }

    private void damage(Player player, Location center, Settings config) {
        for (Entity candidate : center.getWorld().getNearbyEntities(center, config.radius, 6.0D, config.radius,
                entity -> entity instanceof LivingEntity
                        && !(entity instanceof ArmorStand)
                        && !entity.equals(player))) {
            if (!(candidate instanceof LivingEntity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) candidate;
            if (target.isDead() || !target.isValid()) {
                continue;
            }
            if (target instanceof Player && ((Player) target).getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            double hpRatio = 1.0D;
            var maxHealth = target.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
            if (maxHealth != null && maxHealth.getValue() > 0.0D) {
                hpRatio = Math.max(0.0D, Math.min(1.0D, target.getHealth() / maxHealth.getValue()));
            }
            // 原作：目标当前 HP 越高，倍率越高（1x ~ 2x）。这里上限 1.8x，避免满血秒杀。
            double multiplier = 1.0D + (config.maxMultiplier - 1.0D) * (config.hpScaling ? hpRatio : 1.0D);
            target.setNoDamageTicks(0);
            target.damage(config.damage * multiplier, player);
        }
    }

    // ------------------------------------------------------------------
    // 配置
    // ------------------------------------------------------------------

    private static final class Settings {
        final String title;
        final int chargeTicks;
        final int detonateTicks;
        final int recoverTicks;
        final double radius;
        final double range;
        final double damage;
        final double maxMultiplier;
        final boolean hpScaling;
        final boolean noDamage;
        final int ammoStackCost;

        private Settings(BlueArchiveSkills plugin) {
            var config = plugin.getConfig();
            String path = "skills.mika.";
            this.title = config.getString(path + "title", "Kyrie Eleison");
            this.chargeTicks = Math.max(1, config.getInt(path + "charge-ticks", 72));
            this.detonateTicks = Math.max(1, config.getInt(path + "detonate-ticks", 20));
            this.recoverTicks = Math.max(1, config.getInt(path + "recover-ticks", 20));
            this.radius = Math.max(1.0D, config.getDouble(path + "radius", 7.0D));
            this.range = Math.max(4.0D, config.getDouble(path + "range", 20.0D));
            this.damage = config.getDouble(path + "damage", 260.0D);
            this.maxMultiplier = Math.max(1.0D, config.getDouble(path + "max-multiplier", 1.8D));
            this.hpScaling = config.getBoolean(path + "hp-scaling", true);
            this.noDamage = config.getBoolean(path + "no-damage", false);
            this.ammoStackCost = Math.max(0, config.getInt(path + "ammo-stack-cost", 32));
        }

        static Settings load(BlueArchiveSkills plugin) {
            return new Settings(plugin);
        }

        Location target(Player player) {
            return MikaEffects.target(player, range);
        }

        int total() {
            return chargeTicks + detonateTicks + recoverTicks;
        }

        double intensity(int tick) {
            if (tick < chargeTicks) {
                return 0.35D + 0.6D * tick / Math.max(1, chargeTicks);
            }
            if (tick < chargeTicks + detonateTicks) {
                return 1.0D;
            }
            return 0.4D;
        }
    }
}
