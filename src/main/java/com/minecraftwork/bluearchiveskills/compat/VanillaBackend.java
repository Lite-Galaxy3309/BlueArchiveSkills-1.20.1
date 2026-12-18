package com.minecraftwork.bluearchiveskills.compat;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;

/** 纯原生后端：只用 Bukkit 粒子、音效与标题，不做任何镜头干预。 */
public final class VanillaBackend implements AnimationBackend {

    private final BlueArchiveSkills plugin;

    public VanillaBackend(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "vanilla";
    }

    @Override
    public void begin(Player player, String skillId) {
        String title = plugin.getConfig().getString("skills." + skillId + ".title", "Denouement: Ishbosheth");
        String subtitle = plugin.getConfig().getString("skills." + skillId + ".subtitle", "Sorasaki Hina");
        player.showTitle(Title.title(
                Component.text(title, NamedTextColor.LIGHT_PURPLE),
                Component.text(subtitle, NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(1100), Duration.ofMillis(400))));
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.55F, 0.65F);
    }

    @Override
    public void frame(Player player, int tick, double intensity) {
        // 原生后端不碰镜头：所有表现都在 HinaEffects 里用粒子完成。
    }

    @Override
    public void end(Player player) {
        player.resetTitle();
    }
}
