package com.kolodkingal.enhanced.shangchi;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.mixin.ServerGamePacketListenerImplAccessor;
import com.kolodkingal.enhanced.network.RingsFxPayload;
import com.kolodkingal.enhanced.network.RingsPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.spellbook.WitchLevels;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shang-Chi (3.36), the master of the Ten Rings; Eilon's ask. Five rings on each arm, and every power borrows some of them
 * ({@link RingPool}): what is away from his arms cannot be used until it is back.
 * <ul>
 * <li>R, the Ring Shot (2): a ring from each arm flies at what he looks at, bursts the air there, throws the enemy far and
 * comes back ({@link RingEntity});</li>
 * <li>G, the Ring Steps (2 while on): the rings grow and lie down in the air under his feet, one after the other, wherever he
 * jumps; the one behind him comes back;</li>
 * <li>V, the Ring Whip (5): the rings on lines of golden energy lash everyone before him; Sneak + V wraps them round a
 * creature: it is held, and what it holds in its hand is torn away; V again hurls it;</li>
 * <li>B, held, the Ring Shield (all ten): they spin before him, nothing comes through from that side and waves of air throw
 * back who stands there;</li>
 * <li>N, the Energy Vortex (all ten): the rings surround a creature, he spins them faster and faster with the circles of his
 * hands, it cannot leave the golden vortex, and then (N again, or by itself) he closes his fist and all of it goes off in
 * the creature.</li>
 * </ul>
 * His fist strikes harder and throws farther with rings on that arm ({@link ShangChiEvents}). Numbers are constants (no
 * config section).
 */
public final class ShangChiAbilities {
    // ---- the body ----
    private static final ResourceLocation BODY_SPEED = Enhanced.id("shang_chi_speed");
    private static final ResourceLocation BODY_STRENGTH = Enhanced.id("shang_chi_strength");
    /** The extra health of the first builds, which worlds may still have saved on a player: only ever taken away. */
    public static final ResourceLocation OLD_HEALTH = Enhanced.id("shang_chi_health");
    public static final double SPEED_BONUS = 0.35;
    public static final double STRENGTH_BONUS = 6.0;

    // ---- the punch ----
    /** What each ring on the arm that strikes adds to the blow. */
    public static final float PUNCH_PER_RING = 1.4F;

    // ---- R: the shot ----
    public static final int SHOT_RINGS = 2;
    public static final int SHOT_REST = 10;
    public static final float SHOT_DAMAGE = 7.0F;

    // ---- G: the steps ----
    public static final int STEP_RINGS = 2;

    // ---- V: the whip ----
    public static final int WHIP_RINGS = 5;
    public static final double WHIP_REACH = 8.5;
    public static final int WHIP_TICKS = 14;
    /** The tick of the lash at which it cracks. */
    public static final int WHIP_CRACK = 5;
    public static final float WHIP_DAMAGE = 10.0F;
    public static final int WHIP_REST = 20;
    public static final double CATCH_RANGE = 14.0;
    public static final int CATCH_TICKS = 80;
    public static final int CATCH_REST = 60;
    public static final float HURL_DAMAGE = 8.0F;

    // ---- B: the shield ----
    public static final int SHIELD_RINGS = RingPool.ALL;
    public static final int SHIELD_LONGEST = 200;
    public static final int SHIELD_REST = 40;
    public static final int WAVE_EVERY = 12;
    public static final double WAVE_REACH = 8.0;
    /** How wide the shield covers (the cosine of the angle from his look). */
    public static final double SHIELD_COS = 0.35;

    // ---- N: the vortex ----
    public static final int VORTEX_RINGS = RingPool.ALL;
    public static final double VORTEX_RANGE = 28.0;
    public static final int VORTEX_FLY = 10;
    /** How long he may spin them; with N he closes his fist sooner, but not before {@link #VORTEX_SOONEST}. */
    public static final int VORTEX_SPIN = 70;
    public static final int VORTEX_SOONEST = 12;
    public static final int VORTEX_CRUSH = 6;
    public static final float VORTEX_LEAST = 20.0F;
    public static final float VORTEX_MOST = 60.0F;
    public static final int VORTEX_REST = 200;

    /** What the Rings do now, for everyone's client ({@link RingsPayload}); only one at a time. */
    public enum Act {
        NONE, LASH, CATCH, SHIELD, VORTEX_FLY, VORTEX_SPIN, VORTEX_CRUSH;

        public static final Act[] VALUES = values();
    }

    /** A ring in the world, and what it was taken off his arms with (null: a step's, which the steps keep). */
    private record Away(RingEntity ring, @Nullable RingPool.Loan loan) {
    }

    /** What each Shang-Chi carries from tick to tick. */
    private static final class State {
        final RingPool pool = new RingPool();
        final List<Away> away = new ArrayList<>();
        /** The steps lying in the air, the oldest first. */
        final List<RingEntity> steps = new ArrayList<>();
        @Nullable
        RingPool.Loan stepLoan;
        long lastLeap;
        Vec3 lastPos = Vec3.ZERO;

        Act act = Act.NONE;
        long since;
        @Nullable
        RingPool.Loan loan;
        @Nullable
        LivingEntity target;
        Vec3 anchor = Vec3.ZERO;
        /** How far the vortex had been spun when he closed his fist (0-1). */
        float energy;

        /** His power data, and whether his hands must let go of what a held key keeps up (the shield). */
        @Nullable
        PowerData data;
        boolean letGo;

        long lastTick = Long.MIN_VALUE;
        long lastSent = Long.MIN_VALUE;
        boolean changed = true;
        /** The world he is in: in another one everything he had out there is over. */
        @Nullable
        ServerLevel level;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), k -> new State());
    }

    /** Whether the player wears the Ten Rings: he has any of their powers (Shang-Chi, or a custom hero who picked one). */
    public static boolean wears(PowerData data) {
        if (data.power() == Power.SHANG_CHI && data.toggle(Toggle.SHANG_CHI_NO_RINGS)) {
            return false; // (3.39: he has still to earn them)
        }
        return data.has(HeroAbility.SHANG_CHI_SHOT) || data.has(HeroAbility.SHANG_CHI_STEPS) || data.has(HeroAbility.SHANG_CHI_WHIP)
                || data.has(HeroAbility.SHANG_CHI_CATCH) || data.has(HeroAbility.SHANG_CHI_SHIELD)
                || data.has(HeroAbility.SHANG_CHI_VORTEX) || data.has(HeroAbility.SHANG_CHI_PUNCH);
    }

    // ---- input ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            if (ability == 4) {
                State state = STATES.get(player.getUUID());
                if (state != null && state.act == Act.SHIELD) {
                    endShield(player, data, state);
                }
            }
            return;
        }
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> shoot(player, data);
            case 2 -> toggleSteps(player, data);
            case 3 -> {
                State state = state(player);
                if (state.act == Act.CATCH) {
                    hurl(player, data, state);
                } else if (alt) {
                    capture(player, data);
                } else {
                    lash(player, data);
                }
            }
            case 4 -> raiseShield(player, data);
            case 5 -> vortex(player, data);
            default -> {
            }
        }
    }

    /** Takes the rings a power needs, or tells him how many are missing. */
    @Nullable
    private static RingPool.Loan borrow(ServerPlayer player, State state, int count, boolean oneArm) {
        RingPool.Loan loan = state.pool.take(count, oneArm);
        if (loan == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.shang_chi.not_enough", count, state.pool.left())
                    .withStyle(ChatFormatting.GOLD), true);
            sound(player, SoundEvents.AMETHYST_BLOCK_HIT, 0.6F, 0.6F);
        } else {
            state.changed = true;
        }
        return loan;
    }

    private static void act(State state, Act act, long now) {
        state.act = act;
        state.since = now;
        state.changed = true;
    }

    /** What the Rings did is over: they fly back to his arms from {@code from}. */
    private static void finish(ServerPlayer player, State state, Vec3 from, int ticks) {
        long now = player.level().getGameTime();
        if (state.loan != null) {
            fx(player, RingsFxPayload.RETURN, from, new Vec3(ticks, 0.0, 0.0), state.loan.count());
        }
        state.pool.comeBack(state.loan, now + ticks);
        state.loan = null;
        if (state.target != null) {
            state.target.removeEffect(ModEffects.RING_BOUND);
        }
        state.target = null;
        act(state, Act.NONE, now);
    }

    // ---- R: the Ring Shot ----

    public static boolean shoot(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.SHANG_CHI_SHOT) || !data.isReady(HeroAbility.SHANG_CHI_SHOT, now)) {
            return false;
        }
        State state = state(player);
        RingPool.Loan all = borrow(player, state, SHOT_RINGS, false);
        if (all == null) {
            return false;
        }
        state.pool.giveBack(all); // (each ring comes home by itself)
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 aim = aimedAt(player, RingEntity.SHOT_RANGE);
        for (int i = 0; i < SHOT_RINGS; i++) {
            Vec3 from = hand(player, i == 0).add(look.scale(0.3));
            RingEntity ring = RingEntity.shoot(level, player, from, aim.subtract(from));
            state.away.add(new Away(ring, state.pool.take(1, false)));
        }
        state.changed = true;
        data.startCooldown(HeroAbility.SHANG_CHI_SHOT, now, SHOT_REST);
        fx(player, RingsFxPayload.THROW, player.getEyePosition(), look, SHOT_RINGS);
        sound(player, SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.5F);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.4F);
        return true;
    }

    /** What he aims at: the creature or the block under his crosshair, or the end of the range. */
    private static Vec3 aimedAt(ServerPlayer player, double range) {
        EntityHitResult hit = Raycasts.entity(player, range, 0.3, e -> victim(player, e), 1.0F);
        if (hit != null) {
            return hit.getEntity().getBoundingBox().getCenter();
        }
        BlockHitResult block = Raycasts.block(player, range, 1.0F);
        return block.getType() == HitResult.Type.BLOCK ? block.getLocation() : player.getEyePosition().add(player.getLookAngle().scale(range));
    }

    private static boolean victim(ServerPlayer player, Entity e) {
        return e instanceof LivingEntity living && living != player && living.isAlive() && !living.isSpectator()
                && AreaTargets.mayHurt(player, living, true);
    }

    /**
     * A flying ring moves from {@code here} to {@code next}: what it strikes on the way (a creature, a wall, a shield) and
     * bursts the air at. @return where it struck, or null
     */
    @Nullable
    static Vec3 ringStrikes(ServerLevel level, ServerPlayer owner, RingEntity ring, Vec3 here, Vec3 next) {
        Vec3 way = next.subtract(here).normalize();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, owner, here, next, 1.0F);
        Vec3 end = wall != null ? wall.point() : next;
        BlockHitResult block = level.clip(new ClipContext(here, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ring));
        boolean solid = block.getType() == HitResult.Type.BLOCK;
        if (solid) {
            end = block.getLocation();
        }
        EntityHitResult hit = Raycasts.entityBetween(level, owner, here, end, 0.35, e -> victim(owner, e));
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            Vec3 at = target.getBoundingBox().getCenter();
            if (!Shelters.stops(owner, here, target, SHOT_DAMAGE)) {
                StonePowers.hurt(level, owner, target, ModDamageTypes.TEN_RINGS, SHOT_DAMAGE, ring);
                StonePowers.shove(target, at.subtract(way.multiply(1.0, 0.0, 1.0)), 2.0, 0.5, owner);
            }
            burst(level, owner, at, way, 3.0, 1.3, target);
            return hit.getLocation();
        }
        if (wall != null && !solid) {
            WandaAbilities.pay(wall, owner, SHOT_DAMAGE);
            burst(level, owner, end, way, 2.0, 0.0, null);
            return end.subtract(way.scale(0.3));
        }
        if (solid) {
            burst(level, owner, end, way, 3.0, 1.3, null);
            return end.subtract(way.scale(0.3));
        }
        return null;
    }

    /** The air bursts at {@code at}: it throws who is near, and hurts nobody. */
    private static void burst(ServerLevel level, ServerPlayer owner, Vec3 at, Vec3 way, double radius, double strength, @Nullable Entity except) {
        if (strength > 0.0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), e -> e != except && victim(owner, e))) {
                if (e.getBoundingBox().getCenter().distanceTo(at) <= radius + 0.5) {
                    StonePowers.shove(e, at.subtract(way.scale(0.5)), strength, 0.35, owner);
                }
            }
        }
        fx(owner, RingsFxPayload.BLAST, at, way, (int) (radius * 10.0));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.1F);
    }

    /** Whether the ring is one of his that are away. */
    static boolean owns(ServerPlayer owner, RingEntity ring) {
        State state = STATES.get(owner.getUUID());
        if (state != null) {
            for (Away a : state.away) {
                if (a.ring == ring) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A ring is back at his arms. */
    static void ringHome(ServerPlayer owner, RingEntity ring) {
        State state = STATES.get(owner.getUUID());
        if (state == null) {
            return;
        }
        for (Iterator<Away> it = state.away.iterator(); it.hasNext(); ) {
            Away a = it.next();
            if (a.ring == ring) {
                it.remove();
                if (a.loan != null) {
                    state.pool.giveBack(a.loan);
                    state.changed = true;
                    sound(owner, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.7F);
                }
            }
        }
    }

    /** Rings that are gone from the world any other way are on his arms again a moment later. */
    private static void lostRings(State state, long now) {
        for (Iterator<Away> it = state.away.iterator(); it.hasNext(); ) {
            Away a = it.next();
            if (a.ring.isRemoved()) {
                it.remove();
                state.pool.comeBack(a.loan, now + 10);
            }
        }
        state.steps.removeIf(r -> !r.solid());
    }

    // ---- G: the Ring Steps ----

    public static boolean toggleSteps(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.SHANG_CHI_STEPS)) {
            return false;
        }
        State state = state(player);
        if (state.stepLoan != null) {
            endSteps(player, state);
            player.displayClientMessage(Component.translatable("message.enhanced.shang_chi.steps_off").withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        state.stepLoan = borrow(player, state, STEP_RINGS, false);
        if (state.stepLoan == null) {
            return false;
        }
        state.lastPos = player.position();
        player.displayClientMessage(Component.translatable("message.enhanced.shang_chi.steps_on").withStyle(ChatFormatting.GOLD), true);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.2F);
        return true;
    }

    private static void endSteps(ServerPlayer player, State state) {
        if (state.stepLoan == null) {
            return;
        }
        liftSteps(state);
        state.pool.comeBack(state.stepLoan, player.level().getGameTime() + 8);
        state.stepLoan = null;
        state.changed = true;
        sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.9F);
    }

    /** Every step flies back to him. */
    private static void liftSteps(State state) {
        for (RingEntity ring : state.steps) {
            ring.goBack();
        }
        state.steps.clear();
    }

    /** Whether his feet have no use for steps now. */
    private static boolean noSteps(ServerPlayer player) {
        return player.getAbilities().flying || player.isInWater() || player.isInLava() || player.isPassenger() || player.isFallFlying()
                || player.isSpectator() || player.isSleeping() || player.onClimbable();
    }

    private static void stepsTick(ServerPlayer player, PowerData data, State state) {
        if (state.stepLoan == null) {
            return;
        }
        if (!data.has(HeroAbility.SHANG_CHI_STEPS)) {
            endSteps(player, state);
            return;
        }
        Vec3 pos = player.position();
        Vec3 moved = pos.subtract(state.lastPos);
        state.lastPos = pos;
        if (moved.lengthSqr() > 9.0) {
            moved = Vec3.ZERO; // (he was carried off somewhere else)
        }
        if (noSteps(player) || player.isShiftKeyDown()) {
            liftSteps(state); // (Sneak: he lets himself fall)
            return;
        }
        // his client is ahead of us by the way there and back: the ring lies where he will be
        int lag = Math.min(8, 2 + player.connection.latency() / 50);
        RingEntity on = stepUnder(state, pos, 1.6);
        double fall = Math.max(0.0, -moved.y);
        double drop = moved.y > 0.02 ? 0.0 : fall * lag + 0.04 * lag * lag;
        double depth = Math.max(0.3, drop + 0.1);
        double ground = groundBelow(player, depth + 1.2);
        Vec3 ahead = new Vec3(moved.x, 0.0, moved.z).scale(lag);
        if (on != null) {
            player.resetFallDistance();
            ((ServerGamePacketListenerImplAccessor) player.connection).enhanced$setAboveGroundTickCount(0);
            // he walks off its edge: the next one lies down before him, level with it
            Vec3 then = pos.add(ahead).add(new Vec3(moved.x, 0.0, moved.z).scale(2.0));
            boolean standing = Math.abs(pos.y - on.top()) < 0.1;
            if (standing && moved.horizontalDistanceSqr() > 4.0E-4 && stepUnder(state, new Vec3(then.x, pos.y, then.z), 0.3) == null
                    && ground > 0.6) {
                Vec3 dir = new Vec3(moved.x, 0.0, moved.z).normalize();
                lay(player, state, new Vec3(then.x, on.top(), then.z).add(dir.scale(0.55)));
            }
            return;
        }
        if (ground <= Math.max(1.3, depth + 0.4)) {
            if (player.onGround()) {
                liftSteps(state); // (on the ground again)
            }
            return;
        }
        if (moved.y <= 0.02 && !player.onGround()) {
            lay(player, state, pos.add(ahead).subtract(0.0, depth, 0.0));
            player.resetFallDistance();
        }
    }

    /** The step he stands on or comes down on: within {@code below} blocks under these feet. */
    @Nullable
    private static RingEntity stepUnder(State state, Vec3 feet, double below) {
        double half = RingEntity.STEP_WIDTH * 0.5 + 0.25;
        for (int i = state.steps.size() - 1; i >= 0; i--) {
            RingEntity ring = state.steps.get(i);
            if (Math.abs(ring.getX() - feet.x) <= half && Math.abs(ring.getZ() - feet.z) <= half && ring.top() <= feet.y + 0.15
                    && feet.y - ring.top() <= below) {
                return ring;
            }
        }
        return null;
    }

    /** How far under his feet the ground is ({@code far} if it is farther). */
    private static double groundBelow(ServerPlayer player, double far) {
        double half = player.getBbWidth() * 0.5;
        double nearest = far;
        for (int i = 0; i < 5; i++) {
            Vec3 at = player.position().add(i == 0 ? 0.0 : (i & 1) == 0 ? half : -half, 0.05, i == 0 ? 0.0 : i > 2 ? half : -half);
            BlockHitResult hit = player.level().clip(new ClipContext(at, at.subtract(0.0, far + 0.05, 0.0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                nearest = Math.min(nearest, at.y - 0.05 - hit.getLocation().y);
            }
        }
        return nearest;
    }

    /** A ring grows and lies down with its top at {@code top}; of the two before it, the one farther behind comes back. */
    private static void lay(ServerPlayer player, State state, Vec3 top) {
        while (state.steps.size() >= STEP_RINGS) {
            state.steps.remove(0).goBack();
        }
        RingEntity ring = RingEntity.step(player.serverLevel(), player, top);
        state.steps.add(ring);
        state.away.add(new Away(ring, null));
        player.serverLevel().playSound(null, top.x, top.y, top.z, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 1.0F, 1.1F);
    }

    /** He leapt off the air on his client ({@code RingLeapPayload}): a ring is there under his feet. */
    public static void leapt(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        long now = player.level().getGameTime();
        if (state == null || state.stepLoan == null || now - state.lastLeap < 4 || !player.isAlive() || noSteps(player)
                || !Powers.get(player).has(HeroAbility.SHANG_CHI_STEPS) || groundBelow(player, 0.3) < 0.2) {
            return;
        }
        state.lastLeap = now;
        lay(player, state, player.position().subtract(0.0, 0.1, 0.0));
        player.resetFallDistance();
        fx(player, RingsFxPayload.LEAP, player.position(), Vec3.ZERO, 10);
    }

    // ---- V: the Ring Whip ----

    public static boolean lash(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (!data.has(HeroAbility.SHANG_CHI_WHIP) || state.act != Act.NONE || !data.isReady(HeroAbility.SHANG_CHI_WHIP, now)) {
            return false;
        }
        state.loan = borrow(player, state, WHIP_RINGS, true);
        if (state.loan == null) {
            return false;
        }
        act(state, Act.LASH, now);
        data.startCooldown(HeroAbility.SHANG_CHI_WHIP, now, WHIP_TICKS + WHIP_REST);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.0F);
        return true;
    }

    /** The whip cracks: everyone in the wide arc before him is struck and thrown. */
    private static void crack(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WHIP_REACH), e -> victim(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double far = to.length();
            if (far > WHIP_REACH + e.getBbWidth() * 0.5 || far > 1.5 && to.normalize().dot(look) < 0.55 || !player.hasLineOfSight(e)
                    || Shelters.stops(player, e, WHIP_DAMAGE)) {
                continue;
            }
            StonePowers.hurt(level, player, e, ModDamageTypes.TEN_RINGS, WHIP_DAMAGE, null);
            StonePowers.shove(e, player.position(), 1.3, 0.4, player);
            fx(player, RingsFxPayload.BLAST, e.getBoundingBox().getCenter(), look, 14);
        }
        Vec3 tip = eye.add(look.scale(WHIP_REACH * 0.7));
        level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 1.5F);
    }

    public static boolean capture(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (!data.has(HeroAbility.SHANG_CHI_CATCH) || state.act != Act.NONE || !data.isReady(HeroAbility.SHANG_CHI_CATCH, now)) {
            return false;
        }
        EntityHitResult hit = Raycasts.entity(player, CATCH_RANGE, 0.5, e -> victim(player, e), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            say(player, "message.enhanced.shang_chi.nobody");
            return false;
        }
        if (!holdable(target)) {
            say(player, "message.enhanced.shang_chi.too_strong");
            return false;
        }
        state.loan = borrow(player, state, WHIP_RINGS, true);
        if (state.loan == null) {
            return false;
        }
        data.startCooldown(HeroAbility.SHANG_CHI_CATCH, now, CATCH_REST);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.0F);
        sound(player, SoundEvents.CHAIN_PLACE, 1.2F, 1.3F);
        if (Shelters.stops(player, target, WHIP_DAMAGE)) {
            finish(player, state, target.getBoundingBox().getCenter(), 10);
            return true;
        }
        state.target = target;
        act(state, Act.CATCH, now);
        Vec3 to = target.position().subtract(player.position());
        double far = to.length();
        state.anchor = far > 6.0 ? player.position().add(to.scale(6.0 / far)) : target.position();
        disarm(target);
        return true;
    }

    /** Whether the Rings can hold it: not a great boss, nor a player who cannot be touched. */
    private static boolean holdable(LivingEntity target) {
        return !WitchLevels.isBoss(target) && !(target instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /**
     * The whip tears what it holds out of its hand: a creature drops it, a player finds it in his bag (nothing of his is
     * lost). A hero's own weapon stays with him.
     */
    private static void disarm(LivingEntity target) {
        ItemStack held = target.getMainHandItem();
        if (held.isEmpty() || BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace().equals(Enhanced.MODID)
                || BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace().equals(Enhanced.MODID)) {
            return;
        }
        if (target instanceof Player player) {
            for (int i = 9; i < 36; i++) {
                if (player.getInventory().getItem(i).isEmpty()) {
                    player.getInventory().setItem(i, held.copy());
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    return;
                }
            }
            return;
        }
        ItemEntity fallen = new ItemEntity(target.level(), target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), held.copy());
        fallen.setDefaultPickUpDelay();
        target.level().addFreshEntity(fallen);
        target.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** V again: he swings the whip and lets the creature go along his look. */
    private static void hurl(ServerPlayer player, PowerData data, State state) {
        LivingEntity target = state.target;
        if (target == null) {
            return;
        }
        Vec3 at = target.getBoundingBox().getCenter();
        Vec3 look = player.getLookAngle();
        finish(player, state, at, 10);
        StonePowers.hurt(player.serverLevel(), player, target, ModDamageTypes.TEN_RINGS, HURL_DAMAGE, null);
        StonePowers.shove(target, target.position().subtract(look.multiply(1.0, 0.0, 1.0)), 2.6, 0.55 + Math.max(0.0, look.y) * 0.6, player);
        fx(player, RingsFxPayload.HURL, at, look, 20);
        sound(player, SoundEvents.WIND_CHARGE_BURST.value(), 1.0F, 0.9F);
    }

    /** Keeps the held creature at {@code at}, its feet there: it cannot leave, and cannot strike. */
    private static void hold(LivingEntity target, Vec3 at, ServerPlayer owner) {
        target.addEffect(new MobEffectInstance(ModEffects.RING_BOUND, 6, 0, false, false, true), owner);
        target.resetFallDistance();
        Vec3 pull = at.subtract(target.position());
        double far = pull.length();
        if (target instanceof ServerPlayer held) {
            ((ServerGamePacketListenerImplAccessor) held.connection).enhanced$setAboveGroundTickCount(0);
            if (far > 3.5) {
                held.teleportTo(at.x, at.y, at.z);
            }
            held.setDeltaMovement(far > 0.8 ? pull.scale(0.8 / far) : pull.scale(0.6));
            held.hurtMarked = true;
            return;
        }
        target.setDeltaMovement(Vec3.ZERO);
        target.move(MoverType.SELF, far > 0.8 ? pull.scale(0.8 / far) : pull.scale(0.6));
        target.setDeltaMovement(Vec3.ZERO);
        target.hurtMarked = true;
    }

    // ---- B: the Ring Shield ----

    public static boolean raiseShield(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (!data.has(HeroAbility.SHANG_CHI_SHIELD) || state.act != Act.NONE || !data.isReady(HeroAbility.SHANG_CHI_SHIELD, now)) {
            return false;
        }
        state.loan = borrow(player, state, SHIELD_RINGS, false);
        if (state.loan == null) {
            return false;
        }
        state.letGo = false;
        act(state, Act.SHIELD, now);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.8F);
        sound(player, SoundEvents.BEACON_ACTIVATE, 0.7F, 1.8F);
        return true;
    }

    private static void endShield(ServerPlayer player, PowerData data, State state) {
        long now = player.level().getGameTime();
        data.startCooldown(HeroAbility.SHANG_CHI_SHIELD, now, SHIELD_REST);
        finish(player, state, player.getEyePosition().add(player.getLookAngle().scale(1.4)).subtract(0.0, 0.3, 0.0), 6);
    }

    /** The spinning rings push the air before him: everyone on that side is thrown far. */
    private static void wave(ServerPlayer player, boolean first) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WAVE_REACH), e -> victim(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > WAVE_REACH || to.length() > 1.0 && to.normalize().dot(look) < 0.5 || !player.hasLineOfSight(e)
                    || Shelters.stops(player, e, 2.0F)) {
                continue;
            }
            StonePowers.shove(e, player.position(), first ? 2.2 : 1.7, 0.45, player);
        }
        fx(player, RingsFxPayload.WAVE, eye.add(look.scale(1.5)).subtract(0.0, 0.3, 0.0), look, (int) (WAVE_REACH * 10.0));
        sound(player, SoundEvents.WIND_CHARGE_BURST.value(), 0.8F, 0.8F);
    }

    /** Whether his spinning rings are between him and {@code from}. */
    public static boolean guards(Player player, @Nullable Vec3 from) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.act != Act.SHIELD || from == null) {
            return false;
        }
        Vec3 to = from.subtract(player.getEyePosition());
        return to.lengthSqr() < 1.0E-4 || to.normalize().dot(player.getLookAngle()) >= SHIELD_COS;
    }

    // ---- N: the Energy Vortex ----

    public static boolean vortex(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (state.act == Act.VORTEX_SPIN) {
            if (now - state.since >= VORTEX_SOONEST) {
                closeFist(player, state, now);
            }
            return true;
        }
        if (!data.has(HeroAbility.SHANG_CHI_VORTEX) || state.act != Act.NONE || !data.isReady(HeroAbility.SHANG_CHI_VORTEX, now)) {
            return false;
        }
        EntityHitResult hit = Raycasts.entity(player, VORTEX_RANGE, 0.8, e -> victim(player, e), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) {
            say(player, "message.enhanced.shang_chi.nobody");
            return false;
        }
        state.loan = borrow(player, state, VORTEX_RINGS, false);
        if (state.loan == null) {
            return false;
        }
        data.startCooldown(HeroAbility.SHANG_CHI_VORTEX, now, VORTEX_REST);
        state.target = target;
        state.anchor = target.position();
        act(state, Act.VORTEX_FLY, now);
        sound(player, SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.0F, 1.2F);
        sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.7F);
        return true;
    }

    private static void closeFist(ServerPlayer player, State state, long now) {
        state.energy = Math.min(1.0F, (now - state.since) / (float) VORTEX_SPIN);
        act(state, Act.VORTEX_CRUSH, now);
        sound(player, SoundEvents.BEACON_DEACTIVATE, 1.4F, 1.7F);
    }

    private static void vortexTick(ServerPlayer player, State state, long now) {
        LivingEntity target = state.target;
        ServerLevel level = player.serverLevel();
        if (target == null || !target.isAlive() || target.level() != level || target.distanceTo(player) > 64.0F) {
            finish(player, state, target != null ? target.getBoundingBox().getCenter() : state.anchor, 14);
            return;
        }
        long t = now - state.since;
        Vec3 at = target.getBoundingBox().getCenter();
        if (state.act == Act.VORTEX_FLY) {
            if (t >= VORTEX_FLY) {
                if (Shelters.stops(player, target, VORTEX_LEAST)) {
                    finish(player, state, at, 14); // (a shield round it: the rings cannot close on it)
                    return;
                }
                state.anchor = target.position().add(0.0, holdable(target) ? 0.8 : 0.0, 0.0);
                act(state, Act.VORTEX_SPIN, now);
            }
            return;
        }
        if (holdable(target)) {
            hold(target, state.anchor, player);
        }
        if (state.act == Act.VORTEX_SPIN) {
            if (t % 8 == 0) {
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 1.4F, 0.7F + 0.9F * t / VORTEX_SPIN);
            }
            if (t >= VORTEX_SPIN) {
                closeFist(player, state, now);
            }
            return;
        }
        if (t < VORTEX_CRUSH) {
            return;
        }
        // all the energy goes off in it, and the air throws the rest back
        fx(player, RingsFxPayload.BOOM, at, Vec3.ZERO, (int) (25 + 25 * state.energy));
        StonePowers.hurt(level, player, target, ModDamageTypes.TEN_RINGS, VORTEX_LEAST + (VORTEX_MOST - VORTEX_LEAST) * state.energy, null);
        StonePowers.shove(target, player.position(), 1.6, 0.6, player);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(5.0), e -> e != target && victim(player, e))) {
            if (!Shelters.stops(player, at, e, 8.0F)) {
                StonePowers.hurt(level, player, e, ModDamageTypes.TEN_RINGS, 8.0F, null);
                StonePowers.shove(e, at, 1.6, 0.45, player);
            }
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6F, 1.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 2.0F, 0.6F);
        finish(player, state, at, 20);
    }

    // ---- the punch ----

    /** What the rings on the striking arm add to a blow of his bare fist (0: none there). */
    static float punch(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.SHANG_CHI_PUNCH) || !wears(data) || !player.getMainHandItem().isEmpty()) {
            return 0.0F;
        }
        return state(player).pool.main() * PUNCH_PER_RING * (float) data.bodyScale(HeroAbility.SHANG_CHI_PUNCH);
    }

    /** The ringed fist landed with its whole weight: the air bursts behind the one it struck and throws him far. */
    static void punched(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 at = target.getBoundingBox().getCenter();
        StonePowers.shove(target, player.position(), 1.7, 0.45, player);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2.5), e -> e != target && victim(player, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(player.getEyePosition());
            if (to.normalize().dot(look) > 0.4) {
                StonePowers.shove(e, player.position(), 1.1, 0.35, player);
            }
        }
        fx(player, RingsFxPayload.PUNCH, at, look, 22);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        if (!wears(data)) {
            return;
        }
        State state = state(player);
        long now = player.level().getGameTime();
        if (state.lastTick == now) {
            return;
        }
        state.lastTick = now;
        state.data = data;
        if (state.level != player.serverLevel()) {
            if (state.level != null) {
                dropAll(state); // (another world: the Rings came with him)
                state = state(player);
                state.lastTick = now;
            }
            state.level = player.serverLevel();
            state.lastPos = player.position();
        }
        lostRings(state, now);
        if (state.pool.tick(now)) {
            state.changed = true;
            sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.6F);
        }
        stepsTick(player, data, state);
        long t = now - state.since;
        switch (state.act) {
            case LASH -> {
                if (t == WHIP_CRACK) {
                    crack(player);
                }
                if (t >= WHIP_TICKS) {
                    finish(player, state, player.getEyePosition().add(player.getLookAngle().scale(2.5)), 5);
                }
            }
            case CATCH -> {
                LivingEntity target = state.target;
                if (target == null || !target.isAlive() || target.level() != player.level() || t >= CATCH_TICKS
                        || target.distanceTo(player) > 24.0F) {
                    finish(player, state, target != null ? target.getBoundingBox().getCenter() : state.anchor, 10);
                } else {
                    hold(target, state.anchor, player);
                }
            }
            case SHIELD -> {
                if (!data.has(HeroAbility.SHANG_CHI_SHIELD) || t >= SHIELD_LONGEST || state.letGo) {
                    endShield(player, data, state);
                } else if (t % WAVE_EVERY == 4) {
                    wave(player, t == 4);
                }
            }
            case VORTEX_FLY, VORTEX_SPIN, VORTEX_CRUSH -> vortexTick(player, state, now);
            default -> {
            }
        }
        if (state.changed || now - state.lastSent >= 20) {
            state.changed = false;
            state.lastSent = now;
            Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 128.0,
                    new RingsPayload(player.getId(), state.pool.main(), state.pool.off(), state.act.ordinal(),
                            state.target != null ? state.target.getId() : -1, state.since, state.stepLoan != null));
        }
    }

    // ---- the body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.SHANG_CHI_BODY);
        double k = on ? data.bodyScale(HeroAbility.SHANG_CHI_BODY) : 0.0;
        set(player, Attributes.MOVEMENT_SPEED, BODY_SPEED, SPEED_BONUS * k, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.ATTACK_DAMAGE, BODY_STRENGTH, STRENGTH_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MAX_HEALTH, OLD_HEALTH, 0.0, false, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount,
            boolean present, AttributeModifier.Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (present) {
            if (existing == null || existing.amount() != amount || existing.operation() != operation) {
                instance.removeModifier(id);
                instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
            }
        } else if (existing != null) {
            instance.removeModifier(id);
            if (entity.getHealth() > entity.getMaxHealth()) {
                entity.setHealth(entity.getMaxHealth());
            }
        }
    }

    // ---- helpers ----

    /** About where one of his hands is before him. */
    static Vec3 hand(Player player, boolean right) {
        double yaw = Math.toRadians(player.getYRot());
        double side = right ? -0.38 : 0.38;
        return player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(Math.cos(yaw) * side, -0.4, Math.sin(yaw) * side);
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void fx(ServerPlayer player, int kind, Vec3 at, Vec3 dir, int size) {
        Net.sendToPlayersNear(player.serverLevel(), null, at.x, at.y, at.z, 96.0, new RingsFxPayload(kind, player.getId(), at, dir, size));
    }

    // ---- for the tests and the pictures ----

    /** How many rings are on his arms now. */
    public static int rings(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? RingPool.ALL : state.pool.left();
    }

    public static Act acting(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? Act.NONE : state.act;
    }

    public static boolean stepping(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.stepLoan != null;
    }

    // ---- the end ----

    /** Lets go of everything he had out: whom he held is free, the rings in the world are gone, all ten are his again. */
    private static void dropAll(State state) {
        for (Away a : state.away) {
            a.ring.discard();
        }
        if (state.target != null) {
            state.target.removeEffect(ModEffects.RING_BOUND);
        }
        STATES.values().remove(state);
    }

    static void forget(UUID id) {
        State state = STATES.get(id);
        if (state != null) {
            dropAll(state);
        }
    }

    /** The hands of whose data this is let go (he died, was bound or lost the power): his next tick lowers the shield. */
    static void stopHold(PowerData data) {
        for (State state : STATES.values()) {
            if (state.data == data && state.act == Act.SHIELD) {
                state.letGo = true;
            }
        }
    }

    static void clear() {
        STATES.clear();
    }

    private ShangChiAbilities() {
    }
}
