package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.registry.ModStructures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Optional;

/**
 * Where O.X.E.'s laboratories stand (3.45). A world of one's own (single player, LAN) has exactly one, in the chunk that
 * {@link OxeSites} chose near the spawn; a dedicated server has a few, spread as any structure is by {@code spacing} and
 * {@code separation}, which the data sets very wide. It is a random spread to the game, so {@code /locate} finds it.
 */
public class OxePlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<OxePlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> placementCodec(instance)
            .and(instance.group(Codec.intRange(2, 4096).fieldOf("spacing").forGetter(OxePlacement::spacing),
                    Codec.intRange(0, 4096).fieldOf("separation").forGetter(OxePlacement::separation)))
            .apply(instance, OxePlacement::new));
    /** Before a site is chosen no chunk is the one: this one lies past every world's end. */
    private static final ChunkPos NOWHERE = new ChunkPos(1_874_000, 1_874_000);

    public OxePlacement(Vec3i locateOffset, StructurePlacement.FrequencyReductionMethod reduction, float frequency, int salt,
                        Optional<StructurePlacement.ExclusionZone> exclusion, int spacing, int separation) {
        super(locateOffset, reduction, frequency, salt, exclusion, spacing, separation, RandomSpreadType.LINEAR);
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        if (OxeSites.spread()) {
            return super.getPotentialStructureChunk(seed, x, z);
        }
        ChunkPos one = OxeSites.chosen();
        return one == null ? NOWHERE : one;
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModStructures.OXE_PLACEMENT.get();
    }
}
