package io.fluxmenu;

import com.wiyuka.fluxUI.renderer.BukkitUIPool;
import com.wiyuka.fluxUI.renderer.Flux;
import io.fluxmenu.ui.TestPanel;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * FluxMenu 0.1 —— 基于 FluxUI（MIT）的最小可运行宿主。
 *
 * 结构刻意保持三层：
 *   1. FluxUI 核心（com.wiyuka.fluxUI.renderer）——只负责矩阵/实体，不改；
 *   2. 宿主层（本类）——把 Bukkit 的生命周期、输入、每 tick 驱动接到 FluxUI；
 *   3. 界面层（io.fluxmenu.ui）——声明式写 UI，不碰实体。
 */
public final class FluxMenuPlugin extends JavaPlugin implements Listener {

    /** 一次打开 = 一个 Flux 实例 + 一块屏幕位姿 + 一份界面状态。 */
    public static final class Session {
        public final Flux flux;
        public final TestPanel panel;
        public final Location center;
        public final Vector3f xAxis;
        public final Vector3f yAxis;
        public final Vector3f zAxis;
        boolean clickPending;
        long openedAt = System.currentTimeMillis();

        Session(Flux flux, TestPanel panel, Location center, Vector3f xAxis, Vector3f yAxis, Vector3f zAxis) {
            this.flux = flux;
            this.panel = panel;
            this.center = center;
            this.xAxis = xAxis;
            this.yAxis = yAxis;
            this.zAxis = zAxis;
        }
    }

    private final Map<UUID, Session> sessions = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Flux.setPoolFactory(BukkitUIPool::new);
        BukkitUIPool.configure(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tickAll, 1L, 1L);
        getLogger().info("FluxMenu 已启用：FluxUI IMGUI 渲染层就绪");
    }

    @Override
    public void onDisable() {
        new ArrayList<>(sessions.keySet()).forEach(id -> {
            Session s = sessions.remove(id);
            if (s != null) s.flux.destroy();
        });
    }

    // ------------------------------------------------------------------ 生命周期

    public void open(Player player) {
        close(player);

        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().clone();
        dir.setY(0);
        if (dir.lengthSquared() < 1e-6) dir = new Vector(0, 0, 1);
        dir.normalize();

        // 屏幕放在眼前水平方向 3.2 格；朝向玩家（zAxis 指向玩家）。
        Location center = eye.clone().add(dir.clone().multiply(3.2));
        Vector3f zAxis = new Vector3f((float) -dir.getX(), 0f, (float) -dir.getZ()).normalize();
        Vector3f yAxis = new Vector3f(0f, 1f, 0f);
        Vector3f xAxis = new Vector3f(zAxis).cross(yAxis).normalize();

        TestPanel panel = new TestPanel(player.getName());
        Flux flux = new Flux(player.getUniqueId(), f -> {
            Session current = sessions.get(player.getUniqueId());
            if (current == null) return;
            panel.render(f, player, current);
        });
        sessions.put(player.getUniqueId(), new Session(flux, panel, center, xAxis, yAxis, zAxis));
    }

    public void close(Player player) {
        Session s = sessions.remove(player.getUniqueId());
        if (s != null) s.flux.destroy();
    }

    // ------------------------------------------------------------------ 每 tick 驱动

    private void tickAll() {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline()) {
                Session s = sessions.remove(id);
                if (s != null) s.flux.destroy();
                continue;
            }
            Session s = sessions.get(id);
            if (s == null) continue;
            try {
                Vector3d origin = new Vector3d(player.getEyeLocation().getX(),
                        player.getEyeLocation().getY(), player.getEyeLocation().getZ());
                Vector d = player.getLocation().getDirection();
                Vector3d direction = new Vector3d(d.getX(), d.getY(), d.getZ());

                BukkitUIPool.setViewer(id);
                s.flux.updatePlayerRay(id, origin, direction);
                if (s.clickPending) {
                    s.clickPending = false;
                    s.flux.registerPlayerClick(id);
                }
                s.flux.tick();
            } catch (Throwable t) {
                getLogger().warning("渲染失败，已关闭 " + player.getName() + " 的面板: " + t);
                t.printStackTrace();
                close(player);
            } finally {
                BukkitUIPool.clearViewer();
            }
        }
    }

    // ------------------------------------------------------------------ 输入

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s == null) return;
        Action action = event.getAction();
        if (action == Action.PHYSICAL) return;
        if (action.isLeftClick() || action.isRightClick()) {
            s.clickPending = true;
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (getConfig().getBoolean("auto-open-on-join", true)) {
            Bukkit.getScheduler().runTaskLater(this, () -> open(event.getPlayer()), 10L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        close(event.getPlayer());
    }

    // ------------------------------------------------------------------ 命令

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("该命令只能由玩家执行");
            return true;
        }
        switch (args.length == 0 ? "open" : args[0].toLowerCase()) {
            case "close" -> {
                close(player);
                player.sendMessage("§7[FluxMenu] 面板已关闭");
            }
            case "stats" -> {
                Collection<TextDisplay> displays = player.getWorld()
                        .getEntitiesByClass(TextDisplay.class);
                long tagged = displays.stream()
                        .filter(e -> e.getScoreboardTags().contains(BukkitUIPool.TAG)).count();
                player.sendMessage("§7[FluxMenu] 会话=" + sessions.size()
                        + "  本世界 FluxMenu 实体=" + tagged
                        + "  （全服 TextDisplay=" + displays.size() + "）");
            }
            case "open", "reopen" -> {
                open(player);
                player.sendMessage("§a[FluxMenu] 面板已打开：左键/右键点击按钮");
            }
            default -> player.sendMessage("§e用法: /fluxmenu [close|stats|reopen]");
        }
        return true;
    }
}
