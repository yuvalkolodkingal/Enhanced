package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.asgard.build.CityCanvas;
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
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Earth-828, the Fantastic Four's universe (3.26), Eilon's: a city of the future as the 1960s dreamed it, without end.
 * White round towers crowned with flying saucers, stepped towers of quartz and cyan glass, glass domes, parks with
 * fountains, light streets with lamps; flying cars go over them ({@link FlyingCarEntity}). In the city block at the
 * origin stands the Baxter Building ({@link Baxter}): a white tower of blue glass, the 4 on its face, two horns on its
 * crown, a plaza with a fountain before it and the rocket's pad beside it. Inside: the lobby with its sunken teal couch,
 * the elevator, the family's home and Reed's laboratory.
 *
 * <p>Made block by block straight into the chunk, no noise: every block of the skyline is a function of its place (so
 * the base columns are known without making a chunk); the furniture of the Baxter Building is laid afterwards through a
 * {@link CityCanvas}, clipped to the chunk.
 */
public class FutureCityGenerator extends ChunkGenerator {
    public static final MapCodec<FutureCityGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(i, i.stable(FutureCityGenerator::new)));

    public static final int GROUND = Baxter.GROUND;
    /** A city block with its street, the street, a lot. */
    public static final int BLOCK = 64;
    public static final int STREET = 10;
    public static final int LOT = 27;

    private static final EnumSet<Heightmap.Types> HEIGHTMAPS = EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG);

    private static final BlockState AIR = null;
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState CYAN_GLASS = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
    private static final BlockState BLUE_GLASS = Blocks.BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    private static final List<BlockState> ACCENTS = List.of(Blocks.ORANGE_CONCRETE.defaultBlockState(),
            Blocks.CYAN_CONCRETE.defaultBlockState(), Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState(),
            Blocks.YELLOW_CONCRETE.defaultBlockState(), Blocks.LIME_CONCRETE.defaultBlockState());

    public FutureCityGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ---- the plan ----

    static long hash(long a, long b, long c) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    static int bits(long seed, int shift, int range) {
        return (int) Math.floorMod(seed >>> shift, (long) range);
    }

    /** What a lot holds. */
    enum Kind { ROUND, STEPPED, PARK, DOME }

    /** A lot: its kind, its numbers, where it is. */
    record Lot(Kind kind, long seed, int x0, int z0) {
        int radius() {
            return 7 + bits(seed, 8, 5);
        }

        int height() {
            return 36 + bits(seed, 13, 84);
        }

        BlockState accent() {
            return ACCENTS.get(bits(seed, 24, ACCENTS.size()));
        }
    }

    /** The lot a place is on, or null on the streets (and in the Baxter Building's block). */
    @Nullable
    static Lot lot(int x, int z) {
        int bx = Math.floorDiv(x, BLOCK);
        int bz = Math.floorDiv(z, BLOCK);
        if (bx == 0 && bz == 0) {
            return null;
        }
        int ix = Math.floorMod(x, BLOCK) - STREET;
        int iz = Math.floorMod(z, BLOCK) - STREET;
        if (ix < 0 || iz < 0) {
            return null;
        }
        int lotX = ix < LOT ? 0 : 1;
        int lotZ = iz < LOT ? 0 : 1;
        long seed = hash(bx * 2L + lotX, bz * 2L + lotZ, 828);
        int roll = bits(seed, 3, 10);
        Kind kind = roll < 4 ? Kind.ROUND : roll < 7 ? Kind.STEPPED : roll < 9 ? Kind.PARK : Kind.DOME;
        return new Lot(kind, seed, bx * BLOCK + STREET + lotX * LOT, bz * BLOCK + STREET + lotZ * LOT);
    }

    /** The highest a column of the city can reach (for the heights the game asks for). */
    static int bound(int x, int z) {
        if (Baxter.inBlock(x, z)) {
            return GROUND + Baxter.HEIGHT + 32;
        }
        Lot lot = lot(x, z);
        if (lot == null) {
            return GROUND + 6;
        }
        return switch (lot.kind()) {
            case ROUND -> GROUND + lot.height() + 12;
            case STEPPED -> GROUND + lot.height() + 46;
            case PARK -> GROUND + 9;
            case DOME -> GROUND + 15;
        };
    }

    /** The block at a place (null: air). */
    @Nullable
    public static BlockState block(int x, int y, int z) {
        if (y < GROUND - 4) {
            return Blocks.STONE.defaultBlockState();
        }
        if (y < GROUND) {
            return Baxter.inBlock(x, z) ? baxterUnder(x, y, z) : Blocks.DIRT.defaultBlockState();
        }
        if (Baxter.inBlock(x, z) && Math.floorMod(x, BLOCK) >= STREET && Math.floorMod(z, BLOCK) >= STREET) {
            return baxter(x, y, z);
        }
        Lot lot = lot(x, z);
        if (lot == null) {
            return street(x, y, z);
        }
        int px = x - lot.x0();
        int pz = z - lot.z0();
        if (px == 0 || pz == 0 || px == LOT - 1 || pz == LOT - 1) {
            // a white walk round the lot
            return y == GROUND ? QUARTZ : AIR;
        }
        return switch (lot.kind()) {
            case ROUND -> round(lot, px, y, pz);
            case STEPPED -> stepped(lot, px, y, pz);
            case PARK -> park(lot, px, y, pz);
            case DOME -> dome(lot, px, y, pz);
        };
    }

    // ---- the streets ----

    @Nullable
    private static BlockState street(int x, int y, int z) {
        int lx = Math.floorMod(x, BLOCK);
        int lz = Math.floorMod(z, BLOCK);
        boolean inX = lx < STREET;
        boolean inZ = lz < STREET;
        int across = inX ? lx : lz;
        int along = inX ? z : x;
        boolean pavement = inX && inZ ? false : across <= 1 || across >= STREET - 2;
        if (y == GROUND) {
            if (pavement) {
                return QUARTZ;
            }
            boolean line = !(inX && inZ) && (across == 4 || across == 5) && Math.floorMod(along, 8) < 4 && across == 4;
            return line ? WHITE : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        }
        // lamps on the pavements, every 16 blocks
        if (pavement && !(inX && inZ) && (across == 0 || across == STREET - 1) && Math.floorMod(along, 16) == 8) {
            int h = y - GROUND;
            if (h <= 4) {
                return Blocks.QUARTZ_PILLAR.defaultBlockState();
            }
            if (h == 5) {
                return LIGHT;
            }
        }
        return AIR;
    }

    // ---- a round tower crowned with a saucer ----

    @Nullable
    private static BlockState round(Lot lot, int px, int y, int pz) {
        double dx = px + 0.5 - LOT / 2.0;
        double dz = pz + 0.5 - LOT / 2.0;
        double d = Math.sqrt(dx * dx + dz * dz);
        int r = lot.radius();
        int top = GROUND + lot.height();
        int h = y - GROUND;
        if (y == GROUND) {
            return d < r + 2 ? WHITE : Blocks.GRASS_BLOCK.defaultBlockState();
        }
        if (y < top - 1) {
            if (d >= r) {
                return AIR;
            }
            if (d >= r - 1) {
                // the door on the south side
                if (h <= 3 && dz < 0 && Math.abs(dx) < 1.6) {
                    return AIR;
                }
                double angle = Math.atan2(dz, dx);
                boolean rib = Math.floorMod((int) Math.floor(angle / (Math.PI * 2) * (r * 2)), 3) == 0;
                if (h % 4 == 0) {
                    return h % 16 == 0 ? lot.accent() : WHITE;
                }
                return rib ? WHITE : GLASS;
            }
            if (h % 4 == 0) {
                return d < 1.5 && h % 8 == 0 ? LIGHT : Blocks.WHITE_CONCRETE.defaultBlockState();
            }
            return AIR;
        }
        int up = y - (top - 1);
        // the saucer: two layers, wider than the tower, with a ring of light
        if (up <= 1) {
            if (d >= r + 4) {
                return AIR;
            }
            if (up == 0) {
                return d >= r + 3 ? GLASS : QUARTZ;
            }
            return d >= r + 3 ? AIR : d >= r + 2 ? LIGHT : WHITE;
        }
        // a glass cupola and its mast
        if (up <= 4 && d < 3.5 - (up - 2) * 0.8) {
            return d < 0.8 ? Blocks.QUARTZ_PILLAR.defaultBlockState() : GLASS;
        }
        if (up <= 10 && d < 0.8) {
            return up == 10 ? Blocks.END_ROD.defaultBlockState() : Blocks.QUARTZ_PILLAR.defaultBlockState();
        }
        return AIR;
    }

    // ---- a stepped tower ----

    @Nullable
    private static BlockState stepped(Lot lot, int px, int y, int pz) {
        double dx = px + 0.5 - LOT / 2.0;
        double dz = pz + 0.5 - LOT / 2.0;
        int h = y - GROUND;
        int t1 = lot.height();
        int t2 = t1 + 14 + bits(lot.seed(), 30, 14);
        int t3 = t2 + 8 + bits(lot.seed(), 40, 8);
        double half = h <= t1 ? 10.5 : h <= t2 ? 7.5 : h <= t3 ? 4.5 : 0;
        if (y == GROUND) {
            return Baxter.roundedBox(dx, dz, 11.5, 11.5, 3) < 0 ? WHITE : Blocks.GRASS_BLOCK.defaultBlockState();
        }
        if (half == 0) {
            // the antenna
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 0.8 && h <= t3 + 8) {
                return h == t3 + 8 ? Blocks.REDSTONE_LAMP.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState();
            }
            return AIR;
        }
        double s = Baxter.roundedBox(dx, dz, half, half, 3);
        if (s >= 0) {
            return AIR;
        }
        boolean roof = h == t1 || h == t2 || h == t3;
        if (roof) {
            return s >= -1 ? lot.accent() : QUARTZ;
        }
        if (s >= -1) {
            if (h <= 3 && dz < 0 && Math.abs(dx) < 1.6) {
                return AIR;
            }
            if (h % 4 == 0) {
                return QUARTZ;
            }
            return Math.floorMod(px + pz, 3) == 0 ? Blocks.QUARTZ_PILLAR.defaultBlockState() : CYAN_GLASS;
        }
        if (h % 4 == 0) {
            return Math.floorMod(px, 6) == 3 && Math.floorMod(pz, 6) == 3 ? LIGHT : WHITE;
        }
        return AIR;
    }

    // ---- a park ----

    @Nullable
    private static BlockState park(Lot lot, int px, int y, int pz) {
        double dx = px + 0.5 - LOT / 2.0;
        double dz = pz + 0.5 - LOT / 2.0;
        double d = Math.sqrt(dx * dx + dz * dz);
        int h = y - GROUND;
        boolean path = Math.abs(dx) < 1.2 || Math.abs(dz) < 1.2;
        if (y == GROUND) {
            if (d < 3.5) {
                return d >= 2.5 ? QUARTZ : Blocks.WATER.defaultBlockState();
            }
            return path || Math.abs(d - 5) < 0.8 ? WHITE : Blocks.GRASS_BLOCK.defaultBlockState();
        }
        // the fountain
        if (d < 3.5) {
            if (h == 1 && d >= 2.5) {
                return Blocks.QUARTZ_SLAB.defaultBlockState();
            }
            if (d < 0.8 && h <= 3) {
                return h == 3 ? LIGHT : Blocks.QUARTZ_PILLAR.defaultBlockState();
            }
            return AIR;
        }
        // four round trees
        for (int[] t : new int[][] {{6, 6}, {20, 6}, {6, 20}, {20, 20}}) {
            double tx = px - t[0];
            double tz = pz - t[1];
            double td = Math.sqrt(tx * tx + tz * tz);
            if (td < 0.5 && h <= 4) {
                return Blocks.BIRCH_LOG.defaultBlockState();
            }
            double ty = h - 6;
            if (tx * tx + tz * tz + ty * ty <= 7.5 && h >= 4) {
                return Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            }
        }
        // benches by the fountain
        if (h == 1 && Math.abs(d - 5) < 0.8 && !path && Math.floorMod(px + pz, 4) == 0) {
            return Blocks.QUARTZ_STAIRS.defaultBlockState();
        }
        return AIR;
    }

    // ---- a glass dome ----

    @Nullable
    private static BlockState dome(Lot lot, int px, int y, int pz) {
        double dx = px + 0.5 - LOT / 2.0;
        double dz = pz + 0.5 - LOT / 2.0;
        double d = Math.sqrt(dx * dx + dz * dz);
        int h = y - GROUND;
        if (y == GROUND) {
            return d < 11 ? QUARTZ : Blocks.GRASS_BLOCK.defaultBlockState();
        }
        if (h <= 3) {
            if (d >= 10 && d < 11) {
                if (dz < 0 && Math.abs(dx) < 1.6 || dz > 0 && Math.abs(dx) < 1.6) {
                    return h == 3 ? WHITE : AIR;
                }
                return h == 3 ? lot.accent() : h == 1 ? WHITE : GLASS;
            }
            if (h == 1 && Math.abs(d - 5) < 0.6) {
                return Math.floorMod(px * 3 + pz, 5) == 0 ? LIGHT : QUARTZ; // the shops' counters
            }
            return AIR;
        }
        double up = h - 3;
        double s = Math.sqrt(dx * dx + dz * dz + up * up);
        if (s < 11 && s >= 10) {
            double angle = Math.atan2(dz, dx);
            boolean rib = Math.floorMod((int) Math.floor(angle / (Math.PI * 2) * 16), 4) == 0 || h % 4 == 0;
            return rib ? WHITE : GLASS;
        }
        if (s < 1 && up >= 10) {
            return LIGHT;
        }
        return AIR;
    }

    // ---- the Baxter Building ----

    @Nullable
    private static BlockState baxterUnder(int x, int y, int z) {
        // the lobby's sunken couch is let into the ground
        if (y == GROUND - 1 && sunkenPit(x, z)) {
            return WHITE;
        }
        return y == GROUND - 1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
    }

    /** The sunken couch's pit, in the lobby before the elevator. */
    static boolean sunkenPit(int x, int z) {
        double dx = x + 0.5 - 37.5;
        double dz = z + 0.5 - 41.0;
        return dx * dx + dz * dz < 4.6 * 4.6;
    }

    @Nullable
    private static BlockState baxter(int x, int y, int z) {
        int h = y - GROUND;
        double d = Baxter.tower(x + 0.5, z + 0.5);
        // the plaza, the fountain and the rocket's pad
        if (d >= 0) {
            return plaza(x, y, z, h);
        }
        boolean wall = d >= -1;
        if (h > Baxter.HEIGHT) {
            return crown(x, z, h, d);
        }
        if (wall) {
            return facade(x, z, h);
        }
        // inside
        if (h == 0) {
            if (sunkenPit(x, z)) {
                double dx = x + 0.5 - 37.5;
                double dz = z + 0.5 - 41.0;
                double r = Math.sqrt(dx * dx + dz * dz);
                return r >= 3.4 ? Blocks.CYAN_WOOL.defaultBlockState() : AIR; // the couch round the pit
            }
            return Math.floorMod(x + z, 2) == 0 ? QUARTZ : WHITE;
        }
        if (h == Baxter.HEIGHT) {
            return WHITE;
        }
        if (h >= Baxter.LOBBY && (h - Baxter.LOBBY) % Baxter.STOREY == 0) {
            return Math.floorMod(x, 5) == 2 && Math.floorMod(z, 5) == 2 ? LIGHT : WHITE;
        }
        if (h == Baxter.LOBBY - 1 && Math.floorMod(x, 4) == 1 && Math.floorMod(z, 4) == 1) {
            return LIGHT; // the lobby's lights, under its high ceiling
        }
        return AIR;
    }

    @Nullable
    private static BlockState plaza(int x, int y, int z, int h) {
        double fx = x + 0.5 - (Baxter.FOUNTAIN_X + 0.5);
        double fz = z + 0.5 - (Baxter.FOUNTAIN_Z + 0.5);
        double fd = Math.sqrt(fx * fx + fz * fz);
        double px = x + 0.5 - (Baxter.PAD_X + 0.5);
        double pz = z + 0.5 - (Baxter.PAD_Z + 0.5);
        double pd = Math.sqrt(px * px + pz * pz);
        if (h == 0) {
            if (fd < 5.5) {
                return fd >= 4.5 ? QUARTZ : Blocks.WATER.defaultBlockState();
            }
            if (pd < Baxter.PAD_R + 1) {
                return pd >= Baxter.PAD_R ? Blocks.ORANGE_CONCRETE.defaultBlockState()
                        : Math.floorMod(x + z, 2) == 0 ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            }
            // the plaza's pattern: white with blue rings round the fountain
            return Math.abs(fd - 9) < 0.6 || Math.abs(fd - 14) < 0.6 ? Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState() : WHITE;
        }
        if (fd < 5.5) {
            if (h == 1 && fd >= 4.5) {
                return Blocks.QUARTZ_SLAB.defaultBlockState();
            }
            if (fd < 1.2 && h <= 4) {
                return h == 4 ? LIGHT : Blocks.QUARTZ_PILLAR.defaultBlockState();
            }
            if (fd < 2.4 && h == 2) {
                return Blocks.QUARTZ_SLAB.defaultBlockState();
            }
            return AIR;
        }
        // the gantry beside the pad: a white tower with orange bands, its arm reaching to the rocket at the top
        int gx = Baxter.PAD_X - 6;
        if (x >= gx && x <= gx + 1 && z >= Baxter.PAD_Z - 1 && z <= Baxter.PAD_Z + 1 && h <= 22) {
            return h % 4 == 0 ? Blocks.ORANGE_CONCRETE.defaultBlockState() : WHITE;
        }
        if ((h == 8 || h == 18) && z == Baxter.PAD_Z && x > gx + 1 && x <= gx + 3) {
            return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return AIR;
    }

    /** The tower's face: white ribs, dark blue glass, the floors' white bands, the lobby's tall windows, the doors and the 4. */
    @Nullable
    private static BlockState facade(int x, int z, int h) {
        if (z == Baxter.FRONT_Z) {
            // the doors
            if (h >= 1 && h <= 4 && x >= 35 && x <= 39) {
                return AIR;
            }
            BlockState emblem = emblem(x, h);
            if (emblem != null) {
                return emblem;
            }
        }
        if (h < Baxter.LOBBY) {
            if (h == 0 || h == Baxter.LOBBY - 1) {
                return WHITE;
            }
            return Math.floorMod(x + z, 4) == 0 ? WHITE : GLASS;
        }
        if ((h - Baxter.LOBBY) % Baxter.STOREY == 0) {
            return WHITE;
        }
        return Math.floorMod(x + z, 3) == 0 ? Blocks.QUARTZ_PILLAR.defaultBlockState() : BLUE_GLASS;
    }

    /** The 4 on the front: a white ring, blue inside, a white 4. */
    @Nullable
    static BlockState emblem(int x, int h) {
        double ex = x + 0.5 - Baxter.CX;
        double ey = h + 0.5 - Baxter.EMBLEM_Y;
        double r = Math.sqrt(ex * ex + ey * ey);
        if (r >= Baxter.EMBLEM_R + 0.5) {
            return null;
        }
        if (r >= Baxter.EMBLEM_R - 0.6) {
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        // the 4, 5 wide and 7 high, centred
        int gx = x - 35;
        int gy = Baxter.EMBLEM_Y + 3 - h;
        if (gx >= 0 && gx < 5 && gy >= 0 && gy < 7 && FOUR[gy].charAt(gx) == '#') {
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        return Blocks.BLUE_CONCRETE.defaultBlockState();
    }

    private static final String[] FOUR = {
            "..##.",
            ".#.#.",
            "#..#.",
            "#####",
            "...#.",
            "...#.",
            "...#."};

    /** Above the roof: the parapet, two horns at the front corners, the mast. */
    @Nullable
    private static BlockState crown(int x, int z, int h, double d) {
        int up = h - Baxter.HEIGHT;
        if (d >= -1 && up <= 2) {
            return up == 2 ? QUARTZ : WHITE;
        }
        for (double hx : new double[] {Baxter.CX - 8.5, Baxter.CX + 8.5}) {
            double ox = x + 0.5 - hx;
            double oz = z + 0.5 - (Baxter.FRONT_Z + 2.5);
            double r = 1.9 * (1.0 - up / 26.0);
            if (ox * ox + oz * oz <= r * r) {
                return WHITE;
            }
            if (Math.abs(ox) < 0.6 && Math.abs(oz) < 0.6 && up >= 22 && up <= 27) {
                return up == 27 ? Blocks.END_ROD.defaultBlockState() : Blocks.QUARTZ_PILLAR.defaultBlockState();
            }
        }
        // the elevator's room on the roof
        if (x >= Baxter.ELEVATOR_X - 2 && x <= Baxter.ELEVATOR_X + 2 && z >= Baxter.ELEVATOR_Z - 1 && z <= Baxter.PANEL_Z && up <= 4) {
            boolean edge = x == Baxter.ELEVATOR_X - 2 || x == Baxter.ELEVATOR_X + 2 || z == Baxter.PANEL_Z || up == 4;
            if (!edge) {
                return AIR;
            }
            if (z == Baxter.ELEVATOR_Z - 1 && up <= 3) {
                return AIR;
            }
            return up == 4 ? QUARTZ : WHITE;
        }
        return AIR;
    }

    // ---- the furniture (through a canvas, clipped to the chunk) ----

    static void furnish(CityCanvas c) {
        // the elevator on each of its floors: white pillars, a lit lintel, the panel
        for (int f = 0; f < Baxter.FLOORS.length; f++) {
            int y = Baxter.standY(f);
            for (int dy = 0; dy < 4; dy++) {
                c.set(Baxter.ELEVATOR_X - 2, y + dy, Baxter.PANEL_Z, Blocks.QUARTZ_PILLAR.defaultBlockState());
                c.set(Baxter.ELEVATOR_X + 3, y + dy, Baxter.PANEL_Z, Blocks.QUARTZ_PILLAR.defaultBlockState());
            }
            for (int dx = -1; dx <= 1; dx++) {
                c.set(Baxter.ELEVATOR_X + dx, y + 3, Baxter.PANEL_Z, LIGHT);
                for (int dy = 0; dy < 3; dy++) {
                    c.set(Baxter.ELEVATOR_X + dx, y + dy, Baxter.PANEL_Z, Blocks.IRON_BLOCK.defaultBlockState());
                }
            }
            BlockPos panel = Baxter.panel(f);
            c.set(panel.getX(), panel.getY(), panel.getZ(), com.kolodkingal.enhanced.registry.ModBlocks.BAXTER_ELEVATOR.get()
                    .defaultBlockState());
        }
        lobby(c);
        home(c);
        lab(c);
    }

    private static void lobby(CityCanvas c) {
        int y = GROUND + 1;
        // the coffee table in the pit
        c.set(37, GROUND, 40, Blocks.WHITE_CONCRETE.defaultBlockState());
        c.set(37, GROUND, 41, Blocks.WHITE_CONCRETE.defaultBlockState());
        c.set(37, y, 40, Blocks.WHITE_CARPET.defaultBlockState());
        c.set(37, y, 41, Blocks.POTTED_AZALEA.defaultBlockState());
        // the reception's desk, and the 4 behind it
        for (int x = 31; x <= 34; x++) {
            c.set(x, y, 46, QUARTZ);
        }
        c.set(31, y + 1, 46, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
        for (int x = 41; x <= 44; x++) {
            c.set(x, y, 46, QUARTZ);
        }
        // plants by the glass
        for (int[] p : new int[][] {{27, 37}, {47, 37}, {27, 49}, {47, 49}}) {
            c.set(p[0], y, p[1], Blocks.POTTED_FERN.defaultBlockState());
        }
    }

    private static void home(CityCanvas c) {
        int y = Baxter.standY(Baxter.HOME);
        BlockState orange = Blocks.ORANGE_WOOL.defaultBlockState();
        BlockState teal = Blocks.CYAN_WOOL.defaultBlockState();
        // the living room: an L of couches round a low table, and the Thing's big chair
        for (int x = 28; x <= 33; x++) {
            c.set(x, y, 38, teal);
        }
        for (int z = 39; z <= 42; z++) {
            c.set(28, y, z, teal);
        }
        c.set(31, y, 40, Blocks.QUARTZ_SLAB.defaultBlockState());
        c.set(32, y, 40, Blocks.QUARTZ_SLAB.defaultBlockState());
        c.set(29, y, 44, orange);
        c.set(30, y, 44, orange);
        c.set(29, y + 1, 45, orange);
        c.set(30, y + 1, 45, orange);
        c.set(29, y, 45, orange);
        c.set(30, y, 45, orange);
        // the dining table and its chairs
        for (int x = 39; x <= 42; x++) {
            for (int z = 39; z <= 40; z++) {
                c.set(x, y, z, Blocks.WHITE_CONCRETE.defaultBlockState());
            }
            c.set(x, y, 38, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            c.set(x, y, 41, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        }
        c.set(40, y + 1, 39, Blocks.CAKE.defaultBlockState());
        // the kitchen on the east wall
        for (int z = 40; z <= 47; z++) {
            c.set(47, y, z, z == 43 ? Blocks.SMOKER.defaultBlockState() : z == 45 ? Blocks.CAULDRON.defaultBlockState() : QUARTZ);
        }
        // books and a record player
        for (int x = 27; x <= 33; x++) {
            c.set(x, y, 50, Blocks.BOOKSHELF.defaultBlockState());
            c.set(x, y + 1, 50, Blocks.BOOKSHELF.defaultBlockState());
        }
        c.set(44, y, 49, Blocks.JUKEBOX.defaultBlockState());
        for (int[] p : new int[][] {{27, 37}, {47, 37}, {35, 48}}) {
            c.set(p[0], y, p[1], Blocks.POTTED_OAK_SAPLING.defaultBlockState());
        }
    }

    private static void lab(CityCanvas c) {
        int y = Baxter.standY(Baxter.LAB);
        // benches with the experiments
        for (int z = 37; z <= 47; z++) {
            c.set(27, y, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
            if (z % 3 == 0) {
                c.set(27, y + 1, z, Blocks.BREWING_STAND.defaultBlockState());
            } else if (z % 3 == 1) {
                c.set(27, y + 1, z, Blocks.LIGHT_BLUE_CANDLE.defaultBlockState());
            }
        }
        for (int x = 29; x <= 34; x++) {
            c.set(x, y, 38, Blocks.POLISHED_ANDESITE.defaultBlockState());
        }
        c.set(30, y + 1, 38, Blocks.LECTERN.defaultBlockState());
        c.set(33, y + 1, 38, Blocks.AMETHYST_CLUSTER.defaultBlockState());
        // the computers along the back wall
        for (int x = 27; x <= 34; x++) {
            for (int dy = 0; dy < 3; dy++) {
                BlockState s = (x + dy) % 3 == 0 ? Blocks.OBSERVER.defaultBlockState()
                        : (x + dy) % 3 == 1 ? Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA.defaultBlockState() : LIGHT;
                c.set(x, y + dy, 50, s);
            }
        }
        // the machine: a ring of iron with the multiverse's blue in it, as the bridge he will tell you how to build
        int mx = 44;
        int my = y + 3;
        int mz = 44;
        for (int dy = -3; dy <= 3; dy++) {
            for (int dz = -3; dz <= 3; dz++) {
                double r = Math.sqrt(dy * dy + dz * dz);
                if (Math.abs(r - 3) < 0.5) {
                    c.set(mx, my + dy, mz + dz, Blocks.IRON_BLOCK.defaultBlockState());
                } else if (r < 2.5) {
                    c.set(mx, my + dy, mz + dz, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
                }
            }
        }
        c.set(mx + 1, y, mz - 2, Blocks.LIGHTNING_ROD.defaultBlockState());
        c.set(mx + 1, y, mz + 2, Blocks.LIGHTNING_ROD.defaultBlockState());
        c.set(mx + 2, y, mz, Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    // ---- making the chunk ----

    public void fill(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        if (latveria(z0)) {
            // (3.29.3) south of the city's end: Latveria's lands (its snowy plain, mountains, forest and the town itself)
            com.kolodkingal.enhanced.latveria.world.LatveriaGenerator.fill(chunk, com.kolodkingal.enhanced.latveria.Latveria.DZ);
            return;
        }
        int minY = chunk.getMinBuildHeight();
        int maxY = chunk.getMaxBuildHeight() - 1;
        for (int i = 0; i < 16; i++) {
            for (int k = 0; k < 16; k++) {
                int x = x0 + i;
                int z = z0 + k;
                int to = Math.min(maxY, bound(x, z));
                for (int y = minY; y <= to; y++) {
                    BlockState state = block(x, y, z);
                    if (state != null) {
                        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                        section.setBlockState(i, y & 15, k, state);
                    }
                }
            }
        }
        if (x0 < BLOCK && z0 < BLOCK && x0 >= 0 && z0 >= 0) {
            furnish(new CityCanvas(chunk));
        }
        Heightmap.primeHeightmaps(chunk, HEIGHTMAPS);
    }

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
        return GROUND - 1;
    }

    @Override
    public int getMinY() {
        return -64;
    }

    /** (3.29.3) Whether a world z is in Latveria's lands, south of where the city ends. */
    static boolean latveria(int z) {
        return z >= com.kolodkingal.enhanced.latveria.Latveria.EDGE;
    }

    /** The top block of a column (its first air above). */
    static int top(int x, int z) {
        if (latveria(z)) {
            return com.kolodkingal.enhanced.latveria.world.LatveriaGenerator.top(x, com.kolodkingal.enhanced.latveria.Latveria.planZ(z));
        }
        for (int y = bound(x, z); y >= GROUND; y--) {
            if (block(x, y, z) != null) {
                return y;
            }
        }
        return GROUND;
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
        if (latveria(z)) {
            for (int y = minY; y <= Math.min(top(x, z), height.getMaxBuildHeight() - 1); y++) {
                column[y - minY] = Blocks.STONE.defaultBlockState();
            }
            return new NoiseColumn(minY, column);
        }
        for (int y = minY; y <= Math.min(bound(x, z), height.getMaxBuildHeight() - 1); y++) {
            BlockState state = block(x, y, z);
            if (state != null) {
                column[y - minY] = state;
            }
        }
        return new NoiseColumn(minY, column);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        if (latveria(pos.getZ())) {
            info.add("Earth-828: Latveria's lands");
            return;
        }
        Lot lot = lot(pos.getX(), pos.getZ());
        info.add("Earth-828: " + (Baxter.inBlock(pos.getX(), pos.getZ()) ? "the Baxter Building" : lot == null ? "street" : lot.kind()));
    }
}
