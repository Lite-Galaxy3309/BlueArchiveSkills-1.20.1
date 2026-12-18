package com.minecraftwork.bluearchiveskills.skill.buff;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Cast;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * A reusable "damage + buff" EX skill for the second character batch.
 *
 * <p>原作里这类 EX 的共同点是：先打出一段伤害，再给自身/附近队友上增益。
 * 这里用同一套时间轴实现：蓄力 → 命中结算（伤害 + buff）→ 收尾。
 * 具体学生只在 config.yml 里配置伤害、范围、颜色、buff 列表。</p>
 */
public final class CombatBuffSkill implements Skill {

    private final BlueArchiveSkills plugin;
    private final String id;
    private final String displayName;
    private final String defaultTitle;
    private final int defaultCooldown;
    private final String defaultColor;
    private final Map<UUID, Settings> settings = new HashMap<>();
    private final Map<UUID, Location> impactPoints = new HashMap<>();

    public CombatBuffSkill(BlueArchiveSkills plugin, String id, String displayName,
                           String defaultTitle, int defaultCooldown, String defaultColor) {
        this.plugin = plugin;
        this.id = id;
        this.displayName = displayName;
        this.defaultTitle = defaultTitle;
        this.defaultCooldown = defaultCooldown;
        this.defaultColor = defaultColor;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills." + id + ".cooldown-seconds", defaultCooldown);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills." + id + ".require-gun", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            return null;
        }
        if (!plugin.guns().isHolding(player, weaponId())) {
            return "Requires " + displayName + "'s weapon in hand";
        }
        int cost = plugin.getConfig().getInt("skills." + id + ".ammo-stack-cost", 16);
        if (cost > 0 && !plugin.guns().hasAmmoStack(player, weaponId(), cost)) {
            return "Requires " + cost + "x " + plugin.guns().bulletName(weaponId());
        }
        return null;
    }

    @Override
    public void begin(Cast cast) {
        Player player = cast.player();
        Settings config = Settings.load(plugin, id, defaultTitle, defaultColor);
        settings.put(player.getUniqueId(), config);
        impactPoints.put(player.getUniqueId(), impactPoint(player, config));
        if (config.ammoStackCost > 0 && plugin.guns() != null && plugin.guns().isAvailable()) {
            plugin.guns().consumeAmmoStack(player, weaponId(), config.ammoStackCost);
        }
        plugin.animation().begin(player, id);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9F, 1.2F);
        player.sendActionBar(Component.text(config.title, NamedTextColor.AQUA));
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
        Location point = impactPoints.getOrDefault(player.getUniqueId(), player.getLocation());
        if (tick < config.chargeTicks) {
            charge(player, tick, point, config);
            return true;
        }
        if (tick == config.chargeTicks) {
            impact(player, point, config);
            return true;
        }
        recover(player, tick, point, config);
        return true;
    }

    @Override
    public void finished(Cast cast) {
        Player player = cast.player();
        settings.remove(player.getUniqueId());
        impactPoints.remove(player.getUniqueId());
        plugin.animation().end(player);
        plugin.skills().finished(player);
    }

    // ------------------------------------------------------------------
    // 表现与结算
    // ------------------------------------------------------------------

    private void charge(Player player, int tick, Location point, Settings config) {
        BuffSkillEffects.charge(player, tick, id, point, config.radius, config.color, config.chargeTicks);
    }

    private void impact(Player player, Location point, Settings config) {
        BuffSkillEffects.impact(player, point, id, config.radius, config.color);
        plugin.animation().impact(player, 1.3F);
        if (!config.noDamage) {
            damage(player, point, config);
        }
        applyBuffs(player, config);
    }

    private void recover(Player player, int tick, Location point, Settings config) {
        BuffSkillEffects.recover(player, tick, id, point, config.radius, config.color);
    }

    private Location impactPoint(Player player, Settings config) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        LivingEntity target = findTarget(player, eye, direction, config.range);
        if (target != null) {
            return target.getLocation().clone().add(0, target.getHeight() * 0.5D, 0);
        }
        RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, direction, config.range);
        if (hit != null && hit.getHitPosition() != null) {
            return hit.getHitPosition().toLocation(eye.getWorld());
        }
        return eye.clone().add(direction.multiply(config.range));
    }

    private LivingEntity findTarget(Player player, Location eye, Vector direction, double range) {
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : player.getWorld().getNearbyEntities(eye, range, range, range)) {
            if (!(entity instanceof LivingEntity living) || living.equals(player)
                    || living instanceof ArmorStand || living.isDead() || !living.isValid()) {
                continue;
            }
            if (living instanceof Player other && other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            Vector to = living.getLocation().add(0, living.getHeight() * 0.5D, 0)
                    .toVector().subtract(eye.toVector());
            double distance = to.length();
            if (distance < 0.5D || distance > range) {
                continue;
            }
            if (to.normalize().dot(direction) < 0.86D) {
                continue;
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                best = living;
            }
        }
        return best;
    }

    private void damage(Player player, Location center, Settings config) {
        for (Entity candidate : player.getWorld().getNearbyEntities(center,
                config.radius, 4.0D, config.radius,
                entity -> entity instanceof LivingEntity
                        && !(entity instanceof ArmorStand)
                        && !entity.equals(player))) {
            if (!(candidate instanceof LivingEntity target)
                    || target.isDead() || !target.isValid()) {
                continue;
            }
            if (target instanceof Player other && other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            target.setNoDamageTicks(0);
            target.damage(config.damage, player);
            if (config.knockback > 0.0D) {
                Vector push = target.getLocation().toVector().subtract(center.toVector());
                if (push.lengthSquared() < 0.01D) {
                    push = new Vector(0, 1, 0);
                }
                push.normalize().multiply(config.knockback).setY(0.3D);
                target.setVelocity(target.getVelocity().add(push));
            }
        }
    }

    private void applyBuffs(Player caster, Settings config) {
        if (config.buffs.isEmpty()) {
            return;
        }
        List<Player> targets = new ArrayList<>();
        targets.add(caster);
        for (Entity entity : caster.getWorld().getNearbyEntities(caster.getLocation(),
                config.buffRadius, config.buffRadius, config.buffRadius)) {
            if (entity instanceof Player player && !player.equals(caster)
                    && player.getGameMode() != GameMode.SPECTATOR) {
                targets.add(player);
            }
        }
        for (Player player : targets) {
            for (Buff buff : config.buffs) {
                player.addPotionEffect(new PotionEffect(buff.type, buff.seconds * 20,
                        buff.level - 1, false, true, true));
            }
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5F, 1.6F);
            player.sendActionBar(Component.text("EX buff: " + config.title, NamedTextColor.AQUA));
        }
    }

    // ------------------------------------------------------------------
    // 配置
    // ------------------------------------------------------------------

    private record Buff(PotionEffectType type, int level, int seconds) {
    }

    private static final class Settings {
        final String title;
        final int chargeTicks;
        final int recoverTicks;
        final double range;
        final double radius;
        final double buffRadius;
        final double damage;
        final double knockback;
        final boolean noDamage;
        final int ammoStackCost;
        final Color color;
        final List<Buff> buffs;

        private Settings(BlueArchiveSkills plugin, String id, String defaultTitle, String defaultColor) {
            var config = plugin.getConfig();
            String path = "skills." + id + ".";
            this.title = config.getString(path + "title", defaultTitle);
            this.chargeTicks = Math.max(1, config.getInt(path + "charge-ticks", 18));
            this.recoverTicks = Math.max(1, config.getInt(path + "recover-ticks", 12));
            this.range = Math.max(4.0D, config.getDouble(path + "range", 24.0D));
            this.radius = Math.max(1.0D, config.getDouble(path + "radius", 5.0D));
            this.buffRadius = Math.max(1.0D, config.getDouble(path + "buff-radius", 8.0D));
            this.damage = Math.max(0.0D, config.getDouble(path + "damage", 90.0D));
            this.knockback = Math.max(0.0D, config.getDouble(path + "knockback", 0.25D));
            this.noDamage = config.getBoolean(path + "no-damage", false);
            this.ammoStackCost = Math.max(0, config.getInt(path + "ammo-stack-cost", 16));
            this.color = parseColor(config.getString(path + "particle-color", defaultColor));
            this.buffs = new ArrayList<>();
            for (Map<?, ?> raw : config.getMapList(path + "buffs")) {
                Object typeValue = raw.get("type");
                if (typeValue == null) {
                    continue;
                }
                PotionEffectType type = PotionEffectType.getByName(
                        String.valueOf(typeValue).toUpperCase(Locale.ROOT));
                if (type == null) {
                    plugin.getLogger().warning("Unknown buff type for skill " + id + ": " + typeValue);
                    continue;
                }
                int level = Math.max(1, asInt(raw.get("level"), 1));
                int seconds = Math.max(1, asInt(raw.get("seconds"), 6));
                this.buffs.add(new Buff(type, level, seconds));
            }
            if (this.buffs.isEmpty()) {
                applyDefaultBuffs(id);
            }
        }

        private void applyDefaultBuffs(String id) {
            switch (id) {
                case "shiroko" -> {
                    buffs.add(new Buff(PotionEffectType.SPEED, 2, 8));
                    buffs.add(new Buff(PotionEffectType.REGENERATION, 1, 6));
                }
                case "serika" -> {
                    buffs.add(new Buff(PotionEffectType.SPEED, 2, 6));
                    buffs.add(new Buff(PotionEffectType.DAMAGE_RESISTANCE, 1, 8));
                }
                case "mutsuki" -> {
                    buffs.add(new Buff(PotionEffectType.SPEED, 1, 8));
                    buffs.add(new Buff(PotionEffectType.ABSORPTION, 1, 10));
                }
                case "hoshino" -> {
                    buffs.add(new Buff(PotionEffectType.DAMAGE_RESISTANCE, 2, 10));
                    buffs.add(new Buff(PotionEffectType.ABSORPTION, 2, 8));
                }
                case "wakamo" -> {
                    buffs.add(new Buff(PotionEffectType.SPEED, 2, 8));
                    buffs.add(new Buff(PotionEffectType.REGENERATION, 2, 6));
                }
                case "cherino" -> {
                    buffs.add(new Buff(PotionEffectType.DAMAGE_RESISTANCE, 2, 10));
                    buffs.add(new Buff(PotionEffectType.ABSORPTION, 2, 8));
                }
                case "shun" -> {
                    buffs.add(new Buff(PotionEffectType.SPEED, 2, 8));
                    buffs.add(new Buff(PotionEffectType.DAMAGE_RESISTANCE, 1, 6));
                }
                default -> {
                }
            }
        }

        static Settings load(BlueArchiveSkills plugin, String id, String title, String color) {
            return new Settings(plugin, id, title, color);
        }

        int total() {
            return chargeTicks + recoverTicks + 1;
        }

        double intensity(int tick) {
            if (tick < chargeTicks) {
                return 0.35D + 0.6D * tick / Math.max(1, chargeTicks);
            }
            if (tick == chargeTicks) {
                return 1.0D;
            }
            return 0.3D;
        }

        private static int asInt(Object value, int fallback) {
            return value instanceof Number number ? number.intValue() : fallback;
        }

        private static Color parseColor(String value) {
            try {
                String hex = value == null ? "" : value.replace("#", "").trim();
                return Color.fromRGB(Integer.parseInt(hex, 16));
            } catch (RuntimeException exception) {
                return Color.fromRGB(0x66CCFF);
            }
        }
    }
}
