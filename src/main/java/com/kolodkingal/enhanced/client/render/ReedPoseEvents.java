package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.Side;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.event.client.RenderPlayerEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;

/**
 * (3.30, Yuval: the feeling) Mister Fantastic's rubber body as it moves: squashed flat where he lands and stretched tall
 * as he jumps ({@link ReedFx#squash}), and spread out flat and wide, face down, while he glides like a parachute
 * ({@link ReedFx#gliding}). The pose is changed round the whole drawn body (pushed before it is drawn, popped after; the
 * last listener before, the first after, so other pushes stay outside it).
 */
@Subscriber(side = Side.CLIENT)
public final class ReedPoseEvents {
    /** The players whose pose this pushed, to pop again. */
    private static final Set<Integer> PUSHED = new HashSet<>();

    private ReedPoseEvents() {
    }

    @Subscribe(priority = Priority.LOWEST)
    public static void onPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        boolean glide = ReedFx.gliding(player);
        float squash = glide ? 0.0F : ReedFx.squash(player, event.getPartialTick());
        if (!glide && Math.abs(squash) < 0.005F) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        PUSHED.add(player.getId());
        if (glide) {
            float yaw = 180.0F - Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot);
            float h = 0.9F * (float) player.getScale();
            pose.translate(0.0F, h, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            pose.scale(1.9F, 1.15F, 0.45F);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(0.0F, -h, 0.0F);
        } else {
            float wide = 1.0F + 0.7F * squash;
            pose.scale(wide, 1.0F - squash, wide);
        }
    }

    @Subscribe(priority = Priority.HIGHEST)
    public static void onPost(RenderPlayerEvent.Post event) {
        if (PUSHED.remove(event.getEntity().getId())) {
            event.getPoseStack().popPose();
        }
    }
}
