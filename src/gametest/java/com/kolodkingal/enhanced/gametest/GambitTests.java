package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.config.PhoenixConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.gambit.ChargeSize;
import com.kolodkingal.enhanced.gambit.ChargedItemEntity;
import com.kolodkingal.enhanced.gambit.GambitAbilities;
import com.kolodkingal.enhanced.gambit.GambitStaff;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Gambit (3.31): the charge and the throw of a card, a sword and a block; the staff, its guard and its charge; the charged
 * touch on a creature and a wall; his body, and half the time in a telepath's grip. Server-safe.
 */
public final class GambitTests {
    private static final String BATCH = "gambit";
    private static final int GROUND = (int) Math.floor(FLOOR);

    private static ServerPlayer gambit(TestKit.Fixture f, double x, double z) {
        ServerPlayer remy = f.player(x, FLOOR, z, Power.GAMBIT);
        f.onClose(() -> HeroLifecycle.onLogout(remy));
        remy.doTick();
        remy.setHealth(remy.getMaxHealth());
        return remy;
    }

    private static List<ItemEntity> fallen(ServerPlayer near) {
        return near.serverLevel().getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(12.0));
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theChargeTakesLongerForBiggerThings(GameTestHelper helper) {
        ItemStack card = new ItemStack(ModItems.PLAYING_CARD.get());
        check(ChargeSize.of(card) == ChargeSize.CARD && ChargeSize.CARD.ticks < 10, "a card: under half a second");
        check(ChargeSize.of(new ItemStack(Items.IRON_SWORD)) == ChargeSize.TOOL
                && ChargeSize.of(new ItemStack(Items.IRON_AXE)) == ChargeSize.TOOL && ChargeSize.TOOL.ticks == 20, "a sword, an axe: one second");
        check(ChargeSize.of(new ItemStack(Items.STONE)) == ChargeSize.BLOCK && ChargeSize.BLOCK.ticks == 40, "a block: two seconds");
        check(ChargeSize.of(new ItemStack(Items.APPLE)) == ChargeSize.SMALL && ChargeSize.of(new ItemStack(Items.TORCH)) == ChargeSize.SMALL,
                "an apple and a torch are small");
        ChargeSize[] all = ChargeSize.values();
        for (int i = 1; i < all.length; i++) {
            check(all[i].ticks > all[i - 1].ticks && all[i].radius > all[i - 1].radius && all[i].damage > all[i - 1].damage,
                    all[i] + ": longer to charge, a bigger blast than " + all[i - 1]);
        }
        check(HeroAbility.of(Power.GAMBIT).size() == 5 && !Power.GAMBIT.canFly(), "four keys and his body, no flight");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aCardIsThrownAndExplodes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 8.5, 5.5);
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PLAYING_CARD.get(), 3));
        TestKit.lookAt(remy, husk);
        WolverineTests.press(remy, 1, false);
        check(GambitAbilities.charging(remy), "the card charges");
        WolverineTests.step(helper, 18, () -> {
            check(remy.getMainHandItem().getCount() == 2, "one card is gone: " + remy.getMainHandItem());
            check(husk.getHealth() < 200.0F - 5.0F, "and it exploded on the husk: " + husk.getHealth());
            check(remy.getHealth() == remy.getMaxHealth(), "his own blast does not hurt him");
            helper.succeed();
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void heldRThrowsCardAfterCard(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 2.5, 5.5);
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PLAYING_CARD.get(), 10));
        TestKit.look(remy, -90.0F, 0.0F);
        AbilityHandler.onKey(remy, 1, true);
        WolverineTests.step(helper, 34, () -> {
            AbilityHandler.onKey(remy, 1, false);
            int left = remy.getMainHandItem().getCount();
            check(left <= 7 && left >= 5, "about four cards in 34 ticks: " + left + " left of 10");
            helper.succeed();
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aSwordIsHeldToAimAndFallsWhereItStruck(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        TestKit.lookAt(remy, husk);
        AbilityHandler.onKey(remy, 1, true);
        WolverineTests.step(helper, 30, () -> {
            check(!remy.getMainHandItem().isEmpty(), "full, and held to aim: still in his hand");
            AbilityHandler.onKey(remy, 1, false);
            WolverineTests.step(helper, 14, () -> {
                check(remy.getMainHandItem().isEmpty(), "thrown");
                check(husk.getHealth() < 200.0F - 9.0F, "a bigger blast than a card's: " + husk.getHealth());
                List<ItemEntity> swords = fallen(remy).stream().filter(e -> e.getItem().is(Items.IRON_SWORD)).toList();
                check(swords.size() == 1 && swords.get(0).getItem().getDamageValue() > 0, "the sword lies there, a little worn: " + swords);
                helper.succeed();
            }, remy);
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aBlockTakesTwoSecondsAndBreaksTheWall(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 2.5, 5.5);
        wall(helper, 9);
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 2));
        TestKit.lookAt(remy, helper.absoluteVec(new Vec3(9.0, GROUND + 1.5, 5.5)));
        WolverineTests.press(remy, 1, false);
        WolverineTests.step(helper, 30, () -> {
            check(remy.getMainHandItem().getCount() == 2, "not yet, after a second and a half");
            WolverineTests.step(helper, 25, () -> {
                check(remy.getMainHandItem().getCount() == 1, "thrown after two seconds");
                check(helper.getBlockState(new BlockPos(9, GROUND + 1, 5)).isAir(), "the wall is broken where it struck");
                helper.succeed();
            }, remy);
        }, remy);
    }

    private static void wall(GameTestHelper helper, int x) {
        for (int y = 0; y < 4; y++) {
            for (int z = 3; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, GROUND + y, z), Blocks.STONE);
            }
        }
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void anotherThingInHisHandEndsTheCharge(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 2.5, 5.5);
        WolverineTests.press(remy, 1, false);
        check(!GambitAbilities.charging(remy), "nothing in his hand, nothing to charge");
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        WolverineTests.press(remy, 1, false);
        WolverineTests.step(helper, 10, () -> {
            remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
            WolverineTests.step(helper, 40, () -> {
                check(remy.getMainHandItem().is(Items.APPLE), "the apple is not thrown in its place");
                check(remy.serverLevel().getEntitiesOfClass(ChargedItemEntity.class, remy.getBoundingBox().inflate(12)).isEmpty(), "nothing flies");
                helper.succeed();
            }, remy);
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theStaffComesGuardsAndGoes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 5.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 7.5, 5.5);
        remy.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
        WolverineTests.press(remy, 2, false);
        check(remy.getMainHandItem().is(ModItems.GAMBIT_STAFF.get()), "G: the staff is in his hand");
        check(remy.getInventory().contains(new ItemStack(Items.APPLE)), "and what he held is in his pack");
        TestKit.clearSpawnInvulnerability(remy);
        TestKit.lookAt(remy, husk);
        float open = blow(remy, husk);
        remy.startUsingItem(InteractionHand.MAIN_HAND);
        float guarded = blow(remy, husk);
        check(open > 0.0F && guarded < open * 0.6F, "the guard cuts the blow: " + open + " to " + guarded);
        TestKit.look(remy, 90.0F, 0.0F);
        check(blow(remy, husk) > guarded, "not from behind");
        remy.stopUsingItem();
        WolverineTests.press(remy, 4, false);
        check(GambitStaff.isCharged(remy.getMainHandItem()), "B: the staff is charged");
        TestKit.lookAt(remy, husk);
        remy.startUsingItem(InteractionHand.MAIN_HAND);
        check(blow(remy, husk) == 0.0F, "the charged guard stops it all");
        remy.stopUsingItem();
        TestKit.chargeAttack(remy);
        float before = husk.getHealth();
        remy.attack(husk);
        check(before - husk.getHealth() > 12.0F, "a charged blow is strong: " + (before - husk.getHealth()));
        WolverineTests.press(remy, 2, false);
        check(!GambitStaff.isStaff(remy.getMainHandItem()), "G again: it is gone");
        remy.drop(new ItemStack(ModItems.GAMBIT_STAFF.get()), false);
        check(fallen(remy).stream().noneMatch(e -> GambitStaff.isStaff(e.getItem())), "and it never lies in the world");
        helper.succeed();
    }

    private static float blow(ServerPlayer remy, Husk husk) {
        remy.setHealth(remy.getMaxHealth());
        remy.invulnerableTime = 0;
        remy.hurt(husk.damageSources().mobAttack(husk), 10.0F);
        return remy.getMaxHealth() - remy.getHealth();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hisTouchBlowsUpACreature(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 5.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 7.5, 5.5);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        TestKit.lookAt(remy, husk);
        WolverineTests.press(remy, 3, false);
        check(husk.getHealth() == 200.0F, "not at once");
        double x = husk.getX();
        WolverineTests.step(helper, 14, () -> {
            check(husk.getHealth() < 190.0F, "it exploded: " + husk.getHealth());
            check(husk.getX() > x + 0.3 || husk.getDeltaMovement().x > 0.1, "and is thrown back");
            helper.succeed();
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hisTouchBringsDownAWallAfterThreeSeconds(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 5.5, 5.5);
        wall(helper, 8);
        TestKit.lookAt(remy, helper.absoluteVec(new Vec3(8.0, GROUND + 1.5, 5.5)));
        WolverineTests.press(remy, 3, false);
        WolverineTests.step(helper, 50, () -> {
            check(!helper.getBlockState(new BlockPos(8, GROUND + 1, 5)).isAir(), "it still stands");
            WolverineTests.step(helper, 14, () -> {
                check(helper.getBlockState(new BlockPos(8, GROUND + 1, 5)).isAir()
                        && helper.getBlockState(new BlockPos(8, GROUND + 2, 4)).isAir(), "the wall round it is gone");
                helper.succeed();
            }, remy);
        }, remy);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void hisBodyIsArmouredQuickAndHardToHold(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer remy = gambit(f, 5.5, 5.5);
        check(remy.getArmorValue() == 11, "a full suit of gold: " + remy.getArmorValue());
        double speed = remy.getAttributeValue(Attributes.MOVEMENT_SPEED);
        check(speed > 0.105 && speed < 0.115, "a little faster: " + speed);
        check(GambitAbilities.telepathTicks(remy, 100) == 50 && GambitAbilities.telepathTicks(remy, Integer.MAX_VALUE) == 200,
                "a telepath holds him half the time, and never without end");
        ServerPlayer other = f.player(3.5, FLOOR, 3.5, Power.BEAST);
        check(GambitAbilities.telepathTicks(other, 100) == 100, "and another for all of it");
        remy.setHealth(10.0F);
        WolverineTests.step(helper, 105, () -> {
            check(remy.getHealth() >= 12.0F, "he heals: " + remy.getHealth());
            helper.succeed();
        }, remy);
    }

    /** Jean's Psionic Field, the real thing: Gambit is held half as long as the one beside him. */
    @EnhancedTest(template = ARENA, batch = "solo_gambit_in_jeans_field")
    public static void jeansFieldHoldsHimHalfAsLong(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.config(PhoenixConfig.PSIONIC_RADIUS, 8);
        f.config(PhoenixConfig.PSIONIC_TICKS, 60);
        ServerPlayer jean = PhoenixTests.jean(f, 5.5, 5.5);
        ServerPlayer remy = gambit(f, 8.5, 5.5);
        ServerPlayer other = f.player(5.5, FLOOR, 8.5, Power.BEAST);
        f.pvp(true);
        PhoenixTests.sneakPress(jean, 4);
        MobEffectInstance his = remy.getEffect(ModEffects.SPELLBOUND);
        MobEffectInstance theirs = other.getEffect(ModEffects.SPELLBOUND);
        check(theirs != null && theirs.getDuration() == 60, "another is held for all of it: " + theirs);
        check(his != null && his.getDuration() == 30, "and he for half: " + his);
        helper.succeed();
    }

    /** 1 paper = 64 cards (the recipe is there, and gives a full stack). */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void onePaperMakesSixtyFourCards(GameTestHelper helper) {
        var recipe = helper.getLevel().getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(new ItemStack(Items.PAPER))), helper.getLevel());
        check(recipe.isPresent(), "a paper alone crafts something");
        ItemStack made = recipe.get().value().assemble(net.minecraft.world.item.crafting.CraftingInput.of(1, 1, List.of(new ItemStack(Items.PAPER))),
                helper.getLevel().registryAccess());
        check(made.is(ModItems.PLAYING_CARD.get()) && made.getCount() == 64, "64 playing cards: " + made);
        helper.succeed();
    }
}
