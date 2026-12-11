package io.fluxmenu.paper;

import io.fluxmenu.core.Basis;
import io.fluxmenu.core.DrawList;
import io.fluxmenu.core.Ui;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.joml.Vector3d;

/** 一个玩家 + 一块屏幕 + 一个实体池（可选：Marker 锚点、Interaction 点击门）。 */
public final class Session {

    private final FluxMenuPlugin plugin;
    private final Player player;
    private Basis basis;
    private final Mode mode;
    private boolean budgetWarned;
    private final Location anchor;
    private final Ui ui;
    private final DisplayPool pool;
    private final Scene scene;
    private Marker marker;
    private Interaction gate;
    private boolean clickPending;

    public Session(FluxMenuPlugin plugin, Player player, Basis basis, Location anchor, Mode mode, Scene scene) {
        this.plugin = plugin;
        this.player = player;
        this.basis = basis;
        this.mode = mode;
        this.scene = scene;
        this.anchor = anchor.clone();
        this.ui = new Ui();
        this.pool = new DisplayPool(plugin, anchor, player.getUniqueId(), basis);
    }

    public Player player() { return player; }

    public Basis basis() { return basis; }

    public Mode mode() { return mode; }

    public String pointerInfo() { return ui.pointerInfo(); }

    public void attachMarker() {
        marker = anchor.getWorld().spawn(anchor, Marker.class);
        marker.setPersistent(false);
        marker.addScoreboardTag("fluxmenu.anchor");
    }

    /** Interaction 点击门：只对拥有者可见，事件里再校验玩家。 */
    public void attachGate(float width, float height) {
        gate = anchor.getWorld().spawn(anchor, Interaction.class, e -> {
            e.setInteractionWidth(width);
            e.setInteractionHeight(height);
            e.setResponsive(true);
            e.setPersistent(false);
            e.setVisibleByDefault(false);
            e.addScoreboardTag("fluxmenu.gate");
        });
        player.showEntity(plugin, gate);
    }

    public boolean isGate(org.bukkit.entity.Entity entity) {
        return gate != null && gate.getUniqueId().equals(entity.getUniqueId());
    }

    public void click() { clickPending = true; }

    public enum Mode { FIXED, FOLLOW, FACE }

    /** 返回 false 表示应当关闭。 */
    public boolean tick(double maxDistance) {
        Location eye = player.getEyeLocation();
        if (mode == Mode.FOLLOW) {
            Vector3d flat = FluxMenuPlugin.flatDirection(player);
            basis = Basis.facing(new Vector3d(eye.getX(), eye.getY(), eye.getZ()), flat,
                    Math.sqrt(eye.distanceSquared(anchor)));
            pool.setBasis(basis);
        } else if (mode == Mode.FACE) {
            Vector3d toEye = new Vector3d(eye.getX(), eye.getY(), eye.getZ()).sub(basis.origin());
            basis = Basis.facingAt(basis.origin(), toEye);
            pool.setBasis(basis);
        }
        if (!eye.getWorld().equals(anchor.getWorld())) return false;
        if (eye.distanceSquared(anchor) > maxDistance * maxDistance) return false;

        Vector3d dir = player.getLocation().getDirection().toVector3d();
        Vector3d hit = basis.intersect(new Vector3d(eye.getX(), eye.getY(), eye.getZ()), dir);
        ui.pointer(hit == null ? 9999f : (float) hit.x, hit == null ? 9999f : (float) hit.y, clickPending);
        clickPending = false;

        ui.begin();
        scene.render(ui, player, plugin, plugin.imagesAllowed(player.getUniqueId()));
        DrawList frame = ui.end();
        // 渲染过程中可能被 close()/open() 换掉：此时旧池必须销毁，且不能再画这一帧（否则会复活实体）。
        if (plugin.sessionOf(player) != this) {
            pool.destroy();
            return false;
        }
        pool.beginFrame();
        frame.commands().forEach(pool::draw);
        pool.endFrame();
        int count = pool.entityCount();
        if (!budgetWarned && count > plugin.maxEntities()) {
            budgetWarned = true;
            plugin.getLogger().warning("界面实体数 " + count + " 超过预算 " + plugin.maxEntities()
                    + "，建议合图或减少控件（玩家 " + player.getName() + "）");
        }
        return true;
    }

    public void close() {
        pool.destroy();
        if (marker != null) { marker.remove(); marker = null; }
        if (gate != null) { gate.remove(); gate = null; }
    }
}
