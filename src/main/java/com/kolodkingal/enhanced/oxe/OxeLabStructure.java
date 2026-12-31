package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * The research laboratory of the O.X.E. Group (3.45), where Project Sentry was made. Built by code ({@link OxeLabPiece}).
 * In the Overworld only. In the chunk {@link OxeSites} chose it always stands, whatever the ground; anywhere else (a
 * dedicated server's) it wants level dry land.
 */
public class OxeLabStructure extends Structure {
    public static final MapCodec<OxeLabStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance)).apply(instance, OxeLabStructure::new));

    public OxeLabStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!OxeSites.overworld(context.chunkGenerator())) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        int[] ground = OxeSites.ground((x, z) -> context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState()), chunk);
        int sea = context.chunkGenerator().getSeaLevel();
        if (!chunk.equals(OxeSites.chosen())
                && (ground[8] - ground[0] > OxeSites.LEVEL_GROUND + 2 || ground[0] <= sea || ground[8] > 180)) {
            return Optional.empty();
        }
        // (a little over the middle height: the plaza has a footing under it where the ground falls away)
        int y = Math.min(Math.max(ground[5], sea), 220);
        BlockPos at = new BlockPos(chunk.getMiddleBlockX(), y, chunk.getMiddleBlockZ());
        return Optional.of(new GenerationStub(at, builder -> builder.addPiece(new OxeLabPiece(at))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.OXE_LAB.get();
    }
}
