package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.ability.MindLink;
import com.kolodkingal.enhanced.ability.MjolnirPin;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.sentry.SentryAbilities.Punch;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Void inside the Sentry (3.37). Every use of a power fills his meter a little ({@link #use}), from 0 to {@link #FULL}. A
 * little of it drains away again soon; the fuller it is, the longer it stays ({@link #drain}). When it is full the Void takes
 * him for {@link #TICKS}: his own keys do nothing ({@code AbilityHandler}, {@code XavierEvents}, and his own client), and the
 * Void moves him and attacks everything round him ({@link #rampage}): it flies at the nearest creature, looks it to ashes from
 * afar, beats it, and now and then smashes it down out of the sky or hurls it away. Then the meter is empty and he is himself.
 *
 * <p>The meter and what is left of the Void are saved with him ({@code PowerData.VoidMeter}); his death ends both.
 */
public final class SentryVoid {
    public static final int FULL = 300;
    /** Ten minutes. */
    public static final int TICKS = 10 * 60 * 20;

    /** Up to here it drains soon and fast, up to {@link #MUCH} slowly, and over it hardly at all. */
    public static final int LITTLE = 100;
    public static final int MUCH = 200;
    /** How long he must leave his powers alone before it drains (ticks), by how full it is. */
    static final int LITTLE_WAIT = 100;
    static final int SOME_WAIT = 600;
    static final int MUCH_WAIT = 2400;
    /** And how much drains in a tick then: 2 in a second, 1 in three seconds, 1 in ten. */
    static final float LITTLE_DRAIN = 0.1F;
    static final float SOME_DRAIN = 1.0F / 60.0F;
    static final float MUCH_DRAIN = 1.0F / 200.0F;

    // ---- how the Void fights ----
    /** How long its coming takes, before it moves him (ticks). */
    private static final int COMING = 36;
    public static final double SEES = 32.0;
    private static final double REACH = 3.4;
    private static final double SPEED = 0.95;
    private static final int BLOW_EVERY = 12;
    private static final int GAZE_EVERY = 14;
    private static final int PUNCH_EVERY = 160;
    private static final int HOLD_EVERY = 240;
    private static final int HOLD_TICKS = 24;
    /** So long without getting nearer, he tries over the wall; and after this many tries, another enemy. */
    private static final int STUCK_TICKS = 16;
    private static final int STUCK_TRIES = 4;

    private static final class State {
        long lastUse = Long.MIN_VALUE;

        @Nullable
        LivingEntity target;
        /** An enemy he could not get to, left alone until then. */
        int leaveId = -1;
        long leaveUntil;
        int look = Integer.MIN_VALUE;
        long nextBlow;
        long nextGaze;
        long nextPunch;
        long nextHold;
        /** The game time he throws what he holds, or 0. */
        long hurlAt;
        double nearest = Double.MAX_VALUE;
        int stuck;
        int tries;
        int climb;
        Vec3 roam = Vec3.ZERO;
        long roamUntil;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    /** Whether the meter is his at all: the Sentry, or a custom hero with it (not who only borrows his powers). */
    public static boolean carries(PowerData data) {
        return (data.power() == Power.SENTRY || data.power() == Power.CUSTOM) && data.has(HeroAbility.SENTRY_VOID);
    }

    /** Whether the Void has this player now. */
    public static boolean has(Player player) {
        return Powers.get(player).isVoid();
    }

    // ---- the meter ----

    /** He used a power: the meter rises by {@code cost}, and when it is full the Void takes him. */
    public static void use(ServerPlayer player, PowerData data, float cost) {
        if (!carries(data) || data.isVoid()) {
            return;
        }
        long now = player.level().getGameTime();
        state(player).lastUse = now;
        float level = Math.min(FULL, data.voidLevel() + cost);
        data.setVoid(level, 0, now);
        if (level >= FULL) {
            begin(player, data);
        }
    }

    /** Sets the meter (the tests and the picture tour); full, the Void takes him. */
    public static void setLevel(ServerPlayer player, PowerData data, float level) {
        state(player).lastUse = player.level().getGameTime();
        data.setVoid(Mth.clamp(level, 0.0F, FULL), 0, player.level().getGameTime());
        if (level >= FULL) {
            begin(player, data);
        }
    }

    /** What drains of a meter this full in a tick, so long after his last use of a power. */
    public static float drain(float level, long since) {
        if (level > MUCH) {
            return since >= MUCH_WAIT ? MUCH_DRAIN : 0.0F;
        }
        if (level > LITTLE) {
            return since >= SOME_WAIT ? SOME_DRAIN : 0.0F;
        }
        return since >= LITTLE_WAIT ? LITTLE_DRAIN : 0.0F;
    }

    static void tick(ServerPlayer player, PowerData data) {
        if (!carries(data)) {
            return;
        }
        long now = player.level().getGameTime();
        if (data.isVoid()) {
            int left = data.voidTicks() - 1;
            if (left <= 0) {
                end(player, data);
                return;
            }
            data.setVoid(FULL, left, now);
            if (player.isAlive() && !player.isSpectator()) {
                rampage(player, data, state(player), now);
            }
            return;
        }
        float level = data.voidLevel();
        if (level <= 0.0F) {
            return;
        }
        State state = state(player);
        if (state.lastUse == Long.MIN_VALUE || state.lastUse > now) {
            state.lastUse = now;
        }
        float drain = drain(level, now - state.lastUse);
        if (drain > 0.0F) {
            data.setVoid(Math.max(0.0F, level - drain), 0, now);
        }
    }

    /** Who does not carry the meter (any more) has none. */
    static void everyPlayerTick(ServerPlayer player, PowerData data) {
        if ((data.voidLevel() > 0.0F || data.isVoid()) && !carries(data)) {
            data.setVoid(0.0F, 0, 0L);
            forget(player.getUUID());
        }
    }

    // ---- the Void comes and goes ----

    private static void begin(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        SentryAbilities.endGaze(player);
        Telekinesis.release(player, false);
        player.stopUsingItem();
        player.closeContainer();
        if (player.isSleeping()) {
            player.stopSleeping();
        }
        player.stopRiding();
        STATES.put(player.getUUID(), new State());
        State state = state(player);
        state.nextPunch = now + 60;
        state.nextHold = now + 120;
        data.setVoid(FULL, TICKS, now);
        SentryAbilities.fx(player, SentryFxPayload.VOID_COMES, -1, player.position());
        SentryAbilities.sound(player, SoundEvents.WITHER_SPAWN, 0.8F, 0.6F);
        SentryAbilities.sound(player, SoundEvents.WARDEN_ROAR, 1.2F, 0.6F);
        title(player, "message.enhanced.sentry.void_title", "message.enhanced.sentry.void_subtitle", ChatFormatting.DARK_GRAY);
    }

    private static void end(ServerPlayer player, PowerData data) {
        SentryAbilities.endGaze(player);
        Telekinesis.release(player, true);
        data.setVoid(0.0F, 0, player.level().getGameTime());
        forget(player.getUUID());
        SentryAbilities.softLanding(player);
        SentryAbilities.fx(player, SentryFxPayload.VOID_GOES, -1, player.position());
        SentryAbilities.sound(player, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.2F);
        title(player, "message.enhanced.sentry.back_title", "message.enhanced.sentry.back_subtitle", ChatFormatting.YELLOW);
    }

    private static void title(ServerPlayer player, String title, String subtitle, ChatFormatting color) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 16));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(title).withStyle(color, ChatFormatting.BOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(subtitle).withStyle(ChatFormatting.GRAY)));
    }

    // ---- the rampage ----

    /** One tick of the Void in his body. */
    private static void rampage(ServerPlayer player, PowerData data, State state, long now) {
        if (Telekinesis.isHeld(player) || MjolnirPin.isPinned(player) || MindLink.isHost(player) || player.hasEffect(ModEffects.ENTOMBED)
                || player.hasEffect(ModEffects.FROZEN) || player.hasEffect(ModEffects.RING_BOUND) || player.hasEffect(ModEffects.SPELLBOUND)) {
            SentryAbilities.endGaze(player);
            return; // (something stronger holds the body)
        }
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.mayFly() && !player.getAbilities().flying) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        SentryAbilities.softLanding(player);
        if (SentryAbilities.punch(player) != Punch.NONE) {
            return; // (the Flying Punch moves him)
        }
        if (data.voidTicks() > TICKS - COMING) {
            steer(player, Vec3.ZERO); // (it comes over him where he stands, for all to see)
            return;
        }
        LivingEntity target = target(player, state, now);
        lookAt(player, state, target);
        if (target == null) {
            roam(player, state, now);
            return;
        }
        Vec3 to = Shelters.middle(target).subtract(Shelters.middle(player));
        double distance = to.length() - target.getBbWidth() * 0.5;
        boolean sees = player.hasLineOfSight(target);
        if (state.hurlAt > 0L) {
            hurl(player, state, now);
        } else if (sees && data.has(HeroAbility.SENTRY_TELEKINESIS) && now >= state.nextHold && distance > 4.0 && distance < 14.0
                && Telekinesis.canLift(player, target, Telekinesis.Mode.SENTRY) && !Shelters.stops(player, target, 0.0F)) {
            state.nextHold = now + HOLD_EVERY;
            state.hurlAt = now + HOLD_TICKS;
            Telekinesis.hold(player, target, Telekinesis.Mode.SENTRY);
        }
        if (Telekinesis.holds(player, target)) {
            steer(player, Vec3.ZERO);
            return;
        }
        if (sees && data.has(HeroAbility.SENTRY_PUNCH) && now >= state.nextPunch && distance < 12.0) {
            state.nextPunch = now + PUNCH_EVERY;
            SentryAbilities.startPunch(player, target);
            return;
        }
        if (distance <= REACH) {
            state.stuck = 0;
            state.tries = 0;
            state.climb = 0;
            state.nearest = Double.MAX_VALUE;
            steer(player, to.scale(0.08));
            if (now >= state.nextBlow) {
                state.nextBlow = now + BLOW_EVERY;
                strike(player, target);
            }
            return;
        }
        if (sees && data.has(HeroAbility.SENTRY_GAZE) && now >= state.nextGaze) {
            state.nextGaze = now + GAZE_EVERY;
            SentryAbilities.fx(player, SentryFxPayload.GAZE, target.getId(), player.getEyePosition());
            SentryAbilities.burn(player, target);
        }
        chase(player, state, target, to, distance, now);
    }

    /** A blow of his fist, that throws it. */
    private static void strike(ServerPlayer player, LivingEntity target) {
        player.swing(InteractionHand.MAIN_HAND, true);
        SentryAbilities.fx(player, SentryFxPayload.VOID_BLOW, target.getId(), Shelters.middle(target));
        SentryAbilities.sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.6F);
        if (SentryAbilities.blow(player, target, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
            StonePowers.shove(target, player.position(), 1.4, 0.35, player);
        }
    }

    /** Throws what he holds, where he looks. */
    private static void hurl(ServerPlayer player, State state, long now) {
        if (!Telekinesis.isHolding(player)) {
            state.hurlAt = 0L;
        } else if (now >= state.hurlAt) {
            state.hurlAt = 0L;
            player.setShiftKeyDown(false); // (Sneak would put it down)
            Telekinesis.press(player, Telekinesis.Mode.SENTRY, false);
        }
    }

    /** He goes for it, over what stands in the way; what he cannot get to he leaves. */
    private static void chase(ServerPlayer player, State state, LivingEntity target, Vec3 to, double distance, long now) {
        if (distance < state.nearest - 0.25) {
            state.nearest = distance;
            state.stuck = 0;
        } else if (++state.stuck > STUCK_TICKS) {
            state.stuck = 0;
            state.nearest = distance;
            state.climb = STUCK_TICKS;
            if (++state.tries > STUCK_TRIES) {
                state.leaveId = target.getId();
                state.leaveUntil = now + 200;
                state.target = null;
                state.tries = 0;
            }
        }
        Vec3 way = to.normalize();
        if (state.climb > 0) {
            state.climb--;
            way = new Vec3(way.x * 0.35, 1.0, way.z * 0.35).normalize();
        }
        steer(player, way.scale(Math.min(SPEED, Math.max(0.25, distance * 0.25))));
    }

    /** Nothing in sight: he drifts over the land and looks for something. */
    private static void roam(ServerPlayer player, State state, long now) {
        if (now >= state.roamUntil || player.horizontalCollision) {
            float yaw = player.getRandom().nextFloat() * Mth.TWO_PI;
            state.roam = new Vec3(Mth.cos(yaw), 0.0, Mth.sin(yaw));
            state.roamUntil = now + 60 + player.getRandom().nextInt(60);
        }
        BlockPos at = player.blockPosition();
        int over = 0;
        while (over < 9 && player.level().getBlockState(at.below(over + 1)).isAir()) {
            over++;
        }
        steer(player, state.roam.scale(0.4).add(0.0, over < 4 ? 0.2 : over > 7 ? -0.2 : 0.0, 0.0));
    }

    /** Moves the body: through the air if it can fly, or else on foot with great leaps. */
    private static void steer(ServerPlayer player, Vec3 velocity) {
        if (!player.getAbilities().flying && !player.isInWater()) {
            Vec3 old = player.getDeltaMovement();
            double up = player.onGround() ? velocity.y > 0.25 || player.horizontalCollision ? 0.75 : 0.0 : old.y - 0.08;
            velocity = new Vec3(velocity.x * 0.6, up, velocity.z * 0.6);
        }
        SentryAbilities.move(player, velocity);
    }

    /** The enemy he goes for: the one he has, or the nearest creature round him (one he sees before one he does not). */
    @Nullable
    private static LivingEntity target(ServerPlayer player, State state, long now) {
        LivingEntity old = state.target;
        if (old != null && old.isAlive() && old.level() == player.level() && old.distanceTo(player) <= SEES + 8.0
                && SentryAbilities.victim(player, old)) {
            return old;
        }
        state.target = null;
        state.nearest = Double.MAX_VALUE;
        state.stuck = 0;
        state.tries = 0;
        if (now % 5 != 0) {
            return null;
        }
        double best = Double.MAX_VALUE;
        for (LivingEntity e : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SEES),
                e -> SentryAbilities.victim(player, e) && (e.getId() != state.leaveId || now >= state.leaveUntil))) {
            double d = e.distanceTo(player) + (player.hasLineOfSight(e) ? 0.0 : SEES);
            if (d < best) {
                best = d;
                state.target = e;
            }
        }
        return state.target;
    }

    /** Turns him to it: here, and (told) in his own eyes. */
    private static void lookAt(ServerPlayer player, State state, @Nullable LivingEntity target) {
        int id = target == null ? -1 : target.getId();
        if (id != state.look || player.tickCount % 20 == 0) {
            state.look = id;
            SentryAbilities.fx(player, SentryFxPayload.VOID_LOOKS, id, player.position());
        }
        if (target != null) {
            Vec3 d = Shelters.middle(target).subtract(player.getEyePosition());
            float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
            player.setYRot(yaw);
            player.setXRot((float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG));
            player.setYHeadRot(yaw);
        }
    }

    // ---- his life ----

    /** His death ends the Void, and empties the meter. */
    static void onDeath(ServerPlayer player) {
        PowerData data = Powers.get(player);
        if (data.voidLevel() > 0.0F || data.isVoid()) {
            data.setVoid(0.0F, 0, 0L);
        }
        forget(player.getUUID());
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    static void clear() {
        STATES.clear();
    }

    private SentryVoid() {
    }
}
