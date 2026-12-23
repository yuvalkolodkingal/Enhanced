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
 * up it as on a ladder (3.28: back climbs down, no key hangs still, Sneak lets go), and he hangs from ceilings by his
 * hands and walks along them ({@link #onCeiling}); no fall hurts him while he clings;</li>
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
 * B (3.28, Yuval): the Claw Dash ({@link #dash}). N is empty (3.23.1, Yuval: the bound and the roar nobody asked for are gone). The climb (R) is drawn as a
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
    /** (3.28) Down a wall (back). */
    public static final double CLIMB_DOWN_SPEED = 0.13;
    static final double REACH = 0.08;
    /** (3.28) The pull that keeps him on the wall while he goes along it. */
    static final double WALL_PULL = 0.03;
    /** (3.28) Along a ceiling: Beast swings hand over hand, Nightcrawler scuttles flat to it. */
    public static final double CEILING_SPEED = 0.13;
    public static final double NIGHTCRAWLER_CEILING_SPEED = 0.15;
    static final double CEILING_REACH = 0.12;
    /** The room under his feet he needs to hang (blocks). */
    static final double CEILING_ROOM = 0.6;
    static final double CEILING_HOLD = 0.05;

    // ---- the pounce and the throw ----
    public static final double POUNCE_RANGE = 16.0;
    public static final int POUNCE_COOLDOWN = 80;
    public static final int POUNCE_FLIGHT = 24;
    public static final float CLAW_DAMAGE = 10.0F;
    public static final float THROW_DAMAGE = 4.0F;
    public static final int HOLD_TICKS = 8;
    public static final double THROW_STRENGTH = 3.2;
    public static final double THROW_LIFT = 0.75;

    // ---- the claw dash (3.28) ----
    /** B: he dashes at the creature he looks at within this range (or this far along his look). */
    public static final double DASH_RANGE = 12.0;
    /** Yuval: "2.5 damage": two and a half hearts. */
    public static final float DASH_DAMAGE = 5.0F;
    /** Blocks a tick. */
    public static final double DASH_SPEED = 1.25;
    public static final int DASH_MAX_TICKS = 12;
    public static final int DASH_COOLDOWN = 30;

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
        @Nullable
        Vec3 lastClimbAt;
        /** Until when no fall hurts him (his own leaps). */
        long fallGuardUntil;
        /** Until when his nose is open, and the last time it smelled. */
        long scentUntil;
        /** (3.28) The claw dash: until when it lasts (game time, -1: none), its way, the creature it goes for. */
        long dashUntil = -1;
        Vec3 dashDir = Vec3.ZERO;
        @Nullable
        UUID dashTarget;
        /** The last creature his dash struck (for the tests). */
        @Nullable
        UUID lastDashed;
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
            case 4 -> dash(player, data);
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
                || data.has(HeroAbility.NIGHTCRAWLER_CLIMB) && !data.toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF)
                || com.kolodkingal.enhanced.mystique.MystiqueAbilities.climbs(data); // (3.33: as a spider)
        return on && !player.isInWater()
                && !player.isPassenger() && !player.getAbilities().flying && !player.isSpectator();
    }

    /** The block of a wall beside him he can climb, or null: anything solid (he climbs glass and ice too). */
    @Nullable
    public static BlockPos wall(Player player) {
        return findWall(player, null);
    }

    /** (3.28) The side of him the wall he can climb is on (toward it), or null. */
    @Nullable
    public static Direction wallSide(Player player) {
        Direction[] side = new Direction[1];
        return findWall(player, side) == null ? null : side[0];
    }

    @Nullable
    private static BlockPos findWall(Player player, @Nullable Direction[] sideOut) {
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
                    if (sideOut != null) {
                        sideOut[0] = dir;
                    }
                    return pos.immutable();
                }
            }
        }
        return null;
    }

    /**
     * (3.28) The block of a ceiling right over his head he can hang from, or null: anything solid within
     * {@link #CEILING_REACH} above the top of his head.
     */
    @Nullable
    public static BlockPos ceiling(Player player) {
        Level level = player.level();
        AABB body = player.getBoundingBox().deflate(0.05, 0.0, 0.05);
        AABB above = new AABB(body.minX, body.maxY, body.minZ, body.maxX, body.maxY + CEILING_REACH, body.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(above.minX, above.minY, above.minZ),
                BlockPos.containing(above.maxX, above.maxY, above.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (!shape.isEmpty() && shape.bounds().move(pos).intersects(above)) {
                return pos.immutable();
            }
        }
        return null;
    }

    /**
     * (3.28, Yuval: "be in the ceiling") Whether he hangs from a ceiling now: the climb on, off the ground, a ceiling over
     * his head and room under his feet (in a passage two blocks high a jump must not stick him to its roof), not letting
     * go (Sneak). Both sides, so every client draws him hanging.
     */
    public static boolean onCeiling(Player player, PowerData data) {
        if (!climbs(player, data) || player.onGround() || player.isShiftKeyDown() || ceiling(player) == null) {
            return false;
        }
        AABB box = player.getBoundingBox();
        AABB under = new AABB(box.minX, box.minY - CEILING_ROOM, box.minZ, box.maxX, box.minY, box.maxZ);
        return player.level().noCollision(player, under);
    }

    /** How fast he goes along a ceiling: Beast swings hand over hand, Nightcrawler scuttles. */
    static double ceilingSpeed(PowerData data) {
        return data.has(HeroAbility.NIGHTCRAWLER_CLIMB) && !data.toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF)
                ? NIGHTCRAWLER_CEILING_SPEED : CEILING_SPEED;
    }

    /**
     * One tick of his own movement (his client for a real player, the server for one without). 3.28 (Yuval: "much
     * better"): on a wall, forward (or pushing into it) climbs up, back climbs down, no key hangs still, and he stays on
     * it whichever way he goes along it; Sneak lets go. Under a ceiling he hangs from it and goes where he walks, Sneak
     * drops him. Returns whether he clings.
     */
    public static boolean climb(Player player) {
        PowerData data = Powers.get(player);
        if (!climbs(player, data)) {
            return false;
        }
        if (onCeiling(player, data)) {
            Vec3 walk = walk(player, ceilingSpeed(data));
            // (a little up, so he stays against the ceiling: the ceiling stops it)
            player.setDeltaMovement(walk.x, CEILING_HOLD, walk.z);
            player.resetFallDistance();
            return true;
        }
        if (player.isShiftKeyDown()) {
            return false;
        }
        Direction side = wallSide(player);
        if (side == null) {
            return false;
        }
        boolean ground = player.onGround();
        if (ground && !player.horizontalCollision && player.zza <= 0.0F) {
            return false;
        }
        double up = player.zza > 0.0F || player.horizontalCollision ? CLIMB_SPEED
                : player.zza < 0.0F ? (ground ? 0.0 : -CLIMB_DOWN_SPEED) : 0.0;
        if (ground && up <= 0.0) {
            return false;
        }
        Vec3 m = player.getDeltaMovement();
        // Along the wall he keeps what he walks; away from it he does not drift (a little pull holds him to it).
        double nx = side.getStepX();
        double nz = side.getStepZ();
        double into = m.x * nx + m.z * nz;
        double x = (m.x - into * nx) * 0.6 + nx * WALL_PULL;
        double z = (m.z - into * nz) * 0.6 + nz * WALL_PULL;
        player.setDeltaMovement(x, up, z);
        player.resetFallDistance();
        return true;
    }

    /** What his keys walk him at {@code speed} along the ground's plane (vanilla's own turn of the input). */
    static Vec3 walk(Player player, double speed) {
        double f = player.xxa;
        double g = player.zza;
        double length = Math.sqrt(f * f + g * g);
        if (length < 0.01) {
            return Vec3.ZERO;
        }
        f /= Math.max(1.0, length);
        g /= Math.max(1.0, length);
        double yaw = player.getYRot() * (Math.PI / 180.0);
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        return new Vec3((f * cos - g * sin) * speed, 0.0, (g * cos + f * sin) * speed);
    }

    /** Whether no fall should hurt him now: his own leaps, or clinging to a wall. */
    public static boolean fallGuarded(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        PowerData data = Powers.get(player);
        return state != null && (state.pouncing || player.level().getGameTime() <= state.fallGuardUntil)
                || climbs(player, data) && (wall(player) != null || ceiling(player) != null);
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

    // ---- B: the Claw Dash (3.28) ----

    /**
     * B (3.28, Yuval: "a 2.5 damage dash ... with his claws he just dashes towards you"): he dashes low and fast at the
     * creature he looks at (within {@link #DASH_RANGE}), or along his look with none, and the first creature in his way
     * takes his claws ({@link #DASH_DAMAGE}, two and a half hearts) and is knocked back; the dash ends there.
     */
    public static boolean dash(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player.getUUID());
        if (!data.has(HeroAbility.BEAST_DASH) || !data.isReady(HeroAbility.BEAST_DASH, now) || state.pouncing
                || state.dashUntil >= now) {
            return false;
        }
        EntityHitResult hit = Raycasts.entity(player, DASH_RANGE, 0.6, e -> e instanceof LivingEntity living
                && mayHurt(player, living), 1.0F);
        LivingEntity target = hit != null && hit.getEntity() instanceof LivingEntity living && player.hasLineOfSight(living)
                ? living : null;
        Vec3 way = target != null ? target.position().subtract(player.position()) : player.getLookAngle();
        way = new Vec3(way.x, 0.0, way.z);
        if (way.lengthSqr() < 1.0E-6) {
            way = Vec3.directionFromRotation(0.0F, player.getYRot());
        }
        way = way.normalize();
        double distance = target != null ? Math.max(1.0, player.distanceTo(target)) : DASH_RANGE * 0.6;
        int ticks = Math.min(DASH_MAX_TICKS, (int) Math.ceil(distance / DASH_SPEED) + 2);
        state.dashUntil = now + ticks;
        state.dashDir = way;
        state.dashTarget = target == null ? null : target.getUUID();
        state.fallGuardUntil = Math.max(state.fallGuardUntil, now + ticks + 20);
        data.startCooldown(HeroAbility.BEAST_DASH, now, DASH_COOLDOWN);
        ServerLevel level = player.serverLevel();
        sound(level, player.position(), SoundEvents.RAVAGER_ROAR, 0.5F, 1.5F);
        sound(level, player.position(), com.kolodkingal.enhanced.registry.ModSounds.WOLVERINE_SHINK.get(), 0.8F, 0.8F);
        fx(level, player, com.kolodkingal.enhanced.network.WolverineFxPayload.POUNCE,
                List.of(player.position(), player.position().add(way.scale(distance))), 1);
        player.setDeltaMovement(way.x * DASH_SPEED, Math.min(0.1, player.getDeltaMovement().y), way.z * DASH_SPEED);
        player.hurtMarked = true;
        return true;
    }

    /** Whether his claw dash goes on now (for the tests and the animation). */
    public static boolean dashing(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.dashUntil >= player.level().getGameTime();
    }

    @Nullable
    public static UUID lastDashed(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.lastDashed;
    }

    static void dashTick(ServerPlayer player, State state, long now) {
        if (state.dashUntil < 0) {
            return;
        }
        if (now > state.dashUntil || !player.isAlive()) {
            state.dashUntil = -1;
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 way = state.dashDir;
        AABB reach = player.getBoundingBox().inflate(0.7, 0.2, 0.7).expandTowards(way.scale(0.6));
        LivingEntity struck = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, reach, e -> mayHurt(player, e))) {
            double d = e.distanceToSqr(player);
            if (e.getUUID().equals(state.dashTarget)) {
                d -= 100.0;
            }
            if (d < best) {
                best = d;
                struck = e;
            }
        }
        if (struck != null) {
            state.dashUntil = -1;
            state.lastDashed = struck.getUUID();
            hurt(player, struck, DASH_DAMAGE);
            if (!isBoss(struck)) {
                struck.knockback(0.8, -way.x, -way.z);
                struck.hurtMarked = true;
            }
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            Vec3 at = struck.position().add(0, struck.getBbHeight() * 0.6, 0);
            sound(level, at, com.kolodkingal.enhanced.registry.ModSounds.WOLVERINE_SLASH.get(), 1.0F, 0.85F);
            sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.9F);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.2);
            fx(level, player, com.kolodkingal.enhanced.network.WolverineFxPayload.SLASH, List.of(at), 0);
            Vec3 m = player.getDeltaMovement();
            player.setDeltaMovement(m.x * 0.15, m.y, m.z * 0.15);
            player.hurtMarked = true;
            return;
        }
        if (player.horizontalCollision && now - (state.dashUntil - DASH_MAX_TICKS) > 1) {
            state.dashUntil = -1;
            return;
        }
        player.setDeltaMovement(way.x * DASH_SPEED, Math.min(player.getDeltaMovement().y, 0.1), way.z * DASH_SPEED);
        player.hurtMarked = true;
        player.resetFallDistance();
        if ((now & 1) == 0) {
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
        }
    }

    /** Wolverine's effects payloads, for Beast's claws (his client plays Wolverine's gestures for them). */
    static void fx(ServerLevel level, ServerPlayer player, int kind, List<Vec3> points, int arg) {
        com.kolodkingal.enhanced.platform.net.Net.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(), 64.0,
                new com.kolodkingal.enhanced.network.WolverineFxPayload(kind, player.getId(), points, arg));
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
        boolean roof = onCeiling(player, data);
        BlockPos wall = roof ? ceiling(player) : wall(player);
        if (wall == null) {
            return;
        }
        Vec3 was = state.lastClimbAt == null ? player.position() : state.lastClimbAt;
        boolean moving = player.position().distanceTo(was) > 0.05;
        if (now - state.lastClimbFx < (moving ? (roof ? 7 : 5) : 30)) {
            return;
        }
        state.lastClimbFx = now;
        state.lastClimbAt = player.position();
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
            if (roof) {
                // (the dust falls from the ceiling round his hands)
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block),
                        player.getX(), wall.getY() - 0.05, player.getZ(), 5, 0.3, 0.02, 0.3, 0.02);
            } else {
                Vec3 off = player.position().subtract(at).multiply(1, 0, 1);
                Vec3 face = off.lengthSqr() < 1.0E-6 ? at : at.add(off.normalize().scale(0.52));
                level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, block),
                        face.x, player.getY() + 1.2, face.z, 4, 0.15, 0.3, 0.15, 0.02);
            }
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
            if (climbs(player, data) && !player.onGround() && (wall(player) != null || onCeiling(player, data))) {
                player.resetFallDistance();
            }
            climbFx(player, data, state, now);
        }
        if (data.has(HeroAbility.BEAST_SCENT)) {
            com.kolodkingal.enhanced.wolverine.Senses.beastTick(player, data, now);
        }
        pounceTick(player, data, state, now);
        dashTick(player, state, now);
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
            state.dashUntil = -1;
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
