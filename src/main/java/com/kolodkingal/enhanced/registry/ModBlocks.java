package com.kolodkingal.enhanced.registry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.block.asgard.AsgardBenchBlock;
import com.kolodkingal.enhanced.block.asgard.AsgardBrazierBlock;
import com.kolodkingal.enhanced.block.asgard.AsgardMuralBlock;
import com.kolodkingal.enhanced.block.asgard.BifrostBridgeBlock;
import com.kolodkingal.enhanced.block.asgard.BifrostMechanismBlock;
import com.kolodkingal.enhanced.block.asgard.BifrostRuneStoneBlock;
import com.kolodkingal.enhanced.block.asgard.CosmicFallsBlock;
import com.kolodkingal.enhanced.block.asgard.GungnirStandBlock;
import com.kolodkingal.enhanced.block.asgard.HofundSocketBlock;
import com.kolodkingal.enhanced.block.asgard.HelaSealBlock;
import com.kolodkingal.enhanced.block.asgard.OdinThroneBlock;
import com.kolodkingal.enhanced.block.GammaEmitterBlock;
import com.kolodkingal.enhanced.block.MjolnirBlock;
import com.kolodkingal.enhanced.block.SpiderWebBlock;
import com.kolodkingal.enhanced.block.StonePedestalBlock;
import com.kolodkingal.enhanced.block.TesseractCradleBlock;
import com.kolodkingal.enhanced.block.WitchesRoadDoorBlock;
import com.kolodkingal.enhanced.platform.reg.BlockEntry;
import com.kolodkingal.enhanced.platform.reg.BlockRegistrar;
import com.kolodkingal.enhanced.platform.reg.Registrars;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    public static final BlockRegistrar BLOCKS = Registrars.blocks(Enhanced.MODID);

    /** Mjolnir at rest: unbreakable, unmovable, blast-proof. Its item is {@link ModItems#MJOLNIR}, not a block item. */
    public static final BlockEntry<MjolnirBlock> MJOLNIR = BLOCKS.register("mjolnir",
            () -> new MjolnirBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.ANVIL)
                    .pushReaction(PushReaction.BLOCK)
                    .noOcclusion()));

    /**
     * The door to the Witches' Road, set flat in the floor. Wood (an axe breaks it fastest); pistons can't push it; its
     * blue-green outline glows faintly, and the open Road pours out light.
     */
    public static final BlockEntry<WitchesRoadDoorBlock> WITCHES_ROAD_DOOR = BLOCKS.registerBlock("witches_road_door",
            WitchesRoadDoorBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(3.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(WitchesRoadDoorBlock.OPEN) ? 12 : 3)
                    .isValidSpawn(Blocks::never));

    // ===== spider =====
    /** The temporary web of Spider-Man: no item, no drop; a hand or a sword clears it (hardness 0.5, no tool needed). */
    public static final BlockEntry<SpiderWebBlock> SPIDER_WEB = BLOCKS.registerBlock("spider_web",
            SpiderWebBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOL)
                    .sound(SoundType.COBWEB)
                    .forceSolidOn()
                    .noCollission()
                    .noOcclusion()
                    .strength(0.5F)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable());

    // ===== the sentry (3.40) =====
    // The shadows the Void turns the world to. They are never in the world, only in what the players are told of it
    // (sentry/SentryShadows): no item, no drop.
    public static final BlockEntry<Block> SHADOW = BLOCKS.registerSimpleBlock("shadow", shadow());
    public static final BlockEntry<StairBlock> SHADOW_STAIRS = BLOCKS.registerBlock("shadow_stairs",
            p -> new StairBlock(SHADOW.get().defaultBlockState(), p), shadow());
    public static final BlockEntry<SlabBlock> SHADOW_SLAB = BLOCKS.registerBlock("shadow_slab", SlabBlock::new, shadow());
    public static final BlockEntry<Block> SHADOW_PLANT = BLOCKS.registerSimpleBlock("shadow_plant", shadow().noCollission().noOcclusion().instabreak());

    private static BlockBehaviour.Properties shadow() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.SCULK).noLootTable();
    }

    // ===== asgard (3.5) =====
    // (The skeleton registers the three blocks whose behaviour is another lane's; lane L1 adds the realm's blocks here.)
    /** Hela's Seal behind the throne: unbreakable, no item; its click calls Hela (lane L4). */
    public static final BlockEntry<HelaSealBlock> HELA_SEAL = BLOCKS.registerBlock("hela_seal",
            HelaSealBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.DEEPSLATE)
                    .lightLevel(state -> 4)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()
                    .isValidSpawn(Blocks::never));
    /** The Throne of Asgard: unbreakable in the city; sitting on it is the coronation (lane L3). */
    public static final BlockEntry<OdinThroneBlock> ODIN_THRONE = BLOCKS.registerBlock("odin_throne",
            OdinThroneBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable());
    /** Gungnir's stand in the vault: what it gives is lane L3's. */
    public static final BlockEntry<GungnirStandBlock> GUNGNIR_STAND = BLOCKS.registerBlock("gungnir_stand",
            GungnirStandBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable());
    // The realm's own blocks (lane L1): the gold and the realm stone of the city, the bridge, the falls, the paintings of
    // the throne room, the Observatory's socket and mechanism, braziers, benches and the Overworld's rune stones.
    public static final BlockEntry<Block> ASGARD_GOLD_PLATING = BLOCKS.registerSimpleBlock("asgard_gold_plating", gold());
    public static final BlockEntry<Block> ASGARD_GOLD_TRIM = BLOCKS.registerSimpleBlock("asgard_gold_trim", gold());
    public static final BlockEntry<RotatedPillarBlock> ASGARD_GOLD_PILLAR = BLOCKS.registerBlock("asgard_gold_pillar",
            RotatedPillarBlock::new, gold());
    public static final BlockEntry<IronBarsBlock> ASGARD_GOLD_LATTICE = BLOCKS.registerBlock("asgard_gold_lattice",
            IronBarsBlock::new, gold().noOcclusion());
    public static final BlockEntry<Block> REALM_STONE = BLOCKS.registerSimpleBlock("realm_stone", realmStone());
    public static final BlockEntry<Block> REALM_STONE_BRICKS = BLOCKS.registerSimpleBlock("realm_stone_bricks", realmStone());
    public static final BlockEntry<Block> POLISHED_REALM_STONE = BLOCKS.registerSimpleBlock("polished_realm_stone", realmStone());
    public static final BlockEntry<RotatedPillarBlock> REALM_STONE_PILLAR = BLOCKS.registerBlock("realm_stone_pillar",
            RotatedPillarBlock::new, realmStone());
    public static final BlockEntry<StairBlock> REALM_STONE_BRICK_STAIRS = BLOCKS.registerBlock("realm_stone_brick_stairs",
            p -> new StairBlock(REALM_STONE_BRICKS.get().defaultBlockState(), p), realmStone());
    public static final BlockEntry<SlabBlock> REALM_STONE_BRICK_SLAB = BLOCKS.registerBlock("realm_stone_brick_slab",
            SlabBlock::new, realmStone());
    public static final BlockEntry<WallBlock> REALM_STONE_BRICK_WALL = BLOCKS.registerBlock("realm_stone_brick_wall",
            WallBlock::new, realmStone().forceSolidOn());
    /** The Rainbow Bridge: glowing crystal, its light flowing along its axis. */
    public static final BlockEntry<BifrostBridgeBlock> BIFROST_BRIDGE = BLOCKS.registerBlock("bifrost_bridge",
            BifrostBridgeBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> 12)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));
    /** The cosmic falls: light-water falling into the void; no collision, no fluid, no ticks. */
    public static final BlockEntry<CosmicFallsBlock> COSMIC_FALLS = BLOCKS.registerBlock("cosmic_falls",
            CosmicFallsBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WATER)
                    .noCollission()
                    .noOcclusion()
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));
    /** A tile of the throne room's paintings (peace or conquest). */
    public static final BlockEntry<AsgardMuralBlock> ASGARD_MURAL = BLOCKS.registerBlock("asgard_mural",
            AsgardMuralBlock::new, realmStone());
    /** The Hofund socket in the Observatory: unbreakable, no item. */
    public static final BlockEntry<HofundSocketBlock> HOFUND_SOCKET = BLOCKS.registerBlock("hofund_socket",
            HofundSocketBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable());
    /** The Bifrost mechanism: the Observatory's spinning ring; unbreakable, no item. */
    public static final BlockEntry<BifrostMechanismBlock> BIFROST_MECHANISM = BLOCKS.registerBlock("bifrost_mechanism",
            BifrostMechanismBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 7)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable());
    /** A golden brazier, always lit. */
    public static final BlockEntry<AsgardBrazierBlock> ASGARD_BRAZIER = BLOCKS.registerBlock("asgard_brazier",
            AsgardBrazierBlock::new, gold().noOcclusion().lightLevel(state -> 15));
    /** A Bifrost rune stone, the heart of an Overworld Bifrost site: unbreakable, no item. */
    public static final BlockEntry<BifrostRuneStoneBlock> BIFROST_RUNE_STONE = BLOCKS.registerBlock("bifrost_rune_stone",
            BifrostRuneStoneBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 5)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()
                    .isValidSpawn(Blocks::never));
    /** The golden leaves of Asgard's trees (they never fall). */
    public static final BlockEntry<LeavesBlock> ASGARD_GOLDEN_LEAVES = BLOCKS.registerBlock("asgard_golden_leaves",
            LeavesBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.AZALEA_LEAVES)
                    .noOcclusion()
                    .lightLevel(state -> 3)
                    .isValidSpawn(Blocks::never)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isRedstoneConductor((state, level, pos) -> false));
    /** A stone bench to sit on. */
    public static final BlockEntry<AsgardBenchBlock> ASGARD_BENCH = BLOCKS.registerBlock("asgard_bench",
            AsgardBenchBlock::new, realmStone().noOcclusion());

    private static BlockBehaviour.Properties gold() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).instrument(NoteBlockInstrument.BELL)
                .requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties realmStone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F);
    }

    // ===== heimdall (3.5) =====
    // ===== odin (3.5) =====
    // ===== hela (3.5) =====
    // ===== asgardians (3.5) =====

    // ===== stones (3.6) =====
    // (The skeleton registers every block of 3.6, with placeholder looks; each lane owns its classes.)
    /** The stone pedestal of a site: unbreakable, no loot (lane L1). */
    public static final BlockEntry<StonePedestalBlock> STONE_PEDESTAL = BLOCKS.registerBlock(
            "stone_pedestal", StonePedestalBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(StonePedestalBlock.STONE)
                            == StonePedestalBlock.Stone.NONE ? 0 : 10)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable());
    // ===== stone_sites (3.6) =====
    /** The Tesseract's cradle on Avengers Tower: unbreakable, no loot (lane L4). */
    public static final BlockEntry<TesseractCradleBlock> TESSERACT_CRADLE = BLOCKS.registerBlock(
            "tesseract_cradle", TesseractCradleBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(TesseractCradleBlock.FULL) ? 11 : 0)
                    .noLootTable());
    // ===== hulk (3.6) =====
    /** The Gamma Emitter: a crafted lab device; it drops itself (lane L7). */
    public static final BlockEntry<GammaEmitterBlock> GAMMA_EMITTER = BLOCKS.registerBlock(
            "gamma_emitter", GammaEmitterBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 4));

    // ===== multiverse (3.19) =====
    /** The core of Reed Richards' Multiverse Bridge: set down, it raises its ring; it drops itself. */
    public static final BlockEntry<com.kolodkingal.enhanced.block.MultiverseBridgeBlock> MULTIVERSE_BRIDGE = BLOCKS.registerBlock(
            "multiverse_bridge", com.kolodkingal.enhanced.block.MultiverseBridgeBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(30.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> 10)
                    .pushReaction(PushReaction.BLOCK));

    // ===== the fantastic four (3.26) =====
    /** The panel of the Baxter Building's elevator in Earth-828: used, it opens the floors' screen. Unbreakable. */
    public static final BlockEntry<com.kolodkingal.enhanced.fantastic.world.ElevatorBlock> BAXTER_ELEVATOR = BLOCKS.registerBlock(
            "baxter_elevator", com.kolodkingal.enhanced.fantastic.world.ElevatorBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 7)
                    .pushReaction(PushReaction.BLOCK));

    // ===== latveria (3.29) =====
    /** The great bronze statue of Latveria's sovereign, four blocks tall (round the castle and in the square). */
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.StatueBlock> SOVEREIGN_STATUE = BLOCKS.registerBlock(
            "sovereign_statue", com.kolodkingal.enhanced.latveria.world.StatueBlock::new, latveriaDecor(MapColor.TERRACOTTA_GREEN, 0)
                    .strength(2.5F, 12.0F).sound(SoundType.COPPER));
    /** The relics of the castle's trophy hall, each a model on its pedestal. */
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_CONQUEROR_HELM = BLOCKS.registerBlock(
            "relic_conqueror_helm", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 0));
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_FALLEN_CROWN = BLOCKS.registerBlock(
            "relic_fallen_crown", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 0));
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_CAGED_STAR = BLOCKS.registerBlock(
            "relic_caged_star", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 12));
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_BROKEN_ENGINE = BLOCKS.registerBlock(
            "relic_broken_engine", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 0));
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_SHATTERED_BLADE = BLOCKS.registerBlock(
            "relic_shattered_blade", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 0));
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.RelicBlock> RELIC_CHAINED_TOME = BLOCKS.registerBlock(
            "relic_chained_tome", com.kolodkingal.enhanced.latveria.world.RelicBlock::new, latveriaDecor(MapColor.METAL, 0));
    /** The ruler's family tapestry (six by eight blocks) and the kingdom's green wall banner. */
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.TapestryBlock> LATVERIA_TAPESTRY = BLOCKS.registerBlock(
            "latveria_tapestry", com.kolodkingal.enhanced.latveria.world.TapestryBlock::new, latveriaDecor(MapColor.COLOR_BROWN, 0)
                    .strength(0.8F).sound(SoundType.WOOL).noCollission());
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.WallBannerBlock> LATVERIA_BANNER = BLOCKS.registerBlock(
            "latveria_banner", com.kolodkingal.enhanced.latveria.world.WallBannerBlock::new, latveriaDecor(MapColor.COLOR_GREEN, 0)
                    .strength(0.8F).sound(SoundType.WOOL).noCollission());
    /** The town's green lantern (on the ground or hanging). */
    public static final BlockEntry<net.minecraft.world.level.block.LanternBlock> LATVERIA_LANTERN = BLOCKS.registerBlock(
            "latveria_lantern", net.minecraft.world.level.block.LanternBlock::new, latveriaDecor(MapColor.METAL, 15)
                    .strength(3.5F).sound(SoundType.LANTERN).pushReaction(PushReaction.DESTROY));

    /** A market stall's basket of goods (apples, pears, bread, cabbages, cheese). */
    public static final BlockEntry<com.kolodkingal.enhanced.latveria.world.BasketBlock> LATVERIA_BASKET = BLOCKS.registerBlock(
            "latveria_basket", com.kolodkingal.enhanced.latveria.world.BasketBlock::new, latveriaDecor(MapColor.WOOD, 0)
                    .strength(0.6F).sound(SoundType.WOOD));

    private static BlockBehaviour.Properties latveriaDecor(MapColor color, int light) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion()
                .lightLevel(state -> light).isValidSpawn(Blocks::never).isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false);
    }

    /** A block of the bridge's ring, raised by its core: it drops nothing (the core is the bridge). */
    public static final BlockEntry<Block> MULTIVERSE_BRIDGE_FRAME = BLOCKS.registerBlock(
            "multiverse_bridge_frame", Block::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(30.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> 7)
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn(Blocks::never));

    // ===== healing (3.7) =====
    // ===== wolverine (3.7) =====
    // ===== deadpool (3.7) =====
    // ===== school_lab (3.7) =====
    // (Lane L4 owns the classes, lane L3 the pod's treatment, lane L5 the console's Cerebro. All are unbreakable in
    // Survival, like the stone pedestal, so a built lab's entrance, doors and machines stay; Creative breaks them.)
    /** A secret bookshelf of the study (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.SecretBookshelfBlock> SECRET_BOOKSHELF =
            BLOCKS.registerBlock("secret_bookshelf", com.kolodkingal.enhanced.block.SecretBookshelfBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.WOOD));
    /** An elevator pad (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.ElevatorPadBlock> ELEVATOR_PAD =
            BLOCKS.registerBlock("elevator_pad", com.kolodkingal.enhanced.block.ElevatorPadBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL));
    /** An X-door half (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.XDoorBlock> X_DOOR =
            BLOCKS.registerBlock("x_door", com.kolodkingal.enhanced.block.XDoorBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion());
    /** A part of Cerebro's round X-door (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.XDoorRoundBlock> X_DOOR_ROUND =
            BLOCKS.registerBlock("x_door_round", com.kolodkingal.enhanced.block.XDoorRoundBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion());
    /** The Weapon X rack of the Adamantium Injections (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.AdamantiumRackBlock> ADAMANTIUM_RACK =
            BLOCKS.registerBlock("adamantium_rack", com.kolodkingal.enhanced.block.AdamantiumRackBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion());
    /** The Weapon X Pod (lane L4; its treatment lane L3). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.WeaponXPodBlock> WEAPON_X_POD =
            BLOCKS.registerBlock("weapon_x_pod", com.kolodkingal.enhanced.block.WeaponXPodBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 6));
    /** Hank's Cure Station (lane L4). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.CureStationBlock> CURE_STATION =
            BLOCKS.registerBlock("cure_station", com.kolodkingal.enhanced.block.CureStationBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion());
    /** The Cerebro console (lane L4; its Cerebro lane L5). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.CerebroConsoleBlock> CEREBRO_CONSOLE =
            BLOCKS.registerBlock("cerebro_console", com.kolodkingal.enhanced.block.CerebroConsoleBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 4));
    // ===== finders (3.7) =====
    // ===== cottage (3.7) =====
    // ===== tower (3.8) =====
    // (Lane L6 owns the classes, lane L7 the display's renderer. A generated one (state generated=true) does not break
    // in Survival; a placed one breaks as a metal block.)
    /** Iron Man's suit display (lane L6): two high. */
    public static final BlockEntry<com.kolodkingal.enhanced.block.SuitDisplayBlock> SUIT_DISPLAY =
            BLOCKS.registerBlock("suit_display", com.kolodkingal.enhanced.block.SuitDisplayBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 3));
    /** A tech case (lane L6). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.TechCaseBlock> TECH_CASE =
            BLOCKS.registerBlock("tech_case", com.kolodkingal.enhanced.block.TechCaseBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .lightLevel(state -> 6));
    // ===== eternity (3.8) =====
    /** Eternity's altar (lane L8). */
    public static final BlockEntry<com.kolodkingal.enhanced.block.EternityAltarBlock> ETERNITY_ALTAR =
            BLOCKS.registerBlock("eternity_altar", com.kolodkingal.enhanced.block.EternityAltarBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> 10));
    /** The still mirror of Eternity's realm (lane L8): translucent, unbreakable in Survival. */
    public static final BlockEntry<com.kolodkingal.enhanced.block.EternityMirrorBlock> ETERNITY_MIRROR =
            BLOCKS.registerBlock("eternity_mirror", com.kolodkingal.enhanced.block.EternityMirrorBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(-1.0F, 3600000.0F)
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));

    // ===== nanotech (3.12) =====
    /** The Horton manor's nanotech storage. */
    public static final BlockEntry<com.kolodkingal.enhanced.nano.NanoStorageBlock> NANO_STORAGE =
            BLOCKS.registerBlock("nano_storage", com.kolodkingal.enhanced.nano.NanoStorageBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> 7));
    // ===== O.X.E. (3.45) =====
    /** The hologram projector of Project Sentry. */
    public static final BlockEntry<com.kolodkingal.enhanced.oxe.SentryHologramBlock> SENTRY_HOLOGRAM =
            BLOCKS.registerBlock("sentry_hologram", com.kolodkingal.enhanced.oxe.SentryHologramBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 10));
    /** (3.46) What a Hologram Maker puts down: a hologram of any hero, symbol or picture. */
    public static final BlockEntry<com.kolodkingal.enhanced.hologram.HologramMakerBlock> HOLOGRAM_MAKER =
            BLOCKS.registerBlock("hologram_maker", com.kolodkingal.enhanced.hologram.HologramMakerBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(1.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 10));
    // ===== vision's mind (3.12) =====
    /** The elevator's panel in Vision's house. */
    public static final BlockEntry<com.kolodkingal.enhanced.mind.MindElevatorBlock> MIND_ELEVATOR =
            BLOCKS.registerBlock("mind_elevator", com.kolodkingal.enhanced.mind.MindElevatorBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 6));
    /** The cinema's projector in Vision's house. */
    public static final BlockEntry<com.kolodkingal.enhanced.mind.CinemaProjectorBlock> CINEMA_PROJECTOR =
            BLOCKS.registerBlock("cinema_projector", com.kolodkingal.enhanced.mind.CinemaProjectorBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion());
    // ===== gambit's quest (3.34) =====
    /** The vaults of the Thieves' and the Assassins' Guild: nothing breaks them, a patient hand cracks them. */
    public static final BlockEntry<com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock> THIEVES_GUILD_VAULT = guildVault("thieves_guild_vault", com.kolodkingal.enhanced.gambit.guild.Guild.THIEVES);
    public static final BlockEntry<com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock> ASSASSINS_GUILD_VAULT = guildVault("assassins_guild_vault", com.kolodkingal.enhanced.gambit.guild.Guild.ASSASSINS);

    private static BlockEntry<com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock> guildVault(String name, com.kolodkingal.enhanced.gambit.guild.Guild guild) {
        return BLOCKS.registerBlock(name, properties -> new com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock(properties, guild), BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.METAL)
                .pushReaction(PushReaction.BLOCK)
                .noLootTable());
    }
    // ===== spellbooks =====
    /**
     * The Earth Wall of the green magic: packed earth raised from the ground that crumbles by itself after a while. It is
     * only ever put into free air (see {@code EarthWall}), has no item and drops nothing.
     */
    public static final BlockEntry<com.kolodkingal.enhanced.spellbook.EarthWallBlock> EARTH_WALL =
            BLOCKS.registerBlock("earth_wall", com.kolodkingal.enhanced.spellbook.EarthWallBlock::new,
                    BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(1.0F, 3.0F)
                    .sound(SoundType.ROOTED_DIRT)
                    .pushReaction(PushReaction.BLOCK)
                    .noLootTable()
                    .isValidSpawn(Blocks::never));

    // ===== iceman (3.21.1) =====
    /**
     * Iceman's crystal ice, from his ice weapons screen: as hard as obsidian (a diamond pickaxe), but an explosion breaks it
     * easily and a fireball shatters it.
     */
    public static final BlockEntry<com.kolodkingal.enhanced.block.IceCrystalBlock> ICE_CRYSTAL =
            BLOCKS.registerBlock("ice_crystal", com.kolodkingal.enhanced.block.IceCrystalBlock::new, iceCrystal());
    /** His spiked ice wall: the same ice, with spikes on one side that prick whatever comes against them. */
    public static final BlockEntry<com.kolodkingal.enhanced.block.IceSpikesBlock> ICE_SPIKES =
            BLOCKS.registerBlock("ice_spikes", com.kolodkingal.enhanced.block.IceSpikesBlock::new, iceCrystal());

    private static BlockBehaviour.Properties iceCrystal() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.ICE)
                .strength(50.0F, 1.0F)
                .requiresCorrectToolForDrops()
                .sound(SoundType.GLASS)
                .noOcclusion()
                .lightLevel(state -> 3)
                .isValidSpawn(Blocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }

    private ModBlocks() {
    }
}
