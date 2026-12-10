package io.fluxmenu.paper;

import io.fluxmenu.core.ImageRef;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 生成资源包时登记的图片表：key -> ImageRef。 */
public final class ImageRegistry {

    private final Map<String, ImageRef> images = new LinkedHashMap<>();

    public void put(ImageRef ref) { images.put(ref.key(), ref); }

    public ImageRef get(String key) { return images.get(key); }

    public List<ImageRef> all() { return new ArrayList<>(images.values()); }

    public int size() { return images.size(); }
}