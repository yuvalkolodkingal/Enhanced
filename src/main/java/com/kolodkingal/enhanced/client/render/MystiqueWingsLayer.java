package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The wings Mystique grows (3.33, G; Yuval: "make her able to grow wings on will"): great blue wings of her own scaly skin,
 * an arm and four long fingers with a scalloped skin between them. They push out of her back small and folded and open as
 * they grow, hang half folded behind her on the ground, beat as she hovers and climbs, and glide when she is fast.
 *
 * <p>A wing is drawn flat on its picture ({@code mystique_wings.png}: 32 body pixels across from her spine, 32 down) and
 * bent into its pose: each point of it has a place in the open wing and one in the folded wing.
 */
public class MystiqueWingsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation TEXTURE = Enhanced.id("textures/entity/mystique_wings.png");
    private static final ResourceLocation BONE = Enhanced.id("textures/entity/mystique_wing_bone.png");
    /** The picture's span (body pixels) and how far above the shoulder it begins. */
    private static final float SPAN = 32.0F;
    private static final float ABOVE = 14.0F;
    private static final float GROW_TICKS = 14.0F;

    // The wing's points: out from the spine, down from the shoulder. (tools/gen_mystique.py draws the picture on the same.)
    private static final int ROOT = 0;
    private static final int WRIST = 1;
    private static final int TIP_1 = 2;
    private static final int NOTCH_1 = 3;
    private static final int TIP_2 = 4;
    private static final int NOTCH_2 = 5;
    private static final int TIP_3 = 6;
    private static final int NOTCH_3 = 7;
    private static final int TIP_4 = 8;
    private static final int NOTCH_4 = 9;
    private static final int HIP = 10;
    private static final float[][] OPEN = {{0, 0}, {11, -10}, {30, -11}, {25.5F, -2.5F}, {29, 5}, {21.5F, 7}, {21, 14}, {14.5F, 10.5F},
            {11, 16}, {6, 10.5F}, {0, 9}};
    private static final float[][] FOLDED = {{0, 0}, {5, -11}, {9, 12}, {8, 9}, {7.5F, 14}, {6.5F, 10}, {5.5F, 14}, {4.5F, 10},
            {3.5F, 13}, {2, 9}, {0, 8}};
    private static final int[][] SKIN = {{WRIST, TIP_1, NOTCH_1, TIP_2}, {WRIST, TIP_2, NOTCH_2, TIP_3}, {WRIST, TIP_3, NOTCH_3, TIP_4},
            {ROOT, WRIST, TIP_4, NOTCH_4}, {ROOT, NOTCH_4, HIP, HIP}};
    private static final int[][] BONES = {{ROOT, WRIST}, {WRIST, TIP_1}, {WRIST, TIP_2}, {WRIST, TIP_3}, {WRIST, TIP_4}};

    /** How far a player's wings have grown and opened, and when that was last worked out. */
    private static final class State {
        float grown;
        float open;
        float beat;
        float glide;
        float age = -1.0F;
    }

    private static final Map<Player, State> STATES = new WeakHashMap<>();

    public MystiqueWingsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        PowerData data = Powers.get(player);
        boolean out = data.has(HeroAbility.MYSTIQUE_WINGS) && data.is(Live.MYSTIQUE_WINGS);
        State s = STATES.get(player);
        if (s == null) {
            if (!out) {
                return;
            }
            s = new State();
            STATES.put(player, s);
        }
        advance(s, player, data, out, player.tickCount + partialTicks);
        if (s.grown <= 0.01F || player.isInvisible() || player.isSpectator()) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0F);
        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        // (out of the back: a small overshoot as they snap open)
        float g = s.grown;
        float size = g * (1.0F + 0.25F * Mth.sin(g * Mth.PI));
        float flap = Mth.lerp(s.open, 1.5F, Mth.lerp(s.glide, 34.0F, 7.0F)) * Mth.sin(s.beat) + Mth.lerp(s.open, 0.0F, 8.0F);
        float sweep = Mth.lerp(s.open, 52.0F, Mth.lerp(s.glide, 16.0F, 24.0F));
        VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int side = -1; side <= 1; side += 2) {
            Vec3[] at = new Vec3[OPEN.length];
            for (int i = 0; i < at.length; i++) {
                // (the tips trail a little behind the beat of the arm)
                float lag = Mth.lerp(s.open, 0.0F, 1.0F) * (i > WRIST && i < HIP ? 9.0F * Mth.sin(s.beat - 0.9F) : 0.0F);
                at[i] = place(i, side, size, s.open * Mth.clamp(g * 1.6F - 0.6F, 0.0F, 1.0F), flap, lag, sweep);
            }
            for (int[] piece : SKIN) {
                skin(skin, poseStack.last(), at, piece, light, overlay);
            }
        }
        VertexConsumer bone = buffers.getBuffer(RenderType.entityCutoutNoCull(BONE));
        for (int side = -1; side <= 1; side += 2) {
            for (int b = 0; b < BONES.length; b++) {
                Vec3[] ends = new Vec3[2];
                for (int e = 0; e < 2; e++) {
                    int i = BONES[b][e];
                    float lag = s.open * (i > WRIST ? 9.0F * Mth.sin(s.beat - 0.9F) : 0.0F);
                    ends[e] = place(i, side, size, s.open * Mth.clamp(g * 1.6F - 0.6F, 0.0F, 1.0F), flap, lag, sweep);
                }
                Vec3 d = ends[1].subtract(ends[0]);
                if (d.lengthSqr() > 1.0E-4) {
                    d = d.normalize();
                    NightcrawlerLayer.path(bone, poseStack.last(), ends, new Vec3[]{d, d}, (b == 0 ? 0.85F : 0.5F) * size,
                            (b == 0 ? 0.6F : 0.16F) * size, 0.0F, 0.7F, light, overlay);
                }
            }
        }
        poseStack.popPose();
    }

    private static void advance(State s, AbstractClientPlayer player, PowerData data, boolean out, float now) {
        float dt = s.age < 0.0F ? 0.0F : now - s.age;
        if (dt < 0.0F || dt > 20.0F) {
            dt = 1.0F;
        }
        s.age = now;
        s.grown = Mth.clamp(s.grown + (out ? dt : -dt) / GROW_TICKS, 0.0F, 1.0F);
        boolean flying = !player.onGround() && (data.flying() || player.getAbilities().flying);
        Vec3 m = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
        float ease = 1.0F - (float) Math.exp(-dt / 4.0F);
        // (they open wide as they come out, then fold behind her unless she flies)
        s.open += ((flying || out && s.grown < 1.0F ? 1.0F : player.onGround() ? 0.22F : 0.8F) - s.open) * ease;
        s.glide += ((float) Mth.clamp((m.horizontalDistance() - 0.35) / 0.5 - Math.max(0.0, m.y) * 3.0, 0.0, 1.0) - s.glide) * ease;
        float pace = Mth.lerp(s.open, 0.07F, Mth.lerp(s.glide, 0.55F, 0.16F));
        s.beat += dt * pace * (EnhancedClientConfig.reducedMotion() ? 0.5F : 1.0F);
        if (s.beat > Mth.TWO_PI * 100.0F) {
            s.beat -= Mth.TWO_PI * 100.0F;
        }
    }

    /** A point of the wing in body pixels (x to her left, y down, z behind), for the wing on {@code side}. */
    private static Vec3 place(int i, int side, float size, float open, float flap, float lag, float sweep) {
        float across = Mth.lerp(open, FOLDED[i][0], OPEN[i][0]) * size;
        float down = Mth.lerp(open, FOLDED[i][1], OPEN[i][1]) * size;
        float up = (flap + lag) * Mth.DEG_TO_RAD * Mth.clamp(across / 10.0F, 0.0F, 1.0F);
        float back = sweep * Mth.DEG_TO_RAD;
        float x = across * Mth.cos(up);
        // (hollow, like a hand: the skin bellies back between the arm and the hip)
        float belly = across * Math.max(0.0F, down) * 0.012F;
        return new Vec3(side * (1.2F + x * Mth.cos(back)), 3.0F + down - across * Mth.sin(up), 2.1F + x * Mth.sin(back) + belly);
    }

    private static void skin(VertexConsumer vc, PoseStack.Pose pose, Vec3[] at, int[] piece, int light, int overlay) {
        Vec3 n = at[piece[1]].subtract(at[piece[0]]).cross(at[piece[2]].subtract(at[piece[0]]));
        n = n.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : n.normalize();
        if (n.z < 0) {
            n = n.scale(-1.0); // (lit as her back is)
        }
        for (int i : piece) {
            Vec3 p = at[i];
            vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(OPEN[i][0] / SPAN, (OPEN[i][1] + ABOVE) / SPAN)
                    .setOverlay(overlay).setLight(light).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        }
    }
}
