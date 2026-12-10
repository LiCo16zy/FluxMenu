package io.fluxmenu.core;

/**
 * 资源包里的一张图：一个字形，字符 = codepoint，advance 为字形在字体像素里的宽度。
 * 渲染时 1 字体像素 = 0.025 方块（与 ArcMenu / FluxUI 的文本常量一致）。
 */
public record ImageRef(String key, String font, char codepoint, int pxWidth, int pxHeight, float glyphAdvance) {

    public static final float PIXEL = 0.025f;
    /** 字形在字体里的高度（provider height）。 */
    public static final float GLYPH_HEIGHT = 8f;

    public float scaleForWidth(float width) {
        return width / (glyphAdvance * PIXEL);
    }

    public float heightForWidth(float width) {
        return width * pxHeight / pxWidth;
    }

    public String glyph() { return String.valueOf(codepoint); }
}