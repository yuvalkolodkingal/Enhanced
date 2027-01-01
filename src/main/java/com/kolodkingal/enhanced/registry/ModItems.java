package com.kolodkingal.enhanced.registry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.item.CapstoneItem;
import com.kolodkingal.enhanced.item.EmptyScepterItem;
import com.kolodkingal.enhanced.item.EmptyTesseractItem;
import com.kolodkingal.enhanced.item.EyeOfAgamottoItem;
import com.kolodkingal.enhanced.item.GammaInhibitorItem;
import com.kolodkingal.enhanced.item.InfinityStoneItem;
import com.kolodkingal.enhanced.item.SlingRingItem;
import com.kolodkingal.enhanced.item.TheOrbItem;
import com.kolodkingal.enhanced.hydra.HydraBlasterItem;
import com.kolodkingal.enhanced.hydra.HydraEnergyCellItem;
import com.kolodkingal.enhanced.platform.reg.ItemEntry;
import com.kolodkingal.enhanced.platform.reg.ItemRegistrar;
import com.kolodkingal.enhanced.platform.reg.Registrars;
import com.kolodkingal.enhanced.stones.GauntletContents;
import com.kolodkingal.enhanced.thanos.StoneKind;
import com.kolodkingal.enhanced.item.GungnirItem;
import com.kolodkingal.enhanced.item.HelaHeaddressItem;
import com.kolodkingal.enhanced.item.HofundItem;
import com.kolodkingal.enhanced.item.IceAxeItem;
import com.kolodkingal.enhanced.item.IceWeaponItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ArrowItem;
import com.kolodkingal.enhanced.item.DarkholdItem;
import com.kolodkingal.enhanced.item.EssenceItem;
import com.kolodkingal.enhanced.item.HeroCreatorItem;
import com.kolodkingal.enhanced.item.InfinityGauntletItem;
import com.kolodkingal.enhanced.item.LokisScepterItem;
import com.kolodkingal.enhanced.item.MagnetoHelmetItem;
import com.kolodkingal.enhanced.item.MjolnirItem;
import com.kolodkingal.enhanced.item.MutantCureItem;
import com.kolodkingal.enhanced.item.PhoenixEmberItem;
import com.kolodkingal.enhanced.item.QuicksilverGogglesItem;
import com.kolodkingal.enhanced.item.RadioactiveSpiderItem;
import com.kolodkingal.enhanced.item.RubyQuartzGlassesItem;
import com.kolodkingal.enhanced.item.ScarletWitchGeneItem;
import com.kolodkingal.enhanced.item.StormbreakerItem;
import com.kolodkingal.enhanced.item.SynthezoidCoreItem;
import com.kolodkingal.enhanced.item.TesseractItem;
import com.kolodkingal.enhanced.item.UltronCoreItem;
import com.kolodkingal.enhanced.item.UltronProgramItem;
import com.kolodkingal.enhanced.item.VishantiBookItem;
import com.kolodkingal.enhanced.item.WandaCrownItem;
import com.kolodkingal.enhanced.item.XavierWheelchairItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Unbreakable;

import java.util.List;

public final class ModItems {
    public static final ItemRegistrar ITEMS = Registrars.items(Enhanced.MODID);

    /** No durability component, so it never takes damage. */
    public static final ItemEntry<MagnetoHelmetItem> MAGNETO_HELMET = ITEMS.register("magneto_helmet",
            () -> new MagnetoHelmetItem(ModArmorMaterials.MAGNETO, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final ItemEntry<WandaCrownItem> WANDA_CROWN = ITEMS.register("wanda_crown",
            () -> new WandaCrownItem(ModArmorMaterials.WANDA_CROWN, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final ItemEntry<QuicksilverGogglesItem> QUICKSILVER_GOGGLES = ITEMS.register("quicksilver_goggles",
            () -> new QuicksilverGogglesItem(ModArmorMaterials.QUICKSILVER, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final ItemEntry<SynthezoidCoreItem> SYNTHEZOID_CORE = ITEMS.register("synthezoid_core",
            () -> new SynthezoidCoreItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final ItemEntry<ScarletWitchGeneItem> SCARLET_WITCH_GENE = ITEMS.register("scarlet_witch_gene",
            () -> new ScarletWitchGeneItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final ItemEntry<LokisScepterItem> LOKIS_SCEPTER = ITEMS.register("lokis_scepter",
            () -> new LokisScepterItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .attributes(LokisScepterItem.createAttributes())));

    /** Only its owner can lift it: see {@link com.kolodkingal.enhanced.ability.Worthiness}. */
    public static final ItemEntry<MjolnirItem> MJOLNIR = ITEMS.register("mjolnir",
            () -> new MjolnirItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .attributes(MjolnirItem.createAttributes())));

    /** Anyone can wield it. Never wears out: the Unbreakable component (hidden; the tooltip says it in its own words). */
    public static final ItemEntry<StormbreakerItem> STORMBREAKER = ITEMS.register("stormbreaker",
            () -> new StormbreakerItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .component(DataComponents.UNBREAKABLE, new Unbreakable(false))
                    .attributes(StormbreakerItem.createAttributes())));
    /** The Space Stone in its cube. Using it is how Loki escapes in 2012, so it makes you Loki. */
    public static final ItemEntry<TesseractItem> TESSERACT = ITEMS.register("tesseract",
            () -> new TesseractItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final ItemEntry<BlockItem> WITCHES_ROAD_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.WITCHES_ROAD_DOOR,
            new Item.Properties().rarity(Rarity.RARE));

    /** The old tome of the sorcerers (3.2): only Loki, the Scarlet Witch or Billy can read it. Craftable. */
    public static final ItemEntry<VishantiBookItem> BOOK_OF_THE_VISHANTI = ITEMS.register("book_of_the_vishanti",
            () -> new VishantiBookItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== spellbooks: whoever has no power becomes their caster (com.kolodkingal.enhanced.spellbook) =====
    /** The Book of Ethereal Witchcraft, on the lectern in Agatha's room in her cottage. */
    public static final ItemEntry<com.kolodkingal.enhanced.spellbook.SpellbookItem> BOOK_OF_ETHEREAL_WITCHCRAFT =
            ITEMS.register("book_of_ethereal_witchcraft", () -> new com.kolodkingal.enhanced.spellbook.SpellbookItem(
                    com.kolodkingal.enhanced.spellbook.Spellbook.ETHEREAL,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** The Book of Eldritch Witchcraft, in the library of the Sanctum Sanctorum. */
    public static final ItemEntry<com.kolodkingal.enhanced.spellbook.SpellbookItem> BOOK_OF_ELDRITCH_WITCHCRAFT =
            ITEMS.register("book_of_eldritch_witchcraft", () -> new com.kolodkingal.enhanced.spellbook.SpellbookItem(
                    com.kolodkingal.enhanced.spellbook.Spellbook.ELDRITCH,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** The Book of Green Witchcraft, on the lectern in Rio Vidal's room (Death's) in Agatha's cottage. */
    public static final ItemEntry<com.kolodkingal.enhanced.spellbook.SpellbookItem> BOOK_OF_GREEN_WITCHCRAFT =
            ITEMS.register("book_of_green_witchcraft", () -> new com.kolodkingal.enhanced.spellbook.SpellbookItem(
                    com.kolodkingal.enhanced.spellbook.Spellbook.GREEN,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    /** Agatha's book (3.2): a purple beam, a retaliation against magic, a hex mark and a mind glimpse for a sorcerer who holds it. Craftable, and costly. */
    public static final ItemEntry<DarkholdItem> DARKHOLD = ITEMS.register("darkhold",
            () -> new DarkholdItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== the throne's court (3.29) =====
    /** The Book of Doom: the dark book Doctor Doom gives whoever joins his court, the sign of the deal (never crafted). */
    public static final ItemEntry<com.kolodkingal.enhanced.latveria.court.DarkBookItem> DARK_BOOK = ITEMS.register("dark_book",
            () -> new com.kolodkingal.enhanced.latveria.court.DarkBookItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** Doom's Mask: what Doctor Doom leaves when he is beaten; whoever puts it on becomes Doom. */
    public static final ItemEntry<com.kolodkingal.enhanced.latveria.court.DoomMaskItem> DOOM_MASK = ITEMS.register("doom_mask",
            () -> new com.kolodkingal.enhanced.latveria.court.DoomMaskItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // The items of 3.0, in one region per hero (the // ===== lines). All stack to one, are fire-resistant and epic,
    // except the spider, which stacks to sixteen.

    // ===== phoenix =====
    /** Found in chests; hold right-click for three seconds with no power to become the Phoenix. */
    public static final ItemEntry<PhoenixEmberItem> PHOENIX_EMBER = ITEMS.register("phoenix_ember",
            () -> new PhoenixEmberItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== spider =====
    public static final ItemEntry<RadioactiveSpiderItem> RADIOACTIVE_SPIDER = ITEMS.register("radioactive_spider",
            () -> new RadioactiveSpiderItem(new Item.Properties().stacksTo(16).fireResistant().rarity(Rarity.EPIC)));

    // ===== thanos =====
    /**
     * The reward of the Thanos fight; hold right-click for three seconds with no power to become Thanos. 3.6: its
     * default {@code enhanced:gauntlet} is the Titan's Gauntlet (every old one, and the boss's reward, is it); a
     * crafted one is empty.
     */
    public static final ItemEntry<InfinityGauntletItem> INFINITY_GAUNTLET = ITEMS.register("infinity_gauntlet",
            () -> new InfinityGauntletItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .component(ModDataComponents.GAUNTLET.get(), GauntletContents.TITAN)));

    // ===== ultron =====
    /** Starts the Ultron fight, with Loki's Scepter (see ScepterRituals). */
    public static final ItemEntry<UltronProgramItem> ULTRON_PROGRAM = ITEMS.register("ultron_program",
            () -> new UltronProgramItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** The reward of the Ultron fight; with Loki's Scepter it makes a player without powers Ultron. */
    public static final ItemEntry<UltronCoreItem> ULTRON_CORE = ITEMS.register("ultron_core",
            () -> new UltronCoreItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== apocalypse =====
    /** Planted on sand by day, it wakes the Apocalypse fight. */
    public static final ItemEntry<CapstoneItem> CAPSTONE = ITEMS.register("capstone",
            () -> new CapstoneItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** The reward of the Apocalypse fight; hold right-click for three seconds with no power to become Apocalypse. */
    public static final ItemEntry<EssenceItem> ESSENCE = ITEMS.register("essence",
            () -> new EssenceItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== cyclops (3.3) =====
    /**
     * Found in the Mutant School (its chest table names {@code enhanced:inject/ruby_quartz_glasses}), and rarely in a woodland
     * mansion or a stronghold library; put on with no power, they make Cyclops. No durability component: they never break.
     */
    public static final ItemEntry<RubyQuartzGlassesItem> RUBY_QUARTZ_GLASSES = ITEMS.register("ruby_quartz_glasses",
            () -> new RubyQuartzGlassesItem(ModArmorMaterials.RUBY_QUARTZ, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    // ===== professor_x (3.3) =====
    /**
     * Crafted (or found in the Mutant School); hold right-click for three seconds with no power to become Professor X, who
     * then chooses his version.
     */
    public static final ItemEntry<XavierWheelchairItem> XAVIER_WHEELCHAIR = ITEMS.register("xavier_wheelchair",
            () -> new XavierWheelchairItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    // ===== the Mutant Cure (3.3.1) =====
    /** Crafted; hold right-click for two seconds to take your power away (or another player's: an operator, or with PvP on). */
    public static final ItemEntry<MutantCureItem> MUTANT_CURE = ITEMS.register("mutant_cure",
            () -> new MutantCureItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    // ===== latveria (3.29) =====
    /** (3.29) Latveria's blocks: the sovereign's statue, the trophy hall's relics, the tapestry, the banner, the green lantern. */
    public static final List<ItemEntry<BlockItem>> LATVERIA_BLOCK_ITEMS = List.of(
            ITEMS.registerSimpleBlockItem(ModBlocks.SOVEREIGN_STATUE),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CONQUEROR_HELM),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_FALLEN_CROWN),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CAGED_STAR),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_BROKEN_ENGINE),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_SHATTERED_BLADE),
            ITEMS.registerSimpleBlockItem(ModBlocks.RELIC_CHAINED_TOME),
            ITEMS.registerSimpleBlockItem(ModBlocks.LATVERIA_TAPESTRY),
            ITEMS.registerSimpleBlockItem(ModBlocks.LATVERIA_BANNER),
            ITEMS.registerSimpleBlockItem(ModBlocks.LATVERIA_LANTERN),
            ITEMS.registerSimpleBlockItem(ModBlocks.LATVERIA_BASKET));

    // ===== asgard (3.5) =====
    // (The skeleton registers the three items other lanes need by name; lane L1 adds the realm's block items here.)
    /** The block items of the realm's decorative blocks (Creative only: the city's own, no recipes), in tab order. */
    public static final List<ItemEntry<BlockItem>> ASGARD_BLOCK_ITEMS = List.of(
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_GOLD_PLATING),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_GOLD_TRIM),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_GOLD_PILLAR),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_GOLD_LATTICE),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE_BRICKS),
            ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_REALM_STONE),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE_PILLAR),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE_BRICK_STAIRS),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE_BRICK_SLAB),
            ITEMS.registerSimpleBlockItem(ModBlocks.REALM_STONE_BRICK_WALL),
            ITEMS.registerSimpleBlockItem(ModBlocks.BIFROST_BRIDGE),
            ITEMS.registerSimpleBlockItem(ModBlocks.COSMIC_FALLS),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_MURAL),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_BRAZIER),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_GOLDEN_LEAVES),
            ITEMS.registerSimpleBlockItem(ModBlocks.ASGARD_BENCH));
    // ===== heimdall (3.5) =====
    /** Heimdall's sword, the key of the Bifrost for whoever holds it (lane L2). */
    public static final ItemEntry<HofundItem> HOFUND = ITEMS.register("hofund",
            () -> new HofundItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .component(DataComponents.UNBREAKABLE, new Unbreakable(false))
                    .attributes(HofundItem.createAttributes())));
    // ===== odin (3.5) =====
    /** The spear of the Allfather; its owner opens the Bifrost with it (lane L3). */
    public static final ItemEntry<GungnirItem> GUNGNIR = ITEMS.register("gungnir",
            () -> new GungnirItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                    .component(DataComponents.UNBREAKABLE, new Unbreakable(false))
                    .attributes(GungnirItem.createAttributes())));
    // ===== hela (3.5) =====
    /** The reward of the fight against Hela; held with no power, it makes Hela (lane L4). */
    public static final ItemEntry<HelaHeaddressItem> HELA_HEADDRESS = ITEMS.register("hela_headdress",
            () -> new HelaHeaddressItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    // ===== asgardians (3.5) =====

    // ===== stones (3.6) =====
    // (The skeleton registers every item of 3.6; each lane owns its classes.)
    /** The six Infinity Stones (lane L1 owns them; lane L2 their powers). Stack to one, epic, fire-proof. */
    public static final ItemEntry<InfinityStoneItem> SPACE_STONE = stone("space_stone", StoneKind.SPACE);
    public static final ItemEntry<InfinityStoneItem> MIND_STONE = stone("mind_stone", StoneKind.MIND);
    public static final ItemEntry<InfinityStoneItem> REALITY_STONE = stone("reality_stone", StoneKind.REALITY);
    public static final ItemEntry<InfinityStoneItem> POWER_STONE = stone("power_stone", StoneKind.POWER);
    public static final ItemEntry<InfinityStoneItem> TIME_STONE = stone("time_stone", StoneKind.TIME);
    public static final ItemEntry<InfinityStoneItem> SOUL_STONE = stone("soul_stone", StoneKind.SOUL);
    /** The Orb, the Power Stone's casing from the End tunnel (lane L1). */
    public static final ItemEntry<TheOrbItem> THE_ORB = ITEMS.register("the_orb",
            () -> new TheOrbItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** Loki's Scepter without the Mind Stone: a plain weapon (lane L1). */
    public static final ItemEntry<EmptyScepterItem> EMPTY_SCEPTER = ITEMS.register("empty_scepter",
            () -> new EmptyScepterItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .attributes(com.kolodkingal.enhanced.item.LokisScepterItem.createAttributes())));
    /** The Tesseract without the Space Stone: decoration (lane L1). */
    public static final ItemEntry<EmptyTesseractItem> EMPTY_TESSERACT = ITEMS.register("empty_tesseract",
            () -> new EmptyTesseractItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    /** The stone pedestal of a site (Creative pick: an empty one; lane L1). */
    public static final ItemEntry<BlockItem> STONE_PEDESTAL =
            ITEMS.registerSimpleBlockItem(ModBlocks.STONE_PEDESTAL);
    // ===== strange (3.6) =====
    /** The Eye of Agamotto, the Time Stone's vessel; Doctor Strange's awakening (lane L3). */
    public static final ItemEntry<EyeOfAgamottoItem> EYE_OF_AGAMOTTO = ITEMS.register("eye_of_agamotto",
            () -> new EyeOfAgamottoItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    /** A sorcerer's Sling Ring (lane L3). */
    public static final ItemEntry<SlingRingItem> SLING_RING = ITEMS.register("sling_ring",
            () -> new SlingRingItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    // ===== stone_sites (3.6) =====
    /** The Tesseract's cradle on Avengers Tower (lane L4). */
    public static final ItemEntry<BlockItem> TESSERACT_CRADLE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TESSERACT_CRADLE);
    // ===== vormir (3.6) =====
    // ===== hulk (3.6) =====
    /** The Gamma Emitter (lane L7). */
    public static final ItemEntry<BlockItem> GAMMA_EMITTER = ITEMS.registerSimpleBlockItem(ModBlocks.GAMMA_EMITTER);
    /** 3.19: Reed Richards' Multiverse Bridge (eight netherite blocks round an empty middle). */
    public static final ItemEntry<BlockItem> MULTIVERSE_BRIDGE = ITEMS.registerSimpleBlockItem(ModBlocks.MULTIVERSE_BRIDGE);
    /** Bruce Banner's Gamma Inhibitor (lane L7, P2). */
    public static final ItemEntry<GammaInhibitorItem> GAMMA_INHIBITOR = ITEMS.register("gamma_inhibitor",
            () -> new GammaInhibitorItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    // ===== hydra (3.6) =====
    /** A Hydra energy cell (lane L8). */
    public static final ItemEntry<HydraEnergyCellItem> HYDRA_ENERGY_CELL = ITEMS.register("hydra_energy_cell",
            () -> new HydraEnergyCellItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    /** The Hydra blaster (lane L8): 96 uses. */
    public static final ItemEntry<HydraBlasterItem> HYDRA_BLASTER = ITEMS.register("hydra_blaster",
            () -> new HydraBlasterItem(new Item.Properties().stacksTo(1).durability(96).rarity(Rarity.RARE)));
    public static final ItemEntry<Item> HYDRA_SOLDIER_SPAWN_EGG = ITEMS.register(
            "hydra_soldier_spawn_egg",
            () -> Registrars.spawnEgg(ModEntities.HYDRA_SOLDIER, 0x1C1C1E, 0xB3161C, new Item.Properties()));
    public static final ItemEntry<Item> HYDRA_OFFICER_SPAWN_EGG = ITEMS.register(
            "hydra_officer_spawn_egg",
            () -> Registrars.spawnEgg(ModEntities.HYDRA_OFFICER, 0x2A2A2E, 0xD8B23A, new Item.Properties()));

    // ===== wolverine (3.7) =====
    // (The skeleton registers every item of 3.7; each lane owns its classes.)
    /** The Adamantium Injection: Wolverine's awakening (lane L2). From the lab's rack; not crafted by default. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.AdamantiumInjectionItem> ADAMANTIUM_INJECTION =
            ITEMS.register("adamantium_injection", () -> new com.kolodkingal.enhanced.item.AdamantiumInjectionItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    // ===== deadpool (3.7) =====
    /** A chimichanga: food for anyone, Deadpool's favourite (lane L3). */
    public static final ItemEntry<com.kolodkingal.enhanced.item.ChimichangaItem> CHIMICHANGA =
            ITEMS.register("chimichanga", () -> new com.kolodkingal.enhanced.item.ChimichangaItem(new Item.Properties()
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(8).saturationModifier(0.8F)
                            .build())));
    // ===== school_lab (3.7) =====
    /** The lab's blocks, for builders (Creative; lane L4). */
    public static final ItemEntry<BlockItem> SECRET_BOOKSHELF =
            ITEMS.registerSimpleBlockItem(ModBlocks.SECRET_BOOKSHELF);
    public static final ItemEntry<BlockItem> ELEVATOR_PAD = ITEMS.registerSimpleBlockItem(ModBlocks.ELEVATOR_PAD);
    public static final ItemEntry<BlockItem> X_DOOR = ITEMS.registerSimpleBlockItem(ModBlocks.X_DOOR);
    public static final ItemEntry<BlockItem> X_DOOR_ROUND = ITEMS.registerSimpleBlockItem(ModBlocks.X_DOOR_ROUND);
    public static final ItemEntry<BlockItem> ADAMANTIUM_RACK =
            ITEMS.registerSimpleBlockItem(ModBlocks.ADAMANTIUM_RACK);
    public static final ItemEntry<BlockItem> WEAPON_X_POD = ITEMS.registerSimpleBlockItem(ModBlocks.WEAPON_X_POD);
    public static final ItemEntry<BlockItem> CURE_STATION = ITEMS.registerSimpleBlockItem(ModBlocks.CURE_STATION);
    public static final ItemEntry<BlockItem> CEREBRO_CONSOLE =
            ITEMS.registerSimpleBlockItem(ModBlocks.CEREBRO_CONSOLE);
    // ===== finders (3.7) =====
    /** The Stone Locator (lane L5). */
    public static final ItemEntry<com.kolodkingal.enhanced.item.StoneLocatorItem> STONE_LOCATOR =
            ITEMS.register("stone_locator", () -> new com.kolodkingal.enhanced.item.StoneLocatorItem(
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                            .component(ModDataComponents.LOCATOR.get(),
                                    com.kolodkingal.enhanced.finders.LocatorState.EMPTY)));
    // ===== cottage (3.7) =====

    // ===== serum (3.8) =====
    // (The skeleton registers every item of 3.8; each lane owns its classes. Plain looks until lane L7's icons.)
    /** The Super Soldier Serum (lane L1): the tower lab's "Project Rebirth" case; not crafted by default. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.SuperSoldierSerumItem> SPECIAL_SOLDIER_SERUM =
            ITEMS.register("special_soldier_serum", () -> new com.kolodkingal.enhanced.item.SuperSoldierSerumItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    // ===== captain (3.8) =====
    /** The Vibranium Shield (lane L1): a shield that never wears out (the Unbreakable component). */
    public static final ItemEntry<com.kolodkingal.enhanced.item.VibraniumShieldItem> VIBRANIUM_SHIELD =
            ITEMS.register("vibranium_shield", () -> new com.kolodkingal.enhanced.item.VibraniumShieldItem(
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)
                            //#if >=1.21.5
                            //$$ // (From 1.21.5 a shield is a shield by its blocks_attacks component, not by its class: without
                            //$$ // it the shield could not be raised, blocked nothing and was not thrown)
                            //$$ .component(DataComponents.BLOCKS_ATTACKS, com.kolodkingal.enhanced.item.VibraniumShieldItem.blocking())
                            //#endif
                            .component(DataComponents.UNBREAKABLE, new Unbreakable(false))));
    // ===== iron_man (3.8) =====
    /** The Arc Reactor (lane L3): Tony's desk in the tower; it makes you Iron Man and powers the classic suits. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.ArcReactorItem> ARC_REACTOR =
            ITEMS.register("arc_reactor", () -> new com.kolodkingal.enhanced.item.ArcReactorItem(
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    /** The Nano Arc Reactor (lane L3): a chest item, the nanotech suits' home. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.NanoArcReactorItem> NANO_ARC_REACTOR =
            ITEMS.register("nano_arc_reactor", () -> new com.kolodkingal.enhanced.item.NanoArcReactorItem(
                    ModArmorMaterials.NANO_REACTOR, new Item.Properties().stacksTo(1).fireResistant()
                            .rarity(Rarity.EPIC)));
    /** The Mark 1 (lane L3): the cave suit, worn on the chest. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_MARK_1 =
            suit("iron_man_mark_1", com.kolodkingal.enhanced.ironman.SuitKind.MARK_1, ModArmorMaterials.IRON_MARK_1,
                    825, Rarity.RARE);
    /** The Mark 3 (lane L3): red and gold, worn on the chest. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_MARK_3 =
            suit("iron_man_mark_3", com.kolodkingal.enhanced.ironman.SuitKind.MARK_3, ModArmorMaterials.IRON_MARK_3,
                    1100, Rarity.EPIC);
    /** The Mark 5 (lane L3): the suitcase suit; folded in the hand ({@code enhanced:suit}), unfolded on the chest. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_MARK_5 =
            ITEMS.register("iron_man_mark_5", () -> new com.kolodkingal.enhanced.item.IronSuitItem(
                    com.kolodkingal.enhanced.ironman.SuitKind.MARK_5, ModArmorMaterials.IRON_MARK_5,
                    new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC).durability(600)
                            .component(ModDataComponents.SUIT.get(),
                                    com.kolodkingal.enhanced.ironman.SuitItemState.FOLDED)));
    // ===== nanotech (3.8) =====
    /** The Mark 50's nanotech housing (lanes L3 and L4): carried; the Nano Arc Reactor deploys it. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_MARK_50 =
            suit("iron_man_mark_50", com.kolodkingal.enhanced.ironman.SuitKind.MARK_50, ModArmorMaterials.NANO_REACTOR,
                    1815, Rarity.EPIC);
    /** The Mark 85's nanotech housing (lanes L3 and L4). */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_MARK_85 =
            suit("iron_man_mark_85", com.kolodkingal.enhanced.ironman.SuitKind.MARK_85, ModArmorMaterials.NANO_REACTOR,
                    2035, Rarity.EPIC);
    /** The Hulkbuster (lane L4): used, Veronica drops its frame; or worn on the chest. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> IRON_MAN_HULKBUSTER =
            suit("iron_man_hulkbuster", com.kolodkingal.enhanced.ironman.SuitKind.HULKBUSTER,
                    ModArmorMaterials.HULKBUSTER, 3000, Rarity.EPIC);
    // ===== falcon (3.8) =====
    /** Falcon's Exo-Wings (lane L5): the top of the tower; not crafted. */
    public static final ItemEntry<com.kolodkingal.enhanced.item.FalconWingsItem> FALCON_EXO_WINGS =
            ITEMS.register("falcon_exo_wings", () -> new com.kolodkingal.enhanced.item.FalconWingsItem(
                    ModArmorMaterials.FALCON_WINGS, new Item.Properties().stacksTo(1).fireResistant()
                            .rarity(Rarity.EPIC).durability(900)));
    // ===== tower (3.8) =====
    /** The tower's suit display and tech case, for builders (Creative; lane L6). */
    public static final ItemEntry<net.minecraft.world.item.DoubleHighBlockItem> SUIT_DISPLAY =
            ITEMS.register("suit_display", () -> new net.minecraft.world.item.DoubleHighBlockItem(
                    ModBlocks.SUIT_DISPLAY.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final ItemEntry<BlockItem> TECH_CASE = ITEMS.registerSimpleBlockItem(ModBlocks.TECH_CASE,
            new Item.Properties().rarity(Rarity.RARE));
    // ===== eternity (3.8) =====
    /** Eternity's altar and the realm's mirror, for builders (Creative only; lane L8). */
    public static final ItemEntry<BlockItem> ETERNITY_ALTAR = ITEMS.registerSimpleBlockItem(ModBlocks.ETERNITY_ALTAR,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final ItemEntry<BlockItem> ETERNITY_MIRROR =
            ITEMS.registerSimpleBlockItem(ModBlocks.ETERNITY_MIRROR, new Item.Properties().rarity(Rarity.EPIC));
    // ===== love (3.8) =====
    // ===== vision's mind (3.12) =====
    /** The Source Code: White Vision becomes Vision as his Source Code. */
    public static final ItemEntry<com.kolodkingal.enhanced.mind.SourceCodeItem> SOURCE_CODE = ITEMS.register("source_code",
            () -> new com.kolodkingal.enhanced.mind.SourceCodeItem(new Item.Properties().stacksTo(1).fireResistant()
                    .rarity(Rarity.EPIC)));
    // ===== what if... hydra won (3.19.1) =====
    /** Red Skull's drop: Schmidt's serum makes the user Red Skull. */
    public static final ItemEntry<com.kolodkingal.enhanced.hydra.HydraRulerItem> RED_SKULL_SERUM = ITEMS.register("red_skull_serum",
            () -> new com.kolodkingal.enhanced.hydra.HydraRulerItem("red_skull", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** Captain Hydra's drop: a shard of Kobik makes the user Captain Hydra. */
    public static final ItemEntry<com.kolodkingal.enhanced.hydra.HydraRulerItem> KOBIK_SHARD = ITEMS.register("kobik_shard",
            () -> new com.kolodkingal.enhanced.hydra.HydraRulerItem("captain_hydra", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    // ===== O.X.E. (3.45) =====
    /** The golden serum of Project Sentry: whoever drinks it becomes the Sentry. One in each laboratory, never copied. */
    public static final ItemEntry<com.kolodkingal.enhanced.oxe.SentrySerumItem> SENTRY_SERUM = ITEMS.register("sentry_serum",
            () -> new com.kolodkingal.enhanced.oxe.SentrySerumItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final ItemEntry<BlockItem> SENTRY_HOLOGRAM = ITEMS.registerSimpleBlockItem(ModBlocks.SENTRY_HOLOGRAM,
            new Item.Properties().rarity(Rarity.RARE));
    public static final ItemEntry<com.kolodkingal.enhanced.hologram.HologramMakerItem> HOLOGRAM_MAKER =
            ITEMS.register("hologram_maker", () -> new com.kolodkingal.enhanced.hologram.HologramMakerItem(
                    ModBlocks.HOLOGRAM_MAKER.get(), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** The cinema's popcorn. */
    public static final ItemEntry<Item> POPCORN = ITEMS.register("popcorn", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).fast().build())));
    /** Ultron's gift to Vision: a hat. */
    public static final ItemEntry<com.kolodkingal.enhanced.mind.UltronHatItem> ULTRON_HAT = ITEMS.register("ultron_hat",
            () -> new com.kolodkingal.enhanced.mind.UltronHatItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    //#if >=1.21.4
                    //$$ .component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                    //$$         net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build())
                    //#endif
                    ));
    public static final ItemEntry<BlockItem> MIND_ELEVATOR = ITEMS.registerSimpleBlockItem(ModBlocks.MIND_ELEVATOR,
            new Item.Properties().rarity(Rarity.RARE));
    public static final ItemEntry<BlockItem> NANO_STORAGE = ITEMS.registerSimpleBlockItem(ModBlocks.NANO_STORAGE,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final ItemEntry<BlockItem> CINEMA_PROJECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.CINEMA_PROJECTOR,
            new Item.Properties());

    /** 3.8: a suit of Iron Man's as a chest item, with its durability (the plan's numbers). */
    private static ItemEntry<com.kolodkingal.enhanced.item.IronSuitItem> suit(String name,
            com.kolodkingal.enhanced.ironman.SuitKind kind,
                    net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial>
                    material, int durability, Rarity rarity) {
        return ITEMS.register(name, () -> new com.kolodkingal.enhanced.item.IronSuitItem(kind, material,
                new Item.Properties().stacksTo(1).fireResistant().rarity(rarity).durability(durability)));
    }

    /** 3.6: an Infinity Stone's item. */
    private static ItemEntry<InfinityStoneItem> stone(String name, StoneKind kind) {
        return ITEMS.register(name, () -> new InfinityStoneItem(kind, new Item.Properties().stacksTo(1).fireResistant()
                .rarity(Rarity.EPIC)));
    }

    /** 3.6: the item of a stone. */
    public static Item stone(StoneKind kind) {
        return switch (kind) {
            case SPACE -> SPACE_STONE.get();
            case MIND -> MIND_STONE.get();
            case REALITY -> REALITY_STONE.get();
            case POWER -> POWER_STONE.get();
            case TIME -> TIME_STONE.get();
            case SOUL -> SOUL_STONE.get();
        };
    }

    /** Projectile sprites only; not in the creative tab. */
    /**
     * 3.3: the Hero Creator (the Creative tab, no recipe, no loot). 3.16: two uses for a player who is neither an operator
     * nor in Creative (one won from Eternity's wish): its durability.
     */
    public static final ItemEntry<HeroCreatorItem> HERO_CREATOR = ITEMS.register("hero_creator",
            () -> new HeroCreatorItem(new Item.Properties().durability(HeroCreatorItem.USES).fireResistant().rarity(Rarity.EPIC)));

    // ===== iceman (3.21) =====
    /**
     * Iceman's ice weapons (N), made from his ice. (3.28.10, Yuval) Each works exactly like its netherite counterpart: the
     * same damage and speed, durability (2031), repair with a netherite ingot, enchantments (the sword's tags and table
     * value; the bow's), and fire and lava do not burn them. The dagger and hammer, which have none, are netherite swords
     * with their own weight. Their one extra is the chill of a blow ({@code IcemanEvents}).
     */
    public static final ItemEntry<IceWeaponItem> ICE_SWORD = iceWeapon("ice_sword", IceWeaponItem.sword());
    //#if >=1.21.11
    //$$ /**
    //$$  * (3.28.10, Yuval: "exactly like the netherite counterparts") From 1.21.11 there are netherite spears, so the ice spear
    //$$  * is one in everything: its jab, its charge (the damage of a charge by speed), Lunge, its reach and its durability.
    //$$  * The numbers are vanilla's netherite spear's ({@code Items.NETHERITE_SPEAR}), which 26.3 changed in one place.
    //$$  */
    //$$ public static final ItemEntry<Item> ICE_SPEAR = ITEMS.register("ice_spear",
    //$$         () -> new Item(iceProperties().spear(net.minecraft.world.item.ToolMaterial.NETHERITE,
    //#if >=26.3
    //$$                 1.15F, 1.2F, 0.4F, 2.5F, 9.0F, 5.5F, 5.1F, 8.75F, 4.6F)));
    //#else
    //$$                 1.15F, 1.2F, 0.4F, 2.5F, 7.0F, 5.5F, 5.1F, 8.75F, 4.6F)));
    //#endif
    //#else
    public static final ItemEntry<IceWeaponItem> ICE_SPEAR = iceWeapon("ice_spear", IceWeaponItem.spear());
    //#endif
    /** The ice axe is an axe: it chops, strips and knocks shields down like a netherite axe. */
    public static final ItemEntry<IceAxeItem> ICE_AXE = ITEMS.register("ice_axe",
            () -> new IceAxeItem(iceProperties().attributes(IceAxeItem.createAttributes())));
    public static final ItemEntry<IceWeaponItem> ICE_DAGGER = iceWeapon("ice_dagger", IceWeaponItem.dagger());
    public static final ItemEntry<IceWeaponItem> ICE_HAMMER = iceWeapon("ice_hammer", IceWeaponItem.hammer());
    /** The ice bow: Iceman's arrows from it are ice ({@code IcemanArrows}). */
    public static final ItemEntry<BowItem> ICE_BOW = ITEMS.register("ice_bow",
            () -> new BowItem(new Item.Properties().stacksTo(1).durability(2031).fireResistant().rarity(Rarity.RARE)
                    //#if >=1.21.4
                    //$$ .enchantable(1) // (a bow's, as on 1.21.1, where BowItem gives it)
                    //#endif
            ));
    /** Ice arrows: Iceman makes them (N, 64 at a time); from his bow they are ice, harder hitting, and freeze. */
    public static final ItemEntry<ArrowItem> ICE_ARROW = ITEMS.register("ice_arrow",
            () -> new ArrowItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    /** His crystal ice and spiked ice wall, as blocks to build with (64 at a time from his ice weapons screen). */
    public static final ItemEntry<BlockItem> ICE_CRYSTAL = ITEMS.registerSimpleBlockItem(ModBlocks.ICE_CRYSTAL);
    public static final ItemEntry<BlockItem> ICE_SPIKES = ITEMS.registerSimpleBlockItem(ModBlocks.ICE_SPIKES);

    private static ItemEntry<IceWeaponItem> iceWeapon(String name, net.minecraft.world.item.component.ItemAttributeModifiers attributes) {
        return ITEMS.register(name, () -> new IceWeaponItem(iceProperties().attributes(attributes)));
    }

    private static Item.Properties iceProperties() {
        // 3.28.10: like netherite in everything, lava and fire included (a netherite tool floats in lava, unburnt)
        return new Item.Properties().stacksTo(1).durability(2031).fireResistant().rarity(Rarity.RARE);
    }

    // ===== gambit (3.31) =====
    /** Gambit's playing cards: 64 from one paper; his quickest charge. */
    public static final ItemEntry<Item> PLAYING_CARD = ITEMS.registerSimpleItem("playing_card");
    /** His steel staff (G), and the staff in his energy (B): called, never crafted, and gone when dropped. */
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.GambitStaffItem> GAMBIT_STAFF = gambitStaff("gambit_staff", false);
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.GambitStaffItem> GAMBIT_STAFF_CHARGED = gambitStaff("gambit_staff_charged", true);

    // 3.34: the way to become him: the prophecy and the two compasses of the temple, the emblems of the vaults, the amulet
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.guild.WhiteDevilProphecyItem> WHITE_DEVIL_PROPHECY = ITEMS.register("white_devil_prophecy",
            () -> new com.kolodkingal.enhanced.gambit.guild.WhiteDevilProphecyItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.guild.GuildCompassItem> THIEVES_GUILD_COMPASS = guildCompass("thieves_guild_compass", com.kolodkingal.enhanced.gambit.guild.Guild.THIEVES);
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.guild.GuildCompassItem> ASSASSINS_GUILD_COMPASS = guildCompass("assassins_guild_compass", com.kolodkingal.enhanced.gambit.guild.Guild.ASSASSINS);
    public static final ItemEntry<Item> THIEVES_GUILD_EMBLEM = ITEMS.register("thieves_guild_emblem",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final ItemEntry<Item> ASSASSINS_GUILD_EMBLEM = ITEMS.register("assassins_guild_emblem",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)));
    public static final ItemEntry<com.kolodkingal.enhanced.gambit.guild.UnionAmuletItem> UNION_AMULET = ITEMS.register("union_amulet",
            () -> new com.kolodkingal.enhanced.gambit.guild.UnionAmuletItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    public static final ItemEntry<BlockItem> THIEVES_GUILD_VAULT = ITEMS.registerSimpleBlockItem(ModBlocks.THIEVES_GUILD_VAULT);
    public static final ItemEntry<BlockItem> ASSASSINS_GUILD_VAULT = ITEMS.registerSimpleBlockItem(ModBlocks.ASSASSINS_GUILD_VAULT);

    private static ItemEntry<com.kolodkingal.enhanced.gambit.guild.GuildCompassItem> guildCompass(String name, com.kolodkingal.enhanced.gambit.guild.Guild guild) {
        return ITEMS.register(name, () -> new com.kolodkingal.enhanced.gambit.guild.GuildCompassItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE)
                .component(ModDataComponents.LOCATOR.get(), com.kolodkingal.enhanced.finders.LocatorState.EMPTY), guild));
    }

    private static ItemEntry<com.kolodkingal.enhanced.gambit.GambitStaffItem> gambitStaff(String name, boolean charged) {
        return ITEMS.register(name, () -> new com.kolodkingal.enhanced.gambit.GambitStaffItem(charged, new Item.Properties().stacksTo(1)
                .fireResistant().rarity(Rarity.RARE).attributes(com.kolodkingal.enhanced.gambit.GambitStaffItem.attributes())));
    }

    public static final ItemEntry<Item> IRON_SHRAPNEL = ITEMS.registerSimpleItem("iron_shrapnel");
    public static final ItemEntry<Item> LOKI_DAGGER = ITEMS.registerSimpleItem("loki_dagger");

    private ModItems() {
    }
}
