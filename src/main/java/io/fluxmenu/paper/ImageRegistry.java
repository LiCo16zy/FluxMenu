package io.fluxmenu.paper;

import io.fluxmenu.core.AnimationRef;
import io.fluxmenu.core.ImageRef;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 生成资源包时登记的图片/动画表。 */
public final class ImageRegistry {

    private final Map<String, ImageRef> images = new LinkedHashMap<>();
    private final Map<String, AnimationRef> animations = new LinkedHashMap<>();

    public synchronized void put(ImageRef ref) { images.put(ref.key(), ref); }

    public synchronized void putAnimation(AnimationRef ref) { animations.put(ref.key(), ref); }

    public synchronized ImageRef get(String key) { return images.get(key); }

    public synchronized List<ImageRef> all() { return new ArrayList<>(images.values()); }

    public synchronized List<AnimationRef> animations() { return new ArrayList<>(animations.values()); }

    public synchronized void clear() { images.clear(); animations.clear(); }

    public synchronized int size() { return images.size() + animations.size(); }
}
