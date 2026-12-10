package io.fluxmenu.core;

import org.joml.Matrix4d;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/**
 * IMGUI 门面：每帧重写一遍界面，底层由 Pool 做实体 diff。
 *
 * 屏幕局部坐标：x 向右、y 向上、z 朝向玩家。
 * 布局（窗口/换行）内部按 y 向下推进，所以控件参数看起来是"左上角 + 向下延伸"。
 */
public final class Ui {

    public static final float TEXT_SCALE = 0.45f;
    public static final float ROW_H = 0.22f;
    public static final float PAD = 0.15f;
    public static final float SPACING_X = 0.15f;
    public static final float SPACING_Y = 0.05f;
    public static final float TITLE_H = 0.30f;
    public static final float Z_STEP = 0.002f;

    private static final float PX = 0.028f;
    private static final Color WINDOW_BG = Color.argb(240, 15, 15, 15);
    private static final Color TITLE_BG = Color.argb(255, 45, 60, 90);
    private static final Color BUTTON_BG = Color.argb(255, 41, 74, 122);
    private static final Color FIELD_BG = Color.argb(255, 30, 45, 70);
    private static final Color ACCENT = Color.argb(255, 66, 150, 250);

    private static final class Scope {
        final Matrix4d matrix;
        final float z;
        Scope(Matrix4d matrix, float z) { this.matrix = matrix; this.z = z; }
    }

    private record Bounds(float x, float y, float w, float h) {}


    private final DrawList frame = new DrawList();
    private final Deque<Scope> scopes = new ArrayDeque<>();
    private final Set<String> hovered = new HashSet<>();

    private float pointerX, pointerY;
    private boolean hasPointer, clicked;
    private int layer;

    private boolean inWindow;
    private float winX, winY, cursorX, cursorY, lineH, contentMaxX, contentMaxY;
    private boolean sameLine, firstOnLine;
    private float winW = 3.4f, winH = 2.2f;

    public Ui() {}

    public void begin() {
        frame.clear();
        scopes.clear();
        hovered.clear();
        scopes.push(new Scope(new Matrix4d(), 0f));
        inWindow = false;
        sameLine = false;
        firstOnLine = true;
        layer = 0;
    }

    public DrawList end() { return frame; }

    public void pointer(float x, float y, boolean clicked) {
        this.pointerX = x;
        this.pointerY = y;
        this.hasPointer = true;
        this.clicked = clicked;
    }

    public void pushMatrix() { scopes.push(new Scope(new Matrix4d(top().matrix), top().z)); }

    public void popMatrix() { if (scopes.size() > 1) scopes.pop(); }

    public void translate(float x, float y, float z) { top().matrix.translate(x, y, z); }

    public void scale(float x, float y, float z) { top().matrix.scale(x, y, z); }

    public void rotateZ(float degrees) { top().matrix.rotateZ((float) Math.toRadians(degrees)); }

    public void layer(int value) { this.layer = value; }

    public void textAbs(String id, String text, float cx, float cy, float scale, Align align) {
        Matrix4d m = new Matrix4d(top().matrix).translate(cx, cy, z()).scale(scale, scale, 1f);
        frame.add(new Command.Text(id, text, null, m, scale, 255, align, false, z()));
    }

    public void textAbs(String id, String text, float cx, float cy, float scale) {
        textAbs(id, text, cx, cy, scale, Align.CENTER);
    }

    public void imageAbs(String id, ImageRef ref, float x, float y, float width) {
        float h = ref.heightForWidth(width);
        float s = ref.scaleForWidth(width);
        Matrix4d m = new Matrix4d(top().matrix)
                .translate(x + width / 2f, y - h / 2f, z())
                .scale(s, s, 1f);
        frame.add(new Command.Text(id, ref.glyph(), ref.font(), m, s, 255, Align.CENTER, false, z()));
    }

    /** 一行多图：所有字形拼进同一个 TextDisplay，1 个实体画 N 张图。 */
    public void imageRow(String id, java.util.List<ImageRef> refs, float x, float y, float width) {
        if (refs.isEmpty()) return;
        StringBuilder text = new StringBuilder();
        float advance = 0f;
        float h = refs.get(0).heightForWidth(width / refs.size());
        for (ImageRef ref : refs) {
            text.append(ref.glyph());
            advance += ref.glyphAdvance();
        }
        float s = width / (advance * ImageRef.PIXEL);
        Matrix4d m = new Matrix4d(top().matrix)
                .translate(x + width / 2f, y - h / 2f, z())
                .scale(s, s, 1f);
        frame.add(new Command.Text(id, text.toString(), refs.get(0).font(), m, s, 255, Align.CENTER, false, z()));
    }

    /** 以中心点绘制、可自由拉伸的图（九宫格用）。 */
    public void imageRect(String id, ImageRef ref, float cx, float cy, float w, float h) {
        float sx = w / (ref.glyphAdvance() * ImageRef.PIXEL);
        float sy = h / (ImageRef.GLYPH_HEIGHT * ImageRef.PIXEL);
        Matrix4d m = new Matrix4d(top().matrix).translate(cx, cy, z()).scale(sx, sy, 1f);
        frame.add(new Command.Text(id, ref.glyph(), ref.font(), m, 1f, 255, Align.CENTER, false, z()));
    }

    /** 九宫格：x 为左边缘，y 为顶边，向下延伸 h。border 为四角在世界单位里的边长。 */
    public void nineSlice(String id, NineSliceRef ns, float x, float y, float w, float h, float border) {
        float b = Math.min(border, Math.min(w, h) / 2f);
        float midW = Math.max(0.001f, w - 2 * b);
        float midH = Math.max(0.001f, h - 2 * b);
        float[] cw = {b, midW, b};
        float[] ch = {b, midH, b};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float left = x + (col == 0 ? 0 : col == 1 ? b : w - b);
                float top = y - (row == 0 ? 0 : row == 1 ? b : h - b);
                imageRect(id + "." + row + col, ns.tile(col, row),
                        left + cw[col] / 2f, top - ch[row] / 2f, cw[col], ch[row]);
            }
        }
    }

    public void rectAbs(String id, float x, float y, float w, float h, Color color) {
        Matrix4d m = new Matrix4d(top().matrix).translate(x, y - h, z()).scale(w, h, 1f);
        frame.add(new Command.Rect(id, m, color, z()));
    }

    public void beginWindow(String title, float x, float y) {
        inWindow = true;
        winX = x;
        winY = y;
        rectAbs("win.bg." + title, x, y, winW, winH, WINDOW_BG);
        rectAbs("win.title." + title, x, y, winW, TITLE_H, TITLE_BG);
        float tw = textWidth("▼ " + title, TEXT_SCALE);
        textAbs("win.label." + title, "▼ " + title, x + 0.08f + tw / 2f, y - TITLE_H / 2f, TEXT_SCALE);
        cursorX = PAD;
        cursorY = TITLE_H + PAD;
        lineH = 0f;
        sameLine = false;
        firstOnLine = true;
        contentMaxX = tw + 0.3f;
        contentMaxY = cursorY;
    }

    public void endWindow() {
        winW = contentMaxX + PAD;
        winH = contentMaxY + PAD;
        inWindow = false;
    }

    public void sameLine() { sameLine = true; }

    public void text(String id, String text) {
        float w = textWidth(text, TEXT_SCALE);
        Bounds b = allocate(w, ROW_H);
        textAbs(id, text, b.x + w / 2f, b.y - ROW_H / 2f, TEXT_SCALE, Align.CENTER);
    }

    public boolean button(String id, String label) {
        float tw = textWidth(label, TEXT_SCALE);
        float w = tw + 0.20f;
        Bounds b = allocate(w, ROW_H);
        rectAbs(id + ".bg", b.x, b.y, b.w, b.h, BUTTON_BG);
        textAbs(id + ".txt", label, b.x + b.w / 2f, b.y - b.h / 2f, TEXT_SCALE);
        boolean hover = hover(id, b);
        if (hover) rectAbs(id + ".hot", b.x, b.y, b.w, b.h, Color.argb(45, 255, 255, 255));
        return hover && consumeClick();
    }

    /** 绝对坐标按钮：x 为左边缘，y 为顶边（向下为负）。 */
    public boolean buttonAbs(String id, String label, float x, float y) {
        float tw = textWidth(label, TEXT_SCALE);
        float w = tw + 0.20f;
        rectAbs(id + ".bg", x, y, w, ROW_H, BUTTON_BG);
        textAbs(id + ".txt", label, x + w / 2f, y - ROW_H / 2f, TEXT_SCALE);
        boolean hover = hover(id, new Bounds(x, y, w, ROW_H));
        if (hover) rectAbs(id + ".hot", x, y, w, ROW_H, Color.argb(45, 255, 255, 255));
        return hover && consumeClick();
    }

    public boolean checkbox(String id, String label, boolean state) {
        float box = ROW_H * 0.85f;
        float tw = textWidth(label, TEXT_SCALE);
        float w = box + SPACING_X + tw;
        Bounds b = allocate(w, ROW_H);
        float by = b.y - (b.h - box) / 2f;
        rectAbs(id + ".box", b.x, by, box, box, FIELD_BG);
        if (state) rectAbs(id + ".on", b.x + 0.04f, by - 0.04f, box - 0.08f, box - 0.08f, ACCENT);
        textAbs(id + ".txt", label, b.x + box + SPACING_X + tw / 2f, b.y - b.h / 2f, TEXT_SCALE);
        if (hover(id, b) && consumeClick()) return !state;
        return state;
    }

    public float sliderFloat(String id, String label, float value, float min, float max) {
        float track = 2.5f;
        float tw = textWidth(label, TEXT_SCALE);
        float w = track + SPACING_X + tw;
        Bounds b = allocate(w, ROW_H);
        rectAbs(id + ".bg", b.x, b.y, track, b.h, FIELD_BG);
        float pct = Math.max(0f, Math.min(1f, (value - min) / (max - min)));
        if (pct > 0f) rectAbs(id + ".fill", b.x, b.y, track * pct, b.h, ACCENT);
        textAbs(id + ".val", String.format("%.1f", value), b.x + track / 2f, b.y - b.h / 2f, TEXT_SCALE);
        textAbs(id + ".txt", label, b.x + track + SPACING_X + tw / 2f, b.y - b.h / 2f, TEXT_SCALE);
        Bounds left = new Bounds(b.x, b.y, track / 2f, b.h);
        Bounds right = new Bounds(b.x + track / 2f, b.y, track / 2f, b.h);
        if (hover(id + ".l", left) && consumeClick()) return Math.max(min, value - (max - min) * 0.05f);
        if (hover(id + ".r", right) && consumeClick()) return Math.min(max, value + (max - min) * 0.05f);
        return value;
    }

    public void colorEdit(String id, String label, Color color) {
        float box = ROW_H;
        float tw = textWidth(label, TEXT_SCALE);
        float w = box + SPACING_X + tw;
        Bounds b = allocate(w, ROW_H);
        rectAbs(id + ".box", b.x, b.y - (b.h - box) / 2f, box, box, color);
        textAbs(id + ".txt", label, b.x + box + SPACING_X + tw / 2f, b.y - b.h / 2f, TEXT_SCALE);
    }

    private Scope top() { return scopes.peek(); }

    private float z() { return layer * Z_STEP; }

    private Bounds allocate(float w, float h) {
        if (!inWindow) throw new IllegalStateException("widgets must be inside beginWindow/endWindow");
        if (!sameLine) {
            cursorX = PAD;
            if (!firstOnLine) cursorY += lineH + SPACING_Y;
            lineH = 0f;
        } else {
            cursorX += SPACING_X;
        }
        float ax = winX + cursorX;
        float ay = winY - cursorY;
        lineH = Math.max(lineH, h);
        cursorX += w;
        contentMaxX = Math.max(contentMaxX, cursorX);
        contentMaxY = Math.max(contentMaxY, cursorY + lineH);
        sameLine = false;
        firstOnLine = false;
        return new Bounds(ax, ay, w, h);
    }

    private boolean hover(String id, Bounds b) {
        if (!hasPointer) return false;
        Matrix4d m = new Matrix4d(top().matrix).translate(b.x, b.y - b.h, z());
        HitRegion region = new HitRegion(id, new Matrix4d(m).invertAffine(), b.w, b.h);
        frame.addHit(region);
        boolean hit = region.test(new Vector3d(pointerX, pointerY, 0));
        if (hit) hovered.add(id);
        return hit;
    }

    private boolean consumeClick() {
        if (!clicked) return false;
        clicked = false;
        return true;
    }

    public boolean isHovered(String id) { return hovered.contains(id); }

    /** 字符宽度估算；中文等非 ASCII 按 9px。 */
    public static float textWidth(String text, float scale) {
        if (text == null || text.isEmpty()) return 0f;
        int px = 0;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) {
                char f = Character.toLowerCase(text.charAt(i + 1));
                if (f == 'l') bold = true;
                else if ((f >= '0' && f <= '9') || (f >= 'a' && f <= 'f') || f == 'r') bold = false;
                i++;
                continue;
            }
            int w = 6;
            if (c > 255) w = 9;
            else if (c == ' ' || c == 'I' || c == 'i' || c == 'l' || c == '.' || c == ',' || c == ':' || c == ';' || c == '!' || c == '|') w = 3;
            if (bold) w += 1;
            px += w;
        }
        if (px > 0) px -= 1;
        return px * PX * scale;
    }
}