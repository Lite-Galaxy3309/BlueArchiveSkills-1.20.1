package com.minecraftwork.bluearchiveskills.skill.nagisa;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Cast;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 桐藤ナギサ 必杀技「Time On Target」。
 *
 * <p>原作要点与实现对应：</p>
 * <ul>
 *   <li><b>圆形范围、20 次命中</b>：每次命中都是一发炮弹，伤害被拆成 20 段，
 *       对应原作"多段小伤害"（用于破盾、破「每次只吃 1 点伤害」的条件）。</li>
 *   <li><b>对轻甲目标减防</b>：首次命中时给范围内目标挂上 15 秒的破甲，
 *       后续命中对其额外增伤，并显示头顶金色碎裂粒子。</li>
 *   <li><b>茶会与炮击同框</b>：施法时脚下白金色茶会圆环 + 茶杯热气，
 *       身后一排榴弹炮开火，炮弹从高空落到目标圈里。</li>
 *   <li><b>Special 位</b>：她本人不移动、不冲锋，全程站桩。</li>
 * </ul>
 *
 * <p>时间轴默认 20 + 10 + 40 + 20 = 90 tick（4.5 秒）。</p>
 */
public final class NagisaSkill implements Skill {

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Settings> settings = new HashMap<>();
    /** 目标 ID → 破甲结束的服务器 tick。 */
    private final Map<UUID, Integer> armorBroken = new HashMap<>();

    public NagisaSkill(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "nagisa";
    }

    @Override
    public String displayName() {
        return "Kirifuji Nagisa - Time On Target";
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills.nagisa.cooldown-seconds", 60);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills.nagisa.require-gun", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            return null;
        }
        if (!plugin.guns().isHolding(player, weaponId())) {
            return "Requires Royal Blend in hand";
        }
        int cost = plugin.getConfig().getInt("skills.nagisa.ammo-stack-cost", 16);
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
        // 选点模式给出的固定落点（没有选点则用视线方块）
        config.lockedTarget = plugin.targeting().pending(player, id());
        if (config.ammoStackCost > 0 && plugin.guns() != null && plugin.guns().isAvailable()) {
            plugin.guns().consumeAmmoStack(player, weaponId(), config.ammoStackCost);
        }
        plugin.animation().begin(player, id());
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 0.8F, 1.2F);
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.9F, 1.4F);
        player.sendActionBar(Component.text(config.title, NamedTextColor.GOLD));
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

        if (tick < config.castTicks) {
            casting(player, tick, config);
            return true;
        }
        int afterCast = tick - config.castTicks;
        if (afterCast < config.aimTicks) {
            aiming(player, tick, afterCast, config);
            return true;
        }
        int afterAim = afterCast - config.aimTicks;
        if (afterAim < config.barrageTicks) {
            barrage(player, tick, afterAim, config);
            return true;
        }
        coda(player, tick, afterAim - config.barrageTicks, config);
        return true;
    }

    @Override
    public void finished(Cast cast) {
        Player player = cast.player();
        settings.remove(player.getUniqueId());
        armorBroken.clear();
        plugin.animation().end(player);
        plugin.skills().finished(player);
    }

    // ------------------------------------------------------------------
    // 阶段
    // ------------------------------------------------------------------

    private void casting(Player player, int tick, Settings config) {
        double progress = (double) tick / Math.max(1, config.castTicks);
        NagisaEffects.teacup(player);
        NagisaEffects.teaTable(player, tick * 0.05D, 1.4D + progress * 1.2D, 0.4D + progress * 0.6D);
        if (tick % 5 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5F, (float) (1.5D + progress * 0.4D));
        }
    }

    private void aiming(Player player, int tick, int phaseTick, Settings config) {
        Location target = config.target(player.getUniqueId(), player);
        NagisaEffects.teaTable(player, tick * 0.08D, 2.6D, 1.0D);
        NagisaEffects.targetCircle(target, config.radius, tick);
        NagisaEffects.skyBeam(target, config.radius, tick);
        NagisaEffects.howitzers(player, tick * 0.1D, tick);
        if (phaseTick == 0) {
            player.playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.7F, 0.8F);
            player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.6F, 0.6F);
            player.playSound(player.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.6F, 0.7F);
        }
    }

    private void barrage(Player player, int tick, int phaseTick, Settings config) {
        NagisaEffects.teaTable(player, tick * 0.1D, 2.8D, 1.0D);
        NagisaEffects.howitzers(player, tick * 0.1D, tick);
        Location target = config.target(player.getUniqueId(), player);
        NagisaEffects.targetCircle(target, config.radius, tick);
        NagisaEffects.skyBeam(target, config.radius, tick);

        // 20 次命中：每 2 tick 一发，视觉上是"同时弹着"的连续落点。
        if (phaseTick % 2 != 0) {
            return;
        }
        int hitIndex = phaseTick / 2;
        Location impact = randomInCircle(target, config.radius);
        NagisaEffects.shellFall(impact, tick, 16.0D);
        NagisaEffects.impact(impact, 1.6D);
        if (hitIndex % 4 == 0) {
            NagisaEffects.shockRing(impact, 2.4D, tick);
        }
        player.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 0.55F, 1.15F);
        plugin.animation().impact(player, 0.8F);

        // 最后一发做齐射收尾：最大爆炸 + 花瓣雨 + 全屏型音效
        if (hitIndex == config.hits - 1) {
            NagisaEffects.finaleSalute(target, config.radius);
            player.playSound(impact, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 0.6F);
            player.playSound(impact, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7F, 0.8F);
            plugin.animation().impact(player, 1.6F);
        }

        if (hitIndex == 0) {
            applyArmorBreak(player, target, config);
        }
        if (!config.noDamage) {
            damageCircle(player, target, config.radius, config.hitDamage, config.knockback, config);
        }
    }

    private void coda(Player player, int tick, int phaseTick, Settings config) {
        Location target = config.target(player.getUniqueId(), player);
        NagisaEffects.coda(target, config.radius, phaseTick);
        NagisaEffects.teacup(player);
        if (phaseTick == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6F, 1.2F);
            player.playSound(player.getLocation(), Sound.ITEM_BUCKET_EMPTY, 0.5F, 1.6F);
        }
    }

    // ------------------------------------------------------------------
    // 破甲与伤害
    // ------------------------------------------------------------------

    private void applyArmorBreak(Player player, Location center, Settings config) {
        int durationTicks = config.armorBreakSeconds * 20;
        int until = plugin.getServer().getCurrentTick() + durationTicks;
        for (Entity candidate : center.getWorld().getNearbyEntities(center, config.radius, 3.0D, config.radius,
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !entity.equals(player))) {
            if (!(candidate instanceof LivingEntity)) {
                continue;
            }
            LivingEntity target = (LivingEntity) candidate;
            if (target instanceof Player && ((Player) target).getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (config.lightArmorOnly && !isLightArmor(target)) {
                continue;
            }
            armorBroken.put(target.getUniqueId(), until);
            target.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, durationTicks, 0, false, true, true));
            NagisaEffects.armorBreak(target);
        }
    }

    /** 轻甲判定：护甲值低于阈值视作"轻装甲"（原版没有护甲类型，用护甲值近似）。 */
    private static boolean isLightArmor(LivingEntity target) {
        var attribute = target.getAttribute(Attribute.GENERIC_ARMOR);
        return attribute == null || attribute.getValue() < 10.0D;
    }

    private void damageCircle(Player player, Location center, double radius, double damage, double knockback, Settings config) {
        if (damage <= 0.0D) {
            return;
        }
        int now = plugin.getServer().getCurrentTick();
        for (Entity candidate : center.getWorld().getNearbyEntities(center, radius, 3.0D, radius,
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !entity.equals(player))) {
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
            if (horizontalDistanceSquared(target.getLocation(), center) > radius * radius) {
                continue;
            }
            Integer until = armorBroken.get(target.getUniqueId());
            double amount = damage;
            if (until != null && until >= now) {
                amount *= config.armorBreakDamageBonus;
            }
            // 20 段伤害必须绕开原版 10t 无敌帧，否则只会结算 1~2 段。
            target.setNoDamageTicks(0);
            target.damage(amount, player);
            push(target, center, knockback);
        }
    }

    private static double horizontalDistanceSquared(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static void push(LivingEntity target, Location center, double strength) {
        if (strength <= 0.0D) {
            return;
        }
        Vector away = target.getLocation().toVector().subtract(center.toVector());
        away.setY(0.0D);
        if (away.lengthSquared() < 1.0E-4D) {
            return;
        }
        target.setVelocity(target.getVelocity().add(away.normalize().multiply(strength).setY(0.12D)));
    }

    private static Location randomInCircle(Location center, double radius) {
        double angle = Math.random() * Math.PI * 2.0D;
        double distance = Math.sqrt(Math.random()) * radius * 0.85D;
        return center.clone().add(Math.cos(angle) * distance, 0.0D, Math.sin(angle) * distance);
    }

    // ------------------------------------------------------------------
    // 配置快照
    // ------------------------------------------------------------------

    private static final class Settings {
        final String title;
        final int castTicks;
        final int aimTicks;
        final int barrageTicks;
        final int codaTicks;
        final int hits;
        final double hitDamage;
        final double radius;
        final double range;
        final int armorBreakSeconds;
        final double armorBreakDamageBonus;
        final boolean lightArmorOnly;
        final double knockback;
        final boolean noDamage;
        final int ammoStackCost;
        /** 目标点在施法开始时锁定；目标方块被破坏时回落到视线前方。 */
        Location lockedTarget;

        private Settings(BlueArchiveSkills plugin) {
            var config = plugin.getConfig();
            String path = "skills.nagisa.";
            this.title = config.getString(path + "title", "Time On Target");
            this.castTicks = Math.max(1, config.getInt(path + "cast-ticks", 20));
            this.aimTicks = Math.max(1, config.getInt(path + "aim-ticks", 10));
            this.barrageTicks = Math.max(2, config.getInt(path + "barrage-ticks", 40));
            this.codaTicks = Math.max(1, config.getInt(path + "coda-ticks", 20));
            this.hits = Math.max(1, config.getInt(path + "hits", 20));
            this.hitDamage = config.getDouble(path + "hit-damage", 5.0D);
            this.radius = Math.max(1.0D, config.getDouble(path + "radius", 4.5D));
            this.range = Math.max(4.0D, config.getDouble(path + "range", 24.0D));
            this.armorBreakSeconds = Math.max(0, config.getInt(path + "armor-break-seconds", 15));
            this.armorBreakDamageBonus = Math.max(1.0D, config.getDouble(path + "armor-break-damage-bonus", 1.25D));
            this.lightArmorOnly = config.getBoolean(path + "light-armor-only", true);
            this.knockback = config.getDouble(path + "knockback", 0.15D);
            this.noDamage = config.getBoolean(path + "no-damage", false);
            this.ammoStackCost = Math.max(0, config.getInt(path + "ammo-stack-cost", 16));
            this.lockedTarget = null;
        }

        static Settings load(BlueArchiveSkills plugin) {
            return new Settings(plugin);
        }

        /** 取目标点：优先用选点模式锁定的落点，否则取视线方块命中点。 */
        Location target(UUID owner, Player player) {
            return lockedTarget != null ? lockedTarget.clone() : NagisaEffects.targetPoint(player, range);
        }

        int total() {
            return castTicks + aimTicks + barrageTicks + codaTicks;
        }

        double intensity(int tick) {
            if (tick < castTicks) {
                return 0.35D + 0.3D * tick / Math.max(1, castTicks);
            }
            if (tick < castTicks + aimTicks) {
                return 0.8D;
            }
            if (tick < castTicks + aimTicks + barrageTicks) {
                return 1.0D;
            }
            return 0.5D;
        }
    }
}
