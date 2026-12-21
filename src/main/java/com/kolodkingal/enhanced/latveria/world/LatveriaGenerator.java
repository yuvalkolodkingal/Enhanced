package com.kolodkingal.enhanced.latveria.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.GROUND;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.bits;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.hash;

/**
 * Latveria's land (3.29), {@code enhanced:latveria}: Doom's kingdom as a world of its own. A walled Balkan-gothic town
 * in a valley of snow ({@link LatveriaHouses}), Castle Doom in its middle ({@link LatveriaCastle}), snowy mountains with
 * pine forest round it ({@link LatveriaTerrain}), a road out of the city gate.
 *
 * <p>Made straight into the chunk, no noise and no neighbours: every height is a function of its place and every
 * building is drawn cut to the chunk ({@link Pen}), so a chunk is made alone, deterministically, in a few milliseconds.
 */
public class LatveriaGenerator extends ChunkGenerator {
    public static final MapCodec<LatveriaGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(i, i.stable(LatveriaGenerator::new)));

    private static final EnumSet<Heightmap.Types> HEIGHTMAPS = EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);
    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState().setValue(BlockStateProperties.SNOWY, true);
    private static final BlockState SNOW_BLOCK = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState LOG = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState LEAVES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    private static final BlockState[] COBBLES = {Blocks.COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState(),
            Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
            Blocks.GRAVEL.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState()};

    public LatveriaGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ---- the chunk ----

    /** Makes one chunk of Latveria: the land's columns, the castle's shell, the town, the forest, the snow. */
    public void fill(ChunkAccess chunk) {
        fill(chunk, 0);
    }

    /**
     * (3.29.3) Makes one chunk of Latveria drawn {@code dz} blocks south of its plan's coordinates: Earth-828's generator
     * hands Latveria's lands to this ({@link com.kolodkingal.enhanced.latveria.Latveria#DZ}).
     */
    public static void fill(ChunkAccess chunk, int dz) {
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ() - dz;
        int minY = chunk.getMinBuildHeight();
        int maxY = chunk.getMaxBuildHeight() - 1;
        for (int i = 0; i < 16; i++) {
            for (int k = 0; k < 16; k++) {
                column(chunk, i, k, x0 + i, z0 + k, minY, maxY);
            }
        }
        Pen pen = new Pen(chunk, dz);
        LatveriaTown.draw(pen);
        LatveriaCastle.furnish(pen);
        forest(pen);
        Heightmap.primeHeightmaps(chunk, HEIGHTMAPS);
        snow(pen);
    }

    private static void put(ChunkAccess chunk, int i, int y, int k, BlockState state) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        section.setBlockState(i, y & 15, k, state);
    }

    /** One column: the rock under it, its surface (a street, a lot, a slope of the mountains), the castle's shell over it. */
    private static void column(ChunkAccess chunk, int i, int k, int x, int z, int minY, int maxY) {
        int rise = LatveriaTerrain.rise(x, z);
        int top = LatveriaTerrain.top(x, z);
        put(chunk, i, minY, k, BEDROCK);
        for (int y = minY + 1; y <= top - 4; y++) {
            put(chunk, i, y, k, STONE);
        }
        long h = hash(x, z, 4111);
        if (LatveriaPlan.inPlaza(x, z)) {
            for (int y = top - 3; y < GROUND; y++) {
                put(chunk, i, y, k, STONE);
            }
            int to = Math.min(maxY, LatveriaCastle.bound(x, z));
            for (int y = GROUND; y <= to; y++) {
                BlockState state = LatveriaCastle.shell(x, y, z);
                if (state != null && state != Pen.AIR) {
                    put(chunk, i, y, k, state);
                }
            }
            return;
        }
        for (int y = top - 3; y < top; y++) {
            put(chunk, i, y, k, DIRT);
        }
        int outside = LatveriaPlan.outside(x, z);
        if (outside <= 0) {
            // the town: cobbles on its streets and its square, snow and earth on its lots (the houses draw their own)
            if (LatveriaPlan.street(x, z) || outside > -LatveriaPlan.WALL_THICK) {
                put(chunk, i, GROUND, k, cobble(h));
            } else {
                put(chunk, i, GROUND, k, SNOW_BLOCK);
            }
            return;
        }
        if (rise == 0) {
            // the valley's floor outside the wall: the road north out of the gate, snowy meadow beside it
            if (z < 0 && Math.abs(x) <= (z > -LatveriaPlan.WALL - 20 ? 10 : 3)) {
                put(chunk, i, top, k, bits(h, 3, 5) == 0 ? SNOW_BLOCK : cobble(h));
            } else {
                put(chunk, i, top, k, GRASS);
                put(chunk, i, top + 1, k, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + bits(h, 7, 2)));
            }
            return;
        }
        int steep = Math.max(Math.max(Math.abs(LatveriaTerrain.rise(x + 1, z) - rise), Math.abs(LatveriaTerrain.rise(x - 1, z) - rise)),
                Math.max(Math.abs(LatveriaTerrain.rise(x, z + 1) - rise), Math.abs(LatveriaTerrain.rise(x, z - 1) - rise)));
        if (steep >= 3) {
            // cliffs: bare rock, no snow holds on them
            BlockState rock = bits(h, 5, 3) == 0 ? Blocks.ANDESITE.defaultBlockState() : bits(h, 5, 3) == 1 ? Blocks.TUFF.defaultBlockState() : STONE;
            for (int y = top - 3; y <= top; y++) {
                put(chunk, i, y, k, rock);
            }
            return;
        }
        if (rise > LatveriaTerrain.TREE_LINE) {
            // high up: deep snow on rock
            put(chunk, i, top - 1, k, SNOW_BLOCK);
            put(chunk, i, top, k, SNOW_BLOCK);
            if (top + 1 <= maxY && steep <= 1) {
                put(chunk, i, top + 1, k, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + bits(h, 7, 3)));
            }
            return;
        }
        put(chunk, i, top, k, GRASS);
        put(chunk, i, top + 1, k, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + bits(h, 7, 2)));
    }

    /** A cobble of the streets: mostly cobblestone, worn stone among it. */
    static BlockState cobble(long h) {
        return COBBLES[bits(h, 11, COBBLES.length)];
    }

    // ---- the forest ----

    /** The pines of the forest's cells that reach into this chunk. */
    private static void forest(Pen pen) {
        int cx0 = Math.floorDiv(pen.minX - 4, 6);
        int cx1 = Math.floorDiv(pen.maxX + 4, 6);
        int cz0 = Math.floorDiv(pen.minZ - 4, 6);
        int cz1 = Math.floorDiv(pen.maxZ + 4, 6);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                int[] tree = LatveriaTerrain.pine(cx, cz);
                if (tree != null && pen.touches(tree[0] - 4, tree[1] - 4, tree[0] + 4, tree[1] + 4)) {
                    pine(pen, tree[0], LatveriaTerrain.top(tree[0], tree[1]) + 1, tree[1], tree[2], tree[3] == 1);
                }
            }
        }
    }

    /**
     * A snowy pine: a spruce trunk {@code height} tall from y, its boughs in tiers that narrow to the top, snow lying on
     * every tier.
     */
    static void pine(Pen pen, int x, int y, int z, int height, boolean wide) {
        int top = y + height;
        for (int yy = y; yy < top; yy++) {
            pen.set(x, yy, z, LOG);
        }
        int lowest = y + Math.max(2, height / 4);
        int maxR = wide ? 4 : 3;
        for (int yy = top; yy >= lowest; yy--) {
            int fromTop = top - yy;
            int r = Math.min(maxR, (fromTop + 2) / 2);
            if (fromTop % 2 == 1 && r > 1) {
                r--;
            }
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 && yy < top) {
                        continue;
                    }
                    double d = Math.hypot(dx, dz);
                    if (d > r + 0.35) {
                        continue;
                    }
                    if (pen.has(x + dx, z + dz) && pen.get(x + dx, yy, z + dz).isAir()) {
                        pen.set(x + dx, yy, z + dz, LEAVES);
                        // snow on the outer boughs of a tier (where the tier above does not cover them)
                        if (pen.get(x + dx, yy + 1, z + dz).isAir() && (d > r - 1.2 || fromTop == 0)) {
                            pen.set(x + dx, yy + 1, z + dz, SNOW);
                        }
                    }
                }
            }
        }
        pen.set(x, top + 1, z, SNOW);
    }

    // ---- the snow ----

    /**
     * Light snow on every upturned face the builders left bare (wall tops, ledges, the plaza); on the streets only in
     * patches, where the people's feet have not swept it.
     */
    private static void snow(Pen pen) {
        ChunkAccess chunk = pen.canvas.chunk();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 16; i++) {
            for (int k = 0; k < 16; k++) {
                int x = pen.minX + i;
                int z = pen.minZ + k;
                if (LatveriaPlan.outside(x, z) > 0) {
                    continue;
                }
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, i, k);
                if (y + 1 >= chunk.getMaxBuildHeight()) {
                    continue;
                }
                at.set(x, y, z + pen.dz);
                BlockState top = chunk.getBlockState(at);
                if (top.isAir() || top.is(Blocks.SNOW) || top.getLightEmission() > 0 || !top.isFaceSturdy(chunk, at, Direction.UP)) {
                    continue;
                }
                long h = hash(x, z, 9091);
                boolean street = y == GROUND && LatveriaPlan.street(x, z);
                int chance = street ? 3 : LatveriaPlan.inPlaza(x, z) && y <= GROUND + 4 ? 4 : 9;
                if (bits(h, 5, 10) < chance) {
                    pen.set(x, y + 1, z, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + (street ? 0 : bits(h, 9, 2))));
                }
            }
        }
    }

    // ---- the game's questions ----

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        fill(chunk);
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager, StructureManager structureManager,
                             ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
    }

    @Override
    public int getGenDepth() {
        return 384;
    }

    @Override
    public int getSeaLevel() {
        return GROUND - 20;
    }

    @Override
    public int getMinY() {
        return -64;
    }

    /** The top of the land and the castle over a column (the houses and the trees are not counted). */
    public static int top(int x, int z) {
        if (LatveriaPlan.inPlaza(x, z)) {
            for (int y = LatveriaCastle.bound(x, z); y > GROUND; y--) {
                BlockState state = LatveriaCastle.shell(x, y, z);
                if (state != null && state != Pen.AIR) {
                    return y;
                }
            }
            return GROUND;
        }
        return LatveriaTerrain.top(x, z);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return top(x, z) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        BlockState[] column = new BlockState[height.getHeight()];
        Arrays.fill(column, Blocks.AIR.defaultBlockState());
        int minY = height.getMinBuildHeight();
        int top = Math.min(top(x, z), height.getMaxBuildHeight() - 1);
        for (int y = minY; y <= top; y++) {
            column[y - minY] = STONE;
        }
        return new NoiseColumn(minY, column);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Latveria: " + (LatveriaPlan.inPlaza(pos.getX(), pos.getZ()) ? "Castle Doom"
                : LatveriaPlan.outside(pos.getX(), pos.getZ()) <= 0 ? "the town" : "the mountains"));
    }
}
