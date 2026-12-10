package io.fluxmenu.core;

import java.util.List;

/** 逐帧动画：每一帧都是资源包里的一个字形，按 tick 轮换。 */
public record AnimationRef(String key, List<ImageRef> frames, int delayTicks) {

    public ImageRef frameAt(long tick) {
        if (frames.isEmpty()) throw new IllegalStateException("empty animation: " + key);
        long index = (tick / Math.max(1, delayTicks)) % frames.size();
        return frames.get((int) index);
    }

    public int width() { return frames.get(0).pxWidth(); }

    public int height() { return frames.get(0).pxHeight(); }
}