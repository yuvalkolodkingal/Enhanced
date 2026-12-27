package com.kolodkingal.enhanced.asgard;

import com.kolodkingal.enhanced.Enhanced;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The stair down to Odin's vault (3.35.2, GitHub issue 48). Until 3.35.1 its template had the stairwell's own wall
 * across the mouth of the corridor to the vault, and nobody can break a block of the city: the vault could not be
 * walked to. The template is fixed; a city built before keeps its chunks, so {@link #tick} opens the wall there.
 */
public final class VaultStair {
    /** Where the stair meets the corridor: the nine blocks that were a wall. */
    public static final BoundingBox MOUTH = new BoundingBox(-1, 71, -56, 1, 73, -56);

    private VaultStair() {
    }

    /** Asgard's level tick: looks every 100 ticks. */
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 100L == 57L) {
            open(level);
        }
    }

    /**
     * Opens the mouth of the corridor if the old wall stands there whole; whether it did. Anything else there is
     * someone's own building and stays.
     */
    public static boolean open(ServerLevel level) {
        for (BlockPos pos : mouth()) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(Blocks.DEEPSLATE_BRICKS)) {
                return false;
            }
        }
        for (BlockPos pos : mouth()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        Enhanced.LOGGER.info("Asgard: the wall across the stair to Odin's vault is opened");
        return true;
    }

    private static Iterable<BlockPos> mouth() {
        return BlockPos.betweenClosed(MOUTH.minX(), MOUTH.minY(), MOUTH.minZ(), MOUTH.maxX(), MOUTH.maxY(), MOUTH.maxZ());
    }
}
