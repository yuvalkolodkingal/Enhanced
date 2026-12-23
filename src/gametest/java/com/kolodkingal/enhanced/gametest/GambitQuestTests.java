package com.kolodkingal.enhanced.gametest;

import com.google.gson.JsonObject;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.finders.LocatorState;
import com.kolodkingal.enhanced.finders.SiteSearch;
import com.kolodkingal.enhanced.gambit.guild.Guild;
import com.kolodkingal.enhanced.gambit.guild.GuildCompassItem;
import com.kolodkingal.enhanced.gambit.guild.GuildGuardEntity;
import com.kolodkingal.enhanced.gambit.guild.GuildVaultBlock;
import com.kolodkingal.enhanced.gambit.guild.VaultCracking;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.UniverseChunkGenerator;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModDataComponents;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The way to become Gambit (3.34): the thieves' temple and its three things, the two guilds with their guards and their
 * vaults, all of them in the X-Men's universe only; the compasses, the recipe and the Amulet of Union. Server-safe.
 */
public final class GambitQuestTests {
    private static final String BATCH = "gambit_quest";

    private static ItemStack stack(Item item) {
        return new ItemStack(item);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theTempleHoldsTheProphecyAndBothCompasses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate temple = level.getStructureManager().getOrCreate(Enhanced.id("gambit/thieves_temple"));
        List<StructureTemplate.StructureBlockInfo> chests = temple.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.CHEST);
        check(chests.size() == 1 && chests.get(0).nbt().getString("LootTable").equals("enhanced:chests/gambit/thieves_temple"), "one chest on the altar");
        var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Enhanced.id("chests/gambit/thieves_temple")));
        RandomSource random = RandomSource.create(1131L);
        for (int i = 0; i < 50; i++) {
            List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(5, 2, 5))).create(LootContextParamSets.CHEST), random);
            for (Item item : List.of(ModItems.WHITE_DEVIL_PROPHECY.get(), ModItems.THIEVES_GUILD_COMPASS.get(), ModItems.ASSASSINS_GUILD_COMPASS.get())) {
                check(loot.stream().filter(s -> s.is(item)).count() == 1, "always one " + item + ": " + loot);
            }
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 1200)
    public static void theThievesHouseHasItsVaultAndItsGuards(GameTestHelper helper) {
        house(helper, Guild.THIEVES, ModBlocks.THIEVES_GUILD_VAULT.get(), new BlockPos(101_000, 90, 101_000));
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 1200)
    public static void theAssassinsHouseHasItsVaultAndItsGuards(GameTestHelper helper) {
        house(helper, Guild.ASSASSINS, ModBlocks.ASSASSINS_GUILD_VAULT.get(), new BlockPos(101_096, 90, 101_000));
    }

    /** The house set down for real: its vault faces a room one can stand in, and its guards stand on its floors. */
    private static void house(GameTestHelper helper, Guild guild, Block vault, BlockPos corner) {
        ServerLevel level = helper.getLevel();
        StructureTemplate house = level.getStructureManager().getOrCreate(Enhanced.id("gambit/" + guild.id() + "_guild"));
        AABB all = new AABB(corner).expandTowards(house.getSize().getX(), house.getSize().getY(), house.getSize().getZ()).inflate(2.0);
        force(level, all, true);
        StructurePlaceSettings settings = new StructurePlaceSettings();
        whenLoaded(helper, all, () -> {
            level.getEntitiesOfClass(GuildGuardEntity.class, all).forEach(GuildGuardEntity::discard); // (a run before this one)
            house.placeInWorld(level, corner, corner, settings, RandomSource.create(4L), 2);
            List<StructureTemplate.StructureBlockInfo> vaults = house.filterBlocks(corner, settings, vault);
            check(vaults.size() == 1, "one vault, " + vaults.size());
            BlockPos at = vaults.get(0).pos();
            BlockPos before = at.relative(vaults.get(0).state().getValue(GuildVaultBlock.FACING));
            check(level.getBlockState(before).isAir() && level.getBlockState(before.below()).isAir()
                    && !level.getBlockState(before.below(2)).isAir(), "room to stand before the vault");
            List<GuildGuardEntity> guards = level.getEntitiesOfClass(GuildGuardEntity.class, all);
            check(guards.size() >= 8 && guards.stream().allMatch(g -> g.guild() == guild), "its guards, " + guards.size());
            for (GuildGuardEntity guard : guards) {
                String where = " at " + guard.position().subtract(Vec3.atLowerCornerOf(corner));
                check(level.noCollision(guard), "a guard stands free" + where);
                check(!level.getBlockState(guard.blockPosition().below()).isAir(), "a guard stands on a floor" + where);
            }
            guards.forEach(GuildGuardEntity::discard);
            force(level, all, false);
            helper.succeed();
        });
    }

    /** Once every chunk of the box is awake (a chunk still loading hides the creatures put in it). */
    private static void whenLoaded(GameTestHelper helper, AABB box, Runnable then) {
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(5, () -> {
            boolean ready = true;
            for (int x = (int) box.minX >> 4; x <= (int) box.maxX >> 4; x++) {
                for (int z = (int) box.minZ >> 4; z <= (int) box.maxZ >> 4; z++) {
                    BlockPos in = new BlockPos((x << 4) + 8, (int) box.minY, (z << 4) + 8);
                    ready &= level.isPositionEntityTicking(in) && level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(in).toLong());
                }
            }
            if (ready) {
                then.run();
            } else {
                whenLoaded(helper, box, then);
            }
        });
    }

    private static void force(ServerLevel level, AABB box, boolean on) {
        for (int x = (int) box.minX >> 4; x <= (int) box.maxX >> 4; x++) {
            for (int z = (int) box.minZ >> 4; z <= (int) box.maxZ >> 4; z++) {
                level.setChunkForced(x, z, on);
            }
        }
    }

    /** The structure sets a universe's land builds. */
    private static List<String> sets(GameTestHelper helper, int universe) {
        ServerLevel level = helper.getLevel();
        var access = level.registryAccess();
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.LARGE_BIOMES);
        return new UniverseChunkGenerator(level.getChunkSource().getGenerator().getBiomeSource(), settings, universe)
                .createState(access.lookupOrThrow(Registries.STRUCTURE_SET), level.getChunkSource().randomState(), 1L)
                .possibleStructureSets().stream().map(Holder::getRegisteredName).toList();
    }

    /** The whole quest is in Earth-10005: its world builds all three, no other world does. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theQuestIsInTheXMensUniverseOnly(GameTestHelper helper) {
        check(sets(helper, Multiverse.XMEN).containsAll(List.of("enhanced:thieves_temples", "enhanced:thieves_guilds", "enhanced:assassins_guilds",
                "enhanced:mutant_schools")), "Earth-10005 builds them: " + sets(helper, Multiverse.XMEN));
        check(sets(helper, Multiverse.ZOMBIES).stream().noneMatch(id -> id.startsWith("enhanced:")), "Earth-2149 does not");
        ServerLevel level = helper.getLevel();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        for (String id : List.of("thieves_temple", "thieves_guild", "assassins_guild")) {
            Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Enhanced.id(id));
            check(structure != null && !structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(),
                    level.getStructureManager(), level.getSeed(), new ChunkPos(6300, 6300), 0, level, biome -> true).isValid(),
                    id + " is never built in another world, on the flattest ground");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void theVaultIsCrackedByWhoStaysAndItsGuardsCome(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer thief = f.player(5.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(thief));
        TestKit.clearSpawnInvulnerability(thief);
        BlockPos vault = BlockPos.containing(thief.getX() + 2, thief.getY(), thief.getZ());
        level.setBlock(vault, ModBlocks.THIEVES_GUILD_VAULT.get().defaultBlockState().setValue(GuildVaultBlock.FACING, Direction.WEST), 3);
        f.onClose(() -> level.removeBlock(vault, false));
        GuildGuardEntity guard = TestKit.spawnWithNoFreeWill(helper, ModEntities.THIEVES_GUILD_GUARD.get(), new Vec3(12.5, FLOOR, 12.5));
        GuildGuardEntity other = TestKit.spawnWithNoFreeWill(helper, ModEntities.ASSASSINS_GUILD_GUARD.get(), new Vec3(3.5, FLOOR, 12.5));
        level.getBlockState(vault).useWithoutItem(level, thief, new BlockHitResult(Vec3.atCenterOf(vault), Direction.WEST, vault, false));
        check(VaultCracking.cracking(thief), "his hand is on the lock");
        check(guard.getTarget() == thief && other.getTarget() == null, "the alarm: the vault's own guild comes");
        for (int i = 0; i < VaultCracking.CRACK_TICKS - 1; i++) {
            VaultCracking.tick(thief);
        }
        check(!thief.getInventory().contains(stack(ModItems.THIEVES_GUILD_EMBLEM.get())), "not before its time");
        VaultCracking.tick(thief);
        check(thief.getInventory().contains(stack(ModItems.THIEVES_GUILD_EMBLEM.get())), "the emblem is his");
        check(level.getBlockState(vault).getValue(GuildVaultBlock.OPEN), "and the vault stands open");
        level.setBlock(vault, level.getBlockState(vault).setValue(GuildVaultBlock.OPEN, false), 3);
        level.getBlockState(vault).useWithoutItem(level, thief, new BlockHitResult(Vec3.atCenterOf(vault), Direction.WEST, vault, false));
        check(!VaultCracking.cracking(thief), "one emblem is enough");
        thief.getInventory().clearContent();
        level.getBlockState(vault).useWithoutItem(level, thief, new BlockHitResult(Vec3.atCenterOf(vault), Direction.WEST, vault, false));
        thief.teleportTo(thief.getX(), thief.getY(), thief.getZ() + 7.0);
        VaultCracking.tick(thief);
        check(!VaultCracking.cracking(thief), "walking off ends it");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theGuardsLeaveGambitAlone(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = f.player(3.5, FLOOR, 5.5, Power.GAMBIT);
        ServerPlayer nobody = f.player(8.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(remy));
        TestKit.clearSpawnInvulnerability(nobody);
        GuildGuardEntity guard = TestKit.spawnWithNoFreeWill(helper, ModEntities.ASSASSINS_GUILD_GUARD.get(), new Vec3(5.5, FLOOR, 9.5));
        check(!guard.canAttack(remy) && guard.canAttack(nobody), "Gambit is no enemy, anyone else is");
        guard.setLastHurtByMob(remy);
        check(guard.canAttack(remy), "until he strikes first");
        check(!guard.removeWhenFarAway(10_000.0), "and the house is never left empty");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theCompassFindsItsGuildAndKeepsToIt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer thief = f.player(5.5, FLOOR, 5.5);
        ItemStack compass = stack(ModItems.ASSASSINS_GUILD_COMPASS.get());
        GuildCompassItem item = (GuildCompassItem) compass.getItem();
        SiteSearch.prober((level, tag) -> List.of());
        f.onClose(() -> SiteSearch.prober(null));
        item.read(thief, compass);
        check(compass.get(ModDataComponents.LOCATOR.get()).status() == LocatorState.OTHER_REALM, "no guild in this world: go to the X-Men's");
        ChunkPos at = thief.chunkPosition();
        LocatorTests.FakeGrid grid = new LocatorTests.FakeGrid(helper.getLevel(), 8);
        ChunkPos site = grid.potential(Math.floorDiv(at.x, 8) + 1, Math.floorDiv(at.z, 8));
        grid.starts.add(site.toLong());
        SiteSearch.prober((level, tag) -> tag.equals(Guild.ASSASSINS.house()) ? List.of(grid) : List.of());
        f.everyTick(150, t -> {
            item.read(thief, compass);
            LocatorState state = compass.get(ModDataComponents.LOCATOR.get());
            if (state.target().isEmpty()) {
                return false;
            }
            check(state.status() == LocatorState.FOUND && state.target().get().pos().equals(grid.locate(site)), "the assassins' house: " + state);
            SiteSearch.prober((level, tag) -> List.of());
            item.read(thief, compass);
            check(compass.get(ModDataComponents.LOCATOR.get()).equals(state), "and it keeps to it");
            return true;
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theAmuletIsMadeOfBothEmblemsAndTheProphecyAndMakesGambit(GameTestHelper helper) throws IOException {
        ServerLevel level = helper.getLevel();
        ItemStack thieves = stack(ModItems.THIEVES_GUILD_EMBLEM.get());
        ItemStack assassins = stack(ModItems.ASSASSINS_GUILD_EMBLEM.get());
        ItemStack prophecy = stack(ModItems.WHITE_DEVIL_PROPHECY.get());
        for (List<ItemStack> row : List.of(List.of(thieves, prophecy, assassins), List.of(assassins, prophecy, thieves))) {
            CraftingInput input = CraftingInput.of(3, 1, row);
            var found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            check(found.isPresent() && found.get().value().assemble(input, level.registryAccess()).is(ModItems.UNION_AMULET.get()),
                    "an emblem on each side, the prophecy in the middle");
        }
        CraftingInput wrong = CraftingInput.of(3, 1, List.of(prophecy, thieves, assassins));
        check(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, wrong, level).isEmpty(), "the prophecy must be in the middle");
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(5.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(player));
        ItemStack amulet = stack(ModItems.UNION_AMULET.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, amulet);
        amulet.use(level, player, InteractionHand.MAIN_HAND);
        check(player.isUsingItem() && amulet.getUseDuration(player) == 60, "held for three seconds");
        player.stopUsingItem();
        check(!Powers.power(player).hasPowers(), "let go early: nothing");
        amulet.finishUsingItem(level, player);
        check(Powers.is(player, Power.GAMBIT) && amulet.isEmpty(), "he is Gambit, and the amulet is used up");
        JsonObject he = TestKit.lang("he_il");
        check(he.get("book.enhanced.white_devil.page1").getAsString().startsWith("מתוך הצללים ייוולד ילד לבן"), "the prophecy is in Yuval's words");
        helper.succeed();
    }

    private GambitQuestTests() {
    }
}
