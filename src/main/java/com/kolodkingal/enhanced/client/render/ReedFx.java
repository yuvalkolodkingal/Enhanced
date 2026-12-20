package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.ability.SpiderMath;
import com.kolodkingal.enhanced.ability.SwingAssist;
import com.kolodkingal.enhanced.fantastic.ReedAbilities;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mister Fantastic's stretching, drawn as his own body (3.27.2, Yuval: "it goes in blocks", "a bit of an edge where it gets
 * to the head", "the same colours as the skin", "an extended texture so it won't look weird"):
 * <ul>
 *   <li>every stretched limb is one smooth round rubber tube, its rings shared from end to end (no blocks, no gaps), bent
 *   along a smooth curve, lit like his body, and skinned with <b>his own skin</b>: an arm wears the skin's arm (the
 *   shoulder at the start, the hand at the end and the middle rows of the sleeve repeated all along it at the skin's own
 *   scale, so a long arm is a long sleeve, not a smear), with the skin's outer sleeve over it; the neck wears the skin of
 *   his face;</li>
 *   <li>the neck goes into the bottom of his head along the way the head faces, a little inside it, so it is one piece
 *   with the head; it comes out of his collar straight up;</li>
 *   <li>the neck <b>follows the way his head went</b> (a rope round corners): where a wall would cut the straight line it
 *   bends round the corner the head went round, and it straightens again as soon as the way is clear, so it always takes
 *   the shortest way that is free;</li>
 *   <li>his new powers: the stretch swing (his arm to the block he hangs from; on this client, the swing itself), the
 *   stretch grab and the rubber bind (his arm coiled round what he holds);</li>
 *   <li>his ball: a sphere wearing his skin's suit, rolling as he rolls, his head sunk into the top of it.</li>
 * </ul>
 */
public final class ReedFx {
    /** A player's skin is 64 pixels square; one of its pixels is a sixteenth of a block on the body. */
    private static final float PX = 1.0F / 64.0F;
    private static final double PIXEL = 1.0 / 16.0;
    /** The rings round a limb. */
    private static final int SIDES = 12;
    /** How long the neck takes to shoot out to where the head goes (ticks). */
    private static final float EXTEND_TICKS = 5.0F;

    /** The corners each stretched neck goes round, from his body to his head: player id to the corners (world). */
    private static final Map<Integer, List<Vec3>> CORNERS = new HashMap<>();
    /** Where each head was last (world), and when the neck began to shoot out (client time). */
    private static final Map<Integer, Vec3> LAST_HEAD = new HashMap<>();
    private static final Map<Integer, Float> EXTEND_SINCE = new HashMap<>();
    /** Swings: player id to {hold, pivot}. */
    private static final Map<Integer, Vec3[]> SWINGS = new HashMap<>();
    /** Binds: player id to the bound creature's id. */
    private static final Map<Integer, Integer> WRAPS = new HashMap<>();
    /** Grabs: player id to {target id, start time, life}. */
    private static final Map<Integer, long[]> PULLS = new HashMap<>();

    // ---- this client's own swing ----
    private static Vec3 myPivot;
    private static double myRope;
    private static int myAge;
    private static Vec3 myLast;

    private ReedFx() {
    }

    // =================================================================================================================
    // What the server says
    // =================================================================================================================

    static void onPayload(Minecraft mc, FantasticFxPayload p, long now) {
        switch (p.kind()) {
            case FantasticFxPayload.SWING -> {
                boolean mine = mc.player != null && p.entityId() == mc.player.getId();
                if (p.arg() == 1) {
                    SWINGS.put(p.entityId(), new Vec3[]{p.a(), p.b()});
                    if (mine) {
                        beginMySwing(mc.player, p.b());
                    }
                } else {
                    SWINGS.remove(p.entityId());
                    if (mine) {
                        endMySwing(mc.player);
                    }
                }
            }
            case FantasticFxPayload.WRAP -> {
                if (p.arg2() == 1) {
                    WRAPS.put(p.entityId(), p.arg());
                } else {
                    WRAPS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.PULL -> PULLS.put(p.entityId(), new long[]{p.arg(), now, Math.max(4, p.arg2())});
            default -> {
            }
        }
    }

    /** His head is out at {@code at} (first, or moved): the corners of his neck follow. */
    static void headMoved(ClientLevel level, Player reed, Vec3 at, float time) {
        Vec3 last = LAST_HEAD.put(reed.getId(), at);
        List<Vec3> corners = CORNERS.computeIfAbsent(reed.getId(), k -> new ArrayList<>());
        if (last == null) {
            corners.clear();
            EXTEND_SINCE.put(reed.getId(), time);
            return;
        }
        Vec3 base = neckBase(reed, 1.0F);
        // (the head went behind something: the corner it went round is where it was last)
        Vec3 from = corners.isEmpty() ? base : corners.get(corners.size() - 1);
        if (!clear(level, reed, from, at) && clear(level, reed, from, last) && last.distanceToSqr(from) > 0.25) {
            corners.add(last);
        }
        // (and the way grew clear again: the corner is not needed)
        while (!corners.isEmpty()) {
            Vec3 before = corners.size() >= 2 ? corners.get(corners.size() - 2) : base;
            if (clear(level, reed, before, at)) {
                corners.remove(corners.size() - 1);
            } else {
                break;
            }
        }
        if (corners.size() > 12) {
            corners.remove(0);
        }
    }

    static void headBack(int id) {
        CORNERS.remove(id);
        LAST_HEAD.remove(id);
        EXTEND_SINCE.remove(id);
    }

    private static boolean clear(ClientLevel level, Entity reed, Vec3 a, Vec3 b) {
        if (a.distanceToSqr(b) < 1.0E-4) {
            return true;
        }
        return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, reed)).getType() == HitResult.Type.MISS;
    }

    /** Where his head is drawn now: on its way out for the first few ticks, then where it is. */
    static Vec3 shownHead(Player reed, Vec3 at, float time, float partialTick) {
        Float since = EXTEND_SINCE.get(reed.getId());
        if (since == null) {
            return at;
        }
        float k = Mth.clamp((time - since) / EXTEND_TICKS, 0.0F, 1.0F);
        if (k >= 1.0F) {
            return at;
        }
        float ease = 1.0F - (1.0F - k) * (1.0F - k) * (1.0F - k);
        Vec3 base = neckBase(reed, partialTick).add(0, 0.25 * reed.getScale(), 0);
        return base.lerp(at, ease);
    }

    /** Where the neck leaves his body: the top of his torso. */
    static Vec3 neckBase(Player reed, float partialTick) {
        return reed.getPosition(partialTick).add(0, (reed.isCrouching() ? 1.2 : 1.45) * reed.getScale(), 0);
    }

    // =================================================================================================================
    // His own swing, on this client (it moves him, as a boat's driver moves the boat)
    // =================================================================================================================

    private static void beginMySwing(LocalPlayer player, Vec3 pivot) {
        Vec3 centre = player.position().add(0, SwingAssist.CENTRE, 0);
        if (myPivot == null) {
            myAge = 0;
            myLast = player.position();
            if (player.onGround()) {
                Vec3 look = player.getLookAngle();
                player.setDeltaMovement(SwingAssist.hop(player.getDeltaMovement(), player.position(), pivot, look, 0.35, 0.3));
            }
        } else {
            myAge = Math.min(myAge, 2); // (the next hold of a chain: the swing goes on from here)
        }
        myPivot = pivot;
        myRope = Math.max(SwingAssist.MIN_ROPE, centre.distanceTo(pivot));
    }

    private static void endMySwing(LocalPlayer player) {
        if (myPivot == null) {
            return;
        }
        Vec3 actual = myAge <= 1 ? player.getDeltaMovement() : player.position().subtract(myLast);
        Vec3 out = SpiderMath.releaseVelocity(actual, false, ReedAbilities.SWING_MAX_SPEED);
        player.setDeltaMovement(out.x, out.y + 0.12, out.z);
        player.resetFallDistance();
        myPivot = null;
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            myPivot = null;
            return;
        }
        long now = mc.level.getGameTime();
        PULLS.values().removeIf(p -> now - p[1] > p[2] + 2);
        if (myPivot == null) {
            return;
        }
        if (!Powers.get(player).is(Live.REED_SWINGING) && myAge > 10) {
            endMySwing(player);
            return;
        }
        myAge++;
        Vec3 position = player.position();
        Vec3 centre = position.add(0, SwingAssist.CENTRE, 0);
        Vec3 actual = myAge == 1 ? player.getDeltaMovement() : position.subtract(myLast);
        int forward = mc.screen != null ? 0 : (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        int left = mc.screen != null ? 0 : (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 aside = new Vec3(-ahead.z, 0, ahead.x);
        myRope = SwingAssist.reel(mc.level, myPivot, myRope, centre, actual);
        actual = SwingAssist.steer(actual, SwingAssist.heading(player.getLookAngle(), Vec3.ZERO, player.getYRot()), 0.08);
        Vec3 control = SwingAssist.pump(actual, centre, myPivot, forward, ReedAbilities.SWING_MAX_SPEED).add(aside.scale(-left * 0.02));
        SpiderMath.Swing next = SpiderMath.swingStep(centre, actual, myPivot, myRope, control, ReedAbilities.SWING_GRAVITY,
                SwingAssist.DRAG, ReedAbilities.SWING_MAX_SPEED);
        myLast = position;
        player.setDeltaMovement(next.velocity());
        player.resetFallDistance();
    }

    /** Whether this client's own swing is on (the tests'). */
    public static boolean swinging() {
        return myPivot != null;
    }

    // =================================================================================================================
    // Drawing
    // =================================================================================================================

    /** How the skin is laid on a limb: round it (u, pixels), and along it (v: the start, the repeated middle, the end). */
    record Wear(float u0, float u1, float vStart, float vTile0, float vTile1, float vEnd, boolean repeat) {
        /** A stretched right arm (the skin's right arm; {@code dv} 16 for the outer sleeve). */
        static Wear arm(float dv) {
            return new Wear(40, 56, 20 + dv, 23 + dv, 27 + dv, 32 + dv, true);
        }

        /** The neck: the skin of his face under his eyes, all along it. */
        static final Wear NECK = new Wear(9.2F, 14.8F, 13.2F, 13.2F, 13.9F, 13.9F, false);
    }

    /** The arm of a punch: from the shoulder, sagging a little in the middle, to the fist. */
    /** (3.27.7) The last way found for each arm (by key), kept while its ends barely move. */
    private static final Map<String, Vec3[]> ROUTES = new HashMap<>();

    /**
     * (3.27.7, Yuval: the arm finds the best way, like the neck) The way a stretched arm goes from {@code from} to {@code to}:
     * straight (with a little sag) when nothing is in between, otherwise round the blocks in the way, over, under or past
     * their side by the shortest way it finds that is clear (the end itself may touch the block it holds).
     */
    static List<Vec3> route(ClientLevel level, Entity reed, String key, Vec3 from, Vec3 to, double sag) {
        Vec3 shy = to.subtract(to.subtract(from).normalize().scale(Math.min(0.35, from.distanceTo(to) * 0.5)));
        if (clear(level, reed, from, shy)) {
            ROUTES.remove(key);
            return List.of(from, from.lerp(to, 0.5).add(0, -sag, 0), to);
        }
        Vec3[] last = ROUTES.get(key);
        if (last != null && last[0].distanceToSqr(from) < 0.04 && last[1].distanceToSqr(to) < 0.04) {
            return last[2] == null ? List.of(from, to) : List.of(from, last[2], to);
        }
        Vec3 best = detour(level, reed, from, to, shy);
        ROUTES.put(key, new Vec3[]{from, to, best});
        return best == null ? List.of(from, to) : List.of(from, best, to);
    }

    /** (3.28.6) The clear point round the blocks between {@code from} and {@code to} by the shortest way, or null. */
    private static Vec3 detour(ClientLevel level, Entity reed, Vec3 from, Vec3 to, Vec3 shy) {
        Vec3 d = to.subtract(from);
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(d).normalize();
        Vec3[] dirs = {up, side, side.scale(-1), up.add(side).normalize(), up.subtract(side).normalize(), up.scale(-1)};
        Vec3 best = null;
        double bestLength = Double.MAX_VALUE;
        for (double along : new double[]{0.5, 0.3, 0.7}) {
            Vec3 base = from.lerp(to, along);
            for (Vec3 dir : dirs) {
                for (double out = 0.6; out <= 6.0; out += 0.6) {
                    Vec3 c = base.add(dir.scale(out));
                    double length = from.distanceTo(c) + c.distanceTo(to);
                    if (length >= bestLength) {
                        break;
                    }
                    if (clear(level, reed, from, c) && clear(level, reed, c, shy)) {
                        best = c;
                        bestLength = length;
                        break;
                    }
                }
            }
        }
        return best;
    }

    /**
     * (3.28.6, Yuval: never through blocks) {@code points} with a way round every block between two of them (each stretch
     * that is not clear gets the shortest clear point round, again for its halves, a few times at most).
     */
    static List<Vec3> clearWay(ClientLevel level, Entity reed, List<Vec3> points) {
        List<Vec3> out = new ArrayList<>(points);
        for (int pass = 0; pass < 3; pass++) {
            boolean changed = false;
            for (int i = 0; i + 1 < out.size() && out.size() < 24; i++) {
                Vec3 a = out.get(i);
                Vec3 b = out.get(i + 1);
                if (!clear(level, reed, a, b)) {
                    Vec3 c = detour(level, reed, a, b, b);
                    if (c != null) {
                        out.add(i + 1, c);
                        changed = true;
                        i++;
                    }
                }
            }
            if (!changed) {
                break;
            }
        }
        return out;
    }

    /** Whether every stretch of a drawn path is clear of blocks (a smoothed path can cut a corner). */
    private static boolean allClear(ClientLevel level, Entity reed, List<Vec3> path) {
        for (int i = 0; i + 1 < path.size(); i += 2) {
            if (!clear(level, reed, path.get(i), path.get(Math.min(i + 2, path.size() - 1)))) {
                return false;
            }
        }
        return true;
    }

    static void punchArm(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                         AbstractClientPlayer reed, Vec3 shoulder, Vec3 fist, float out, float partialTick) {
        float scale = (float) reed.getScale();
        double length = fist.distanceTo(shoulder);
        arm(level, buffers, pose, camera, reed, route(level, reed, "punch" + reed.getId(), shoulder, fist, 0.25 * out * Math.min(1.0, length / 8.0)),
                0.13F * scale * (1.0F - 0.3F * out), true);
    }

    /** A stretched arm along {@code points} (world), with a fist at its end when {@code fist}. */
    static void arm(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, AbstractClientPlayer reed,
                    List<Vec3> points, float radius, boolean fist) {
        ResourceLocation texture = texture(reed);
        // (3.28.6) round every block on the way, never through one (the end may touch what it holds)
        List<Vec3> way = new ArrayList<>(points);
        Vec3 tip = way.get(way.size() - 1);
        Vec3 last = way.get(way.size() - 2);
        way.set(way.size() - 1, tip.subtract(tip.subtract(last).normalize().scale(Math.min(0.35, tip.distanceTo(last) * 0.5))));
        way = clearWay(level, reed, way);
        way.add(tip);
        List<Vec3> path = smooth(way, 0.25);
        if (!allClear(level, reed, path.subList(0, Math.max(2, path.size() - 2)))) {
            path = smooth(densify(way, 0.5), 0.25);
        }
        if (path.size() < 2) {
            return;
        }
        Vec3 startDir = path.get(1).subtract(path.get(0));
        limb(level, buffers, pose, camera, texture, path, radius, Wear.arm(0), startDir, false);
        limb(level, buffers, pose, camera, texture, path, radius * 1.13F, Wear.arm(16), startDir, true);
        if (fist) {
            Vec3 end = path.get(path.size() - 1);
            Vec3 dir = end.subtract(path.get(path.size() - 2)).normalize();
            fist(level, buffers, pose, camera, texture, end, dir, Math.max(radius * 1.0F, 0.125F * (float) reed.getScale()));
        }
    }

    /** His neck: out of his collar straight up, round the corners his head went round, into the bottom of his head. */
    static void neck(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, AbstractClientPlayer reed,
                     Vec3 head, Vec3 headUp, float partialTick) {
        float scale = (float) reed.getScale();
        Vec3 base = neckBase(reed, partialTick);
        Vec3 into = head.subtract(headUp.scale(0.14 * scale));
        List<Vec3> points = new ArrayList<>();
        points.add(base);
        double rise = Math.min(0.9, base.distanceTo(head) * 0.2);
        points.add(base.add(0, rise, 0));
        for (Vec3 c : CORNERS.getOrDefault(reed.getId(), List.of())) {
            points.add(c);
        }
        // (3.28.6, Yuval: no kink by the head) it comes up to the bottom of his head from the way it was going, not from
        // a hook below it
        Vec3 before = points.get(points.size() - 1);
        Vec3 coming = into.subtract(before);
        Vec3 way = coming.lengthSqr() < 1.0E-4 ? headUp : coming.normalize();
        Vec3 under = into.subtract(way.scale(0.3).add(headUp.scale(0.2)).normalize().scale(0.35 * scale));
        points.add(under);
        points.add(into);
        points = clearWay(level, reed, points);
        List<Vec3> path = smooth(points, 0.2);
        if (!allClear(level, reed, path)) {
            path = smooth(densify(points, 0.5), 0.2);
        }
        if (path.size() < 2) {
            return;
        }
        float[] radii = new float[path.size()];
        float r = 0.13F * scale;
        for (int i = 0; i < radii.length; i++) {
            float u = i / (float) (radii.length - 1);
            // (a little wider where it meets the collar and the head, so it grows out of both)
            radii[i] = r * (1.0F + 0.35F * Math.max(0.0F, 1.0F - u * 12.0F) + 0.25F * Math.max(0.0F, (u - 0.92F) * 12.5F));
        }
        limb(level, buffers, pose, camera, texture(reed), path, radii, Wear.NECK, new Vec3(0, 1, 0), false);
    }

    /** His arm to the block he swings from. */
    static void swings(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, float partialTick) {
        for (Map.Entry<Integer, Vec3[]> s : SWINGS.entrySet()) {
            if (level.getEntity(s.getKey()) instanceof AbstractClientPlayer reed) {
                Vec3 shoulder = shoulder(reed, partialTick);
                Vec3 hold = s.getValue()[0];
                arm(level, buffers, pose, camera, reed, route(level, reed, "swing" + reed.getId(), shoulder, hold, 0.0), 0.11F * (float) reed.getScale(), true);
            }
        }
        long now = level.getGameTime();
        float t = now + partialTick;
        for (Map.Entry<Integer, long[]> p : PULLS.entrySet()) {
            if (level.getEntity(p.getKey()) instanceof AbstractClientPlayer reed && level.getEntity((int) p.getValue()[0]) instanceof Entity target) {
                float k = Mth.clamp((t - p.getValue()[1]) / 3.0F, 0.0F, 1.0F);
                Vec3 shoulder = shoulder(reed, partialTick);
                Vec3 at = target.getPosition(partialTick).add(0, target.getBbHeight() * 0.55, 0);
                Vec3 fist = shoulder.lerp(at, k);
                arm(level, buffers, pose, camera, reed, route(level, reed, "pull" + reed.getId(), shoulder, fist, 0.15),
                        0.12F * (float) reed.getScale(), true);
            }
        }
        for (Map.Entry<Integer, Integer> w : WRAPS.entrySet()) {
            if (level.getEntity(w.getKey()) instanceof AbstractClientPlayer reed && level.getEntity(w.getValue()) instanceof Entity target) {
                wrapCoil(level, buffers, pose, camera, reed, target, partialTick, t);
            }
        }
    }

    /** The rubber bind: his arm out to what he holds and coiled round it, foot to shoulders, squeezing. */
    private static void wrapCoil(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                                 AbstractClientPlayer reed, Entity target, float partialTick, float t) {
        Vec3 shoulder = shoulder(reed, partialTick);
        Vec3 foot = target.getPosition(partialTick);
        double radius = target.getBbWidth() * 0.62 + 0.12 + 0.03 * Mth.sin(t * 0.5F);
        double height = target.getBbHeight();
        List<Vec3> points = new ArrayList<>();
        points.add(shoulder);
        Vec3 flat = new Vec3(shoulder.x - foot.x, 0, shoulder.z - foot.z);
        double start = Math.atan2(flat.z, flat.x);
        points.add(foot.add(Math.cos(start) * radius * 2.0, height * 0.85, Math.sin(start) * radius * 2.0));
        double turns = 3.5;
        int steps = 28;
        for (int i = 0; i <= steps; i++) {
            double u = i / (double) steps;
            double a = start + u * turns * Math.PI * 2;
            points.add(foot.add(Math.cos(a) * radius, height * (0.85 - 0.75 * u), Math.sin(a) * radius));
        }
        arm(level, buffers, pose, camera, reed, points, 0.1F * (float) reed.getScale(), false);
    }

    /** His right shoulder, as the body turns. */
    static Vec3 shoulder(AbstractClientPlayer player, float partialTick) {
        Vec3 tracked = HandTracker.shoulder(player, HumanoidArm.RIGHT, partialTick);
        if (tracked != null) {
            return tracked.add(0, -0.12 * player.getScale(), 0);
        }
        float yaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 base = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.75, 0);
        double scale = player.getScale();
        return base.add(-Mth.cos(yaw) * 0.35 * scale, 0, -Mth.sin(yaw) * 0.35 * scale);
    }

    static ResourceLocation texture(AbstractClientPlayer player) {
        PlayerSkin skin = com.kolodkingal.enhanced.client.SuitSkins.skinFor(player, player.getSkin());
        return skin.texture();
    }

    // ---- the ball ----

    /**
     * His ball (3.27.2, Yuval: "the ball looks very bad"): a round, lit sphere wearing his skin's suit (the four sides of
     * his torso round it, the chest in front, so his suit and its 4 roll round as he rolls), a little puffed between the
     * seams, his head sunk into its top (drawn by {@link FantasticFx#skinHead}).
     */
    /** (3.28.6) The ball's own skin (tools/fantastic/gen_reed_ball.py): blue, wrapped in his limbs, the 4, his hands. */
    private static final ResourceLocation BALL = com.kolodkingal.enhanced.Enhanced.id("textures/entity/reed/ball.png");
    /** Where his face lies flat in the ball (its own frame: front +z), as in the sheet: longitude -8, latitude -34. */
    private static final float FACE_LON = -8.0F * Mth.DEG_TO_RAD;
    private static final float FACE_LAT = -34.0F * Mth.DEG_TO_RAD;

    static void ball(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, AbstractClientPlayer reed,
                     Vec3 centre, float radius, float angle, Vec3 axis, float t) {
        RenderType type = RenderType.entityCutoutNoCull(BALL);
        VertexConsumer vc = buffers.getBuffer(type);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(centre.add(0, radius * 0.5, 0)));
        Vec3 c = centre.subtract(camera);
        Vec3 ax = axis.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : axis.normalize();
        float breathe = 1.0F + 0.025F * Mth.sin(t * 0.25F);
        float rr = radius * breathe;
        int rings = 20;
        int segs = 32;
        for (int i = 0; i < rings; i++) {
            float la0 = Mth.PI * i / rings - Mth.HALF_PI;
            float la1 = Mth.PI * (i + 1) / rings - Mth.HALF_PI;
            for (int j = 0; j < segs; j++) {
                float lo0 = Mth.TWO_PI * j / segs;
                float lo1 = Mth.TWO_PI * (j + 1) / segs;
                ballVertex(pose, vc, c, rr, la0, lo0, angle, ax, light);
                ballVertex(pose, vc, c, rr, la1, lo0, angle, ax, light);
                ballVertex(pose, vc, c, rr, la1, lo1, angle, ax, light);
                ballVertex(pose, vc, c, rr, la0, lo1, angle, ax, light);
            }
        }
        buffers.endBatch(type);
        // his face, flat in the opening low on its front (his own skin's face, and its hat layer over it)
        float cl = Mth.cos(FACE_LAT);
        Vec3 n = new Vec3(cl * Mth.sin(FACE_LON), Mth.sin(FACE_LAT), cl * Mth.cos(FACE_LON));
        Vec3 east = new Vec3(Mth.cos(FACE_LON), 0, -Mth.sin(FACE_LON));
        Vec3 north = n.cross(east).scale(-1).normalize();
        n = rotate(n, ax, angle);
        east = rotate(east, ax, angle);
        north = rotate(north, ax, angle);
        double half = rr * 0.24;
        ResourceLocation skin = texture(reed);
        for (int layer = 0; layer < 2; layer++) {
            RenderType ft = layer == 0 ? RenderType.entityCutoutNoCull(skin) : RenderType.entityTranslucent(skin);
            VertexConsumer fv = buffers.getBuffer(ft);
            Vec3 m = c.add(n.scale(rr * (1.004 + layer * 0.008)));
            // (the face's left is the ball's east seen from outside: u runs from its left to its right)
            quad(pose, fv, m, east.scale(-half), north.scale(half), n, new float[]{8 + layer * 32, 8, 8, 8}, light);
            buffers.endBatch(ft);
        }
    }

    private static void ballVertex(Matrix4f pose, VertexConsumer vc, Vec3 c, float radius, float lat, float lon,
                                   float angle, Vec3 axis, int light) {
        float cl = Mth.cos(lat);
        // (the ball's own frame: its front faces +z; it is then turned about the axis of its roll)
        Vec3 n = new Vec3(cl * Mth.sin(lon), Mth.sin(lat), cl * Mth.cos(lon));
        n = rotate(n, axis, angle);
        float u = lon / Mth.TWO_PI;
        float v = (Mth.HALF_PI - lat) / Mth.PI;
        Vec3 p = c.add(n.scale(radius));
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal((float) n.x, (float) n.y, (float) n.z);
    }

    /** {@code v} turned by {@code angle} about the unit {@code axis}. */
    private static Vec3 rotate(Vec3 v, Vec3 axis, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1 - cos)));
    }

    // ---- the limb itself ----

    /** A smooth curve through {@code points} (Catmull-Rom), at about {@code step} blocks between its points. */
    /** Points every {@code step} along the straight stretches between {@code points} (smoothing them then keeps to them). */
    static List<Vec3> densify(List<Vec3> points, double step) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / step));
            for (int k = 0; k < n; k++) {
                out.add(a.lerp(b, k / (double) n));
            }
        }
        out.add(points.get(points.size() - 1));
        return out;
    }

    static List<Vec3> smooth(List<Vec3> points, double step) {
        List<Vec3> out = new ArrayList<>();
        if (points.size() < 2) {
            return out;
        }
        out.add(points.get(0));
        for (int i = 0; i < points.size() - 1; i++) {
            Vec3 p0 = i == 0 ? points.get(0).scale(2).subtract(points.get(1)) : points.get(i - 1);
            Vec3 p1 = points.get(i);
            Vec3 p2 = points.get(i + 1);
            Vec3 p3 = i + 2 < points.size() ? points.get(i + 2) : p2.scale(2).subtract(p1);
            int n = Math.max(1, Math.min(200, (int) Math.ceil(p1.distanceTo(p2) / step)));
            for (int k = 1; k <= n; k++) {
                double s = k / (double) n;
                double s2 = s * s;
                double s3 = s2 * s;
                Vec3 q = p1.scale(2)
                        .add(p2.subtract(p0).scale(s))
                        .add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(s2))
                        .add(p1.scale(3).subtract(p0).subtract(p2.scale(3)).add(p3).scale(s3))
                        .scale(0.5);
                out.add(q);
            }
        }
        return out;
    }

    private static void limb(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, ResourceLocation texture,
                             List<Vec3> path, float radius, Wear wear, Vec3 startDir, boolean outer) {
        float[] radii = new float[path.size()];
        java.util.Arrays.fill(radii, radius);
        limb(level, buffers, pose, camera, texture, path, radii, wear, startDir, outer);
    }

    /**
     * One smooth tube along {@code path} (world), {@code radii} thick, wearing the skin as {@code wear} says. Its rings are
     * carried along the curve without twisting (each turned from the last by the bend only), and each ring is shared by
     * the two pieces on its sides: one surface from end to end.
     */
    private static void limb(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, ResourceLocation texture,
                             List<Vec3> path, float[] radii, Wear wear, Vec3 startDir, boolean outer) {
        int n = path.size();
        RenderType type = outer ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
        VertexConsumer vc = buffers.getBuffer(type);
        // the frames along the curve
        Vec3[] tangent = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 d = path.get(Math.min(n - 1, i + 1)).subtract(path.get(Math.max(0, i - 1)));
            tangent[i] = d.lengthSqr() < 1.0E-10 ? (i > 0 ? tangent[i - 1] : new Vec3(0, 1, 0)) : d.normalize();
        }
        Vec3[] normal = new Vec3[n];
        Vec3 seed = Math.abs(tangent[0].y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
        normal[0] = seed.subtract(tangent[0].scale(seed.dot(tangent[0]))).normalize();
        for (int i = 1; i < n; i++) {
            Vec3 m = normal[i - 1].subtract(tangent[i].scale(normal[i - 1].dot(tangent[i])));
            normal[i] = m.lengthSqr() < 1.0E-8 ? normal[i - 1] : m.normalize();
        }
        // how far along each point is, and the skin's rows there
        double[] along = new double[n];
        for (int i = 1; i < n; i++) {
            along[i] = along[i - 1] + path.get(i).distanceTo(path.get(i - 1));
        }
        double total = along[n - 1];
        double startLength = (wear.vTile0() - wear.vStart()) * PIXEL;
        double endLength = (wear.vEnd() - wear.vTile1()) * PIXEL;
        double tile = (wear.vTile1() - wear.vTile0()) * PIXEL;
        int[] light = new int[n];
        for (int i = 0; i < n; i++) {
            light[i] = LevelRenderer.getLightColor(level, BlockPos.containing(path.get(i)));
        }
        for (int i = 0; i < n - 1; i++) {
            float[] v = rows(wear, along[i], along[i + 1], total, startLength, endLength, tile);
            Vec3 a = path.get(i).subtract(camera);
            Vec3 b = path.get(i + 1).subtract(camera);
            Vec3 binA = tangent[i].cross(normal[i]);
            Vec3 binB = tangent[i + 1].cross(normal[i + 1]);
            for (int s = 0; s < SIDES; s++) {
                double a0 = Math.PI * 2 * s / SIDES;
                double a1 = Math.PI * 2 * (s + 1) / SIDES;
                float u0 = round(wear, s / (float) SIDES);
                float u1 = round(wear, (s + 1) / (float) SIDES);
                Vec3 nA0 = normal[i].scale(Math.cos(a0)).add(binA.scale(Math.sin(a0)));
                Vec3 nA1 = normal[i].scale(Math.cos(a1)).add(binA.scale(Math.sin(a1)));
                Vec3 nB0 = normal[i + 1].scale(Math.cos(a0)).add(binB.scale(Math.sin(a0)));
                Vec3 nB1 = normal[i + 1].scale(Math.cos(a1)).add(binB.scale(Math.sin(a1)));
                vertex(pose, vc, a.add(nA0.scale(radii[i])), u0, v[0], nA0, light[i]);
                vertex(pose, vc, b.add(nB0.scale(radii[i + 1])), u0, v[1], nB0, light[i + 1]);
                vertex(pose, vc, b.add(nB1.scale(radii[i + 1])), u1, v[1], nB1, light[i + 1]);
                vertex(pose, vc, a.add(nA1.scale(radii[i])), u1, v[0], nA1, light[i]);
            }
        }
        buffers.endBatch(type);
    }

    /** Round the limb: the skin's columns, there and back again round the tube when they do not wrap (no seam). */
    private static float round(Wear wear, float k) {
        if (wear.repeat()) {
            return (wear.u0() + (wear.u1() - wear.u0()) * k) * PX;
        }
        float tri = 1.0F - Math.abs(1.0F - 2.0F * k);
        return (wear.u0() + (wear.u1() - wear.u0()) * tri) * PX;
    }

    /**
     * The skin's rows for the piece from {@code s0} to {@code s1} blocks along: the start's rows over the first stretch, the
     * end's over the last, and in between the middle rows again and again at the skin's own scale (a piece that crosses
     * from one repeat to the next is cut short at it: the pieces are a quarter of a block, the repeat is too).
     */
    private static float[] rows(Wear wear, double s0, double s1, double total, double startLength, double endLength, double tile) {
        if (!wear.repeat() || tile <= 0) {
            float k0 = (float) (total <= 0 ? 0 : s0 / total);
            float k1 = (float) (total <= 0 ? 1 : s1 / total);
            return new float[]{(wear.vStart() + (wear.vEnd() - wear.vStart()) * k0) * PX, (wear.vStart() + (wear.vEnd() - wear.vStart()) * k1) * PX};
        }
        double mid = (s0 + s1) / 2;
        if (mid < startLength) {
            return new float[]{(float) (wear.vStart() + s0 / PIXEL) * PX, (float) Math.min(wear.vTile0(), wear.vStart() + s1 / PIXEL) * PX};
        }
        if (mid > total - endLength) {
            double e0 = s0 - (total - endLength);
            double e1 = s1 - (total - endLength);
            return new float[]{(float) Math.max(wear.vTile1(), wear.vTile1() + e0 / PIXEL) * PX, (float) Math.min(wear.vEnd(), wear.vTile1() + e1 / PIXEL) * PX};
        }
        double r0 = (s0 - startLength) / tile;
        double frac0 = r0 - Math.floor(r0);
        double frac1 = frac0 + (s1 - s0) / tile;
        if (frac1 > 1.0) {
            frac1 = 1.0;
        }
        float span = wear.vTile1() - wear.vTile0();
        return new float[]{(float) (wear.vTile0() + span * frac0) * PX, (float) (wear.vTile0() + span * frac1) * PX};
    }

    /** The fist at the end of a stretched arm: a block of the skin's hand, turned along the arm. */
    /**
     * (3.28.6, Yuval: "like an actual Minecraft hand") The hand at the end of a stretched arm: the end of a Minecraft arm, a
     * square block 4 pixels across and 6 long, its sides the last 6 rows of the arm's own skin (the sleeve's layer over
     * it), its tip the bottom of the arm.
     */
    private static void fist(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, ResourceLocation texture,
                             Vec3 end, Vec3 dir, float half) {
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(end));
        Vec3 f = dir.normalize();
        Vec3 r = f.cross(Math.abs(f.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 u = r.cross(f).normalize();
        double w = half;              // half of its 4 pixels across (as wide as the arm)
        double l = half * 1.5;        // half of its 6 pixels long
        Vec3 c = end.subtract(f.scale(l * 0.6)).subtract(camera);
        for (int layer = 0; layer < 2; layer++) {
            RenderType type = layer == 0 ? RenderType.entityCutoutNoCull(texture) : RenderType.entityTranslucent(texture);
            VertexConsumer vc = buffers.getBuffer(type);
            double k = layer == 0 ? 1.0 : 1.12;
            int dv = layer * 16;
            Vec3 F = f.scale(l * k);
            Vec3 R = r.scale(w * k);
            Vec3 U = u.scale(w * k);
            // the tip (the arm's bottom face) and the end toward the arm (its top face)
            quad(pose, vc, c.add(F), R, U, f, new float[]{48, 16 + dv, 4, 4}, light);
            quad(pose, vc, c.subtract(F), R.scale(-1), U, f.scale(-1), new float[]{44, 16 + dv, 4, 4}, light);
            // the four sides, their rows running along the arm (the shoulder's way up the texture)
            quad(pose, vc, c.add(U), R, F.scale(-1), u, new float[]{44, 26 + dv, 4, 6}, light);
            quad(pose, vc, c.add(R), U.scale(-1), F.scale(-1), r, new float[]{40, 26 + dv, 4, 6}, light);
            quad(pose, vc, c.subtract(U), R.scale(-1), F.scale(-1), u.scale(-1), new float[]{52, 26 + dv, 4, 6}, light);
            quad(pose, vc, c.subtract(R), U, F.scale(-1), r.scale(-1), new float[]{48, 26 + dv, 4, 6}, light);
            buffers.endBatch(type);
        }
    }

    private static void box(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 f, Vec3 r, Vec3 u, int light, float[][] uv) {
        quad(pose, vc, c.add(f), r, u, f.normalize(), uv[0], light);
        quad(pose, vc, c.subtract(f), r.scale(-1), u, f.normalize().scale(-1), uv[1], light);
        quad(pose, vc, c.add(r), f.scale(-1), u, r.normalize(), uv[2], light);
        quad(pose, vc, c.subtract(r), f, u, r.normalize().scale(-1), uv[3], light);
        quad(pose, vc, c.add(u), r, f.scale(-1), u.normalize(), uv[4], light);
        quad(pose, vc, c.subtract(u), r, f, u.normalize().scale(-1), uv[5], light);
    }

    private static void quad(Matrix4f pose, VertexConsumer vc, Vec3 m, Vec3 left, Vec3 top, Vec3 n, float[] uv, int light) {
        float a0 = uv[0] * PX;
        float a1 = (uv[0] + uv[2]) * PX;
        float b0 = uv[1] * PX;
        float b1 = (uv[1] + uv[3]) * PX;
        vertex(pose, vc, m.add(left).add(top), a0, b0, n, light);
        vertex(pose, vc, m.add(left).subtract(top), a0, b1, n, light);
        vertex(pose, vc, m.subtract(left).subtract(top), a1, b1, n, light);
        vertex(pose, vc, m.subtract(left).add(top), a1, b0, n, light);
    }

    private static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, float u, float v, Vec3 n, int light) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal((float) n.x, (float) n.y, (float) n.z);
    }

    static boolean any() {
        return !SWINGS.isEmpty() || !WRAPS.isEmpty() || !PULLS.isEmpty();
    }

    /** Whether this player's right arm is out (a swing, a grab, a bind): the arm on his shoulder is not drawn meanwhile. */
    static boolean armOut(Player player) {
        return SWINGS.containsKey(player.getId()) || WRAPS.containsKey(player.getId()) || PULLS.containsKey(player.getId());
    }

    static void clear() {
        ROUTES.clear();
        CORNERS.clear();
        LAST_HEAD.clear();
        EXTEND_SINCE.clear();
        SWINGS.clear();
        WRAPS.clear();
        PULLS.clear();
        myPivot = null;
    }
}
