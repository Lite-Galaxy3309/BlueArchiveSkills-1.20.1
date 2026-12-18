package com.minecraftwork.bluearchiveskills.listener;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * 释放入口。
 *
 * <p>触发键是<b>潜行 + 左键</b>，刻意避开 GunSystem 已占用的按键：</p>
 * <ul>
 *   <li>右键 = 开火（GunSystem）</li>
 *   <li>潜行 + 右键 = 换弹（GunSystem）</li>
 *   <li>潜行 + F = 瞄准（GunSystem）</li>
 * </ul>
 *
 * <p>具体释放哪个技能不看按键，而是看<b>手里握着哪个角色的武器</b>：
 * 每个技能通过 {@link Skill#weaponId()} 声明自己的 GunSystem 条目
 * （默认等于角色 ID），因此新增角色只要注册 GunType 与 Skill，
 * 这里不需要再改。</p>
 */
public final class CastListener implements Listener {

    private final BlueArchiveSkills plugin;

    public CastListener(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!player.hasPermission("bluearchiveskills.use")) {
            return;
        }

        // 选点模式：左键确认释放，潜行+左键取消。
        if (plugin.targeting().isActive(player)) {
            event.setCancelled(true);
            if (player.isSneaking()) {
                plugin.targeting().cancel(player);
                return;
            }
            String skillId = plugin.targeting().skillId(player);
            plugin.targeting().confirm(player);
            if (!plugin.skills().cast(player, skillId)) {
                // 释放失败（冷却/弹药不足）时清掉待用落点，避免下次误用。
                plugin.targeting().pending(player, skillId);
            }
            return;
        }

        if (!player.isSneaking()) {
            return;
        }

        Skill matched = matchSkill(player);
        if (matched == null) {
            if (plugin.guns() != null && plugin.guns().isAvailable()) {
                player.sendActionBar(Component.text("Hold your character's weapon", NamedTextColor.RED));
            }
            return;
        }
        // 需要选点的技能（渚的抛物线、爱丽丝的朝向）先进入选点模式。
        if (plugin.getConfig().getBoolean("skills." + matched.id() + ".targeted", false)) {
            event.setCancelled(true);
            plugin.targeting().begin(player, matched.id());
            return;
        }
        if (plugin.skills().cast(player, matched.id())) {
            // 阻止这次左键继续传播（例如打到方块/实体），技能时间轴接管。
            event.setCancelled(true);
        }
    }

    /** 按手持武器匹配技能；没有 GunSystem 时回落到配置里的默认技能。 */
    private Skill matchSkill(Player player) {
        boolean gunSystem = plugin.guns() != null && plugin.guns().isAvailable();
        String fallback = plugin.getConfig().getString("default-skill", "hina");
        for (Skill skill : plugin.skills().all()) {
            if (!plugin.getConfig().getBoolean("skills." + skill.id() + ".enabled", true)) {
                continue;
            }
            boolean requireGun = plugin.getConfig().getBoolean("skills." + skill.id() + ".require-gun", true);
            if (!gunSystem) {
                if (skill.id().equalsIgnoreCase(fallback)) {
                    return skill;
                }
                continue;
            }
            if (plugin.guns().isHolding(player, skill.weaponId())) {
                return skill;
            }
            if (!requireGun && plugin.skills().size() == 1) {
                return skill;
            }
        }
        return null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.skills().cancel(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        plugin.skills().cancel(event.getEntity());
    }
}
