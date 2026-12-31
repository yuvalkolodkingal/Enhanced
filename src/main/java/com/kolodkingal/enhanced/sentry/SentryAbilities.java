package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.BeamFire;
import com.kolodkingal.enhanced.ability.BlockRights;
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
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModTags;
import com.kolodkingal.enhanced.spellbook.WitchLevels;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Sentry (3.37), server side:
 * <ul>
 * <li>R, held, the Sun Gaze: there is no beam; whatever he looks at is hurt and burns, and the ground there turns to magma
 * and great flames (3.40);</li>
 * <li>Sneak + R (3.40), the Sun Beam: a barrage of light that hurts a little and blinds for three seconds;</li>
 * <li>G, his flight, the fastest there is;</li>
 * <li>V, telekinesis: the thing simply rises ({@link Telekinesis.Mode#SENTRY});</li>
 * <li>B, the Flying Punch: he flies at the enemy, one blow sends it up into the sky, he is behind it there, and another
 * smashes it into the ground;</li>
 * <li>N (3.40), the Spin Grab: he takes hold of the enemy, swings it round over his head like a lasso, and throws it into the
 * ground.</li>
 * </ul>
 * Immense strength and a skin as hard as netherite ({@link #applyBody}), and wounds that close fast ({@link #mend}); what does nothing to him, what breaks on him and what
 * his blows reach is {@link SentryEvents}'. What takes him when he is almost dead is {@link SentryVoid}. Numbers are
 * constants (no config section).
 */
public final class SentryAbilities {
    // ---- the body ----
    private static final ResourceLocation BODY_STRENGTH = Enhanced.id("sentry_strength");
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("sentry_armor");
    private static final ResourceLocation BODY_TOUGHNESS = Enhanced.id("sentry_toughness");
    private static final ResourceLocation BODY_STEADY = Enhanced.id("sentry_steady");
    /** (3.44) What his full potential adds. */
    private static final ResourceLocation FREED_STRENGTH = Enhanced.id("sentry_freed_strength");
    private static final ResourceLocation FREED_SPEED = Enhanced.id("sentry_freed_speed");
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
    public static final float GAZE_DAMAGE = 7.0F;
    public static final int GAZE_FIRE = 10;
    public static final int GAZE_LONGEST = 200;
    /** Seven seconds. */
    public static final int GAZE_REST = 140;
    /** How far round where he looks the ground turns to magma, and how far it burns. */
    private static final int MAGMA_RADIUS = 2;
    private static final int FIRE_RADIUS = 4;
    /** The hardest ground that melts (obsidian does not). */
    private static final float MELTS = 8.0F;

    // ---- Sneak + R: the beam ----
    public static final double BEAM_RANGE = 40.0;
    public static final int BEAM_TICKS = 20;
    /** A ray in this many ticks; each hurts so much. */
    public static final int BEAM_EVERY = 2;
    public static final float BEAM_DAMAGE = 0.8F;
    /** Three seconds. */
    public static final int BLIND_TICKS = 60;
    public static final int BEAM_REST = 160;

    // ---- N: the spin ----
    public static final double SPIN_RANGE = 6.0;
    public static final int SPIN_REST = 200;
    /** Lifting it over his head, and swinging it round there. */
    public static final int LIFT_TICKS = 8;
    public static final int SPIN_TICKS = 44;
    static final double SPIN_SLOW = 0.3;
    static final double SPIN_FAST = 0.95;
    public static final float SLAM_DAMAGE = 30.0F;
    public static final float SLAM_NEAR = 12.0F;
    public static final double SLAM_RADIUS = 6.0;

    // ---- the body heals ----
    /** A health point in so many ticks, beside what everybody heals; the same while the Void has him (3.42). */
    public static final int MEND_EVERY = 40;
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

    /** The parts of the Flying Punch. */
    public enum Punch { NONE, DASH, RISE, FALL }

    /** The parts of the Spin Grab. */
    public enum Spin { NONE, SPIN, THROWN }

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

        /** The game time the Sun Beam began, or -1. */
        long beaming = -1L;

        Spin spin = Spin.NONE;
        int spinTicks;
        double angle;
        @Nullable
        LivingEntity swung;
        Vec3 thrown = Vec3.ZERO;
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
            case 1 -> {
                if (alt && data.has(HeroAbility.SENTRY_BEAM)) {
                    startBeam(player, data);
                } else {
                    startGaze(player, data);
                }
            }
            case 2 -> PowerTicker.toggleFlight(player);
            case 3 -> hold(player, data, alt);
            case 4 -> punch(player, data);
            case 5 -> spin(player, data);
            default -> {
            }
        }
    }

    /** V: his telekinesis. */
    private static void hold(ServerPlayer player, PowerData data, boolean alt) {
        if (data.has(HeroAbility.SENTRY_TELEKINESIS) && !SentryHill.press(player, data, alt)) {
            Telekinesis.press(player, Telekinesis.Mode.SENTRY, alt);
        }
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        mend(player, data);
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
        if (state.beaming >= 0L) {
            beam(player, data, state);
        }
        if (state.spin != Spin.NONE) {
            spinning(player, data, state);
        }
    }

    /** His wounds close by themselves, also while the Void has him. */
    private static void mend(ServerPlayer player, PowerData data) {
        if (data.has(HeroAbility.SENTRY_HEAL) && player.isAlive() && player.getHealth() < player.getMaxHealth()
                && player.tickCount % MEND_EVERY == 0) {
            player.heal(1.0F);
        }
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean body = data.has(HeroAbility.SENTRY_BODY);
        double k = body ? data.bodyScale(HeroAbility.SENTRY_BODY) : 0.0;
        setModifier(player, Attributes.ATTACK_DAMAGE, BODY_STRENGTH, STRENGTH * k, body);
        setModifier(player, Attributes.ARMOR, BODY_ARMOR, ARMOR * k, body);
        setModifier(player, Attributes.ARMOR_TOUGHNESS, BODY_TOUGHNESS, TOUGHNESS * k, body);
        setModifier(player, Attributes.KNOCKBACK_RESISTANCE, BODY_STEADY, STEADY * k, body);
        boolean freed = data.fullPotential();
        setModifier(player, Attributes.ATTACK_DAMAGE, FREED_STRENGTH, SentryPotential.STRENGTH - 1.0, freed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setModifier(player, Attributes.MOVEMENT_SPEED, FREED_SPEED, SentryPotential.SPEED - 1.0, freed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void setModifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present) {
        setModifier(player, attribute, id, amount, present, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void setModifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present,
                                    AttributeModifier.Operation how) {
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
            instance.addPermanentModifier(new AttributeModifier(id, amount, how));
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
        if (since % GAZE_EVERY == 0) {
            if (target != null) {
                burn(player, target);
            }
            melt(player, target);
        }
        if (since % 20 == 0) {
            sound(player, SoundEvents.FIRE_AMBIENT, 0.8F, 0.6F);
        }
    }

    /** The ground he looks at, or the ground under whom he looks at, turns to magma, and burns all round. */
    private static void melt(ServerPlayer player, @Nullable LivingEntity target) {
        ServerLevel level = player.serverLevel();
        // (3.44: at his full potential the land all round turns to magma, lava and fire)
        boolean freed = SentryPotential.has(player);
        int magma = freed ? SentryPotential.MAGMA_RADIUS : MAGMA_RADIUS;
        int fire = freed ? SentryPotential.FIRE_RADIUS : FIRE_RADIUS;
        BlockPos ground = null;
        if (target != null) {
            for (int down = 1; down <= 3 && ground == null; down++) {
                BlockPos under = target.blockPosition().below(down);
                ground = level.getBlockState(under).isCollisionShapeFullBlock(level, under) ? under : null;
            }
        } else {
            Vec3 eyes = player.getEyePosition();
            BlockHitResult hit = level.clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(GAZE_RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            ground = hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).isEmpty() ? hit.getBlockPos() : null;
        }
        if (ground == null || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || Shelters.keepsOut(level, player, player.getEyePosition(), ground)) {
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-magma, freed ? -3 : -1, -magma), ground.offset(magma, freed ? 3 : 1, magma))) {
            double far = Math.hypot(pos.getX() - ground.getX(), pos.getZ() - ground.getZ());
            if (far > magma + 0.3 || level.getBlockState(pos.above()).isCollisionShapeFullBlock(level, pos.above())) {
                continue; // (only what is open to his look)
            }
            BlockState state = level.getBlockState(pos);
            float hard = state.getDestroySpeed(level, pos);
            if (freed && state.is(Blocks.MAGMA_BLOCK) && far <= SentryPotential.LAVA_RADIUS && level.random.nextInt(8) == 0
                    && SentryPotential.holdsLava(level, pos) && BlockRights.mayBlast(player, level, pos)) {
                level.setBlockAndUpdate(pos.immutable(), Blocks.LAVA.defaultBlockState());
                continue;
            }
            if (!state.is(Blocks.MAGMA_BLOCK) && hard >= 0.0F && hard <= MELTS && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                    && state.isCollisionShapeFullBlock(level, pos) && BlockRights.mayBlast(player, level, pos)) {
                level.setBlockAndUpdate(pos.immutable(), Blocks.MAGMA_BLOCK.defaultBlockState());
            }
        }
        for (int i = 0; i < (freed ? 60 : 14); i++) {
            int dx = level.random.nextInt(fire * 2 + 1) - fire;
            int dz = level.random.nextInt(fire * 2 + 1) - fire;
            if (dx * dx + dz * dz > fire * fire + 1) {
                continue;
            }
            for (int dy = 2; dy >= -1; dy--) {
                BlockPos at = ground.offset(dx, dy, dz);
                if (level.isEmptyBlock(at) && !level.isEmptyBlock(at.below())) {
                    BeamFire.place(player, level, at);
                    break;
                }
            }
        }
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

    // ---- Sneak + R: the Sun Beam ----

    private static void startBeam(ServerPlayer player, PowerData data) {
        State state = state(player);
        long now = player.level().getGameTime();
        if (state.beaming >= 0L || !data.isReady(HeroAbility.SENTRY_BEAM, now)) {
            return;
        }
        stopGaze(player, data, false);
        data.startCooldown(HeroAbility.SENTRY_BEAM, now, BEAM_REST);
        state.beaming = now;
        sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.6F);
    }

    /** One tick of the barrage: ray after ray of light where he looks; whom one strikes sees nothing for three seconds after. */
    private static void beam(ServerPlayer player, PowerData data, State state) {
        long since = player.level().getGameTime() - state.beaming;
        if (since >= BEAM_TICKS || !player.isAlive() || player.isSpectator() || !data.has(HeroAbility.SENTRY_BEAM)) {
            state.beaming = -1L;
            return;
        }
        if (since % BEAM_EVERY != 0) {
            return;
        }
        if (data.fullPotential()) {
            SentryPotential.giantBeam(player);
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        EntityHitResult hit = Raycasts.entity(player, BEAM_RANGE, 0.5, e -> victim(player, e), 1.0F);
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
        Vec3 end = target != null ? Shelters.middle(target) : level.clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(BEAM_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, player, eyes, end, 1.0F);
        if (wall != null) {
            WandaAbilities.pay(wall, player, BEAM_DAMAGE);
            end = wall.point();
            target = null;
        }
        fx(player, SentryFxPayload.BEAM, target == null ? -1 : target.getId(), end);
        sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.9F, 1.5F + 0.4F * level.random.nextFloat());
        if (target != null && !FireStops.heldUp(target, eyes) && !Shelters.stops(player, eyes, target, BEAM_DAMAGE)
                && StonePowers.hurt(level, player, target, ModDamageTypes.SUN_GAZE, BEAM_DAMAGE, null)) {
            target.addEffect(new MobEffectInstance(ModEffects.SUN_BLIND, BLIND_TICKS, 0, false, false, true), player);
        }
    }

    // ---- N: the Spin Grab ----

    private static void spin(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (!data.has(HeroAbility.SENTRY_SPIN) || !data.isReady(HeroAbility.SENTRY_SPIN, now) || state.spin != Spin.NONE || state.punch != Punch.NONE) {
            return;
        }
        EntityHitResult hit = Raycasts.entity(player, SPIN_RANGE, 0.6, e -> victim(player, e), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.no_grab").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!flies(target)) {
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.too_heavy").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        data.startCooldown(HeroAbility.SENTRY_SPIN, now, SPIN_REST);
        if (!Shelters.stops(player, target, 0.0F)) {
            startSpin(player, target);
        }
    }

    /** He takes hold of {@code target}. */
    static void startSpin(ServerPlayer player, LivingEntity target) {
        State state = state(player);
        endGaze(player);
        if (target.isPassenger()) {
            target.stopRiding();
        }
        Vec3 to = target.position().subtract(player.position());
        state.spin = Spin.SPIN;
        state.spinTicks = 0;
        state.swung = target;
        state.angle = Math.atan2(to.z, to.x);
        fx(player, SentryFxPayload.SPIN, target.getId(), new Vec3(Math.cos(state.angle), 0.0, Math.sin(state.angle)));
        sound(player, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.6F);
    }

    /** Whether he swings somebody round his head now (or has just thrown it, and it has not struck the ground). */
    public static boolean spinning(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.spin != Spin.NONE;
    }

    /** Whether {@code e} is in his hand now: it cannot strike him from there. */
    static boolean swings(ServerPlayer player, @Nullable Entity e) {
        State state = STATES.get(player.getUUID());
        return state != null && e != null && state.spin == Spin.SPIN && state.swung == e;
    }

    static void endSpin(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state != null && state.spin != Spin.NONE) {
            if (state.spin == Spin.SPIN) {
                fx(player, SentryFxPayload.SPIN, -1, player.position());
            }
            state.spin = Spin.NONE;
            state.swung = null;
        }
    }

    private static void spinning(ServerPlayer player, PowerData data, State state) {
        LivingEntity target = state.swung;
        if (target == null || !target.isAlive() || target.level() != player.level() || !player.isAlive() || !data.has(HeroAbility.SENTRY_SPIN)
                || !victim(player, target) || target.distanceTo(player) > 24.0F) {
            endSpin(player);
            return;
        }
        state.spinTicks++;
        if (state.spin == Spin.THROWN) {
            boolean down = state.spinTicks > 1 && (target.onGround() || target.verticalCollision || target.isInWater());
            if (!down && state.spinTicks < FALL_TICKS) {
                throwAt(target, state.thrown);
                return;
            }
            crash(player, target, SLAM_DAMAGE, SLAM_NEAR, SLAM_RADIUS);
            endSpin(player);
            return;
        }
        if (state.spinTicks >= SPIN_TICKS) {
            // down before him, with everything he has
            Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
            look = look.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : look.normalize();
            Vec3 there = player.position().add(look.scale(3.5)).subtract(0.0, 1.5, 0.0);
            Vec3 way = there.subtract(target.position()).normalize();
            state.thrown = new Vec3(way.x * 1.4, -2.8, way.z * 1.4);
            state.spin = Spin.THROWN;
            state.spinTicks = 0;
            throwAt(target, state.thrown);
            fx(player, SentryFxPayload.SMASH, target.getId(), Shelters.middle(target));
            sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6F, 0.6F);
            return;
        }
        double in = Math.min(1.0, (double) state.spinTicks / LIFT_TICKS);
        double k = (double) state.spinTicks / SPIN_TICKS;
        // (3.44: he holds it by its feet, in his hand: where SpinGrip draws the hand and what hangs on it)
        double angle = state.angle + SpinGrip.turned(state.spinTicks);
        Vec3 middle = SpinGrip.hand(player, player.position(), player.yBodyRot, angle).add(SpinGrip.along(angle).scale(target.getBbHeight() * 0.5));
        Vec3 place = middle.subtract(0.0, target.getBbHeight() * 0.5, 0.0);
        Vec3 way = place.subtract(target.position()).scale(0.3 + 0.7 * in);
        throwAt(target, way.length() > 3.5 ? way.normalize().scale(3.5) : way);
        if (state.spinTicks % 5 == 0) {
            sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F + 0.6F * (float) k);
        }
    }

    // ---- B: the Flying Punch ----

    private static void punch(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.SENTRY_PUNCH) || !data.isReady(HeroAbility.SENTRY_PUNCH, now) || state(player).punch != Punch.NONE || spinning(player)) {
            return;
        }
        EntityHitResult hit = Raycasts.entity(player, PUNCH_RANGE, 0.6, e -> victim(player, e), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.no_target").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        data.startCooldown(HeroAbility.SENTRY_PUNCH, now, PUNCH_REST);
        startPunch(player, target);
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
        crash(player, target, GROUND_DAMAGE, CRASH_DAMAGE, CRASH_RADIUS);
        endPunch(player, state);
    }

    /** It strikes the ground: so much for it, and so much for whoever stands near. */
    private static void crash(ServerPlayer player, LivingEntity target, float damage, float around, double radius) {
        ServerLevel level = player.serverLevel();
        Vec3 at = target.position();
        fx(player, SentryFxPayload.CRASH, target.getId(), at);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
        target.resetFallDistance(); // (the crash is the blow's, not the fall's)
        blow(player, target, damage);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius),
                e -> e != target && victim(player, e) && e.position().distanceTo(at) <= radius)) {
            if (blow(player, near, around)) {
                StonePowers.shove(near, at, 1.0, 0.45, player);
            }
        }
    }

    /** A blow of his fists, unless a shield stops it. */
    static boolean blow(ServerPlayer player, LivingEntity target, float damage) {
        float hard = SentryPotential.has(player) ? damage * (float) SentryPotential.STRENGTH : damage; // (3.44)
        return !Shelters.stops(player, target, hard)
                && StonePowers.hurt(player.serverLevel(), player, target, ModDamageTypes.SENTRY_PUNCH, hard, null);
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
