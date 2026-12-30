package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.PowerHud;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.sentry.SentryAbilities;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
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
    }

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
            }
            default -> SentryFx.add(level, p);
        }
        GestureId gesture = SentryGestures.gestureOf(p.kind());
        if (p.kind() == SentryFxPayload.BEAM) {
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
        VIEWS.keySet().removeIf(id -> level.getEntity(id) == null);
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            boolean dark = data.isVoid();
            if (gazing(player)) {
                smoulder(level, player, gazedAt(player), dark);
            }
            if (dark) {
                shadows(level, player, player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson());
            } else if (data.power() == Power.SENTRY && data.flying() && player.getDeltaMovement().lengthSqr() > 0.3) {
                trail(level, player);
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
        for (int i = 0; i < (less ? 4 : 16); i++) {
            float a = r.nextFloat() * Mth.TWO_PI;
            double out = 3.2 * Math.sqrt(r.nextDouble());
            level.addParticle(i % 8 == 0 ? ParticleTypes.LAVA : i % 8 == 1 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.FLAME,
                    at.x + Mth.cos(a) * out, at.y + 0.1 + 0.4 * r.nextDouble(), at.z + Mth.sin(a) * out,
                    -Mth.cos(a) * 0.02, 0.06 + 0.16 * r.nextDouble() * (1.0 - out / 4.5), -Mth.sin(a) * 0.02);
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
                    m.add(g, -0.2F * up + 0.14F * up * Mth.cos(a), 0.34F * up, 0.16F * up * Mth.sin(a), -78 * up, 14 * up * Mth.sin(a), 0);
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
