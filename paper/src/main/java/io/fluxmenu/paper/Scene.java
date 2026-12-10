package io.fluxmenu.paper;

import io.fluxmenu.core.Ui;
import org.bukkit.entity.Player;

/** 一帧界面：由会话每 tick 调用，状态由实现自己保存。 */
public interface Scene {
    void render(Ui ui, Player player, FluxMenuPlugin plugin, boolean imagesEnabled);
}