package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.FireStops;
import com.kolodkingal.enhanced.ability.MjolnirPin;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.mixin.ServerGamePacketListenerImplAccessor;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModTags;
import com.kolodkingal.enhanced.spellbook.WitchLevels;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Sentry (3.37), server side:
 * <ul>
 * <li>R, held, the Sun Gaze: there is no beam; whatever he looks at is hurt and burns;</li>
 * <li>G, his flight, the fastest there is;</li>
 * <li>V, telekinesis: the thing simply rises ({@link Telekinesis.Mode#SENTRY});</li>
 * <li>B, the Flying Punch: he flies at the enemy, one blow sends it up into the sky, he is behind it there, and another
 * smashes it into the ground;</li>
 * <li>N is empty.</li>
 * </ul>
 * Immense strength and a skin as hard as netherite ({@link #applyBody}); what does nothing to him, what breaks on him and what
 * his blows reach is {@link SentryEvents}'. Every use of a power fills the Void's meter ({@link SentryVoid}). Numbers are
 * constants (no config section).
 */
public final class SentryAbilities {
    // ---- the body ----
    private static final ResourceLocation BODY_STRENGTH = Enhanced.id("sentry_strength");
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("sentry_armor");
    private static final ResourceLocation BODY_TOUGHNESS = Enhanced.id("sentry_toughness");
    private static final ResourceLocation BODY_STEADY = Enhanced.id("sentry_steady");
    /** More than the Thing's (8) and the Hulk's (7). */
    public static final double STRENGTH = 12.0;
    /** A full suit of netherite: 3 + 8 + 6 + 3, 3 of toughness and a tenth of steadiness a piece. */
    public static final double ARMOR = 20.0;
    public static final double TOUGHNESS = 12.0;
    public static final double STEADY = 0.4;
    /** Thor flies at 0.11. */
    public static final float FLIGHT_SPEED = 0.18F;

    // ---- R: the gaze ----
    public static final double GAZE_RANGE = 40.0;
    /** The look must rest on the enemy; it hurts it once in this many ticks. */
    public static final int GAZE_EVERY = 10;
    public static final float GAZE_DAMAGE = 4.0F;
    public static final int GAZE_FIRE = 6;
    public static final int GAZE_LONGEST = 200;
    public static final int GAZE_REST = 40;
    /** The ticks between the words to the clients that he still looks. */
    static final int GAZE_KEEP = 5;

    // ---- B: the punch ----
    public static final double PUNCH_RANGE = 16.0;
    public static final double PUNCH_ARM = 2.6;
    public static final int PUNCH_REST = 80;
    private static final double DASH_SPEED = 1.8;
    /** The ticks his own computer may take to do and tell what it was told. */
    private static final int DASH_LAG = 5;
    /** The longest he flies at the enemy, and how long it rises. */
    public static final int DASH_TICKS = 20;
    public static final int RISE_TICKS = 14;
    /** The longest the enemy falls before the blow is over. */
    public static final int FALL_TICKS = 40;
    public static final float STRIKE_DAMAGE = 10.0F;
    public static final float SMASH_DAMAGE = 12.0F;
    public static final float GROUND_DAMAGE = 14.0F;
    /** What the crash does to who stands near it. */
    public static final float CRASH_DAMAGE = 8.0F;
    public static final double CRASH_RADIUS = 4.5;
    /** No fall hurts him so long after a punch. */
    private static final int SOFT_LANDING = 100;

    // ---- what a use costs him on the Void's meter ----
    static final float GAZE_COST = 0.25F; // (a tick)
    static final float HOLD_COST = 8.0F;
    static final float PUNCH_COST = 20.0F;
    static final float FLIGHT_COST = 2.0F;

    /** The parts of the Flying Punch. */
    public enum Punch { NONE, DASH, RISE, FALL }

    private static final class State {
        /** The game time his gaze began, or -1. */
        long gazing = -1L;
        long gazeSaid = Long.MIN_VALUE;
        int gazeAt = -1;

        Punch punch = Punch.NONE;
        int punchTicks;
        @Nullable
        LivingEntity target;
        /** How far he has still to be told to fly at it, and for how many ticks he has been told it all. */
        double dashLeft;
        int dashLate;
        /** The way he struck it, level. */
        Vec3 way = Vec3.ZERO;
        long softUntil = Long.MIN_VALUE;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    // ---- input ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            if (ability == 1) {
                stopGaze(player, data, true);
            }
            return;
        }
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> startGaze(player, data);
            case 2 -> {
                PowerTicker.toggleFlight(player);
                if (player.getAbilities().flying) {
                    SentryVoid.use(player, data, FLIGHT_COST);
                }
            }
            case 3 -> hold(player, data, alt);
            case 4 -> punch(player, data);
            default -> {
            }
        }
    }

    /** V: his telekinesis; what it takes hold of costs him. */
    private static void hold(ServerPlayer player, PowerData data, boolean alt) {
        if (!data.has(HeroAbility.SENTRY_TELEKINESIS)) {
            return;
        }
        boolean held = Telekinesis.isHolding(player);
        Telekinesis.press(player, Telekinesis.Mode.SENTRY, alt);
        if (!held && Telekinesis.isHolding(player)) {
            SentryVoid.use(player, data, HOLD_COST);
        }
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        State state = STATES.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (state.gazing >= 0L) {
            gaze(player, data, state);
        }
        if (state.punch != Punch.NONE) {
            punching(player, data, state);
        }
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean body = data.has(HeroAbility.SENTRY_BODY);
        double k = body ? data.bodyScale(HeroAbility.SENTRY_BODY) : 0.0;
        setModifier(player, Attributes.ATTACK_DAMAGE, BODY_STRENGTH, STRENGTH * k, body);
        setModifier(player, Attributes.ARMOR, BODY_ARMOR, ARMOR * k, body);
        setModifier(player, Attributes.ARMOR_TOUGHNESS, BODY_TOUGHNESS, TOUGHNESS * k, body);
        setModifier(player, Attributes.KNOCKBACK_RESISTANCE, BODY_STEADY, STEADY * k, body);
    }

    private static void setModifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier old = instance.getModifier(id);
        if (!present) {
            if (old != null) {
                instance.removeModifier(id);
            }
        } else if (old == null || old.amount() != amount) {
            instance.removeModifier(id);
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    static boolean victim(ServerPlayer player, Entity e) {
        return e instanceof LivingEntity living && living != player && living.isAlive() && !living.isSpectator()
                && AreaTargets.mayHurt(player, living, true);
    }

    // ---- R: the Sun Gaze ----

    private static void startGaze(ServerPlayer player, PowerData data) {
        State state = state(player);
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.SENTRY_GAZE) || state.gazing >= 0L || !data.isReady(HeroAbility.SENTRY_GAZE, now)) {
            return;
        }
        state.gazing = now;
        state.gazeSaid = Long.MIN_VALUE;
        sound(player, SoundEvents.FIRECHARGE_USE, 0.7F, 0.6F);
        gaze(player, data, state);
    }

    /** One tick of his look: whom it rests on burns. */
    private static void gaze(ServerPlayer player, PowerData data, State state) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.SENTRY_GAZE) || player.isSpectator() || !player.isAlive()) {
            stopGaze(player, data, false);
            return;
        }
        if (now - state.gazing >= GAZE_LONGEST) {
            stopGaze(player, data, true);
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.eyes_tired").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        EntityHitResult hit = Raycasts.entity(player, GAZE_RANGE, 0.35, e -> victim(player, e), 1.0F);
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
        long since = now - state.gazing;
        look(player, state, target, now);
        if (target != null && since % GAZE_EVERY == 0) {
            burn(player, target);
        }
        if (since % 20 == 0) {
            sound(player, SoundEvents.FIRE_AMBIENT, 0.8F, 0.6F);
        }
        SentryVoid.use(player, data, GAZE_COST);
    }

    /** Tells everyone near whom he looks at, when that changes and every few ticks. */
    private static void look(ServerPlayer player, State state, @Nullable LivingEntity target, long now) {
        int id = target == null ? -1 : target.getId();
        if (id != state.gazeAt || now - state.gazeSaid >= GAZE_KEEP || now < state.gazeSaid) {
            state.gazeAt = id;
            state.gazeSaid = now;
            fx(player, SentryFxPayload.GAZE, id, player.getEyePosition());
        }
    }

    /** His look burns {@code target}, unless a shield is between them. @return whether it was hurt */
    static boolean burn(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, player, eyes, Shelters.middle(target), 1.0F);
        if (wall != null) {
            WandaAbilities.pay(wall, player, GAZE_DAMAGE);
            return false;
        }
        if (FireStops.heldUp(target, eyes) || Shelters.stops(player, eyes, target, GAZE_DAMAGE)) {
            return false;
        }
        boolean landed = StonePowers.hurt(level, player, target, ModDamageTypes.SUN_GAZE, GAZE_DAMAGE, null);
        if (!SentryVoid.has(player)) {
            FireStops.burn(target, landed, GAZE_FIRE); // (no flame is black: the Void's look burns without one)
        }
        return landed;
    }

    /** The gaze ends; {@code rest}: his eyes rest a while. */
    static void stopGaze(ServerPlayer player, PowerData data, boolean rest) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.gazing < 0L) {
            return;
        }
        endGaze(player);
        if (rest) {
            data.startCooldown(HeroAbility.SENTRY_GAZE, player.level().getGameTime(), GAZE_REST);
        }
    }

    static void endGaze(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state != null && state.gazing >= 0L) {
            state.gazing = -1L;
            state.gazeAt = -1;
            fx(player, SentryFxPayload.GAZE_OFF, -1, player.getEyePosition());
        }
    }

    public static boolean gazing(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.gazing >= 0L;
    }

    // ---- B: the Flying Punch ----

    private static void punch(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.SENTRY_PUNCH) || !data.isReady(HeroAbility.SENTRY_PUNCH, now) || state(player).punch != Punch.NONE) {
            return;
        }
        EntityHitResult hit = Raycasts.entity(player, PUNCH_RANGE, 0.6, e -> victim(player, e), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.no_target").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        data.startCooldown(HeroAbility.SENTRY_PUNCH, now, PUNCH_REST);
        startPunch(player, target);
        SentryVoid.use(player, data, PUNCH_COST);
    }

    /** He goes for {@code target}. */
    static void startPunch(ServerPlayer player, LivingEntity target) {
        State state = state(player);
        state.punch = Punch.DASH;
        state.punchTicks = 0;
        state.target = target;
        state.softUntil = player.level().getGameTime() + SOFT_LANDING;
        if (player.mayFly() && !MjolnirPin.isPinned(player)) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        fx(player, SentryFxPayload.DASH, target.getId(), player.position());
        sound(player, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.0F, 0.8F);
    }

    public static Punch punch(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? Punch.NONE : state.punch;
    }

    /** Whether no fall hurts him now (a punch has just thrown him about, or the Void has). */
    static boolean landsSoftly(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && player.level().getGameTime() <= state.softUntil;
    }

    static void softLanding(ServerPlayer player) {
        state(player).softUntil = player.level().getGameTime() + SOFT_LANDING;
    }

    /** Whether a blow can send it up at all: no boss, nothing Mjolnir lies on, nothing rooted. */
    static boolean flies(LivingEntity target) {
        return !WitchLevels.isBoss(target) && !MjolnirPin.isPinned(target) && !target.getType().is(ModTags.BOSSES)
                && target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 1.0;
    }

    private static void punching(ServerPlayer player, PowerData data, State state) {
        LivingEntity target = state.target;
        if (target == null || !target.isAlive() || target.level() != player.level() || !player.isAlive()
                || !data.has(HeroAbility.SENTRY_PUNCH) || !victim(player, target)) {
            endPunch(player, state);
            return;
        }
        state.softUntil = player.level().getGameTime() + SOFT_LANDING;
        state.punchTicks++;
        switch (state.punch) {
            case DASH -> dash(player, state, target);
            case RISE -> rise(player, state, target);
            case FALL -> fall(player, state, target);
            default -> {
            }
        }
    }

    /** The blow is over (his own view is told to let go of the enemy). */
    private static void endPunch(ServerPlayer player, State state) {
        fx(player, SentryFxPayload.DASH, -1, player.position());
        state.punch = Punch.NONE;
        state.target = null;
        state.punchTicks = 0;
    }

    /** He flies at it, and his fist sends it backward up into the sky. */
    private static void dash(ServerPlayer player, State state, LivingEntity target) {
        Vec3 to = Shelters.middle(target).subtract(Shelters.middle(player));
        double reach = PUNCH_ARM + target.getBbWidth() * 0.5;
        Vec3 flat = to.multiply(1.0, 0.0, 1.0);
        if (state.punchTicks == 1) {
            state.dashLeft = to.length() - reach + 0.5;
            state.dashLate = 0;
            state.way = flat.lengthSqr() < 1.0E-4 ? player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : flat.normalize();
        }
        // (what he is told to do is seen here a few ticks later: so he is told to fly just as far as it was, and not on past it)
        boolean past = flat.dot(state.way) < 0.0;
        if (to.length() > reach && !past && state.punchTicks < DASH_TICKS) {
            double step = Math.min(DASH_SPEED, state.dashLeft);
            state.dashLeft -= step;
            if (state.dashLeft <= 0.0 && ++state.dashLate > DASH_LAG) {
                state.dashLeft = to.length() - reach + 0.5; // (it moved away: after it again)
                state.dashLate = 0;
            }
            move(player, to.normalize().scale(step));
            return;
        }
        move(player, Vec3.ZERO);
        if (to.length() > reach + 4.0) {
            endPunch(player, state); // (something held him back: the blow meets the air)
            return;
        }
        ServerLevel level = player.serverLevel();
        fx(player, SentryFxPayload.STRIKE, target.getId(), Shelters.middle(target));
        sound(player, SoundEvents.MACE_SMASH_AIR, 1.4F, 0.8F);
        boolean lifts = flies(target);
        if (!blow(player, target, lifts ? STRIKE_DAMAGE : STRIKE_DAMAGE + SMASH_DAMAGE + GROUND_DAMAGE)) {
            endPunch(player, state);
            return;
        }
        if (!lifts || !target.isAlive()) {
            endPunch(player, state);
            return;
        }
        if (target.isPassenger()) {
            target.stopRiding();
        }
        state.punch = Punch.RISE;
        state.punchTicks = 0;
        throwAt(target, rising(state, 0));
        if (!SentryVoid.has(player)) {
            level.sendParticles(ParticleTypes.GUST, target.getX(), target.getY() + 0.5, target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** How it moves in this tick of its way up: fast at first, almost still at the top. */
    private static Vec3 rising(State state, int tick) {
        double k = 1.0 - (double) tick / RISE_TICKS;
        return state.way.scale(0.55 * k).add(0.0, 1.35 * k + 0.05, 0.0);
    }

    /** It flies up and back; he flies round behind it, over it, and smashes it down. */
    private static void rise(ServerPlayer player, State state, LivingEntity target) {
        throwAt(target, rising(state, state.punchTicks));
        Vec3 behind = Shelters.middle(target).add(state.way.scale(1.6)).add(0.0, 1.4, 0.0).subtract(0.0, player.getBbHeight() * 0.5, 0.0);
        Vec3 way = behind.subtract(player.position());
        if (state.punchTicks < RISE_TICKS) {
            move(player, way.length() > 2.6 ? way.normalize().scale(2.6) : way);
            return;
        }
        if (way.length() > 3.0) {
            AABB there = player.getBoundingBox().move(way);
            if (player.level().noCollision(player, there)) {
                Vec3 look = Shelters.middle(target).subtract(behind.add(0.0, player.getEyeHeight(), 0.0));
                float yaw = (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90.0F;
                player.connection.teleport(behind.x, behind.y, behind.z, yaw, 45.0F);
            }
        }
        move(player, Vec3.ZERO);
        fx(player, SentryFxPayload.SMASH, target.getId(), Shelters.middle(target));
        sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.7F);
        blow(player, target, SMASH_DAMAGE);
        state.punch = Punch.FALL;
        state.punchTicks = 0;
        throwAt(target, falling(state));
    }

    private static Vec3 falling(State state) {
        return state.way.scale(-0.15).add(0.0, -2.6, 0.0);
    }

    /** It falls like a stone, until the ground stops it. */
    private static void fall(ServerPlayer player, State state, LivingEntity target) {
        move(player, Vec3.ZERO);
        target.resetFallDistance(); // (the crash is the blow's, not the fall's)
        boolean down = state.punchTicks > 1 && (target.onGround() || target.verticalCollision || target.isInWater());
        if (!down && state.punchTicks < FALL_TICKS) {
            throwAt(target, falling(state));
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 at = target.position();
        fx(player, SentryFxPayload.CRASH, target.getId(), at);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
        blow(player, target, GROUND_DAMAGE);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(CRASH_RADIUS),
                e -> e != target && victim(player, e) && e.position().distanceTo(at) <= CRASH_RADIUS)) {
            if (blow(player, near, CRASH_DAMAGE)) {
                StonePowers.shove(near, at, 1.0, 0.45, player);
            }
        }
        endPunch(player, state);
    }

    /** A blow of his fists, unless a shield stops it. */
    static boolean blow(ServerPlayer player, LivingEntity target, float damage) {
        return !Shelters.stops(player, target, damage)
                && StonePowers.hurt(player.serverLevel(), player, target, ModDamageTypes.SENTRY_PUNCH, damage, null);
    }

    // ---- helpers ----

    /** Moves him (his own computer does the moving: it is told his velocity). */
    static void move(ServerPlayer player, Vec3 velocity) {
        player.setDeltaMovement(velocity);
        player.hurtMarked = true;
        player.resetFallDistance();
        ((ServerGamePacketListenerImplAccessor) player.connection).enhanced$setAboveGroundTickCount(0);
    }

    private static void throwAt(LivingEntity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        target.hasImpulse = true;
        target.resetFallDistance();
        if (target instanceof ServerPlayer thrown) {
            ((ServerGamePacketListenerImplAccessor) thrown.connection).enhanced$setAboveGroundTickCount(0);
        }
    }

    static void sound(Player player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void fx(ServerPlayer player, int kind, int targetId, Vec3 at) {
        Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 128,
                new SentryFxPayload(kind, player.getId(), targetId, at));
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    static void clear() {
        STATES.clear();
    }

    private SentryAbilities() {
    }
}
