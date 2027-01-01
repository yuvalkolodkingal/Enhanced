package com.kolodkingal.enhanced.hologram;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A picture which a hologram shows (3.46), in one of two kinds. One of big pixels: painted in the hologram's menu, taken from
 * a banner, or a drawing made into pixels ({@link SvgPixels#read}): at most {@link #MAX_SIDE} pixels a side and
 * {@link #MAX_COLORS} colours. Or a {@link #sharp} one (3.47): a drawing as it is, with smooth edges, at most
 * {@link #SHARP_SIDE} a side and {@link #SHARP_COLORS} colours; it travels and is saved {@link #packed}, in at most
 * {@link #MAX_PACKED} bytes, because a place full of holograms is sent at once. Nothing in here needs the game.
 *
 * <p>{@code pixels} holds, row by row from the top, 0 for an empty pixel and else one more than its colour's place in
 * {@code palette} (0xRRGGBB; a sharp one's 0xAARRGGBB, and its places go up to 255). Not to be changed once made.
 */
public final class PixelPicture {
    public static final int MAX_SIDE = 64;
    public static final int MAX_COLORS = 64;
    public static final int SHARP_SIDE = 512;
    public static final int SHARP_COLORS = 255;
    public static final int MAX_PACKED = 16_384;
    public static final PixelPicture EMPTY = new PixelPicture(1, 1, new int[0], new byte[1]);

    private final int width;
    private final int height;
    private final int[] palette;
    private final byte[] pixels;
    private final boolean sharp;
    /** (known by it in maps many times a frame, and a sharp one is big) */
    private final int hash;
    private byte[] packed;

    public PixelPicture(int width, int height, int[] palette, byte[] pixels) {
        this(width, height, palette, pixels, false);
    }

    private PixelPicture(int width, int height, int[] palette, byte[] pixels, boolean sharp) {
        this.width = width;
        this.height = height;
        this.palette = palette;
        this.pixels = pixels;
        this.sharp = sharp;
        hash = (Arrays.hashCode(pixels) * 31 + Arrays.hashCode(palette)) * 31 + width;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int[] palette() {
        return palette;
    }

    public byte[] pixels() {
        return pixels;
    }

    /** Whether it is a drawing as it is, not one of big pixels. */
    public boolean sharp() {
        return sharp;
    }

    /** Colours 0xAARRGGBB, row by row: a drawing before it is a picture. */
    public record Raw(int width, int height, int[] argb) {
        public int longer() {
            return Math.max(width, height);
        }

        /** Smaller, its longer side {@code side}: every pixel the mean of what it covers. Never bigger. */
        public Raw scaled(int side) {
            return smaller(side, false);
        }

        /** As {@link #scaled}, but where one colour covers a good part of a pixel, the pixel is of that colour: clean edges. */
        public Raw pixelated(int side) {
            return smaller(side, true);
        }

        private Raw smaller(int side, boolean clean) {
            if (side >= longer()) {
                return this;
            }
            int w = Math.max(1, Math.round((float) width * side / longer()));
            int h = Math.max(1, Math.round((float) height * side / longer()));
            int[] out = new int[w * h];
            for (int y = 0; y < h; y++) {
                int y0 = (int) ((long) y * height / h);
                int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * height / h));
                for (int x = 0; x < w; x++) {
                    int x0 = (int) ((long) x * width / w);
                    int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * width / w));
                    int mean = mean(argb, width, x0, y0, x1, y1);
                    int most = clean && mean >>> 24 >= 96 ? most(x0, y0, x1, y1) : 0;
                    out[y * w + x] = most != 0 ? most : mean;
                }
            }
            return new Raw(w, h, out);
        }

        /** The colour that covers the most of a part, if that is a quarter of it or more; else 0. */
        private int most(int x0, int y0, int x1, int y1) {
            Map<Integer, Integer> counts = new HashMap<>();
            int best = 0;
            int most = ((x1 - x0) * (y1 - y0) + 3) / 4 - 1;
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    int c = argb[y * width + x];
                    if (c >>> 24 >= 128) {
                        int n = counts.merge(c, 1, Integer::sum);
                        if (n > most) {
                            most = n;
                            best = c;
                        }
                    }
                }
            }
            return best;
        }
    }

    /** The mean colour of a part of a picture {@code w} wide; what is see-through counts for less. */
    static int mean(int[] argb, int w, int x0, int y0, int x1, int y1) {
        long r = 0;
        long g = 0;
        long b = 0;
        long a = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int c = argb[y * w + x];
                int alpha = c >>> 24;
                a += alpha;
                r += (long) (c >> 16 & 255) * alpha;
                g += (long) (c >> 8 & 255) * alpha;
                b += (long) (c & 255) * alpha;
            }
        }
        int n = (x1 - x0) * (y1 - y0);
        return a == 0 ? 0 : (int) ((a + n / 2) / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
    }

    /** The drawing as it is, as big as {@link #SHARP_SIDE} and {@link #MAX_PACKED} let it be; null when it is empty. */
    @Nullable
    public static PixelPicture sharp(Raw drawing) {
        for (int side = Math.min(SHARP_SIDE, drawing.longer()); ; side = side * 3 / 4) {
            PixelPicture picture = reduced(drawing.scaled(side));
            if (picture.isEmpty()) {
                return null;
            }
            if (picture.packed().length <= MAX_PACKED || side <= MAX_SIDE) {
                return picture;
            }
        }
    }

    /** In at most {@link #SHARP_COLORS} colours: the ones used most, and the others as the nearest of them. */
    private static PixelPicture reduced(Raw drawing) {
        Map<Integer, long[]> near = new LinkedHashMap<>(); // (the colours that are almost the same: their sum, and how many)
        for (int c : drawing.argb) {
            if (c >>> 24 >= 8) {
                long[] sum = near.computeIfAbsent(c >>> 4 & 0x0F0F0F0F, k -> new long[5]);
                sum[0] += c >>> 24;
                sum[1] += c >> 16 & 255;
                sum[2] += c >> 8 & 255;
                sum[3] += c & 255;
                sum[4]++;
            }
        }
        List<Map.Entry<Integer, long[]>> most = new ArrayList<>(near.entrySet());
        most.sort(Comparator.comparingLong(e -> -e.getValue()[4]));
        int[] palette = new int[Math.min(SHARP_COLORS, most.size())];
        Map<Integer, Integer> place = new HashMap<>();
        for (int i = 0; i < most.size(); i++) {
            long[] s = most.get(i).getValue();
            int c = (int) (s[0] / s[4]) << 24 | (int) (s[1] / s[4]) << 16 | (int) (s[2] / s[4]) << 8 | (int) (s[3] / s[4]);
            if (i < palette.length) {
                palette[i] = c;
                place.put(most.get(i).getKey(), i + 1);
            } else {
                place.put(most.get(i).getKey(), nearest(palette, c) + 1);
            }
        }
        byte[] pixels = new byte[drawing.argb.length];
        for (int i = 0; i < pixels.length; i++) {
            int c = drawing.argb[i];
            pixels[i] = c >>> 24 >= 8 ? (byte) (int) place.get(c >>> 4 & 0x0F0F0F0F) : 0;
        }
        return new PixelPicture(drawing.width, drawing.height, palette, pixels, true);
    }

    private static int nearest(int[] palette, int c) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < palette.length; i++) {
            int far = 0;
            for (int shift = 0; shift <= 24; shift += 8) {
                int d = (palette[i] >>> shift & 255) - (c >>> shift & 255);
                far += d * d;
            }
            if (far < least) {
                least = far;
                best = i;
            }
        }
        return best;
    }

    /** A sharp picture's pixels made small. */
    public byte[] packed() {
        if (packed == null) {
            Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
            deflater.setInput(pixels);
            deflater.finish();
            byte[] out = new byte[pixels.length + 256 + pixels.length / 100];
            int length = 0;
            while (!deflater.finished()) {
                length += deflater.deflate(out, length, out.length - length);
            }
            deflater.end();
            packed = Arrays.copyOf(out, length);
        }
        return packed;
    }

    /** What came over the network or from a save of a sharp picture, or null when it is no good one. */
    @Nullable
    public static PixelPicture unpacked(int width, int height, int[] palette, byte[] packed) {
        if (width < 1 || height < 1 || width > SHARP_SIDE || height > SHARP_SIDE || palette.length > SHARP_COLORS || packed.length > MAX_PACKED) {
            return null;
        }
        byte[] pixels = new byte[width * height];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(packed);
            int length = 0;
            while (length < pixels.length) {
                int n = inflater.inflate(pixels, length, pixels.length - length);
                if (n == 0) {
                    return null;
                }
                length += n;
            }
        } catch (DataFormatException e) {
            return null;
        } finally {
            inflater.end();
        }
        for (byte pixel : pixels) {
            if ((pixel & 255) > palette.length) {
                return null;
            }
        }
        PixelPicture picture = new PixelPicture(width, height, palette, pixels, true);
        picture.packed = packed;
        return picture;
    }

    /** What came over the network or from a save of a picture of big pixels, or null when it is no good picture. */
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

    /** The pixel's colour (0xFFRRGGBB; of a sharp picture 0xAARRGGBB), 0 for an empty one. */
    public int argb(int x, int y) {
        int place = pixels[y * width + x] & 255;
        return place == 0 ? 0 : sharp ? palette[place - 1] : 0xFF000000 | palette[place - 1];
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

    public Raw raw() {
        return new Raw(width, height, argb());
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
            tinted[i] = c & 0xFF000000 | (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
        }
        return new PixelPicture(width, height, tinted, pixels, sharp);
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
        return other == this || other instanceof PixelPicture p && p.hash == hash && p.sharp == sharp && p.width == width && p.height == height
                && Arrays.equals(p.palette, palette) && Arrays.equals(p.pixels, pixels);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return (sharp ? "sharp " : "") + width + "x" + height + " in " + palette.length + " colours";
    }
}
