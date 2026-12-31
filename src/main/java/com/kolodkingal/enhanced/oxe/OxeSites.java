package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.event.LevelEvent;
import com.kolodkingal.enhanced.platform.event.ServerStoppedEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Which chunk O.X.E.'s one laboratory of a world of one's own stands in (3.45). It is chosen once, as the Overworld loads,
 * and saved ({@code data/enhanced_oxe_lab.dat}): on level dry land, all of it within {@link #MAX} blocks of the spawn, where
 * no chunk has been made yet and no village stands. A world from before 3.45 gets it too, in land nobody has been to; only
 * if all the land that near is explored does it lie farther out. A dedicated server chooses nothing: its laboratories are
 * spread ({@link OxePlacement}).
 */
@Subscriber
public final class OxeSites {
    /** How far from the spawn the middle of the building may be: near enough that all of it is within 640 blocks. */
    static final int MAX = 600;
    /** Not on the spawn's doorstep. */
    static final int MIN = 240;
    /** How far a new world's spawn may be set from where it is looked for. */
    private static final int DRIFT = 112;
    /** The highest and the lowest corner of a good site differ by no more than this. */
    static final int LEVEL_GROUND = 4;
    /** Farther rings, in turn, for a world whose land near the spawn is all explored. */
    private static final int[][] RINGS = {{MIN, MAX, 3}, {MAX, 1200, 4}, {1200, 2400, 6}, {2400, 4800, 12}};

    private static final String NAME = "enhanced_oxe_lab";

    private static volatile boolean spread;
    private static volatile @Nullable ChunkPos chosen;
    private static volatile @Nullable ChunkGenerator overworld;

    /** Whether the laboratories are spread over the world (a dedicated server) and not one near the spawn. */
    public static boolean spread() {
        return spread;
    }

    /** The chunk of a world's one laboratory (null on a dedicated server, or before the Overworld has loaded). */
    public static @Nullable ChunkPos chosen() {
        return chosen;
    }

    /** Whether {@code generator} is the Overworld's: the other universes have the same biomes, but no O.X.E. */
    static boolean overworld(ChunkGenerator generator) {
        return generator == overworld;
    }

    @Subscribe
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            overworld = level.getChunkSource().getGenerator();
            if (level.getServer().isDedicatedServer()) {
                spread = true;
                return;
            }
            Site site = level.getDataStorage().computeIfAbsent(Site.factory(), NAME);
            if (!site.known) {
                site.known = true;
                site.chunk = choose(level);
                site.setDirty();
            }
            chosen = site.chunk;
        }
    }

    @Subscribe
    public static void onServerStopped(ServerStoppedEvent event) {
        spread = false;
        chosen = null;
        overworld = null;
    }

    /** The best chunk for the laboratory of this world, or null if all of it within reach is explored. */
    static @Nullable ChunkPos choose(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        // A new world loads its Overworld before it sets its spawn: that will be within 5 chunks of where the climate begins.
        boolean fresh = !level.getServer().getWorldData().overworldData().isInitialized();
        if (fresh) {
            //#if >=26.3
            //$$ spawn = level.getChunkSource().getGenerator().getOrigin(level.getChunkSource().randomState()).getWorldPosition();
            //#else
            spawn = level.getChunkSource().randomState().sampler().findSpawnPosition();
            //#endif
        }
        Predicate<ChunkPos> made = new Made(level);
        for (int[] ring : RINGS) {
            ChunkPos best = choose(level, spawn, ring[0], fresh ? ring[1] - DRIFT : ring[1], ring[2], made);
            if (best != null) {
                return best;
            }
        }
        Enhanced.LOGGER.info("No unexplored land for O.X.E.'s laboratory near the spawn");
        return null;
    }

    private static @Nullable ChunkPos choose(ServerLevel level, BlockPos spawn, int min, int max, int step, Predicate<ChunkPos> made) {
        List<ChunkPos> sites = new ArrayList<>();
        int reach = max / 16;
        int sx = spawn.getX() >> 4;
        int sz = spawn.getZ() >> 4;
        for (int dx = -reach; dx <= reach; dx += step) {
            for (int dz = -reach; dz <= reach; dz += step) {
                ChunkPos at = new ChunkPos(sx + dx, sz + dz);
                double away = Math.sqrt(spawn.distToCenterSqr(at.getMiddleBlockX(), spawn.getY(), at.getMiddleBlockZ()));
                if (away >= min && away <= max) {
                    sites.add(at);
                }
            }
        }
        RandomSource random = RandomSource.create(level.getSeed() ^ 0x0E0E0E0EL);
        for (int i = sites.size() - 1; i > 0; i--) {
            Collections.swap(sites, i, random.nextInt(i + 1));
        }
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState state = level.getChunkSource().randomState();
        ChunkPos best = null;
        int least = Integer.MAX_VALUE;
        for (ChunkPos at : sites) {
            if (touched(at, made)) {
                continue;
            }
            int[] ground = ground((x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state), at);
            int fault = Math.max(0, ground[ground.length - 1] - ground[0] - LEVEL_GROUND);
            if (ground[0] <= generator.getSeaLevel()) {
                fault += 40; // (in the water, or on its edge)
            }
            if (ground[ground.length - 1] > 150) {
                fault += 30; // (on a mountain)
            }
            if (fault < least && crowded(level, at)) {
                fault += 20;
            }
            if (fault < least) {
                least = fault;
                best = at;
            }
            if (fault == 0) {
                break;
            }
        }
        return best;
    }

    /** The height of the ground at a column (the first free block over it). */
    interface Ground {
        int at(int x, int z);
    }

    /** The heights of the building's corners, edges and middle, in order, for a laboratory in {@code chunk}. */
    static int[] ground(Ground ground, ChunkPos chunk) {
        int[] heights = new int[9];
        int n = 0;
        for (int x : new int[] {OxeLabPiece.MIN_X, 0, OxeLabPiece.MAX_X}) {
            for (int z : new int[] {OxeLabPiece.MIN_Z, 0, OxeLabPiece.MAX_Z}) {
                heights[n++] = ground.at(chunk.getMiddleBlockX() + x, chunk.getMiddleBlockZ() + z);
            }
        }
        Arrays.sort(heights);
        return heights;
    }

    /** Whether any chunk the building would stand in, or one beside them, has been made already. */
    private static boolean touched(ChunkPos at, Predicate<ChunkPos> made) {
        int x0 = (at.getMiddleBlockX() + OxeLabPiece.MIN_X >> 4) - 1;
        int x1 = (at.getMiddleBlockX() + OxeLabPiece.MAX_X >> 4) + 1;
        int z0 = (at.getMiddleBlockZ() + OxeLabPiece.MIN_Z >> 4) - 1;
        int z1 = (at.getMiddleBlockZ() + OxeLabPiece.MAX_Z >> 4) + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (made.test(new ChunkPos(x, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether a village, an outpost or a building of this mod may stand on the same ground. */
    private static boolean crowded(ServerLevel level, ChunkPos at) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        for (Holder<StructureSet> set : state.possibleStructureSets()) {
            String id = set.unwrapKey().map(key -> key.location().toString()).orElse("");
            boolean building = id.startsWith("minecraft:villages") || id.equals("minecraft:pillager_outposts")
                    || id.equals("minecraft:woodland_mansions") || id.startsWith(Enhanced.MODID + ":") && !id.endsWith(":oxe_labs");
            if (building && state.hasStructureChunkInRange(set, x(at), z(at), 6)) {
                return true;
            }
        }
        return false;
    }

    /** The chunks that are in the Overworld's region files: a file begins with a table of where each of its chunks lies. */
    private static final class Made implements Predicate<ChunkPos> {
        private final Path folder;
        private final Map<Long, int[]> tables = new HashMap<>();

        Made(ServerLevel level) {
            this.folder = DimensionType.getStorageFolder(Level.OVERWORLD, level.getServer().getWorldPath(LevelResource.ROOT))
                    .resolve("region");
        }

        @Override
        public boolean test(ChunkPos at) {
            int x = x(at);
            int z = z(at);
            int[] table = tables.computeIfAbsent(ChunkPos.asLong(x >> 5, z >> 5), key -> read(x >> 5, z >> 5));
            return table[(x & 31) + (z & 31) * 32] != 0;
        }

        private int[] read(int x, int z) {
            int[] table = new int[1024];
            Path file = folder.resolve("r." + x + "." + z + ".mca");
            if (Files.isRegularFile(file)) {
                try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
                    byte[] head = new byte[4096];
                    if (in.length() >= head.length) {
                        in.readFully(head);
                        java.nio.ByteBuffer.wrap(head).asIntBuffer().get(table);
                    }
                } catch (IOException e) {
                    Enhanced.LOGGER.warn("The region file {} could not be read: its land counts as explored", file, e);
                    Arrays.fill(table, 1);
                }
            }
            return table;
        }
    }

    /** The chosen chunk, saved with the Overworld. */
    public static final class Site extends SavedData {
        private boolean known;
        private @Nullable ChunkPos chunk;

        public static SavedData.Factory<Site> factory() {
            return new SavedData.Factory<>(Site::new, Site::load, null);
        }

        private static Site load(CompoundTag tag, HolderLookup.Provider registries) {
            Site site = new Site();
            site.known = tag.getBoolean("known");
            site.chunk = tag.contains("x") ? new ChunkPos(tag.getInt("x"), tag.getInt("z")) : null;
            return site;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("known", known);
            if (chunk != null) {
                tag.putInt("x", x(chunk));
                tag.putInt("z", z(chunk));
            }
            return tag;
        }
    }

    /** A chunk's own numbers (26.3 made them methods). */
    private static int x(ChunkPos at) {
        return at.getMinBlockX() >> 4;
    }

    private static int z(ChunkPos at) {
        return at.getMinBlockZ() >> 4;
    }

    private OxeSites() {
    }
}
