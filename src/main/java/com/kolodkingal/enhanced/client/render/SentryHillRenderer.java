package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.sentry.SentryHillEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The hill the Sentry holds up or has thrown (3.44): a mound of the ground it was torn from, grass on top and earth and rock
 * hanging in a point under it. Only its outside is drawn.
 */
public class SentryHillRenderer extends EntityRenderer<SentryHillEntity> {
    /** One block of it, from the middle of the hill: layer 0 is its skin, 1 what lies under that, 2 its root. */
    private record Cell(int x, int y, int z, int layer) {
    }

    private static final int R = 4;
    private static final List<Cell> CELLS = shape();

    public SentryHillRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 3.0F;
    }

    /** The highest and the lowest block of a column, or null where there is none. */
    private static int[] column(int x, int z) {
        double wobble = 0.5 * Math.sin(x * 2.3 + z * 1.7) + 0.35 * Math.cos(z * 2.9 - x);
        double r = Math.sqrt(x * x + z * z) + 0.35 * wobble;
        if (r > R + 0.3) {
            return null;
        }
        double k = 1.0 - r * r / ((R + 0.6) * (R + 0.6));
        return new int[]{Mth.floor(3.2 * k + 0.5 * wobble), -Mth.floor(3.6 * k * k + 0.6 + 0.6 * wobble)};
    }

    private static boolean has(int x, int y, int z) {
        int[] c = column(x, z);
        return c != null && y <= c[0] && y >= c[1];
    }

    private static List<Cell> shape() {
        List<Cell> cells = new ArrayList<>();
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                int[] c = column(x, z);
                if (c == null) {
                    continue;
                }
                for (int y = c[1]; y <= c[0]; y++) {
                    if (has(x + 1, y, z) && has(x - 1, y, z) && has(x, y, z + 1) && has(x, y, z - 1) && y < c[0] && y > c[1]) {
                        continue; // (nobody sees it)
                    }
                    cells.add(new Cell(x, y, z, y == c[0] ? 0 : y >= c[0] - 2 && y > -2 ? 1 : 2));
                }
            }
        }
        return List.copyOf(cells);
    }

    @Override
    public void render(SentryHillEntity hill, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float age = hill.tickCount + partialTick;
        BlockState[] layers = {hill.top(), hill.under(), hill.deep()};
        var blocks = Minecraft.getInstance().getBlockRenderer();
        poseStack.pushPose();
        poseStack.translate(0.0, SentryHillEntity.ROOT - 0.5, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(hill.getId() * 90.0F % 360.0F + 6.0F * Mth.sin(age * 0.05F)));
        poseStack.mulPose(Axis.XP.rotationDegrees(3.0F * Mth.sin(age * 0.11F)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(3.0F * Mth.cos(age * 0.09F)));
        for (Cell cell : CELLS) {
            poseStack.pushPose();
            poseStack.translate(cell.x - 0.5, cell.y - 0.5, cell.z - 0.5);
            blocks.renderSingleBlock(layers[cell.layer], poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(hill, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(SentryHillEntity hill) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
