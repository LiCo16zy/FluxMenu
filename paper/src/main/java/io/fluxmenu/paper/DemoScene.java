package io.fluxmenu.paper;

import io.fluxmenu.core.Color;
import io.fluxmenu.core.ImageRef;
import io.fluxmenu.core.Ui;
import org.bukkit.entity.Player;

import java.util.List;

/** 演示界面：窗口控件 + 大图 + 缩略图行（全部来自资源包字形）。 */
public final class DemoScene {

    private static final Color IMAGE_BG = Color.argb(160, 10, 12, 18);

    public static void render(Ui ui, Player player, FluxMenuPlugin plugin, DemoState state) {
        ui.beginWindow("FluxMenu v0.2", -2.2f, 1.2f);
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
        ui.text("tip", "§8左键点按钮；准星离开面板自动失效");
        ui.endWindow();

        List<ImageRef> images = plugin.images().all();
        if (images.isEmpty()) {
            ui.textAbs("noimg", "§c资源包还没生成（看控制台）", 0f, 0.2f, 0.6f);
            return;
        }

        if (state.showBig) {
            ImageRef big = images.get(0);
            float w = state.imageWidth;
            float h = big.heightForWidth(w);
            ui.rectAbs("big.bg", 1.15f, 1.2f, w + 0.08f, h + 0.08f, IMAGE_BG);
            ui.imageAbs("big.img", big, 1.19f, 1.16f, w);
        }

        int thumbs = Math.min(images.size() - 1, 6);
        for (int i = 0; i < thumbs; i++) {
            ImageRef ref = images.get(i + 1);
            float x = -2.2f + i * 0.55f;
            ui.rectAbs("th.bg." + i, x, -0.72f, 0.5f, 0.36f, IMAGE_BG);
            ui.imageAbs("th." + i, ref, x + 0.02f, -0.74f, 0.46f);
        }
    }
}