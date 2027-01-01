package com.kolodkingal.enhanced.client.hologram;

import com.kolodkingal.enhanced.client.render.EnergyGeometry;
import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.client.render.HologramPuppets;
import com.kolodkingal.enhanced.hologram.HologramLooks;
import com.kolodkingal.enhanced.hologram.HologramMakerBlockEntity;
import com.kolodkingal.enhanced.hologram.HologramShow;
import com.kolodkingal.enhanced.hologram.HologramSymbols;
import com.kolodkingal.enhanced.hologram.PixelPicture;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * What a Hologram Maker shows (3.46): a hero in any look or suit ({@link HologramPuppets}), or a symbol or picture
 * ({@link HologramPictures}), see-through and made of light, turning slowly over its plate in a cone of its own colour; a
 * ring of light climbs it again and again, and over it stands its name.
 */
public class HologramMakerRenderer implements BlockEntityRenderer<HologramMakerBlockEntity> {
    private static final int PALE = 0xE6FBFF;
    /** What a hero's own colours are seen through: the blue of a hologram's light. */
    private static final int LIGHT = 0xB4E6FF;
    private static final int PICTURE = 0x6FD0FF;
    /** A picture's longer side at a size of 100, in blocks. */
    private static final float PICTURE_SIDE = 2.0F;
    /** The biggest hero (the Hulkbuster), in blocks. */
    private static final float TALLEST = 7.5F;

    public HologramMakerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HologramMakerBlockEntity maker, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        HologramShow show = maker.show();
        float scale = show.size() / 100.0F;
        float time = (mc.level.getGameTime() % 72000L) + partialTick + Math.floorMod(maker.getBlockPos().hashCode(), 200);
        float flicker = 0.9F + 0.06F * Mth.sin(time * 0.9F) + 0.04F * Mth.sin(time * 2.3F);
        float foot = 0.3F + 0.04F * Mth.sin(time * 0.06F);
        int color = show.tint() >= 0 ? show.tint() : PICTURE;
        float tall;
        float wide;
        Component name = null;
        Component under = null;

        pose.pushPose();
        pose.translate(0.5F, foot, 0.5F);
        float turn = time * 1.2F % 360.0F;
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        PixelPicture picture = HologramPictures.of(show);
        if (picture != null) {
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(maker.getBlockPos()));
            boolean front = eye.x * Mth.sin(turn * Mth.DEG_TO_RAD) + eye.z * Mth.cos(turn * Mth.DEG_TO_RAD) > 0.0;
            tall = HologramPictures.draw(picture, PICTURE_SIDE * scale, pose, buffers, EnergyGeometry.argb(0xFFFFFF, (picture.sharp() ? 0.9F : 0.8F) * flicker), front, eye.length());
            wide = 0.5F * PICTURE_SIDE * scale * picture.width() / Math.max(picture.width(), picture.height());
            name = show.symbol() == null ? null : HologramSymbols.name(show.symbol());
        } else {
            HologramLooks.Look look = show.look();
            if (look == null) {
                pose.popPose();
                return;
            }
            color = look.color();
            pose.scale(scale, scale, scale);
            tall = scale * HologramPuppets.draw(look, partialTick, pose, buffers, LIGHT, 0.6F * flicker);
            wide = (float) (0.45 * scale * (1.0 + look.bigger()));
            name = look.heroName();
            under = look.name();
        }
        pose.popPose();

        // the light it is made of (in the camera's frame, as every energy effect)
        Matrix4f view = new Matrix4f();
        Vec3 base = Vec3.atLowerCornerOf(maker.getBlockPos()).subtract(mc.gameRenderer.getMainCamera().getPosition()).add(0.5, 0.19, 0.5);
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        EnergyGeometry.ribbon(view, glow, base, base.add(0.0, tall + 0.2, 0.0), 0.3F, wide * 1.9F,
                EnergyGeometry.argb(color, 0.3F * flicker), EnergyGeometry.argb(color, 0.0F));
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        EnergyGeometry.ring(view, glow, base, up, 0.36F, 0.06F, 28, EnergyGeometry.argb(PALE, 0.6F * flicker));
        float scan = time % 70.0F / 70.0F;
        EnergyGeometry.ring(view, glow, base.add(0.0, 0.12 + scan * tall, 0.0), up, wide * 1.2F, 0.05F, 36,
                EnergyGeometry.argb(PALE, 0.7F * Mth.sin(scan * Mth.PI)));

        if (name != null && tall > 0.0F) {
            words(mc, pose, buffers, foot + tall + 0.34F * scale, Mth.clamp(scale, 0.5F, 3.0F), name, under, color);
        }
    }

    /** The colour mixed with three parts of white. */
    private static int paler(int rgb) {
        int r = (rgb >> 16 & 255) + 3 * 255 >> 2;
        int g = (rgb >> 8 & 255) + 3 * 255 >> 2;
        int b = (rgb & 255) + 3 * 255 >> 2;
        return r << 16 | g << 8 | b;
    }

    private static void words(Minecraft mc, PoseStack pose, MultiBufferSource buffers, float height, float scale, Component name,
                              @Nullable Component under, int color) {
        Font font = mc.font;
        pose.pushPose();
        pose.translate(0.5F, height, 0.5F);
        pose.mulPose(new Quaternionf(mc.gameRenderer.getMainCamera().rotation()));
        float size = 0.0145F * scale;
        pose.scale(size, -size, size);
        Matrix4f matrix = pose.last().pose();
        int ink = 0xFF000000 | paler(color);
        font.drawInBatch(name, -font.width(name) / 2.0F, -11.0F, ink, false, matrix, buffers, Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        if (under != null && !under.getString().equals(name.getString())) {
            font.drawInBatch(under, -font.width(under) / 2.0F, 0.0F, 0xFF000000 | PALE, false, matrix, buffers, Font.DisplayMode.NORMAL, 0,
                    LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    // A NeoForge hook, not a vanilla method: no @Override (the port compiles this code against vanilla too).
    public AABB getRenderBoundingBox(HologramMakerBlockEntity maker) {
        float scale = maker.show().size() / 100.0F;
        return new AABB(maker.getBlockPos()).inflate(1.0 + 3.0 * scale, 0.0, 1.0 + 3.0 * scale).expandTowards(0.0, TALLEST * scale + 1.5, 0.0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
