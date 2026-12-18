package com.minecraftwork.bluearchiveskills.command;

import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import com.minecraftwork.bluearchiveskills.compat.AnimationBridge;
import com.minecraftwork.bluearchiveskills.skill.Skill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** /bas 管理命令。 */
public final class BasCommand implements CommandExecutor, TabCompleter {

    private final BlueArchiveSkills plugin;

    public BasCommand(BlueArchiveSkills plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list":
                list(sender);
                return true;
            case "cast":
                return cast(sender, args);
            case "weapon":
                return weapon(sender, args);
            case "animation":
                return animation(sender, args);
            case "reload":
                return reload(sender);
            case "reset":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(Component.text("Only players can reset.", NamedTextColor.RED));
                    return true;
                }
                plugin.animation().end((Player) sender);
                plugin.targeting().cancel((Player) sender);
                sender.sendMessage(Component.text("Client state reset (FOV / camera).", NamedTextColor.GREEN));
                return true;
            default:
                help(sender);
                return true;
        }
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Component.text("BlueArchiveSkills", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/bas list", NamedTextColor.YELLOW).append(Component.text("  查看技能").color(NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bas cast <skill>", NamedTextColor.YELLOW).append(Component.text("  释放技能（默认 hina）").color(NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bas weapon <character>", NamedTextColor.YELLOW).append(Component.text("  Give that character's weapon (admin)").color(NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bas animation <auto|vanilla|protocol>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/bas reload", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("Trigger: hold The End: Destroyer, sneak + left click.", NamedTextColor.DARK_GRAY));
    }

    private void list(CommandSender sender) {
        sender.sendMessage(Component.text("技能列表（当前动画后端: " + plugin.animation().name()
                + (AnimationBridge.protocolLibPresent() ? "，已检测到 ProtocolLib" : "，未安装 ProtocolLib") + "）",
                NamedTextColor.GOLD));
        for (Skill skill : plugin.skills().all()) {
            String cooldown = sender instanceof Player
                    ? " 冷却 " + plugin.skills().remainingCooldown((Player) sender, skill.id()) + "s"
                    : "";
            sender.sendMessage(Component.text(" - " + skill.id() + ": ", NamedTextColor.YELLOW)
                    .append(Component.text(skill.displayName(), NamedTextColor.WHITE))
                    .append(Component.text(" (" + skill.cooldownSeconds() + "s)" + cooldown, NamedTextColor.GRAY)));
        }
    }

    private boolean cast(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(Component.text("只有玩家可以释放技能。", NamedTextColor.RED));
            return true;
        }
        String skillId = args.length > 1 ? args[1] : "hina";
        plugin.skills().cast((Player) sender, skillId);
        return true;
    }

    private boolean weapon(CommandSender sender, String[] args) {
        if (!sender.hasPermission("bluearchiveskills.admin")) {
            sender.sendMessage(Component.text("没有权限。", NamedTextColor.RED));
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage(Component.text("只有玩家可以获得武器。", NamedTextColor.RED));
            return true;
        }
        String character = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "hina";
        if ("arisu".equals(character)) {
            character = "aris";
        }
        if (plugin.skills().get(character) == null) {
            sender.sendMessage(Component.text("Unknown character: " + character, NamedTextColor.RED));
            return true;
        }
        if (plugin.guns() == null || !plugin.guns().isAvailable()) {
            sender.sendMessage(Component.text("GunSystem is not installed; cannot give weapons.", NamedTextColor.RED));
            return true;
        }
        if (plugin.guns().give((Player) sender, character)) {
            sender.sendMessage(Component.text("Received weapon for " + character + ".", NamedTextColor.LIGHT_PURPLE));
        } else {
            sender.sendMessage(Component.text("Failed to create weapon for " + character + "; check GunSystem config.", NamedTextColor.RED));
        }
        return true;
    }

    private boolean animation(CommandSender sender, String[] args) {
        if (!sender.hasPermission("bluearchiveskills.admin")) {
            sender.sendMessage(Component.text("没有权限。", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("当前后端: " + plugin.animation().name()
                    + "，ProtocolLib: " + AnimationBridge.protocolLibPresent(), NamedTextColor.GRAY));
            sender.sendMessage(Component.text("用法: /bas animation <auto|vanilla|protocol>", NamedTextColor.YELLOW));
            return true;
        }
        String mode = args[1].toLowerCase(Locale.ROOT);
        if (!mode.equals("auto") && !mode.equals("vanilla") && !mode.equals("protocol")) {
            sender.sendMessage(Component.text("可选值: auto / vanilla / protocol", NamedTextColor.RED));
            return true;
        }
        plugin.getConfig().set("animation.mode", mode);
        plugin.saveConfig();
        plugin.reload();
        sender.sendMessage(Component.text("动画后端已切换为: " + plugin.animation().name(), NamedTextColor.GREEN));
        return true;
    }

    private boolean reload(CommandSender sender) {
        if (!sender.hasPermission("bluearchiveskills.admin")) {
            sender.sendMessage(Component.text("没有权限。", NamedTextColor.RED));
            return true;
        }
        plugin.reload();
        sender.sendMessage(Component.text("配置已重载。", NamedTextColor.GREEN));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(args[0], "list", "cast", "weapon", "animation", "reload", "reset");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("weapon")) {
            List<String> ids = new ArrayList<>();
            for (Skill skill : plugin.skills().all()) {
                ids.add(skill.id());
            }
            return filter(args[1], ids.toArray(new String[0]));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("cast")) {
            List<String> ids = new ArrayList<>();
            for (Skill skill : plugin.skills().all()) {
                ids.add(skill.id());
            }
            return filter(args[1], ids.toArray(new String[0]));
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("animation")) {
            return filter(args[1], "auto", "vanilla", "protocol");
        }
        return Collections.emptyList();
    }

    private static List<String> filter(String prefix, String... values) {
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
                result.add(value);
            }
        }
        return result;
    }
}
