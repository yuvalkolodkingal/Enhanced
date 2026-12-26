package com.kolodkingal.enhanced.registry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.asgard.AsgardChunkGenerator;
import com.kolodkingal.enhanced.multiverse.UniverseChunkGenerator;
import com.kolodkingal.enhanced.platform.reg.RegEntry;
import com.kolodkingal.enhanced.platform.reg.Registrar;
import com.kolodkingal.enhanced.platform.reg.Registrars;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** The mod's chunk generators (3.5): Asgard's, {@code enhanced:asgard}, named by {@code data/enhanced/dimension/asgard.json}. */
public final class ModChunkGenerators {
    public static final Registrar<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            Registrars.create(Registries.CHUNK_GENERATOR, Enhanced.MODID);

    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<AsgardChunkGenerator>> ASGARD =
            CHUNK_GENERATORS.register("asgard", () -> AsgardChunkGenerator.CODEC);

    /** 3.19: the other universes' land ({@code data/enhanced/dimension/universe_10005.json} and the others). */
    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<UniverseChunkGenerator>> UNIVERSE =
            CHUNK_GENERATORS.register("universe", () -> UniverseChunkGenerator.CODEC);

    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<com.kolodkingal.enhanced.multiverse.CityChunkGenerator>> CITY =
            CHUNK_GENERATORS.register("city", () -> com.kolodkingal.enhanced.multiverse.CityChunkGenerator.CODEC);

    /** (3.26) Earth-828, the Fantastic Four's city of the future and the Baxter Building. */
    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<com.kolodkingal.enhanced.fantastic.world.FutureCityGenerator>> FUTURE_CITY =
            CHUNK_GENERATORS.register("future_city", () -> com.kolodkingal.enhanced.fantastic.world.FutureCityGenerator.CODEC);

    /** (3.29) Latveria: Doom's snowy town round Castle Doom ({@code data/enhanced/dimension/latveria.json}). */
    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<com.kolodkingal.enhanced.latveria.world.LatveriaGenerator>> LATVERIA =
            CHUNK_GENERATORS.register("latveria", () -> com.kolodkingal.enhanced.latveria.world.LatveriaGenerator.CODEC);

    /** (3.38) The universes Wanda and Billy make: the usual land, the Nether's and the End's, and Asgard's. */
    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<com.kolodkingal.enhanced.multiverse.made.MadeChunkGenerator>> MADE =
            CHUNK_GENERATORS.register("made", () -> com.kolodkingal.enhanced.multiverse.made.MadeChunkGenerator.CODEC);
    public static final RegEntry<MapCodec<? extends ChunkGenerator>, MapCodec<com.kolodkingal.enhanced.multiverse.made.MadeAsgardGenerator>> MADE_ASGARD =
            CHUNK_GENERATORS.register("made_asgard", () -> com.kolodkingal.enhanced.multiverse.made.MadeAsgardGenerator.CODEC);

    private ModChunkGenerators() {
    }
}
