package io.fluxmenu.core;

/** 局部矩形：左上角 (x, y)，向下延伸 h（与布局坐标系一致）。 */
public record Rect(float x, float y, float w, float h) {
    public boolean contains(float px, float py) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }
}