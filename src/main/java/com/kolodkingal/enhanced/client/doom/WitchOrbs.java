package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.client.render.HandTracker;
import com.kolodkingal.enhanced.client.render.PowerAuraLayer;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The orbs of the other witches (3.34.6), drawn as the orbs of Doctor Doom's witches are ({@link DoomFx}): a glowing ball
 * with a bright rim, a tapering trail and crackling lightning, each in its witch's own colour, and all light: without the
 * black heart and the smoke of Doom's dark magic. Only the picture: what the spells do is the server's.
 * <ul>
 * <li>the orbs in both hands of the Scarlet Witch in flight;</li>
 * <li>the ball in the casting hand of the Scarlet Witch, Billy and Agatha (and of whoever reads the Darkhold's beam) while
 * their beam pours out of it;</li>
 * <li>the Ethereal Orb (the Book of Ethereal Witchcraft, and a custom hero's Magic "orb"), where the server says it is.</li>
 * </ul>
 */
public final class WitchOrbs {
    private static final double DRAW_DISTANCE = 160.0;
    private static final int TRAIL = 9;
    /** An orb the server has not spoken of for this long is gone (it flew out of hearing). */
    private static final int SILENT_TICKS = 40;
    private static final float FLYING_RADIUS = 0.36F;
    private static final float HAND_RADIUS = 0.19F;

    private static final class Flying {
        Vec3 before;
        Vec3 now;
        Vec3 told;
        int tint;
        int core;
        int silent;
        final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    }

    private static final Map<Integer, Flying> FLYING = new HashMap<>();

    private WitchOrbs() {
    }

    /** The server says orb {@code id} is at {@code at}. */
    public static void at(int id, Vec3 at, int tint, int core) {
        Flying orb = FLYING.get(id);
        if (orb == null) {
            orb = new Flying();
            orb.before = at;
            orb.now = at;
            FLYING.put(id, orb);
        }
        orb.told = at;
        orb.tint = tint;
        orb.core = core;
        orb.silent = 0;
    }

    /** Orb {@code id} struck something or faded. */
    public static void end(int id) {
        FLYING.remove(id);
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            clear();
            return;
        }
        FLYING.values().removeIf(orb -> ++orb.silent > SILENT_TICKS);
        for (Flying orb : FLYING.values()) {
            orb.trail.addFirst(orb.now);
            while (orb.trail.size() > TRAIL) {
                orb.trail.removeLast();
            }
            orb.before = orb.now;
            orb.now = orb.told;
        }
    }

    public static void clear() {
        FLYING.clear();
    }

    /** Draws them all (from WorldEffectsRenderer; it ends its own batch). */
    public static void render(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick) {
        float t = level.getGameTime() + partialTick;
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (Map.Entry<Integer, Flying> entry : FLYING.entrySet()) {
            flying(entry.getKey(), entry.getValue(), pose, vc, camera, partialTick, t);
        }
        for (AbstractClientPlayer player : level.players()) {
            if (!player.isInvisible() && player.position().distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                hands(player, pose, vc, camera, partialTick, t);
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    private static void flying(int id, Flying orb, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        Vec3 at = orb.before.lerp(orb.now, partialTick);
        Vec3 c = at.subtract(camera);
        List<Vec3> points = new ArrayList<>(orb.trail);
        points.add(0, at);
        DoomFx.trail(pose, vc, points, camera, FLYING_RADIUS * 1.55F, orb.tint, orb.core);
        DoomFx.orb(pose, vc, c, FLYING_RADIUS, 0.2F, pulse(t, id), orb.tint, orb.core, 1.0F);
        DoomFx.arcs(pose, vc, c, FLYING_RADIUS, 4, 0.45F, 0.45F, 0.035F, orb.tint, orb.core, 1.0F, id * 7919L + (long) (t / 2.0F));
    }

    private static void hands(AbstractClientPlayer player, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        PowerData data = Powers.get(player);
        float shown = data.power() == Power.SCARLET_WITCH ? PowerAuraLayer.handOrbs(player) : 0.0F;
        if (shown <= 0.0F) {
            return;
        }
        boolean casting = data.has(HeroAbility.WANDA_CHAOS_BEAM) && data.beamActive();
        for (HumanoidArm arm : HumanoidArm.values()) {
            // (null in first person: her own body is not drawn, nor the orbs in its hands; the casting hand has its own ball)
            Vec3 hand = casting && arm == player.getMainArm() ? null : HandTracker.hand(player, arm, partialTick);
            if (hand != null) {
                int seed = player.getId() + (arm == HumanoidArm.RIGHT ? 0 : 17);
                float r = HAND_RADIUS * shown;
                Vec3 c = hand.subtract(camera);
                float alpha = Math.min(1.0F, shown);
                DoomFx.orb(pose, vc, c, r, 0.18F, pulse(t, seed), Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow, alpha);
                DoomFx.arcs(pose, vc, c, r, 3, 0.15F, 0.25F, 0.02F, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow, alpha,
                        seed * 7919L + (long) (t / 2.0F));
            }
        }
    }

    /** The crackling ball in the hand a witch's beam pours out of ({@code hand}: camera-relative), in the beam's own colours. */
    public static void casting(Matrix4f pose, VertexConsumer vc, Vec3 hand, int tint, int core, int id, float t) {
        float near = (float) (hand.length() / 2.5);
        if (near < 0.5F) {
            // her own hand in first person: a small ball with short lightning, so it never hides what she aims at
            float r = HAND_RADIUS * near;
            DoomFx.orb(pose, vc, hand, r, 0.18F, pulse(t, id), tint, core, 1.0F);
            DoomFx.arcs(pose, vc, hand, r, 4, near * 0.2F, near * 0.35F, near * 0.025F, tint, core, 1.0F, id * 7919L + (long) (t / 2.0F));
            return;
        }
        DoomFx.crackle(pose, vc, hand, tint, core, id, t, Math.min(1.0F, near));
    }

    private static float pulse(float t, int seed) {
        return 0.85F + 0.15F * Mth.sin(t * 1.7F + seed);
    }
}
