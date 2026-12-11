package io.fluxmenu.core;

/** ARGB 颜色（alpha 0 = 完全透明）。 */
public record Color(int a, int r, int g, int b) {
    public static Color argb(int a, int r, int g, int b) { return new Color(a, r, g, b); }
    public static Color rgb(int r, int g, int b) { return new Color(255, r, g, b); }
    public static final Color WHITE = rgb(255, 255, 255);
    public static final Color CLEAR = argb(0, 0, 0, 0);
}