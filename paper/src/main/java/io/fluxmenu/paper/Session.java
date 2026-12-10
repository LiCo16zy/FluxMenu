package io.fluxmenu.paper;

import io.fluxmenu.core.Basis;
import io.fluxmenu.core.DrawList;
import io.fluxmenu.core.Ui;
import org.bukkit.Location;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.joml.Vector3d;

/** 一个玩家 + 一块屏幕 + 一个实体池。 */
public final class Session {

    private final FluxMenuPlugin plugin;
    private final Player player;
    private final Basis basis;
    private final Location anchor;
    private final Ui ui;
    private final DisplayPool pool;
    private final DemoState state = new DemoState();
    private Marker marker;
    private boolean clickPending;

    public Session(FluxMenuPlugin plugin, Player player, Basis basis, Location anchor) {
        this.plugin = plugin;
        this.player = player;
        this.basis = basis;
        this.anchor = anchor.clone();
        this.ui = new Ui(basis);
        this.pool = new DisplayPool(plugin, anchor, player.getUniqueId(), basis);
    }

    public Player player() { return player; }
    public Basis basis() { return basis; }
    public Location anchor() { return anchor.clone(); }

    public void attachMarker() {
        marker = anchor.getWorld().spawn(anchor, Marker.class);
        marker.setPersistent(false);
        marker.addScoreboardTag("fluxmenu.anchor");
    }

    public void click() { clickPending = true; }

    /** 返回 false 表示应当关闭。 */
    public boolean tick(double maxDistance) {
        Location eye = player.getEyeLocation();
        if (!eye.getWorld().equals(anchor.getWorld())) return false;
        if (eye.distanceSquared(anchor) > maxDistance * maxDistance) return false;
        if (!basis.isInFront(new Vector3d(eye.getX(), eye.getY(), eye.getZ()))) return false;

        Vector3d dir = player.getLocation().getDirection().toVector3d();
        Vector3d hit = basis.intersect(new Vector3d(eye.getX(), eye.getY(), eye.getZ()), dir);
        ui.pointer(hit == null ? 9999f : (float) hit.x, hit == null ? 9999f : (float) hit.y, clickPending);
        clickPending = false;

        ui.begin();
        DemoScene.render(ui, player, plugin, state);
        DrawList frame = ui.end();
        pool.beginFrame();
        frame.commands().forEach(pool::draw);
        pool.endFrame();
        return true;
    }

    public void close() {
        pool.destroy();
        if (marker != null) { marker.remove(); marker = null; }
    }
}