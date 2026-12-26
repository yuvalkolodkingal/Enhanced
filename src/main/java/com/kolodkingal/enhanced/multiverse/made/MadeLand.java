package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.UniverseChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What a made universe's rules do to its land as it is made (3.38): the ores and the wild plants of its level of resources
 * ({@link #enrich}), its greener or barer biomes ({@link #biomes}), and the Nether's stone in place of the Overworld's
 * ({@link #netherise}). Everything stays inside the one chunk that is being made.
 */
final class MadeLand {
    private MadeLand() {
    }

    /** The rules of the universe a chunk is in. */
    static UniverseRules rules(ChunkAccess chunk) {
        return rules(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ());
    }

    static UniverseRules rules(int x, int z) {
        return MadeUniverses.rules(MadeUniverses.numberOfCell(Multiverse.cellOf((double) x), Multiverse.cellOf((double) z)), false);
    }

    // ---- the biomes ----

    /** From this level up the deserts are green, and from that level down the forests are gone. */
    private static final int GREEN = 7;
    private static final int BARE = 3;

    /** A biome of the game's world -> what it is in a rich universe, or in a poor one. */
    private static final Map<String, String> GREENER = Map.ofEntries(
            Map.entry("desert", "flower_forest"), Map.entry("badlands", "forest"), Map.entry("eroded_badlands", "sparse_jungle"),
            Map.entry("wooded_badlands", "jungle"), Map.entry("savanna", "sparse_jungle"), Map.entry("savanna_plateau", "jungle"),
            Map.entry("windswept_savanna", "windswept_forest"), Map.entry("windswept_gravelly_hills", "windswept_forest"),
            Map.entry("windswept_hills", "windswept_forest"), Map.entry("snowy_plains", "snowy_taiga"),
            Map.entry("plains", "flower_forest"), Map.entry("stony_peaks", "meadow"));
    private static final Map<String, String> BARER = Map.ofEntries(
            Map.entry("forest", "plains"), Map.entry("flower_forest", "desert"), Map.entry("birch_forest", "savanna"),
            Map.entry("old_growth_birch_forest", "savanna"), Map.entry("dark_forest", "badlands"), Map.entry("jungle", "desert"),
            Map.entry("sparse_jungle", "desert"), Map.entry("bamboo_jungle", "badlands"), Map.entry("swamp", "desert"),
            Map.entry("mangrove_swamp", "desert"), Map.entry("taiga", "windswept_gravelly_hills"),
            Map.entry("old_growth_pine_taiga", "windswept_gravelly_hills"), Map.entry("old_growth_spruce_taiga", "windswept_hills"),
            Map.entry("snowy_taiga", "snowy_plains"), Map.entry("meadow", "windswept_hills"), Map.entry("cherry_grove", "windswept_hills"),
            Map.entry("grove", "snowy_slopes"), Map.entry("sunflower_plains", "desert"), Map.entry("windswept_forest", "windswept_hills"),
            Map.entry("lush_caves", "dripstone_caves"));

    /** What the biomes of a universe of this level turn into, or null when they stay as they are. */
    @Nullable
    static UnaryOperator<Holder<Biome>> biomes(int resources, Set<Holder<Biome>> possible) {
        if (resources > BARE && resources < GREEN) {
            return null;
        }
        Map<String, Holder<Biome>> byName = new HashMap<>();
        possible.forEach(biome -> byName.put(biome.getRegisteredName(), biome));
        Map<Holder<Biome>, Holder<Biome>> turns = new HashMap<>();
        (resources >= GREEN ? GREENER : BARER).forEach((from, to) -> {
            Holder<Biome> old = byName.get("minecraft:" + from);
            Holder<Biome> now = byName.get("minecraft:" + to);
            // (the plains go last: a level short of the most, there are still some to build on)
            if (old != null && now != null && !(from.equals("plains") && resources < UniverseRules.RICHEST)) {
                turns.put(old, now);
            }
        });
        return biome -> turns.getOrDefault(biome, biome);
    }

    // ---- the Nether's style ----

    /** Turns the Overworld's hills into the Nether's: its stone, its ground by biome, lava for water. */
    static void netherise(ChunkAccess chunk) {
        BlockState netherrack = Blocks.NETHERRACK.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        for (LevelChunkSection section : chunk.getSections()) {
            if (section.hasOnlyAir()) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (state.isAir() || state.is(Blocks.BEDROCK) || state.is(Blocks.LAVA) || UniverseChunkGenerator.isOre(state)) {
                            continue;
                        }
                        BlockState to = netherrack;
                        if (state.is(Blocks.WATER)) {
                            to = lava;
                        } else if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)) {
                            to = netherGround(section.getNoiseBiome(x >> 2, y >> 2, z >> 2), state.is(Blocks.GRASS_BLOCK));
                        }
                        section.setBlockState(x, y, z, to, false);
                    }
                }
            }
        }
    }

    private static BlockState netherGround(Holder<Biome> biome, boolean top) {
        Block block = biome.is(Biomes.CRIMSON_FOREST) && top ? Blocks.CRIMSON_NYLIUM
                : biome.is(Biomes.WARPED_FOREST) && top ? Blocks.WARPED_NYLIUM
                : biome.is(Biomes.SOUL_SAND_VALLEY) ? top ? Blocks.SOUL_SAND : Blocks.SOUL_SOIL
                : biome.is(Biomes.BASALT_DELTAS) ? top ? Blocks.BASALT : Blocks.BLACKSTONE
                : Blocks.NETHERRACK;
        return block.defaultBlockState();
    }

    // ---- the End's style ----

    /** The End's gateways lead to places of the End itself: here they are left out, with the bedrock round them. */
    static void closeGateways(ChunkAccess chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(Blocks.END_GATEWAY) || state.is(Blocks.BEDROCK))) {
                continue;
            }
            int bottom = chunk.getMinBuildHeight() + i * 16;
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), bottom, chunk.getPos().getMinBlockZ(),
                    chunk.getPos().getMaxBlockX(), bottom + 15, chunk.getPos().getMaxBlockZ())) {
                BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
                if (state.is(Blocks.END_GATEWAY) || state.is(Blocks.BEDROCK)) {
                    chunk.removeBlockEntity(pos);
                    section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, Blocks.AIR.defaultBlockState(), false);
                }
            }
        }
    }

    // ---- the resources ----

    /** An ore: how often it comes, and between which heights of the Overworld's land. */
    private record Ore(Block stone, Block deepslate, int weight, int from, int to) {
    }

    private static final Ore[] ORES = {
            new Ore(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE, 18, 0, 160),
            new Ore(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, 14, -16, 112),
            new Ore(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, 24, -60, 110),
            new Ore(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, 11, -60, 48),
            new Ore(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, 10, -60, 24),
            new Ore(Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, 7, -60, 56),
            new Ore(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, 8, -60, 20),
            new Ore(Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE, 4, -30, 140)};
    private static final int WEIGHTS = java.util.Arrays.stream(ORES).mapToInt(Ore::weight).sum();

    /** How many more veins a chunk has for every level: over the usual in the usual world, from none in the other styles. */
    private static final int VEINS = 9;
    private static final int VEINS_ELSEWHERE = 5;

    /** The resources of the universe's level in a chunk whose land is done: its ores, and what grows on it. */
    static void enrich(WorldGenLevel level, ChunkAccess chunk, int style, UniverseRules rules) {
        RandomSource random = RandomSource.create(level.getSeed() ^ chunk.getPos().toLong() * 0x9E3779B97F4A7C15L);
        int resources = rules.resources();
        if (resources < UniverseRules.USUAL) {
            thinOres(chunk, random, (UniverseRules.USUAL - resources) * 0.22F);
        }
        int veins = style == UniverseRules.NORMAL ? (resources - UniverseRules.USUAL) * VEINS : resources * VEINS_ELSEWHERE;
        for (int i = 0; i < veins; i++) {
            vein(chunk, random, style, resources);
        }
        for (int i = 0; i < (resources - UniverseRules.USUAL) * 3; i++) {
            plant(level, chunk, random, style);
        }
    }

    /** Takes this share of the land's ores away. */
    private static void thinOres(ChunkAccess chunk, RandomSource random, float share) {
        for (LevelChunkSection section : chunk.getSections()) {
            if (section.hasOnlyAir() || !section.maybeHas(UniverseChunkGenerator::isOre)) {
                continue;
            }
            for (int i = 0; i < 4096; i++) {
                int x = i & 15;
                int z = i >> 4 & 15;
                int y = i >> 8;
                BlockState state = section.getBlockState(x, y, z);
                if (UniverseChunkGenerator.isOre(state) && random.nextFloat() < share) {
                    String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    section.setBlockState(x, y, z, (name.startsWith("deepslate") ? Blocks.DEEPSLATE
                            : name.startsWith("nether") ? Blocks.NETHERRACK : Blocks.STONE).defaultBlockState(), false);
                }
            }
        }
    }

    /** One more vein, somewhere in the chunk's stone. */
    private static void vein(ChunkAccess chunk, RandomSource random, int style, int resources) {
        int pick = random.nextInt(WEIGHTS);
        int kind = 0;
        while (pick >= ORES[kind].weight()) {
            pick -= ORES[kind++].weight();
        }
        Ore ore = ORES[kind];
        int x = random.nextInt(16);
        int z = random.nextInt(16);
        int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        int y;
        if (style == UniverseRules.NORMAL) {
            y = Mth.randomBetweenInclusive(random, ore.from(), ore.to());
        } else {
            // The other styles' land is thin, or its heights mean nothing: anywhere under the ground, down to 60 blocks.
            y = top - 3 - random.nextInt(style == UniverseRules.NETHER ? 110 : 60);
        }
        int size = 4 + random.nextInt(5) + (resources > UniverseRules.USUAL ? (resources - UniverseRules.USUAL) / 2 : 0);
        for (int i = 0; i < size * 2 && size > 0; i++) {
            if (y > chunk.getMinBuildHeight() && y < chunk.getMaxBuildHeight() && x >= 0 && x < 16 && z >= 0 && z < 16) {
                LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                BlockState in = section.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : section.getBlockState(x, y & 15, z);
                Block to = oreIn(in, ore, style, random);
                if (to != null) {
                    section.setBlockState(x, y & 15, z, to.defaultBlockState(), false);
                    size--;
                }
            }
            switch (random.nextInt(6)) {
                case 0 -> x++;
                case 1 -> x--;
                case 2 -> z++;
                case 3 -> z--;
                case 4 -> y++;
                default -> y--;
            }
        }
    }

    /** The ore as it is in that stone, or null where there is no stone to be in. */
    @Nullable
    private static Block oreIn(BlockState in, Ore ore, int style, RandomSource random) {
        if (in.is(Blocks.DEEPSLATE) || in.is(Blocks.TUFF)) {
            return ore.deepslate();
        }
        if (in.is(Blocks.NETHERRACK)) {
            return ore.stone() == Blocks.GOLD_ORE ? Blocks.NETHER_GOLD_ORE
                    : ore.stone() == Blocks.COAL_ORE ? Blocks.NETHER_QUARTZ_ORE
                    : ore.stone() == Blocks.EMERALD_ORE ? Blocks.ANCIENT_DEBRIS : ore.stone();
        }
        return in.is(Blocks.STONE) || in.is(Blocks.END_STONE) || in.is(Blocks.GRANITE) || in.is(Blocks.DIORITE)
                || in.is(Blocks.ANDESITE) ? ore.stone() : null;
    }

    private static final Block[] FLOWERS = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ALLIUM,
            Blocks.AZURE_BLUET, Blocks.FERN};
    /** (Young trees: a rich universe grows them up fast.) */
    private static final Block[] SAPLINGS = {Blocks.OAK_SAPLING, Blocks.BIRCH_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.ACACIA_SAPLING,
            Blocks.CHERRY_SAPLING};

    /** Something to eat or to grow, on the ground of a rich universe. */
    private static void plant(WorldGenLevel level, ChunkAccess chunk, RandomSource random, int style) {
        int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
        int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
        BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        if (!level.getBlockState(at).isAir()) {
            return;
        }
        BlockState ground = level.getBlockState(at.below());
        Block wild = null;
        if (ground.is(Blocks.GRASS_BLOCK)) {
            int what = random.nextInt(10);
            // (the gardens of Asgard keep their lawns: flowers and berries alone)
            wild = what < 4 || style == UniverseRules.ASGARD && what > 5 ? FLOWERS[random.nextInt(FLOWERS.length)]
                    : what < 6 ? Blocks.SWEET_BERRY_BUSH : what == 6 ? Blocks.MELON : what == 7 ? Blocks.PUMPKIN
                    : SAPLINGS[random.nextInt(SAPLINGS.length)];
        } else if (ground.is(Blocks.CRIMSON_NYLIUM)) {
            wild = random.nextBoolean() ? Blocks.CRIMSON_FUNGUS : Blocks.CRIMSON_ROOTS;
        } else if (ground.is(Blocks.WARPED_NYLIUM)) {
            wild = random.nextBoolean() ? Blocks.WARPED_FUNGUS : Blocks.WARPED_ROOTS;
        } else if (ground.is(Blocks.SOUL_SAND)) {
            wild = Blocks.NETHER_WART;
        }
        if (wild == null) {
            return;
        }
        BlockState state = wild.defaultBlockState();
        if (wild == Blocks.SWEET_BERRY_BUSH) {
            state = state.setValue(SweetBerryBushBlock.AGE, 3);
        }
        level.setBlock(at, state, 2);
    }
}
