package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.multiverse.UniverseChunkGenerator;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

/**
 * The land of the made universes (3.38) of the usual world's, the Nether's and the End's styles: the game's own land, with
 * the resources of each universe's rules ({@link MadeLand}). The Nether's style is open to the sky, or its colours, its sun
 * and its moon would never be seen: the Overworld's hills with the Nether's biomes, turned to its stone, with lava for seas.
 * None of the mod's own structures are in any of them, as in the other universes.
 */
public class MadeChunkGenerator extends UniverseChunkGenerator {
    public static final MapCodec<MadeChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings),
            Codec.INT.fieldOf("style").forGetter(MadeChunkGenerator::style)
    ).apply(instance, instance.stable(MadeChunkGenerator::new)));

    private final int style;

    public MadeChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings, int style) {
        super(biomeSource, settings, MadeUniverses.BASE);
        this.style = style;
    }

    public int style() {
        return style;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    protected UnaryOperator<Holder<Biome>> biomes(ChunkAccess chunk) {
        return style == UniverseRules.NORMAL
                ? MadeLand.biomes(MadeLand.rules(chunk).resources(), getBiomeSource().possibleBiomes()) : null;
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        if (style == UniverseRules.NETHER) {
            MadeLand.netherise(chunk);
        }
        super.applyBiomeDecoration(level, chunk, structureManager);
        if (style == UniverseRules.END) {
            MadeLand.closeGateways(chunk);
        }
        MadeLand.enrich(level, chunk, style, MadeLand.rules(chunk));
    }

    /** The herds a new land starts with: fewer of them in a poor universe. (What is kept out never joins it.) */
    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        ChunkPos at = level.getCenter();
        if (level.getRandom().nextInt(UniverseRules.USUAL) < MadeLand.rules(at.getMinBlockX(), at.getMinBlockZ()).resources()) {
            super.spawnOriginalMobs(level);
        }
    }
}
