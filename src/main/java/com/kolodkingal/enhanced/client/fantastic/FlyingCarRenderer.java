package com.kolodkingal.enhanced.client.fantastic;

import com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity;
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
 * A flying car of Earth-828 (3.26), made of blocks at half size: a long rounded body in its colour on a white skirt, a
 * glass bubble over the seats, red lamps behind and a glow beneath.
 */
public class FlyingCarRenderer extends EntityRenderer<FlyingCarEntity> {
    private static final BlockState[] BODY = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.CYAN_CONCRETE.defaultBlockState(),
            Blocks.ORANGE_CONCRETE.defaultBlockState(), Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(), Blocks.PINK_CONCRETE.defaultBlockState()};
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState LAMP = Blocks.REDSTONE_BLOCK.defaultBlockState();
    private static final BlockState GLOW = Blocks.SEA_LANTERN.defaultBlockState();

    public FlyingCarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(FlyingCarEntity car, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        BlockState body = BODY[Math.floorMod(car.color(), BODY.length)];
        int lit = 0xF000F0;
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.scale(0.5F, 0.5F, 0.5F);
        // the white skirt and the coloured body, 3 wide and 7 long (nose toward +z)
        for (int z = -3; z <= 3; z++) {
            for (int x = -1; x <= 1; x++) {
                boolean corner = Math.abs(x) == 1 && Math.abs(z) == 3;
                if (!corner) {
                    block(poseStack, buffers, Math.abs(z) == 3 || Math.abs(x) == 1 ? WHITE : body, x, 0, z, light);
                }
            }
        }
        for (int z = -2; z <= 2; z++) {
            for (int x = -1; x <= 1; x++) {
                block(poseStack, buffers, z == 2 || z == -2 ? body : Math.abs(x) == 1 ? body : WHITE, x, 1, z, light);
            }
        }
        // the bubble
        for (int z = -1; z <= 1; z++) {
            for (int x = -1; x <= 1; x++) {
                block(poseStack, buffers, GLASS, x, 2, z, light);
            }
        }
        block(poseStack, buffers, LAMP, -1, 1, -3, lit);
        block(poseStack, buffers, LAMP, 1, 1, -3, lit);
        block(poseStack, buffers, GLOW, 0, -1, 0, lit);
        poseStack.popPose();
        super.render(car, yaw, partialTick, poseStack, buffers, light);
    }

    private static void block(PoseStack poseStack, MultiBufferSource buffers, BlockState state, int x, int y, int z, int light) {
        poseStack.pushPose();
        poseStack.translate(x - 0.5, y, z - 0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(FlyingCarEntity car) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
