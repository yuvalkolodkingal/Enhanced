package com.kolodkingal.enhanced.client.hologram;

import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.client.render.ShaderPacks;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.hologram.HologramShow;
import com.kolodkingal.enhanced.hologram.HologramSymbols;
import com.kolodkingal.enhanced.hologram.PixelPicture;
import com.kolodkingal.enhanced.hologram.SvgPixels;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The symbols and pictures of the holograms (3.46) on this computer: the ready-made symbols' drawings turned into pixels
 * once, each picture's texture, and the picture standing in the world as a thin slab of pixels (a sharp one as a sheet of light),
 * which reads the right way round from both sides.
 */
public final class HologramPictures {
    private static final int KEPT = 160;
    private static final Map<String, PixelPicture> SYMBOLS = new HashMap<>();
    /** Of a sharp picture: one for each size it is drawn in. */
    private record Drawn(PixelPicture picture, int side) {
    }

    private static final Map<Drawn, ResourceLocation> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<PixelPicture, Map<Integer, PixelPicture>> TINTED = new HashMap<>();
    private static int made;

    /** A ready-made symbol (empty if its drawing is missing). */
    public static PixelPicture symbol(String id) {
        return SYMBOLS.computeIfAbsent(id, key -> {
            Resource file = Minecraft.getInstance().getResourceManager().getResource(Enhanced.id("hologram_symbols/" + key + ".svg")).orElse(null);
            if (file != null) {
                try (InputStream in = file.open()) {
                    PixelPicture picture = SvgPixels.read(new String(in.readAllBytes(), StandardCharsets.UTF_8), HologramSymbols.SIDE);
                    if (picture != null) {
                        return picture;
                    }
                } catch (java.io.IOException e) {
                    Enhanced.LOGGER.warn("The hologram symbol {} can't be read", key, e);
                }
            }
            return PixelPicture.EMPTY;
        });
    }

    /** The picture a hologram shows, in its colour, or null when it shows a hero. */
    @Nullable
    public static PixelPicture of(HologramShow show) {
        PixelPicture picture = show.isPicture() ? show.picture() : show.symbol() != null ? symbol(show.symbol()) : null;
        if (picture == null || show.tint() < 0) {
            return picture;
        }
        if (TINTED.size() > KEPT) {
            TINTED.clear();
        }
        return TINTED.computeIfAbsent(picture, p -> new HashMap<>()).computeIfAbsent(show.tint(), picture::in);
    }

    /** The picture's texture; of a sharp one, its longer side at most {@code side} pixels. */
    private static ResourceLocation texture(PixelPicture picture, int side) {
        int longer = Math.max(picture.width(), picture.height());
        Drawn key = new Drawn(picture, picture.sharp() ? Mth.clamp(side, 1, longer) : longer);
        ResourceLocation known = TEXTURES.get(key);
        if (known != null) {
            return known;
        }
        PixelPicture.Raw raw = picture.raw().scaled(key.side());
        NativeImage image = new NativeImage(raw.width(), raw.height(), true);
        for (int y = 0; y < raw.height(); y++) {
            for (int x = 0; x < raw.width(); x++) {
                int c = raw.argb()[y * raw.width() + x];
                if (c == 0 && picture.sharp()) {
                    c = beside(raw, x, y);
                }
                int abgr = c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
                image.setPixelRGBA(x, y, abgr);
            }
        }
        ResourceLocation id = Enhanced.id("hologram/picture_" + made++);
        DynamicTexture texture = new DynamicTexture(image);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        TEXTURES.put(key, id);
        if (TEXTURES.size() > KEPT) {
            Iterator<ResourceLocation> oldest = TEXTURES.values().iterator();
            Minecraft.getInstance().getTextureManager().release(oldest.next());
            oldest.remove();
        }
        return id;
    }

    /** The colour next to an empty place, not to be seen: smoothed, the edge would else turn dark. */
    private static int beside(PixelPicture.Raw raw, int x, int y) {
        for (int j = Math.max(0, y - 1); j <= Math.min(raw.height() - 1, y + 1); j++) {
            for (int i = Math.max(0, x - 1); i <= Math.min(raw.width() - 1, x + 1); i++) {
                int c = raw.argb()[j * raw.width() + i];
                if (c >>> 24 != 0) {
                    return c & 0xFFFFFF;
                }
            }
        }
        return 0;
    }

    /** Draws the picture on the screen, as big as fits a square {@code side} wide, in its middle. */
    public static void draw(GuiGraphics g, PixelPicture picture, int x, int y, int side) {
        int longer = Math.max(picture.width(), picture.height());
        int w = Math.max(1, picture.width() * side / longer);
        int h = Math.max(1, picture.height() * side / longer);
        ResourceLocation texture = texture(picture, (int) Math.round(side * Minecraft.getInstance().getWindow().getGuiScale()));
        int left = x + (side - w) / 2;
        int top = y + (side - h) / 2;
        int pw = picture.width();
        int ph = picture.height();
        RenderSystem.enableBlend();
        g.blit(texture, left, top, w, h, 0.0F, 0.0F, pw, ph, pw, ph);
    }

    /**
     * Draws the picture standing on the middle of its lower edge, its longer side {@code side} blocks long, a pixel thick;
     * returns how high it is. {@code front}: the viewer is before it (+Z); from behind it is turned round, so that it reads
     * the right way from everywhere. {@code far}: how many blocks away the viewer is.
     */
    public static float draw(PixelPicture picture, float side, PoseStack pose, MultiBufferSource buffers, int color, boolean front, double far) {
        float px = side / Math.max(picture.width(), picture.height());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(front ? 0.0F : 180.0F));
        pose.scale(px, px, px);
        pose.translate(-picture.width() / 2.0F, 0.0F, 0.0F);
        if (picture.sharp()) {
            sheet(picture, pose.last(), buffers, color, side, far);
        } else {
            slab(picture, pose.last(), buffers.getBuffer(ShaderPacks.shining(texture(picture, 0))), color);
        }
        pose.popPose();
        return picture.height() * px;
    }

    /**
     * A sharp picture, smooth from near and from far: it is drawn in the half, the quarter... of its pixels when it is so
     * small on the screen that it would else skip some and glitter as it turns.
     */
    private static void sheet(PixelPicture p, PoseStack.Pose pose, MultiBufferSource buffers, int color, float side, double far) {
        double seen = side * Minecraft.getInstance().getWindow().getHeight() * 0.75 / Math.max(far, 0.5);
        int longer = Math.max(p.width(), p.height());
        int texture = longer;
        while (texture > 2.0 * seen && texture > 16) {
            texture /= 2;
        }
        VertexConsumer out = buffers.getBuffer(EnhancedRenderTypes.oneSidedShade(texture(p, texture)));
        int w = p.width();
        int h = p.height();
        out.addVertex(pose, 0, 0, 0).setUv(0, 1).setColor(color);
        out.addVertex(pose, w, 0, 0).setUv(1, 1).setColor(color);
        out.addVertex(pose, w, h, 0).setUv(1, 0).setColor(color);
        out.addVertex(pose, 0, h, 0).setUv(0, 0).setColor(color);
    }

    /** Its face, half a pixel before the middle, and the edges of its pixels as far behind it. */
    private static void slab(PixelPicture p, PoseStack.Pose pose, VertexConsumer out, int color) {
        int w = p.width();
        int h = p.height();
        float z = 0.5F;
        float b = -z;
        quad(pose, out, color, 0, 0, 1, 0, h, z, 0, 0, z, w, 0, z, w, h, z, 0, 0, 0, 1, 1, 1, 1, 0);
        int edge = (color >>> 24) * 3 / 4 << 24 | color & 0xFFFFFF;
        for (int y = 0; y < h; y++) {
            for (int side = -1; side <= 1; side += 2) { // (the edges up and down: as long as the pixels go on in one colour)
                int from = 0;
                while (from < w) {
                    if (!p.filled(from, y) || p.filled(from, y + side)) {
                        from++;
                        continue;
                    }
                    int to = from + 1;
                    while (to < w && p.argb(to, y) == p.argb(from, y) && !p.filled(to, y + side)) {
                        to++;
                    }
                    float at = side < 0 ? h - y : h - y - 1;
                    float u = (from + 0.5F) / w;
                    float v = (y + 0.5F) / h;
                    quad(pose, out, edge, 0, -side, 0, from, at, b, from, at, z, to, at, z, to, at, b, u, v, u, v, u, v, u, v);
                    from = to;
                }
            }
        }
        for (int x = 0; x < w; x++) {
            for (int side = -1; side <= 1; side += 2) {
                int from = 0;
                while (from < h) {
                    if (!p.filled(x, from) || p.filled(x + side, from)) {
                        from++;
                        continue;
                    }
                    int to = from + 1;
                    while (to < h && p.argb(x, to) == p.argb(x, from) && !p.filled(x + side, to)) {
                        to++;
                    }
                    float at = side < 0 ? x : x + 1;
                    float u = (x + 0.5F) / w;
                    float v = (from + 0.5F) / h;
                    quad(pose, out, edge, side, 0, 0, at, h - from, b, at, h - to, b, at, h - to, z, at, h - from, z, u, v, u, v, u, v, u, v);
                    from = to;
                }
            }
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, int color, float nx, float ny, float nz, float... v) {
        for (int i = 0; i < 4; i++) {
            out.addVertex(pose, v[i * 3], v[i * 3 + 1], v[i * 3 + 2]).setColor(color).setUv(v[12 + i * 2], v[13 + i * 2])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        }
    }

    /** The resources are loaded again: so are the symbols. */
    public static void forgetSymbols() {
        SYMBOLS.clear();
        TINTED.clear();
    }

    private HologramPictures() {
    }
}
