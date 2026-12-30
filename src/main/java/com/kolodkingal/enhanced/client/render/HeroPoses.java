package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.render.Gestures.ArmKey;
import com.kolodkingal.enhanced.client.render.Gestures.Mode;
import com.kolodkingal.enhanced.client.render.Gestures.Target;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The body language of the heroes, laid over the vanilla animation every frame. Poses are not assigned, they are
 * blended: each layer has a weight that eases in and out, so nothing snaps. In order (each blends into what the one before
 * left):
 * <ol>
 *     <li>capture what vanilla made, take the swing of an attack out of the arms (it is put back at the end), and see which
 *     arms vanilla holds in a pose of their own (a bow, a shield, an eaten item): they are left alone;</li>
 *     <li>locomotion: the flight layer ({@link FlightPoses}), the speedster's run and everyone's walk and sprint
 *     ({@link RunPoses});</li>
 *     <li>the ambient stances, then the aimed and holding stances ({@link Stances});</li>
 *     <li>the playing gestures ({@link Gestures}), oldest first, and the jab of Loki's Scepter in place of the swing's chop;</li>
 *     <li>the head, which keeps looking where the camera looks on a leaning body;</li>
 *     <li>the swing put back, and the overlay parts (hat, sleeves, jacket, trousers) copied from what they cover.</li>
 * </ol>
 * The state (weights, lean, gestures) is made by {@link HeroAnimator}; the whole body's lean is on the pose stack
 * ({@link BodyLean}). The first-person hand, the inventory preview and every state vanilla owns (swimming, gliding,
 * riding, sleeping) are left as vanilla draws them.
 */
public final class HeroPoses {
    private static final float RAD = Mth.DEG_TO_RAD;
    /**
     * The planting angle of each weapon's arm in a hero landing (degrees of world elevation): with the lead grip the
     * lowest point of the weapon, in the hero's landing stance, touches the ground at this angle (the bigger the
     * weapon, the higher the arm: see {@link GripMath.Kind#scale}).
     */
    public static final float PLANT_MJOLNIR = 46.7F;
    public static final float PLANT_STORMBREAKER = 53.3F;
    private static final float PLANT_BARE = 25.0F;

    private static final PoseContext CTX = new PoseContext();
    private static final float[] V = new float[3];
    private static final float[] TREMBLE = new float[2];
    private static final float[] HEAD = new float[3];
    private static final float[] LEG = new float[1];

    /**
     * The fields vanilla never resets for the player model, which this layer writes: the head's and the body's roll. The
     * model is shared by every player with the same arm width (and by Loki's illusions), so they are cleared on every call.
     */
    /**
     * (3.18.1) The armour layer's models (1.21.9+: a player's armour is drawn with player models of its own). They wear the
     * body's pose ({@link #dress}); the poses are never worked out on them again: on top of the pose put on them that
     * doubled every turn of the head, and a flying or running hero's helmet or goggles left his head.
     */
    private static final java.util.Set<Object> ARMOUR = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static void markArmour(Object model) {
        if (model != null) {
            ARMOUR.add(model);
        }
    }

    public static boolean isArmour(Object model) {
        return ARMOUR.contains(model);
    }

    public static void reset(PlayerModel<?> model) {
        FantasticFx.giveBackParts(model);
        model.head.zRot = 0.0F;
        model.body.zRot = 0.0F;
    }

    public static void apply(PlayerModel<?> model, LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks) {
        // The first-person hand is drawn with an all-zero animation call: leave it alone.
        if (!(entity instanceof Player player)) {
            return;
        }
        // (3.26.1) Mister Fantastic's stretched arm and head are drawn where they are, not on his body
        FantasticFx.hideParts(model, player);
        if (ageInTicks == 0.0F) {
            return;
        }
        HeroAnimState st = HeroAnimator.peek(player);
        if (st != null) {
            st.posed = false;
            st.drawnAge = Float.NaN;
        }
        float pt = ageInTicks - player.tickCount;
        if (st != null && st.preview == null && ageInTicks == st.frameAge) {
            // (the frame the body was just animated for: its exact partial tick; the float sum rounds to a whole tick
            // after an hour or two in the world, which drew the vanilla pose for that frame: the flight's flicker)
            pt = st.framePt;
        }
        if (st != null && st.preview != null) {
            // 3.4: the editor's puppet runs on its own clock (it may be drawn with the inventory's partial tick of 1):
            // its walk is put on that clock too.
            pt = st.previewPt;
            ageInTicks = (float) st.time;
            previewWalk(model, player, limbSwing, limbSwingAmount, pt);
        }
        if (st == null || pt >= 1.0F || st.wVanilla > 0.0F || Math.abs(st.time - ageInTicks) > 1.5 || !EnhancedClientConfig.animations()) {
            if (com.kolodkingal.enhanced.client.dev.FlickerProbe.ENABLED) {
                com.kolodkingal.enhanced.client.dev.FlickerProbe.pose(player, ageInTicks, st == null ? "no state" : pt >= 1.0F ? "pt>=1 (" + pt + ", frameAge " + st.frameAge + ")"
                        : st.wVanilla > 0.0F ? "wVanilla" : Math.abs(st.time - ageInTicks) > 1.5 ? "time gap " + (st.time - ageInTicks)
                        : "animations off", model.body.xRot, model.rightArm.xRot, model.leftArm.xRot, model.rightLeg.xRot, model.leftLeg.xRot);
            }
            return;
        }
        st.posed = true;
        PoseContext c = CTX;
        c.begin(model, player, st, ageInTicks, pt);

        // ---- 1. capture ----
        float vanillaTwist = takeOutSwing(c);
        yields(c);
        uprightFromCrouch(c);

        // ---- 2. locomotion ----
        FlightPoses.apply(c);
        RunPoses.apply(c);

        // ---- 3. stances ----
        Stances.ambient(c);
        Stances.aimed(c);

        // ---- 4. gestures ----
        applyGestures(c);
        SentryActing.grip(c); // (3.44: the arm that swings somebody round reaches up to its feet)

        // ---- 5. the head ----
        head(c);

        // ---- the swing of Loki's Scepter: a touch, not a chop ----
        scepterJab(c);

        // ---- 6. the swing, the shoulders, the overlay parts ----
        putBackSwing(c, vanillaTwist);
        RunPoses.sync(model);
        remember(st, model, ageInTicks);
        if (com.kolodkingal.enhanced.client.dev.FlickerProbe.ENABLED) {
            com.kolodkingal.enhanced.client.dev.FlickerProbe.pose(player, ageInTicks, "posed", model.body.xRot, model.rightArm.xRot, model.leftArm.xRot, model.rightLeg.xRot,
                    model.leftLeg.xRot);
        }
    }

    /** Keeps the pose just made, for the models that wear it (see {@link #dress}). */
    private static void remember(HeroAnimState st, PlayerModel<?> model, float ageInTicks) {
        float[] p = st.drawnPose;
        put(p, 0, model.head);
        put(p, 6, model.hat);
        put(p, 12, model.body);
        put(p, 18, model.rightArm);
        put(p, 24, model.leftArm);
        put(p, 30, model.rightLeg);
        put(p, 36, model.leftLeg);
        st.drawnAge = ageInTicks;
    }

    private static void put(float[] p, int i, ModelPart part) {
        p[i] = part.x;
        p[i + 1] = part.y;
        p[i + 2] = part.z;
        p[i + 3] = part.xRot;
        p[i + 4] = part.yRot;
        p[i + 5] = part.zRot;
    }

    private static void take(float[] p, int i, ModelPart part) {
        part.x = p[i];
        part.y = p[i + 1];
        part.z = p[i + 2];
        part.xRot = p[i + 3];
        part.yRot = p[i + 4];
        part.zRot = p[i + 5];
    }

    /**
     * Puts this player's hero pose of the frame (the model age {@code ageInTicks}) on a model he wears, as vanilla's
     * {@code copyPropertiesTo} did for the armour up to 1.21.8: from 1.21.9 the armour is posed by vanilla when it is drawn,
     * so a flying hero's armour stood upright on his flying body. Returns whether it did (false: no pose of this frame).
     */
    public static boolean dress(net.minecraft.client.model.HumanoidModel<?> model, Player player, float ageInTicks) {
        HeroAnimState st = HeroAnimator.peek(player);
        // (3.18.1) the pose of this frame, or of the frame just before: from 1.21.9 the models are posed when the frame is
        // drawn, and the armour may be drawn before the body, so it found only the last frame's pose and stood upright on
        // a flying or wall-running hero. A pose at most a tick old is as good as this frame's.
        if (st == null || Float.isNaN(st.drawnAge) || Math.abs(st.drawnAge - ageInTicks) > 1.0F) {
            return false;
        }
        float[] p = st.drawnPose;
        take(p, 0, model.head);
        take(p, 6, model.hat);
        take(p, 12, model.body);
        take(p, 18, model.rightArm);
        take(p, 24, model.leftArm);
        take(p, 30, model.rightLeg);
        take(p, 36, model.leftLeg);
        return true;
    }

    /** Whether a model already wears this player's hero pose of the frame (for the flicker probe). */
    public static boolean wears(net.minecraft.client.model.HumanoidModel<?> model, Player player, float ageInTicks) {
        HeroAnimState st = HeroAnimator.peek(player);
        if (st == null || st.drawnAge != ageInTicks) {
            return true;
        }
        float[] now = new float[42];
        put(now, 0, model.head);
        put(now, 6, model.hat);
        put(now, 12, model.body);
        put(now, 18, model.rightArm);
        put(now, 24, model.leftArm);
        put(now, 30, model.rightLeg);
        put(now, 36, model.leftLeg);
        for (int i = 0; i < now.length; i++) {
            if (Math.abs(now[i] - st.drawnPose[i]) > 1.0E-3F) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Capture
    // ---------------------------------------------------------------------------------------------------------------

    /** The physical arm that swings for an attack. */
    private static HumanoidArm attackArm(Player player) {
        return player.swingingArm == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /**
     * Vanilla added the swing of an attack to the arms (and twisted the body); take it out again, exactly, so the pose
     * layers see the arms as they were without it. Returns the twist vanilla gave the body.
     */
    private static float takeOutSwing(PoseContext c) {
        PlayerModel<?> m = c.model;
        float f = m.attackTime;
        if (f <= 0.0F) {
            return 0.0F;
        }
        float twist = m.body.yRot;
        float g = 1.0F - f;
        g = 1.0F - g * g * g * g;
        float f1 = Mth.sin(g * Mth.PI);
        float f2 = Mth.sin(f * Mth.PI) * -(c.lookPitch - 0.7F) * 0.75F;
        ModelPart attack = attackArm(c.player) == HumanoidArm.RIGHT ? m.rightArm : m.leftArm;
        attack.xRot += f1 * 1.2F + f2;
        attack.yRot -= twist * 2.0F;
        attack.zRot -= Mth.sin(f * Mth.PI) * -0.4F;
        m.rightArm.yRot -= twist;
        m.leftArm.yRot -= twist;
        m.leftArm.xRot -= twist;
        m.body.yRot = 0.0F;
        m.rightArm.x = -5.0F;
        m.rightArm.z = 0.0F;
        m.leftArm.x = 5.0F;
        m.leftArm.z = 0.0F;
        return twist;
    }

    /**
     * Arms that hold a pose of their own (a bow, a shield, a spyglass) or an item in use are left to vanilla (but for
     * a stone's beam, 3.6).
     */
    private static void yields(PoseContext c) {
        PlayerModel<?> m = c.model;
        Player p = c.player;
        boolean right = !(m.rightArmPose == ArmPose.EMPTY || m.rightArmPose == ArmPose.ITEM);
        boolean left = !(m.leftArmPose == ArmPose.EMPTY || m.leftArmPose == ArmPose.ITEM);
        if (m.rightArmPose == ArmPose.BOW_AND_ARROW || m.rightArmPose == ArmPose.CROSSBOW_CHARGE || m.rightArmPose == ArmPose.CROSSBOW_HOLD
                || m.leftArmPose == ArmPose.BOW_AND_ARROW || m.leftArmPose == ArmPose.CROSSBOW_CHARGE || m.leftArmPose == ArmPose.CROSSBOW_HOLD) {
            right = true;
            left = true;
        }
        // (3.6: a stone's beam held through the item in use raises that arm as every beam does.)
        if (p.isUsingItem() && !HeroAnimator.stoneBeam(p)) {
            HumanoidArm using = p.getUsedItemHand() == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
            if (using == HumanoidArm.RIGHT) {
                right = true;
            } else {
                left = true;
            }
        }
        boolean mRight = c.mSide == HumanoidArm.RIGHT;
        c.yieldM = mRight ? right : left;
        c.yieldO = mRight ? left : right;
    }

    /** In the air vanilla's sneak (the key that descends) must not crouch the body. */
    private static void uprightFromCrouch(PoseContext c) {
        PlayerModel<?> m = c.model;
        float w = c.st.wAir;
        if (!m.crouching || w <= 0.0F) {
            return;
        }
        float keep = 1.0F - w;
        m.body.xRot *= keep;
        m.rightArm.xRot -= 0.4F * w;
        m.leftArm.xRot -= 0.4F * w;
        m.rightLeg.z *= keep;
        m.leftLeg.z *= keep;
        m.rightLeg.y = Mth.lerp(w, m.rightLeg.y, 12.0F);
        m.leftLeg.y = Mth.lerp(w, m.leftLeg.y, 12.0F);
        m.head.y *= keep;
        m.body.y *= keep;
        m.rightArm.y = Mth.lerp(w, m.rightArm.y, 2.0F);
        m.leftArm.y = Mth.lerp(w, m.leftArm.y, 2.0F);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Gestures
    // ---------------------------------------------------------------------------------------------------------------

    /** Turns the keys of a gesture's arm into absolute angles (radians) for this frame's body. */
    private static final Gestures.ArmSolver SOLVER = (key, main, out) -> solve(CTX, key, main, out);

    private static void solve(PoseContext c, ArmKey key, boolean main, float[] out) {
        switch (key.mode) {
            case AIM -> c.aimAngles(main, key.target, key.x, key.y, key.z, out);
            case WORLD -> {
                float phi = key.x + (key.plant ? plantAngle(c.st) : 0.0F);
                out[0] = c.worldX(phi) * RAD;
                out[1] = key.y * c.side * RAD;
                out[2] = key.z * c.side * RAD;
            }
            default -> {
                out[0] = key.x * RAD;
                out[1] = key.y * c.side * RAD;
                out[2] = key.z * c.side * RAD;
            }
        }
    }

    private static float plantAngle(HeroAnimState st) {
        return st.weaponKind == 2 ? PLANT_STORMBREAKER : st.weaponKind == 1 ? PLANT_MJOLNIR : PLANT_BARE;
    }

    /** Plays the gestures, the oldest first, so the newest wins where they overlap. */
    /**
     * Moves vanilla's walk swing of the arms and legs (made from {@code limbSwing} and {@code amount}) to the walk at the
     * partial tick {@code pt}: the same swing, smooth between the ticks.
     */
    private static void previewWalk(PlayerModel<?> model, Player player, float limbSwing, float amount, float pt) {
        float ls = player.walkAnimation.position(pt);
        float la = Math.min(1.0F, player.walkAnimation.speed(pt));
        float legNow = Mth.cos(ls * 0.6662F) * 1.4F * la;
        float legThen = Mth.cos(limbSwing * 0.6662F) * 1.4F * amount;
        float armNow = Mth.cos(ls * 0.6662F) * la;
        float armThen = Mth.cos(limbSwing * 0.6662F) * amount;
        model.rightLeg.xRot += legNow - legThen;
        model.leftLeg.xRot -= legNow - legThen;
        model.leftArm.xRot += armNow - armThen;
        model.rightArm.xRot -= armNow - armThen;
    }

    private static void applyGestures(PoseContext c) {
        HeroAnimState.Slot[] slots = c.st.slots;
        // Three slots at most: pick them oldest first (ties by slot) without allocating.
        int done = 0;
        for (int pass = 0; pass < slots.length; pass++) {
            int next = -1;
            for (int i = 0; i < slots.length; i++) {
                HeroAnimState.Slot slot = slots[i];
                if ((done & (1 << i)) == 0 && slot.active && slot.weight > 0.0F && (next < 0 || slot.start < slots[next].start)) {
                    next = i;
                }
            }
            if (next < 0) {
                break;
            }
            done |= 1 << next;
            applyGesture(c, slots[next]);
        }
    }

    private static void applyGesture(PoseContext c, HeroAnimState.Slot slot) {
        Gestures.Def def = Gestures.get(slot.id);
        float t = slot.t;
        float w = slot.weight;
        boolean force = slot.id.force;
        c.forceM = force;
        c.forceO = force;
        for (int arm = 0; arm < 2; arm++) {
            boolean main = arm == 0;
            Mode mode = def.sampleArm(main, t, SOLVER, V, TREMBLE, c.mechanical);
            if (mode == null) {
                continue;
            }
            if (mode == Mode.ADD) {
                c.armAddRad(main, V[0], V[1], V[2], w);
            } else {
                c.armRad(main, V[0], V[1], V[2], w);
                if (force) {
                    c.occupy(main, w);
                }
            }
            if (TREMBLE[0] > 0.0F) {
                c.tremble(main, TREMBLE[0], TREMBLE[1], w);
            }
        }
        if (def.right.sample(t, LEG)) {
            c.legX(true, LEG[0], w);
        }
        if (def.left.sample(t, LEG)) {
            c.legX(false, LEG[0], w);
        }
        if (def.head.sample(t, HEAD)) {
            c.head(HEAD[0], HEAD[1], HEAD[2], w);
        }
        float twist = def.twist.scalar(t, 0.0F);
        if (twist != 0.0F) {
            c.twist(twist, w);
        }
        if (slot.id == GestureId.TOMMY_VIBRATE) {
            shiver(c, w);
        }
        c.forceM = false;
        c.forceO = false;
    }

    /**
     * Tommy's molecules shiver: every limb trembles a few degrees at 30 Hz, a different tremble each, the same every
     * time for a given player (so it does not depend on the frame rate or on who looks). (3.3) It glides from one
     * random offset to the next instead of jumping to it, so it trembles without snapping.
     */
    private static void shiver(PoseContext c, float w) {
        if (EnhancedClientConfig.reducedMotion()) {
            return;
        }
        float steps = c.age * 1.5F;
        long k = (long) Math.floor(steps);
        float f = AnimMath.ss(0.0F, 1.0F, steps - k);
        int id = c.player.getId();
        c.armAdd(true, 6.0F * shake(k, f, id), 6.0F * shake(k + 1, f, id), 0.0F, w);
        c.armAdd(false, 6.0F * shake(k + 2, f, id), 6.0F * shake(k + 3, f, id), 0.0F, w);
        c.legAdd(true, 6.0F * shake(k + 4, f, id), 0.0F, w);
        c.legAdd(false, 6.0F * shake(k + 5, f, id), 0.0F, w);
    }

    /** The noise of step {@code k}, {@code f} of the way to that of the next step. */
    private static float shake(long k, float f, int id) {
        return Mth.lerp(f, HeroAnimator.noise(k, id), HeroAnimator.noise(k + 1, id));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Loki's Scepter
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * A swing with Loki's Scepter in the hand is a jab, not a chop: the swinging arm is thrust along the look and the chop
     * of the vanilla swing is muted by the same amount, over the first 60 percent of the swing (a touch is what takes you over).
     */
    private static void scepterJab(PoseContext c) {
        PlayerModel<?> m = c.model;
        float f = m.attackTime;
        if (f <= 0.0F) {
            return;
        }
        Player p = c.player;
        InteractionHand hand = p.swingingArm == null ? InteractionHand.MAIN_HAND : p.swingingArm;
        if (!p.getItemInHand(hand).is(ModItems.LOKIS_SCEPTER.get())) {
            return;
        }
        HumanoidArm attack = attackArm(p);
        boolean main = attack == c.mSide;
        if (main ? c.yieldM : c.yieldO) {
            return;
        }
        float w = Mth.sin(Mth.PI * Math.min(1.0F, f * 1.7F));
        c.aim(main, Target.LOOK, -4, 0, 0, w);
        c.jab = w;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Head
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * The head keeps looking where the camera looks even when the body leans: the angles that point it along the look on
     * this frame's body replace vanilla's, by how much the body leans. What the stances and gestures added to the head stays.
     */
    private static void head(PoseContext c) {
        ModelPart head = c.model.head;
        float tilt = Math.abs(c.pitch) + Math.abs(c.roll);
        float addX = head.xRot - c.lookPitch;
        float addY = head.yRot - c.lookYaw;
        float addZ = head.zRot;
        float x = c.lookPitch;
        float y = c.lookYaw;
        if (tilt > 0.5F || Math.abs(c.yaw) > 0.5F) {
            float a = AnimMath.ss(0.5F, 3.0F, tilt + Math.abs(c.yaw));
            float[] aim = AimMath.head(AimMath.lookDirection(c.lookPitch, c.lookYaw), c.pitch, c.roll, c.yaw * c.bodySide);
            float ax = Mth.clamp(aim[0], -70.0F * RAD, 60.0F * RAD);
            float ay = Mth.clamp(aim[1], -75.0F * RAD, 75.0F * RAD);
            x = Mth.lerp(a, x, ax);
            y = Mth.lerp(a, y, ay);
        }
        // A bank tilts the head back toward upright, a little.
        float counter = Mth.clamp(0.4F * c.roll, -12.0F, 12.0F) * RAD;
        head.xRot = x + addX;
        head.yRot = y + addY;
        head.zRot = addZ + counter;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The swing and the shoulders
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * Puts the swing of an attack back on the arms, so a sword swing still reads in flight and in every ambient stance,
     * and is mostly muted while a hand aims a beam; and turns the shoulders with the chest.
     */
    private static void putBackSwing(PoseContext c, float vanillaTwist) {
        PlayerModel<?> m = c.model;
        float f = m.attackTime;
        float twist = c.twist * RAD;
        if (f > 0.0F) {
            float g = 1.0F - f;
            g = 1.0F - g * g * g * g;
            float f1 = Mth.sin(g * Mth.PI);
            float f2 = Mth.sin(f * Mth.PI) * -(c.lookPitch - 0.7F) * 0.75F;
            HumanoidArm attack = attackArm(c.player);
            boolean attackIsM = attack == c.mSide;
            float occupied = attackIsM ? c.occupiedM : c.occupiedO;
            float keep = Math.min(1.0F - 0.75F * Mth.clamp(occupied, 0.0F, 1.0F), 1.0F - c.jab);
            ModelPart arm = attack == HumanoidArm.RIGHT ? m.rightArm : m.leftArm;
            arm.xRot -= (f1 * 1.2F + f2) * keep;
            arm.yRot += vanillaTwist * 2.0F;
            arm.zRot += Mth.sin(f * Mth.PI) * -0.4F * keep;
            m.rightArm.yRot += vanillaTwist;
            m.leftArm.yRot += vanillaTwist;
            m.leftArm.xRot += vanillaTwist;
            twist += vanillaTwist;
        }
        if (twist != 0.0F) {
            m.body.yRot = twist;
            m.rightArm.z = Mth.sin(twist) * 5.0F;
            m.rightArm.x = -Mth.cos(twist) * 5.0F;
            m.leftArm.z = -Mth.sin(twist) * 5.0F;
            m.leftArm.x = Mth.cos(twist) * 5.0F;
        }
    }

    private HeroPoses() {
    }
}
