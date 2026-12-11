package io.fluxmenu.paper;

import io.fluxmenu.core.AnimationRef;
import io.fluxmenu.core.Color;
import io.fluxmenu.core.ImageRef;
import io.fluxmenu.core.Ui;
import org.bukkit.entity.Player;

import java.util.List;

/** 演示界面：窗口控件 + 大图 + 缩略图行（imageRow）+ GIF。 */
public final class DemoScene implements Scene {

    private static final Color IMAGE_BG = Color.argb(160, 10, 12, 18);

    private final DemoState state = new DemoState();

    public DemoState state() { return state; }

    @Override
    public void render(Ui ui, Player player, FluxMenuPlugin plugin, boolean imagesEnabled) {
        ui.beginWindow("FluxMenu v0.5", -2.2f, 1.2f);
        ui.text("hello", "§7玩家 §f" + player.getName() + "  §8| §7字形图片通道");

        if (ui.button("btn.act", "§f点我")) {
            state.clicks++;
            state.lastAction = "点击 " + state.clicks;
            player.playSound(player.getLocation(), "ui.button.click", 0.6f, 1.4f);
        }
        ui.sameLine();
        if (ui.button("btn.close", "§f关闭")) {
            plugin.close(player);
            return;
        }

        state.showBig = ui.checkbox("chk.big", "§7显示大图", state.showBig);
        state.imageWidth = ui.sliderFloat("sld.w", "§7图片宽度", state.imageWidth, 0.6f, 2.6f);
        ui.text("status", "§8最近: §7" + state.lastAction);
        ui.text("tip", "§8左键点按钮；屏幕在身后自动失效");
        ui.endWindow();

        if (!imagesEnabled) {
            ui.textAbs("nopack", "§c资源包未加载：图片已隐藏（接受服务器资源包后恢复）", 0f, 0.2f, 0.55f);
            return;
        }

        List<ImageRef> images = plugin.images().all();
        List<AnimationRef> animations = plugin.images().animations();
        if (images.isEmpty() && animations.isEmpty()) {
            ui.textAbs("noimg", "§e图片目录为空或还没生成完（看控制台）", 0f, 0.2f, 0.55f);
            return;
        }

        if (state.showBig && !images.isEmpty()) {
            ImageRef big = images.get(0);
            float w = state.imageWidth;
            float h = big.heightForWidth(w);
            ui.rectAbs("big.bg", 1.15f, 1.2f, w + 0.08f, h + 0.08f, IMAGE_BG);
            ui.imageAbs("big.img", big, 1.19f, 1.16f, w);
        }

        if (!animations.isEmpty()) {
            AnimationRef anim = animations.get(0);
            long tick = player.getWorld().getGameTime();
            ui.imageAbs("gif.0", anim.frameAt(tick), 1.19f, -0.30f, 1.2f);
        }

        var slices = plugin.images().nineSlices();
        if (!slices.isEmpty()) {
            ui.nineSlice("ns", slices.get(0), 1.25f, -0.95f, 1.45f, 0.55f, 0.16f);
            ui.textAbs("ns.tip", "§89 个实体画九宫格", 1.97f, -1.12f, 0.32f);
        }

        List<ImageRef> row = images.subList(1, Math.min(images.size(), 7));
        if (!row.isEmpty()) {
            float rowW = 0.52f * row.size();
            ui.rectAbs("th.bg", -2.2f, -0.72f, rowW + 0.04f, 0.38f, IMAGE_BG);
            ui.imageRow("th.row", row, -2.18f, -0.74f, rowW);
            ui.textAbs("th.tip", "§8上面 " + row.size() + " 张图 = 1 个实体（imageRow）",
                    -2.2f + rowW / 2f, -0.90f, 0.34f);
        }
    }
}