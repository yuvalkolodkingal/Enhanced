package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.item.IceWeaponItem;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * Gambit (3.31): Remy LeBeau of the X-Men, Eilon's ask. He charges things with pink and violet energy until they explode.
 * <ul>
 * <li>R, the Kinetic Charge: what he holds glows in his hand (a card under half a second, a sword one second, a block two:
 * {@link ChargeSize}) and is thrown when it is full: at once if he let the key go, or when he lets go. It explodes where it
 * lands. R held with playing cards throws one after another;</li>
 * <li>G, the Steel Staff, and B, the staff wrapped in his energy ({@link GambitStaff});</li>
 * <li>V, the Charged Touch: a creature before him explodes after a moment and is thrown back; a wall after three seconds,
 * with the blocks round it.</li>
 * </ul>
 * His body ({@link HeroAbility#GAMBIT_BODY}): armour as a full suit of gold, a little faster, heals a little faster, and a
 * telepath holds him for half the time ({@link #telepathTicks}). N is empty. Numbers are constants (no config section).
 */
public final class GambitAbilities {
    // ---- the body ----
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("gambit_armor");
    private static final ResourceLocation BODY_SPEED = Enhanced.id("gambit_speed");
    /** A full suit of gold: 2 + 5 + 3 + 1. */
    public static final double ARMOR_BONUS = 11.0;
    public static final double SPEED_BONUS = 0.1;
    /** One health every this many ticks while hurt (a well-fed player heals one in 80). */
    public static final int HEAL_EVERY = 50;
    /** The longest a telepath without limits steers him. */
    private static final int LONGEST_HOLD = 200;

    // ---- the charge ----
    public static final int THROW_REST = 8;
    /** How long the throw is shown (less than a card's charge, so every card of a volley has its own throw). */
    private static final int THROW_SHOWN = 4;

    // ---- the touch ----
    public static final double TOUCH_RANGE = 4.5;
    public static final int TOUCH_COOLDOWN = 60;
    public static final int CREATURE_FUSE = 10;
    public static final int WALL_FUSE = 60;
    public static final float CREATURE_DAMAGE = 14.0F;
    public static final double CREATURE_RADIUS = 2.5;
    public static final float WALL_DAMAGE = 16.0F;
    public static final double WALL_RADIUS = 4.0;
    public static final double WALL_BREAKS = 3.0;

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** What each Gambit carries from tick to tick. */
    static final class State {
        long lastTick = Long.MIN_VALUE;
        long lastHeal;
        /** The charge: since when (-1: none), of what, and whether R is still held. */
        long chargedSince = -1;
        ItemStack thing = ItemStack.EMPTY;
        boolean held;
        boolean fullShown;
        /** Until when the throw is shown. */
        long throwUntil;
        /** Until when the staff holds his energy (0: it does not). */
        long staffUntil;
        final List<Fuse> fuses = new ArrayList<>();
    }

    /** What he touched, about to explode: a creature, or a block of a wall. */
    private record Fuse(ServerLevel level, @Nullable LivingEntity creature, BlockPos wall, Vec3 at, long since, long endAt) {
    }

    static State state(UUID id) {
        return STATES.computeIfAbsent(id, k -> new State());
    }

    // ---- input ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        if (ability == 1 && !down) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                state.held = false;
            }
            return;
        }
        if (!down || player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> startCharge(player, data);
            case 2 -> GambitStaff.toggle(player, data);
            case 3 -> touch(player, data);
            case 4 -> GambitStaff.charge(player, data);
            default -> {
            }
        }
    }

    // ---- R: the Kinetic Charge ----

    public static boolean startCharge(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player.getUUID());
        if (!data.has(HeroAbility.GAMBIT_CHARGE)) {
            return false;
        }
        if (state.chargedSince >= 0) {
            state.held = true;
            return false;
        }
        if (!data.isReady(HeroAbility.GAMBIT_CHARGE, now)) {
            return false;
        }
        ItemStack thing = player.getMainHandItem();
        String refusal = refusal(thing);
        if (refusal != null) {
            player.displayClientMessage(Component.translatable(refusal).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        state.held = true;
        begin(player, data, state, thing, now);
        return true;
    }

    private static void begin(ServerPlayer player, PowerData data, State state, ItemStack thing, long now) {
        state.chargedSince = now;
        state.thing = thing.copy();
        state.fullShown = false;
        data.set(Live.GAMBIT_CHARGING, true);
        ChargeSize size = ChargeSize.of(thing);
        sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, size == ChargeSize.CARD ? 1.8F : 1.1F);
        if (size != ChargeSize.CARD) {
            sound(player, SoundEvents.BEACON_AMBIENT, 0.6F, 1.8F);
        }
    }

    /** Why he cannot charge the thing, as a message's key, or null: nothing held, his staff (that is B), or a hero's own item. */
    @Nullable
    static String refusal(ItemStack thing) {
        if (thing.isEmpty()) {
            return "message.enhanced.gambit.empty_hand";
        }
        if (GambitStaff.isStaff(thing)) {
            return "message.enhanced.gambit.staff_is_b";
        }
        // (Mjolnir, the Infinity Stones and their like are bound to their owners and counted one by one)
        if (thing.getMaxStackSize() == 1 && !(thing.getItem() instanceof IceWeaponItem)
                && BuiltInRegistries.ITEM.getKey(thing.getItem()).getNamespace().equals(Enhanced.MODID)) {
            return "message.enhanced.gambit.own_power";
        }
        return null;
    }

    private static void stopCharge(PowerData data, State state) {
        state.chargedSince = -1;
        state.thing = ItemStack.EMPTY;
        data.set(Live.GAMBIT_CHARGING, false);
    }

    private static void chargeTick(ServerPlayer player, PowerData data, State state, long now) {
        if (state.throwUntil != 0 && now >= state.throwUntil) {
            state.throwUntil = 0;
            data.set(Live.GAMBIT_THROWING, false);
        }
        if (state.chargedSince < 0) {
            return;
        }
        ItemStack thing = player.getMainHandItem();
        if (!data.is(Live.GAMBIT_CHARGING) || !ItemStack.isSameItemSameComponents(thing, state.thing)) {
            stopCharge(data, state); // (another thing in his hand, or he was stopped)
            return;
        }
        ChargeSize size = ChargeSize.of(thing);
        long charged = now - state.chargedSince;
        float full = Math.min(1.0F, charged / (float) size.ticks);
        glow(player, size, full);
        if (charged < size.ticks) {
            return;
        }
        if (!state.fullShown) {
            state.fullShown = true;
            if (size != ChargeSize.CARD) {
                sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
            }
        }
        if (state.held && size != ChargeSize.CARD) {
            return; // (full: he aims, and throws when he lets go)
        }
        launch(player, data, state, thing, size, now);
        ItemStack next = player.getMainHandItem();
        if (state.held && size == ChargeSize.CARD && ChargeSize.of(next) == ChargeSize.CARD) {
            begin(player, data, state, next, now);
        }
    }

    /** The throw: the thing leaves his hand along his look. */
    private static void launch(ServerPlayer player, PowerData data, State state, ItemStack held, ChargeSize size, long now) {
        ServerLevel level = player.serverLevel();
        boolean keeps = player.getAbilities().instabuild;
        ItemStack thing = held.copyWithCount(1);
        stopCharge(data, state);
        ChargedItemEntity body = new ChargedItemEntity(level, player, thing, !keeps);
        // (from beside his head, where the hand lets go, to what he looks at)
        Vec3 look = player.getLookAngle();
        double yaw = Math.toRadians(player.getYRot());
        Vec3 from = player.getEyePosition().add(look.scale(0.4)).add(-Math.cos(yaw) * 0.3, -0.25, -Math.sin(yaw) * 0.3);
        Vec3 way = player.getEyePosition().add(look.scale(20.0)).subtract(from).normalize();
        body.setPos(from);
        body.shoot(way.x, way.y, way.z, (float) size.speed, 0.0F);
        level.addFreshEntity(body);
        if (!keeps) {
            held.shrink(1);
        }
        data.set(Live.GAMBIT_THROWING, true);
        state.throwUntil = now + THROW_SHOWN;
        if (size != ChargeSize.CARD) {
            data.startCooldown(HeroAbility.GAMBIT_CHARGE, now, THROW_REST);
        }
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, size == ChargeSize.BLOCK ? 0.7F : 1.4F);
    }

    /** The energy round the thing in his hand: more of it and whiter as the charge fills. */
    private static void glow(ServerPlayer player, ChargeSize size, float full) {
        Vec3 at = hand(player);
        double wide = size == ChargeSize.BLOCK ? 0.2 : size == ChargeSize.TOOL ? 0.18 : 0.08;
        int motes = 1 + Math.round(full * (size == ChargeSize.CARD ? 1 : 3));
        ServerLevel level = player.serverLevel();
        level.sendParticles(new EnergyParticleOptions(GambitBlast.PINK, 0.4F + 0.4F * full), at.x, at.y, at.z, motes, wide, wide, wide, 0.01);
        level.sendParticles(new EnergyParticleOptions(GambitBlast.VIOLET, 0.4F + 0.3F * full), at.x, at.y, at.z, motes, wide, wide, wide, 0.01);
        if (full >= 0.6F) {
            level.sendParticles(new EnergyParticleOptions(GambitBlast.WHITE, 0.45F), at.x, at.y, at.z, 1, wide, wide, wide, 0.01);
        }
    }

    // ---- V: the Charged Touch ----

    public static boolean touch(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.GAMBIT_TOUCH) || !data.isReady(HeroAbility.GAMBIT_TOUCH, now)) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        State state = state(player.getUUID());
        EntityHitResult struck = Raycasts.entity(player, TOUCH_RANGE, 0.3, e -> e instanceof LivingEntity living && living != player
                && living.isAlive() && !living.isSpectator() && AreaTargets.mayHurt(player, living, true), 1.0F);
        BlockHitResult wall = Raycasts.block(player, TOUCH_RANGE, 1.0F);
        Vec3 at;
        if (struck != null && struck.getEntity() instanceof LivingEntity creature && player.hasLineOfSight(creature)) {
            at = creature.getBoundingBox().getCenter();
            state.fuses.add(new Fuse(level, creature, creature.blockPosition(), at, now, now + CREATURE_FUSE));
        } else if (wall != null && wall.getType() == HitResult.Type.BLOCK) {
            at = wall.getLocation();
            state.fuses.add(new Fuse(level, null, wall.getBlockPos().immutable(), at, now, now + WALL_FUSE));
        } else {
            player.displayClientMessage(Component.translatable("message.enhanced.gambit.nothing_near").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        data.startCooldown(HeroAbility.GAMBIT_TOUCH, now, TOUCH_COOLDOWN);
        data.set(Live.GAMBIT_THROWING, true); // (the arm thrust out)
        state.throwUntil = now + THROW_SHOWN;
        level.sendParticles(new EnergyParticleOptions(GambitBlast.WHITE, 1.0F), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 0.8F);
        return true;
    }

    private static void fuseTick(ServerPlayer player, State state, long now) {
        if (state.fuses.isEmpty()) {
            return;
        }
        List<Fuse> done = new ArrayList<>();
        for (Iterator<Fuse> it = state.fuses.iterator(); it.hasNext(); ) {
            Fuse fuse = it.next();
            LivingEntity creature = fuse.creature;
            boolean gone = fuse.level != player.serverLevel() || (creature == null ? fuse.level.getBlockState(fuse.wall).isAir()
                    : !creature.isAlive() || creature.level() != fuse.level);
            if (gone) {
                it.remove();
            } else if (now >= fuse.endAt) {
                it.remove();
                done.add(fuse);
            } else {
                fuseGlow(fuse, now);
            }
        }
        for (Fuse fuse : done) {
            if (fuse.creature != null) {
                GambitBlast.explode(fuse.level, player, fuse.creature.getBoundingBox().getCenter(), CREATURE_RADIUS, CREATURE_DAMAGE,
                        0.0, fuse.creature, null);
            } else {
                GambitBlast.explode(fuse.level, player, fuse.at, WALL_RADIUS, WALL_DAMAGE, WALL_BREAKS, null, null);
            }
        }
    }

    /** The energy spreading over what he touched, and its hum rising as it nears its end. */
    private static void fuseGlow(Fuse fuse, long now) {
        float near = (now - fuse.since) / (float) Math.max(1, fuse.endAt - fuse.since);
        AABB box = fuse.creature != null ? fuse.creature.getBoundingBox() : new AABB(fuse.wall).inflate(0.1 + near * 1.2);
        Vec3 c = box.getCenter();
        double w = box.getXsize() * 0.33;
        double h = box.getYsize() * 0.33;
        int motes = 3 + Math.round(near * 9);
        fuse.level.sendParticles(new EnergyParticleOptions(GambitBlast.PINK, 0.8F + near), c.x, c.y, c.z, motes, w, h, w, 0.01);
        fuse.level.sendParticles(new EnergyParticleOptions(GambitBlast.VIOLET, 0.8F), c.x, c.y, c.z, motes, w, h, w, 0.01);
        if (near > 0.5F) {
            fuse.level.sendParticles(new EnergyParticleOptions(GambitBlast.WHITE, 0.8F), c.x, c.y, c.z, motes / 2, w, h, w, 0.01);
        }
        if ((now - fuse.since) % 10 == 0) {
            fuse.level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.7F + near * 1.2F);
        }
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        State state = state(player.getUUID());
        long now = player.level().getGameTime();
        if (state.lastTick == now) {
            return;
        }
        state.lastTick = now;
        chargeTick(player, data, state, now);
        fuseTick(player, state, now);
        GambitStaff.tick(player, state, now);
        if (data.has(HeroAbility.GAMBIT_BODY) && !player.isDeadOrDying() && player.getHealth() < player.getMaxHealth()
                && now - state.lastHeal >= HEAL_EVERY) {
            state.lastHeal = now;
            player.heal(1.0F);
        }
    }

    // ---- the body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.GAMBIT_BODY);
        double k = on ? data.bodyScale(HeroAbility.GAMBIT_BODY) : 0.0;
        set(player, Attributes.ARMOR, BODY_ARMOR, ARMOR_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, BODY_SPEED, SPEED_BONUS * k, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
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

    /**
     * How long a telepath holds {@code target} (steers, freezes or blanks its mind) who would hold another for {@code ticks}:
     * half as long for Gambit, whose own energy clouds his mind, and never without end; three times as long for the Sentry.
     */
    public static int telepathTicks(LivingEntity target, int ticks) {
        if (!(target instanceof Player player)) {
            return ticks;
        }
        if (Powers.get(player).has(HeroAbility.SENTRY_VOID)) {
            // (3.37) the Sentry's broken mind is an open door: three times as long
            return ticks >= Integer.MAX_VALUE / com.kolodkingal.enhanced.sentry.SentryEvents.MIND_WEAKNESS ? ticks
                    : ticks * com.kolodkingal.enhanced.sentry.SentryEvents.MIND_WEAKNESS;
        }
        if (!Powers.get(player).has(HeroAbility.GAMBIT_BODY)) {
            return ticks;
        }
        return ticks == Integer.MAX_VALUE ? LONGEST_HOLD : Math.max(1, ticks / 2);
    }

    // ---- helpers ----

    /** About where his right hand holds a thing out. */
    static Vec3 hand(Player player) {
        Vec3 look = player.getLookAngle();
        double yaw = Math.toRadians(player.getYRot());
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
        return player.getEyePosition().add(look.scale(0.75)).add(right.scale(0.38)).add(0.0, -0.35, 0.0);
    }

    static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- for the tests ----

    public static boolean charging(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.chargedSince >= 0;
    }

    // ---- the end ----

    static void endAll(ServerPlayer player, PowerData data) {
        forget(player.getUUID());
        data.set(Live.GAMBIT_CHARGING, false);
        data.set(Live.GAMBIT_THROWING, false);
        GambitStaff.remove(player);
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    static void clear() {
        STATES.clear();
    }

    private GambitAbilities() {
    }
}
