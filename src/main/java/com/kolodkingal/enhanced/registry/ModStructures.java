package com.kolodkingal.enhanced.registry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.reg.RegEntry;
import com.kolodkingal.enhanced.platform.reg.Registrar;
import com.kolodkingal.enhanced.platform.reg.Registrars;
import com.kolodkingal.enhanced.world.CraterPiece;
import com.kolodkingal.enhanced.world.CraterStructure;
import com.kolodkingal.enhanced.world.FoundationProcessor;
import com.kolodkingal.enhanced.world.TemplateSitePiece;
import com.kolodkingal.enhanced.world.TemplateSiteStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;

/**
 * The kinds of world structures of 3.3 (the Hydra outposts, Mjolnir's landing sites and the Mutant School), and of 3.6
 * (the stones' sites: the Sanctum, Avengers Tower, the End tunnel, the Vormir Cliff). The structures themselves are
 * data (data/enhanced/worldgen/structure, structure_set, the biome tags and the templates); these are the code they are
 * built with.
 */
public final class ModStructures {
    public static final Registrar<StructureType<?>> STRUCTURE_TYPES = Registrars.create(Registries.STRUCTURE_TYPE, Enhanced.MODID);
    public static final Registrar<StructurePieceType> STRUCTURE_PIECES = Registrars.create(Registries.STRUCTURE_PIECE, Enhanced.MODID);
    public static final Registrar<StructureProcessorType<?>> PROCESSORS = Registrars.create(Registries.STRUCTURE_PROCESSOR, Enhanced.MODID);

    /** One template set on fairly level ground, with a footing under it where the ground falls away. */
    public static final RegEntry<StructureType<?>, StructureType<TemplateSiteStructure>> TEMPLATE_SITE =
            STRUCTURE_TYPES.register("template_site", () -> () -> TemplateSiteStructure.CODEC);
    /** A crater struck from the sky, scorched round about, with something lying in its middle. */
    public static final RegEntry<StructureType<?>, StructureType<CraterStructure>> CRATER =
            STRUCTURE_TYPES.register("crater", () -> () -> CraterStructure.CODEC);

    // ===== stone_sites (3.6) =====
    // (The skeleton registers the three new kinds with stand-in bodies; lane L4 owns them and registers its own
    // pieces.)
    /** A site on the floor of a tall Nether cavern: the Vormir Cliff. */
    public static final RegEntry<StructureType<?>,
            StructureType<com.kolodkingal.enhanced.world.NetherSiteStructure>> NETHER_SITE =
            STRUCTURE_TYPES.register("nether_site",
                    () -> () -> com.kolodkingal.enhanced.world.NetherSiteStructure.CODEC);
    /** A site carved into an End island: the End tunnel. */
    public static final RegEntry<StructureType<?>,
            StructureType<com.kolodkingal.enhanced.world.CarvedSiteStructure>> CARVED_SITE =
            STRUCTURE_TYPES.register("carved_site",
                    () -> () -> com.kolodkingal.enhanced.world.CarvedSiteStructure.CODEC);
    /** Several templates stacked: Avengers Tower. */
    public static final RegEntry<StructureType<?>,
            StructureType<com.kolodkingal.enhanced.world.TowerSiteStructure>> TOWER_SITE =
            STRUCTURE_TYPES.register("tower_site", () -> () -> com.kolodkingal.enhanced.world.TowerSiteStructure.CODEC);

    public static final RegEntry<StructurePieceType, StructurePieceType> TEMPLATE_SITE_PIECE =
            STRUCTURE_PIECES.register("template_site", () -> TemplateSitePiece::new);
    // ===== nanotech (3.12): the Horton manor =====
    public static final RegEntry<StructureType<?>, StructureType<com.kolodkingal.enhanced.nano.HortonManorStructure>> HORTON_MANOR =
            STRUCTURE_TYPES.register("horton_manor", () -> () -> com.kolodkingal.enhanced.nano.HortonManorStructure.CODEC);
    public static final RegEntry<StructurePieceType, StructurePieceType> HORTON_MANOR_PIECE =
            STRUCTURE_PIECES.register("horton_manor", () -> (StructurePieceType.ContextlessType) com.kolodkingal.enhanced.nano.HortonManorPiece::new);
    // ===== O.X.E. (3.45): the laboratory of Project Sentry =====
    public static final Registrar<StructurePlacementType<?>> PLACEMENTS = Registrars.create(Registries.STRUCTURE_PLACEMENT, Enhanced.MODID);
    public static final RegEntry<StructureType<?>, StructureType<com.kolodkingal.enhanced.oxe.OxeLabStructure>> OXE_LAB =
            STRUCTURE_TYPES.register("oxe_lab", () -> () -> com.kolodkingal.enhanced.oxe.OxeLabStructure.CODEC);
    public static final RegEntry<StructurePieceType, StructurePieceType> OXE_LAB_PIECE =
            STRUCTURE_PIECES.register("oxe_lab", () -> (StructurePieceType.ContextlessType) com.kolodkingal.enhanced.oxe.OxeLabPiece::new);
    /** One near the spawn in a world of one's own, a few far apart on a server. */
    public static final RegEntry<StructurePlacementType<?>, StructurePlacementType<com.kolodkingal.enhanced.oxe.OxePlacement>> OXE_PLACEMENT =
            PLACEMENTS.register("oxe_labs", () -> () -> com.kolodkingal.enhanced.oxe.OxePlacement.CODEC);
    public static final RegEntry<StructurePieceType, StructurePieceType> CRATER_PIECE =
            STRUCTURE_PIECES.register("crater", () -> (StructurePieceType.ContextlessType) CraterPiece::new);

    // ===== stone_sites (3.6): the seal against fluids =====
    /** Seals a template's carved air against the world's lava and water (see {@code world.SealProcessor}). */
    public static final RegEntry<StructureProcessorType<?>,
            StructureProcessorType<com.kolodkingal.enhanced.world.SealProcessor>> SEAL =
            PROCESSORS.register("seal", () -> () -> com.kolodkingal.enhanced.world.SealProcessor.CODEC);

    /** Fills the ground in under a template where it falls away (see {@link FoundationProcessor}). */
    public static final RegEntry<StructureProcessorType<?>, StructureProcessorType<FoundationProcessor>> FOUNDATION =
            PROCESSORS.register("foundation", () -> () -> FoundationProcessor.CODEC);

    // ===== 3.7.1: item frames and paintings hung where they are put =====
    /** Writes a template's item frames' and paintings' block into them (see {@code world.HangingEntityProcessor}). */
    public static final RegEntry<StructureProcessorType<?>,
            StructureProcessorType<com.kolodkingal.enhanced.world.HangingEntityProcessor>> HANGING_ENTITIES =
            PROCESSORS.register("hanging_entities", () -> () -> com.kolodkingal.enhanced.world.HangingEntityProcessor.CODEC);

    private ModStructures() {
    }
}
