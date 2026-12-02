package com.kolodkingal.enhanced.iceman;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The ice Iceman builds that does not last (3.21): the ice he slides on, and his ice prisons. Each block is put only where
 * nothing was (air, or what any block may replace: grass, snow, water is not), and melts away on its own when its time is
 * up, unless something else stands there by then. Kept per Iceman, so his ice melts when he leaves or dies.
 */
public final class IceWorks {
    private record Placed(ServerLevel level, Block block, long melts) {
    }

    private static final Map<UUID, Map<BlockPos, Placed>> ICE = new HashMap<>();

    private IceWorks() {
    }

    /**
     * Puts a block of ice at {@code pos} for {@code ticks}, if the place is free.
     *
     * @return whether it was put
     */
    public static boolean place(UUID owner, ServerLevel level, BlockPos pos, Block block, long ticks) {
        BlockState there = level.getBlockState(pos);
        Map<BlockPos, Placed> mine = ICE.computeIfAbsent(owner, k -> new LinkedHashMap<>());
        long melts = level.getGameTime() + ticks;
        if (there.is(block) && mine.containsKey(pos)) {
            // his own ice already: it lasts longer
            mine.put(pos.immutable(), new Placed(level, block, Math.max(melts, mine.get(pos).melts())));
            return true;
        }
        if (!(there.isAir() || there.canBeReplaced() && there.getFluidState().isEmpty()) || level.isOutsideBuildHeight(pos)) {
            return false;
        }
        if (!level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL)) {
            return false;
        }
        mine.put(pos.immutable(), new Placed(level, block, melts));
        return true;
    }

    /** Melts what of his ice has had its time (3.23.1: and what fire or lava touches, every half second). */
    public static void tick(UUID owner, long now) {
        Map<BlockPos, Placed> mine = ICE.get(owner);
        if (mine == null) {
            return;
        }
        boolean heat = now % 10 == 0;
        for (Iterator<Map.Entry<BlockPos, Placed>> it = mine.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Placed> e = it.next();
            if (e.getValue().level().getGameTime() >= e.getValue().melts()
                    || heat && heated(e.getValue().level(), e.getKey())) {
                if (heat && e.getValue().level().getGameTime() < e.getValue().melts()) {
                    steam(e.getValue().level(), e.getKey());
                }
                melt(e.getKey(), e.getValue());
                it.remove();
            }
        }
        if (mine.isEmpty()) {
            ICE.remove(owner);
        }
    }

    /**
     * His own ice at {@code pos} melts now (what is not his stays). @return whether there was his ice to melt
     */
    public static boolean meltAt(UUID owner, BlockPos pos) {
        Map<BlockPos, Placed> mine = ICE.get(owner);
        Placed p = mine == null ? null : mine.remove(pos);
        if (p == null) {
            return false;
        }
        melt(pos, p);
        return true;
    }

    /**
     * Fire melts his crystal ice (3.21.1): every block of crystal ice or spiked ice wall within {@code radius} of {@code pos}
     * shatters, dropping nothing. @return how many shattered
     */
    public static int meltCrystal(ServerLevel level, BlockPos pos, int radius) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))) {
            BlockState state = level.getBlockState(p);
            if (state.is(com.kolodkingal.enhanced.registry.ModBlocks.ICE_CRYSTAL.get())
                    || state.is(com.kolodkingal.enhanced.registry.ModBlocks.ICE_SPIKES.get())) {
                level.destroyBlock(p, false);
                level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
                n++;
            }
        }
        return n;
    }

    /** (3.23.1) Whether this block is fire, lava or something burning hot that melts ice beside it. */
    public static boolean hot(BlockState state) {
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(net.minecraft.tags.BlockTags.CAMPFIRES) && state.hasProperty(net.minecraft.world.level.block.CampfireBlock.LIT)
                && state.getValue(net.minecraft.world.level.block.CampfireBlock.LIT);
    }

    /** Whether fire, lava or a burning block touches the block at {@code pos}. */
    static boolean heated(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            // (not from below: heat rises, and he must be able to slide over lava on his ice)
            if (d != net.minecraft.core.Direction.DOWN && hot(level.getBlockState(pos.relative(d)))) {
                return true;
            }
        }
        return false;
    }

    /** (3.23.1) Whether this projectile is fire: a fireball, the Human Torch's, or anything burning. */
    public static boolean isFire(net.minecraft.world.entity.Entity projectile) {
        return projectile instanceof net.minecraft.world.entity.projectile.Fireball
                || projectile instanceof com.kolodkingal.enhanced.entity.JimFireballEntity || projectile.isOnFire();
    }

    /** (3.23.1) Fire struck at {@code pos}: anyone's ice that will melt within {@code radius} melts now. @return how much */
    public static int meltNear(ServerLevel level, BlockPos pos, int radius) {
        int n = 0;
        for (Map<BlockPos, Placed> mine : ICE.values()) {
            for (Iterator<Map.Entry<BlockPos, Placed>> it = mine.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<BlockPos, Placed> e = it.next();
                BlockPos p = e.getKey();
                if (e.getValue().level() == level && Math.abs(p.getX() - pos.getX()) <= radius
                        && Math.abs(p.getY() - pos.getY()) <= radius && Math.abs(p.getZ() - pos.getZ()) <= radius) {
                    steam(level, p);
                    melt(p, e.getValue());
                    it.remove();
                    n++;
                }
            }
        }
        return n;
    }

    private static void steam(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
        if (level.random.nextInt(3) == 0) {
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS,
                    0.5F, 1.4F);
        }
    }

    /** All his ice melts now. */
    public static void meltAll(UUID owner) {
        Map<BlockPos, Placed> mine = ICE.remove(owner);
        if (mine != null) {
            mine.forEach(IceWorks::melt);
        }
    }

    /** How many blocks of his ice stand now. */
    public static int count(UUID owner) {
        Map<BlockPos, Placed> mine = ICE.get(owner);
        return mine == null ? 0 : mine.size();
    }

    /** Whether this block is one of anyone's ice that will melt. */
    public static boolean isTemporary(ServerLevel level, BlockPos pos) {
        for (Map<BlockPos, Placed> mine : ICE.values()) {
            Placed p = mine.get(pos);
            if (p != null && p.level() == level) {
                return true;
            }
        }
        return false;
    }

    /** The places of his ice now (for tests). */
    public static List<BlockPos> of(UUID owner) {
        Map<BlockPos, Placed> mine = ICE.get(owner);
        return mine == null ? List.of() : new ArrayList<>(mine.keySet());
    }

    private static void melt(BlockPos pos, Placed p) {
        if (p.level().isLoaded(pos) && p.level().getBlockState(pos).is(p.block())) {
            p.level().setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (p.level().random.nextInt(3) == 0) {
                p.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, p.block().defaultBlockState()),
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.0);
            }
        }
    }

    /** The server has stopped (its players logged out first, and their ice melted then). */
    public static void clear() {
        ICE.clear();
    }
}
