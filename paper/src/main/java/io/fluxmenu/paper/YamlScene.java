package io.fluxmenu.paper;

import io.fluxmenu.core.Color;
import io.fluxmenu.core.ImageRef;
import io.fluxmenu.core.Ui;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** 把 MenuDefinition 画出来；按钮点击执行 action。 */
public final class YamlScene implements Scene {

    private static final Color BG = Color.argb(210, 14, 18, 26);
    private static final Color TITLE_BG = Color.argb(255, 45, 60, 90);

    private final MenuDefinition def;

    public YamlScene(MenuDefinition def) { this.def = def; }

    @Override
    public void render(Ui ui, Player player, FluxMenuPlugin plugin, boolean imagesEnabled) {
        if (def.background) {
            ui.rectAbs("menu.bg", def.x, def.y, def.width, def.height, BG);
            ui.rectAbs("menu.title", def.x, def.y, def.width, 0.26f, TITLE_BG);
            ui.textAbs("menu.title.text", "§f" + def.title, def.x + def.width / 2f, def.y - 0.13f, 0.55f);
        }
        for (MenuDefinition.Widget w : def.widgets) {
            float wx = def.x + w.x();
            float wy = def.y + w.y();
            switch (w.type()) {
                case "text" -> ui.textAbs(w.id(), w.text(), wx, wy, w.scale());
                case "button" -> {
                    if (ui.buttonAbs(w.id(), w.text(), wx, wy)) run(player, plugin, w.action());
                }
                case "rect" -> ui.rectAbs(w.id(), wx, wy, w.w(), w.h() > 0 ? w.h() : 0.22f, BG);
                case "image" -> {
                    if (!imagesEnabled) break;
                    ImageRef ref = plugin.images().get(w.source());
                    if (ref == null) {
                        ui.textAbs(w.id() + ".missing", "§c缺图: " + w.source(), wx, wy, 0.4f);
                        break;
                    }
                    ui.imageAbs(w.id(), ref, wx, wy, w.w() > 0 ? w.w() : 1.0f);
                }
                case "nineSlice" -> {
                    if (!imagesEnabled) break;
                    var ns = plugin.images().getNineSlice(w.source());
                    if (ns == null) {
                        ui.textAbs(w.id() + ".missing", "§c缺九宫格: " + w.source(), wx, wy, 0.4f);
                        break;
                    }
                    float nw = w.w() > 0 ? w.w() : 1.4f;
                    float nh = w.h() > 0 ? w.h() : 0.6f;
                    ui.nineSlice(w.id(), ns, wx, wy, nw, nh, w.scale());
                }
                case "imageRow" -> {
                    if (!imagesEnabled) break;
                    List<ImageRef> refs = new ArrayList<>();
                    for (String s : w.sources()) {
                        ImageRef r = plugin.images().get(s);
                        if (r != null) refs.add(r);
                    }
                    if (refs.isEmpty()) {
                        ui.textAbs(w.id() + ".missing", "§c缺图: " + String.join(",", w.sources()), wx, wy, 0.4f);
                        break;
                    }
                    float width = w.w() > 0 ? w.w() : 0.52f * refs.size();
                    ui.imageRow(w.id(), refs, wx, wy, width);
                }
                default -> ui.textAbs(w.id(), "§c未知控件: " + w.type(), wx, wy, 0.4f);
            }
        }
    }

    private void run(Player player, FluxMenuPlugin plugin, String action) {
        if (action == null || action.isBlank()) return;
        int colon = action.indexOf(':');
        String kind = colon < 0 ? action : action.substring(0, colon);
        String arg = colon < 0 ? "" : action.substring(colon + 1).trim();
        switch (kind) {
            case "close" -> plugin.close(player);
            case "message" -> player.sendMessage(arg.replace("&", "§"));
            case "command" -> player.performCommand(arg);
            case "sound" -> player.playSound(player.getLocation(), arg, 0.8f, 1.2f);
            case "console" -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), arg.replace("%player%", player.getName()));
            default -> player.sendMessage("§c未知动作: " + action);
        }
    }
}