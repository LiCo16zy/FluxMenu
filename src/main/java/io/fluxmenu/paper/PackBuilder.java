package io.fluxmenu.paper;

import io.fluxmenu.core.AnimationRef;
import io.fluxmenu.core.ImageRef;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * 图片目录 -> 资源包：每张图（或 GIF 的每一帧）编成一个私有码位字形。
 * 只依赖字体 provider，不碰物品模型，因此不受 26.x 物品 schema 变动影响。
 */
public final class PackBuilder {

    private static final int FONT_HEIGHT = 8;
    private static final int FONT_ASCENT = 4;
    private static final char FIRST = '\uE000';
    private static final int MAX_GLYPHS = 2048;
    private static final int MAX_GIF_FRAMES = 24;

    private final Path imageDir;
    private final Path outDir;
    private final int maxSize;
    private final int maxImages;

    private int cpIndex;
    private final StringBuilder providers = new StringBuilder();
    private final List<ImageRef> imageRefs = new ArrayList<>();
    private final List<AnimationRef> animationRefs = new ArrayList<>();
    private final List<String> skipped = new ArrayList<>();
    private final Map<String, Integer> nineSliceBorders = new HashMap<>();

    public PackBuilder(Path imageDir, Path outDir, int maxSize, int maxImages) {
        this.imageDir = imageDir;
        this.outDir = outDir;
        this.maxSize = maxSize;
        this.maxImages = maxImages;
    }

    public record Result(Path zip, String sha1, List<ImageRef> images,
                         List<AnimationRef> animations, List<String> skipped) {}

    public Result build(ImageRegistry registry) throws IOException {
        registry.clear();
        providers.setLength(0);
        imageRefs.clear();
        animationRefs.clear();
        nineSlices.clear();
        skipped.clear();
        cpIndex = 0;

        Files.createDirectories(outDir);
        Path textures = outDir.resolve("assets/fluxmenu/textures/ui");
        Path fontDir = outDir.resolve("assets/fluxmenu/font");
        deleteTree(outDir.resolve("assets"));
        Files.createDirectories(textures);
        Files.createDirectories(fontDir);

        loadNineSliceBorders();

        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(imageDir)) {
            try (var stream = Files.list(imageDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(this::supported)
                        .sorted()
                        .forEach(files::add);
            }
        }

        int count = 0;
        for (Path file : files) {
            if (count >= maxImages || cpIndex >= MAX_GLYPHS) break;
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.endsWith(".gif")) {
                if (buildGif(file, textures)) count++;
            } else if (name.endsWith(".9.png")) {
                if (buildNineSlice(file, textures)) count++;
            } else {
                if (buildImage(file, textures)) count++;
            }
        }

        Files.writeString(fontDir.resolve("ui.json"),
                "{\"providers\":[" + providers + "]}", StandardCharsets.UTF_8);
        Files.writeString(outDir.resolve("pack.mcmeta"),
                "{\"pack\":{\"pack_format\":64,\"supported_formats\":{\"min_inclusive\":46,\"max_inclusive\":80},\"description\":\"FluxMenu UI\"}}",
                StandardCharsets.UTF_8);

        Path zip = outDir.resolve("FluxMenu-Pack.zip");
        Files.deleteIfExists(zip);
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zip))) {
            try (var walk = Files.walk(outDir)) {
                for (Path p : walk.filter(Files::isRegularFile).sorted().toList()) {
                    String rel = outDir.relativize(p).toString().replace('\\', '/');
                    if (rel.endsWith(".zip")) continue;
                    ZipEntry entry = new ZipEntry(rel);
                    entry.setTime(946684800000L);
                    zos.putNextEntry(entry);
                    Files.copy(p, zos);
                    zos.closeEntry();
                }
            }
        }
        for (var ref : imageRefs) registry.put(ref);
        for (var anim : animationRefs) registry.putAnimation(anim);
        for (var ns : nineSlices) registry.putNineSlice(ns);
        return new Result(zip, sha1(zip), List.copyOf(imageRefs), List.copyOf(animationRefs), List.copyOf(skipped));
    }

    private boolean buildImage(Path file, Path textures) {
        BufferedImage src = read(file);
        if (src == null) return false;
        BufferedImage scaled = scale(src, maxSize);
        String name = "img_" + cpIndex;
        writePng(scaled, textures.resolve(name + ".png"));
        char cp = (char) (FIRST + cpIndex);
        float advance = FONT_HEIGHT * (float) scaled.getWidth() / scaled.getHeight();
        ImageRef ref = new ImageRef(file.getFileName().toString(), "fluxmenu:ui", cp,
                scaled.getWidth(), scaled.getHeight(), advance);
        imageRefs.add(ref);
        appendProvider(name, cp);
        cpIndex++;
        return true;
    }

    private void loadNineSliceBorders() {
        nineSliceBorders.clear();
        Path yml = imageDir.resolve("nine-slice.yml");
        if (!Files.isRegularFile(yml)) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(yml.toFile());
        for (String key : cfg.getKeys(false)) {
            nineSliceBorders.put(key, cfg.getInt(key, 16));
        }
    }

    private boolean buildNineSlice(Path file, Path textures) {
        BufferedImage src = read(file);
        if (src == null) return false;
        String name = file.getFileName().toString();
        int border = nineSliceBorders.getOrDefault(name, 16);
        int w = src.getWidth();
        int h = src.getHeight();
        int b = Math.max(1, Math.min(border, Math.min(w, h) / 2));
        int[] cw = {b, w - 2 * b, b};
        int[] ch = {b, h - 2 * b, b};
        int[] cx = {0, b, w - b};
        int[] cy = {0, b, h - b};
        List<ImageRef> tiles = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int tw = Math.max(1, cw[col]);
                int th = Math.max(1, ch[row]);
                BufferedImage tile = src.getSubimage(cx[col], cy[row], tw, th);
                BufferedImage scaled = scale(tile, maxSize);
                String tileName = "nine_" + cpIndex;
                writePng(scaled, textures.resolve(tileName + ".png"));
                char cp = (char) (FIRST + cpIndex);
                float advance = FONT_HEIGHT * (float) scaled.getWidth() / scaled.getHeight();
                ImageRef ref = new ImageRef(name, "fluxmenu:ui", cp, scaled.getWidth(), scaled.getHeight(), advance);
                tiles.add(ref);
                appendProvider(tileName, cp);
                cpIndex++;
            }
        }
        registryNineSlice(name, tiles, b, w, h);
        return true;
    }

    private void registryNineSlice(String key, List<ImageRef> tiles, int border, int w, int h) {
        this.nineSlices.add(new io.fluxmenu.core.NineSliceRef(key, List.copyOf(tiles), border, w, h));
    }

    private final List<io.fluxmenu.core.NineSliceRef> nineSlices = new ArrayList<>();

    private boolean buildGif(Path file, Path textures) {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            if (in == null) return false;
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
            if (!readers.hasNext()) return false;
            ImageReader reader = readers.next();
            reader.setInput(in);
            int frameCount = Math.min(reader.getNumImages(true), MAX_GIF_FRAMES);
            List<ImageRef> frames = new ArrayList<>();
            for (int i = 0; i < frameCount && cpIndex < MAX_GLYPHS; i++) {
                BufferedImage frame = reader.read(i);
                BufferedImage scaled = scale(frame, maxSize);
                String name = "gif_" + cpIndex;
                writePng(scaled, textures.resolve(name + ".png"));
                char cp = (char) (FIRST + cpIndex);
                float advance = FONT_HEIGHT * (float) scaled.getWidth() / scaled.getHeight();
                ImageRef ref = new ImageRef(file.getFileName().toString(), "fluxmenu:ui", cp,
                        scaled.getWidth(), scaled.getHeight(), advance);
                frames.add(ref);
                appendProvider(name, cp);
                cpIndex++;
            }
            reader.dispose();
            if (frames.size() < 2) return false;
            animationRefs.add(new AnimationRef(file.getFileName().toString(), List.copyOf(frames), 4));
            return true;
        } catch (Exception e) {
            skipped.add(file.getFileName() + " (gif error: " + e.getMessage() + ")");
            return false;
        }
    }

    private void appendProvider(String name, char cp) {
        if (providers.length() > 0) providers.append(",");
        providers.append("{\"type\":\"bitmap\",\"file\":\"fluxmenu:ui/").append(name)
                .append(".png\",\"ascent\":").append(FONT_ASCENT)
                .append(",\"height\":").append(FONT_HEIGHT)
                .append(",\"chars\":[\"\\u").append(String.format("%04X", (int) cp)).append("\"]}");
    }

    private boolean supported(Path path) {
        String n = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".gif");
    }

    private BufferedImage read(Path file) {
        try {
            BufferedImage img = ImageIO.read(file.toFile());
            if (img == null) skipped.add(file.getFileName() + " (unsupported format)");
            return img;
        } catch (IOException e) {
            skipped.add(file.getFileName() + " (read error)");
            return null;
        }
    }

    private static void writePng(BufferedImage image, Path target) {
        try {
            ImageIO.write(image, "png", target.toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BufferedImage scale(BufferedImage src, int max) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= max && h <= max) return toArgb(src);
        double factor = Math.min((double) max / w, (double) max / h);
        int nw = Math.max(1, (int) Math.round(w * factor));
        int nh = Math.max(1, (int) Math.round(h * factor));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    private static BufferedImage toArgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_ARGB) return src;
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static String sha1(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            try (var in = Files.newInputStream(file)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            throw new IOException(e);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var walk = Files.walk(root)) {
            for (Path p : walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }
}