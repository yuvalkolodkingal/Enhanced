package com.kolodkingal.enhanced.rogue;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rogue (3.23): Anna Marie of the X-Men, Eilon's ask. One power, one of the strongest: her touch.
 *
 * <p><b>Absorption.</b> Every blow of hers (her fist, a weapon in her hand, her touch on R, her punch on N) takes a little of
 * the life of what it strikes ({@link #DRAIN}: it loses it, and she has it as extra hearts for {@link #STOLEN_TICKS} after her
 * last theft, up to {@link #STOLEN_MAX}; the victim can heal it back). A blow on a creature with a hero's powers (a player,
 * or Thanos, Apocalypse, Hela) takes those powers too: blows in a row, each within {@link #CHAIN_TICKS} (10 seconds) of the
 * one before, hold them longer: one blow 20 minutes, two an hour, three three hours, ten for ever. A broken chain begins
 * again at one (a hold she already has is never shortened). {@link RogueRules} says whose powers she can take and which.
 *
 * <p><b>The powers on her keys.</b> H steps through the powers she holds (and her own keys again); with one on them, her
 * five keys are that hero's (as Billy the Demiurge's Magic Types are: {@code PowerData.borrowed}), his body is hers, and she
 * still flies and still absorbs. Sneak + H changes her look. A power leaves her when its time is up.
 *
 * <p><b>Her own keys.</b> R the Absorbing Touch (her bare hand on what she looks at, 5 blocks), G flight, V the Life Drain
 * (every enemy round her gives up some of its life), B the powers she holds (and how long each is left), N the blow of the
 * strength she took from Ms. Marvel in the comics. Her body ({@link HeroAbility#ROGUE_BODY}) is that strength and toughness.
 */
public final class RogueAbilities {
    // ---- the absorption ----
    /** A blow in a row must come within this many ticks of the one before (10 seconds). */
    public static final int CHAIN_TICKS = 200;
    /** Blows on one creature closer together than this (ticks) count as one. */
    public static final int MIN_BLOW_GAP = 8;
    public static final long TWENTY_MINUTES = 20L * 60 * 20;
    public static final long ONE_HOUR = 60L * 60 * 20;
    public static final long THREE_HOURS = 3L * 60 * 60 * 20;
    /** Blows in a row that make a power hers for ever. */
    public static final int FOREVER_BLOWS = 10;
    /** The life each blow takes (one heart). */
    public static final float DRAIN = 2.0F;
    /** How much stolen life she can carry at once (ten hearts). */
    public static final float STOLEN_MAX = 20.0F;
    /** How long the stolen life stays with her after her last theft (two minutes). */
    public static final int STOLEN_TICKS = 2400;
    /** What touching a cosmic being costs her. */
    public static final float COSMIC_PRICE = 4.0F;
    /** What the gamma costs her the first time she takes the Hulk's power. */
    public static final float GAMMA_PRICE = 4.0F;
    /** What the chaos costs her the first time she takes the Scarlet Witch's or Billy's. */
    public static final float CHAOS_PRICE = 3.0F;

    // ---- her keys ----
    public static final double TOUCH_RANGE = 5.0;
    public static final int TOUCH_COOLDOWN = 10;
    public static final float TOUCH_DAMAGE = 3.0F;
    public static final double DRAIN_RADIUS = 6.0;
    public static final float DRAIN_AMOUNT = 4.0F;
    public static final int DRAIN_COOLDOWN = 300;
    public static final double PUNCH_RANGE = 4.5;
    public static final float PUNCH_DAMAGE = 12.0F;
    public static final int PUNCH_COOLDOWN = 60;

    // ---- the body ----
    private static final ResourceLocation BODY_ATTACK = Enhanced.id("rogue_attack");
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("rogue_armor");
    private static final ResourceLocation BODY_TOUGHNESS = Enhanced.id("rogue_toughness");
    private static final ResourceLocation BODY_KNOCKBACK = Enhanced.id("rogue_knockback");
    private static final ResourceLocation STOLEN_HEALTH = Enhanced.id("rogue_stolen_health");
    public static final double ATTACK_BONUS = 5.0;
    public static final double ARMOR_BONUS = 8.0;
    public static final double TOUGHNESS_BONUS = 4.0;
    public static final double KNOCKBACK_RESISTANCE = 0.4;

    /** Her green and the gold of a taken power. */
    public static final int GREEN = 0x3E8E3A;
    public static final int GOLD = 0xF2D13A;

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Set while her own keys hurt something, so that the blow is not counted twice by {@link RogueEvents}. */
    static boolean striking;

    /** What each Rogue carries from tick to tick (not saved: her powers are, in {@link RogueState}). */
    static final class State {
        final Map<UUID, Chain> chains = new HashMap<>();
        float stolen;
        long stolenUntil;
        long lastCosmic = Long.MIN_VALUE / 2;
    }

    /** Blows in a row on one creature. */
    static final class Chain {
        int blows;
        long last;
        long lastStrike = Long.MIN_VALUE / 2;
    }

    static State state(UUID id) {
        return STATES.computeIfAbsent(id, k -> new State());
    }

    /** The clock her powers' times are kept in (the overworld's, the same in every dimension). */
    public static long now(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    // ---- the absorption ----

    /**
     * A blow of hers landed on {@code target} (from {@link RogueEvents}, and her own keys): its life, and its powers.
     * Returns the hold she now has on its power (a time in ticks, {@link RogueState#PERMANENT}), or 0 when she took none.
     */
    public static long struck(ServerPlayer rogue, LivingEntity target) {
        if (target == rogue || !target.isAlive() || rogue.isSpectator()) {
            return 0;
        }
        PowerData data = Powers.get(rogue);
        if (data.power() != Power.ROGUE && !data.has(HeroAbility.ROGUE_ABSORPTION)) {
            return 0;
        }
        State state = state(rogue.getUUID());
        long now = now(rogue);
        Chain chain = state.chains.computeIfAbsent(target.getUUID(), k -> new Chain());
        if (now - chain.lastStrike < MIN_BLOW_GAP) {
            return 0; // (blows faster than a body can be hurt again count once)
        }
        chain.lastStrike = now;
        steal(rogue, DRAIN);
        ServerLevel level = rogue.serverLevel();
        stream(level, target, rogue, 6);
        if (data.power() != Power.ROGUE) {
            return 0; // (a custom hero with her absorption takes life only: the powers need her own body)
        }
        RogueRules.Verdict verdict = RogueRules.verdict(target);
        Power taken = RogueRules.powerOf(target);
        switch (verdict) {
            case NONE -> {
                return 0;
            }
            case MACHINE -> {
                say(rogue, Component.translatable("message.enhanced.rogue.machine", taken.displayName()), ChatFormatting.GRAY);
                return 0;
            }
            case COSMIC -> {
                if (now - state.lastCosmic >= 20) {
                    state.lastCosmic = now;
                    pay(rogue, COSMIC_PRICE);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, rogue.getX(), rogue.getY() + 1.0, rogue.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
                    sound(level, rogue.position(), SoundEvents.ELDER_GUARDIAN_CURSE, 0.6F, 1.6F);
                }
                say(rogue, Component.translatable("message.enhanced.rogue.cosmic", taken.displayName()), ChatFormatting.DARK_RED);
                return 0;
            }
            case TAKE -> {
            }
        }
        chain.blows = chain.blows > 0 && now - chain.last <= CHAIN_TICKS ? chain.blows + 1 : 1;
        chain.last = now;
        int steps = chain.blows / RogueRules.blowsPerStep(taken);
        if (steps <= 0) {
            say(rogue, Component.translatable("message.enhanced.rogue.divine", taken.displayName()), ChatFormatting.AQUA);
            return 0;
        }
        long hold = holdFor(steps);
        LinkedHashMap<Power, Long> held = RogueState.held(data);
        Power active = RogueState.active(data);
        boolean first = !held.containsKey(taken);
        Long before = held.get(taken);
        long until = hold == RogueState.PERMANENT ? RogueState.PERMANENT : now + hold;
        if (before != null && (before == RogueState.PERMANENT || until != RogueState.PERMANENT && before > until)) {
            until = before;
        }
        held.put(taken, until);
        if (active == Power.NONE && first) {
            active = taken; // (her first taste of a power goes straight onto her keys)
        }
        RogueState.write(data, active, held);
        if (first) {
            price(rogue, taken);
        }
        level.sendParticles(new EnergyParticleOptions(GOLD, 1.3F), rogue.getX(), rogue.getY() + 1.0, rogue.getZ(), 24, 0.5, 0.8, 0.5, 0.1);
        sound(level, rogue.position(), SoundEvents.BEACON_POWER_SELECT, 0.7F, first ? 1.5F : 1.9F);
        say(rogue, Component.translatable("message.enhanced.rogue.absorbed", taken.displayName(), holdName(hold),
                chain.blows), ChatFormatting.GOLD);
        Powers.syncIfDirty(rogue);
        return hold;
    }

    /** The hold blows in a row give: one 20 minutes, two an hour, three to nine three hours, ten for ever. */
    public static long holdFor(int steps) {
        if (steps >= FOREVER_BLOWS) {
            return RogueState.PERMANENT;
        }
        if (steps >= 3) {
            return THREE_HOURS;
        }
        return steps == 2 ? ONE_HOUR : TWENTY_MINUTES;
    }

    /** What taking a hard power costs her the first time. */
    private static void price(ServerPlayer rogue, Power taken) {
        float price = switch (taken) {
            case HULK, RED_HULK -> GAMMA_PRICE;
            case SCARLET_WITCH, BILLY -> CHAOS_PRICE;
            default -> 0.0F;
        };
        if (price > 0.0F) {
            pay(rogue, price);
            say(rogue, Component.translatable(price == GAMMA_PRICE ? "message.enhanced.rogue.gamma"
                    : "message.enhanced.rogue.chaos"), ChatFormatting.RED);
        }
    }

    /** The life a power costs her: taken straight from her (never her last half heart), with the sting of a hurt. */
    static void pay(ServerPlayer rogue, float price) {
        rogue.setHealth(Math.max(1.0F, rogue.getHealth() - price));
        sound(rogue.serverLevel(), rogue.position(), SoundEvents.PLAYER_HURT, 1.0F, 1.2F);
    }

    /** She takes {@code amount} life: extra hearts for a while, and healing. */
    public static void steal(ServerPlayer rogue, float amount) {
        State state = state(rogue.getUUID());
        state.stolen = Math.min(STOLEN_MAX, state.stolen + amount);
        state.stolenUntil = rogue.level().getGameTime() + STOLEN_TICKS;
        applyStolen(rogue, state);
        rogue.heal(amount);
    }

    private static void applyStolen(ServerPlayer rogue, State state) {
        set(rogue, Attributes.MAX_HEALTH, STOLEN_HEALTH, state.stolen, state.stolen > 0.0F, AttributeModifier.Operation.ADD_VALUE);
        if (rogue.getHealth() > rogue.getMaxHealth()) {
            rogue.setHealth(rogue.getMaxHealth());
        }
    }

    // ---- H: the powers on her keys ----

    /**
     * H (+1) as Rogue with powers to choose from: the next of them on her keys (after the last, her own again). Sneak + H
     * (and H with none) is her look. Returns whether the key was hers.
     */
    public static boolean cycle(ServerPlayer rogue, PowerData data, int step) {
        if (data.power() != Power.ROGUE || step < 0) {
            return false;
        }
        LinkedHashMap<Power, Long> held = RogueState.held(data);
        if (held.isEmpty()) {
            return false;
        }
        List<Power> order = new ArrayList<>();
        order.add(Power.NONE);
        order.addAll(held.keySet());
        int i = order.indexOf(RogueState.active(data));
        choose(rogue, data, order.get((i + 1) % order.size()));
        return true;
    }

    /** Puts a held power (or {@link Power#NONE}, her own) on her keys: whatever the one before left in the world ends. */
    public static void choose(ServerPlayer rogue, PowerData data, Power power) {
        Power before = RogueState.active(data);
        if (before == power) {
            return;
        }
        if (before != Power.NONE) {
            PowerTicker.heroEnd(before, rogue, data);
        }
        PowerTicker.stopHoldAbilities(data);
        RogueState.write(data, power, RogueState.held(data));
        Powers.syncIfDirty(rogue);
        ServerLevel level = rogue.serverLevel();
        level.sendParticles(new EnergyParticleOptions(power == Power.NONE ? GREEN : power.color, 1.3F), rogue.getX(),
                rogue.getY() + 1.0, rogue.getZ(), 30, 0.5, 0.9, 0.5, 0.12);
        sound(level, rogue.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.5F);
        say(rogue, power == Power.NONE ? Component.translatable("message.enhanced.rogue.own_keys")
                : Component.translatable("message.enhanced.rogue.keys", power.displayName()), ChatFormatting.GOLD);
    }

    // ---- the keys ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        Power borrowed = data.borrowed();
        if (borrowed != Power.NONE) {
            if (down && !RogueRules.keyAllowed(borrowed, ability, alt)) {
                say(player, Component.translatable(RogueRules.refusal(borrowed)), ChatFormatting.GRAY);
                return;
            }
            AbilityHandler.heroKey(borrowed, player, data, ability, down, alt);
            return;
        }
        if (!down || player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> touch(player, data);
            case 2 -> PowerTicker.toggleFlight(player);
            case 3 -> drain(player, data);
            case 4 -> list(player, data);
            case 5 -> punch(player, data);
            default -> {
            }
        }
    }

    /** R: her bare hand on the creature she looks at: a blow, and all it takes. */
    @Nullable
    public static LivingEntity touch(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.isReady(HeroAbility.ROGUE_TOUCH, now)) {
            return null;
        }
        LivingEntity target = target(player, TOUCH_RANGE);
        if (target == null) {
            return null;
        }
        data.startCooldown(HeroAbility.ROGUE_TOUCH, now, TOUCH_COOLDOWN);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        hurt(player, target, TOUCH_DAMAGE + DRAIN);
        struck(player, target);
        return target;
    }

    /** V: every enemy round her gives up some of its life to her. Returns who did. */
    public static List<LivingEntity> drain(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        List<LivingEntity> drained = new ArrayList<>();
        if (!data.isReady(HeroAbility.ROGUE_DRAIN, now)) {
            return drained;
        }
        AABB area = player.getBoundingBox().inflate(DRAIN_RADIUS);
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, area, e -> mayHurt(player, e))) {
            if (e.distanceTo(player) <= DRAIN_RADIUS && hurt(player, e, DRAIN_AMOUNT)) {
                drained.add(e);
                stream(player.serverLevel(), e, player, 10);
            }
        }
        data.startCooldown(HeroAbility.ROGUE_DRAIN, now, DRAIN_COOLDOWN);
        if (!drained.isEmpty()) {
            steal(player, Math.min(STOLEN_MAX, DRAIN_AMOUNT * drained.size()));
        }
        sound(player.serverLevel(), player.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.4F);
        say(player, Component.translatable("message.enhanced.rogue.drain", drained.size()), ChatFormatting.GREEN);
        return drained;
    }

    /** B: the powers she holds, and how long each is left. */
    public static void list(ServerPlayer player, PowerData data) {
        LinkedHashMap<Power, Long> held = RogueState.held(data);
        if (held.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.enhanced.rogue.none").withStyle(ChatFormatting.GRAY), false);
            return;
        }
        long now = now(player);
        MutableComponent line = Component.translatable("message.enhanced.rogue.list").withStyle(ChatFormatting.GOLD);
        Power active = RogueState.active(data);
        for (Map.Entry<Power, Long> e : held.entrySet()) {
            long left = e.getValue() == RogueState.PERMANENT ? RogueState.PERMANENT : Math.max(0, e.getValue() - now);
            line.append(Component.literal("\n • ").withStyle(ChatFormatting.GRAY))
                    .append(e.getKey().displayName().copy().withStyle(s -> s.withColor(e.getKey().titleColor())))
                    .append(Component.literal(" ").append(timeLeft(left)).withStyle(ChatFormatting.WHITE));
            if (e.getKey() == active) {
                line.append(Component.translatable("message.enhanced.rogue.on_keys").withStyle(ChatFormatting.GREEN));
            }
        }
        player.displayClientMessage(line, false);
    }

    /** N: the blow of Ms. Marvel's strength: it hurts, hurls, and (it is a touch) absorbs. */
    @Nullable
    public static LivingEntity punch(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.isReady(HeroAbility.ROGUE_PUNCH, now)) {
            return null;
        }
        LivingEntity target = target(player, PUNCH_RANGE);
        data.startCooldown(HeroAbility.ROGUE_PUNCH, now, PUNCH_COOLDOWN);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        if (target == null) {
            return null;
        }
        hurt(player, target, PUNCH_DAMAGE);
        Vec3 look = player.getLookAngle();
        target.setDeltaMovement(target.getDeltaMovement().add(look.x * 2.4, 0.6, look.z * 2.4));
        target.hurtMarked = true;
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 1, 0, 0, 0, 0);
        sound(level, target.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.7F);
        struck(player, target);
        return target;
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        if (player.tickCount % 20 == 0) {
            expire(player, data);
        }
        Power borrowed = data.borrowed();
        if (borrowed != Power.NONE) {
            PowerTicker.heroTick(borrowed, player, data);
        }
    }

    /** Every player, every tick: the stolen life leaves her when its time is up (and whoever is no longer Rogue). */
    static void everyPlayerTick(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.stolen <= 0.0F) {
            return;
        }
        if (player.level().getGameTime() > state.stolenUntil) {
            state.stolen = 0.0F;
            applyStolen(player, state);
        }
    }

    /** The powers whose time is up leave her; the one on her keys too, and her keys are her own again. */
    public static void expire(ServerPlayer player, PowerData data) {
        LinkedHashMap<Power, Long> held = RogueState.held(data);
        if (held.isEmpty()) {
            return;
        }
        long now = now(player);
        Power active = RogueState.active(data);
        boolean changed = false;
        for (Iterator<Map.Entry<Power, Long>> it = held.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Power, Long> e = it.next();
            if (e.getValue() != RogueState.PERMANENT && e.getValue() <= now) {
                it.remove();
                changed = true;
                if (e.getKey() == active) {
                    PowerTicker.heroEnd(active, player, data);
                    PowerTicker.stopHoldAbilities(data);
                    active = Power.NONE;
                }
                say(player, Component.translatable("message.enhanced.rogue.faded", e.getKey().displayName()), ChatFormatting.GRAY);
            }
        }
        if (changed) {
            RogueState.write(data, active, held);
            Powers.syncIfDirty(player);
        }
    }

    // ---- the body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.power() == Power.ROGUE || data.has(HeroAbility.ROGUE_BODY);
        if (!on && player.getAttribute(Attributes.ARMOR).getModifier(BODY_ARMOR) == null) {
            return;
        }
        set(player, Attributes.ATTACK_DAMAGE, BODY_ATTACK, ATTACK_BONUS, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ARMOR, BODY_ARMOR, ARMOR_BONUS, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ARMOR_TOUGHNESS, BODY_TOUGHNESS, TOUGHNESS_BONUS, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, BODY_KNOCKBACK, KNOCKBACK_RESISTANCE, on, AttributeModifier.Operation.ADD_VALUE);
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
        }
    }

    // ---- helpers ----

    @Nullable
    static LivingEntity target(ServerPlayer player, double range) {
        EntityHitResult hit = Raycasts.entity(player, range, 0.5, e -> e instanceof LivingEntity living && mayHurt(player, living), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target) || !player.hasLineOfSight(target)) {
            return null;
        }
        return target;
    }

    static boolean mayHurt(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && AreaTargets.mayHurt(player, target, true);
    }

    static boolean hurt(ServerPlayer player, LivingEntity target, float amount) {
        striking = true;
        try {
            return StonePowers.hurt(player.serverLevel(), player, target, DamageTypes.PLAYER_ATTACK, amount, player);
        } finally {
            striking = false;
        }
    }

    /** Motes of her green and gold drawn from the victim to her. */
    static void stream(ServerLevel level, LivingEntity from, LivingEntity to, int count) {
        Vec3 a = from.position().add(0, from.getBbHeight() * 0.6, 0);
        Vec3 b = to.position().add(0, to.getBbHeight() * 0.6, 0);
        for (int i = 0; i < count; i++) {
            Vec3 p = a.lerp(b, i / (double) Math.max(1, count - 1));
            level.sendParticles(new EnergyParticleOptions(i % 2 == 0 ? GREEN : GOLD, 0.9F), p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.0);
        }
    }

    static Component holdName(long hold) {
        if (hold == RogueState.PERMANENT) {
            return Component.translatable("message.enhanced.rogue.forever");
        }
        return Component.translatable("message.enhanced.rogue.minutes", hold / 1200);
    }

    static Component timeLeft(long ticks) {
        if (ticks == RogueState.PERMANENT) {
            return Component.translatable("message.enhanced.rogue.forever");
        }
        long minutes = (ticks + 1199) / 1200;
        return Component.translatable("message.enhanced.rogue.left", minutes);
    }

    static void say(ServerPlayer player, Component message, ChatFormatting color) {
        player.displayClientMessage(message.copy().withStyle(color), true);
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- for the tests ----

    /** The stolen life she carries now. */
    public static float stolen(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0.0F : state.stolen;
    }

    /** Blows in a row she has struck on a creature (0: none, or the chain is cold). */
    public static int blows(Player player, LivingEntity target) {
        State state = STATES.get(player.getUUID());
        Chain chain = state == null ? null : state.chains.get(target.getUUID());
        return chain == null ? 0 : chain.blows;
    }

    /** (tests) Lets the chain on a creature go cold, as if more than 10 seconds had passed. */
    public static void coolChain(Player player, LivingEntity target) {
        State state = STATES.get(player.getUUID());
        Chain chain = state == null ? null : state.chains.get(target.getUUID());
        if (chain != null) {
            chain.last -= CHAIN_TICKS + 1;
            chain.lastStrike = Long.MIN_VALUE / 2;
        }
    }

    /** (tests) The next blow on a creature counts at once (as if a moment had passed, the chain still warm). */
    public static void nextBlow(Player player, LivingEntity target) {
        State state = STATES.get(player.getUUID());
        Chain chain = state == null ? null : state.chains.get(target.getUUID());
        if (chain != null) {
            chain.lastStrike = Long.MIN_VALUE / 2;
        }
    }

    // ---- the end ----

    static void endAll(ServerPlayer player, PowerData data) {
        Power borrowed = data.borrowed();
        if (borrowed != Power.NONE) {
            PowerTicker.heroEnd(borrowed, player, data);
        }
        State state = STATES.get(player.getUUID());
        if (state != null) {
            state.chains.clear();
        }
    }

    static void forget(UUID id) {
        State state = STATES.get(id);
        if (state != null) {
            state.chains.clear();
        }
    }

    static void clear() {
        STATES.clear();
    }
}
