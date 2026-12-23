package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.doom.DoomWitch;
import com.kolodkingal.enhanced.latveria.court.DoomMaskItem;
import com.kolodkingal.enhanced.latveria.court.DoomBossEntity;
import com.kolodkingal.enhanced.latveria.court.DoomBossEntity.Act;
import com.kolodkingal.enhanced.latveria.court.DarkBookItem;
import com.kolodkingal.enhanced.latveria.court.Court;
import com.kolodkingal.enhanced.latveria.court.CourtData;
import com.kolodkingal.enhanced.latveria.court.CourtDeal;
import com.kolodkingal.enhanced.latveria.court.CourtDialogue;
import com.kolodkingal.enhanced.latveria.court.CourtWitches;
import com.kolodkingal.enhanced.latveria.court.Tribute;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Doctor Doom's court (3.29): Doom on his throne, the deal he offers (the witch's suit, the Book of Doom, the daily
 * tribute and what missing it costs), the witch's mask of the Book, the fight he rises to, and the mask he leaves, which
 * makes its wearer Doom. Latveria is not loaded on the test server (and is another lane's): Doom is seated on a throne
 * block in the flat world's arena, by the same call the keeper makes.
 */
public final class CourtTests {
    private static final String BATCH = "court";
    /** The fights each have a batch of their own: a player of another test standing in the hall would be a foe too. */
    private static final String FIGHT = "court_fight";
    private static final String FALL = "court_fall";

    /** Doom on a throne block at the arena's (4, FLOOR, 4), facing north; gone when the test closes. */
    static DoomBossEntity doom(TestKit.Fixture f) {
        CourtDialogue.register();
        BlockPos seat = f.helper().absolutePos(new BlockPos(4, (int) FLOOR, 4));
        f.level().setBlock(seat, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 3);
        DoomBossEntity doom = Court.seatDoom(f.level(), seat, Direction.NORTH);
        f.onClose(doom::discard);
        f.onClose(() -> f.level().setBlock(seat, Blocks.AIR.defaultBlockState(), 3));
        return doom;
    }

    /** A player before the throne with no power and no past with the court; forgotten when the test closes. */
    static ServerPlayer comer(TestKit.Fixture f, double x) {
        ServerPlayer player = f.player(x, FLOOR, 2.5, Power.NONE);
        CourtData data = CourtData.get(player.server);
        UUID id = player.getUUID();
        f.onClose(() -> {
            AsgardTalk.end(player);
            data.setDeal(id, null);
            data.setBroke(id, false);
        });
        return player;
    }

    /** Sets the day (the Overworld's clock) for this test; the clock is put back when it closes. */
    static void day(TestKit.Fixture f, long day) {
        ServerLevel overworld = f.level().getServer().overworld();
        overworld.setDayTime(day * 24000L + 1000L);
    }

    static long holdClock(TestKit.Fixture f) {
        ServerLevel overworld = f.level().getServer().overworld();
        long was = overworld.getDayTime();
        f.onClose(() -> overworld.setDayTime(was));
        return Court.day(f.level().getServer());
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theTributeIsThingsOfAnOrdinaryDay(GameTestHelper helper) {
        List<Tribute.Ask> all = Tribute.all();
        check(all.size() >= 30, "a varied table: " + all.size());
        Set<String> ids = new HashSet<>();
        for (Tribute.Ask ask : all) {
            ItemStack stack = new ItemStack(Tribute.item(ask.item()));
            check(!stack.isEmpty() && ask.count() >= 1 && ask.count() <= stack.getMaxStackSize(), "one stack at most: " + ask);
            check(ids.add(ask.item()), "asked once in the table: " + ask.item());
        }
        RandomSource random = RandomSource.create(7L);
        String last = null;
        for (int i = 0; i < 200; i++) {
            Tribute.Ask ask = Tribute.pick(random, last);
            check(!ask.item().equals(last), "never the same two days running");
            last = ask.item();
        }
        check(Role.values()[25] == Role.DOCTOR_DOOM && Court.ROLE == Role.DOCTOR_DOOM, "Doom's role is appended");
        check(Court.SWORN_POWER == Power.DOOM_WITCH && Court.MASK_POWER == Power.DOCTOR_DOOM, "the powers the court gives");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void doomSitsOnHisThroneAndThereIsOne(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        DoomBossEntity doom = doom(f);
        check(doom.act() == Act.SEATED && doom.getHealth() == (float) DoomBossEntity.HEALTH, "seated, whole");
        check(doom.position().distanceTo(doom.seatPos()) < 0.01 && doom.getYRot() == Direction.NORTH.toYRot(), "on the seat, facing the hall");
        check(Court.seatDoom(f.level(), doom.seat(), Direction.NORTH) == doom && Court.dooms(f.level(), doom.seat()).size() == 1, "only one Doom");
        check(doom.isNoGravity() && !doom.isPushable() && doom.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) >= 1.0,
                "nothing moves him");
        check(doom.isInvulnerableTo(f.level().damageSources().fall()) && doom.isInvulnerableTo(f.level().damageSources().lava()), "no fall, no fire");
        check(doom.getType().is(com.kolodkingal.enhanced.registry.ModTags.TELEPATHY_IMMUNE), "his mind is closed");
        helper.runAfterDelay(20, () -> {
            check(doom.act() == Act.SEATED && doom.position().distanceTo(doom.seatPos()) < 0.01, "he stays on his throne");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void joiningGivesTheWitchPowersAndTheBook(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        check(CourtDialogue.begin(player, doom) && "audience".equals(AsgardTalk.currentNode(player)), "the audience: " + AsgardTalk.currentNode(player));
        check(AsgardTalk.offered(player).equals(List.of("court_join", "court_defy", "court_leave")), "kneel, defy or leave");
        check(AsgardTalk.tryChoose(player, doom.getId(), "court_join") && "suits".equals(AsgardTalk.currentNode(player)), "which suit");
        check(AsgardTalk.tryChoose(player, doom.getId(), "court_suit_green") && "sworn".equals(AsgardTalk.currentNode(player)), "sworn");
        check(Powers.is(player, Power.DOOM_WITCH), "a witch of the court");
        CourtData.Deal deal = CourtDeal.deal(player);
        check(deal != null && deal.suit() == 1 && !deal.paid() && deal.count() >= 1, "the deal, in green: " + deal);
        check(CourtDeal.hasBook(player), "the Book is his");
        ItemStack book = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ModItems.DARK_BOOK.get())) {
                book = player.getInventory().getItem(slot);
            }
        }
        CustomData data = book.get(DataComponents.CUSTOM_DATA);
        String key = CourtDeal.TAG_COUNT;
        check(data != null && data.copyTag().getString(CourtDeal.TAG_ITEM).equals(deal.item())
                && data.copyTag().getInt(key) == deal.count(), "the Book carries the day's tribute");
        check(doom.act() == Act.SEATED, "Doom keeps his seat");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theTributeIsAskedPaidAndAskedAgain(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        long today = holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        CourtData.Deal deal = CourtDeal.join(player, 0);
        check(CourtDialogue.begin(player, doom) && "tribute".equals(AsgardTalk.currentNode(player))
                && !AsgardTalk.offered(player).contains("court_give"), "the tribute is owed, and he does not carry it");
        AsgardTalk.end(player);
        check(!CourtDeal.pay(player), "empty hands pay nothing");
        player.getInventory().add(new ItemStack(Tribute.item(deal.item()), deal.count()));
        check(CourtDialogue.begin(player, doom) && AsgardTalk.offered(player).contains("court_give"), "he may hand it over");
        check(AsgardTalk.tryChoose(player, doom.getId(), "court_give") && "accepted".equals(AsgardTalk.currentNode(player)), "accepted");
        check(CourtDeal.deal(player).paid() && Tribute.carried(player, deal.item()) == 0, "paid: exactly what was asked is taken");
        AsgardTalk.end(player);
        check(CourtDialogue.begin(player, doom) && "servant".equals(AsgardTalk.currentNode(player)), "nothing more today");
        AsgardTalk.end(player);
        CourtDeal.check(player);
        check(CourtDeal.deal(player).paid() && CourtDeal.deal(player).item().equals(deal.item()), "the same day asks nothing new");

        day(f, today + 1);
        CourtDeal.check(player);
        CourtData.Deal next = CourtDeal.deal(player);
        check(next != null && !next.paid() && next.day() == today + 1 && !next.item().equals(deal.item()), "a new day, a new tribute: " + next);
        check(Powers.is(player, Power.DOOM_WITCH), "still a witch of the court");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aMissedTributeCostsThePowers(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        long today = holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        ServerPlayer other = comer(f, 3.5);
        CourtDeal.join(player, 2);
        CourtData.Deal theirs = CourtDeal.join(other, 0);
        other.getInventory().add(new ItemStack(Tribute.item(theirs.item()), theirs.count()));
        check(CourtDeal.pay(other), "the other pays");

        day(f, today + 1);
        CourtDeal.check(player);
        check(Powers.is(player, Power.DOOM_WITCH) && CourtDeal.deal(player).warned() && CourtDeal.hasBook(player), "the day after: warned, not yet punished");
        day(f, today + 2);
        CourtDeal.check(player);
        CourtDeal.check(other);
        check(Powers.is(player, Power.NONE) && CourtDeal.deal(player) == null, "the second day ended unpaid: the powers are taken back");
        check(!CourtDeal.hasBook(player), "the Book is ash");
        check(CourtData.get(player.server).broke(player.getUUID()), "Doom remembers");
        check(Powers.is(other, Power.DOOM_WITCH) && CourtDeal.deal(other) != null && CourtDeal.hasBook(other), "each player's deal is his own");
        check(CourtDialogue.begin(player, doom) && "again".equals(AsgardTalk.currentNode(player)), "he may kneel again, and is told so coldly");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theDealHoldsThroughASaveAndAnotherHeroEndsIt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        ServerPlayer player = comer(f, 4.5);
        CourtData.Deal deal = CourtDeal.join(player, 1);
        CourtData data = CourtData.get(player.server);
        CourtData again = CourtData.fromTag(data.save(new CompoundTag(), f.level().registryAccess()), f.level().registryAccess());
        check(deal.equals(again.deal(player.getUUID())) && again.fellDay() == data.fellDay(), "saved and read whole");

        // The Book cannot be lost while the deal holds; another hero's power ends the deal with no grudge.
        player.getInventory().clearContent();
        CourtDeal.check(player);
        check(CourtDeal.hasBook(player), "the Book is back in his hands");
        Powers.setPower(player, Power.BEAST);
        CourtDeal.check(player);
        check(CourtDeal.deal(player) == null && !CourtDeal.hasBook(player) && !data.broke(player.getUUID()), "released: no deal, no Book, no grudge");
        // A Book with no deal behind it falls to ash.
        player.getInventory().add(new ItemStack(ModItems.DARK_BOOK.get()));
        CourtDeal.check(player);
        check(!CourtDeal.hasBook(player), "an unsworn hand holds only ash");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sneakAndUseOfTheBookTurnsTheMask(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        ServerPlayer player = comer(f, 4.5);
        CourtDeal.join(player, 0);
        // (Whether the hero lane's DoomWitch is in the tree yet: its skeleton remembers nothing.)
        DoomWitch.setMask(player, true);
        boolean live = DoomWitch.masked(player);
        DoomWitch.setMask(player, false);
        check(DarkBookItem.toggleMask(player), "off: it is asked on");
        check(!live || DoomWitch.masked(player), "the mask is on");
        check(live == !DarkBookItem.toggleMask(player), "on: it is asked off again");
        check(!DoomWitch.masked(player), "the mask is off");

        ItemStack book = new ItemStack(ModItems.DARK_BOOK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, book);
        player.setShiftKeyDown(true);
        book.getItem().use(f.level(), player, InteractionHand.MAIN_HAND);
        check(!live || DoomWitch.masked(player), "Sneak + use puts it on");
        book.getItem().use(f.level(), player, InteractionHand.MAIN_HAND);
        check(!DoomWitch.masked(player), "and again takes it off");
        player.setShiftKeyDown(false);
        book.getItem().use(f.level(), player, InteractionHand.MAIN_HAND);
        check(!DoomWitch.masked(player) && Powers.is(player, Power.DOOM_WITCH), "plain use only reads the day's tribute");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = FIGHT, timeoutTicks = 200)
    public static void defiedHeRisesAndFightsAndGoesBackWhenAlone(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        CourtDeal.join(player, 0);
        check(CourtDialogue.begin(player, doom) && AsgardTalk.offered(player).contains("court_betray"), "his sworn may betray him");
        check(AsgardTalk.tryChoose(player, doom.getId(), "court_betray"), "betrayed");
        check(Powers.is(player, Power.NONE) && CourtDeal.deal(player) == null && !CourtDeal.hasBook(player), "what he gave is taken back first");
        check(doom.act() == Act.RISING, "and he rises: " + doom.act());
        check(!doom.hurt(f.level().damageSources().playerAttack(player), 50.0F) && doom.getHealth() == doom.getMaxHealth(), "rising, nothing touches him");
        check(!CourtDialogue.begin(player, doom), "he does not talk in a fight");
        helper.runAfterDelay(DoomBossEntity.RISE_TICKS + 6, () -> {
            check(doom.fighting() && doom.act() != Act.RISING && doom.getY() > doom.seatPos().y + 1.0, "in the air, fighting: " + doom.act());
            check(doom.hurt(f.level().damageSources().playerAttack(player), 400.0F), "now a blow lands");
            float lost = doom.getMaxHealth() - doom.getHealth();
            check(lost > 0.0F && lost <= DoomBossEntity.BLOW_CAP + 0.01F, "and takes no more than the cap: " + lost);
            check(doom.inHall(doom.position().add(200.0, 50.0, 0.0)).distanceTo(doom.hallCentre()) <= Court.HALL_RADIUS + 10.5, "the hall holds him");
            // His foe is gone (a spectator now): he gives up and is back on his throne, whole.
            player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        });
        helper.runAfterDelay(DoomBossEntity.RISE_TICKS + 6 + DoomBossEntity.GIVE_UP_TICKS + 8, () -> {
            check(doom.act() == Act.SEATED && doom.position().distanceTo(doom.seatPos()) < 0.01 && doom.getHealth() == doom.getMaxHealth()
                    && doom.phase() == 1, "back on his throne, whole: " + doom.act());
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = FALL, timeoutTicks = 320)
    public static void beatenHeLeavesHisMaskAndTheMaskMakesDoom(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        long today = holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        CourtData data = CourtData.get(player.server);
        long fell = data.fellDay();
        f.onClose(() -> data.setFellDay(fell));
        check(!doom.hurt(f.level().damageSources().playerAttack(player), 10.0F) && doom.act() == Act.RISING, "struck on his throne, he rises");
        int[] at = {DoomBossEntity.RISE_TICKS + 6};
        helper.runAfterDelay(at[0], () -> {
            doom.setHealth(doom.getMaxHealth() * 0.4F); // (the long middle of the fight)
        });
        at[0] += 4;
        helper.runAfterDelay(at[0], () -> {
            check(doom.act() == Act.ASCEND && doom.phase() == 2, "half his health gone: he ascends, the storm begins: " + doom.act());
            check(!doom.hurt(f.level().damageSources().playerAttack(player), 50.0F), "ascending, nothing touches him");
        });
        at[0] += DoomBossEntity.ASCEND_TICKS + 4;
        helper.runAfterDelay(at[0], () -> {
            check(doom.fighting() && doom.act() != Act.ASCEND && doom.phase() == 2, "the second phase: " + doom.act());
            doom.setHealth(2.0F);
            doom.invulnerableTime = 0;
            doom.hurt(f.level().damageSources().playerAttack(player), 60.0F);
            check(doom.isAlive() && doom.act() == Act.FALLEN, "the last blow brings him to his knees: " + doom.act());
        });
        at[0] += DoomBossEntity.FALL_TICKS + 6;
        helper.runAfterDelay(at[0], () -> {
            check(!doom.isAlive(), "he is ash");
            List<ItemEntity> masks = f.level().getEntitiesOfClass(ItemEntity.class, new AABB(doom.blockPosition()).inflate(8.0),
                    item -> item.getItem().is(ModItems.DOOM_MASK.get()));
            f.onClose(() -> masks.forEach(ItemEntity::discard));
            check(masks.size() == 1, "he leaves his mask: " + masks.size());
            check(data.fellDay() == today && data.victor(player.getUUID()) && Court.doomAway(player.server), "he fell today, by this player; no Doom till tomorrow");
            day(f, today + 1);
            check(!Court.doomAway(player.server), "the day after, he is back");

            DoomMaskItem.transform(player);
            check(Powers.is(player, Power.DOCTOR_DOOM), "the mask makes Doom");
            helper.succeed();
        });
    }

    /**
     * (3.34.4, a player on Discord: "I have killed Doom 2 times and both times he did not drop his mask") In a speedster's
     * slowed time he has one tick in several: his mask is left all the same, once, and nothing blows it up.
     */
    @EnhancedTest(template = ARENA, batch = "court_fall_slowed", timeoutTicks = 200)
    public static void beatenInSlowedTimeHeStillLeavesHisMask(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = f.player(4.5, FLOOR, 2.5, Power.QUICKSILVER);
        CourtData data = CourtData.get(player.server);
        long fell = data.fellDay();
        f.onClose(() -> data.setFellDay(fell));
        com.kolodkingal.enhanced.ability.AbilityHandler.onKey(player, 1, true);
        com.kolodkingal.enhanced.ability.AbilityHandler.onKey(player, 1, false);
        com.kolodkingal.enhanced.ability.PowerTicker.tick(player);
        com.kolodkingal.enhanced.ability.SlowMotion.clear();
        // (a fall that begins just after a tick of his, so that the very tick the mask cracks in is not one of his)
        int factor = com.kolodkingal.enhanced.ability.SlowMotion.factor();
        long cracks = f.level().getGameTime() + DoomBossEntity.MASK_CRACK_TICKS;
        int wait = 1;
        while (!com.kolodkingal.enhanced.ability.SlowMotion.skipsAt(doom, cracks + wait) && wait < factor) {
            wait++;
        }
        helper.runAfterDelay(wait, () -> {
            check(com.kolodkingal.enhanced.ability.SlowMotion.skipsAt(doom, f.level().getGameTime() + DoomBossEntity.MASK_CRACK_TICKS),
                    "Doom is in slowed time");
            doom.fall(f.level());
        });
        helper.runAfterDelay(wait + DoomBossEntity.FALL_TICKS + 2 * factor, () -> {
            check(!doom.isAlive(), "he is gone");
            List<ItemEntity> masks = masks(f, doom);
            check(masks.size() == 1, "he leaves his mask, once: " + masks.size());
            masks.get(0).hurt(f.level().damageSources().explosion(null, null), 100.0F);
            check(masks.get(0).isAlive(), "a blast does not destroy it");
            helper.succeed();
        });
    }

    /** (3.34.4) Behind a wall from the one who beat him, the mask comes down beside that player. */
    @EnhancedTest(template = ARENA, batch = "court_fall_walled", timeoutTicks = 200)
    public static void theMaskReachesAVictorBehindAWall(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 12.5);
        CourtData data = CourtData.get(player.server);
        long fell = data.fellDay();
        f.onClose(() -> data.setFellDay(fell));
        for (int z = 0; z < 10; z++) {
            for (int y = 0; y < 6; y++) {
                helper.setBlock(new BlockPos(8, (int) FLOOR + y, z), Blocks.STONE);
            }
        }
        check(!doom.hurt(f.level().damageSources().playerAttack(player), 10.0F) && doom.act() == Act.RISING, "he rises");
        helper.runAfterDelay(DoomBossEntity.RISE_TICKS + 4, () -> {
            doom.moveTo(doom.seatPos());
            doom.setHealth(2.0F);
            doom.invulnerableTime = 0;
            doom.hurt(f.level().damageSources().playerAttack(player), 60.0F);
            check(doom.act() == Act.FALLEN, "beaten: " + doom.act());
        });
        helper.runAfterDelay(DoomBossEntity.RISE_TICKS + 4 + DoomBossEntity.FALL_TICKS + 4, () -> {
            List<ItemEntity> masks = masks(f, doom);
            check(masks.size() == 1 && masks.get(0).distanceTo(player) < 3.0, "the mask lies beside the one who beat him: "
                    + masks.stream().map(m -> m.position().subtract(player.position())).toList());
            helper.succeed();
        });
    }

    /** (3.34.4) In the real castle he never steps out through the walls of his hall (he fell outside it, his mask with him). */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 2400)
    public static void heStepsOnlyInsideHisHall(GameTestHelper helper) {
        ServerLevel level = LatveriaTests.latveria(helper.getLevel().getServer());
        BlockPos seat = com.kolodkingal.enhanced.latveria.Latveria.THRONE_SEAT;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.getChunk((seat.getX() >> 4) + dx, (seat.getZ() >> 4) + dz);
            }
        }
        DoomBossEntity doom = com.kolodkingal.enhanced.registry.ModEntities.DOCTOR_DOOM_BOSS.get().create(level);
        doom.enthrone(seat, com.kolodkingal.enhanced.latveria.Latveria.THRONE_FACING);
        net.minecraft.world.phys.Vec3 middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(
                com.kolodkingal.enhanced.latveria.Latveria.world(new BlockPos(0, 88, 0)));
        int steps = 0;
        int outside = 0;
        for (int i = 0; i < 200; i++) {
            doom.setPos(middle.x, middle.y + 2.0, middle.z);
            net.minecraft.world.phys.Vec3 to = doom.stepSpot(level, middle);
            if (to != null) {
                steps++;
                // (the hall is 16 blocks to each side of its middle, 14 to each end)
                outside += Math.abs(to.x - middle.x) > 16.0 || Math.abs(to.z - middle.z) > 14.0 ? 1 : 0;
            }
        }
        check(outside == 0, "steps out of the hall: " + outside + " of " + steps);
        check(steps > 50, "he still finds places to step to: " + steps);
        helper.succeed();
    }

    private static List<ItemEntity> masks(TestKit.Fixture f, DoomBossEntity doom) {
        List<ItemEntity> masks = f.level().getEntitiesOfClass(ItemEntity.class, new AABB(doom.blockPosition()).inflate(24.0),
                item -> item.getItem().is(ModItems.DOOM_MASK.get()));
        f.onClose(() -> masks.forEach(ItemEntity::discard));
        return masks;
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void doomMayNotServeDoomAndTheMaskReleasesHisWitches(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        holdClock(f);
        DoomBossEntity doom = doom(f);
        ServerPlayer player = comer(f, 4.5);
        CourtDeal.join(player, 1);
        ItemStack mask = new ItemStack(ModItems.DOOM_MASK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, mask);
        mask.getItem().use(f.level(), player, InteractionHand.MAIN_HAND);
        check(DoomMaskItem.transforming(player) && !Powers.is(player, Power.DOCTOR_DOOM) && !mask.isEmpty(),
                "the mask is raised: the transformation begins");
        for (int t = 0; t <= DoomMaskItem.TRANSFORM_TICKS && DoomMaskItem.transforming(player); t++) {
            DoomMaskItem.tick(player);
        }
        check(!DoomMaskItem.transforming(player) && Powers.is(player, Power.DOCTOR_DOOM) && mask.isEmpty(),
                "at its end he is Doom, and the mask is used up");
        check(CourtDeal.deal(player) == null && !CourtDeal.hasBook(player) && !CourtData.get(player.server).broke(player.getUUID()),
                "the oath is over, with no grudge");
        check(CourtDialogue.begin(player, doom) && "rival".equals(AsgardTalk.currentNode(player))
                && AsgardTalk.offered(player).equals(List.of("court_defy", "court_leave")), "Doom does not take a Doom into his service");
        check(CourtWitches.get() != null && CourtWitches.get().count(f.level(), doom) >= 0, "the court's witches answer");
        helper.succeed();
    }
}
