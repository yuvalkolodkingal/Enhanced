package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.build.Limits;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.UniverseChunkGenerator;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.multiverse.made.MadeLife;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.multiverse.made.Summons;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.kolodkingal.enhanced.network.MadeUniversesPayload;
import com.kolodkingal.enhanced.network.MakeUniversePayload;
import com.kolodkingal.enhanced.network.UniverseScreenPayload;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.stones.SpaceRealms;
import com.kolodkingal.enhanced.strange.SlingPortals;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The universes Wanda and Billy make by their own rules (3.38, {@code multiverse.made}): the rules and their packets, the
 * numbers and cells, the land of each style, and what each rule does to who and what is there.
 */
public final class MadeUniverseTests {
    private static final String BATCH = "made_universes";
    private static final String[] FILES = {"made_normal", "made_nether", "made_end", "made_asgard"};

    /** The four dimensions, made if the test server has none. */
    private static void worlds(MinecraftServer server) {
        for (int style = 0; style < FILES.length; style++) {
            if (server.getLevel(MadeUniverses.KEYS.get(style)) == null) {
                AsgardTestSupport.makeLevel(server, MadeUniverses.KEYS.get(style), "/data/enhanced/dimension/" + FILES[style] + ".json");
            }
        }
    }

    private static ServerPlayer witch(TestKit.Fixture f, Power power) {
        ServerPlayer player = f.player(5.5, TestKit.FLOOR, 5.5, power);
        f.onClose(() -> SlingPortals.closeOwnedBy(player.server, player.getUUID()));
        return player;
    }

    /** A universe of the player's by these rules, and the player in it. */
    private static MadeUniverses.Made enter(ServerPlayer player, UniverseRules rules) {
        worlds(player.server);
        MadeUniverses.Made made = MadeUniverses.add(player, rules.sane());
        check(made != null, "the universe is made");
        SpaceRealms.Arrival arrival = UniverseTravel.arrival(player, made.universe());
        check(arrival != null, "there is ground in it");
        check(Multiverse.universeAt(arrival.level(), BlockPos.containing(arrival.spot())) == made.universe(), "the ground is in it");
        player.teleportTo(arrival.level(), arrival.spot().x, arrival.spot().y, arrival.spot().z, 0.0F, 0.0F);
        check(MadeUniverses.inOwn(player), "he stands in his own universe");
        return made;
    }

    private static UniverseRules rules(int style, boolean monsters, boolean gravity, int resources, Set<String> banned) {
        return new UniverseRules("", style, monsters, gravity, resources, true, 0x123456, 0xFF0000, 0x00FF00, banned);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theRulesComeThroughTheirPacketsAndTheirSave(GameTestHelper helper) {
        Set<String> every = new TreeSet<>();
        BuiltInRegistries.ENTITY_TYPE.keySet().forEach(id -> every.add(id.toString()));
        UniverseRules full = new UniverseRules("x".repeat(UniverseRules.MAX_NAME), UniverseRules.ASGARD, false, false, 10, false,
                0xFFFFFF, 0x010203, 0, every).sane();
        check(full.banned().size() == Math.min(every.size(), UniverseRules.MAX_BANNED), "every kind can be left out");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MakeUniversePayload.STREAM_CODEC.encode(buf, new MakeUniversePayload(full));
        check(buf.readableBytes() < 32767, "the biggest rules fit a packet to the server: " + buf.readableBytes());
        check(MakeUniversePayload.STREAM_CODEC.decode(buf).rules().equals(full), "and are read as they were");
        com.kolodkingal.enhanced.network.EditUniversePayload edit = new com.kolodkingal.enhanced.network.EditUniversePayload(
                MadeUniverses.BASE + MadeUniverses.MAX_ID, full);
        com.kolodkingal.enhanced.network.EditUniversePayload.STREAM_CODEC.encode(buf, edit);
        check(buf.readableBytes() < 32767, "and so they do as an edit: " + buf.readableBytes());
        check(com.kolodkingal.enhanced.network.EditUniversePayload.STREAM_CODEC.decode(buf).equals(edit), "which is read as it was");
        check(UniverseRules.load(full.save()).equals(full), "and saved as they were");
        MadeUniverses.Made made = new MadeUniverses.Made(7, java.util.UUID.randomUUID(), "maker", full);
        MadeUniversesPayload told = new MadeUniversesPayload(true, List.of(made));
        MadeUniversesPayload.STREAM_CODEC.encode(buf, told);
        check(MadeUniversesPayload.STREAM_CODEC.decode(buf).equals(told), "the clients are told of the universe as it is");
        // What a client sends is never believed.
        UniverseRules wild = new UniverseRules("\u00a7c  " + "y".repeat(90), 77, true, true, 900, true, -1, -1, -1, Set.of("no:such", "minecraft:cow")).sane();
        check(wild.style() >= 0 && wild.style() < UniverseRules.STYLES && wild.resources() == 10 && wild.name().length() <= 32
                && !wild.name().contains("\u00a7") && wild.sky() == 0xFFFFFF && wild.banned().equals(Set.of("minecraft:cow")), "wild rules are tamed: " + wild);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void everyMadeUniverseHasACellOfItsOwn(GameTestHelper helper) {
        Set<Long> cells = new HashSet<>();
        for (int id = 0; id < 5000; id++) {
            int universe = MadeUniverses.BASE + id;
            int[] cell = MadeUniverses.cell(universe);
            check(cells.add((long) cell[0] << 32 ^ cell[1] & 0xFFFFFFFFL), "a cell of its own for " + id);
            check(MadeUniverses.numberOfCell(cell[0], cell[1]) == universe, "the cell of " + id + " is numbered so");
        }
        int last = MadeUniverses.BASE + MadeUniverses.MAX_ID;
        BlockPos far = MadeUniverses.centre(last);
        check(Math.abs(far.getX()) < 29_000_000 && Math.abs(far.getZ()) < 29_000_000, "the last one is inside the border: " + far);
        for (net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key : MadeUniverses.KEYS) {
            check(Multiverse.universeAt(key, far.getX() + 0.5, far.getZ() + 0.5) == last, "and standing in it is being in it");
        }
        check(UniverseScreenPayload.MAX >= Multiverse.DESTINATIONS.size() + 1 + UniverseScreenPayload.MAX_MADE, "the Multiverse screen holds them");
        helper.succeed();
    }

    /** (3.47) No universe is given a cell where the End is nothing but void, however many there are; and there is land in the others. */
    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void everyUniverseHasItsIslandsInTheEnd(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        check(MadeUniverses.noIslands(MadeUniverses.BASE + 25) && !MadeUniverses.noIslands(MadeUniverses.BASE + 1), "the 25th cell has none");
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        worlds(wanda.server);
        ServerLevel end = wanda.server.getLevel(MadeUniverses.END_KEY);
        for (int i = 0; i < 40; i++) {
            MadeUniverses.Made made = MadeUniverses.add(wanda, UniverseRules.DEFAULT.withStyle(UniverseRules.END));
            check(made != null && !MadeUniverses.noIslands(made.universe()), "its cell has islands: " + made);
            BlockPos centre = MadeUniverses.centre(made.universe());
            boolean land = false;
            for (int at = 0; at < 33 * 33 && !land; at++) {
                land = end.getUncachedNoiseBiome((centre.getX() >> 2) + (at % 33 - 16) * 32, 16, (centre.getZ() >> 2) + (at / 33 - 16) * 32)
                        .is(net.minecraft.world.level.biome.Biomes.END_HIGHLANDS);
            }
            check(land, "there are great islands round " + centre + ", universe " + made.id());
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void eachStyleHasItsLand(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        List<net.minecraft.world.level.block.Block> ground = List.of(Blocks.STONE, Blocks.NETHERRACK, Blocks.END_STONE, Blocks.STONE);
        for (int style = 0; style < UniverseRules.STYLES; style++) {
            MadeUniverses.Made made = enter(wanda, rules(style, true, true, 5, Set.of()));
            ServerLevel level = wanda.serverLevel();
            check(level.dimension() == MadeUniverses.KEYS.get(style), "in the dimension of its style");
            // (one arrives in Asgard's on its bridge, over nothing: its city stands in the middle)
            int[] count = count(level, style == UniverseRules.ASGARD ? MadeUniverses.centre(made.universe()) : wanda.blockPosition(), ground.get(style));
            check(count[0] > 300, FILES[style] + " is made of " + ground.get(style) + ": " + count[0]);
            check(style != UniverseRules.NETHER || count[2] == 0, "no stone in a Nether: " + count[2]);
            check(MadeUniverses.rulesAt(wanda).equals(made.rules()), "its rules are the ones that were chosen");
        }
        helper.succeed();
    }

    /** How much of the block, how many ores and how much stone there is in the 5x5 chunks round the place. */
    private static int[] count(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block) {
        int[] out = new int[3];
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                for (LevelChunkSection section : level.getChunk((at.getX() >> 4) + cx, (at.getZ() >> 4) + cz).getSections()) {
                    for (int i = 0; i < 4096; i++) {
                        BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                        out[0] += state.is(block) ? 1 : 0;
                        out[1] += UniverseChunkGenerator.isOre(state) ? 1 : 0;
                        out[2] += state.is(Blocks.STONE) ? 1 : 0;
                    }
                }
            }
        }
        return out;
    }

    /** A place with land round it: where he stands, or in the End the nearest of its great islands (one may arrive on a small one). */
    private static BlockPos land(ServerPlayer player, int style) {
        BlockPos at = player.blockPosition();
        if (style == UniverseRules.END) {
            for (int far = 0; far <= 4096; far += 64) {
                for (int turn = 0; turn < 16; turn++) {
                    BlockPos there = at.offset((int) (Math.cos(turn * Math.PI / 8) * far), 0, (int) (Math.sin(turn * Math.PI / 8) * far));
                    if (player.serverLevel().getUncachedNoiseBiome(there.getX() >> 2, 16, there.getZ() >> 2).is(net.minecraft.world.level.biome.Biomes.END_HIGHLANDS)) {
                        return there;
                    }
                }
            }
        }
        return at;
    }

    private static final Set<net.minecraft.world.level.block.Block> ROCK = Set.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.NETHERRACK, Blocks.BASALT,
            Blocks.BLACKSTONE, Blocks.END_STONE);

    /**
     * How many ores there are in every 100,000 blocks of rock in the 5x5 chunks round the place. Each universe has land of
     * its own, so what differs from land to land is left out: the hills (only what is below 48 counts), the caves (it is a
     * share of the rock), and the game's great veins of iron and copper, one of which holds more than several chunks do.
     */
    private static int richness(ServerLevel level, BlockPos at) {
        long ores = 0;
        long rock = 0;
        int sections = (48 - level.getMinBuildHeight()) >> 4;
        for (int c = 0; c < 25; c++) {
            LevelChunkSection[] all = level.getChunk((at.getX() >> 4) + c % 5 - 2, (at.getZ() >> 4) + c / 5 - 2).getSections();
            for (int s = 0; s < sections; s++) {
                for (int i = 0; i < 4096; i++) {
                    BlockState state = all[s].getBlockState(i & 15, i >> 8, i >> 4 & 15);
                    if (UniverseChunkGenerator.isOre(state)) {
                        ores += state.is(net.minecraft.tags.BlockTags.IRON_ORES) || state.is(net.minecraft.tags.BlockTags.COPPER_ORES) ? 0 : 1;
                    } else if (ROCK.contains(state.getBlock())) {
                        rock++;
                    }
                }
            }
        }
        return (int) (ores * 100_000 / Math.max(1, rock));
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void aRicherUniverseHasMoreOres(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer billy = witch(f, Power.BILLY);
        for (int style : new int[]{UniverseRules.NORMAL, UniverseRules.NETHER, UniverseRules.END}) {
            int[] ores = new int[3];
            int i = 0;
            for (int resources : new int[]{1, 5, 10}) {
                enter(billy, rules(style, true, true, resources, Set.of()));
                ores[i++] = richness(billy.serverLevel(), land(billy, style));
            }
            com.kolodkingal.enhanced.Enhanced.LOGGER.info("Made universe ores, {}: {}", FILES[style], java.util.Arrays.toString(ores));
            // (the Nether's and the End's rock differ more from biome to biome)
            check(ores[0] < ores[1] && ores[1] * (style == UniverseRules.NORMAL ? 1.3 : 1.0) < ores[2], "more ores at every level in " + FILES[style] + ": " + java.util.Arrays.toString(ores));
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void onlyWhoIsLetInLivesThere(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        enter(wanda, rules(UniverseRules.NORMAL, false, true, 5, Set.of("minecraft:cow")));
        check(!joins(wanda, EntityType.ZOMBIE) && !joins(wanda, EntityType.CREEPER), "no monsters in a universe without them");
        check(!joins(wanda, EntityType.COW), "no cows where they are left out");
        check(joins(wanda, EntityType.SHEEP) && joins(wanda, EntityType.VILLAGER), "everyone else may come");
        enter(wanda, rules(UniverseRules.NORMAL, true, true, 5, Set.of()));
        check(joins(wanda, EntityType.ZOMBIE) && joins(wanda, EntityType.COW), "all may come into a universe that lets all in");
        helper.succeed();
    }

    /** (3.47) The maker changes his universe while he stands in it: who is there, his weight, its name and its sky, at once. */
    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void aMakerEditsHisOwnUniverse(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        ServerPlayer billy = f.player(7.5, TestKit.FLOOR, 5.5, Power.BILLY);
        MadeUniverses.Made other = MadeUniverses.add(wanda, UniverseRules.DEFAULT.withName("Taken"));
        MadeUniverses.Made made = enter(wanda, UniverseRules.DEFAULT.withName("Westview"));
        ServerLevel level = wanda.serverLevel();
        net.minecraft.world.level.ChunkPos at = wanda.chunkPosition();
        force(level, at, true);
        f.onClose(() -> force(level, at, false));
        double gravity = wanda.getAttributeValue(Attributes.GRAVITY);
        Mob[] mobs = new Mob[4];
        ItemEntity item = new ItemEntity(level, wanda.getX(), wanda.getY() + 2.0, wanda.getZ(), new ItemStack(Items.DIAMOND));
        helper.startSequence().thenWaitUntil(() -> check(level.isPositionEntityTicking(wanda.blockPosition()), "the chunks round her are awake")).thenExecute(() -> {
            mobs[0] = stands(wanda, EntityType.ZOMBIE);
            mobs[1] = stands(wanda, EntityType.COW);
            mobs[2] = stands(wanda, EntityType.SHEEP);
            mobs[3] = EntityType.COW.create(level);
            mobs[3].setCustomName(net.minecraft.network.chat.Component.literal("Daisy"));
            mobs[3].moveTo(wanda.getX(), wanda.getY(), wanda.getZ(), 0.0F, 0.0F);
            check(level.addFreshEntity(mobs[3]) && level.addFreshEntity(item), "they are there");
            UniverseRules now = new UniverseRules("Taken", UniverseRules.NORMAL, false, false, 9, false, 0x102030, 0x405060, 0x708090, Set.of("minecraft:cow"));
            check(UniverseTravel.edit(billy, made.universe(), now) == null && MadeUniverses.of(made.universe(), false).equals(made),
                    "nobody edits another's universe");
            MadeUniverses.Made after = UniverseTravel.edit(wanda, made.universe(), now);
            check(after != null && after.id() == made.id() && after.owner().equals(made.owner()), "it is the same universe");
            check(after.rules().equals(now.withName("Taken 2")), "with its new rules, and a name of its own: " + after.rules());
            check(MadeUniverses.of(other.universe(), false).equals(other), "her other one is as it was");
            check(MadeUniverses.named("westview", wanda.getUUID()) == null || MadeUniverses.named("westview", wanda.getUUID()).id() != made.id(), "the old name is free");
            check(MadeUniverses.rulesAt(wanda).equals(after.rules()), "they hold where she stands");
            check(mobs[0].isRemoved() && mobs[1].isRemoved(), "the monster and the cow are gone");
            check(!mobs[2].isRemoved() && !mobs[3].isRemoved(), "the sheep stays, and the cow with a name");
            check(wanda.getAttributeValue(Attributes.GRAVITY) < gravity * 0.1 && item.isNoGravity(), "nothing falls any more");
            check(SlingPortals.of(wanda.getUUID()) == null, "no portal opens: the land is the same");
            check(UniverseRules.load(after.rules().save()).equals(after.rules()), "and they are saved");
            // all back, and without a name it keeps the one it has
            after = UniverseTravel.edit(wanda, made.universe(), UniverseRules.DEFAULT);
            check(after != null && after.rules().equals(UniverseRules.DEFAULT.withName("Taken 2")), "the rules are changed back: " + after);
            TestKit.assertNear(wanda.getAttributeValue(Attributes.GRAVITY), gravity, 1.0E-6, "her weight again");
            check(!item.isNoGravity(), "and the item falls");
            mobs[2].discard();
            mobs[3].discard();
            item.discard();
        }).thenSucceed();
    }

    private static Mob stands(ServerPlayer at, EntityType<? extends Mob> type) {
        Mob mob = type.create(at.serverLevel());
        mob.moveTo(at.getX(), at.getY(), at.getZ(), 0.0F, 0.0F);
        check(at.serverLevel().addFreshEntity(mob), type + " is there");
        return mob;
    }

    /** (3.47) Another style is other land: a portal opens to it, and the old land is as it was left when it is chosen again. */
    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void anotherStyleIsOtherLandAndTheOldOneStays(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        MadeUniverses.Made made = enter(wanda, UniverseRules.DEFAULT.withName("Two lands"));
        ServerLevel old = wanda.serverLevel();
        // (room for the near portal, whatever the land is like)
        BlockPos feet = wanda.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-5, 0, -5), feet.offset(5, 4, 5))) {
            old.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-5, -1, -5), feet.offset(5, -1, 5))) {
            old.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        BlockPos built = feet.offset(-4, 0, -4);
        old.setBlock(built, Blocks.DIAMOND_BLOCK.defaultBlockState(), 2);
        check(UniverseTravel.edit(wanda, made.universe(), made.rules().withStyle(UniverseRules.NETHER)) != null, "it is edited");
        SlingPortals.Pair pair = SlingPortals.of(wanda.getUUID());
        check(pair != null && pair.farDimension() == MadeUniverses.NETHER_KEY, "a portal is open to the new land: " + pair);
        SpaceRealms.Arrival there = UniverseTravel.arrival(wanda, made.universe());
        check(there != null && there.level().dimension() == MadeUniverses.NETHER_KEY
                && Multiverse.universeAt(there.level(), BlockPos.containing(there.spot())) == made.universe(), "it is the same universe");
        wanda.teleportTo(there.level(), there.spot().x, there.spot().y, there.spot().z, 0.0F, 0.0F);
        check(MadeUniverses.inOwn(wanda), "and her own");
        UniverseTravel.edit(wanda, made.universe(), made.rules());
        there = UniverseTravel.arrival(wanda, made.universe());
        check(there != null && there.level() == old && old.getBlockState(built).is(Blocks.DIAMOND_BLOCK), "the old land, with what she built");
        helper.succeed();
    }

    private static boolean joins(ServerPlayer at, EntityType<? extends Mob> type) {
        ServerLevel level = at.serverLevel();
        Mob mob = type.create(level);
        mob.moveTo(at.getX(), at.getY(), at.getZ(), 0.0F, 0.0F);
        boolean came = level.addFreshEntity(mob);
        mob.discard();
        return came;
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void nothingFallsWithoutGravity(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer billy = witch(f, Power.BILLY);
        double gravity = billy.getAttributeValue(Attributes.GRAVITY);
        double jump = billy.getAttributeValue(Attributes.JUMP_STRENGTH);
        enter(billy, rules(UniverseRules.NORMAL, true, false, 5, Set.of()));
        MadeLife.everySecond(billy);
        check(billy.getAttributeValue(Attributes.GRAVITY) < gravity * 0.1, "he sinks slowly");
        check(billy.getAttributeValue(Attributes.JUMP_STRENGTH) > jump * 1.5, "and jumps far up");
        ServerLevel level = billy.serverLevel();
        ItemEntity item = new ItemEntity(level, billy.getX(), billy.getY() + 2.0, billy.getZ(), new ItemStack(Items.DIAMOND));
        check(level.addFreshEntity(item) && item.isNoGravity(), "an item floats");
        // Out of it, all falls again.
        Vec3 home = helper.absoluteVec(new Vec3(5.5, TestKit.FLOOR, 5.5));
        billy.teleportTo(helper.getLevel(), home.x, home.y, home.z, 0.0F, 0.0F);
        MadeLife.everySecond(billy);
        TestKit.assertNear(billy.getAttributeValue(Attributes.GRAVITY), gravity, 1.0E-6, "his weight at home");
        TestKit.assertNear(billy.getAttributeValue(Attributes.JUMP_STRENGTH), jump, 1.0E-6, "his jump at home");
        item.discard();
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void aMakerIsStrongerAndHasNoLimitsInHisOwn(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer billy = witch(f, Power.BILLY);
        ServerPlayer guest = f.player(7.5, TestKit.FLOOR, 5.5, Power.BILLY);
        check(Limits.of(billy).limited(), "Billy has his limits at home");
        enter(billy, UniverseRules.DEFAULT);
        check(!Limits.of(billy).limited(), "and none in the universe he made");
        BlockPos before = BlockPos.containing(billy.getEyePosition()).above(3);
        billy.serverLevel().setBlock(before, Blocks.OBSIDIAN.defaultBlockState(), 3);
        TestKit.lookAt(billy, Vec3.atCenterOf(before));
        com.kolodkingal.enhanced.ability.BlockLifting.tryLift(billy, com.kolodkingal.enhanced.ability.Telekinesis.Mode.BILLY);
        check(billy.serverLevel().getBlockState(before).isAir() && com.kolodkingal.enhanced.ability.Telekinesis.isHolding(billy),
                "he tears obsidian out of it");
        guest.teleportTo(billy.serverLevel(), billy.getX(), billy.getY(), billy.getZ(), 0.0F, 0.0F);
        check(Limits.of(guest).limited(), "a guest has his own as ever");
        net.minecraft.world.damagesource.DamageSource his = billy.damageSources().playerAttack(billy);
        net.minecraft.world.damagesource.DamageSource theirs = guest.damageSources().playerAttack(guest);
        TestKit.assertNear(MadeLife.blow(guest, his, 10.0F), 10.0 * MadeLife.MIGHT, 1.0E-4, "the maker's blow");
        TestKit.assertNear(MadeLife.blow(billy, theirs, 10.0F), 10.0 * MadeLife.TOUGH, 1.0E-4, "a blow to the maker");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void aMakerSummonsPeopleIntoHisOwn(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        check(Summons.choose(wanda, 0, false) == 0, "nobody comes at home");
        enter(wanda, rules(UniverseRules.NORMAL, false, true, 5, Set.of("minecraft:villager")));
        // (who comes into a chunk that no player has awake yet cannot be counted: a player's own chunks are)
        ServerLevel level = wanda.serverLevel();
        net.minecraft.world.level.ChunkPos at = wanda.chunkPosition();
        force(level, at, true);
        f.onClose(() -> force(level, at, false));
        helper.startSequence().thenWaitUntil(() -> {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    check(level.isPositionEntityTicking(new BlockPos((at.x + dx) * 16, 64, (at.z + dz) * 16)), "the chunks round her are awake");
                }
            }
        }).thenExecute(() -> {
            for (int i = 0; i < Summons.KINDS.size(); i++) {
                check(Summons.choose(wanda, i, false) == 1, Summons.KINDS.get(i).id() + " comes, whatever the rules let in");
            }
            check(Summons.choose(wanda, 10, true) == Summons.CROWD, "a crowd of Asgardians");
            int gone = Summons.choose(wanda, Summons.AWAY, false);
            check(gone == Summons.KINDS.size() + Summons.CROWD, "and all are sent away: " + gone);
        }).thenSucceed();
    }

    private static void force(ServerLevel level, net.minecraft.world.level.ChunkPos at, boolean on) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setChunkForced(at.x + dx, at.z + dz, on);
            }
        }
    }

    /** "Create World" from the key to the other side: the screen, the rules, the portals, and walking through. */
    @EnhancedTest(template = ARENA, batch = "made_land", timeoutTicks = 2400)
    public static void createWorldOpensAPortalToIt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        worlds(helper.getLevel().getServer());
        ServerPlayer hulk = f.player(12.5, TestKit.FLOOR, 5.5, Power.HULK);
        check(UniverseTravel.make(hulk, UniverseRules.DEFAULT) == null, "only Wanda and Billy make universes");
        ServerPlayer wanda = witch(f, Power.SCARLET_WITCH);
        MadeUniverses.Made made = UniverseTravel.make(wanda, UniverseRules.DEFAULT.withName("Westview"));
        check(made != null && made.rules().name().equals("Westview"), "her universe is made: " + made);
        check(UniverseTravel.make(wanda, UniverseRules.DEFAULT) == null, "not two in one moment");
        check(MadeUniverses.named("westview", wanda.getUUID()) != null, "it is found by its name");
        SlingPortals.Pair pair = SlingPortals.of(wanda.getUUID());
        check(pair != null && pair.farDimension() == MadeUniverses.NORMAL_KEY, "and a pair of portals is open to it");
        Vec3 ahead = com.kolodkingal.enhanced.strange.SlingPortalEntity.normal(wanda.getYRot());
        int[] steps = {0};
        helper.onEachTick(() -> {
            if (wanda.level() == helper.getLevel() && steps[0]++ < 30) {
                wanda.setPos(wanda.position().add(ahead.scale(0.2)));
            }
        });
        helper.succeedWhen(() -> check(MadeUniverses.inOwn(wanda), "she walks into it and is in the universe she made"));
    }
}
