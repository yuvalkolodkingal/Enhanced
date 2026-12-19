package com.kolodkingal.enhanced.client.fantastic;

import com.kolodkingal.enhanced.fantastic.world.RocketEntity;
import com.mojang.blaze3d.vertex.PoseStack;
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
 * The Fantastic Four's rocket (3.26), made of blocks: a white body with a blue band and a ring of portholes, four orange
 * fins, a nose that narrows to a red tip; while it flies, a fire of blocks of light under it.
 */
public class RocketRenderer extends EntityRenderer<RocketEntity> {
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState BLUE = Blocks.BLUE_CONCRETE.defaultBlockState();
    private static final BlockState WINDOW = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState FIN = Blocks.ORANGE_CONCRETE.defaultBlockState();
    private static final BlockState NOSE = Blocks.RED_CONCRETE.defaultBlockState();
    private static final BlockState FIRE = Blocks.SHROOMLIGHT.defaultBlockState();

    public RocketRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.5F;
    }

    @Override
    public void render(RocketEntity rocket, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        int lit = 0xF000F0;
        poseStack.pushPose();
        // the body: a cross of blocks three wide, eleven high
        for (int y = 0; y < 11; y++) {
            BlockState s = y == 3 ? BLUE : y == 7 || y == 8 ? WINDOW : y >= 9 ? QUARTZ : WHITE;
            for (int[] c : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (y >= 7 && y <= 9 && c[0] == 0 && c[1] == 0) {
                    continue; // the cabin, where they sit
                }
                block(poseStack, buffers, s, c[0], y, c[1], light, 1.0F);
            }
        }
        // the fins
        for (int[] c : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            for (int y = 0; y < 3; y++) {
                block(poseStack, buffers, FIN, c[0], y, c[1], light, 1.0F);
            }
            block(poseStack, buffers, FIN, c[0] * 3 / 2 + Integer.signum(c[0]), 0, c[1] * 3 / 2 + Integer.signum(c[1]), light, 1.0F);
        }
        // the nose
        block(poseStack, buffers, WHITE, 0, 11, 0, light, 1.0F);
        block(poseStack, buffers, NOSE, 0, 12, 0, light, 0.7F);
        block(poseStack, buffers, NOSE, 0, 13, 0, light, 0.4F);
        if (rocket.launched()) {
            float flicker = 0.8F + 0.2F * (float) Math.sin((rocket.tickCount + partialTick) * 1.7F);
            block(poseStack, buffers, FIRE, 0, -1, 0, lit, flicker);
            block(poseStack, buffers, FIRE, 0, -2, 0, lit, flicker * 0.7F);
        }
        poseStack.popPose();
        super.render(rocket, yaw, partialTick, poseStack, buffers, light);
    }

    /** A block centred on (x, z) at height y, scaled round its centre. */
    private static void block(PoseStack poseStack, MultiBufferSource buffers, BlockState state, int x, int y, int z, int light, float scale) {
        poseStack.pushPose();
        poseStack.translate(x, y + 0.5, z);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(RocketEntity rocket) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
