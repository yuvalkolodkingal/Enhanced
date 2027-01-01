package com.kolodkingal.enhanced.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.block.TechCaseBlock;
import com.kolodkingal.enhanced.block.TechCaseBlockEntity;
import com.kolodkingal.enhanced.oxe.OxeDocuments;
import com.kolodkingal.enhanced.oxe.OxeLabPiece;
import com.kolodkingal.enhanced.oxe.OxePlacement;
import com.kolodkingal.enhanced.oxe.OxeSites;
import com.kolodkingal.enhanced.oxe.SentryHologramBlock;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.tower.Armoury;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * O.X.E.'s laboratory (3.45): it has its holograms, its files and exactly one bottle; a player can walk from the front door
 * up to the bottle; the case gives it once; whoever drinks it is the Sentry; a world of one's own has one laboratory within
 * 640 blocks of the spawn. (That Build Magic never copies the bottle: {@code BuildSpellTests}.)
 */
public final class OxeTests {
    private static final String BATCH = "oxe";

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theLaboratoryHoldsOneBottleAndTheWayToItIsOpen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // (high over the other tests: its footing goes down 45 blocks)
        BlockPos o = helper.absolutePos(new BlockPos(16, 150, 16));
        OxeLabPiece piece = new OxeLabPiece(o);
        BoundingBox box = piece.getBoundingBox();
        // chunk by chunk, as the world makes it: every part must stand on its own
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                level.getChunk(cx, cz);
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                        new BoundingBox(cx << 4, level.getMinBuildHeight(), cz << 4, (cx << 4) + 15, level.getMaxBuildHeight() - 1, (cz << 4) + 15),
                        new ChunkPos(cx, cz), o);
            }
        }
        int holograms = 0;
        int big = 0;
        Set<String> files = new HashSet<>();
        List<BlockPos> cases = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(box.minX(), o.getY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(at);
            if (state.is(ModBlocks.SENTRY_HOLOGRAM.get())) {
                holograms++;
                big += state.getValue(SentryHologramBlock.BIG) ? 1 : 0;
            } else if (state.is(Blocks.LECTERN)) {
                check(level.getBlockEntity(at) instanceof LecternBlockEntity lectern && lectern.hasBook(), "a file on the lectern at " + at);
                files.add(((LecternBlockEntity) level.getBlockEntity(at)).getBook().getHoverName().getString());
            } else if (state.is(ModBlocks.TECH_CASE.get())) {
                cases.add(at.immutable());
            }
        }
        check(big == 1 && holograms >= 12, "the holograms: " + holograms + ", great ones: " + big);
        check(files.size() == OxeDocuments.COUNT, "every file is there: " + files);
        int bottles = 0;
        int makers = 0;
        for (BlockPos at : cases) {
            TechCaseBlockEntity shown = (TechCaseBlockEntity) level.getBlockEntity(at);
            bottles += shown.shown().is(ModItems.SENTRY_SERUM.get()) && shown.rule() == TechCaseBlockEntity.Rule.ONCE ? 1 : 0;
            makers += shown.shown().is(ModItems.HOLOGRAM_MAKER.get()) && shown.rule() == TechCaseBlockEntity.Rule.ANYONE ? 1 : 0;
            check(level.getBlockState(at).getValue(TechCaseBlock.GENERATED), "in a case that does not break");
            int floors = walk(level, o.offset(0, 0, -12), at, box);
            check(floors < 0, "a player can walk from the door to the case at " + at + ": he came up to y " + floors);
        }
        check(cases.size() == 2 && bottles == 1 && makers == 1, "one bottle and the Hologram Maker: " + cases);
        // clean up: the tests after this one share the world
        for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        helper.succeed();
    }

    /** Walks on foot (up a block, down three) from {@code from} until beside {@code to}: -1, or the highest y reached. */
    private static int walk(ServerLevel level, BlockPos from, BlockPos to, BoundingBox box) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(from));
        Set<BlockPos> seen = new HashSet<>(open);
        int highest = 0;
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            highest = Math.max(highest, at.getY());
            if (at.distManhattan(to) <= 2) {
                return -1;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -3; dy--) {
                    BlockPos next = at.relative(way).above(dy);
                    if (!box.isInside(next) || !free(level, next) || !free(level, next.above()) || free(level, next.below())
                            || dy == 1 && !free(level, at.above(2)) || dy < 0 && !free(level, at.relative(way).above())) {
                        continue;
                    }
                    if (seen.add(next)) {
                        open.add(next);
                    }
                    break;
                }
            }
        }
        return highest;
    }

    private static boolean free(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theCaseGivesItsBottleOnce(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = f.level();
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(at, ModBlocks.TECH_CASE.get().defaultBlockState().setValue(TechCaseBlock.GENERATED, true), Block.UPDATE_ALL);
        TechCaseBlockEntity box = (TechCaseBlockEntity) level.getBlockEntity(at);
        box.setShown(new ItemStack(ModItems.SENTRY_SERUM.get()), TechCaseBlockEntity.Rule.ONCE);
        TechCaseBlockEntity read = new TechCaseBlockEntity(at, level.getBlockState(at));
        read.loadWithComponents(box.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        check(read.rule() == TechCaseBlockEntity.Rule.ONCE && read.shown().is(ModItems.SENTRY_SERUM.get()), "it is saved so");
        ServerPlayer first = f.player(3.5, FLOOR, 3.5, Power.NONE);
        ServerPlayer second = f.player(5.5, FLOOR, 3.5, Power.NONE);
        check(Armoury.takeFromCase(level, at, first) && first.getMainHandItem().is(ModItems.SENTRY_SERUM.get()), "the first gets it");
        check(box.shown().isEmpty(), "the case is empty");
        check(!Armoury.takeFromCase(level, at, second) && second.getMainHandItem().isEmpty(), "the second gets nothing");
        check(!Armoury.takeFromCase(level, at, first), "nor the first again");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void whoDrinksTheGoldenSerumIsTheSentry(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(3.5, FLOOR, 3.5, Power.NONE);
        f.onClose(() -> HeroLifecycle.onLogout(player));
        ItemStack serum = new ItemStack(ModItems.SENTRY_SERUM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, serum);
        serum.use(player.level(), player, InteractionHand.MAIN_HAND);
        check(player.isUsingItem() && Powers.power(player) == Power.NONE, "he drinks: nothing yet");
        serum.finishUsingItem(player.level(), player);
        check(Powers.power(player) == Power.SENTRY, "he is the Sentry");
        check(player.getMainHandItem().isEmpty(), "the bottle is used up");
        player.stopUsingItem();
        ItemStack another = new ItemStack(ModItems.SENTRY_SERUM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, another);
        another.use(player.level(), player, InteractionHand.MAIN_HAND);
        check(!player.isUsingItem() && another.getCount() == 1, "the Sentry has no use for another");
        helper.succeed();
    }

    /** The tests' server is not a dedicated one, so it stands for a world of one's own. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aWorldOfOnesOwnHasOneLaboratoryNearTheSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chosen = OxeSites.chosen();
        check(!OxeSites.spread() && chosen != null, "one is chosen");
        BlockPos spawn = level.getSharedSpawnPos();
        double away = Math.hypot(chosen.getMiddleBlockX() - spawn.getX(), chosen.getMiddleBlockZ() - spawn.getZ());
        check(away <= 640.0, "within 640 blocks of the spawn: " + away);
        OxePlacement placement = new OxePlacement(Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0F, 1, Optional.empty(), 128, 64);
        for (int x = -400; x <= 400; x += 100) {
            check(placement.getPotentialStructureChunk(5L, x, -x).equals(chosen), "and it is the only one");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theFilesHaveTheirWords(GameTestHelper helper) throws Exception {
        for (String lang : new String[] {"en_us", "he_il"}) {
            try (InputStream in = OxeTests.class.getResourceAsStream("/assets/enhanced/lang/" + lang + ".json")) {
                JsonObject words = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (int n = 0; n < OxeDocuments.COUNT; n++) {
                    for (String part : new String[] {"title", "1", "2"}) {
                        check(words.has("book.enhanced.oxe." + n + "." + part), lang + " has file " + n + " " + part);
                    }
                }
                for (int floor = 0; floor <= 10; floor++) {
                    check(words.has("sign.enhanced.oxe.floor." + floor), lang + " has floor " + floor);
                }
            }
        }
        helper.succeed();
    }

    private OxeTests() {
    }
}
