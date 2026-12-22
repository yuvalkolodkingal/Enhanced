package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.gambit.ChargeSize;
import com.kolodkingal.enhanced.gambit.ChargedItemEntity;
import com.kolodkingal.enhanced.gambit.GambitBlast;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/**
 * A thing Gambit threw (3.31): the thing itself, spinning (a card flat like a disc, a sword end over end), lit from within
 * and wrapped in a pink and violet glow that breathes.
 */
public class ChargedItemRenderer extends EntityRenderer<ChargedItemEntity> {
    private final ItemRenderer itemRenderer;

    public ChargedItemRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(ChargedItemEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // Not on the tick it leaves his hand: the glow would hide his face.
        if (entity.tickCount < 1 || entity.tickCount < 2 && entityRenderDispatcher.camera.getEntity().distanceToSqr(entity) < 12.25) {
            return;
        }
        ChargeSize size = entity.size();
        float age = entity.tickCount + partialTicks;
        poseStack.pushPose();
        poseStack.translate(0.0F, entity.getBbHeight() * 0.5F, 0.0F);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F));
        switch (size) {
            case CARD -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(80.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * 55.0F));
            }
            case BLOCK -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(age * 11.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(age * -17.0F));
            }
            default -> poseStack.mulPose(Axis.ZP.rotationDegrees(age * -38.0F));
        }
        poseStack.scale(size.scale, size.scale, size.scale);
        itemRenderer.renderStatic(entity.getItem(), ItemDisplayContext.NONE, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer,
                entity.level(), entity.getId());
        poseStack.popPose();
        float breath = 0.94F + 0.06F * Mth.sin(age * 1.1F);
        float round = size.scale * (size == ChargeSize.BLOCK ? 0.95F : 0.55F) * breath;
        EnergyGeometry.veil(poseStack.last().pose(), buffer.getBuffer(EnhancedRenderTypes.ENERGY_VEIL), Vec3.ZERO, round, 14, 7,
                GambitBlast.PINK, 0.22F, 0.55F);
        EnergyGeometry.veil(poseStack.last().pose(), buffer.getBuffer(EnhancedRenderTypes.ENERGY_BEAM), Vec3.ZERO, round * 1.2F, 14, 7,
                GambitBlast.VIOLET, 0.06F, 0.35F);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ChargedItemEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
