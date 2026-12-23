package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Ethereal Orb in flight (3.34.6: the Book of Ethereal Witchcraft, and a custom hero's Magic "orb"), drawn as the orbs of
 * Doctor Doom's witches are ({@link DoomFx}): a glowing ball with a bright rim, a tapering trail and crackling lightning, in
 * the caster's own colour, and all light: without the black heart and the smoke of Doom's dark magic. Only the picture: the
 * server flies the orb and says where it is ({@code AgathaFxPayload.ORB}).
 */
public final class WitchOrbs {
    private static final int TRAIL = 9;
    /** An orb the server has not spoken of for this long is gone (it flew out of hearing). */
    private static final int SILENT_TICKS = 40;
    private static final float FLYING_RADIUS = 0.36F;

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
        if (FLYING.isEmpty()) {
            return;
        }
        float t = level.getGameTime() + partialTick;
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (Map.Entry<Integer, Flying> entry : FLYING.entrySet()) {
            flying(entry.getKey(), entry.getValue(), pose, vc, camera, partialTick, t);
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

    private static float pulse(float t, int seed) {
        return 0.85F + 0.15F * Mth.sin(t * 1.7F + seed);
    }
}
