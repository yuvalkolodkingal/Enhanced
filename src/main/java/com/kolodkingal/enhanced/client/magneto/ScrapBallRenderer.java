package com.kolodkingal.enhanced.client.magneto;

import com.kolodkingal.enhanced.entity.ScrapBallEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * (3.27) A giant ball of scrap metal of Magneto's Scrap Storm: an iron core with scrap of every kind pressed round it (anvils,
 * chains, bars, rails, hoppers, cauldrons, rusty copper), turning as it flies. Each ball's scrap lies its own way (its id).
 */
public class ScrapBallRenderer extends EntityRenderer<ScrapBallEntity> {
    private static final BlockState[] SCRAP = {
            Blocks.IRON_BLOCK.defaultBlockState(), Blocks.ANVIL.defaultBlockState(), Blocks.CHAIN.defaultBlockState(),
            Blocks.IRON_BARS.defaultBlockState(), Blocks.RAIL.defaultBlockState(), Blocks.HOPPER.defaultBlockState(),
            Blocks.CAULDRON.defaultBlockState(), Blocks.WEATHERED_CUT_COPPER.defaultBlockState(), Blocks.RAW_IRON_BLOCK.defaultBlockState(),
            Blocks.IRON_TRAPDOOR.defaultBlockState(), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(),
            Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(), Blocks.CHIPPED_ANVIL.defaultBlockState(), Blocks.LANTERN.defaultBlockState()};
    /** The pieces round the core: 22 points spread over a sphere. */
    private static final int PIECES = 22;
    private static final float RADIUS = 1.05F;

    public ScrapBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.2F;
    }

    @Override
    public void render(ScrapBallEntity ball, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = ball.tickCount + partialTick;
        var blocks = Minecraft.getInstance().getBlockRenderer();
        poseStack.pushPose();
        poseStack.translate(0.0, ball.getBbHeight() / 2.0, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 9.0F + ball.getId() * 37.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(age * 14.0F));
        // the core
        poseStack.pushPose();
        poseStack.scale(1.7F, 1.7F, 1.7F);
        poseStack.translate(-0.5, -0.5, -0.5);
        blocks.renderSingleBlock(Blocks.IRON_BLOCK.defaultBlockState(), poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        // the scrap round it, on a Fibonacci sphere
        int seed = ball.getId() * 7;
        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < PIECES; i++) {
            double y = 1.0 - (i + 0.5) * 2.0 / PIECES;
            double r = Math.sqrt(1.0 - y * y);
            double theta = golden * i;
            poseStack.pushPose();
            poseStack.translate(Math.cos(theta) * r * RADIUS, y * RADIUS, Math.sin(theta) * r * RADIUS);
            poseStack.mulPose(Axis.YP.rotationDegrees((i * 73 + seed) % 360));
            poseStack.mulPose(Axis.ZP.rotationDegrees((i * 151 + seed) % 360));
            float size = 0.75F + ((i * 29 + seed) % 5) * 0.08F;
            poseStack.scale(size, size, size);
            poseStack.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(SCRAP[Math.floorMod(i * 5 + seed, SCRAP.length)], poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(ball, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(ScrapBallEntity ball) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
