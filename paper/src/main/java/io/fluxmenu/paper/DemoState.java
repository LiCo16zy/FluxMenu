package io.fluxmenu.paper;

/** 每个会话自己的界面状态（IMGUI：状态在外部，每帧传进去）。 */
public final class DemoState {
    public boolean showBig = true;
    public float imageWidth = 1.9f;
    public int clicks;
    public String lastAction = "等待输入";
    public boolean imagesEnabled = true;
}