package io.fluxmenu.core;

import org.joml.Matrix4d;

/** 一帧里的一条绘制指令。矩阵是最终世界矩阵（含屏幕基）。 */
public sealed interface Command permits Command.Text, Command.Rect {

    String id();

    /** 文本 / 图片字形。图片也是用它表达：text 为字形字符，font 指向资源包字体。 */
    record Text(String id, String text, String font, Matrix4d matrix,
                float scale, float opacity, Align align, boolean shadow, float z) implements Command {}

    /** 纯色矩形（用空格背景实现），matrix 已含目标宽高。 */
    record Rect(String id, Matrix4d matrix, Color color, float z) implements Command {}
}