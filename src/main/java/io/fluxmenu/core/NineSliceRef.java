package io.fluxmenu.core;

import java.util.List;

/** 九宫格：图被切成 3x3 九块，四角固定、四边与中心拉伸。 */
public record NineSliceRef(String key, List<ImageRef> tiles, int borderPx, int srcWidth, int srcHeight) {

    public ImageRef tile(int col, int row) {
        return tiles.get(row * 3 + col);
    }
}