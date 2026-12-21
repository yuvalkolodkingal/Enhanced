package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.latveria.Latveria;
import com.kolodkingal.enhanced.latveria.LatveriaTalk;
import com.kolodkingal.enhanced.latveria.LatveriaWorld;
import com.kolodkingal.enhanced.latveria.world.LatveriaPlan;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.WhatIfPeople;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.Vec3;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Latveria (3.29): the world generates in good time, the throne's seat stands with room for its sitter and the
 * witches' floor is clear, the gate one arrives under is open, the townsfolk, the stall keepers and the Doombots talk,
 * and the stalls trade. Server-safe. (With the environment variable LATVERIA_PICTURES set it also draws pictures of the
 * town into the run folder: a map, the face of the castle, the hall.)
 */
public final class LatveriaTests {
    private static final String BATCH = "latveria";

    static ServerLevel latveria(MinecraftServer server) {
        ServerLevel level = server.getLevel(Latveria.KEY);
        return level != null ? level : AsgardTestSupport.makeLevel(server, Latveria.KEY, "/data/enhanced/dimension/latveria.json");
    }

    private static boolean solid(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 2400)
    public static void latveriaGeneratesInGoodTimeAndItsThroneStands(GameTestHelper helper) {
        ServerLevel level = latveria(helper.getLevel().getServer());
        long start = System.nanoTime();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                level.getChunk(dx, dz);
            }
        }
        long ms = (System.nanoTime() - start) / 1_000_000L;
        com.kolodkingal.enhanced.Enhanced.LOGGER.info("Latveria: 81 chunks round the castle in {} ms", ms);
        check(ms < 60_000, "81 chunks of Latveria generate within a minute: " + ms + " ms");
        // the town's chunks (houses, the market, the gate) and the mountains
        start = System.nanoTime();
        for (int dz = -9; dz <= -5; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                level.getChunk(dx, dz);
            }
        }
        for (int dx = 12; dx <= 14; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.getChunk(dx, dz);
            }
        }
        ms = (System.nanoTime() - start) / 1_000_000L;
        com.kolodkingal.enhanced.Enhanced.LOGGER.info("Latveria: 40 chunks of town, gate and mountains in {} ms", ms);
        check(ms < 40_000, "the town and the mountains generate in good time: " + ms + " ms");

        if (System.getenv("LATVERIA_PICTURES") != null) {
            LatveriaPictures.draw(level);
        }
        BlockPos seat = Latveria.THRONE_SEAT;
        check(solid(level, seat), "the throne's seat stands: " + level.getBlockState(seat));
        check(free(level, seat.above()) && free(level, seat.above(2)), "with room for its sitter");
        check(level.getBlockState(seat.above(10).south(2)).is(net.minecraft.world.level.block.Blocks.BLACK_STAINED_GLASS),
                "the throne's back rises behind it with Doom's ring of light");
        for (BlockPos spot : Latveria.WITCH_SPOTS) {
            check(solid(level, spot.below()), "the hall's floor under a witch's spot " + spot);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    check(free(level, spot.offset(dx, 0, dz)) && free(level, spot.offset(dx, 1, dz)),
                            "and the floor round it is clear " + spot.offset(dx, 0, dz) + ": " + level.getBlockState(spot.offset(dx, 0, dz)));
                }
            }
        }
        // the face of the tower: its round window of green light high up, the slit, the black stone
        check(level.getBlockState(new BlockPos(6, LatveriaPlan.GROUND + 112, -LatveriaPlan.KEEP_Z))
                .is(net.minecraft.world.level.block.Blocks.VERDANT_FROGLIGHT), "the great round window glows on the tower's face");
        check(level.getBlockState(new BlockPos(0, LatveriaPlan.GROUND + 60, -LatveriaPlan.KEEP_Z + 1))
                .is(net.minecraft.world.level.block.Blocks.VERDANT_FROGLIGHT), "the slit's line of light");
        check(level.getBlockState(new BlockPos(-10, LatveriaPlan.GROUND + 150, 0)).is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE)
                || solid(level, new BlockPos(-10, LatveriaPlan.GROUND + 150, -LatveriaPlan.KEEP_Z)), "the monolith rises 150 blocks");
        // the statues round it and the trophies and tapestry in the hall
        BlockPos statue = LatveriaPlan.STATUES[0];
        check(level.getBlockState(statue).is(ModBlocks.SOVEREIGN_STATUE.get()), "a statue of Doom stands by the tower");
        check(level.getBlockState(LatveriaPlan.RELICS[0]).is(ModBlocks.RELIC_CONQUEROR_HELM.get()), "Kang's helmet is on its pedestal");
        check(level.getBlockState(LatveriaPlan.TAPESTRY).is(ModBlocks.LATVERIA_TAPESTRY.get()), "the family's tapestry hangs in the hall");
        // the gate one arrives under is open, the avenue before it leads to the castle
        BlockPos gate = LatveriaPlan.ARRIVAL;
        check(free(level, gate) && free(level, gate.above()) && solid(level, gate.below()), "one arrives on the ground under the gate's arch");
        check(solid(level, gate.above(14)), "under its arch");
        for (LatveriaPlan.Stall stall : LatveriaPlan.STALLS) {
            BlockPos keeper = stall.keeper();
            check(free(level, keeper) && free(level, keeper.above()) && solid(level, keeper.below()), "a stall keeper's place is free " + keeper);
        }
        for (LatveriaPlan.Post post : LatveriaPlan.POSTS) {
            check(free(level, post.at()) && free(level, post.at().above()) && solid(level, post.at().below()), "a guard's post is free " + post.at());
        }
        check(LatveriaWorld.spot(level, 0, -110), "the avenue is a street one can stand on");
        check(Multiverse.levelOf(helper.getLevel().getServer(), Multiverse.LATVERIA) == level, "Latveria is a universe of the multiverse");
        check(Multiverse.universeAt(level, BlockPos.ZERO) == Multiverse.LATVERIA && Multiverse.DESTINATIONS.contains(Multiverse.LATVERIA),
                "and one of its destinations");
        helper.succeed();
    }

    /** (3.29.1) The Multiverse screen's packet holds every destination and the What If (with nine it failed to encode). */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theMultiverseScreenHoldsEveryUniverse(GameTestHelper helper) {
        java.util.List<com.kolodkingal.enhanced.network.UniverseScreenPayload.UniverseOption> options = new java.util.ArrayList<>();
        for (int universe : Multiverse.DESTINATIONS) {
            options.add(new com.kolodkingal.enhanced.network.UniverseScreenPayload.UniverseOption(universe, false, "message.enhanced.multiverse.here"));
        }
        options.add(new com.kolodkingal.enhanced.network.UniverseScreenPayload.UniverseOption(Multiverse.fold(1L), true, ""));
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        try {
            com.kolodkingal.enhanced.network.UniverseScreenPayload.STREAM_CODEC.encode(buf, new com.kolodkingal.enhanced.network.UniverseScreenPayload(0, options));
            com.kolodkingal.enhanced.network.UniverseScreenPayload back = com.kolodkingal.enhanced.network.UniverseScreenPayload.STREAM_CODEC.decode(buf);
            check(back.universes().equals(options), "every universe and the What If cross to the client");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theTownsfolkTalkAndTheStallsTrade(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(5.5, FLOOR, 5.5, Power.NONE);
        LatveriaTalk.register();
        Vec3 at = helper.absoluteVec(new Vec3(7.5, FLOOR, 5.5));
        for (int v = 0; v < LatveriaTalk.FOLK; v++) {
            AsgardianEntity folk = WhatIfPeople.person(f.level(), Role.LATVERIAN, v, at.x, at.y, at.z, null);
            check(f.level().addFreshEntity(folk), "a townsman");
            f.onClose(folk::discard);
            check(AsgardTalk.begin(player, folk) && ("p" + v).equals(AsgardTalk.currentNode(player)), "townsman " + v + " talks in his own words");
            AsgardTalk.end(player);
            folk.discard();
        }
        AsgardianEntity bot = ModEntities.ASGARDIAN.get().create(f.level());
        bot.setRole(Role.DOOMBOT, 0);
        bot.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        check(f.level().addFreshEntity(bot), "a Doombot");
        f.onClose(bot::discard);
        check(AsgardTalk.begin(player, bot) && "hello".equals(AsgardTalk.currentNode(player)), "the Doombot orders one along");
        AsgardTalk.end(player);
        bot.discard();
        AsgardianEntity vendor = WhatIfPeople.person(f.level(), Role.LATVERIAN_VENDOR, 1, at.x, at.y, at.z, null);
        check(f.level().addFreshEntity(vendor), "a stall keeper");
        f.onClose(vendor::discard);
        check(AsgardTalk.begin(player, vendor) && "p1".equals(AsgardTalk.currentNode(player)), "the stall keeper greets");
        AsgardTalk.end(player);
        boolean apples = false;
        boolean bread = false;
        for (MerchantOffer offer : vendor.getOffers()) {
            apples |= offer.getResult().is(Items.APPLE);
            bread |= offer.getResult().is(Items.BREAD);
        }
        check(apples && bread, "the stall sells apples and bread");
        vendor.openTrades(player);
        check(player.containerMenu instanceof MerchantMenu, "and opens its goods to the buyer");
        player.closeContainer();
        helper.succeed();
    }
}
