package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.custom.Shots;
import com.kolodkingal.enhanced.network.IcemanFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Iceman (3.21), Bobby Drake of the X-Men, as Eilon asked for him:
 * <ol>
 *   <li>V, the ice body: his whole body turns to ice: tougher, faster and stronger, and he looks it (the look's ice form);
 *   water freezes under his feet. Sneak + V, the ice giant: about thirty blocks tall, twice the health, every power bigger
 *   ({@link #boost});</li>
 *   <li>R, the Freeze Ray (held): a stream of cold reaching about seven blocks. What it touches is frozen in a block of ice
 *   for a while and hurt; water turns to ice, the ground to snow. Sneak + R, the Ice Eruption: great spikes of ice burst out
 *   of the ground one after another for about ten blocks towards where he looks, hurt what they hit and hurl it away;</li>
 *   <li>G, the ice slide: like flight, a little slower: he slides on the ice he builds under him (stairs of ice up to where
 *   he looks, {@link #slideTick}). Sneak + G, thermal vision: every creature glows through the walls, and he sees in the
 *   dark;</li>
 *   <li>N, the ice weapons: a screen of ice weapons as strong as netherite, as many as he likes ({@link #makeWeapon}).
 *   Sneak + N, the ice prison: a cell of ice round what he looks at, which holds it frozen;</li>
 *   <li>B, the great ice shield before him, facing where he looks; Sneak + B, a dome of ice round him. Both stop blows,
 *   arrows and energy alike ({@link #shieldTakes}) until they shatter;</li>
 *   <li>and a body cold cannot hurt, that fire, lava and great blasts barely do ({@code IcemanEvents}).</li>
 * </ol>
 */
public final class IcemanAbilities {
    /** The weapons of the ice weapons screen, in its order. */
    public static final List<Supplier<Item>> WEAPONS = List.of(
            () -> ModItems.ICE_SWORD.get(), () -> ModItems.ICE_SPEAR.get(), () -> ModItems.ICE_AXE.get(),
            () -> ModItems.ICE_BOW.get(), () -> ModItems.ICE_DAGGER.get(), () -> ModItems.ICE_HAMMER.get(),
            () -> ModItems.ICE_ARROW.get(), () -> ModItems.ICE_CRYSTAL.get(), () -> ModItems.ICE_SPIKES.get());
    /** How many of each the screen makes at a click: the arrows and the blocks come 64 at a time (Yuval). */
    public static int makes(Item item) {
        return item == ModItems.ICE_ARROW.get() || item == ModItems.ICE_CRYSTAL.get() || item == ModItems.ICE_SPIKES.get() ? 64 : 1;
    }
    /** How fast the Ice Eruption runs along the ground (blocks a tick, before the giant's boost). */
    public static final double ERUPTION_SPEED = 1.0;
    /** How long (ticks) a spike of the Ice Eruption stands before it shatters (the client draws it as long). */
    public static final int SPIKE_TICKS = 50;

    private static final ResourceLocation ICE_ARMOR = Enhanced.id("iceman_ice_armor");
    private static final ResourceLocation ICE_TOUGHNESS = Enhanced.id("iceman_ice_toughness");
    private static final ResourceLocation ICE_SPEED = Enhanced.id("iceman_ice_speed");
    private static final ResourceLocation ICE_STRENGTH = Enhanced.id("iceman_ice_strength");
    private static final ResourceLocation ICE_KNOCKBACK = Enhanced.id("iceman_ice_knockback");
    private static final ResourceLocation GIANT_SCALE = Enhanced.id("iceman_giant_scale");
    private static final ResourceLocation GIANT_HEALTH = Enhanced.id("iceman_giant_health");
    private static final ResourceLocation GIANT_REACH = Enhanced.id("iceman_giant_reach");
    private static final ResourceLocation GIANT_BLOCK_REACH = Enhanced.id("iceman_giant_block_reach");
    private static final ResourceLocation GIANT_STEP = Enhanced.id("iceman_giant_step");
    private static final ResourceLocation GIANT_SPEED = Enhanced.id("iceman_giant_speed");
    private static final ResourceLocation GIANT_FALL = Enhanced.id("iceman_giant_fall");
    private static final ResourceLocation GIANT_STRENGTH = Enhanced.id("iceman_giant_strength");

    private static final Map<UUID, Long> NEXT_RAY = new HashMap<>();
    private static final Map<UUID, Long> NEXT_WEAPON = new HashMap<>();
    private static final Map<UUID, Float> GROWTH = new HashMap<>();
    /** When (game time) each giant has to shrink back: the giant lasts {@code giantSeconds}. */
    private static final Map<UUID, Long> GIANT_UNTIL = new HashMap<>();
    /** Where each sliding Iceman was the tick before. */
    private static final Map<UUID, Vec3> SLIDE_LAST = new HashMap<>();
    /** (3.23.1) His slide's last velocity (the client's moves reach the server unevenly: some ticks bring none). */
    private static final Map<UUID, Vec3> SLIDE_V = new HashMap<>();
    /**
     * (3.23.1, Yuval: "the ice platform comes a little late, so he looks as if he flies") How many ticks ahead of where the
     * server last saw him his ice is laid: his client is ahead of that by the time his moves take to come and the ice takes
     * to go back to him, so the ice must be waiting there already.
     */
    public static final int SLIDE_LEAD_TICKS = 6;
    private static final Map<UUID, Float> SHIELD_HP = new HashMap<>();
    private static final Map<UUID, Float> DOME_HP = new HashMap<>();
    /** (3.21.2) The strength his shield (or dome) was raised with, for his HUD. */
    private static final Map<UUID, Float> SHIELD_MAX = new HashMap<>();
    /** (3.21.2) What his HUD was last told (his shield's strength and the giant's end), so it is told only of a change. */
    private static final Map<UUID, String> HUD_SENT = new HashMap<>();
    private static final Map<UUID, Eruption> ERUPTIONS = new HashMap<>();

    /** An Ice Eruption running along the ground. */
    public static final class Eruption {
        final ServerLevel level;
        final Vec3 origin;
        final Vec3 dir;
        final double length;
        final float size;
        final float damage;
        final long start;
        double done;
        final Set<UUID> hit = new HashSet<>();

        Eruption(ServerLevel level, Vec3 origin, Vec3 dir, double length, float size, float damage, long start) {
            this.level = level;
            this.origin = origin;
            this.dir = dir;
            this.length = length;
            this.size = size;
            this.damage = damage;
            this.start = start;
        }
    }

    private IcemanAbilities() {
    }

    // ---- keys ----

    public static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        switch (ability) {
            case 1 -> {
                if (alt) {
                    if (down) {
                        eruption(player, data);
                    }
                } else {
                    ray(player, data, down);
                }
            }
            case 2 -> {
                if (!down) {
                    return;
                }
                if (alt) {
                    thermal(player, data);
                } else {
                    PowerTicker.toggleFlight(player);
                }
            }
            case 3 -> {
                if (down) {
                    if (alt) {
                        giant(player, data, !data.is(Live.ICEMAN_GIANT));
                    } else {
                        iceBody(player, data, !data.is(Live.ICEMAN_ICE));
                    }
                }
            }
            case 4 -> {
                if (down) {
                    if (alt) {
                        dome(player, data, !data.is(Live.ICEMAN_DOME));
                    } else {
                        shield(player, data, !data.is(Live.ICEMAN_SHIELD));
                    }
                }
            }
            case 5 -> {
                if (down) {
                    if (alt) {
                        prison(player, data);
                    } else if (!player.isSpectator()) {
                        Net.sendToPlayer(player, new IcemanFxPayload(IcemanFxPayload.WEAPONS, player.getId(), Vec3.ZERO, Vec3.ZERO, 0, 0));
                    }
                }
            }
            default -> {
            }
        }
    }

    // ---- how strong ----

    /** How many times as strong and far-reaching his powers are now: the giant's {@code giantPower} (as he grows), else 1. */
    public static float boost(ServerPlayer player, PowerData data) {
        float g = GROWTH.getOrDefault(player.getUUID(), 0.0F);
        return 1.0F + (IcemanConfig.GIANT_POWER.get().floatValue() - 1.0F) * g;
    }

    /** How far grown into the giant he is (0: his own size, 1: the giant). */
    public static float growth(Player player) {
        return GROWTH.getOrDefault(player.getUUID(), 0.0F);
    }

    /** What his ice can hit: anything a beam strikes, never himself. */
    private static boolean target(ServerPlayer player, Entity e) {
        return e != player && WandaAbilities.BEAM_TARGET.test(e);
    }

    // ---- R: the Freeze Ray ----

    private static void ray(ServerPlayer player, PowerData data, boolean down) {
        if (!down || player.isSpectator()) {
            data.set(Live.ICEMAN_RAY, false);
            return;
        }
        if (!data.is(Live.ICEMAN_RAY)) {
            data.set(Live.ICEMAN_RAY, true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE,
                    SoundSource.PLAYERS, 0.8F, 1.4F);
        }
    }

    /** The reach of the Freeze Ray now. */
    public static double rayRange(ServerPlayer player, PowerData data) {
        return IcemanConfig.RAY_RANGE.get() * boost(player, data);
    }

    private static void rayTick(ServerPlayer player, PowerData data) {
        if (!data.is(Live.ICEMAN_RAY)) {
            return;
        }
        if (player.isSpectator()) {
            data.set(Live.ICEMAN_RAY, false);
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Long next = NEXT_RAY.get(player.getUUID());
        if (next != null && now < next) {
            return;
        }
        NEXT_RAY.put(player.getUUID(), now + IcemanConfig.RAY_INTERVAL.get());
        player.causeFoodExhaustion(0.02F);
        float boost = boost(player, data);
        double range = rayRange(player, data);
        HitResult hit = Raycasts.any(player, range, e -> target(player, e), 1.0F);
        if (hit instanceof EntityHitResult entityHit) {
            Entity struck = entityHit.getEntity();
            if (!(struck instanceof LivingEntity living) || AreaTargets.mayHurt(player, living, true)) {
                Shots.hurt(player, struck, IcemanConfig.RAY_DAMAGE.get().floatValue() * boost);
                if (struck instanceof LivingEntity living) {
                    freeze(player, living, IcemanConfig.FREEZE_TICKS.get());
                }
            }
        }
        // the cold turns water to ice and lava to stone, and lays snow where it meets the ground
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult fluid = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        if (fluid.getType() == HitResult.Type.BLOCK && player.mayBuild()) {
            BlockPos at = fluid.getBlockPos();
            if (!freezeFluid(level, at)) {
                snowRound(level, at, fluid.getDirection(), boost > 1.5F ? 2 : 1);
            }
        }
        Vec3 to = hit.getLocation();
        quench(player, level, eye, to);
        level.sendParticles(ParticleTypes.SNOWFLAKE, to.x, to.y, to.z, 6, 0.3, 0.3, 0.3, 0.02);
        if (now % 8 == 0) {
            level.playSound(null, to.x, to.y, to.z, SoundEvents.POWDER_SNOW_PLACE, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /**
     * (3.23.1, Yuval: Iceman can freeze fire) Along the Freeze Ray every fire goes out, the fireballs in its way (a blaze's,
     * a ghast's, the Human Torch's, a burning arrow) freeze and fall as snow, and whatever burns in it stops burning.
     * @return how many fires it put out
     */
    public static int quench(ServerPlayer player, ServerLevel level, Vec3 from, Vec3 to) {
        int n = 0;
        Vec3 way = to.subtract(from);
        double length = way.length();
        BlockPos last = null;
        for (double d = 0.0; d <= length; d += 0.5) {
            BlockPos pos = BlockPos.containing(from.add(way.scale(d / Math.max(1.0E-6, length))));
            if (pos.equals(last)) {
                continue;
            }
            last = pos;
            BlockState state = level.getBlockState(pos);
            if ((state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) && player.mayBuild()) {
                level.removeBlock(pos, false);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.2F);
                n++;
            } else if (state.is(net.minecraft.tags.BlockTags.CAMPFIRES)
                    && state.hasProperty(net.minecraft.world.level.block.CampfireBlock.LIT)
                    && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT) && player.mayBuild()) {
                level.setBlock(pos, state.setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.2F);
                n++;
            }
        }
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(from, to).inflate(1.0);
        for (Entity e : level.getEntities(player, box, e -> e.isAlive())) {
            if (closest(from, to, e.position().add(0, e.getBbHeight() * 0.5, 0)) > 1.0 + e.getBbWidth()) {
                continue;
            }
            if (e instanceof net.minecraft.world.entity.projectile.Projectile && IceWorks.isFire(e)
                    && !(e instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && !arrow.isOnFire())) {
                if (e instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
                    e.clearFire(); // (a burning arrow flies on, put out)
                } else {
                    level.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY(), e.getZ(), 12, 0.3, 0.3, 0.3, 0.05);
                    level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY(), e.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
                    e.discard();
                }
                level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 1.3F);
                n++;
            } else if (e.isOnFire()) {
                e.clearFire();
                level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.3F);
                n++;
            }
        }
        return n;
    }

    /** How far {@code p} is from the segment {@code a}-{@code b}. */
    private static double closest(Vec3 a, Vec3 b, Vec3 p) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len < 1.0E-9 ? 0.0 : Mth.clamp(p.subtract(a).dot(ab) / len, 0.0, 1.0);
        return a.add(ab.scale(t)).distanceTo(p);
    }

    /** Freezes the fluid at {@code pos}: water to ice, lava to obsidian (a still pool) or cobblestone. @return whether it did */
    static boolean freezeFluid(ServerLevel level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        BlockState state = level.getBlockState(pos);
        if (fluid.isEmpty() || !state.is(Blocks.WATER) && !state.is(Blocks.LAVA)) {
            return false;
        }
        if (fluid.is(Fluids.WATER)) {
            level.setBlock(pos, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
        } else if (fluid.isSource()) {
            level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
        } else {
            level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.01);
        return true;
    }

    /** Snow on the ground round where the cold met it (and fire there goes out). */
    static void snowRound(ServerLevel level, BlockPos hit, Direction face, int radius) {
        BlockPos centre = face == Direction.UP ? hit.above() : hit.relative(face);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos col = centre.offset(dx, 0, dz);
                for (int dy = 1; dy >= -2; dy--) {
                    BlockPos p = col.above(dy);
                    BlockState state = level.getBlockState(p);
                    if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) {
                        level.removeBlock(p, false);
                        state = level.getBlockState(p);
                    }
                    if (state.isAir() && !level.getBlockState(p.below()).isAir()) {
                        if (freezeFluid(level, p.below())) {
                            break;
                        }
                        BlockState snow = Blocks.SNOW.defaultBlockState();
                        if (snow.canSurvive(level, p)) {
                            level.setBlock(p, snow, Block.UPDATE_ALL);
                        }
                        break;
                    }
                }
            }
        }
    }

    /**
     * Freezes a creature in a block of ice for {@code ticks}: it cannot move, strike or use anything (the {@code frozen}
     * effect), and everyone near sees the ice round it. The bosses and whoever cannot be held, and another Iceman, are only
     * chilled.
     *
     * @return whether it was frozen
     */
    public static boolean freeze(ServerPlayer iceman, LivingEntity target, int ticks) {
        if (!target.isAlive() || target instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return false;
        }
        target.clearFire();
        if (target.getType().is(ModTags.SPELLBOUND_IMMUNE) || coldProof(target)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), iceman);
            return false;
        }
        boolean fresh = !target.hasEffect(ModEffects.FROZEN);
        if (fresh) {
            FrozenHold.fresh(target);
        }
        if (!target.addEffect(new MobEffectInstance(ModEffects.FROZEN, ticks, 0, false, false, true), iceman)) {
            return false;
        }
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.hurtMarked = true;
        if (target.level() instanceof ServerLevel level) {
            Net.sendToPlayersNear(level, null, target.getX(), target.getY(), target.getZ(), 96, new IcemanFxPayload(IcemanFxPayload.FREEZE,
                    target.getId(), target.position(), target.position(), ticks, 0));
            if (fresh) {
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
        }
        return true;
    }

    /** Whether the cold cannot touch this creature: an Iceman's body (his cold row). */
    public static boolean coldProof(Entity entity) {
        return entity instanceof Player p && Powers.get(p).has(HeroAbility.ICEMAN_COLD);
    }

    // ---- Sneak + R: the Ice Eruption ----

    /** Ice bursts out of the ground towards where he looks. @return the eruption, or null if it is not ready */
    @Nullable
    public static Eruption eruption(ServerPlayer player, PowerData data) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !data.isReady(HeroAbility.ICEMAN_FREEZE, now)) {
            return null;
        }
        data.startCooldown(HeroAbility.ICEMAN_FREEZE, now, IcemanConfig.ERUPTION_COOLDOWN.get());
        float boost = boost(player, data);
        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        if (dir.lengthSqr() < 1.0E-4) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            dir = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        }
        dir = dir.normalize();
        double scale = player.getScale();
        Vec3 origin = player.position().add(dir.scale(1.2 * scale));
        double length = IcemanConfig.ERUPTION_LENGTH.get() * boost;
        float size = (float) Math.max(1.0, Math.sqrt(boost) * Math.min(scale, 4.0));
        Eruption e = new Eruption(level, origin, dir, length, size, IcemanConfig.ERUPTION_DAMAGE.get().floatValue() * boost, now);
        ERUPTIONS.put(player.getUUID(), e);
        Net.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, 160, new IcemanFxPayload(IcemanFxPayload.ERUPTION, player.getId(),
                origin, origin.add(dir.scale(length)), Math.round(size * 10.0F), level.random.nextInt()));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.5F, 0.5F);
        player.causeFoodExhaustion(1.0F);
        return e;
    }

    /** The ground under {@code p} (the top of the first solid block from a little above it down), or null. */
    @Nullable
    public static BlockPos groundAt(net.minecraft.world.level.Level level, Vec3 p, int up, int down) {
        BlockPos pos = BlockPos.containing(p.x, p.y + up, p.z);
        for (int i = 0; i <= up + down; i++) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && !state.canBeReplaced() || !state.getFluidState().isEmpty()) {
                return pos;
            }
            pos = pos.below();
        }
        return null;
    }

    private static void eruptionTick(ServerPlayer player) {
        Eruption e = ERUPTIONS.get(player.getUUID());
        if (e == null) {
            return;
        }
        long age = e.level.getGameTime() - e.start;
        double front = Math.min(e.length, (age + 1) * ERUPTION_SPEED * Math.max(1.0, e.size * 0.75));
        while (e.done < front) {
            e.done = Math.min(front, e.done + 1.0);
            Vec3 p = e.origin.add(e.dir.scale(e.done));
            BlockPos ground = groundAt(e.level, p, 3, 6);
            double y = ground == null ? p.y : ground.getY() + 1.0;
            if (ground != null && e.level.getFluidState(ground).is(Fluids.WATER) && player.mayBuild()) {
                freezeFluid(e.level, ground);
            }
            spike(player, e, new Vec3(p.x, y, p.z));
        }
        if (e.done >= e.length) {
            ERUPTIONS.remove(player.getUUID());
        }
    }

    /** One spike of ice bursts up at {@code at}: it hurts and hurls what stands there. */
    private static void spike(ServerPlayer player, Eruption e, Vec3 at) {
        double radius = 1.4 * e.size;
        double height = 3.0 * e.size;
        double launch = IcemanConfig.ERUPTION_LAUNCH.get();
        for (Entity entity : e.level.getEntities(player, new AABB(at, at).inflate(radius, 1.0, radius).expandTowards(0, height, 0),
                x -> x instanceof LivingEntity && x.isAlive() && !x.isSpectator())) {
            LivingEntity living = (LivingEntity) entity;
            double dx = living.getX() - at.x;
            double dz = living.getZ() - at.z;
            if (dx * dx + dz * dz > (radius + living.getBbWidth() / 2) * (radius + living.getBbWidth() / 2)
                    || !AreaTargets.mayHurt(player, living, true) || living instanceof Player p && p.isCreative()
                    || !e.hit.add(living.getUUID())) {
                continue;
            }
            Shots.hurt(player, living, e.damage);
            living.setDeltaMovement(e.dir.x * launch * 0.8, 0.6 + launch * 0.55 * Math.sqrt(e.size), e.dir.z * launch * 0.8);
            living.hurtMarked = true;
        }
        e.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                at.x, at.y + 0.3, at.z, (int) (10 * e.size), 0.5 * e.size, 0.3, 0.5 * e.size, 0.15);
        e.level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.0, at.z, (int) (6 * e.size), 0.6 * e.size, 1.0 * e.size, 0.6 * e.size, 0.05);
        e.level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 0.5F + e.level.random.nextFloat() * 0.3F);
    }

    /** The eruption he has running now, or null. */
    @Nullable
    public static Eruption eruptionOf(ServerPlayer player) {
        return ERUPTIONS.get(player.getUUID());
    }

    // ---- G: the ice slide; Sneak + G: thermal vision ----

    /**
     * While he slides (his flight), ice forms under his feet wherever he goes: a stair of ice under him, three blocks wide
     * (wider as the giant), up to where he looks, and it melts away after a while. Going down, the step is laid a few ticks
     * ahead and below him, and his own ice in his way melts first, so he slides down his stair rather than stopping on it.
     * (The slide itself is the client's: {@code IcemanFx.slide}.)
     */
    private static void slideTick(ServerPlayer player, PowerData data) {
        if (data.power() != Power.ICEMAN || !player.getAbilities().flying || player.isSpectator()) {
            SLIDE_LAST.remove(player.getUUID());
            SLIDE_V.remove(player.getUUID());
            return;
        }
        ServerLevel level = player.serverLevel();
        long ticks = IcemanConfig.SLIDE_ICE_TICKS.get();
        int r = slideRadius(player);
        Vec3 feet = player.position();
        UUID id = player.getUUID();
        // how he moves: the client moves him, so the server sees it in where he is from tick to tick
        Vec3 last = SLIDE_LAST.put(id, feet);
        Vec3 seen = last != null && feet.distanceToSqr(last) > 1.0E-6 && feet.distanceToSqr(last) < 16.0 ? feet.subtract(last)
                : player.getDeltaMovement();
        // (3.23.1) a tick with no move from his client (two came in the last one) keeps the way he was going
        Vec3 before = SLIDE_V.get(id);
        Vec3 v = seen.lengthSqr() < 1.0E-6 && before != null ? before : seen;
        SLIDE_V.put(id, seen);
        if (v.y < -0.05) {
            // down: clear his own ice from the path of the next ticks, then lay the step where he will be
            int ahead = 5;
            for (int k = 1; k <= ahead; k++) {
                Vec3 at = feet.add(v.scale(k));
                int floor = Mth.floor(at.y); // (every block whose top is over where his feet will be)
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        for (int y = floor; y <= Mth.floor(feet.y) + 1; y++) {
                            IceWorks.meltAt(id, BlockPos.containing(at.x + dx, y, at.z + dz));
                        }
                    }
                }
            }
            Vec3 at = feet.add(v.scale(ahead));
            BlockPos step = BlockPos.containing(at.x, Mth.floor(at.y) - 1, at.z); // (its top at or under his feet)
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    IceWorks.place(id, level, step.offset(dx, 0, dz), Blocks.PACKED_ICE, ticks);
                }
            }
        } else {
            // level or up: the stair under where he is and along the way he goes, as far as his client will be when the
            // ice reaches it (each step half a block on, so that a fast slide leaves no holes); from where the server saw
            // him last, so that the ice he has crossed in between is there too
            Vec3 from = last != null && feet.distanceToSqr(last) < 16.0 ? last : feet;
            Vec3 to = feet.add(v.scale(SLIDE_LEAD_TICKS));
            double length = to.subtract(from).length();
            int steps = Math.max(1, Math.min(48, (int) Math.ceil(length / 0.5)));
            BlockPos previous = null;
            for (int i = 0; i <= steps; i++) {
                Vec3 at = from.lerp(to, i / (double) steps);
                if (at.y > feet.y + 0.01 && v.y <= 0.05) {
                    at = new Vec3(at.x, feet.y, at.z); // (level: no step up from a jitter)
                }
                BlockPos below = BlockPos.containing(at.x, at.y - 1.0, at.z);
                if (below.equals(previous)) {
                    continue;
                }
                previous = below;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        IceWorks.place(id, level, below.offset(dx, 0, dz), Blocks.PACKED_ICE, ticks);
                    }
                }
            }
        }
        if (player.tickCount % 2 == 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, feet.x, feet.y, feet.z, 2, 0.3, 0.05, 0.3, 0.02);
        }
    }

    /** How far to either side of him the steps of his slide reach: 1 (three blocks wide), more as the giant. */
    public static int slideRadius(Player player) {
        return 1 + (int) Math.floor(Math.max(0.0, Math.min(player.getScale(), 16.0) - 1.0) / 3.0);
    }

    private static void thermal(ServerPlayer player, PowerData data) {
        boolean on = !data.is(Live.ICEMAN_THERMAL);
        data.set(Live.ICEMAN_THERMAL, on);
        if (!on) {
            dropNightVision(player);
        }
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.iceman.thermal.on" : "message.enhanced.iceman.thermal.off"), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, on ? 1.6F : 0.9F);
    }

    private static void thermalTick(ServerPlayer player, PowerData data) {
        if (data.is(Live.ICEMAN_THERMAL) && player.tickCount % 100 == 0 || data.is(Live.ICEMAN_THERMAL) && !player.hasEffect(MobEffects.NIGHT_VISION)) {
            // (hidden, and long enough that it never flickers as night vision does in its last ten seconds)
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
        }
    }

    private static void dropNightVision(ServerPlayer player) {
        MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
        if (vision != null && vision.isAmbient() && !vision.isVisible()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    // ---- V: the ice body; Sneak + V: the ice giant ----

    public static void iceBody(ServerPlayer player, PowerData data, boolean on) {
        if (on == data.is(Live.ICEMAN_ICE)) {
            return;
        }
        if (!on && data.is(Live.ICEMAN_GIANT)) {
            giant(player, data, false);
        }
        data.set(Live.ICEMAN_ICE, on);
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.GLASS_PLACE : SoundEvents.GLASS_BREAK,
                SoundSource.PLAYERS, 1.2F, on ? 0.7F : 1.1F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                player.getX(), player.getY() + player.getBbHeight() / 2, player.getZ(), 30, 0.4, player.getBbHeight() / 3, 0.4, 0.1);
        bodyModifiers(player, data);
    }

    public static void giant(ServerPlayer player, PowerData data, boolean on) {
        if (on == data.is(Live.ICEMAN_GIANT)) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (on && !data.isReady(HeroAbility.ICEMAN_GIANT, now)) {
            player.displayClientMessage(Component.translatable("message.enhanced.iceman.giant.rest"), true);
            return;
        }
        if (on && !data.is(Live.ICEMAN_ICE)) {
            iceBody(player, data, true);
        }
        data.set(Live.ICEMAN_GIANT, on);
        if (on) {
            GIANT_UNTIL.put(player.getUUID(), now + IcemanConfig.GIANT_SECONDS.get() * 20L);
        } else if (GIANT_UNTIL.remove(player.getUUID()) != null) {
            data.startCooldown(HeroAbility.ICEMAN_GIANT, now, IcemanConfig.GIANT_COOLDOWN.get() * 20);
        }
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.6F, on ? 0.5F : 1.2F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.0F, 0.4F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.iceman.giant.on" : "message.enhanced.iceman.giant.off"), true);
    }

    /** Grows towards the giant (or back), a step a tick, and keeps his body's modifiers as his states are. */
    private static void bodyTick(ServerPlayer player, PowerData data) {
        Long until = GIANT_UNTIL.get(player.getUUID());
        if (data.is(Live.ICEMAN_GIANT)) {
            if (until == null) {
                // a giant from before (a reload): his time starts now
                GIANT_UNTIL.put(player.getUUID(), player.serverLevel().getGameTime() + IcemanConfig.GIANT_SECONDS.get() * 20L);
            } else if (player.serverLevel().getGameTime() >= until) {
                giant(player, data, false);
            }
        }
        float target = data.is(Live.ICEMAN_GIANT) ? 1.0F : 0.0F;
        float g = GROWTH.getOrDefault(player.getUUID(), 0.0F);
        if (g != target) {
            float step = 1.0F / Math.max(1, IcemanConfig.GIANT_GROW_TICKS.get());
            g = target > g ? Math.min(target, g + step) : Math.max(target, g - step);
            if (g <= 0.0F) {
                GROWTH.remove(player.getUUID());
            } else {
                GROWTH.put(player.getUUID(), g);
            }
            if (player.tickCount % 4 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + player.getBbHeight() * 0.5,
                        player.getZ(), 20, player.getBbWidth(), player.getBbHeight() * 0.4, player.getBbWidth(), 0.05);
            }
        }
        bodyModifiers(player, data);
        if (data.is(Live.ICEMAN_ICE)) {
            if (player.tickCount % 6 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + player.getBbHeight() * 0.6,
                        player.getZ(), 1, player.getBbWidth() * 0.4, player.getBbHeight() * 0.3, player.getBbWidth() * 0.4, 0.0);
            }
            frostWalk(player);
        }
    }

    /** In the ice body, water freezes under his feet (as Frost Walker), so he slides over it. */
    private static void frostWalk(ServerPlayer player) {
        if (!player.onGround() && !player.isInWater() || !player.mayBuild()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        int r = 2 + (int) Math.min(6, player.getScale() / 3);
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-r, -1, -r), feet.offset(r, -1, r))) {
            if (p.distToCenterSqr(player.getX(), p.getY() + 0.5, player.getZ()) <= r * r
                    && level.getBlockState(p).is(Blocks.WATER) && level.getFluidState(p).isSource()
                    && level.getBlockState(p.above()).isAir()) {
                level.setBlock(p, Blocks.FROSTED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                level.scheduleTick(p.immutable(), Blocks.FROSTED_ICE, Mth.nextInt(level.random, 60, 120));
            }
        }
    }

    /** His body's modifiers, as his ice body and giant are now. */
    static void bodyModifiers(ServerPlayer player, PowerData data) {
        boolean ice = data.is(Live.ICEMAN_ICE);
        float g = GROWTH.getOrDefault(player.getUUID(), 0.0F);
        AttributeModifier.Operation base = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        AttributeModifier.Operation add = AttributeModifier.Operation.ADD_VALUE;
        set(player, Attributes.ARMOR, ICE_ARMOR, IcemanConfig.ICE_ARMOR.get() * (1.0 + g), ice, add);
        set(player, Attributes.ARMOR_TOUGHNESS, ICE_TOUGHNESS, 4.0 * (1.0 + g), ice, add);
        set(player, Attributes.MOVEMENT_SPEED, ICE_SPEED, IcemanConfig.ICE_SPEED.get(), ice, base);
        set(player, Attributes.ATTACK_DAMAGE, ICE_STRENGTH, IcemanConfig.ICE_STRENGTH.get(), ice, add);
        set(player, Attributes.KNOCKBACK_RESISTANCE, ICE_KNOCKBACK, 0.4 + 0.6 * g, ice, add);
        boolean grown = g > 1.0E-4F;
        double scale = IcemanConfig.GIANT_SCALE.get() - 1.0;
        set(player, Attributes.SCALE, GIANT_SCALE, scale * g, grown, base);
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        float before = player.getMaxHealth();
        set(player, Attributes.MAX_HEALTH, GIANT_HEALTH, (IcemanConfig.GIANT_HEALTH.get() - 1.0) * g, grown, base);
        float after = player.getMaxHealth();
        if (maxHealth != null && after > before + 1.0E-3F && player.isAlive()) {
            // growing gives him the health to fill the giant: he stays as hurt as he was
            player.setHealth(player.getHealth() * after / before);
        } else if (player.getHealth() > after) {
            player.setHealth(after);
        }
        set(player, Attributes.ENTITY_INTERACTION_RANGE, GIANT_REACH, 1.2 * scale * g, grown, add);
        set(player, Attributes.BLOCK_INTERACTION_RANGE, GIANT_BLOCK_REACH, 1.2 * scale * g, grown, add);
        set(player, Attributes.STEP_HEIGHT, GIANT_STEP, 0.6 * scale * g, grown, add);
        set(player, Attributes.MOVEMENT_SPEED, GIANT_SPEED, 1.5 * g, grown, base);
        set(player, Attributes.SAFE_FALL_DISTANCE, GIANT_FALL, 3.0 * scale * g, grown, add);
        set(player, Attributes.ATTACK_DAMAGE, GIANT_STRENGTH, 3.0 * scale * g, grown, add);
    }

    private static void set(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present,
                            AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (present) {
            if (existing == null || Math.abs(existing.amount() - amount) > 1.0E-6 || existing.operation() != operation) {
                if (existing != null) {
                    instance.removeModifier(id);
                }
                instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
            }
        } else if (existing != null) {
            instance.removeModifier(id);
        }
    }

    // ---- B: the ice shield; Sneak + B: the ice dome ----

    public static void shield(ServerPlayer player, PowerData data, boolean on) {
        if (on && !data.isReady(HeroAbility.ICEMAN_SHIELD, player.level().getGameTime())) {
            return;
        }
        data.set(Live.ICEMAN_SHIELD, on);
        if (on) {
            SHIELD_HP.put(player.getUUID(), IcemanConfig.SHIELD_HEALTH.get().floatValue() * boost(player, data));
            SHIELD_MAX.put(player.getUUID(), SHIELD_HP.get(player.getUUID()));
            if (data.is(Live.ICEMAN_DOME)) {
                data.set(Live.ICEMAN_DOME, false);
            }
        } else {
            SHIELD_HP.remove(player.getUUID());
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.GLASS_PLACE : SoundEvents.GLASS_BREAK,
                SoundSource.PLAYERS, 1.3F, on ? 0.5F : 1.0F);
    }

    public static void dome(ServerPlayer player, PowerData data, boolean on) {
        if (on && !data.isReady(HeroAbility.ICEMAN_SHIELD, player.level().getGameTime())) {
            return;
        }
        data.set(Live.ICEMAN_DOME, on);
        if (on) {
            DOME_HP.put(player.getUUID(), IcemanConfig.DOME_HEALTH.get().floatValue() * boost(player, data));
            SHIELD_MAX.put(player.getUUID(), DOME_HP.get(player.getUUID()));
            if (data.is(Live.ICEMAN_SHIELD)) {
                data.set(Live.ICEMAN_SHIELD, false);
            }
        } else {
            DOME_HP.remove(player.getUUID());
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.GLASS_PLACE : SoundEvents.GLASS_BREAK,
                SoundSource.PLAYERS, 1.3F, on ? 0.4F : 1.0F);
    }

    /** Where the great shield faces: along his look, level with the ground. */
    public static Vec3 facing(Entity player) {
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    /** The radius of his dome (it grows with him). */
    public static double domeRadius(LivingEntity player) {
        return 2.4 * player.getScale();
    }

    /** How far before him his great shield stands. */
    public static double shieldDistance(LivingEntity player) {
        return 1.6 * player.getScale();
    }

    /** Half the width of his great shield. */
    public static double shieldHalfWidth(LivingEntity player) {
        return 2.6 * player.getScale();
    }

    /** The height of his great shield. */
    public static double shieldHeight(LivingEntity player) {
        return 4.2 * player.getScale();
    }

    /** What is left of his shield (or dome) now; 0 when none is up. */
    public static float shieldLeft(Player player) {
        return SHIELD_HP.getOrDefault(player.getUUID(), 0.0F) + DOME_HP.getOrDefault(player.getUUID(), 0.0F);
    }

    /**
     * Whether his shield or dome stops a blow that comes from {@code from} (the attacker's or the blast's place; null for a
     * hurt that comes from nowhere: falling, drowning, hunger, which no shield stops). The great shield stops only what comes
     * from before him; the dome everything. What it stops wears it: blows and arrows less than energy (Eilon: it is
     * strongest against the physical), and when nothing is left it shatters.
     */
    public static boolean shieldTakes(ServerPlayer player, PowerData data, @Nullable Vec3 from, float amount, boolean physical) {
        boolean shield = data.is(Live.ICEMAN_SHIELD);
        boolean dome = data.is(Live.ICEMAN_DOME);
        if (!shield && !dome || from == null) {
            return false;
        }
        Vec3 centre = player.position().add(0, player.getBbHeight() * 0.5, 0);
        if (shield) {
            Vec3 to = from.subtract(centre);
            Vec3 flat = new Vec3(to.x, 0, to.z);
            if (flat.lengthSqr() < 1.0E-4 || flat.normalize().dot(facing(player)) < 0.2) {
                return false; // (from behind or beside him: the shield faces only one way)
            }
        }
        wear(player, data, amount * (physical ? 0.6F : 1.0F));
        return true;
    }

    /** Wears his shield or dome down by {@code amount}; shatters it when nothing is left. */
    public static void wear(ServerPlayer player, PowerData data, float amount) {
        Map<UUID, Float> hp = data.is(Live.ICEMAN_DOME) ? DOME_HP : SHIELD_HP;
        float left = hp.getOrDefault(player.getUUID(), 0.0F) - amount;
        if (left > 0.0F) {
            hp.put(player.getUUID(), left);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1.0F, 0.8F);
            return;
        }
        boolean wasDome = data.is(Live.ICEMAN_DOME);
        hp.remove(player.getUUID());
        data.set(Live.ICEMAN_SHIELD, false);
        data.set(Live.ICEMAN_DOME, false);
        data.startCooldown(HeroAbility.ICEMAN_SHIELD, player.level().getGameTime(), IcemanConfig.SHIELD_COOLDOWN.get());
        ServerLevel level = player.serverLevel();
        Vec3 at = wasDome ? player.position().add(0, player.getBbHeight() * 0.5, 0)
                : player.position().add(facing(player).scale(shieldDistance(player))).add(0, shieldHeight(player) * 0.4, 0);
        double radius = wasDome ? domeRadius(player) : shieldHalfWidth(player);
        Net.sendToPlayersNear(level, null, at.x, at.y, at.z, 96, new IcemanFxPayload(IcemanFxPayload.SHATTER, player.getId(), at, at,
                0, (int) Math.round(radius * 10.0)));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at.x, at.y, at.z, 80,
                radius * 0.5, radius * 0.5, radius * 0.5, 0.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.iceman.shield.shattered"), true);
    }

    /** Arrows and every other thing flying at him stop at his shield or dome (an arrow falls back from it). */
    private static void shieldTick(ServerPlayer player, PowerData data) {
        boolean shield = data.is(Live.ICEMAN_SHIELD);
        boolean dome = data.is(Live.ICEMAN_DOME);
        if (!shield && !dome) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 centre = player.position().add(0, player.getBbHeight() * 0.5, 0);
        double reach = (dome ? domeRadius(player) : shieldDistance(player) + shieldHalfWidth(player)) + 2.0;
        Vec3 face = facing(player);
        for (Entity e : level.getEntities(player, new AABB(centre, centre).inflate(reach),
                x -> x instanceof Projectile p && p.getOwner() != player && !x.isRemoved())) {
            Vec3 rel = e.position().subtract(player.position());
            boolean stops;
            if (dome) {
                stops = e.position().distanceTo(centre) < domeRadius(player) + 0.6;
            } else {
                double along = rel.x * face.x + rel.z * face.z;
                double side = Math.abs(rel.x * face.z - rel.z * face.x);
                stops = along > 0.2 && along < shieldDistance(player) + 0.8 && side < shieldHalfWidth(player)
                        && rel.y > -1.0 && rel.y < shieldHeight(player);
            }
            if (!stops) {
                continue;
            }
            if (e instanceof AbstractArrow arrow) {
                Vec3 v = arrow.getDeltaMovement();
                arrow.setDeltaMovement(v.scale(-0.15).add(0, -0.1, 0));
                arrow.hurtMarked = true;
            } else {
                e.discard();
            }
            level.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY(), e.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
            wear(player, data, 3.0F);
            if (!data.is(Live.ICEMAN_SHIELD) && !data.is(Live.ICEMAN_DOME)) {
                return;
            }
        }
        if (dome && player.tickCount % 5 == 0) {
            // whoever hunts him is pushed out of the dome
            double r = domeRadius(player);
            for (Entity e : level.getEntities(player, new AABB(centre, centre).inflate(r),
                    x -> x instanceof net.minecraft.world.entity.monster.Enemy && x instanceof LivingEntity && x.isAlive())) {
                if (e.position().distanceTo(player.position()) < r) {
                    Shots.push(e, player.position(), 0.6, 0.15);
                }
            }
        }
    }

    // ---- N: the ice weapons; Sneak + N: the ice prison ----

    /**
     * He makes one of his ice weapons ({@link #WEAPONS}): it is put in his hand if it is empty, else in his inventory (or at
     * his feet). The arrows and the blocks of ice come 64 at a time. @return whether he made it
     */
    public static boolean makeWeapon(ServerPlayer player, int index) {
        PowerData data = Powers.get(player);
        if (!data.has(HeroAbility.ICEMAN_WEAPONS) || index < 0 || index >= WEAPONS.size() || player.isSpectator()) {
            return false;
        }
        long now = player.level().getGameTime();
        Long next = NEXT_WEAPON.get(player.getUUID());
        if (next != null && now < next) {
            return false;
        }
        NEXT_WEAPON.put(player.getUUID(), now + 5);
        Item item = WEAPONS.get(index).get();
        give(player, new ItemStack(item, makes(item)));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
        return true;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        } else if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /**
     * A prison of ice rises round what he looks at (a creature, or the place): walls of clear ice, a floor and roof of packed
     * ice, and the one inside is frozen in it a while. It melts after {@code prisonTicks}. @return the creature caught, or
     * null (also when it was not ready)
     */
    @Nullable
    public static LivingEntity prison(ServerPlayer player, PowerData data) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !data.isReady(HeroAbility.ICEMAN_WEAPONS, now)) {
            return null;
        }
        double range = IcemanConfig.PRISON_RANGE.get() * boost(player, data);
        HitResult hit = Raycasts.any(player, range, e -> target(player, e) && e instanceof LivingEntity, 1.0F);
        LivingEntity caught = null;
        BlockPos base;
        int half;
        int height;
        if (hit instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity living && AreaTargets.mayHurt(player, living, true)) {
            caught = living;
            base = living.blockPosition();
            half = Math.max(1, (int) Math.ceil(living.getBbWidth() / 2.0 + 0.3));
            height = Math.max(2, (int) Math.ceil(living.getBbHeight() + 0.5));
        } else if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult bh) {
            base = bh.getBlockPos().relative(bh.getDirection());
            half = 1;
            height = 3;
        } else {
            return null;
        }
        data.startCooldown(HeroAbility.ICEMAN_WEAPONS, now, IcemanConfig.PRISON_COOLDOWN.get());
        long ticks = IcemanConfig.PRISON_TICKS.get();
        for (int dx = -half - 1; dx <= half + 1; dx++) {
            for (int dz = -half - 1; dz <= half + 1; dz++) {
                for (int dy = -1; dy <= height; dy++) {
                    boolean wall = Math.abs(dx) == half + 1 || Math.abs(dz) == half + 1;
                    boolean cap = dy == -1 || dy == height;
                    if (!wall && !cap) {
                        continue;
                    }
                    IceWorks.place(player.getUUID(), level, base.offset(dx, dy, dz), cap ? Blocks.PACKED_ICE : Blocks.ICE, ticks);
                }
            }
        }
        if (caught != null) {
            Shots.hurt(player, caught, 2.0F * boost(player, data));
            freeze(player, caught, Math.min((int) ticks, IcemanConfig.FREEZE_TICKS.get() * 2));
        }
        level.playSound(null, base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5, SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 2.0F, 0.5F);
        level.sendParticles(ParticleTypes.SNOWFLAKE, base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5, 40, half + 0.5, height * 0.5, half + 0.5, 0.05);
        return caught;
    }

    // ---- every tick, and ending ----

    public static void tick(ServerPlayer player, PowerData data) {
        if (data.has(HeroAbility.ICEMAN_FREEZE)) {
            rayTick(player, data);
        }
        eruptionTick(player);
        slideTick(player, data);
        thermalTick(player, data);
        bodyTick(player, data);
        shieldTick(player, data);
        if (data.has(HeroAbility.ICEMAN_COLD)) {
            // the cold of powder snow never takes hold of him
            player.setTicksFrozen(0);
        }
        IceWorks.tick(player.getUUID(), player.level().getGameTime());
        IcemanArrows.tick(player);
        hudTick(player, data);
    }

    /**
     * (3.21.2) His HUD: while his shield or dome is up, how much more it can stop before it shatters; while he is the
     * giant, when he shrinks back. Neither is in his synced data, so he is told (alone) whenever one changes.
     */
    private static void hudTick(ServerPlayer player, PowerData data) {
        boolean up = data.is(Live.ICEMAN_SHIELD) || data.is(Live.ICEMAN_DOME);
        float left = up ? shieldLeft(player) : 0.0F;
        float max = up ? SHIELD_MAX.getOrDefault(player.getUUID(), left) : 0.0F;
        long until = data.is(Live.ICEMAN_GIANT) ? GIANT_UNTIL.getOrDefault(player.getUUID(), 0L) : 0L;
        String key = Math.round(left * 10.0F) + "/" + Math.round(max * 10.0F) + "/" + until;
        if (key.equals(HUD_SENT.get(player.getUUID()))) {
            return;
        }
        HUD_SENT.put(player.getUUID(), key);
        Net.sendToPlayer(player, new IcemanFxPayload(IcemanFxPayload.HUD, player.getId(), new Vec3(left, max, until), Vec3.ZERO, 0, 0));
    }

    /** His shield's strength when it was raised (for the HUD); 0 when none is up. */
    public static float shieldMax(Player player) {
        return SHIELD_MAX.getOrDefault(player.getUUID(), 0.0F);
    }

    /** When (game time) the giant shrinks back; 0 when he is not the giant. */
    public static long giantUntil(Player player) {
        return GIANT_UNTIL.getOrDefault(player.getUUID(), 0L);
    }

    public static void endAll(ServerPlayer player, PowerData data) {
        data.set(Live.ICEMAN_RAY, false);
        data.set(Live.ICEMAN_ICE, false);
        data.set(Live.ICEMAN_GIANT, false);
        GIANT_UNTIL.remove(player.getUUID());
        data.set(Live.ICEMAN_SHIELD, false);
        data.set(Live.ICEMAN_DOME, false);
        if (data.is(Live.ICEMAN_THERMAL)) {
            data.set(Live.ICEMAN_THERMAL, false);
            dropNightVision(player);
        }
        GROWTH.remove(player.getUUID());
        bodyModifiers(player, data);
        IceWorks.meltAll(player.getUUID());
        forget(player.getUUID());
    }

    public static void forget(UUID player) {
        NEXT_RAY.remove(player);
        NEXT_WEAPON.remove(player);
        SHIELD_HP.remove(player);
        DOME_HP.remove(player);
        ERUPTIONS.remove(player);
        GIANT_UNTIL.remove(player);
        SLIDE_LAST.remove(player);
        SLIDE_V.remove(player);
        SHIELD_MAX.remove(player);
        HUD_SENT.remove(player);
        IcemanArrows.forget(player);
    }

    public static void clear() {
        NEXT_RAY.clear();
        NEXT_WEAPON.clear();
        GROWTH.clear();
        SHIELD_HP.clear();
        DOME_HP.clear();
        ERUPTIONS.clear();
        GIANT_UNTIL.clear();
        SLIDE_LAST.clear();
        SLIDE_V.clear();
        SHIELD_MAX.clear();
        HUD_SENT.clear();
        IcemanArrows.clear();
        FrozenHold.clear();
        IceWorks.clear();
    }
}
