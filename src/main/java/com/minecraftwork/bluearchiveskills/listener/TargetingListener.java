package com.minecraftwork.bluearchiveskills.listener;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/** 选点模式的滚轮、右键与退出处理。 */
public final class TargetingListener implements Listener {

    private final BlueArchiveSkills plugin;

    public TargetingListener(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    /** 滚轮改距离；选点期间屏蔽快捷栏切换。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onScroll(PlayerItemHeldEvent event) {
        if (!plugin.targeting().isActive(event.getPlayer())) {
            return;
        }
        event.setCancelled(true);
        int previous = event.getPreviousSlot();
        int next = event.getNewSlot();
        int delta = next > previous ? 1 : -1;
        plugin.targeting().adjust(event.getPlayer(), delta);
    }

    /** 选点期间右键改为取消，避免误开火。 */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.targeting().isActive(player)) {
            return;
        }
        event.setCancelled(true);
        plugin.targeting().cancel(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.targeting().cancel(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        plugin.targeting().cancel(event.getEntity());
    }
}
