package io.fluxmenu.paper;

import io.fluxmenu.core.ImageRef;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 把图片目录打成资源包：每张图 -> 一个私有码位字形（bitmap font provider）。
 * 只支持 PNG/JPG（WebP 需要额外解码器，先跳过并提示）。
 */
public final class PackBuilder {

    private static final int FONT_HEIGHT = 8;
    private static final int FONT_ASCENT = 4;
    private static final char FIRST = '\uE000';

    private final Path imageDir;
    private final Path outDir;
    private final int maxSize;
    private final int maxImages;

    public PackBuilder(Path imageDir, Path outDir, int maxSize, int maxImages) {
        this.imageDir = imageDir;
        this.outDir = outDir;
        this.maxSize = maxSize;
        this.maxImages = maxImages;
    }

    public record Result(Path zip, String sha1, List<ImageRef> images, List<String> skipped) {}

    public Result build(ImageRegistry registry) throws IOException {
        Files.createDirectories(outDir);
        Path assets = outDir.resolve("assets/fluxmenu/textures/ui");
        Path fontDir = outDir.resolve("assets/fluxmenu/font");
        deleteTree(outDir.resolve("assets"));
        Files.createDirectories(assets);
        Files.createDirectories(fontDir);

        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(imageDir)) {
            try (var stream = Files.list(imageDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> {
                            String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                            return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg");
                        })
                        .sorted()
                        .forEach(files::add);
            }
        }

        List<ImageRef> refs = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        StringBuilder providers = new StringBuilder();

        int index = 0;
        for (Path file : files) {
            if (refs.size() >= maxImages) break;
            BufferedImage src;
            try {
                src = ImageIO.read(file.toFile());
            } catch (IOException e) {
                skipped.add(file.getFileName() + " (read error)");
                continue;
            }
            if (src == null) {
                skipped.add(file.getFileName() + " (unsupported format)");
                continue;
            }
            BufferedImage scaled = scale(src, maxSize);
            String name = String.format("img_%02d", index);
            ImageIO.write(scaled, "png", assets.resolve(name + ".png").toFile());

            char cp = (char) (FIRST + index);
            float advance = FONT_HEIGHT * (float) scaled.getWidth() / scaled.getHeight();
            ImageRef ref = new ImageRef(file.getFileName().toString(), "fluxmenu:ui", cp,
                    scaled.getWidth(), scaled.getHeight(), advance);
            refs.add(ref);
            registry.put(ref);

            if (providers.length() > 0) providers.append(",");
            providers.append("{\"type\":\"bitmap\",\"file\":\"fluxmenu:ui/").append(name)
                    .append(".png\",\"ascent\":").append(FONT_ASCENT)
                    .append(",\"height\":").append(FONT_HEIGHT)
                    .append(",\"chars\":[\"\\u").append(String.format("%04X", (int) cp)).append("\"]}");
            index++;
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
                    entry.setTime(946684800000L); // 固定时间戳，保证多次生成 sha1 一致
                    zos.putNextEntry(entry);
                    Files.copy(p, zos);
                    zos.closeEntry();
                }
            }
        }
        return new Result(zip, sha1(zip), refs, skipped);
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