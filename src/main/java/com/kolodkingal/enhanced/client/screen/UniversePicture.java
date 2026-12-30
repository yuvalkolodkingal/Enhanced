package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The little picture of a universe made by rules (3.38): its sky with its sun on the left and its night with its moon on
 * the right, the land of its style, the ores in it, and stones that float up when nothing falls there. On the maker's screen
 * it changes with every choice; on the Multiverse screen it is the universe's window.
 */
final class UniversePicture {
    private UniversePicture() {
    }

    static void draw(GuiGraphics g, UniverseRules rules, int x, int y, int w, int h, float time) {
        int sky = rules.sky();
        g.fillGradient(x, y, x + w, y + h, 0xFF000000 | sky, 0xFF000000 | mix(sky, 0xFFFFFF, 0.45F));
        // the night comes in from the right
        for (int i = 0; i < w; i++) {
            float dark = Mth.clamp((i - w * 0.45F) / (w * 0.2F), 0.0F, 1.0F);
            if (dark > 0.0F) {
                g.fill(x + i, y, x + i + 1, y + h, (int) (dark * 225) << 24 | mix(0x05060F, sky, 0.12F));
            }
        }
        for (int i = 0; i < 26; i++) {
            int sx = x + w * 6 / 10 + (int) (hash(i) * w * 0.4F);
            int sy = y + (int) (hash(i + 50) * h * 0.6F);
            g.fill(sx, sy, sx + 1, sy + 1, (int) (120 + 100 * Mth.sin(time * 0.08F + i)) << 24 | 0xFFFFFF);
        }
        int r = Math.max(4, h / 9);
        int sunX = x + w / 4;
        int sunY = y + h / 4;
        disc(g, sunX, sunY, r + 3, 0x50000000 | rules.sun());
        disc(g, sunX, sunY, r, 0xFF000000 | rules.sun());
        int moonX = x + w * 8 / 10;
        disc(g, moonX, sunY, r, 0xFF000000 | rules.moon());
        disc(g, moonX - r / 3, sunY - r / 4, Math.max(1, r / 4), 0xFF000000 | mix(rules.moon(), 0, 0.25F));
        disc(g, moonX + r / 3, sunY + r / 3, Math.max(1, r / 5), 0xFF000000 | mix(rules.moon(), 0, 0.2F));

        int ground = switch (rules.style()) {
            case UniverseRules.NETHER -> 0x6E2A2A;
            case UniverseRules.END -> 0xDDDFA5;
            case UniverseRules.ASGARD -> 0xB9A27A;
            default -> 0x4E9A3A;
        };
        switch (rules.style()) {
            case UniverseRules.END -> {
                island(g, x + w / 4, y + h * 72 / 100, w / 5, h / 5, ground);
                island(g, x + w * 7 / 10, y + h * 64 / 100, w / 4, h / 4, ground);
                g.fill(x + w * 7 / 10, y + h * 40 / 100, x + w * 7 / 10 + 3, y + h * 64 / 100, 0xFF8E6A9A);
                g.fill(x + w * 7 / 10 - 6, y + h * 46 / 100, x + w * 7 / 10, y + h * 46 / 100 + 3, 0xFF8E6A9A);
            }
            case UniverseRules.ASGARD -> {
                island(g, x + w / 2, y + h * 76 / 100, w * 45 / 100, h / 5, ground);
                int[] tall = {18, 28, 44, 58, 44, 28, 18};
                for (int i = 0; i < tall.length; i++) {
                    int cx = x + w / 2 + (i - 3) * w / 11;
                    int top = y + h * 76 / 100 - h * tall[i] / 100;
                    int half = Math.max(1, w / 34);
                    g.fill(cx - half, top, cx + half, y + h * 76 / 100, i % 2 == 0 ? 0xFFD9A531 : 0xFFF2C94C);
                    g.fill(cx - half / 2 - 1, top - half * 2, cx + half / 2 + 1, top, 0xFFFFE38A);
                }
            }
            default -> {
                boolean nether = rules.style() == UniverseRules.NETHER;
                for (int i = 0; i < w; i++) {
                    float t = (float) i / w;
                    int back = y + (int) (h * (0.62F - 0.1F * Mth.sin(t * 9.0F)));
                    int front = y + (int) (h * (0.76F - 0.07F * Mth.sin(t * 13.0F + 1.0F)));
                    g.fill(x + i, back, x + i + 1, y + h, 0xFF000000 | mix(ground, 0, 0.25F));
                    g.fill(x + i, front, x + i + 1, y + h, 0xFF000000 | ground);
                    int stone = y + h * 88 / 100;
                    g.fill(x + i, Math.max(front + 2, stone), x + i + 1, y + h, nether ? 0xFF4A1A1A : 0xFF6E6E72);
                }
                if (nether) {
                    g.fill(x, y + h * 94 / 100, x + w, y + h, 0xFFE8641A);
                } else {
                    int trees = rules.resources();
                    for (int i = 0; i < trees; i++) {
                        int tx = x + (int) (w * (i + 0.5F) / trees);
                        int ty = y + h * 80 / 100;
                        g.fill(tx, ty - h / 9, tx + 1, ty, 0xFF6B4A2B);
                        disc(g, tx, ty - h / 8, Math.max(2, h / 16), 0xFF2F7A2A);
                    }
                }
            }
        }
        // its ores: more of them the richer it is
        int[] ores = {0xD8AF93, 0xFCEE4B, 0x4AEDD9, 0x2C2C2C, 0xE03030, 0x2AE05A, 0xE0734D};
        for (int i = 0; i < rules.resources() * 3; i++) {
            int ox = x + 2 + (int) (hash(i + 200) * (w - 5));
            int oy = y + h * 89 / 100 + (int) (hash(i + 300) * h * 0.08F);
            g.fill(ox, oy, ox + 2, oy + 2, 0xFF000000 | ores[i % ores.length]);
        }
        if (!rules.gravity()) {
            for (int i = 0; i < 6; i++) {
                float up = (hash(i + 400) + time * 0.0015F * (1 + i % 3)) % 1.0F;
                int bx = x + (int) (w * (0.08F + 0.15F * i));
                int by = y + (int) (h * (0.8F - 0.75F * up));
                int s = Math.max(2, h / 22);
                g.fill(bx, by, bx + s, by + s, 0xFF000000 | ground);
                g.fill(bx, by, bx + s, by + 1, 0xFF000000 | mix(ground, 0xFFFFFF, 0.4F));
            }
        }
    }

    private static void island(GuiGraphics g, int cx, int top, int half, int deep, int color) {
        for (int d = 0; d < deep; d++) {
            int width = (int) (half * Math.sqrt(1.0 - (double) d / deep));
            g.fill(cx - width, top + d, cx + width, top + d + 1, 0xFF000000 | (d < 2 ? color : mix(color, 0, 0.25F)));
        }
    }

    static void disc(GuiGraphics g, int cx, int cy, int r, int argb) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, argb);
        }
    }

    /** {@code a} with this share of {@code b} in it. */
    static int mix(int a, int b, float share) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= (int) Mth.lerp(share, a >> shift & 255, b >> shift & 255) << shift;
        }
        return out;
    }

    private static float hash(int i) {
        int h = i * 0x27D4EB2D;
        h ^= h >>> 15;
        h *= 0x165667B1;
        h ^= h >>> 13;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }
}
