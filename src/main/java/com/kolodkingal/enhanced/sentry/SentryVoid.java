package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.build.BuildMagic;
import com.kolodkingal.enhanced.ability.MindLink;
import com.kolodkingal.enhanced.ability.MjolnirPin;
import com.kolodkingal.enhanced.ability.SpiderSense;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.ability.Telepathy;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.road.RoadTrials;
import com.kolodkingal.enhanced.sentry.SentryAbilities.Punch;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Void inside the Sentry (3.37). (3.40) When his health falls to {@link #LOW} or less, even by a blow that would have
 * killed him, the Void takes him for {@link #TICKS}: his own keys do nothing ({@code AbilityHandler}, {@code XavierEvents}, and
 * his own client), and the Void moves him and fights everything round him ({@link #rampage}): it flies at the nearest creature
 * (round what stands in the way: {@link VoidPath}), looks it to ashes from afar, beats it, swings it round its head, and now and
 * then smashes it down out of the sky or hurls it away. It wants to live: it slips aside from shots and blows, keeps away and
 * eats what he carries when it is weak, and goes up for air. The world round it turns to shadow ({@link SentryShadows}).
 * When its time is over, or a telepath reaches him ({@link #calm}), he is himself; the Void can only come again once he has been
 * healthier than that.
 *
 * <p>What is left of the Void is saved with him ({@code PowerData.VoidMeter}); his death ends it.
 */
public final class SentryVoid {
    /** Two and a half minutes. */
    public static final int TICKS = 150 * 20;
    /** A heart and a half: here the Void takes him. */
    public static final float LOW = 3.0F;

    // ---- how the Void fights ----
    /** How long its coming takes, before it moves him (ticks). */
    private static final int COMING = 36;
    /** How much of his health it gives him back while it comes. */
    private static final float RISES_WITH = 0.5F;
    public static final double SEES = 32.0;
    private static final double REACH = 3.4;
    private static final double SPEED = 0.95;
    private static final int BLOW_EVERY = 12;
    private static final int GAZE_EVERY = 14;
    private static final int PUNCH_EVERY = 160;
    private static final int HOLD_EVERY = 240;
    private static final int HOLD_TICKS = 24;
    private static final int SPIN_EVERY = 200;
    /** So long without getting anywhere he is stuck: he slips through the shadows, and after this many times takes another enemy. */
    private static final int STUCK_TICKS = 16;
    private static final int STUCK_TRIES = 4;
    private static final int PATH_EVERY = 10;
    /** How often he slips aside from what is thrown at him, and from a blow that would have landed (ticks). */
    private static final int DODGE_EVERY = 9;
    private static final int SLIP_EVERY = 24;
    private static final int DODGE_TICKS = 4;
    private static final double DODGE_SPEED = 0.85;
    /** A shot that will pass nearer than this in so many ticks is coming for him. */
    private static final double NEAR_MISS = 1.5;
    private static final int SHOT_HORIZON = 14;
    /** The parts of his health under which it keeps its distance, over which it comes back, and under which it eats. */
    private static final float WEAK = 0.35F;
    private static final float WELL = 0.6F;
    private static final float HUNGRY = 0.75F;
    private static final int EATING = 16;
    private static final int EAT_EVERY = 30;
    /** With less air than this it goes up, and stays up until it has this much again. */
    private static final int BREATHE = 160;
    private static final int BREATHED = 260;
    /** What is no food to it. */
    private static final Set<Item> NO_FOOD = Set.of(Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.POISONOUS_POTATO, Items.PUFFERFISH,
            Items.CHICKEN, Items.SUSPICIOUS_STEW, Items.CHORUS_FRUIT);

    private static final class State {
        /** Whether he has been healthier than {@link #LOW} since the Void last had him: only then it comes. */
        boolean armed = true;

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
        long nextSpin;
        int stuck;
        int tries;
        Vec3 was = Vec3.ZERO;
        List<Vec3> path = List.of();
        long pathUntil;
        /** Slipping aside: where to, and until when. */
        Vec3 dodge = Vec3.ZERO;
        long dodgeUntil;
        long nextDodge;
        long nextSlip;
        boolean weak;
        boolean surfacing;
        int eatSlot = -1;
        long eatUntil;
        long nextEat;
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

    // ---- when it comes ----

    /** Whether the Void would take him now if he fell so low. */
    private static boolean waits(ServerPlayer player, PowerData data) {
        return carries(data) && !data.isVoid() && player.isAlive() && !player.isSpectator() && !RoadTrials.isInside(player)
                && state(player).armed;
    }

    /**
     * What is left of a blow that takes this much of his health ({@code loss}, armour and all counted): one that would leave him
     * with less than a heart and a half, or dead, leaves him just that, and the Void takes him in the next tick.
     */
    static float spared(ServerPlayer player, PowerData data, float loss) {
        return player.getHealth() - loss <= LOW && waits(player, data) ? Math.max(0.0F, player.getHealth() - LOW) : loss;
    }

    /** The Void takes him now, however well he is (it comes by itself when he is almost dead). */
    public static void take(ServerPlayer player, PowerData data) {
        if (carries(data) && !data.isVoid() && player.isAlive()) {
            begin(player, data);
        }
    }

    /** He is himself again, at once. */
    public static void release(ServerPlayer player, PowerData data) {
        if (data.isVoid()) {
            end(player, data, "message.enhanced.sentry.back_subtitle");
        }
    }

    /**
     * A telepath reaches the mind behind the Void and brings him back: any power of a telepath on him does (it is a help, so it
     * needs no PvP). @return whether it did
     */
    public static boolean calm(Entity telepath, Entity target) {
        if (telepath == target || !(target instanceof ServerPlayer player) || !has(player) || !Telepathy.isTelepath(telepath)
                || Telepathy.isShielded(telepath, target)) {
            return false;
        }
        end(player, Powers.get(player), "message.enhanced.sentry.calmed_subtitle");
        Vec3 at = player.getEyePosition();
        player.serverLevel().sendParticles(ParticleTypes.ENCHANT, at.x, at.y, at.z, 40, 0.4, 0.4, 0.4, 0.6);
        if (telepath instanceof ServerPlayer friend) {
            friend.displayClientMessage(Component.translatable("message.enhanced.sentry.calmed", player.getDisplayName())
                    .withStyle(ChatFormatting.GOLD), true);
        }
        return true;
    }

    static void tick(ServerPlayer player, PowerData data) {
        if (!carries(data)) {
            return;
        }
        long now = player.level().getGameTime();
        if (data.isVoid()) {
            int left = data.voidTicks() - 1;
            if (left <= 0) {
                end(player, data, "message.enhanced.sentry.back_subtitle");
                return;
            }
            data.setVoid(left, now);
            if (player.isAlive() && !player.isSpectator()) {
                SentryShadows.spread(player);
                rampage(player, data, state(player), now);
            }
            return;
        }
        if (player.getHealth() > LOW) {
            state(player).armed = true;
        } else if (waits(player, data) && !player.isCreative()) {
            begin(player, data);
        }
    }

    /** Who does not carry the Void (any more) is himself. */
    static void everyPlayerTick(ServerPlayer player, PowerData data) {
        if (data.isVoid() && !carries(data)) {
            data.setVoid(0, 0L);
            forget(player.getUUID());
        }
    }

    // ---- the Void comes and goes ----

    private static void begin(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        SentryPotential.lose(player, data); // (3.44: the Void and his full potential are never there together)
        SentryAbilities.endGaze(player);
        BuildMagic.leaveMode(player, false);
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
        state.nextSpin = now + 90;
        player.setAirSupply(player.getMaxAirSupply());
        data.setVoid(TICKS, now);
        SentryShadows.spread(player);
        SentryAbilities.fx(player, SentryFxPayload.VOID_COMES, -1, player.position());
        SentryAbilities.sound(player, SoundEvents.WITHER_SPAWN, 0.8F, 0.6F);
        SentryAbilities.sound(player, SoundEvents.WARDEN_ROAR, 1.2F, 0.6F);
        title(player, "message.enhanced.sentry.void_title", "message.enhanced.sentry.void_subtitle", ChatFormatting.DARK_GRAY);
    }

    private static void end(ServerPlayer player, PowerData data, String subtitle) {
        SentryAbilities.endGaze(player);
        SentryAbilities.endSpin(player);
        Telekinesis.release(player, true);
        data.setVoid(0, player.level().getGameTime());
        forget(player.getUUID());
        state(player).armed = player.getHealth() > LOW;
        SentryAbilities.softLanding(player);
        SentryAbilities.fx(player, SentryFxPayload.VOID_GOES, -1, player.position());
        SentryAbilities.sound(player, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.2F);
        title(player, "message.enhanced.sentry.back_title", subtitle, ChatFormatting.YELLOW);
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
        if (coming(data)) {
            float half = player.getMaxHealth() * RISES_WITH;
            if (player.getHealth() < half) {
                player.setHealth(Math.min(half, player.getHealth() + half / (COMING - 6)));
            }
            steer(player, Vec3.ZERO); // (it comes over him where he stands, for all to see)
            return;
        }
        float health = player.getHealth() / player.getMaxHealth();
        state.weak = health < (state.weak ? WELL : WEAK);
        eat(player, state, health, now);
        if (SentryAbilities.punch(player) != Punch.NONE || SentryAbilities.spinning(player)) {
            return; // (the Flying Punch moves him, and what he swings keeps him where he is)
        }
        LivingEntity target = target(player, state, now);
        lookAt(player, state, target);
        if (breathe(player, state, now) || dodge(player, state, now)) {
            return;
        }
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
        if (sees && data.has(HeroAbility.SENTRY_GAZE) && now >= state.nextGaze && distance > REACH) {
            state.nextGaze = now + GAZE_EVERY;
            SentryAbilities.fx(player, SentryFxPayload.GAZE, target.getId(), player.getEyePosition());
            SentryAbilities.burn(player, target);
        }
        if (state.weak) {
            keepAway(player, to, distance, now);
            if (distance > REACH || now < state.nextBlow) {
                return;
            }
        }
        if (sees && !state.weak && data.has(HeroAbility.SENTRY_SPIN) && now >= state.nextSpin && distance < SentryAbilities.SPIN_RANGE - 1.0
                && SentryAbilities.flies(target) && !Shelters.stops(player, target, 0.0F)) {
            state.nextSpin = now + SPIN_EVERY;
            SentryAbilities.startSpin(player, target);
            return;
        }
        if (sees && !state.weak && data.has(HeroAbility.SENTRY_PUNCH) && now >= state.nextPunch && distance < 12.0) {
            state.nextPunch = now + PUNCH_EVERY;
            SentryAbilities.startPunch(player, target);
            return;
        }
        if (distance <= REACH) {
            state.stuck = 0;
            state.tries = 0;
            state.path = List.of();
            if (!state.weak) {
                steer(player, circle(player, to, distance, now));
            }
            if (now >= state.nextBlow) {
                state.nextBlow = now + BLOW_EVERY;
                strike(player, target);
            }
            return;
        }
        chase(player, state, target, to, distance, now);
    }

    /** Whether it is still coming over him: nothing hurts him then. */
    static boolean coming(PowerData data) {
        return data.voidTicks() > TICKS - COMING;
    }

    /** Between two blows he moves round it, never where the next blow is aimed. */
    private static Vec3 circle(ServerPlayer player, Vec3 to, double distance, long now) {
        Vec3 flat = to.multiply(1.0, 0.0, 1.0).normalize();
        double side = now / 50 % 2 == 0 ? 1.0 : -1.0;
        Vec3 way = new Vec3(-flat.z * side, 0.0, flat.x * side).scale(0.26).add(flat.scale(distance > 2.4 ? 0.14 : -0.1)).add(0.0, to.y * 0.08, 0.0);
        return VoidPath.clear(player, player.position().add(way.scale(3.0))) ? way : to.scale(0.08);
    }

    /** Weak: he backs away from it, sideways where the way is shut, and looks at it from afar. */
    private static void keepAway(ServerPlayer player, Vec3 to, double distance, long now) {
        if (distance > 11.0) {
            steer(player, Vec3.ZERO);
            return;
        }
        Vec3 away = to.multiply(-1.0, 0.0, -1.0).normalize();
        for (float turn : new float[]{0.0F, 0.6F, -0.6F, 1.2F, -1.2F, 1.8F, -1.8F}) {
            Vec3 way = away.yRot(turn).add(0.0, 0.25, 0.0);
            if (VoidPath.clear(player, player.position().add(way.scale(2.5)))) {
                steer(player, way.scale(0.7));
                return;
            }
        }
        steer(player, new Vec3(0.0, 0.7, 0.0));
    }

    // ---- it wants to live ----

    /** Something flies at him: he slips aside. @return whether he does (nothing else moves him then) */
    private static boolean dodge(ServerPlayer player, State state, long now) {
        if (now < state.dodgeUntil) {
            steer(player, state.dodge);
            return true;
        }
        if (now < state.nextDodge) {
            return false;
        }
        Vec3 body = Shelters.middle(player);
        for (Projectile shot : player.serverLevel().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(20.0),
                e -> e.getOwner() != player)) {
            Vec3 way = shot.getDeltaMovement();
            double[] passes = SpiderSense.closestApproach(shot.position(), way, body, SHOT_HORIZON);
            if (passes[1] < NEAR_MISS) {
                state.nextDodge = now + DODGE_EVERY;
                slip(player, state, way, body.subtract(shot.position().add(way.scale(passes[0]))), now);
                steer(player, state.dodge);
                return true;
            }
        }
        return false;
    }

    /** He goes out of the line {@code way}, to the side he is on already ({@code off}) if that is free. */
    private static void slip(ServerPlayer player, State state, Vec3 way, Vec3 off, long now) {
        Vec3 side = new Vec3(-way.z, 0.0, way.x);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
        if (side.dot(off) < 0.0) {
            side = side.reverse();
        }
        Vec3 best = new Vec3(0.0, 1.0, 0.0);
        for (Vec3 to : new Vec3[]{side, side.reverse(), best}) {
            if (VoidPath.clear(player, player.position().add(to.scale(1.8)))) {
                best = to;
                break;
            }
        }
        state.dodge = best.scale(DODGE_SPEED);
        state.dodgeUntil = now + DODGE_TICKS;
    }

    /** A blow or a shot is about to land: now and then it goes through a shadow, and he is beside it. @return whether it misses */
    static boolean slips(ServerPlayer player, DamageSource source) {
        long now = player.level().getGameTime();
        State state = state(player);
        Entity by = source.getDirectEntity();
        if (by == null || by == player || now < state.nextSlip || SentryAbilities.punch(player) != Punch.NONE || SentryAbilities.spinning(player)
                || Telekinesis.isHeld(player) || MjolnirPin.isPinned(player)) {
            return false;
        }
        state.nextSlip = now + SLIP_EVERY;
        Vec3 off = player.position().subtract(by.position());
        slip(player, state, off, Vec3.ZERO, now);
        SentryAbilities.fx(player, SentryFxPayload.VOID_BLOW, -1, Shelters.middle(player));
        SentryAbilities.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.5F);
        return true;
    }

    /** Hurt, hungry and with food on him: it eats, as he would himself (3.42: the food heals nothing at once). */
    private static void eat(ServerPlayer player, State state, float health, long now) {
        Inventory bag = player.getInventory();
        if (state.eatSlot >= 0) {
            ItemStack food = bag.getItem(state.eatSlot);
            if (!isFood(food)) {
                state.eatSlot = -1;
                return;
            }
            if (now % 4 == 0) {
                SentryAbilities.sound(player, SoundEvents.GENERIC_EAT, 0.7F, 0.7F);
                Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.4));
                player.serverLevel().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.copy()), mouth.x, mouth.y - 0.2, mouth.z,
                        5, 0.1, 0.1, 0.1, 0.03);
            }
            if (now >= state.eatUntil) {
                bag.setItem(state.eatSlot, food.finishUsingItem(player.level(), player));
                state.eatSlot = -1;
                state.nextEat = now + EAT_EVERY;
            }
            return;
        }
        if (health >= HUNGRY || now < state.nextEat) {
            return;
        }
        int best = -1;
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.getItem(i);
            if (isFood(stack) && player.canEat(stack.get(DataComponents.FOOD).canAlwaysEat()) && (best < 0 || worth(stack) > worth(bag.getItem(best)))) {
                best = i;
            }
        }
        state.nextEat = now + EAT_EVERY;
        if (best >= 0) {
            state.eatSlot = best;
            state.eatUntil = now + EATING;
        }
    }

    private static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.FOOD) && !NO_FOOD.contains(stack.getItem());
    }

    private static int worth(ItemStack food) {
        return food.get(DataComponents.FOOD).nutrition() + (food.is(Items.GOLDEN_APPLE) || food.is(Items.ENCHANTED_GOLDEN_APPLE) ? 100 : 0);
    }

    /** Under water it goes up for air before it drowns. @return whether it does (nothing else moves him then) */
    private static boolean breathe(ServerPlayer player, State state, long now) {
        int air = player.getAirSupply();
        if (!state.surfacing) {
            if (!player.isUnderWater() || air > BREATHE) {
                return false;
            }
            state.surfacing = true;
            state.pathUntil = 0L;
        }
        if (air >= Math.min(BREATHED, player.getMaxAirSupply()) && !player.isUnderWater()) {
            state.surfacing = false;
            state.path = List.of();
            return false;
        }
        if (!player.isUnderWater()) {
            steer(player, new Vec3(0.0, player.isInWater() ? 0.12 : 0.0, 0.0)); // (with its head out, until it has breathed)
            return true;
        }
        if (now >= state.pathUntil) {
            ServerLevel level = player.serverLevel();
            state.path = VoidPath.toNearest(level, player.blockPosition(), p -> level.getFluidState(p.above()).isEmpty());
            state.pathUntil = now + PATH_EVERY;
        }
        Vec3 way = next(player, state);
        steer(player, way == null ? new Vec3(0.0, 0.6, 0.0) : way.normalize().scale(Math.min(0.6, Math.max(0.2, way.length()))));
        return true;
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

    /** He goes for it, straight or round what stands in the way; stuck, he slips through the shadows; what he cannot get to he leaves. */
    private static void chase(ServerPlayer player, State state, LivingEntity target, Vec3 to, double distance, long now) {
        if (now % STUCK_TICKS == 0) {
            state.stuck = player.position().distanceTo(state.was) < 0.8 ? state.stuck + 1 : 0;
            state.was = player.position();
            if (state.stuck > 1) {
                state.stuck = 0;
                state.pathUntil = 0L;
                if (++state.tries > STUCK_TRIES) {
                    state.leaveId = target.getId();
                    state.leaveUntil = now + 200;
                    state.target = null;
                    state.tries = 0;
                    return;
                }
                if (shadowStep(player, target)) {
                    return;
                }
            }
        }
        if (target.isUnderWater() && player.getAirSupply() < BREATHED) {
            steer(player, new Vec3(to.x, 0.0, to.z).normalize().scale(0.2)); // (it does not follow it down without a breath)
            return;
        }
        Vec3 way = to.normalize();
        double near = Math.min(4.0, distance - 1.0);
        if (!VoidPath.clear(player, player.position().add(way.scale(near)))) {
            if (now >= state.pathUntil) {
                state.path = VoidPath.to(player.serverLevel(), player.blockPosition(), target.blockPosition());
                state.pathUntil = now + PATH_EVERY;
            }
            Vec3 next = next(player, state);
            if (next != null) {
                steer(player, next.normalize().scale(Math.min(0.6, Math.max(0.2, next.length() * 0.5))));
                return;
            }
        }
        steer(player, way.scale(Math.min(SPEED, Math.max(0.25, distance * 0.25))));
    }

    /** The way to the farthest place of his path that he can go straight to, or null: the path is done, or there is none. */
    @Nullable
    private static Vec3 next(ServerPlayer player, State state) {
        while (!state.path.isEmpty() && state.path.get(0).distanceTo(player.position()) < 0.5) {
            state.path.remove(0);
        }
        if (state.path.isEmpty()) {
            return null;
        }
        int far = 0;
        for (int i = 1; i < Math.min(7, state.path.size()); i++) {
            if (VoidPath.clear(player, state.path.get(i))) {
                far = i;
            }
        }
        for (int i = 0; i < far; i++) {
            state.path.remove(0);
        }
        return state.path.get(0).subtract(player.position());
    }

    /** Shut in: he goes into the shadow where he is, and comes out of one beside it. */
    private static boolean shadowStep(ServerPlayer player, LivingEntity target) {
        if (target.distanceTo(player) > 24.0) {
            return false;
        }
        for (int i = 0; i < 24; i++) {
            float a = player.getRandom().nextFloat() * Mth.TWO_PI;
            double out = 1.5 + 2.0 * player.getRandom().nextDouble();
            BlockPos cell = BlockPos.containing(target.getX() + Mth.cos(a) * out, target.getY() + (i % 3), target.getZ() + Mth.sin(a) * out);
            if (!VoidPath.free(player.serverLevel(), cell) || Shelters.keepsOut(player.level(), player, player.getEyePosition(), cell)) {
                continue;
            }
            Vec3 there = Vec3.atBottomCenterOf(cell);
            if (player.level().noCollision(player, player.getBoundingBox().move(there.subtract(player.position())))) {
                SentryAbilities.fx(player, SentryFxPayload.VOID_BLOW, -1, Shelters.middle(player));
                player.connection.teleport(there.x, there.y, there.z, player.getYRot(), player.getXRot());
                SentryAbilities.fx(player, SentryFxPayload.VOID_BLOW, -1, Shelters.middle(player));
                SentryAbilities.sound(player, SoundEvents.ENDERMAN_TELEPORT, 0.8F, 0.5F);
                return true;
            }
        }
        return false;
    }

    /** Nothing in sight: he drifts over the land and looks for something, where the way is free. */
    private static void roam(ServerPlayer player, State state, long now) {
        if (now >= state.roamUntil || player.horizontalCollision || now % 10 == 0 && !VoidPath.clear(player, player.position().add(state.roam.scale(1.5)))) {
            float yaw = player.getRandom().nextFloat() * Mth.TWO_PI;
            for (int i = 0; i < 8; i++) {
                state.roam = new Vec3(Mth.cos(yaw + i * 0.785F), 0.0, Mth.sin(yaw + i * 0.785F));
                if (VoidPath.clear(player, player.position().add(state.roam.scale(3.0)))) {
                    break;
                }
            }
            state.roamUntil = now + 60 + player.getRandom().nextInt(60);
        }
        BlockPos at = player.blockPosition();
        int over = 0;
        while (over < 9 && player.level().getBlockState(at.below(over + 1)).isAir()) {
            over++;
        }
        double up = player.isInWater() ? 0.3 : over < 4 ? 0.2 : over > 7 ? -0.2 : 0.0;
        steer(player, state.roam.scale(0.4).add(0.0, up, 0.0));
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
        state.path = List.of();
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

    /** His death ends the Void. */
    static void onDeath(ServerPlayer player) {
        PowerData data = Powers.get(player);
        if (data.isVoid()) {
            data.setVoid(0, 0L);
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
