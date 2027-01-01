package com.kolodkingal.enhanced.client.hologram;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.hologram.PixelPicture;
import com.kolodkingal.enhanced.hologram.SvgPixels;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Where a hologram's own pictures come from (3.46): SVG drawings (and PNG pictures) in {@code enhanced/symbols/} of the game
 * folder, picked with the system's file dialog, dropped on the window or pasted as text, and the banners the player
 * carries. Only the finished pixels leave this computer, never the file.
 */
public final class HologramFiles {
    private static final int MAX_LISTED = 40;
    private static final long MAX_BYTES = 4_000_000L;
    /** A banner's cloth in its texture: where it starts and its size. */
    private static final int CLOTH_AT = 1;
    private static final int CLOTH_W = 20;
    private static final int CLOTH_H = 40;

    /** Whether this version of the game has a file dialog of the system's. */
    //#if >=26.3
    //$$ public static final boolean DIALOG = false;
    //#else
    public static final boolean DIALOG = true;
    //#endif

    public static Path dir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("enhanced").resolve("symbols");
    }

    public static boolean fits(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".svg") || name.endsWith(".png");
    }

    /** The drawings in the folder, newest first. */
    public static List<Path> files() {
        if (!Files.isDirectory(dir())) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir())) {
            return files.filter(p -> fits(p) && Files.isRegularFile(p)).sorted(java.util.Comparator.comparingLong(HologramFiles::modified).reversed())
                    .limit(MAX_LISTED).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    /** The bytes of a drawing, or null if there is none or it is much too big. */
    @Nullable
    public static byte[] read(Path file) {
        try {
            return Files.isRegularFile(file) && Files.size(file) <= MAX_BYTES ? Files.readAllBytes(file) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** A drawing (SVG or PNG) in pixels, its longer side {@code side}; null if it is neither, or empty. */
    @Nullable
    public static PixelPicture pixels(byte[] file, int side) {
        if (!isPng(file)) {
            return SvgPixels.read(text(file), side);
        }
        PixelPicture.Raw raw = png(file, side);
        PixelPicture picture = raw == null ? null : PixelPicture.of(raw.width(), raw.height(), raw.argb());
        return picture == null || picture.isEmpty() ? null : picture;
    }

    /** A drawing (SVG or PNG) as it is, not in big pixels; null if it is neither. */
    @Nullable
    public static PixelPicture.Raw sharp(byte[] file) {
        return isPng(file) ? png(file, PixelPicture.SHARP_SIDE) : SvgPixels.sharp(text(file));
    }

    public static boolean isPng(byte[] file) {
        return file.length > 8 && (file[0] & 0xFF) == 0x89 && file[1] == 'P' && file[2] == 'N' && file[3] == 'G';
    }

    private static String text(byte[] file) {
        boolean wide = file.length > 2 && (file[0] & 0xFF) == 0xFF && (file[1] & 0xFF) == 0xFE;
        return new String(file, wide ? StandardCharsets.UTF_16 : StandardCharsets.UTF_8);
    }

    @Nullable
    private static PixelPicture.Raw png(byte[] file, int side) {
        // (its size is read first: a small file can say it is enormous)
        if (file.length < 24 || size(file, 16) > 4096 || size(file, 20) > 4096 || size(file, 16) < 1 || size(file, 20) < 1) {
            return null;
        }
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(file))) {
            double step = Math.max(1.0, (double) Math.max(image.getWidth(), image.getHeight()) / side);
            int w = Math.max(1, (int) Math.round(image.getWidth() / step));
            int h = Math.max(1, (int) Math.round(image.getHeight() / step));
            int[] out = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out[y * w + x] = mean(image, x * image.getWidth() / w, y * image.getHeight() / h, Math.max(x * image.getWidth() / w + 1, (x + 1) * image.getWidth() / w),
                            Math.max(y * image.getHeight() / h + 1, (y + 1) * image.getHeight() / h));
                }
            }
            return new PixelPicture.Raw(w, h, out);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static int size(byte[] file, int at) {
        return (file[at] & 0xFF) << 24 | (file[at + 1] & 0xFF) << 16 | (file[at + 2] & 0xFF) << 8 | file[at + 3] & 0xFF;
    }

    private static int mean(NativeImage image, int x0, int y0, int x1, int y1) {
        long r = 0;
        long g = 0;
        long b = 0;
        long a = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int c = argb(image, x, y);
                int alpha = c >>> 24;
                a += alpha;
                r += (long) (c >> 16 & 255) * alpha;
                g += (long) (c >> 8 & 255) * alpha;
                b += (long) (c & 255) * alpha;
            }
        }
        int n = (x1 - x0) * (y1 - y0);
        return a == 0 ? 0 : (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
    }

    private static int argb(NativeImage image, int x, int y) {
        int abgr = image.getPixelRGBA(x, y);
        return abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
    }

    public static boolean isBanner(ItemStack stack) {
        return stack.getItem() instanceof BannerItem;
    }

    /** The cloth of a banner with its patterns, as the game draws it, or null if it is no banner. */
    @Nullable
    public static PixelPicture banner(ItemStack stack) {
        if (!(stack.getItem() instanceof BannerItem banner)) {
            return null;
        }
        int[] cloth = new int[CLOTH_W * CLOTH_H];
        java.util.Arrays.fill(cloth, 0xFF000000 | banner.getColor().getTextureDiffuseColor());
        BannerPatternLayers patterns = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        for (BannerPatternLayers.Layer layer : patterns.layers()) {
            ResourceLocation id = layer.pattern().value().assetId();
            paint(cloth, ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/entity/banner/" + id.getPath() + ".png"), layer.color());
        }
        return PixelPicture.of(CLOTH_W, CLOTH_H, cloth);
    }

    private static void paint(int[] cloth, ResourceLocation pattern, DyeColor color) {
        Optional<Resource> file = Minecraft.getInstance().getResourceManager().getResource(pattern);
        if (file.isEmpty()) {
            return;
        }
        int dye = color.getTextureDiffuseColor();
        try (InputStream in = file.get().open(); NativeImage image = NativeImage.read(in)) {
            int k = Math.max(1, image.getWidth() / 64); // (a resource pack's may be finer)
            for (int y = 0; y < CLOTH_H; y++) {
                for (int x = 0; x < CLOTH_W; x++) {
                    int c = argb(image, (CLOTH_AT + x) * k, (CLOTH_AT + y) * k);
                    int alpha = c >>> 24;
                    int under = cloth[y * CLOTH_W + x];
                    int out = 0xFF000000;
                    for (int shift = 0; shift <= 16; shift += 8) {
                        int over = (c >> shift & 255) * (dye >> shift & 255) / 255;
                        out |= (over * alpha + (under >> shift & 255) * (255 - alpha)) / 255 << shift;
                    }
                    cloth[y * CLOTH_W + x] = out;
                }
            }
        } catch (IOException | RuntimeException e) {
            Enhanced.LOGGER.warn("The banner pattern {} can't be read", pattern, e);
        }
    }

    /** The system's "open file" dialog, on a thread of its own; nothing if cancelled or if there is none. */
    public static CompletableFuture<Optional<Path>> pick(String title) {
        return CompletableFuture.supplyAsync(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(2);
                filters.put(stack.UTF8("*.svg"));
                filters.put(stack.UTF8("*.png"));
                filters.flip();
                String chosen = TinyFileDialogs.tinyfd_openFileDialog(title, dir().toAbsolutePath() + java.io.File.separator, filters,
                        "SVG, PNG", false);
                return chosen == null ? Optional.<Path>empty() : Optional.of(Path.of(chosen));
            } catch (Throwable e) {
                Enhanced.LOGGER.warn("No file dialog on this system", e);
                return Optional.<Path>empty();
            }
        });
    }

    private HologramFiles() {
    }
}
