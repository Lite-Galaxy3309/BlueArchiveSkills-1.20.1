package com.minecraftwork.bluearchiveskills.weapon;

import com.yourname.gunsystem.GunSystem;
import com.yourname.gunsystem.util.ItemUtil;
import com.yourname.gunsystem.weapon.Gun;
import com.yourname.gunsystem.weapon.GunType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Map;

/**
 * GunSystem 桥接层。
 *
 * <p>只做三件事：识别玩家手里的 {@code destroyer}、把技能数值对齐到该枪的配置、
 * 让技能消耗弹匣。常规开火/瞄准/换弹不在这里，仍由 GunSystem 自己处理。</p>
 *
 * <p><b>注意：</b>本类 import 了 GunSystem 的类型，因此<b>只有 GunSystem 已安装时
 * 才能被实例化</b>（见 {@code BlueArchiveSkills#onEnable}）。缺少 GunSystem 时
 * JVM 不会加载本类，插件照常启动，只是没有弩、也没有持枪限制。</p>
 */
public final class GunBridge {

    private static final double FALLBACK_DAMAGE = 7.0D;
    private static final double FALLBACK_RANGE = 50.0D;

    private final Plugin plugin;
    private final GunSystem gunSystem;

    public GunBridge(Plugin plugin) {
        this.plugin = plugin;
        Plugin found = Bukkit.getPluginManager().getPlugin("GunSystem");
        this.gunSystem = found instanceof GunSystem ? (GunSystem) found : null;
        if (gunSystem == null) {
            plugin.getLogger().warning("GunSystem is not enabled: destroyer crossbow and gun requirement are unavailable.");
        }
    }

    public boolean isAvailable() {
        return gunSystem != null;
    }

    /**
     * 玩家主手是否正握着该角色对应的枪。
     *
     * <p>用角色 ID（如 {@code hina}）而不是武器代号做参数：后续新增角色时
     * 只要在 GunSystem 里注册同名 GunType，这里无需改动。</p>
     */
    public boolean isHolding(Player player, String characterId) {
        GunType type = GunType.fromString(characterId);
        if (type == null) {
            return false;
        }
        Gun gun = heldGun(player);
        return gun != null && gun == gunSystem.getGunManager().getGun(type);
    }

    /** 给玩家该角色对应的枪；背包满时掉落在脚下。 */
    public boolean give(Player player, String characterId) {
        if (gunSystem == null) {
            return false;
        }
        GunType type = GunType.fromString(characterId);
        if (type == null) {
            return false;
        }
        ItemStack item = gunSystem.getGunManager().createGun(type);
        if (item == null) {
            return false;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        for (ItemStack stack : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), stack);
        }
        return true;
    }

    /**
     * 从手持弹匣里扣除子弹，供技能扫射使用。
     *
     * @return 实际扣除的数量；手里不是 destroyer 或没子弹时为 0
     */
    public int consumeMagazine(Player player, String characterId, int amount) {
        if (gunSystem == null || amount <= 0) {
            return 0;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        Gun gun = gunSystem.getGunManager().resolveGun(item);
        if (gun == null || gun != gun(characterId)) {
            return 0;
        }
        int consumed = 0;
        for (int i = 0; i < amount; i++) {
            if (!gunSystem.getGunManager().consumeAmmo(item)) {
                break;
            }
            consumed++;
        }
        return consumed;
    }

    /**
     * 背包里是否有足够的“对应弹药”。数量按物品堆叠数累加。
     *
     * <p>未安装 GunSystem、或枪没有绑定自定义子弹时直接返回 true，
     * 让技能在没有枪械系统的服务器上仍可使用。</p>
     */
    public boolean hasAmmoStack(Player player, String characterId, int amount) {
        if (gunSystem == null || amount <= 0) {
            return true;
        }
        String key = bulletKey(characterId);
        if (key == null) {
            return true;
        }
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() == Material.AIR) {
                continue;
            }
            if (key.equalsIgnoreCase(ItemUtil.getBulletTypeName(item))) {
                total += item.getAmount();
                if (total >= amount) {
                    return true;
                }
            }
        }
        return total >= amount;
    }

    /**
     * 从背包扣除指定数量的对应弹药。
     *
     * @return true 表示扣够了；false 表示数量不足（不会扣除任何东西）
     */
    public boolean consumeAmmoStack(Player player, String characterId, int amount) {
        if (gunSystem == null || amount <= 0) {
            return true;
        }
        String key = bulletKey(characterId);
        if (key == null) {
            return true;
        }
        if (!hasAmmoStack(player, characterId, amount)) {
            return false;
        }
        int remaining = amount;
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() == Material.AIR) {
                continue;
            }
            if (!key.equalsIgnoreCase(ItemUtil.getBulletTypeName(item))) {
                continue;
            }
            int take = Math.min(remaining, item.getAmount());
            item.setAmount(item.getAmount() - take);
            remaining -= take;
            if (item.getAmount() <= 0) {
                player.getInventory().setItem(slot, null);
            }
        }
        return remaining == 0;
    }

    /** 对应弹药的配置键（如 {@code destroyer_bullet}）；无法确定时为 null。 */
    public String bulletKey(String characterId) {
        Gun gun = gun(characterId);
        return gun == null || gun.getBulletType() == null ? null : gun.getBulletType().getConfigKey();
    }

    /** 对应弹药的显示名（去掉颜色代码），用于提示文案。 */
    public String bulletName(String characterId) {
        Gun gun = gun(characterId);
        if (gun == null || gun.getBulletType() == null) {
            return "Destroyer Rounds";
        }
        String raw = gun.getBulletType().getDefaultDisplayName();
        return org.bukkit.ChatColor.stripColor(
                org.bukkit.ChatColor.translateAlternateColorCodes('&', raw));
    }

    /** 枪械基础伤害，供技能伤害公式缩放；未安装 GunSystem 时退回默认值。 */
    public double damage(String characterId) {
        Gun gun = gun(characterId);
        return gun == null ? FALLBACK_DAMAGE : gun.getDamage();
    }

    /** 枪械射程，供技能锥形长度参考。 */
    public double range(String characterId) {
        Gun gun = gun(characterId);
        return gun == null ? FALLBACK_RANGE : gun.getRange();
    }

    private Gun heldGun(Player player) {
        if (gunSystem == null || player == null) {
            return null;
        }
        return gunSystem.getGunManager().resolveGun(player.getInventory().getItemInMainHand());
    }

    private Gun gun(String characterId) {
        GunType type = GunType.fromString(characterId);
        return gunSystem == null || type == null ? null : gunSystem.getGunManager().getGun(type);
    }
}
