package com.minecraftwork.bluearchiveskills.listener;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.skill.yuuka.YuukaSkill;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/**
 * 优香 Q.E.D. 护盾的弹射物反弹。
 *
 * <p>护盾生效期间（动画播完之后），任何命中该玩家的弹射物都会被取消伤害、
 * 掉头飞回去，并归属于该玩家，避免"反弹后仍算原射手的伤害"。</p>
 */
public final class ShieldReflectListener implements Listener {

    private final BlueArchiveSkills plugin;

    public ShieldReflectListener(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getEntity();
        if (!YuukaSkill.isShielded(player)) {
            return;
        }
        if (!(event.getDamager() instanceof Projectile)) {
            return;
        }
        Projectile projectile = (Projectile) event.getDamager();
        event.setCancelled(true);

        Vector velocity = projectile.getVelocity();
        if (velocity.lengthSquared() < 1.0E-4D) {
            velocity = player.getLocation().getDirection().multiply(1.2D);
        }
        projectile.setVelocity(velocity.multiply(-1.0D).normalize().multiply(1.6D));
        projectile.setShooter(player);

        player.getWorld().spawnParticle(Particle.END_ROD,
                player.getLocation().add(0, 1.0D, 0), 8, 0.5D, 0.4D, 0.5D, 0.02D);
        player.getWorld().spawnParticle(Particle.REDSTONE,
                player.getLocation().add(0, 1.0D, 0), 10, 0.4D, 0.4D, 0.4D, 0.01D,
                new Particle.DustOptions(org.bukkit.Color.fromRGB(0xF2FBFF), 0.9F));
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.4F, 1.8F);
    }
}
