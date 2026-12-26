package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.asgard.AsgardChunkGenerator;
import com.kolodkingal.enhanced.asgard.CityBuild;
import com.kolodkingal.enhanced.asgard.CityPlan;
import com.kolodkingal.enhanced.asgard.build.CityCanvas;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The land of the made universes of Asgard's style (3.38): the golden city on its floating land, as in Asgard, in the
 * middle of each universe's cell and nothing but the void round it. It is a city like it, not the realm: Hela's Seal, the
 * Hofund socket, the Bifrost and Gungnir's stand are not in it, nobody lives in it until its maker summons them, and
 * nothing in it is protected.
 */
public class MadeAsgardGenerator extends AsgardChunkGenerator {
    public static final MapCodec<MadeAsgardGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(i, i.stable(MadeAsgardGenerator::new)));

    public MadeAsgardGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** How far along an axis the city of the cell a coordinate is in lies from Asgard's own (whole chunks). */
    static int shift(int coordinate) {
        return Multiverse.cellOf((double) coordinate) * Multiverse.CELL;
    }

    /** Where one arrives in the universe: before the city's gate, as those who come to Asgard do. */
    static Vec3 arrival(int universe) {
        BlockPos centre = MadeUniverses.centre(universe);
        return CityPlan.ARRIVAL.add(centre.getX(), 0.0, centre.getZ());
    }

    @Override
    protected void land(ChunkAccess chunk) {
        fillLand(chunk, shift(chunk.getPos().getMinBlockX()), shift(chunk.getPos().getMinBlockZ()));
    }

    @Override
    protected void city(WorldGenLevel level, ChunkAccess chunk, @Nullable StructureTemplateManager templates) {
        CityBuild.place(new CityCanvas(chunk, shift(chunk.getPos().getMinBlockX()), shift(chunk.getPos().getMinBlockZ())), templates);
        MadeLand.enrich(level, chunk, UniverseRules.ASGARD, MadeLand.rules(chunk));
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return super.getBaseHeight(x - shift(x), z - shift(z), type, level, random);
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        return super.getBaseColumn(x - shift(x), z - shift(z), height, random);
    }
}
