package com.minecraftwork.bluearchiveskills.compat;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.minecraftwork.bluearchiveskills.BlueArchiveSkills;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ProtocolLib 后端：更接近原作的演出。
 *
 * <p>在原生粒子之外额外做两件客户端侧的事情：</p>
 * <ol>
 *   <li><b>FOV 变焦</b>：改写发给客户端的 {@code ABILITIES} 数据包里的
 *       {@code walkSpeed}。1.20.1 客户端用
 *       {@code (移动速度属性 / walkSpeed + 1) / 2} 计算视野系数，
 *       改这个字段只影响视野，不影响服务器端的真实移动速度。</li>
 *   <li><b>第三人称运镜</b>：生成一个隐形、无碰撞的盔甲架，用
 *       {@code CAMERA} 数据包把该玩家的镜头挂到它上面，并让它绕玩家旋转。
 *       技能结束时把镜头切回玩家自身并删除实体。</li>
 * </ol>
 *
 * <p><b>本类只在 ProtocolLib 已安装时由 {@link AnimationBridge} 反射实例化。</b></p>
 */
public final class ProtocolBackend implements AnimationBackend {

    private final BlueArchiveSkills plugin;
    private final ProtocolManager protocol;
    private final Map<UUID, ArmorStand> cameras = new HashMap<>();
    private final Map<UUID, Float> originalWalkSpeed = new HashMap<>();
    /** 命中冲击的 FOV 脉冲截止 tick；{@link #impact} 写入，{@link #frame} 读取。 */
    private final Map<UUID, Integer> pulseUntil = new HashMap<>();
    /** 命中冲击的镜头瞬时拉远截止 tick，制造"后坐"感。 */
    private final Map<UUID, Integer> kickUntil = new HashMap<>();
    /** 每个技能可指定运镜风格：orbit（环绕）、overhead（高空俯视）、beam（顺着光束）。 */
    private final Map<UUID, String> cameraMode = new HashMap<>();
    /** 重击定格：到此 tick 前不移动镜头。 */
    private final Map<UUID, Integer> freezeUntil = new HashMap<>();
    /**
     * 当前需要变焦的倍率。只要这里还有值，服务器发来的 ABILITIES 包就会被
     * 改写成变焦值；技能结束移除后，服务器原包自然把视野还原。
     */
    private final Map<UUID, Float> zoomTargets = new HashMap<>();
    private com.comphenix.protocol.events.PacketAdapter abilitiesListener;

    public ProtocolBackend(BlueArchiveSkills plugin) {
        this.plugin = plugin;
        this.protocol = ProtocolLibrary.getProtocolManager();
        try {
            this.abilitiesListener = new com.comphenix.protocol.events.PacketAdapter(plugin,
                    com.comphenix.protocol.events.ListenerPriority.NORMAL,
                    PacketType.Play.Server.ABILITIES) {
                @Override
                public void onPacketSending(com.comphenix.protocol.events.PacketEvent event) {
                    Float zoom = zoomTargets.get(event.getPlayer().getUniqueId());
                    if (zoom == null) {
                        return;
                    }
                    com.comphenix.protocol.events.PacketContainer packet = event.getPacket();
                    float serverValue = packet.getFloat().read(1);
                    double divisor = 2.0D / zoom - 1.0D;
                    if (Math.abs(divisor) < 1.0E-4D) {
                        return;
                    }
                    packet.getFloat().write(1, (float) (serverValue / divisor));
                }
            };
            protocol.addPacketListener(abilitiesListener);
        } catch (Throwable failure) {
            plugin.getLogger().warning("Could not hook ABILITIES for skill zoom: " + failure);
            this.abilitiesListener = null;
        }
    }

    @Override
    public String name() {
        return "protocol";
    }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    @Override
    public void begin(Player player, String skillId) {
        String title = plugin.getConfig().getString("skills." + skillId + ".title", "Denouement: Ishbosheth");
        String subtitle = plugin.getConfig().getString("skills." + skillId + ".subtitle", "Sorasaki Hina");
        player.showTitle(Title.title(
                Component.text(title, NamedTextColor.LIGHT_PURPLE),
                Component.text(subtitle, NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(150), Duration.ofMillis(1100), Duration.ofMillis(400))));
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.55F, 0.65F);

        String mode = plugin.getConfig().getString("skills." + skillId + ".camera", "orbit");
        cameraMode.put(player.getUniqueId(), mode);
        // none = 不接管镜头：玩家保持第一人称、可以自由走动（优香的护盾用这个）。
        if (!"none".equalsIgnoreCase(mode)
                && plugin.getConfig().getBoolean("animation.protocol-camera", true)) {
            openCamera(player);
        }
        if (plugin.getConfig().getBoolean("animation.protocol-zoom", true)) {
            applyZoom(player, 1.18F);
        }
    }

    @Override
    public void frame(Player player, int tick, double intensity) {
        boolean kick = isActive(kickUntil, player);
        boolean freeze = freezeUntil.getOrDefault(player.getUniqueId(), -1) >= plugin.getServer().getCurrentTick();
        // 张力：镜头随强度逐步推近，越接近爆发越贴近角色。
        double dolly = 1.0D - 0.32D * Math.max(0.0D, Math.min(1.0D, intensity));
        if (!freeze) {
            orbitCamera(player, tick, dolly * (kick ? 1.35D : 1.0D));
        }
        if (plugin.getConfig().getBoolean("animation.protocol-zoom", true)) {
            double zoom = 1.18D + 0.22D * Math.max(0.0D, Math.min(1.0D, intensity));
            if (kick) {
                zoom += 0.16D;
            }
            applyZoom(player, (float) zoom);
        }
    }

    @Override
    public void impact(Player player, float strength) {
        if (!plugin.getConfig().getBoolean("animation.screen-shake", true)) {
            return;
        }
        int now = plugin.getServer().getCurrentTick();
        int hold = Math.max(1, Math.round(2.0F * Math.max(0.5F, strength)));
        pulseUntil.put(player.getUniqueId(), now + hold);
        kickUntil.put(player.getUniqueId(), now + hold);
        // 重击（收尾爆发）时短暂定格镜头，之后继续环绕，制造"顿帧"张力。
        if (strength >= 1.4F) {
            freezeUntil.put(player.getUniqueId(), now + 4);
        }
    }

    private boolean isActive(Map<UUID, Integer> map, Player player) {
        Integer until = map.get(player.getUniqueId());
        return until != null && until >= plugin.getServer().getCurrentTick();
    }

    @Override
    public void end(Player player) {
        // 顺序很重要：先恢复视野，再做相机清理。
        // 相机包在不同 ProtocolLib / 客户端版本上字段类型可能不同，
        // 一旦它在清理阶段抛异常，后面的恢复就会被跳过，FOV 会永久卡住。
        restoreZoom(player);
        try {
            closeCamera(player);
        } catch (Throwable failure) {
            plugin.getLogger().warning("Camera cleanup failed for " + player.getName() + ": " + failure);
        }
        try {
            player.resetTitle();
        } catch (Throwable ignored) {
            // 标题重置失败不影响游戏
        }
    }

    @Override
    public void shutdown() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            end(player);
        }
        cameras.clear();
        cameraMode.clear();
        originalWalkSpeed.clear();
        zoomTargets.clear();
        if (abilitiesListener != null) {
            try {
                protocol.removePacketListener(abilitiesListener);
            } catch (Throwable ignored) {
                // 卸载阶段忽略
            }
            abilitiesListener = null;
        }
    }

    // ------------------------------------------------------------------
    // 运镜
    // ------------------------------------------------------------------

    private void openCamera(Player player) {
        closeCamera(player);
        Location base = player.getLocation();
        ArmorStand camera = player.getWorld().spawn(base.clone().add(0.0D, 1.6D, 3.0D), ArmorStand.class, entity -> {
            entity.setInvisible(true);
            entity.setMarker(true);
            entity.setSmall(true);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setSilent(true);
            entity.setPersistent(false);
            entity.setCollidable(false);
        });
        cameras.put(player.getUniqueId(), camera);
        sendCamera(player, camera.getEntityId());
    }

    private void orbitCamera(Player player, int tick, double radiusMultiplier) {
        String mode = cameraMode.getOrDefault(player.getUniqueId(), "orbit");
        if ("none".equalsIgnoreCase(mode)) {
            return;
        }
        ArmorStand camera = cameras.get(player.getUniqueId());
        if (camera == null) {
            return;
        }
        if (!camera.isValid()) {
            // 区块卸载或实体被清理时重新生成一次，避免镜头卡死在原地。
            openCamera(player);
            return;
        }
        Location anchor = player.getLocation();
        Vector forward = anchor.getDirection().setY(0.0D);
        if (forward.lengthSquared() < 1.0E-4D) {
            forward = new Vector(0, 0, 1);
        }
        forward.normalize();
        Vector right = new Vector(-forward.getZ(), 0, forward.getX());
        Location target;
        Location focus;
        if ("overhead".equalsIgnoreCase(mode)) {
            // 高空俯视：炮兵观测视角，镜头几乎不旋转，稳定看着前方的目标圈。
            target = anchor.clone()
                    .subtract(forward.clone().multiply(3.0D))
                    .add(right.clone().multiply(Math.sin(tick * 0.03D) * 0.8D))
                    .add(0.0D, 7.5D, 0.0D);
            focus = anchor.clone().add(forward.clone().multiply(8.0D)).add(0.0D, 0.5D, 0.0D);
        } else if ("beam".equalsIgnoreCase(mode)) {
            // 光束视角：镜头贴在玩家右后上方，顺着光束看出去，突出"贯穿"的纵深感。
            target = anchor.clone()
                    .subtract(forward.clone().multiply(2.6D))
                    .add(right.clone().multiply(1.3D))
                    .add(0.0D, 2.4D, 0.0D);
            focus = anchor.clone().add(forward.clone().multiply(14.0D)).add(0.0D, 1.0D, 0.0D);
        } else {
            double radius = plugin.getConfig().getDouble("animation.camera-radius", 3.2D) * radiusMultiplier;
            double height = plugin.getConfig().getDouble("animation.camera-height", 1.6D);
            double angle = Math.toRadians(anchor.getYaw() + 180.0D + Math.min(75.0D, tick * 1.9D));
            target = anchor.clone().add(Math.sin(angle) * radius, height, Math.cos(angle) * radius);
            focus = anchor.clone().add(forward.clone().multiply(3.0D)).add(0.0D, 1.2D, 0.0D);
        }
        target.setDirection(focus.toVector().subtract(target.toVector()));
        camera.teleport(target);
    }

    private void closeCamera(Player player) {
        ArmorStand camera = cameras.remove(player.getUniqueId());
        if (camera != null && !camera.isDead()) {
            camera.remove();
        }
        if (player.isOnline()) {
            sendCamera(player, player.getEntityId());
        }
    }

    private void sendCamera(Player player, int entityId) {
        try {
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.CAMERA);
            // 1.20.1 的 CAMERA 是 VarInt；不同 ProtocolLib 版本可能把它暴露成
            // int / 通用 modifier。两种写法都试一次，任何一种成功即可。
            if (!packet.getIntegers().getFields().isEmpty()) {
                packet.getIntegers().write(0, entityId);
            } else {
                packet.getModifier().write(0, entityId);
            }
            send(player, packet);
        } catch (Throwable failure) {
            plugin.getLogger().warning("Could not send CAMERA packet to " + player.getName() + ": " + failure);
        }
    }

    // ------------------------------------------------------------------
    // 变焦
    // ------------------------------------------------------------------

    private void applyZoom(Player player, float zoom) {
        try {
            UUID id = player.getUniqueId();
            float base = originalWalkSpeed.computeIfAbsent(id, key -> player.getWalkSpeed());
            double divisor = 2.0D / zoom - 1.0D;
            if (Math.abs(divisor) < 1.0E-4D) {
                return;
            }
            zoomTargets.put(id, zoom);
            float value = (float) (base / divisor);
            sendAbilities(player, value);
        } catch (Throwable failure) {
            plugin.getLogger().warning("FOV zoom failed for " + player.getName() + ": " + failure);
        }
    }

    /**
     * 恢复客户端视野。
     *
     * <p>先移除变焦目标（此后服务器自己的 ABILITIES 包不再被改写），
     * 再连发两次原始值：立刻一次 + 2 tick 后一次，防止服务器在结束瞬间
     * 因疾跑/飞行重发 abilities 把第一次恢复覆盖掉。</p>
     */
    private void restoreZoom(Player player) {
        zoomTargets.remove(player.getUniqueId());
        Float base = originalWalkSpeed.remove(player.getUniqueId());
        if (base == null) {
            return;
        }
        if (!player.isOnline()) {
            return;
        }
        sendAbilities(player, base);
        float again = base;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                sendAbilities(player, again);
            }
        }, 2L);
    }

    private void sendAbilities(Player player, float walkSpeed) {
        PacketContainer packet = protocol.createPacket(PacketType.Play.Server.ABILITIES);
        packet.getBooleans().write(0, player.isInvulnerable());
        packet.getBooleans().write(1, player.isFlying());
        packet.getBooleans().write(2, player.getAllowFlight());
        packet.getBooleans().write(3, player.getGameMode() == GameMode.CREATIVE);
        packet.getFloat().write(0, player.getFlySpeed());
        packet.getFloat().write(1, walkSpeed);
        send(player, packet);
    }

    private void send(Player player, PacketContainer packet) {
        try {
            protocol.sendServerPacket(player, packet, false);
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not send " + packet.getType() + ": " + exception);
        }
    }
}
