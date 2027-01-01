package com.kolodkingal.enhanced.hologram;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A small picture of big pixels, which a hologram shows (3.46): a symbol loaded from a drawing ({@link SvgPixels}), painted
 * in the hologram's menu, or taken from a banner. At most {@link #MAX_SIDE} pixels a side and {@link #MAX_COLORS} colours,
 * so that it travels and is saved as a few kilobytes. Nothing in here needs the game.
 *
 * <p>{@code pixels} holds, row by row from the top, 0 for an empty pixel and else one more than its colour's place in
 * {@code palette} (0xRRGGBB). Not to be changed once made.
 */
public record PixelPicture(int width, int height, int[] palette, byte[] pixels) {
    public static final int MAX_SIDE = 64;
    public static final int MAX_COLORS = 64;
    public static final PixelPicture EMPTY = new PixelPicture(1, 1, new int[0], new byte[1]);

    /** What came over the network or from a save, or null when it is no good picture. */
    @Nullable
    public static PixelPicture checked(int width, int height, int[] palette, byte[] pixels) {
        if (width < 1 || height < 1 || width > MAX_SIDE || height > MAX_SIDE || palette.length > MAX_COLORS
                || pixels.length != width * height) {
            return null;
        }
        for (byte pixel : pixels) {
            if (pixel < 0 || pixel > palette.length) {
                return null;
            }
        }
        return new PixelPicture(width, height, palette, pixels);
    }

    /** Of colours 0xAARRGGBB, row by row: half see-through or more is empty. Too many colours are brought together. */
    public static PixelPicture of(int width, int height, int[] argb) {
        for (int bits = 8; ; bits--) {
            int drop = 8 - bits;
            // (the colours that fall together: their sum, to take the mean of)
            Map<Integer, long[]> sums = new LinkedHashMap<>();
            for (int c : argb) {
                if (c >>> 24 >= 128) {
                    long[] sum = sums.computeIfAbsent(key(c, drop), k -> new long[4]);
                    sum[0] += c >> 16 & 255;
                    sum[1] += c >> 8 & 255;
                    sum[2] += c & 255;
                    sum[3]++;
                }
            }
            if (sums.size() > MAX_COLORS && bits > 1) {
                continue;
            }
            int[] palette = new int[sums.size()];
            Map<Integer, Integer> place = new HashMap<>();
            for (Map.Entry<Integer, long[]> e : sums.entrySet()) {
                long[] s = e.getValue();
                palette[place.size()] = (int) (s[0] / s[3]) << 16 | (int) (s[1] / s[3]) << 8 | (int) (s[2] / s[3]);
                place.put(e.getKey(), place.size() + 1);
            }
            byte[] pixels = new byte[width * height];
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = argb[i] >>> 24 >= 128 ? (byte) (int) place.get(key(argb[i], drop)) : 0;
            }
            return new PixelPicture(width, height, palette, pixels);
        }
    }

    private static int key(int c, int drop) {
        return (c >> 16 & 255) >> drop << 16 | (c >> 8 & 255) >> drop << 8 | (c & 255) >> drop;
    }

    /** The pixel's colour (0xFFRRGGBB), 0 for an empty one. */
    public int argb(int x, int y) {
        int place = pixels[y * width + x];
        return place == 0 ? 0 : 0xFF000000 | palette[place - 1];
    }

    public boolean filled(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && pixels[y * width + x] != 0;
    }

    public int[] argb() {
        int[] out = new int[width * height];
        for (int i = 0; i < out.length; i++) {
            out[i] = argb(i % width, i / width);
        }
        return out;
    }

    public boolean isEmpty() {
        for (byte pixel : pixels) {
            if (pixel != 0) {
                return false;
            }
        }
        return true;
    }

    /** The whole picture in the shades of one colour (dark places stay a little darker). */
    public PixelPicture in(int rgb) {
        int[] tinted = new int[palette.length];
        for (int i = 0; i < tinted.length; i++) {
            int c = palette[i];
            float light = ((c >> 16 & 255) * 0.3F + (c >> 8 & 255) * 0.59F + (c & 255) * 0.11F) / 255.0F;
            float k = 0.4F + 0.6F * light;
            tinted[i] = (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
        }
        return new PixelPicture(width, height, tinted, pixels);
    }

    /** In the middle of an empty square {@code side} pixels wide, at its own size; what sticks out is cut off. */
    public PixelPicture centered(int side) {
        int left = (side - width) / 2;
        int top = (side - height) / 2;
        byte[] out = new byte[side * side];
        for (int y = Math.max(0, -top); y < Math.min(height, side - top); y++) {
            for (int x = Math.max(0, -left); x < Math.min(width, side - left); x++) {
                out[(top + y) * side + left + x] = pixels[y * width + x];
            }
        }
        return new PixelPicture(side, side, palette, out);
    }

    /** Without the empty rows and columns around it. */
    public PixelPicture cropped() {
        int x0 = width;
        int y0 = height;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (filled(x, y)) {
                    x0 = Math.min(x0, x);
                    y0 = Math.min(y0, y);
                    x1 = Math.max(x1, x);
                    y1 = Math.max(y1, y);
                }
            }
        }
        if (x1 < 0) {
            return EMPTY;
        }
        int w = x1 - x0 + 1;
        byte[] out = new byte[w * (y1 - y0 + 1)];
        for (int y = y0; y <= y1; y++) {
            System.arraycopy(pixels, y * width + x0, out, (y - y0) * w, w);
        }
        return new PixelPicture(w, y1 - y0 + 1, palette, out);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PixelPicture p && p.width == width && p.height == height && Arrays.equals(p.palette, palette)
                && Arrays.equals(p.pixels, pixels);
    }

    @Override
    public int hashCode() {
        return (Arrays.hashCode(pixels) * 31 + Arrays.hashCode(palette)) * 31 + width;
    }
}
