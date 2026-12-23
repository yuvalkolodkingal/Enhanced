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
    /** (3.30) Half the width of a stretched arm: two pixels, as the arm on his body (a square arm, four pixels across). */
    static final float ARM = 0.125F;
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

    /** (3.30) Who winds up a punch (R held), since when (client time). */
    private static final Map<Integer, Long> WINDS = new HashMap<>();
    /** (3.30) Who glides spread out (the server's word, for the others; this client's own from {@link #myGlide}). */
    private static final java.util.Set<Integer> GLIDERS = new java.util.HashSet<>();
    /** (3.30) Squash and stretch: player id to {when (client time, ticks), how much (+ squashed, - stretched)}. */
    private static final Map<Integer, float[]> SQUASH = new HashMap<>();
    /** (3.30) Each one's last place and whether he stood (to see a landing or a jump), by player id. */
    private static final Map<Integer, double[]> LAST_MOVE = new HashMap<>();
    /** (3.30) Who reaches far with his arm this tick (mining, building, striking further than an arm), to where. */
    private static final Map<Integer, Vec3> REACHING = new HashMap<>();

    // ---- this client's own rubber body (3.30) ----
    /** (3.34.3) Each ball's last landing: {when, how hard}. */
    private static final Map<Integer, float[]> BALL_SQUASH = new HashMap<>();
    private static boolean myGlide;
    private static double myFallSpeed;
    /** (3.30.1) The highest he has been since he left the ground. */
    private static double myPeakY;
    private static boolean myStood = true;
    /** (3.30) The tick of his last bounce (one bounce a landing, however often the body is moved in a tick). */
    private static int myBounceTick = -1;
    private static Vec3 myRoll = Vec3.ZERO;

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
                        myGrapple = null;
                        beginMySwing(mc.player, p.b());
                    }
                } else if (p.arg() == 2) {
                    // (3.34.3) a tap of B: the arm pulls him in to its hold
                    SWINGS.put(p.entityId(), new Vec3[]{p.a(), p.a()});
                    if (mine) {
                        myPivot = null;
                        myGrapple = p.a();
                        myGrappleAge = 0;
                    }
                } else {
                    SWINGS.remove(p.entityId());
                    if (mine) {
                        if (myGrapple != null) {
                            endMyGrapple(mc.player);
                        } else {
                            endMySwing(mc.player);
                        }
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
            case FantasticFxPayload.WIND -> {
                if (p.arg() == 1) {
                    WINDS.put(p.entityId(), now);
                } else {
                    WINDS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.IMPACT -> {
                float strength = p.arg() / 100.0F;
                Vec3 at = p.a();
                for (int i = 0; i < 6 + (int) (14 * strength); i++) {
                    double a = mc.level.random.nextDouble() * Math.PI * 2;
                    double sp = 0.15 + 0.35 * strength * mc.level.random.nextDouble();
                    mc.level.addParticle(i % 3 == 0 ? net.minecraft.core.particles.ParticleTypes.CLOUD
                            : net.minecraft.core.particles.ParticleTypes.CRIT, at.x, at.y, at.z, Math.cos(a) * sp, 0.1 + sp * 0.3, Math.sin(a) * sp);
                }
                if (mc.player != null && p.entityId() == mc.player.getId()) {
                    // the blow lands: his own camera feels it (a wound-up punch more)
                    com.kolodkingal.enhanced.client.hulk.HulkEffects.nudge((p.arg2() == 1 ? 1.2F : 0.6F) + 1.8F * strength);
                }
            }
            case FantasticFxPayload.BOUNCE -> {
                if (p.arg() == -1) {
                    GLIDERS.add(p.entityId());
                } else if (p.arg() == -2) {
                    GLIDERS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.FLING -> {
                Vec3 at = p.a();
                for (int i = 0; i < 10; i++) {
                    mc.level.addParticle(com.kolodkingal.enhanced.fantastic.ReedAbilities.RUBBER, at.x, at.y + 0.5, at.z,
                            p.b().x * 0.3 + (mc.level.random.nextDouble() - 0.5) * 0.2, 0.2, p.b().z * 0.3 + (mc.level.random.nextDouble() - 0.5) * 0.2);
                }
                if (mc.level.getEntity(p.entityId()) instanceof AbstractClientPlayer) {
                    PULLS.put(p.entityId(), new long[]{p.arg(), now, 5});
                }
            }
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
        } else {
            myAge = Math.min(myAge, 2); // (the next hold of a chain: the swing goes on from here)
        }
        if (player.onGround()) {
            // (3.34.3) off the ground at every hold taken there, the first and the next of a chain
            Vec3 look = player.getLookAngle();
            player.setDeltaMovement(SwingAssist.hop(player.getDeltaMovement(), player.position(), pivot, look, 0.35, 0.3));
        }
        myPivot = pivot;
        myRope = Math.max(SwingAssist.MIN_ROPE, centre.distanceTo(pivot));
    }

    /** (3.34.3) Where his arm pulls him to (a tap of B), or null; how long it has pulled. */
    private static Vec3 myGrapple;
    private static int myGrappleAge;

    /** One tick of being pulled in: faster and faster straight to the hold, a little lift so he clears its edge. */
    private static void grappleTick(LocalPlayer player) {
        myGrappleAge++;
        Vec3 centre = player.position().add(0, SwingAssist.CENTRE, 0);
        Vec3 to = myGrapple.subtract(centre);
        double distance = to.length();
        if (distance < 1.4 || myGrappleAge > ReedAbilities.GRAPPLE_MAX_TICKS + 5) {
            endMyGrapple(player);
            return;
        }
        double speed = Math.min(1.5, 0.45 + myGrappleAge * 0.12);
        speed = Math.min(speed, distance * 0.6 + 0.2);
        Vec3 v = to.normalize().scale(speed);
        player.setDeltaMovement(v.x, v.y + 0.04, v.z);
        player.resetFallDistance();
    }

    /** There: he lets go with a small hop up over the edge (keeping a little of his way). */
    private static void endMyGrapple(LocalPlayer player) {
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * 0.35, Math.max(v.y * 0.3, 0.45), v.z * 0.35);
        player.resetFallDistance();
        myGrapple = null;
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
        bodies(mc, now);
        myBody(mc, player);
        if (myGrapple != null) {
            grappleTick(player);
            return;
        }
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

    // =================================================================================================================
    // 3.30 (Yuval: as interactive and good as possible, the feeling): his rubber body
    // =================================================================================================================

    /** How far out the punching fist is (0 at his shoulder, 1 at the target, a little over at the overshoot). */
    public static float punchOut(float age, int life, int travel) {
        float outTicks = Math.max(1.5F, travel + 1.0F);
        if (age < outTicks) {
            float k = age / outTicks;
            // ease out with a small overshoot (the rubber flies past and pulls back)
            float c = 1.7F;
            float x = k - 1.0F;
            return 1.0F + (c + 1.0F) * x * x * x + c * x * x;
        }
        float hold = outTicks + 1.0F;
        if (age < hold) {
            return 1.0F;
        }
        float back = Math.max(1.0F, life - hold);
        float k = Mth.clamp((age - hold) / back, 0.0F, 1.0F);
        // back with a rubbery wobble that settles at his shoulder
        return (1.0F - k) * (1.0F - k) * (1.0F + 0.25F * Mth.sin(k * 9.0F));
    }

    /** Everyone's squash and stretch: a landing squashes a rubber man flat, a jump stretches him tall. */
    private static void bodies(Minecraft mc, long now) {
        REACHING.clear();
        LAST_MOVE.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof Player));
        SQUASH.values().removeIf(q -> now - q[0] > 30);
        BALL_SQUASH.values().removeIf(q -> now - q[0] > 30);
        for (Player p : mc.level.players()) {
            if (!(p instanceof AbstractClientPlayer reed) || Powers.get(reed).power() != com.kolodkingal.enhanced.power.Power.MISTER_FANTASTIC
                    || reed.position().distanceToSqr(mc.player.position()) > 96 * 96) {
                continue;
            }
            double[] last = LAST_MOVE.get(reed.getId());
            double vy = last == null ? 0.0 : reed.getY() - last[1];
            boolean stood = reed.onGround();
            // (3.30.1, Yuval: "sometimes they look flattened") squashed only landing from a real fall (3 blocks and more, from
            // the highest point since he left the ground), stretched only by a bounce (not a plain jump); a step down, stairs or a
            // flickering ground under another player's feet no longer flattens him
            double peak = last == null ? reed.getY() : (stood || last[4] == 1 ? reed.getY() : Math.max(last[5], reed.getY()));
            if (last != null && !Powers.get(reed).is(Live.REED_BALL) && !reed.isPassenger() && !reed.getAbilities().flying) {
                double fell = last[3];
                double drop = last[5] - reed.getY();
                if (stood && last[4] == 0 && fell < -0.45 && drop >= 3.0) {
                    SQUASH.put(reed.getId(), new float[]{now, (float) Mth.clamp(drop * 0.05, 0.15, 0.4)});
                } else if (!stood && last[4] == 1 && vy > 0.6 && !SQUASH.containsKey(reed.getId())) {
                    SQUASH.put(reed.getId(), new float[]{now, -0.15F});
                }
            }
            // (3.34.3, Yuval: "make the ball squishy") his ball squashes where it lands, harder the faster it fell
            if (last != null && Powers.get(reed).is(Live.REED_BALL) && stood && last[4] == 0 && last[3] < -0.2) {
                BALL_SQUASH.put(reed.getId(), new float[]{now, (float) Mth.clamp(-last[3] * 0.55, 0.1, 0.42)});
            }
            LAST_MOVE.put(reed.getId(), new double[]{reed.getX(), reed.getY(), reed.getZ(), stood ? 0.0 : vy, stood ? 1 : 0, peak});
            reach(mc, reed);
        }
    }

    /** Whether he reaches far this tick (his arm stretched to the block he mines or uses, past an arm's length). */
    private static void reach(Minecraft mc, AbstractClientPlayer reed) {
        PowerDataView data = new PowerDataView(Powers.get(reed));
        if (data.busy()) {
            return;
        }
        boolean mine = reed == mc.player;
        boolean mining = mine && mc.gameMode != null && mc.gameMode.isDestroying();
        if (!mining && swingOf(reed, 1.0F) <= 0.0F) {
            return;
        }
        Vec3 eye = reed.getEyePosition(1.0F);
        Vec3 at = null;
        // (3.34.3, Yuval: "right-click on stuff always shows the long arm, even close") stretched only past a normal
        // arm's reach: 4.5 blocks to a block, 3 to a creature, as for anyone
        double normal = 4.6;
        if (mine && mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) {
            at = mc.hitResult.getLocation();
            if (mc.hitResult.getType() == HitResult.Type.ENTITY) {
                normal = 3.1;
            }
        } else if (!mine) {
            double range = reed.blockInteractionRange();
            var hit = mc.level.clip(new ClipContext(eye, eye.add(reed.getViewVector(1.0F).scale(range)), ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE, reed));
            if (hit.getType() == HitResult.Type.BLOCK) {
                at = hit.getLocation();
            }
        }
        if (at != null && at.distanceTo(eye) > normal) {
            REACHING.put(reed.getId(), at);
        }
    }

    /** How far through the swing of his hand he is (0 to 1; 0 when he is not swinging it). */
    private static float swingOf(net.minecraft.world.entity.LivingEntity living, float partialTick) {
        return living.getAttackAnim(partialTick);
    }

    /** The parts of his power that already take his right arm (then the reach is not drawn). */
    private record PowerDataView(com.kolodkingal.enhanced.power.PowerData data) {
        boolean busy() {
            return data.is(Live.REED_STRETCHING) || data.is(Live.REED_SWINGING) || data.is(Live.REED_WRAPPING) || data.is(Live.REED_BALL);
        }
    }

    /**
     * This client's own rubber body (a player's movement is his own client's): he bounces where he lands from a fall
     * (sneak to land still), and his ball keeps rolling
     * and bounces off the ground and the walls.
     */
    private static void myBody(Minecraft mc, LocalPlayer player) {
        com.kolodkingal.enhanced.power.PowerData data = Powers.get(player);
        if (!data.has(com.kolodkingal.enhanced.custom.HeroAbility.REED_RUBBER) || player.isSpectator() || player.getAbilities().flying
                || player.isPassenger() || player.isFallFlying()) {
            setGlide(false);
            myStood = true;
            return;
        }
        Vec3 v = player.getDeltaMovement();
        boolean ball = data.is(Live.REED_BALL);
        boolean wet = player.isInWater() || player.isInLava();
        boolean stood = player.onGround();
        // the bounce: the speed he fell with comes back up (less each time), unless he sneaks
        if (stood && !myStood && !wet && myPivot == null && myGrapple == null && player.tickCount != myBounceTick) {
            myBounceTick = player.tickCount;
            double fell = myFallSpeed;
            double keep = ball ? 0.78 : 0.6;
            // (3.30.1, Yuval: "sometimes he looks flattened") only after a real fall, never a step down a block or two
            double drop = myPeakY - player.getY();
            if (fell < -0.45 && drop >= (ball ? 2.0 : 3.0) && (!player.isShiftKeyDown() || ball)) {
                double up = Math.min(1.5, -fell * keep);
                if (up > 0.25) {
                    player.setDeltaMovement(v.x * 1.05, up, v.z * 1.05);
                    v = player.getDeltaMovement();
                    com.kolodkingal.enhanced.platform.net.Net.sendToServer(new com.kolodkingal.enhanced.network.ReedMovePayload(
                            com.kolodkingal.enhanced.network.ReedMovePayload.BOUNCE, (int) Mth.clamp(-fell * 60.0, 0.0, 100.0)));
                }
            }
        }
        myFallSpeed = stood ? 0.0 : v.y;
        myPeakY = stood || myStood ? player.getY() : Math.max(myPeakY, player.getY());
        myStood = stood;
        // the ball rolls on (little friction) and bounces off walls
        if (ball && !wet) {
            Vec3 h = new Vec3(v.x, 0, v.z);
            if (player.horizontalCollision && myRoll.lengthSqr() > 0.04) {
                Vec3 back = myRoll.scale(-0.7);
                player.setDeltaMovement(back.x, Math.max(v.y, 0.15), back.z);
                player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.SLIME_JUMP_SMALL,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.2F, false);
                myRoll = back;
                return;
            }
            if (stood && h.lengthSqr() < myRoll.lengthSqr() * 0.81 && myRoll.lengthSqr() > 0.01) {
                Vec3 coast = myRoll.scale(0.9);
                player.setDeltaMovement(coast.x, v.y, coast.z);
                h = coast;
            }
            myRoll = h;
        } else {
            myRoll = Vec3.ZERO;
        }
        // (3.34.3, Yuval: "remove the parachute ability") no more gliding while jump is held
        setGlide(false);
    }

    private static void setGlide(boolean on) {
        if (myGlide == on) {
            return;
        }
        myGlide = on;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (on) {
                GLIDERS.add(mc.player.getId());
            } else {
                GLIDERS.remove(mc.player.getId());
            }
            com.kolodkingal.enhanced.platform.net.Net.sendToServer(new com.kolodkingal.enhanced.network.ReedMovePayload(
                    com.kolodkingal.enhanced.network.ReedMovePayload.GLIDE, on ? 1 : 0));
        }
    }

    /** Whether a player glides spread out (drawn flat, wide). */
    public static boolean gliding(Player player) {
        return GLIDERS.contains(player.getId());
    }

    /** (3.34.3) His ball's squash now (as {@link #squash}: + flat, - tall). */
    static float ballSquash(Player player, float time) {
        float[] q = BALL_SQUASH.get(player.getId());
        if (q == null) {
            return 0.0F;
        }
        float age = time - q[0];
        if (age < 0 || age > 18) {
            return 0.0F;
        }
        return q[1] * (float) Math.exp(-age / 4.0) * Mth.cos(age * 0.9F);
    }

    /** His squash now: + squashed flat (landing), - stretched tall (jumping), 0 himself. */
    public static float squash(Player player, float partialTick) {
        float[] q = SQUASH.get(player.getId());
        if (q == null || Minecraft.getInstance().level == null) {
            return 0.0F;
        }
        float age = Minecraft.getInstance().level.getGameTime() + partialTick - q[0];
        if (age < 0 || age > 24) {
            return 0.0F;
        }
        // a damped wobble: flat, a little tall, flat, settled
        return q[1] * (float) Math.exp(-age / 5.0) * Mth.cos(age * 0.75F);
    }

    /** The wound-up arm and the far-reaching arm. */
    static void winds(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, float partialTick) {
        float t = level.getGameTime() + partialTick;
        for (Map.Entry<Integer, Long> w : WINDS.entrySet()) {
            if (level.getEntity(w.getKey()) instanceof AbstractClientPlayer reed) {
                float k = Mth.clamp((t - w.getValue() - 3) / ReedAbilities.CHARGE_TICKS, 0.0F, 1.0F);
                float scale = (float) reed.getScale();
                Vec3 shoulder = shoulder(reed, partialTick);
                float yaw = Mth.lerp(partialTick, reed.yBodyRotO, reed.yBodyRot) * Mth.DEG_TO_RAD;
                Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
                Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
                // drawn back behind him, further and trembling the longer he winds it
                float tremble = k >= 1.0F ? 0.04F * Mth.sin(t * 2.7F) : 0.015F * k * Mth.sin(t * 1.9F);
                // (3.30) a slingshot: the rubber arm pulled far back behind him and out to his side, bowed outward, so it
                // shows from in front, the side and behind
                Vec3 fist = shoulder.add(ahead.scale(-(0.4 + 2.1 * k) * scale)).add(side.scale((0.2 + 0.7 * k) * scale))
                        .add(0, (-0.1 + 0.35 * k) * scale + tremble, 0);
                Vec3 elbow = shoulder.lerp(fist, 0.5).add(side.scale((0.1 + 0.45 * k) * scale)).add(0, -0.05 * scale, 0);
                arm(level, buffers, pose, camera, reed, List.of(shoulder, elbow, fist), ARM * scale, true);
            }
        }
        for (Map.Entry<Integer, Vec3> r : REACHING.entrySet()) {
            if (level.getEntity(r.getKey()) instanceof AbstractClientPlayer reed) {
                Vec3 shoulder = shoulder(reed, partialTick);
                float anim = swingOf(reed, partialTick);
                float out = reed == mc.player && mc.gameMode != null && mc.gameMode.isDestroying() ? 0.92F + 0.08F * Mth.sin(t * 1.6F)
                        : Mth.sin(Mth.clamp(anim, 0.0F, 1.0F) * Mth.PI);
                Vec3 fist = shoulder.lerp(r.getValue(), Math.max(0.15F, out));
                arm(level, buffers, pose, camera, reed, route(level, reed, "reach" + reed.getId(), shoulder, fist, 0.1), ARM * (float) reed.getScale(), true);
            }
        }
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
            // (3.30) the shoulder's first row, then the sleeve's two plain upper rows again and again (lower rows hold the
            // suit's dark marks and cuff: repeated down a long arm they made a saw-tooth of dark ticks), then the rest of the
            // sleeve, the cuff and the hand once at its end, as on a real arm
            return new Wear(40, 56, 20 + dv, 21 + dv, 23 + dv, 32 + dv, true);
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
                ARM * scale, true);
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
        // (3.30, Yuval: not cut off from his body) it starts a little inside his shoulder, so it comes out of him
        if (startDir.lengthSqr() > 1.0E-6) {
            path = new ArrayList<>(path);
            path.set(0, path.get(0).subtract(startDir.normalize().scale(0.12 * reed.getScale())));
        }
        limb(level, buffers, pose, camera, texture, path, radius, Wear.arm(0), new Vec3(0, 1, 0), false);
        // (3.30) the sleeve's outer layer only where a sleeve is, at his shoulder: its ragged see-through pixels, repeated all
        // the way down a long arm, made a saw-toothed edge
        List<Vec3> sleeve = new ArrayList<>();
        double sleeveLength = 0.6 * reed.getScale();
        double run = 0;
        sleeve.add(path.get(0));
        for (int i = 1; i < path.size() && run < sleeveLength; i++) {
            double piece = path.get(i).distanceTo(path.get(i - 1));
            if (run + piece > sleeveLength) {
                sleeve.add(path.get(i - 1).lerp(path.get(i), (sleeveLength - run) / piece));
            } else {
                sleeve.add(path.get(i));
            }
            run += piece;
        }
        if (sleeve.size() >= 2) {
            limb(level, buffers, pose, camera, texture, sleeve, radius * 1.125F, Wear.arm(16), new Vec3(0, 1, 0), true);
        }
        if (fist) {
            Vec3 end = path.get(path.size() - 1);
            Vec3 dir = end.subtract(path.get(path.size() - 2)).normalize();
            fist(level, buffers, pose, camera, texture, end, dir, Math.max(radius * 1.0F, 0.125F * (float) reed.getScale()));
        }
    }

    /** His neck: out of his collar straight up, round the corners his head went round, into the bottom of his head. */
    static void neck(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, AbstractClientPlayer reed,
                     Vec3 head, Vec3 headUp, float partialTick, boolean ownEyes) {
        float scale = (float) reed.getScale();
        Vec3 base = neckBase(reed, partialTick);
        Vec3 into = head.subtract(headUp.scale(0.14 * scale));
        List<Vec3> points = new ArrayList<>();
        points.add(base);
        double rise = Math.min(0.45, base.distanceTo(head) * 0.15);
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
        if (ownEyes) {
            // seen from his own eyes: the last of it (round and above his eyes) is left out, so the view is not inside it
            double cut = 0.7 * scale;
            double run = 0;
            int keep = path.size();
            for (int i = path.size() - 1; i > 0 && run < cut; i--) {
                run += path.get(i).distanceTo(path.get(i - 1));
                keep = i;
            }
            path = new ArrayList<>(path.subList(0, Math.max(0, keep)));
        }
        if (path.size() < 2) {
            return;
        }
        float[] radii = new float[path.size()];
        // (3.30) a square neck, a little thicker than an arm (five pixels across), one thickness from his collar to his head
        float r = 0.14F * scale;
        java.util.Arrays.fill(radii, r);
        float yaw = Mth.lerp(partialTick, reed.yBodyRotO, reed.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 facing = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        limb(level, buffers, pose, camera, texture(reed), path, radii, Wear.NECK, facing, false);
    }

    /** His arm to the block he swings from. */
    static void swings(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, float partialTick) {
        for (Map.Entry<Integer, Vec3[]> s : SWINGS.entrySet()) {
            if (level.getEntity(s.getKey()) instanceof AbstractClientPlayer reed) {
                Vec3 shoulder = shoulder(reed, partialTick);
                Vec3 hold = s.getValue()[0];
                arm(level, buffers, pose, camera, reed, route(level, reed, "swing" + reed.getId(), shoulder, hold, 0.0), ARM * (float) reed.getScale(), true);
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
                        ARM * (float) reed.getScale(), true);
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
        Vec3 ax = axis.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : axis.normalize();
        float breathe = 1.0F + 0.025F * Mth.sin(t * 0.25F);
        float rr = radius * breathe;
        // (squashed flat on the ground where it lands, its bottom staying on the ground)
        float q = ballSquash(reed, t);
        ballFlat = 1.0F - q;
        ballWide = 1.0F + 0.55F * q;
        Vec3 c = centre.subtract(camera).add(0, -rr * q, 0);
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
            // (3.30.1, Yuval: "the face on the ball is red") drawn as the arms are: an entity type needs an overlay, and
            // without one it took the hurt overlay's red
            RenderType ft = RenderType.text(skin);
            VertexConsumer fv = buffers.getBuffer(ft);
            Vec3 out = n.scale(rr * (1.004 + layer * 0.008));
            Vec3 m = c.add(out.x * ballWide, out.y * ballFlat, out.z * ballWide);
            // (the face's left is the ball's east seen from outside: u runs from its left to its right)
            quad(pose, fv, m, east.scale(-half), north.scale(half), n, new float[]{8 + layer * 32, 8, 8, 8}, light);
            buffers.endBatch(ft);
        }
    }

    /** (3.34.3) The ball being drawn: how flat and how wide it is squashed now. */
    private static float ballFlat = 1.0F;
    private static float ballWide = 1.0F;

    private static void ballVertex(Matrix4f pose, VertexConsumer vc, Vec3 c, float radius, float lat, float lon,
                                   float angle, Vec3 axis, int light) {
        float cl = Mth.cos(lat);
        // (the ball's own frame: its front faces +z; it is then turned about the axis of its roll)
        Vec3 n = new Vec3(cl * Mth.sin(lon), Mth.sin(lat), cl * Mth.cos(lon));
        n = rotate(n, axis, angle);
        float u = lon / Mth.TWO_PI;
        float v = (Mth.HALF_PI - lat) / Mth.PI;
        Vec3 p = c.add(n.x * radius * ballWide, n.y * radius * ballFlat, n.z * radius * ballWide);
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

    /**
     * A smooth curve through {@code points}, a point every {@code step} blocks. (3.30, Yuval: "fix the neck") centripetal
     * Catmull-Rom: a short stretch next to a long one (the neck's rise out of his collar, then fifteen blocks to his head)
     * no longer swings out into a loop or a spike; the curve keeps close to the points as a stretched rubber would.
     */
    static List<Vec3> smooth(List<Vec3> points, double step) {
        List<Vec3> out = new ArrayList<>();
        if (points.size() < 2) {
            return out;
        }
        out.add(points.get(0));
        for (int i = 0; i < points.size() - 1; i++) {
            Vec3 p1 = points.get(i);
            Vec3 p2 = points.get(i + 1);
            Vec3 p0 = i == 0 ? p1.scale(2).subtract(p2) : points.get(i - 1);
            Vec3 p3 = i + 2 < points.size() ? points.get(i + 2) : p2.scale(2).subtract(p1);
            double t0 = 0;
            double t1 = t0 + knot(p0, p1);
            double t2 = t1 + knot(p1, p2);
            double t3 = t2 + knot(p2, p3);
            int n = Math.max(1, Math.min(200, (int) Math.ceil(p1.distanceTo(p2) / step)));
            for (int k = 1; k <= n; k++) {
                double t = t1 + (t2 - t1) * k / n;
                Vec3 a1 = mix(p0, p1, t0, t1, t);
                Vec3 a2 = mix(p1, p2, t1, t2, t);
                Vec3 a3 = mix(p2, p3, t2, t3, t);
                Vec3 b1 = mix(a1, a2, t0, t2, t);
                Vec3 b2 = mix(a2, a3, t1, t3, t);
                out.add(mix(b1, b2, t1, t2, t));
            }
        }
        return out;
    }

    private static double knot(Vec3 a, Vec3 b) {
        return Math.max(1.0E-3, Math.sqrt(a.distanceTo(b)));
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double ta, double tb, double t) {
        double k = (t - ta) / (tb - ta);
        return a.scale(1 - k).add(b.scale(k));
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
        // (3.30) lit as the blocks and the body are: by the light where it is, and each face as bright as a body's face
        // turned that way (the top brightest, the underside darkest), the same on every version
        RenderType type = RenderType.text(texture);
        VertexConsumer vc = buffers.getBuffer(type);
        // the frames along the curve
        Vec3[] tangent = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 d = path.get(Math.min(n - 1, i + 1)).subtract(path.get(Math.max(0, i - 1)));
            tangent[i] = d.lengthSqr() < 1.0E-10 ? (i > 0 ? tangent[i - 1] : new Vec3(0, 1, 0)) : d.normalize();
        }
        Vec3[] normal = new Vec3[n];
        // (3.30) the first ring is squared to {@code startDir} (his face for the neck, so its sides line up with his body's)
        Vec3 seed = startDir != null && startDir.cross(tangent[0]).lengthSqr() > 0.01 ? startDir
                : Math.abs(tangent[0].y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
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
        // (3.30, Yuval: "just like the Minecraft arm, but elongated") an arm is a square arm of four flat sides, as on the
        // body, each side wearing its own face of the skin's sleeve (outside, front, inside, back), lit flat; the neck stays round
        boolean box = true;
        for (int i = 0; i < n - 1; i++) {
            float[] v = rows(wear, along[i], along[i + 1], total, startLength, endLength, tile);
            Vec3 a = path.get(i).subtract(camera);
            Vec3 b = path.get(i + 1).subtract(camera);
            Vec3 binA = tangent[i].cross(normal[i]);
            Vec3 binB = tangent[i + 1].cross(normal[i + 1]);
            if (box) {
                double corner = Math.sqrt(2.0);
                if (i == 0 && wear.repeat()) {
                    // the top of his shoulder closes the arm's start (no hollow end)
                    float[] top = {wear.u0() + 4, wear.vStart() - 4, 4, 4};
                    Vec3 l = binA.scale(radii[0]);
                    Vec3 t = normal[0].scale(radii[0]);
                    quad(pose, vc, a, l, t, tangent[0].scale(-1), top, light[0]);
                }
                // (the faces as on an arm held out: the skin's outside to his right, its front up, its inside to his left,
                // its back down; 0 is "up" round the arm, 90 degrees his right)
                for (int s = 0; s < 4; s++) {
                    double mid = Math.PI / 2 - Math.PI / 2 * s;
                    double a0 = mid - Math.PI / 4;
                    double a1 = mid + Math.PI / 4;
                    float u0 = wear.repeat() ? (wear.u0() + 4 * (s + 1)) * PX : wear.u1() * PX;
                    float u1 = wear.repeat() ? (wear.u0() + 4 * s) * PX : wear.u0() * PX;
                    Vec3 cA0 = normal[i].scale(Math.cos(a0)).add(binA.scale(Math.sin(a0)));
                    Vec3 cA1 = normal[i].scale(Math.cos(a1)).add(binA.scale(Math.sin(a1)));
                    Vec3 cB0 = normal[i + 1].scale(Math.cos(a0)).add(binB.scale(Math.sin(a0)));
                    Vec3 cB1 = normal[i + 1].scale(Math.cos(a1)).add(binB.scale(Math.sin(a1)));
                    Vec3 faceA = normal[i].scale(Math.cos(mid)).add(binA.scale(Math.sin(mid)));
                    Vec3 faceB = normal[i + 1].scale(Math.cos(mid)).add(binB.scale(Math.sin(mid)));
                    Vec3 pA0 = a.add(cA0.scale(radii[i] * corner));
                    Vec3 pB0 = b.add(cB0.scale(radii[i + 1] * corner));
                    Vec3 pB1 = b.add(cB1.scale(radii[i + 1] * corner));
                    Vec3 pA1 = a.add(cA1.scale(radii[i] * corner));
                    vertex(pose, vc, pA0, u0, v[0], faceA, light[i]);
                    vertex(pose, vc, pB0, u0, v[1], faceB, light[i + 1]);
                    vertex(pose, vc, pB1, u1, v[1], faceB, light[i + 1]);
                    vertex(pose, vc, pA1, u1, v[0], faceA, light[i]);
                    // (3.34.3, Yuval: "one of his sides became invisible from your own view") each face from both sides:
                    // a face whose corners came round the other way was culled as a back face
                    vertex(pose, vc, pA1, u1, v[0], faceA, light[i]);
                    vertex(pose, vc, pB1, u1, v[1], faceB, light[i + 1]);
                    vertex(pose, vc, pB0, u0, v[1], faceB, light[i + 1]);
                    vertex(pose, vc, pA0, u0, v[0], faceA, light[i]);
                }
                continue;
            }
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
            RenderType type = RenderType.text(texture);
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
        // (3.34.3) and from its back too (never culled away)
        vertex(pose, vc, m.subtract(left).add(top), a1, b0, n, light);
        vertex(pose, vc, m.subtract(left).subtract(top), a1, b1, n, light);
        vertex(pose, vc, m.add(left).subtract(top), a0, b1, n, light);
        vertex(pose, vc, m.add(left).add(top), a0, b0, n, light);
    }

    private static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, float u, float v, Vec3 n, int light) {
        int b = shade(n);
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFF000000 | b << 16 | b << 8 | b).setUv(u, v)
                .setLight(light);
    }

    /** How bright a face turned this way is (as Minecraft shades a body: up 1, the sides 0.8 and 0.7, down 0.6), 0-255. */
    private static int shade(Vec3 n) {
        double len = n.length();
        if (len < 1.0E-6) {
            return 255;
        }
        double k = 0.8 + 0.2 * (n.y / len) - 0.1 * Math.abs(n.x / len);
        return (int) Math.round(Mth.clamp(k, 0.5, 1.0) * 255);
    }

    static boolean any() {
        return !SWINGS.isEmpty() || !WRAPS.isEmpty() || !PULLS.isEmpty() || !WINDS.isEmpty() || !REACHING.isEmpty();
    }

    /** Whether this player's right arm is out (a swing, a grab, a bind): the arm on his shoulder is not drawn meanwhile. */
    static boolean armOut(Player player) {
        return SWINGS.containsKey(player.getId()) || WRAPS.containsKey(player.getId()) || PULLS.containsKey(player.getId())
                || WINDS.containsKey(player.getId()) || REACHING.containsKey(player.getId());
    }

    static void clear() {
        ROUTES.clear();
        CORNERS.clear();
        LAST_HEAD.clear();
        EXTEND_SINCE.clear();
        SWINGS.clear();
        WRAPS.clear();
        PULLS.clear();
        WINDS.clear();
        GLIDERS.clear();
        SQUASH.clear();
        LAST_MOVE.clear();
        REACHING.clear();
        BALL_SQUASH.clear();
        myGlide = false;
        myGrapple = null;
        myRoll = Vec3.ZERO;
        myPivot = null;
    }
}
