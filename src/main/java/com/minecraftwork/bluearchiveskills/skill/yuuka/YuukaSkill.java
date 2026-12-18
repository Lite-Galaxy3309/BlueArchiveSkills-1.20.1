package com.minecraftwork.bluearchiveskills.skill.yuuka;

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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 早瀬ユウカ 必杀技「Q.E.D.」。
 *
 * <p>原作：COST 3，给自己套一个等于治疗力 190%~248% 的护盾，持续 15~25 秒；
 * EX 本身<b>没有伤害</b>。她的伤害来自小技能 <b>I.F.F.</b>：每 15 秒对一名敌人
 * 造成 301%~573% 攻击力伤害。</p>
 *
 * <p>Minecraft 对应：</p>
 * <ul>
 *   <li><b>护盾 = 粒子屏障 + 吸收效果</b>，绑定在玩家身上而不是武器上，
 *       所以<b>释放后切换任意武器，护盾与粒子屏障都会继续存在</b>，
 *       直到持续时间结束。</li>
 *   <li><b>I.F.F.</b>：护盾期间按固定间隔自动锁定最近的敌人打一发，
 *       保证这套技能有实际输出。</li>
 * </ul>
 */
public final class YuukaSkill implements Skill {

    private final BlueArchiveSkills plugin;
    private final Map<UUID, Settings> settings = new HashMap<>();
    /** 处于 Q.E.D. 护盾状态的玩家（反弹监听器查询）。 */
    private static final java.util.Set<UUID> SHIELDED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public YuukaSkill(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "yuuka";
    }

    @Override
    public String displayName() {
        return "Hayase Yuuka - Q.E.D.";
    }

    @Override
    public int cooldownSeconds() {
        return plugin.getConfig().getInt("skills.yuuka.cooldown-seconds", 60);
    }

    @Override
    public String denyReason(Player player) {
        if (!plugin.getConfig().getBoolean("skills.yuuka.require-gun", true)) {
            return null;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            return null;
        }
        if (!plugin.guns().isHolding(player, weaponId())) {
            return "Requires Logic & Reason in hand";
        }
        int cost = plugin.getConfig().getInt("skills.yuuka.ammo-stack-cost", 8);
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
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.8F, 1.4F);
        player.playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.6F, 1.2F);
        player.sendActionBar(Component.text(config.title, NamedTextColor.AQUA));
        applyShield(player, config);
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

        if (tick < config.deployTicks) {
            double progress = (double) tick / Math.max(1, config.deployTicks);
            YuukaEffects.barrier(player, tick, progress);
            if (tick % 4 == 0) {
                YuukaEffects.deploy(player.getLocation(), 1.2D + progress * 1.6D, tick);
            }
            // 动画播完的那一刻才真正生效。
            if (tick == config.deployTicks - 1) {
                SHIELDED.add(player.getUniqueId());
                applyShield(player, config);
                player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 0.7F, 1.3F);
                player.sendActionBar(Component.text("Q.E.D. active", NamedTextColor.AQUA));
            }
            return true;
        }
        int active = tick - config.deployTicks;
        if (active < config.activeTicks) {
            // 护盾期间：淡白色粒子环跟着玩家走，与手持物品无关。
            if (active % 2 == 0) {
                YuukaEffects.shieldRing(player, active);
            }
            if (active % 20 == 0) {
                applyShield(player, config);
            }
            if (active % Math.max(1, config.iffInterval) == 0) {
                fireIff(player, config);
            }
            if (active % 40 == 0) {
                player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.45F, 1.5F);
            }
            return true;
        }
        double fade = 1.0D - (double) (active - config.activeTicks) / Math.max(1, config.recoverTicks);
        YuukaEffects.barrier(player, tick, Math.max(0.0D, fade));
        return true;
    }

    @Override
    public void finished(Cast cast) {
        Player player = cast.player();
        SHIELDED.remove(player.getUniqueId());
        settings.remove(player.getUniqueId());
        plugin.animation().end(player);
        plugin.skills().finished(player);
    }

    /** 供反弹监听器查询：该玩家当前是否处于 Q.E.D. 护盾状态。 */
    public static boolean isShielded(Player player) {
        return player != null && SHIELDED.contains(player.getUniqueId());
    }

    // ------------------------------------------------------------------
    // 护盾与 I.F.F.
    // ------------------------------------------------------------------

    private void applyShield(Player player, Settings config) {
        int duration = Math.max(40, config.activeTicks + config.recoverTicks);
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, duration,
                config.shieldAmplifier, false, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, duration,
                config.resistanceAmplifier, false, true, true));
    }

    /** I.F.F.：锁定最近的敌人打一发。 */
    private void fireIff(Player player, Settings config) {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        Location origin = player.getLocation();
        for (Entity candidate : player.getWorld().getNearbyEntities(origin, config.iffRange, 8.0D, config.iffRange,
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
            double distance = target.getLocation().distanceSquared(origin);
            if (distance < best) {
                best = distance;
                nearest = target;
            }
        }
        if (nearest == null) {
            return;
        }
        YuukaEffects.iff(player, nearest.getLocation());
        nearest.setNoDamageTicks(0);
        nearest.damage(config.iffDamage, player);
        player.playSound(player.getLocation(), Sound.ENTITY_ARROW_SHOOT, 0.6F, 1.8F);
        player.playSound(nearest.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5F, 1.6F);
    }

    // ------------------------------------------------------------------
    // 配置
    // ------------------------------------------------------------------

    private static final class Settings {
        final String title;
        final int deployTicks;
        final int activeTicks;
        final int recoverTicks;
        final int shieldAmplifier;
        final int resistanceAmplifier;
        final int iffInterval;
        final double iffDamage;
        final double iffRange;
        final int ammoStackCost;

        private Settings(BlueArchiveSkills plugin) {
            var config = plugin.getConfig();
            String path = "skills.yuuka.";
            this.title = config.getString(path + "title", "Q.E.D.");
            this.deployTicks = Math.max(1, config.getInt(path + "deploy-ticks", 20));
            this.activeTicks = Math.max(40, config.getInt(path + "active-ticks", 300));
            this.recoverTicks = Math.max(1, config.getInt(path + "recover-ticks", 20));
            this.shieldAmplifier = Math.max(0, config.getInt(path + "shield-amplifier", 3));
            this.resistanceAmplifier = Math.max(0, config.getInt(path + "resistance-amplifier", 0));
            this.iffInterval = Math.max(10, config.getInt(path + "iff-interval-ticks", 100));
            this.iffDamage = config.getDouble(path + "iff-damage", 40.0D);
            this.iffRange = Math.max(4.0D, config.getDouble(path + "iff-range", 20.0D));
            this.ammoStackCost = Math.max(0, config.getInt(path + "ammo-stack-cost", 8));
        }

        static Settings load(BlueArchiveSkills plugin) {
            return new Settings(plugin);
        }

        int total() {
            return deployTicks + activeTicks + recoverTicks;
        }

        double intensity(int tick) {
            if (tick < deployTicks) {
                return 0.5D + 0.4D * tick / Math.max(1, deployTicks);
            }
            if (tick < deployTicks + activeTicks) {
                return 0.85D;
            }
            return 0.45D;
        }
    }
}
