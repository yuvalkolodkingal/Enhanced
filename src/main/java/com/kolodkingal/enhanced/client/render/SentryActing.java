package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.PowerHud;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.sentry.SentryAbilities;
import com.kolodkingal.enhanced.sentry.SpinGrip;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How the Sentry acts (3.37), on the client: whom his look burns and whom the Void goes for ({@link SentryFxPayload}), kept for
 * each player, the gestures that starts, his glowing eyes, the local player's view while the Flying Punch or the Void turns it, and the HUD. Here,
 * not in {@link SentryClient}: the server loads that one.
 */
public final class SentryActing {
    /** The server says every few ticks that he still looks; without that his look is over (ticks). */
    private static final int GAZE_FRESH = 16;
    /** The rays of one Sun Beam follow each other faster than this (ticks). */
    private static final int BEAM_FRESH = 8;
    /** How far the Void turns the player's own view in a tick (degrees). */
    private static final float TURN = 24.0F;

    /** The longest a Flying Punch turns his view (ticks). */
    private static final int PUNCH_LONGEST = 74;

    /** What is known of one player. */
    private static final class View {
        int gazeAt = -1;
        long gazeSaid = Long.MIN_VALUE / 2;
        int voidAt = -1;
        /** Whom his Flying Punch is for, and when it began. */
        int punchAt = -1;
        long punchSaid = Long.MIN_VALUE / 2;
        long beamSaid = Long.MIN_VALUE / 2;
        /** (3.44) Whom he swings round, from when, and the way it started; when he let go of it (or MAX_VALUE). */
        int spinAt = -1;
        long spinSaid;
        double spinFrom;
        long spinLeft = Long.MAX_VALUE;
        /** Where his hand was drawn, from his feet, and when that was (it is told in the drawing of his body). */
        Vec3 hand = Vec3.ZERO;
        double handAt = Double.NEGATIVE_INFINITY;
        /** The lights of his full potential in this client's world. */
        final List<BlockPos> lights = new ArrayList<>();
        Vec3 litAt = Vec3.ZERO;
    }

    /** How long it takes until what he took hold of is in his hand, and until it is quite out of it again (ticks). */
    private static final float GRIP_IN = 5.0F;
    private static final float GRIP_OUT = 3.0F;
    /** Where his own raised fist is before his eyes: so far, so far to the side, and so far up. */
    private static final double OWN_FAR = 0.9;
    private static final double OWN_SIDE = 0.42;
    private static final double OWN_UP = 0.36;

    private static final Map<Integer, View> VIEWS = new HashMap<>();

    private SentryActing() {
    }

    // ---- the payload ----

    public static void onFx(SentryFxPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        View v = VIEWS.computeIfAbsent(p.entityId(), id -> new View());
        switch (p.kind()) {
            case SentryFxPayload.GAZE -> {
                v.gazeAt = p.targetId();
                v.gazeSaid = level.getGameTime();
            }
            case SentryFxPayload.GAZE_OFF -> v.gazeSaid = Long.MIN_VALUE / 2;
            case SentryFxPayload.VOID_LOOKS -> v.voidAt = p.targetId();
            case SentryFxPayload.DASH -> {
                v.punchAt = p.targetId();
                v.punchSaid = level.getGameTime();
            }
            case SentryFxPayload.SPIN -> {
                if (p.targetId() >= 0) {
                    v.spinAt = p.targetId();
                    v.spinSaid = level.getGameTime();
                    v.spinFrom = Math.atan2(p.at().z, p.at().x);
                    v.spinLeft = Long.MAX_VALUE;
                } else {
                    v.spinLeft = Math.min(v.spinLeft, level.getGameTime());
                }
            }
            default -> SentryFx.add(level, p);
        }
        if (p.kind() == SentryFxPayload.SMASH) {
            v.spinLeft = Math.min(v.spinLeft, level.getGameTime()); // (it flies out of his hand)
        }
        GestureId gesture = SentryGestures.gestureOf(p.kind());
        if (p.kind() == SentryFxPayload.BEAM || p.kind() == SentryFxPayload.GIANT_BEAM) {
            boolean goesOn = level.getGameTime() - v.beamSaid < BEAM_FRESH;
            v.beamSaid = level.getGameTime();
            if (goesOn) {
                return; // (one gesture for the whole barrage)
            }
        } else if (p.kind() == SentryFxPayload.SPIN && p.targetId() < 0) {
            return;
        }
        if (gesture != null && level.getEntity(p.entityId()) instanceof AbstractClientPlayer player) {
            HeroAnimState s = HeroAnimator.peek(player);
            if (s != null) {
                HeroAnimator.start(s, gesture, 0.0F, player.tickCount);
            }
        }
    }

    // ---- the Spin Grab: what he swings is in his hand (3.44) ----

    /** How much it is in his hand at this time (0..1). */
    private static float gripped(View v, double time) {
        if (v == null || v.spinAt < 0 || time - v.spinSaid > SentryAbilities.SPIN_TICKS + 20) {
            return 0.0F;
        }
        float in = step(0.0F, GRIP_IN, (float) (time - v.spinSaid));
        return v.spinLeft == Long.MAX_VALUE ? in : in * (1.0F - step(0.0F, GRIP_OUT, (float) (time - v.spinLeft)));
    }

    private static double angle(View v, double time) {
        return v.spinFrom + SpinGrip.turned(Math.min(time, v.spinLeft) - v.spinSaid);
    }

    /** His arm goes up, and round with what it holds. */
    static void grip(PoseContext c) {
        View v = VIEWS.get(c.player.getId());
        if (v == null || v.spinAt < 0) {
            return;
        }
        double time = c.player.level().getGameTime() + (double) c.pt;
        float w = gripped(v, time);
        if (w <= 0.0F) {
            return;
        }
        c.forceM = true;
        v.hand = c.pointAlong(true, SpinGrip.arm(angle(v, time)), w, SpinGrip.ARM).scale(c.player.getScale());
        v.handAt = time;
    }

    /**
     * Draws who is swung round at the end of the arm that swings it (the feet in the hand, the head outward), not where the last
     * word of the server left it: called before the game turns the body its own way ({@code LivingEntityRendererMixin}).
     *
     * @param at where the body is drawn
     */
    public static void held(LivingEntity entity, PoseStack poseStack, Vec3 at, float pt) {
        for (Map.Entry<Integer, View> e : VIEWS.entrySet()) {
            View v = e.getValue();
            if (v.spinAt != entity.getId() || !(entity.level().getEntity(e.getKey()) instanceof AbstractClientPlayer player)) {
                continue;
            }
            double time = entity.level().getGameTime() + (double) pt;
            float w = gripped(v, time);
            if (w <= 0.0F) {
                continue;
            }
            double angle = angle(v, time);
            Vec3 feet = player.getPosition(pt);
            // (his own body may not be drawn, in his own eyes: then where the hand would be)
            Vec3 hand = time - v.handAt < 2.0 && time >= v.handAt - 1.0 ? feet.add(v.hand).add(SpinGrip.arm(angle)
                    .subtract(SpinGrip.arm(angle(v, v.handAt))).scale(SpinGrip.ARM * player.getScale()))
                    : SpinGrip.hand(player, feet, Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot), angle);
            Vec3 way = SpinGrip.along(angle);
            Minecraft mc = Minecraft.getInstance();
            if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
                // in his own eyes: at the fist he sees before him (firstPerson), and level, or it would pass above his sight
                Vec3 look = player.getViewVector(pt);
                Vec3 right = new Vec3(-Mth.cos(player.getViewYRot(pt) * Mth.DEG_TO_RAD), 0.0, -Mth.sin(player.getViewYRot(pt) * Mth.DEG_TO_RAD));
                Vec3 up = right.cross(look);
                double side = player.getMainArm() == HumanoidArm.RIGHT ? OWN_SIDE : -OWN_SIDE;
                hand = player.getEyePosition(pt).add(look.scale(OWN_FAR)).add(right.scale(side)).add(up.scale(OWN_UP));
                way = new Vec3(Math.cos(angle), 0.12, Math.sin(angle)).normalize();
            }
            float size = Math.max(0.01F, entity.getScale());
            // (a little of it is behind the fist: he holds it by its ankles)
            Vec3 to = hand.subtract(way.scale(0.06 * size)).subtract(at).scale(w / size);
            poseStack.translate(to.x, to.y, to.z);
            Quaternionf turn = new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, (float) way.x, (float) way.y, (float) way.z);
            poseStack.mulPose(new Quaternionf().slerp(turn, w));
            return;
        }
    }

    // ---- his full potential (3.44): it is light all round him ----

    private static final int[][] ROUND = {{0, 0}, {10, 0}, {-10, 0}, {0, 10}, {0, -10}};

    /** Real light, in this client's world alone: in the air at him and round him, and moved along with him. */
    private static void shine(ClientLevel level, AbstractClientPlayer player, View v) {
        if (!v.lights.isEmpty() && player.position().distanceToSqr(v.litAt) < 9.0 && player.tickCount % 40 != 0) {
            return;
        }
        List<BlockPos> next = new ArrayList<>();
        for (int[] off : ROUND) {
            BlockPos at = player.blockPosition().offset(off[0], 1, off[1]);
            for (int up = 0; up < 7; up++, at = at.above()) {
                if (level.hasChunkAt(at) && (level.getBlockState(at).isAir() || v.lights.contains(at))) {
                    next.add(at);
                    break;
                }
            }
        }
        for (BlockPos old : v.lights) {
            if (!next.contains(old)) {
                darken(level, old);
            }
        }
        for (BlockPos at : next) {
            if (level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), Block.UPDATE_CLIENTS);
            }
        }
        v.lights.clear();
        v.lights.addAll(next);
        v.litAt = player.position();
    }

    private static void darken(ClientLevel level, BlockPos at) {
        if (level.hasChunkAt(at) && level.getBlockState(at).is(Blocks.LIGHT)) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void darken(ClientLevel level, View v) {
        v.lights.forEach(at -> darken(level, at));
        v.lights.clear();
    }

    /** Sparks of the sun that rise from him. */
    private static void sparks(ClientLevel level, AbstractClientPlayer player, boolean ownEyes) {
        if (ownEyes || player.isInvisible() || player.tickCount % 2 != 0 || EnhancedClientConfig.reducedMotion() && player.tickCount % 4 != 0) {
            return;
        }
        RandomSource r = level.random;
        float a = r.nextFloat() * Mth.TWO_PI;
        double out = 0.5 + 0.6 * r.nextDouble();
        level.addParticle(player.tickCount % 3 != 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, player.getX() + Mth.cos(a) * out,
                player.getY() + 2.0 * r.nextDouble(), player.getZ() + Mth.sin(a) * out, 0.0, 0.03 + 0.05 * r.nextDouble(), 0.0);
    }

    /** Whether his look burns now. */
    static boolean gazing(Player player) {
        View v = VIEWS.get(player.getId());
        return v != null && player.level().getGameTime() - v.gazeSaid < GAZE_FRESH;
    }

    /** Whom his look rests on now, or null. */
    @Nullable
    static Entity gazedAt(Player player) {
        return gazing(player) ? player.level().getEntity(VIEWS.get(player.getId()).gazeAt) : null;
    }

    // ---- every tick ----

    static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            return;
        }
        SentryFx.tick(level);
        VIEWS.entrySet().removeIf(e -> {
            if (level.getEntity(e.getKey()) != null) {
                return false;
            }
            darken(level, e.getValue());
            return true;
        });
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            boolean dark = data.isVoid();
            if (data.fullPotential() && player.isAlive() && !player.isSpectator()) {
                shine(level, player, VIEWS.computeIfAbsent(player.getId(), id -> new View()));
                sparks(level, player, player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson());
            } else {
                View v = VIEWS.get(player.getId());
                if (v != null && !v.lights.isEmpty()) {
                    darken(level, v);
                }
            }
            if (gazing(player)) {
                smoulder(level, player, gazedAt(player), dark);
            }
            if (dark) {
                shadows(level, player, player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson());
            } else if (data.power() == Power.SENTRY && data.flying() && player.getDeltaMovement().lengthSqr() > 0.3) {
                trail(level, player);
            }
        }
        for (View v : VIEWS.values()) {
            // (3.44: it is held by its feet: its legs do not walk on in the air)
            if (gripped(v, level.getGameTime()) > 0.0F && level.getEntity(v.spinAt) instanceof LivingEntity swung) {
                swung.walkAnimation.setSpeed(0.0F);
            }
        }
        LocalPlayer me = mc.player;
        if (me != null && me.isAlive()) {
            turn(level, me);
        }
    }

    /** What burns under his look: great flames on whom he looks at and on the ground round it, or the Void's black smoke. */
    private static void smoulder(ClientLevel level, AbstractClientPlayer player, @Nullable Entity target, boolean dark) {
        RandomSource r = level.random;
        boolean less = EnhancedClientConfig.reducedMotion();
        double wide = Powers.get(player).fullPotential() ? 9.0 : 3.2; // (3.44: at his full potential the whole land burns)
        if (target != null) {
            for (int i = 0; i < (less ? 1 : dark ? 3 : 6); i++) {
                ParticleOptions what = dark ? i == 0 ? ParticleTypes.SQUID_INK : ParticleTypes.LARGE_SMOKE
                        : i == 0 ? ParticleTypes.LAVA : i == 1 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME;
                level.addParticle(what, target.getRandomX(0.6), target.getRandomY(), target.getRandomZ(0.6),
                        r.nextGaussian() * 0.02, 0.03 + 0.04 * r.nextDouble(), r.nextGaussian() * 0.02);
            }
        }
        if (dark) {
            return;
        }
        Vec3 at;
        if (target != null) {
            at = target.position();
        } else {
            Vec3 eyes = player.getEyePosition();
            HitResult hit = level.clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(SentryAbilities.GAZE_RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            if (hit.getType() != HitResult.Type.BLOCK) {
                return;
            }
            at = hit.getLocation();
        }
        // (a fire as high as a man, all over the ground that melts)
        for (int i = 0; i < (less ? 4 : wide > 4.0 ? 50 : 16); i++) {
            float a = r.nextFloat() * Mth.TWO_PI;
            double out = wide * Math.sqrt(r.nextDouble());
            level.addParticle(i % 8 == 0 ? ParticleTypes.LAVA : i % 8 == 1 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.FLAME,
                    at.x + Mth.cos(a) * out, at.y + 0.1 + 0.4 * r.nextDouble(), at.z + Mth.sin(a) * out,
                    -Mth.cos(a) * 0.02, 0.06 + 0.16 * r.nextDouble() * (1.0 - out / (wide * 1.4)), -Mth.sin(a) * 0.02);
        }
    }

    /** The shadows that pour off the Void where it stands (3.40: none as it flies or runs, they hung behind it like a black tail). */
    private static void shadows(ClientLevel level, AbstractClientPlayer player, boolean ownEyes) {
        if (player.getPosition(1.0F).distanceToSqr(player.xo, player.yo, player.zo) > 0.003) {
            return;
        }
        RandomSource r = level.random;
        if (ownEyes || EnhancedClientConfig.reducedMotion() ? player.tickCount % 3 != 0 : player.tickCount % 3 == 2) {
            return;
        }
        float a = r.nextFloat() * Mth.TWO_PI;
        double out = 0.7 + 0.5 * r.nextDouble();
        double y = player.getY() + (ownEyes ? 0.2 : 1.3) * r.nextDouble();
        level.addParticle(!ownEyes && player.tickCount % 3 == 0 ? ParticleTypes.SQUID_INK : ParticleTypes.SMOKE, player.getX() + Mth.cos(a) * out, y,
                player.getZ() + Mth.sin(a) * out, -Mth.sin(a) * 0.04, 0.02, Mth.cos(a) * 0.04);
    }

    /** A little sunlight left behind him as he flies. */
    private static void trail(ClientLevel level, AbstractClientPlayer player) {
        Vec3 v = player.getDeltaMovement();
        RandomSource r = level.random;
        for (int i = 0; i < 2; i++) {
            Vec3 at = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0).subtract(v.scale(0.6 + r.nextDouble()));
            level.addParticle(ParticleTypes.END_ROD, at.x + r.nextGaussian() * 0.2, at.y + r.nextGaussian() * 0.2, at.z + r.nextGaussian() * 0.2,
                    v.x * 0.1, v.y * 0.1, v.z * 0.1);
        }
    }

    /** His own eyes turn to whom he punches, and the Void turns them to whom it goes for. */
    private static void turn(ClientLevel level, LocalPlayer me) {
        View v = VIEWS.get(me.getId());
        if (v == null) {
            return;
        }
        boolean punching = v.punchAt >= 0 && level.getGameTime() - v.punchSaid < PUNCH_LONGEST;
        Entity target = punching ? level.getEntity(v.punchAt) : Powers.get(me).isVoid() ? level.getEntity(v.voidAt) : null;
        if (target == null) {
            return;
        }
        Vec3 d = target.getBoundingBox().getCenter().subtract(me.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        me.setYRot(me.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - me.getYRot()), -TURN, TURN));
        me.setXRot(me.getXRot() + Mth.clamp(pitch - me.getXRot(), -TURN, TURN));
    }

    static void clear() {
        VIEWS.clear();
        SentryFx.clear();
    }

    // ---- the eyes ----

    /** The masks of his eyes, made on first use: gold for his look, and the white eyes of each of the Void's skins. */
    private static final Map<String, RenderType> MASKS = new HashMap<>();

    @Nullable
    static RenderType eyes(AbstractClientPlayer player, PowerData data) {
        String mask = data.isVoid() ? "comics".equals(Powers.variant(player).id()) ? "sentry_void_eyes_comics" : "sentry_void_eyes_mcu"
                : gazing(player) ? "sentry_eyes" : null;
        return mask == null ? null : MASKS.computeIfAbsent(mask, name -> RenderType.eyes(Enhanced.id("textures/entity/" + name + ".png")));
    }

    // ---- first person ----

    static void firstPerson(HeroAnimState s, FirstPersonArms.Offset m, FirstPersonArms.Offset o) {
        for (HeroAnimState.Slot slot : s.slots) {
            if (!slot.active || slot.weight <= 0.001F) {
                continue;
            }
            float g = slot.weight;
            switch (slot.id) {
                case SENTRY_STRIKE -> {
                    float up = step(1.0F, 3.5F, slot.t);
                    m.add(g, -0.16F * up, -0.22F * (1.0F - up) + 0.42F * up, 0.34F * up, -50 * up, 8, 0);
                }
                case SENTRY_SMASH -> {
                    float down = step(1.0F, 3.5F, slot.t);
                    float dy = 0.5F * (1.0F - down) - 0.04F * down;
                    m.add(g, -0.24F, dy, 0.24F * down, -70 + 62 * down, 14, 0);
                    o.add(g, -0.24F, dy, 0.24F * down, -70 + 62 * down, 14, 0);
                }
                case SENTRY_SPIN -> {
                    float up = step(1.0F, 6.0F, slot.t) * (1.0F - step(42.0F, 45.0F, slot.t));
                    float a = slot.t * (0.45F + slot.t * 0.012F);
                    // (3.44: the fist stays before him, with the enemy's feet in it, and only sways with the pull)
                    m.add(g, -0.1F * up + 0.02F * up * Mth.cos(a), 0.5F * up, 0.02F * up * Mth.sin(a), 8 * up, 0, 3 * up * Mth.sin(a));
                }
                case SENTRY_BEAM -> {
                    float in = step(0.0F, 3.0F, slot.t);
                    float kick = in * 0.03F * Mth.sin(slot.t * 3.1F);
                    m.add(g, -0.2F * in, 0.12F * in + kick, -0.16F * in, 4 * in, 12 * in, 0);
                    o.add(g, -0.2F * in, 0.12F * in - kick, -0.16F * in, 4 * in, 12 * in, 0);
                }
                case SENTRY_VOID -> {
                    float in = step(0.0F, 5.0F, slot.t) * (1.0F - step(16.0F, 20.0F, slot.t));
                    float open = step(16.0F, 20.0F, slot.t);
                    m.add(g, -0.2F * in + 0.3F * open, 0.3F * in + 0.1F * open, -0.1F * in, -50 * in - 20 * open, 20 * in - 30 * open, 0);
                    o.add(g, -0.2F * in + 0.3F * open, 0.3F * in + 0.1F * open, -0.1F * in, -50 * in - 20 * open, 20 * in - 30 * open, 0);
                }
                default -> {
                }
            }
        }
    }

    /** A smooth step from {@code a} to {@code b}. */
    private static float step(float a, float b, float t) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    // ---- the HUD ----

    @Nullable
    static Component hudStatus(LocalPlayer player, PowerData data, int ability, long now) {
        if (ability == 1 && gazing(player) && !data.isVoid()) {
            return Component.translatable("hud.enhanced.on").withStyle(ChatFormatting.GREEN);
        }
        return PowerHud.cooldown(data, ability, now);
    }
}
