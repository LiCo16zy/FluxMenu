package io.fluxmenu.paper;

import io.fluxmenu.core.Basis;
import io.fluxmenu.core.Color;
import io.fluxmenu.core.Command;
import io.fluxmenu.core.Pool;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Matrix4d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * TextDisplay 实体池：按 id 复用、每帧回收未使用的实体。
 * 矩形用"空格 + 背景色"实现（FluxUI 的常量，来源见 THIRD_PARTY_NOTICES）。
 */
public final class DisplayPool implements Pool {

    /** 空格背景的基准尺寸，8.08 x 3.66 是 FluxUI/ArcMenu 验证过的值。 */
    private static final Matrix4d UNIT_RECT = new Matrix4d()
            .translate(0.4f, 0f, 0f)
            .scale(8.08f, 3.66f, 1f);

    private final Plugin plugin;
    private final Location anchor;
    private final UUID owner;
    private final Matrix4d rotation = new Matrix4d();
    private final org.joml.Vector3d delta = new org.joml.Vector3d();
    private final org.joml.Vector3d anchorPos;
    private final Map<String, List<TextDisplay>> cache = new HashMap<>();
    private final Set<String> active = new HashSet<>();

    public DisplayPool(Plugin plugin, Location anchor, UUID owner, Basis basis) {
        this.plugin = plugin;
        this.anchor = anchor.clone();
        this.owner = owner;
        this.anchorPos = new org.joml.Vector3d(anchor.getX(), anchor.getY(), anchor.getZ());
        setBasis(basis);
    }

    /** 跟随模式每 tick 更新：旋转取新基，位移取"新原点 - 实体锚点"。 */
    public void setBasis(Basis basis) {
        this.rotation.set(basis.baseMatrix());
        this.rotation.m03(0).m13(0).m23(0);
        this.delta.set(basis.origin()).sub(anchorPos);
    }

    public int entityCount() {
        return cache.values().stream().mapToInt(List::size).sum();
    }

    private Matrix4d world(Matrix4d local) {
        return new Matrix4d().translate(delta).mul(rotation).mul(local);
    }

    @Override
    public void beginFrame() { active.clear(); }

    @Override
    public void endFrame() {
        List<String> dead = new ArrayList<>();
        for (Map.Entry<String, List<TextDisplay>> e : cache.entrySet()) {
            if (!active.contains(e.getKey())) {
                e.getValue().forEach(TextDisplay::remove);
                dead.add(e.getKey());
            }
        }
        dead.forEach(cache::remove);
    }

    @Override
    public void destroy() {
        cache.values().forEach(list -> list.forEach(TextDisplay::remove));
        cache.clear();
        active.clear();
    }

    @Override
    public void draw(Command command) {
        active.add(command.id());
        if (command instanceof Command.Text t) drawText(t);
        else if (command instanceof Command.Rect r) drawRect(r);
    }

    private void drawText(Command.Text c) {
        TextDisplay d = one(c.id());
        Component text = Component.text(c.text());
        if (c.font() != null) text = text.font(Key.key("fluxmenu", "ui"));
        d.text(text);
        d.setAlignment(toAlignment(c.align()));
        d.setTextOpacity((byte) Math.max(0, Math.min(255, c.opacity())));
        d.setShadowed(c.shadow());
        d.setDefaultBackground(false);
        d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
        apply(d, world(c.matrix()), Display.Billboard.FIXED);
    }

    private void drawRect(Command.Rect c) {
        TextDisplay d = one(c.id());
        d.text(Component.text(" "));
        d.setDefaultBackground(false);
        d.setAlignment(TextDisplay.TextAlignment.CENTER);
        Color col = c.color();
        d.setBackgroundColor(org.bukkit.Color.fromARGB(col.a(), col.r(), col.g(), col.b()));
        apply(d, world(new Matrix4d(c.matrix()).mul(UNIT_RECT)), Display.Billboard.FIXED);
    }

    private void apply(TextDisplay d, Matrix4d m, Display.Billboard billboard) {
        d.setBillboard(billboard);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setInterpolationDuration(0);
        d.setTransformationMatrix(toF(m));
    }

    private TextDisplay one(String id) {
        List<TextDisplay> list = cache.get(id);
        if (list != null && list.size() == 1) return list.get(0);
        if (list != null) list.forEach(TextDisplay::remove);
        TextDisplay d = spawn();
        list = new ArrayList<>(1);
        list.add(d);
        cache.put(id, list);
        return d;
    }

    private TextDisplay spawn() {
        TextDisplay d = anchor.getWorld().spawn(anchor, TextDisplay.class);
        d.setPersistent(false);
        d.setGravity(false);
        d.setInvulnerable(true);
        d.addScoreboardTag("fluxmenu");
        d.setVisibleByDefault(false);
        d.setBillboard(Display.Billboard.FIXED);
        d.setBrightness(new Display.Brightness(15, 15));
        d.setDefaultBackground(false);
        d.setShadowed(false);
        d.setTextOpacity((byte) 255);
        if (owner != null) {
            Player p = Bukkit.getPlayer(owner);
            if (p != null) p.showEntity(plugin, d);
        }
        return d;
    }

    private static TextDisplay.TextAlignment toAlignment(io.fluxmenu.core.Align align) {
        return switch (align) {
            case LEFT -> TextDisplay.TextAlignment.LEFT;
            case RIGHT -> TextDisplay.TextAlignment.RIGHT;
            case CENTER -> TextDisplay.TextAlignment.CENTER;
        };
    }

    private static Matrix4f toF(Matrix4d m) {
        Matrix4f f = new Matrix4f();
        f.set(m);
        return f;
    }
}
