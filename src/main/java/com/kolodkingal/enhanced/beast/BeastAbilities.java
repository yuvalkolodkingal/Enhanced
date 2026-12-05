package com.kolodkingal.enhanced.beast;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Beast (3.22): Dr. Henry "Hank" McCoy of the X-Men, Eilon's ask. His body ({@link HeroAbility#BEAST_BODY}): stronger,
 * a little faster, three hearts more, and he heals four times as fast as anyone. His keys:
 * <ul>
 * <li>R, the Wall Climb (on unless he turns it off, {@link Toggle#BEAST_CLIMB_OFF}): pushed against any solid wall he goes
 * up it as on a ladder, holding Sneak he hangs still; no fall hurts him while he clings;</li>
 * <li>G, the Pounce (3.23.1: Wolverine's leap, {@code Pounce.beastPounce}): he crouches and leaps in an arc onto the
 * creature he looks at (within {@link #POUNCE_RANGE}), tears it with his claws ({@link #CLAW_DAMAGE}), holds it up a
 * moment ({@link #HOLD_TICKS}) and hurls it far along his look ({@link #THROW_DAMAGE} more where it lands); a boss takes
 * the claws only;</li>
 * <li>V, the Scent (3.23.1: more like Wolverine's): he lifts his head and sniffs, and for {@link #SCENT_TICKS} every
 * creature and animal within {@link #SCENT_RADIUS} glows through the walls for him in its scent's colour (monsters red,
 * animals green, folk yellow, players in their hero's colour, the poisoned purple), with the scent trails of the
 * players and monsters near him, smelled again every second. Sneak + V: Track, as Wolverine's: a scent trail leads him
 * to the creature he looks at (or the last that hurt him).</li>
 * </ul>
 * B and N are empty (3.23.1, Yuval: the bound and the roar nobody asked for are gone). The climb (R) is drawn as a
 * climb, hand over hand, with the sounds of the wall under his hands and feet ({@code BeastClient}, {@link #climbFx}).
 * Numbers are constants (no config section).
 */
public final class BeastAbilities {
    // ---- the body ----
    private static final ResourceLocation BODY_HEALTH = Enhanced.id("beast_health");
    private static final ResourceLocation BODY_ATTACK = Enhanced.id("beast_attack");
    private static final ResourceLocation BODY_SPEED = Enhanced.id("beast_speed");
    private static final ResourceLocation BODY_KNOCKBACK = Enhanced.id("beast_knockback");
    private static final ResourceLocation BODY_JUMP = Enhanced.id("beast_jump");
    private static final ResourceLocation BODY_SAFE_FALL = Enhanced.id("beast_safe_fall");
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("beast_armor");
    /** Three hearts more. */
    public static final double HEALTH_BONUS = 6.0;
    public static final double ATTACK_BONUS = 4.0;
    /** A little faster (+20%). */
    public static final double SPEED_BONUS = 0.2;
    public static final double KNOCKBACK_RESISTANCE = 0.35;
    public static final double JUMP_BONUS = 0.12;
    public static final double SAFE_FALL = 6.0;
    public static final double ARMOR_BONUS = 2.0;
    /** One health every this many ticks while hurt (a player heals one in 80 when well fed: four times as fast). */
    public static final int HEAL_EVERY = 20;

    // ---- the climb ----
    public static final double CLIMB_SPEED = 0.16;
    static final double REACH = 0.08;

    // ---- the pounce and the throw ----
    public static final double POUNCE_RANGE = 16.0;
    public static final int POUNCE_COOLDOWN = 80;
    public static final int POUNCE_FLIGHT = 24;
    public static final float CLAW_DAMAGE = 10.0F;
    public static final float THROW_DAMAGE = 4.0F;
    public static final int HOLD_TICKS = 8;
    public static final double THROW_STRENGTH = 3.2;
    public static final double THROW_LIFT = 0.75;

    // ---- the scent ----
    public static final double SCENT_RADIUS = 48.0;
    public static final int SCENT_TICKS = 300;
    public static final int SCENT_COOLDOWN = 200;


    private static final Map<UUID, State> STATES = new HashMap<>();

    /** What each Beast carries from tick to tick. */
    static final class State {
        long lastTick = Long.MIN_VALUE;
        long lastHeal;
        /** The prey he caught and holds up to hurl (null: none), and when he caught it. */
        @Nullable
        UUID prey;
        long caughtAt;
        /** From the leap to the throw. */
        boolean pouncing;
        /** The climb: the last time its sound and dust came, and where he was then. */
        long lastClimbFx;
        double lastClimbY;
        /** Until when no fall hurts him (his own leaps). */
        long fallGuardUntil;
        /** Until when his nose is open, and the last time it smelled. */
        long scentUntil;
        /** The last creature he threw (for the tests). */
        @Nullable
        UUID lastThrown;
    }

    static State state(UUID id) {
        return STATES.computeIfAbsent(id, k -> new State());
    }

    // ---- input ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down || player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> toggleClimb(player, data);
            case 2 -> pounce(player, data);
            case 3 -> {
                if (alt) {
                    com.kolodkingal.enhanced.wolverine.Senses.toggleTrack(player, data, HeroAbility.BEAST_SCENT);
                } else {
                    scent(player, data);
                }
            }
            default -> {
            }
        }
    }

    // ---- R: the Wall Climb ----

    public static boolean toggleClimb(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.BEAST_CLIMB)) {
            return false;
        }
        boolean off = !data.toggle(Toggle.BEAST_CLIMB_OFF);
        data.setToggle(Toggle.BEAST_CLIMB_OFF, off);
        data.set(Live.BEAST_CLIMB, !off);
        player.displayClientMessage(Component.translatable(off ? "message.enhanced.beast.climb.off"
                : "message.enhanced.beast.climb.on").withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** Whether the player climbs walls now (the row, the switch on, not swimming, riding or flying). Both sides. */
    public static boolean climbs(Player player, PowerData data) {
        // (3.24: Nightcrawler climbs the same way, on his own switch)
        boolean on = data.has(HeroAbility.BEAST_CLIMB) && !data.toggle(Toggle.BEAST_CLIMB_OFF)
                || data.has(HeroAbility.NIGHTCRAWLER_CLIMB) && !data.toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF);
        return on && !player.isInWater()
                && !player.isPassenger() && !player.getAbilities().flying && !player.isSpectator();
    }

    /** The block of a wall beside him he can climb, or null: anything solid (he climbs glass and ice too). */
    @Nullable
    public static BlockPos wall(Player player) {
        Level level = player.level();
        AABB body = player.getBoundingBox().deflate(0.0, 0.05, 0.0);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            AABB moved = body.move(dir.getStepX() * REACH, 0.0, dir.getStepZ() * REACH);
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(moved.minX, moved.minY, moved.minZ),
                    BlockPos.containing(moved.maxX, moved.maxY, moved.maxZ))) {
                BlockState state = level.getBlockState(pos);
                VoxelShape shape = state.getCollisionShape(level, pos);
                if (shape.isEmpty() || state.isAir()) {
                    continue;
                }
                if (shape.bounds().move(pos).intersects(moved) && !shape.bounds().move(pos).intersects(body)) {
                    return pos.immutable();
                }
            }
        }
        return null;
    }

    /**
     * One tick of his own movement (his client for a real player, the server for one without): against a wall, pushing
     * into it or already off the ground, he goes up; holding Sneak he hangs still. Returns whether he climbs.
     */
    public static boolean climb(Player player) {
        PowerData data = Powers.get(player);
        if (!climbs(player, data)) {
            return false;
        }
        if (!player.horizontalCollision && player.zza <= 0.0F && player.onGround()) {
            return false;
        }
        if (wall(player) == null) {
            return false;
        }
        Vec3 m = player.getDeltaMovement();
        double up = player.isShiftKeyDown() ? 0.0 : CLIMB_SPEED;
        player.setDeltaMovement(m.x * 0.6, up, m.z * 0.6);
        player.resetFallDistance();
        return true;
    }

    /** Whether no fall should hurt him now: his own leaps, or clinging to a wall. */
    public static boolean fallGuarded(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        PowerData data = Powers.get(player);
        return state != null && (state.pouncing || player.level().getGameTime() <= state.fallGuardUntil)
                || climbs(player, data) && wall(player) != null;
    }

    // ---- G: the Pounce and the throw ----

    /** G: Wolverine's leap onto the creature he looks at (or a plain leap where he looks with none). */
    public static boolean pounce(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player.getUUID());
        if (!data.has(HeroAbility.BEAST_POUNCE) || !data.isReady(HeroAbility.BEAST_POUNCE, now) || state.pouncing) {
            return false;
        }
        if (!com.kolodkingal.enhanced.wolverine.Pounce.beastPounce(player, POUNCE_RANGE)) {
            return false;
        }
        data.startCooldown(HeroAbility.BEAST_POUNCE, now, POUNCE_COOLDOWN);
        state.prey = null;
        state.caughtAt = 0;
        state.pouncing = true;
        state.fallGuardUntil = now + 200;
        data.set(Live.BEAST_POUNCING, true);
        return true;
    }

    /** The creature the pounce would take: the one he looks at within range, in sight, that he may hurt. */
    @Nullable
    static LivingEntity prey(ServerPlayer player) {
        EntityHitResult hit = Raycasts.entity(player, POUNCE_RANGE, 0.6, e -> e instanceof LivingEntity living
                && mayHurt(player, living), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity prey) || !player.hasLineOfSight(prey)) {
            return null;
        }
        return prey;
    }

    /** (From the leap, {@code Pounce}) he reached his prey: his claws tear it, and he catches it up to hurl it. */
    public static void caught(ServerPlayer player, PowerData data, LivingEntity prey) {
        State state = state(player.getUUID());
        long now = player.level().getGameTime();
        catchPrey(player, state, prey, now);
        if (isBoss(prey) || !prey.isAlive()) {
            endPounce(player, data, state, now);
            return;
        }
        state.pouncing = true;
        state.prey = prey.getUUID();
    }

    /** (From the leap, {@code Pounce}) his leap ended without catching anything. */
    public static void leapEnded(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state != null && state.pouncing && state.prey == null) {
            endPounce(player, Powers.get(player), state, player.level().getGameTime());
        }
    }

    private static void pounceTick(ServerPlayer player, PowerData data, State state, long now) {
        if (!state.pouncing) {
            return;
        }
        player.fallDistance = 0.0F;
        if (state.prey == null) {
            com.kolodkingal.enhanced.wolverine.Pounce.beastTick(player, data, now);
            if (state.pouncing && state.prey == null && !com.kolodkingal.enhanced.wolverine.Pounce.leaping(player)) {
                endPounce(player, data, state, now); // (the leap is over, and nothing was caught)
            }
            return;
        }
        LivingEntity prey = player.serverLevel().getEntity(state.prey) instanceof LivingEntity l ? l : null;
        if (prey == null || !prey.isAlive() || prey.level() != player.level() || prey.distanceTo(player) > POUNCE_RANGE * 2) {
            endPounce(player, data, state, now);
            return;
        }
        // (caught: he holds it up before him, then hurls it)
        int held = (int) (now - state.caughtAt);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : flat.normalize();
        if (held < HOLD_TICKS) {
            Vec3 at = player.position().add(flat.scale(player.getBbWidth() * 0.5 + prey.getBbWidth() * 0.5 + 0.3))
                    .add(0, 1.0, 0);
            prey.teleportTo(at.x, at.y, at.z);
            prey.setDeltaMovement(Vec3.ZERO);
            prey.hurtMarked = true;
            player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
            player.hurtMarked = true;
            return;
        }
        throwPrey(player, state, prey, flat, look);
        endPounce(player, data, state, now);
    }

    private static void catchPrey(ServerPlayer player, State state, LivingEntity prey, long now) {
        ServerLevel level = player.serverLevel();
        state.caughtAt = now;
        hurt(player, prey, CLAW_DAMAGE);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        Vec3 at = prey.position().add(0, prey.getBbHeight() * 0.6, 0);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 3, 0.3, 0.3, 0.3, 0.0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.4, 0.4, 0.4, 0.3);
        sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
        sound(level, at, SoundEvents.POLAR_BEAR_WARNING, 1.0F, 0.8F);
    }

    private static void throwPrey(ServerPlayer player, State state, LivingEntity prey, Vec3 flat, Vec3 look) {
        ServerLevel level = player.serverLevel();
        state.lastThrown = prey.getUUID();
        if (!(prey instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            double kb = prey.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double k = THROW_STRENGTH * Math.max(0.25, 1.0 - kb);
            prey.setDeltaMovement(flat.x * k, THROW_LIFT + Math.max(0.0, look.y) * k * 0.5, flat.z * k);
            prey.hurtMarked = true;
            prey.hasImpulse = true;
        }
        hurt(player, prey, THROW_DAMAGE);
        com.kolodkingal.enhanced.vormir.VormirTracker.credit(prey, player);
        sound(level, prey.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.7F);
        level.sendParticles(ParticleTypes.CLOUD, prey.getX(), prey.getY() + 0.5, prey.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
    }

    private static void endPounce(ServerPlayer player, PowerData data, State state, long now) {
        state.pouncing = false;
        state.prey = null;
        state.caughtAt = 0;
        state.fallGuardUntil = now + 60;
        data.set(Live.BEAST_POUNCING, false);
    }

    // ---- V: the Scent ----

    public static boolean scent(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.BEAST_SCENT) || !data.isReady(HeroAbility.BEAST_SCENT, now)) {
            return false;
        }
        State state = state(player.getUUID());
        state.scentUntil = now + SCENT_TICKS;
        data.startCooldown(HeroAbility.BEAST_SCENT, now, SCENT_TICKS + SCENT_COOLDOWN);
        data.set(Live.BEAST_SCENT, true);
        player.displayClientMessage(Component.translatable("message.enhanced.beast.scent",
                com.kolodkingal.enhanced.wolverine.Senses.beastSniff(player, SCENT_RADIUS, 30, false).size())
                .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** He smells every creature round him and they glow for him for {@code ticks} (quietly); returns them. */
    public static List<LivingEntity> smell(ServerPlayer player, int ticks) {
        return com.kolodkingal.enhanced.wolverine.Senses.beastSniff(player, SCENT_RADIUS, ticks, true);
    }

    private static void scentTick(ServerPlayer player, PowerData data, State state, long now) {
        if (state.scentUntil == 0) {
            if (data.is(Live.BEAST_SCENT)) {
                data.set(Live.BEAST_SCENT, false);
            }
            return;
        }
        if (now >= state.scentUntil) {
            state.scentUntil = 0;
            data.set(Live.BEAST_SCENT, false);
            return;
        }
        if ((state.scentUntil - now) % 20 == 0) {
            smell(player, 30);
        }
    }

    // ---- R: the climb's sound and dust ----

    /**
     * While he climbs (off the ground against a wall), every few ticks as he goes up the wall's own step sound under his
     * hands and feet, a soft creak of a hold and a little of the wall's dust; hanging still, now and then the creak of
     * his grip.
     */
    static void climbFx(ServerPlayer player, PowerData data, State state, long now) {
        if (!climbs(player, data) || player.onGround()) {
            return;
        }
        BlockPos wall = wall(player);
        if (wall == null) {
            return;
        }
        boolean moving = Math.abs(player.getY() - state.lastClimbY) > 0.05;
        if (now - state.lastClimbFx < (moving ? 5 : 30)) {
            return;
        }
        state.lastClimbFx = now;
        state.lastClimbY = player.getY();
        ServerLevel level = player.serverLevel();
        BlockState block = level.getBlockState(wall);
        net.minecraft.world.level.block.SoundType type = block.getSoundType();
        Vec3 at = Vec3.atCenterOf(wall);
        float pitch = type.getPitch() * (0.85F + level.random.nextFloat() * 0.3F);
        double y = player.getY() + 1.0;
        if (moving) {
            level.playSound(null, at.x, y, at.z, type.getStepSound(), SoundSource.PLAYERS, type.getVolume() * 0.9F, pitch);
            level.playSound(null, at.x, y, at.z, SoundEvents.LADDER_STEP, SoundSource.PLAYERS, 0.35F,
                    0.7F + level.random.nextFloat() * 0.2F);
            Vec3 off = player.position().subtract(at).multiply(1, 0, 1);
            Vec3 face = off.lengthSqr() < 1.0E-6 ? at : at.add(off.normalize().scale(0.52));
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block),
                    face.x, player.getY() + 1.2, face.z, 4, 0.15, 0.3, 0.15, 0.02);
        } else {
            level.playSound(null, at.x, y, at.z, type.getHitSound(), SoundSource.PLAYERS, type.getVolume() * 0.4F, pitch * 0.9F);
        }
    }

    /** (3.24) The climb's sounds and dust for another climber (Nightcrawler), with Beast's own timing. */
    public static void climbSounds(ServerPlayer player, PowerData data) {
        climbFx(player, data, state(player.getUUID()), player.level().getGameTime());
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        State state = state(player.getUUID());
        long now = player.level().getGameTime();
        if (state.lastTick == now) {
            return;
        }
        state.lastTick = now;
        if (data.has(HeroAbility.BEAST_CLIMB)) {
            boolean on = !data.toggle(Toggle.BEAST_CLIMB_OFF);
            if (data.is(Live.BEAST_CLIMB) != on) {
                data.set(Live.BEAST_CLIMB, on);
            }
            if (climbs(player, data) && !player.onGround() && wall(player) != null) {
                player.resetFallDistance();
            }
            climbFx(player, data, state, now);
        }
        if (data.has(HeroAbility.BEAST_SCENT)) {
            com.kolodkingal.enhanced.wolverine.Senses.beastTick(player, data, now);
        }
        pounceTick(player, data, state, now);
        scentTick(player, data, state, now);
        if (data.has(HeroAbility.BEAST_BODY) && !player.isDeadOrDying() && player.getHealth() < player.getMaxHealth()
                && now - state.lastHeal >= HEAL_EVERY) {
            state.lastHeal = now;
            player.heal(1.0F);
        }
    }

    // ---- the body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.BEAST_BODY);
        if (!on && player.getAttribute(Attributes.MAX_HEALTH).getModifier(BODY_HEALTH) == null) {
            return;
        }
        double k = on ? data.bodyScale(HeroAbility.BEAST_BODY) : 0.0;
        float oldMax = player.getMaxHealth();
        set(player, Attributes.MAX_HEALTH, BODY_HEALTH, HEALTH_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        float newMax = player.getMaxHealth();
        if (newMax != oldMax && oldMax > 0.0F && player.isAlive()) {
            player.setHealth(Math.max(1.0F, Math.min(newMax, player.getHealth() * newMax / oldMax)));
        }
        set(player, Attributes.ATTACK_DAMAGE, BODY_ATTACK, ATTACK_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, BODY_SPEED, SPEED_BONUS * k, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.KNOCKBACK_RESISTANCE, BODY_KNOCKBACK, Math.min(1.0, KNOCKBACK_RESISTANCE * k), on,
                AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.JUMP_STRENGTH, BODY_JUMP, JUMP_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.SAFE_FALL_DISTANCE, BODY_SAFE_FALL, SAFE_FALL * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ARMOR, BODY_ARMOR, ARMOR_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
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

    static boolean mayHurt(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && AreaTargets.mayHurt(player, target, true);
    }

    static boolean isBoss(LivingEntity target) {
        return target.getType().is(ModTags.BOSSES);
    }

    static boolean hurt(ServerPlayer player, LivingEntity target, float amount) {
        return com.kolodkingal.enhanced.thanos.StonePowers.hurt(player.serverLevel(), player, target, DamageTypes.PLAYER_ATTACK, amount, player);
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- for the tests ----

    public static boolean pouncing(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.pouncing;
    }

    @Nullable
    public static UUID lastThrown(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.lastThrown;
    }

    // ---- the end ----

    static void endAll(ServerPlayer player, PowerData data) {
        State state = STATES.get(player.getUUID());
        if (state != null) {
            state.pouncing = false;
            state.prey = null;
            state.scentUntil = 0;
        }
        com.kolodkingal.enhanced.wolverine.Pounce.beastEnd(player);
        com.kolodkingal.enhanced.wolverine.Senses.beastEnd(player, data);
        data.set(Live.BEAST_POUNCING, false);
        data.set(Live.BEAST_SCENT, false);
        data.set(Live.BEAST_CLIMB, false);
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    static void clear() {
        STATES.clear();
    }

    private BeastAbilities() {
    }
}
