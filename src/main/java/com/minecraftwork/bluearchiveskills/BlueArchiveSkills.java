package com.minecraftwork.bluearchiveskills;

import com.minecraftwork.bluearchiveskills.compat.AnimationBackend;
import com.minecraftwork.bluearchiveskills.compat.AnimationBridge;
import com.minecraftwork.bluearchiveskills.command.BasCommand;
import com.minecraftwork.bluearchiveskills.listener.CastListener;
import com.minecraftwork.bluearchiveskills.skill.SkillManager;
import com.minecraftwork.bluearchiveskills.skill.hina.HinaSkill;
import com.minecraftwork.bluearchiveskills.weapon.GunBridge;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * BlueArchiveSkills 主类。
 *
 * <p>职责划分：</p>
 * <ul>
 *   <li>枪械载体、常规射击与瞄准：全部由 GunSystem 负责（本插件只给它新增
 *       {@code predator} 一把弩，并通过 {@link GunBridge} 取物品与数值）。</li>
 *   <li>必杀技：本插件负责时间轴、粒子演出、伤害结算与冷却。</li>
 *   <li>动画后端：原生粒子版，或检测到 ProtocolLib 时使用的运镜版。</li>
 * </ul>
 */
public final class BlueArchiveSkills extends JavaPlugin {

    private SkillManager skills;
    private GunBridge guns;
    private AnimationBackend animation;
    private com.minecraftwork.bluearchiveskills.skill.Targeting targeting;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Add new skill sections to an existing config without overwriting values.
        getConfig().options().copyDefaults(true);
        saveConfig();

        // GunBridge 内部引用 GunSystem 的类。只有 GunSystem 真正安装时才实例化，
        // 否则 JVM 不会去加载那些类，插件在缺少 GunSystem 时也能正常启动。
        this.guns = Bukkit.getPluginManager().getPlugin("GunSystem") == null ? null : new GunBridge(this);

        this.animation = AnimationBridge.create(this);
        this.targeting = new com.minecraftwork.bluearchiveskills.skill.Targeting(this);
        this.targeting.start();
        this.skills = new SkillManager(this);
        this.skills.register(new HinaSkill(this));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.nagisa.NagisaSkill(this));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.aris.ArisSkill(this));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.mika.MikaSkill(this));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.yuuka.YuukaSkill(this));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "shiroko", "Sunaookami Shiroko - Drone Summon: Type-A",
                "Drone Summon: Type-A", 55, "66CCFF"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "serika", "Kuromi Serika - Sending Off",
                "Sending Off", 45, "FFAA00"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "mutsuki", "Asagi Mutsuki - Artillery Support",
                "Artillery Support", 60, "FF5555"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "hoshino", "Takanashi Hoshino - Tactical Suppression",
                "Tactical Suppression", 70, "FFDD55"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "wakamo", "Kosaka Wakamo - Crimson Calamity",
                "Crimson Calamity", 65, "FF3355"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "cherino", "Renkawa Cherino - Cherino's Great Strategy",
                "Cherino's Great Strategy", 60, "FF2222"));
        this.skills.register(new com.minecraftwork.bluearchiveskills.skill.buff.CombatBuffSkill(
                this, "shun", "Sunohara Shun - Drunken Fist",
                "Drunken Fist", 50, "33CC99"));

        getServer().getPluginManager().registerEvents(new CastListener(this), this);
        getServer().getPluginManager().registerEvents(
                new com.minecraftwork.bluearchiveskills.listener.TargetingListener(this), this);
        getServer().getPluginManager().registerEvents(
                new com.minecraftwork.bluearchiveskills.listener.ShieldReflectListener(this), this);
        com.minecraftwork.bluearchiveskills.item.Recipes.register(this);

        PluginCommand command = getCommand("bas");
        if (command == null) {
            getLogger().severe("Command 'bas' is missing from plugin.yml!");
        } else {
            BasCommand executor = new BasCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        getLogger().info("BlueArchiveSkills enabled: skills=" + skills.size()
                + ", gunSystem=" + (guns != null && guns.isAvailable())
                + ", animation=" + animation.name());
    }

    @Override
    public void onDisable() {
        com.minecraftwork.bluearchiveskills.item.Recipes.unregister(this);
        if (skills != null) {
            skills.shutdown();
        }
        if (animation != null) {
            animation.shutdown();
        }
    }

    /** 重载配置并重建动画后端（进行中的技能会被安全终止）。 */
    public void reload() {
        if (skills != null) {
            skills.shutdown();
        }
        if (animation != null) {
            animation.shutdown();
        }
        reloadConfig();
        this.animation = AnimationBridge.create(this);
        getLogger().info("Reloaded BlueArchiveSkills: animation=" + animation.name());
    }

    public SkillManager skills() {
        return skills;
    }

    /** @return GunSystem 桥接；未安装 GunSystem 时为 null。 */
    public GunBridge guns() {
        return guns;
    }

    public AnimationBackend animation() {
        return animation;
    }

    /** 定点施放（渚的抛物线选点、爱丽丝的朝向选点）。 */
    public com.minecraftwork.bluearchiveskills.skill.Targeting targeting() {
        return targeting;
    }
}
