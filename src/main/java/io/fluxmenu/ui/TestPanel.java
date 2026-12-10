package io.fluxmenu.ui;

import com.wiyuka.fluxUI.renderer.Flux;
import io.fluxmenu.FluxMenuPlugin;
import org.bukkit.entity.Player;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Locale;

/**
 * 测试面板：全部 UI 都在 render() 里"声明"，不缓存任何实体。
 *
 * 重点演示三件事：
 *   1. 自动排版（beginWindow / sameLine / 控件）；
 *   2. 绝对坐标绘制（drawAbsRect / textAbs / triangle）；
 *   3. 原生插值动画（interpolation + 每 tick 改变量即可）。
 */
public final class TestPanel {

    private static final Flux.FluxColor ACCENT = Flux.FluxColor.fromARGB(255, 66, 150, 250);
    private static final Flux.FluxColor ACCENT_SOFT = Flux.FluxColor.fromARGB(180, 120, 190, 255);
    private static final Flux.FluxColor PANEL_BG = Flux.FluxColor.fromARGB(190, 14, 18, 26);
    private static final Flux.FluxColor DIM = Flux.FluxColor.fromARGB(255, 120, 130, 145);

    private final String playerName;

    private boolean particles = true;
    private float volume = 65f;
    private Flux.FluxColor theme = ACCENT;
    private int clicks;
    private String lastAction = "等待输入";
    private long openTick = -1;

    public TestPanel(String playerName) {
        this.playerName = playerName;
    }

    public void render(Flux flux, Player player, FluxMenuPlugin.Session session) {
        if (openTick < 0) openTick = player.getWorld().getGameTime();
        long tick = player.getWorld().getGameTime() - openTick;
        float seconds = tick / 20f;

        Flux.FluxLocation loc = new Flux.FluxLocation(
                session.center.getWorld().getName(),
                session.center.getX(), session.center.getY(), session.center.getZ());

        flux.screen(loc, toD(session.xAxis), toD(session.yAxis), toD(session.zAxis), "fluxmenu:main");
        flux.zStep(0.0015f);

        // ---------------------------------------------------------- 主窗口（自动排版）
        flux.pushMatrix();
        flux.translate(-2.4f, 1.4f, 0f);
        flux.interpolation(0);
        flux.beginWindow("FluxMenu · 测试面板", 0f, 0f);

        flux.text("welcome", "§7玩家 §f" + playerName + "§8  |  §7运行 §f" + String.format(Locale.ROOT, "%.1f", seconds) + "s");
        flux.text("subtitle", "§8FluxUI IMGUI · 每 tick 声明式重绘 · 无资源包");

        if (flux.button("btn_play", "§f开始游戏")) {
            clicks++;
            lastAction = "开始游戏 (" + clicks + ")";
            player.playSound(player.getLocation(), "ui.button.click", 0.7f, 1.4f);
        }
        flux.sameLine();
        if (flux.button("btn_settings", "§f设置")) {
            clicks++;
            lastAction = "设置";
            player.playSound(player.getLocation(), "ui.button.click", 0.7f, 1.0f);
        }

        particles = flux.checkbox("chk_particles", "§7开启粒子特效", particles);
        volume = flux.sliderFloat("sld_volume", "§7界面音量", volume, 0f, 100f);
        flux.colorEdit3("col_theme", "§7主题色", theme);

        flux.text("status", "§8最近操作: §7" + lastAction + "§8   点击次数: §7" + clicks);
        flux.text("hint", "§8提示: 左键或右键都能触发控件；/fluxmenu close 关闭");

        flux.endWindow();
        flux.popMatrix();

        // ---------------------------------------------------------- 自定义绘制区
        float pulse = (float) (0.5f + 0.5f * Math.sin(tick * 0.12f));
        float progress = Math.max(0f, Math.min(1f, volume / 100f));

        flux.pushMatrix();
        flux.translate(1.05f, 1.4f, 0f);
        flux.interpolation(0);

        flux.drawAbsRect("box_panel", 0f, 0f, 2.5f, 1.5f, PANEL_BG);
        flux.drawAbsRect("box_accent", 0f, 0f, 2.5f, 0.02f, ACCENT);

        flux.textAbs("box_title", "§f自定义绘制区", 1.25f, -0.22f, 0.55f, 255, Flux.FluxTextAlignment.CENTER);
        flux.textAbs("box_sub", "§8rect · triangle · 原生插值", 1.25f, -0.40f, 0.38f, 255, Flux.FluxTextAlignment.CENTER);

        flux.triangle("tri_logo",
                new Vector3d(0.26, -0.62, 0),
                new Vector3d(0.26, -0.98, 0),
                new Vector3d(0.56, -0.80, 0),
                ACCENT_SOFT);
        flux.textAbs("box_desc", "§7三角形也是原版实体", 1.55f, -0.80f, 0.38f, 255, Flux.FluxTextAlignment.CENTER);

        flux.drawAbsRect("bar_bg", 0.26f, -1.10f, 1.98f, 0.10f, Flux.FluxColor.fromARGB(255, 32, 40, 54));
        if (progress > 0f) {
            flux.drawAbsRect("bar_fill", 0.26f, -1.10f, 1.98f * progress, 0.10f, ACCENT);
        }
        flux.textAbs("bar_text", "§7进度 §f" + Math.round(progress * 100) + "%", 1.25f, -1.32f, 0.38f, 255, Flux.FluxTextAlignment.CENTER);

        // 每 tick 改变位置 + interpolation(3)：客户端在两个 tick 之间补间
        flux.interpolation(3);
        flux.drawAbsRect("pulse", 0.26f + 1.95f * pulse, -0.46f, 0.10f, 0.10f, Flux.FluxColor.fromARGB(220, 255, 210, 90));
        flux.interpolation(0);

        flux.popMatrix();
        flux.endScreen();
    }

    private static Vector3d toD(Vector3f v) {
        return new Vector3d(v.x, v.y, v.z);
    }
}
