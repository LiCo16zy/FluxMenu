package io.fluxmenu.paper;

import io.fluxmenu.core.Basis;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Vector3d;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FluxMenuPlugin extends JavaPlugin implements Listener {

    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<UUID, PlayerResourcePackStatusEvent.Status> packStatus = new HashMap<>();
    private final ImageRegistry images = new ImageRegistry();
    private volatile PackBuilder.Result pack;
    private volatile double maxDistance = 24;
    private volatile int maxEntities = 150;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        maxDistance = getConfig().getDouble("max-distance", 24);
        maxEntities = getConfig().getInt("max-entities", 300);
        rebuildPack();
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, this::tickAll, 1L, 1L);
        saveResource("menus/shop.yml", false);
        getLogger().info("FluxMenu v0.6 已启用");
    }

    @Override
    public void onDisable() {
        new ArrayList<>(sessions.keySet()).forEach(this::closeById);
    }

    // ------------------------------------------------------------------ 资源包

    public void rebuildPack() {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            try {
                Path dir = Path.of(getConfig().getString("images-dir", "images"));
                if (!dir.isAbsolute()) dir = getDataFolder().toPath().resolve(dir);
                PackBuilder builder = new PackBuilder(dir,
                        getDataFolder().toPath().resolve("pack"),
                        getConfig().getInt("max-image-size", 1024),
                        getConfig().getInt("max-images", 12));
                PackBuilder.Result result = builder.build(images);
                pack = result;
                getLogger().info("资源包: " + result.zip() + " | 图片=" + result.images().size()
                        + " 动画=" + result.animations().size() + " | sha1=" + result.sha1());
                if (!result.skipped().isEmpty()) {
                    getLogger().warning("跳过: " + String.join(", ", result.skipped()));
                }
            } catch (Exception e) {
                getLogger().severe("资源包生成失败: " + e);
                e.printStackTrace();
            }
        });
    }

    public ImageRegistry images() { return images; }

    public int maxEntities() { return maxEntities; }

    public PackBuilder.Result pack() { return pack; }

    /** 没见过状态 / 已接受 -> 显示图片；拒绝或失败 -> 隐藏图片。 */
    public boolean imagesAllowed(UUID id) {
        var status = packStatus.get(id);
        return status == null || status == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED
                || status == PlayerResourcePackStatusEvent.Status.ACCEPTED;
    }

    // ------------------------------------------------------------------ 会话

    public void open(Player player) {
        open(player, new DemoScene(), defaultMode());
    }

    public void open(Player player, Scene scene) {
        open(player, scene, defaultMode());
    }

    private Session.Mode defaultMode() {
        return switch (String.valueOf(getConfig().getString("follow-mode", "fixed")).toLowerCase()) {
            case "player" -> Session.Mode.FOLLOW;
            case "face" -> Session.Mode.FACE;
            default -> Session.Mode.FIXED;
        };
    }

    /** 水平朝向只取 yaw，低头/抬头时也稳定。 */
    public static Vector3d flatDirection(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector3d(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    public void open(Player player, Scene scene, Session.Mode mode) {
        close(player);
        Location eye = player.getEyeLocation();
        Vector3d flat = flatDirection(player);

        double distance = getConfig().getDouble("screen-distance", 3.6);
        Basis basis = Basis.facing(
                new Vector3d(eye.getX(), eye.getY(), eye.getZ()),
                flat,
                distance);

        Vector3d origin = basis.origin();
        Location anchor = new Location(eye.getWorld(), origin.x, origin.y, origin.z);
        Session session = new Session(this, player, basis, anchor, mode, scene);
        if (getConfig().getBoolean("use-marker-anchor", false)) session.attachMarker();
        if (getConfig().getBoolean("interaction-hitbox", false)) session.attachGate(5.6f, 4.6f);
        sessions.put(player.getUniqueId(), session);
    }

    public void close(Player player) {
        Session s = sessions.remove(player.getUniqueId());
        if (s != null) s.close();
    }

    public Session sessionOf(Player player) { return sessions.get(player.getUniqueId()); }

    private void closeById(UUID id) {
        Session s = sessions.remove(id);
        if (s != null) s.close();
    }

    private void tickAll() {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Session s = sessions.get(id);
            if (s == null) continue;
            Player p = s.player();
            if (!p.isOnline()) { closeById(id); continue; }
            try {
                if (!s.tick(maxDistance)) closeById(id);
            } catch (Throwable t) {
                getLogger().warning("渲染失败，关闭 " + p.getName() + ": " + t);
                t.printStackTrace();
                closeById(id);
            }
        }
    }

    // ------------------------------------------------------------------ 事件

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent event) {
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s == null) return;
        Action action = event.getAction();
        if (action == Action.PHYSICAL) return;
        if (action.isLeftClick() || action.isRightClick()) {
            s.click();
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction)) return;
        Session s = sessions.get(event.getPlayer().getUniqueId());
        if (s == null || !s.isGate(event.getRightClicked())) return;
        event.setCancelled(true);
        s.click();
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        Session s = sessions.get(player.getUniqueId());
        if (s == null || !s.isGate(event.getEntity())) return;
        event.setCancelled(true);
        s.click();
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        packStatus.put(event.getPlayer().getUniqueId(), event.getStatus());
        // 状态由每 tick 的 imagesAllowed() 读取，这里只记录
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
        packStatus.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ 命令

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("该命令只能由玩家执行");
            return true;
        }
        String sub = args.length == 0 ? "open" : args[0].toLowerCase();
        switch (sub) {
            case "open", "reopen" -> { open(player); player.sendMessage("§a[FluxMenu] 已打开"); }
            case "close" -> { close(player); player.sendMessage("§7[FluxMenu] 已关闭"); }
            case "menu" -> {
                if (args.length < 2) { player.sendMessage("§e用法: /fluxmenu menu <名字>"); return true; }
                var file = new java.io.File(getDataFolder(), "menus/" + args[1] + ".yml");
                if (!file.isFile()) { player.sendMessage("§c找不到菜单: " + file); return true; }
                MenuDefinition def = MenuDefinition.load(file);
                Session.Mode mode = def.follow != null
                        ? (def.follow ? Session.Mode.FOLLOW : Session.Mode.FIXED)
                        : defaultMode();
                if (def.face != null && def.face) mode = Session.Mode.FACE;
                open(player, new YamlScene(def), mode);
                player.sendMessage("§a[FluxMenu] 已打开菜单 " + args[1]);
            }
            case "debug" -> {
                Session s = sessions.get(player.getUniqueId());
                if (s == null) { player.sendMessage("§7[FluxMenu] 无会话"); return true; }
                var b = s.basis();
                player.sendMessage(String.format("§7origin=%.2f,%.2f,%.2f normal=%.2f,%.2f,%.2f",
                        b.origin().x, b.origin().y, b.origin().z, b.normal().x, b.normal().y, b.normal().z));
                player.sendMessage("§7指针: " + s.pointerInfo());
                player.sendMessage("§7mode=" + s.mode() + " yaw=" + String.format("%.1f", player.getLocation().getYaw()));
            }
            case "pack" -> {
                PackBuilder.Result p = pack;
                if (p == null) player.sendMessage("§c资源包还没生成完");
                else player.sendMessage("§7[FluxMenu] " + p.zip() + " 图片=" + p.images().size()
                        + " 动画=" + p.animations().size() + " sha1=" + p.sha1());
            }
            case "reload-images" -> { rebuildPack(); player.sendMessage("§e[FluxMenu] 正在重新生成资源包…"); }
            case "stats" -> {
                int tagged = 0;
                for (TextDisplay d : player.getWorld().getEntitiesByClass(TextDisplay.class)) {
                    if (d.getScoreboardTags().contains("fluxmenu")) tagged++;
                }
                player.sendMessage("§7[FluxMenu] 会话=" + sessions.size() + " 本世界实体=" + tagged
                        + " 资源=" + images.size());
            }
            default -> player.sendMessage("§e用法: /fluxmenu [open|close|pack|reload-images|stats]");
        }
        return true;
    }
}
