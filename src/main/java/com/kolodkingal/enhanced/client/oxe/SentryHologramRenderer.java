package com.kolodkingal.enhanced.client.oxe;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.render.EnergyGeometry;
import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.oxe.SentryHologramBlock;
import com.kolodkingal.enhanced.oxe.SentryHologramBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Project Sentry's hologram (3.45): the Sentry in his suit and cape, see-through and made of light, turning slowly over the
 * projector in a cone of gold; a ring of light climbs him again and again, as if he were being scanned, and over his head
 * stand the words "The power of a million exploding suns". The great one of the lobby is more than twice as big.
 */
public class SentryHologramRenderer implements BlockEntityRenderer<SentryHologramBlockEntity> {
    public static final ModelLayerLocation CAPE = new ModelLayerLocation(Enhanced.id("sentry_hologram_cape"), "main");
    private static final int GOLD = 0xFFC63A;
    private static final int PALE = 0xFFF3C4;
    private static final float SMALL_SCALE = 0.95F;
    private static final float BIG_SCALE = 1.9F;

    private final ModelPart film;
    private final ModelPart comics;
    private final ModelPart cape;

    public SentryHologramRenderer(BlockEntityRendererProvider.Context context) {
        this.film = pose(context.bakeLayer(ModelLayers.PLAYER));
        this.comics = pose(context.bakeLayer(ModelLayers.PLAYER_SLIM));
        this.cape = context.bakeLayer(CAPE);
    }

    /** The cape's cloth, as the game cuts a cape's texture (64x32). */
    public static LayerDefinition createCape() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, 0.0F, -1.0F, 10.0F, 16.0F, 1.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** He stands with his arms a little out. The parts are asked for by name: on some versions the sleeves hang on the arms. */
    private static ModelPart pose(ModelPart root) {
        for (String name : new String[] {"ear", "cloak"}) {
            if (root.hasChild(name)) {
                root.getChild(name).visible = false;
            }
        }
        for (String side : new String[] {"right", "left"}) {
            float out = side.equals("right") ? 0.16F : -0.16F;
            root.getChild(side + "_arm").zRot = out;
            if (root.hasChild(side + "_sleeve")) {
                root.getChild(side + "_sleeve").zRot = out;
            }
        }
        return root;
    }

    private static ResourceLocation suit(boolean comics, String part) {
        return Enhanced.id("textures/entity/suit/sentry_" + (comics ? "comics" : "mcu") + part + ".png");
    }

    @Override
    public void render(SentryHologramBlockEntity hologram, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                       int overlay) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = hologram.getBlockState();
        if (mc.level == null || !(state.getBlock() instanceof SentryHologramBlock)) {
            return;
        }
        boolean comic = state.getValue(SentryHologramBlock.COMICS);
        float scale = state.getValue(SentryHologramBlock.BIG) ? BIG_SCALE : SMALL_SCALE;
        // (every projector in its own time, so that a row of them does not move as one)
        float time = (mc.level.getGameTime() % 72000L) + partialTick + Math.floorMod(hologram.getBlockPos().hashCode(), 200);
        float flicker = 0.9F + 0.06F * Mth.sin(time * 0.9F) + 0.04F * Mth.sin(time * 2.3F);
        float foot = 0.3F + 0.04F * Mth.sin(time * 0.06F);

        // the Sentry
        int tint = EnergyGeometry.argb(0xFFF1CE, 0.55F * flicker);
        pose.pushPose();
        pose.translate(0.5F, foot, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(time * 1.2F % 360.0F));
        pose.scale(-scale, -scale, scale);
        pose.translate(0.0F, -1.501F, 0.0F);
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 0.125F);
        pose.mulPose(Axis.XP.rotationDegrees(7.0F + 2.0F * Mth.sin(time * 0.07F)));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        cape.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(suit(comic, "_cape"))), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, tint);
        pose.popPose();
        (comic ? comics : film).render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(suit(comic, ""))),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint);
        pose.popPose();

        // the light he is made of (in the camera's frame, as every energy effect)
        Matrix4f view = new Matrix4f();
        Vec3 base = Vec3.atLowerCornerOf(hologram.getBlockPos()).subtract(mc.gameRenderer.getMainCamera().getPosition()).add(0.5, 0.19, 0.5);
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        float tall = 2.0F * scale;
        EnergyGeometry.ribbon(view, glow, base, base.add(0.0, tall + 0.2, 0.0), 0.3F, 0.85F * scale,
                EnergyGeometry.argb(GOLD, 0.34F * flicker), EnergyGeometry.argb(GOLD, 0.0F));
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        EnergyGeometry.ring(view, glow, base, up, 0.36F, 0.06F, 28, EnergyGeometry.argb(PALE, 0.6F * flicker));
        float scan = time % 70.0F / 70.0F;
        EnergyGeometry.ring(view, glow, base.add(0.0, 0.12 + scan * tall, 0.0), up, 0.52F * scale, 0.05F, 32,
                EnergyGeometry.argb(PALE, 0.7F * Mth.sin(scan * Mth.PI)));

        // the words
        words(mc, pose, buffers, foot + tall + 0.42F * scale, scale);
    }

    private static void words(Minecraft mc, PoseStack pose, MultiBufferSource buffers, float height, float scale) {
        Font font = mc.font;
        Component name = Component.translatable("hologram.enhanced.sentry.name");
        Component says = Component.translatable("hologram.enhanced.sentry.says");
        pose.pushPose();
        pose.translate(0.5F, height, 0.5F);
        pose.mulPose(new Quaternionf(mc.gameRenderer.getMainCamera().rotation()));
        float size = 0.0135F * scale;
        pose.scale(size, -size, size);
        Matrix4f matrix = pose.last().pose();
        font.drawInBatch(name, -font.width(name) / 2.0F, -11.0F, 0xFFFFC63A, false, matrix, buffers, Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        font.drawInBatch(says, -font.width(says) / 2.0F, 0.0F, 0xFFFFF3C4, false, matrix, buffers, Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    // A NeoForge hook, not a vanilla method: no @Override (the port compiles this code against vanilla too).
    public AABB getRenderBoundingBox(SentryHologramBlockEntity hologram) {
        return new AABB(hologram.getBlockPos()).inflate(1.5, 0.0, 1.5).expandTowards(0.0, 5.0, 0.0);
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
