package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.gambit.GambitStaff;
import com.kolodkingal.enhanced.mixin.client.ItemInHandRendererAccessor;
import com.kolodkingal.enhanced.platform.event.Side;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.event.client.RenderHandEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Gambit's staff held up to guard, in his own eyes (3.31): laid across the view, as a blocking sword is. Minecraft does this
 * by itself from 1.21.4 on; 1.21.1 only knows a shield, so here it is turned for it.
 */
@Subscriber(side = Side.CLIENT)
public final class GambitGuardView {
    /** Where the game holds an item in first person (ItemInHandRenderer.applyItemArmTransform). */
    private static final float X = 0.56F;
    private static final float Y = -0.52F;
    private static final float Z = -0.72F;

    @Subscribe
    public static void onRenderHand(RenderHandEvent event) {
        //#if <1.21.4
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isUsingItem() || player.getUsedItemHand() != event.getHand()
                || !GambitStaff.isStaff(event.getItemStack())) {
            return;
        }
        event.setCanceled(true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(side * (X - 0.14142136F - 0.25F), Y + 0.08F + 0.25F, Z + 0.14142136F);
        ps.mulPose(Axis.XP.rotationDegrees(-102.25F));
        ps.mulPose(Axis.YP.rotationDegrees(side * 13.365F));
        ps.mulPose(Axis.ZP.rotationDegrees(side * 78.05F));
        ps.translate(-side * X, -Y, -Z);
        ((ItemInHandRendererAccessor) mc.gameRenderer.itemInHandRenderer).enhanced$renderArmWithItem(player, event.getPartialTick(),
                event.getInterpolatedPitch(), event.getHand(), event.getSwingProgress(), event.getItemStack(), event.getEquipProgress(), ps,
                event.getMultiBufferSource(), event.getPackedLight());
        ps.popPose();
        //#endif
    }

    private GambitGuardView() {
    }
}
