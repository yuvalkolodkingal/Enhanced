package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.MindLink;
import com.kolodkingal.enhanced.ability.PhoenixAbilities;
import com.kolodkingal.enhanced.ability.PhoenixMatter;
import com.kolodkingal.enhanced.ability.PhoenixShield;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.config.PhoenixConfig;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * (3.19.2) Jean Grey made stronger: a bigger, stronger Phoenix Burst by default, her telekinesis orange, five times a
 * player's healing, fire and lava never hurt her, basic matter manipulation (Sneak + N) and a psionic force field
 * (Sneak + G).
 */
public final class JeanGreyTests {
    private static final String BATCH = "jean_grey";

    private JeanGreyTests() {
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herBurstIsBiggerAndStrongerByDefault(GameTestHelper helper) {
        check(PhoenixConfig.BURST_MAX_RADIUS.getDefault().equals(40) && PhoenixConfig.BURST_MIN_RADIUS.getDefault().equals(12),
                "a full Burst reaches 40 blocks (it was 24), a weak one 12 (it was 8)");
        check(PhoenixConfig.BURST_MAX_DAMAGE.getDefault().equals(60.0) && PhoenixConfig.BURST_MIN_DAMAGE.getDefault().equals(16.0),
                "a full Burst does 60 (it was 30)");
        check(Telekinesis.Mode.JEAN.color == PhoenixAbilities.TK_ORANGE, "her telekinesis is orange, not violet");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sheHealsFiveTimesAsFastAndFireNeverHurtsHer(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        jean.setHealth(4.0F);
        jean.getFoodData().setFoodLevel(10); // too hungry for a player's own healing
        float before = jean.getHealth();
        for (int i = 1; i <= PhoenixAbilities.REGEN_PERIOD * 4 + 1; i++) {
            helper.runAfterDelay(i, () -> PhoenixAbilities.tick(jean, Powers.get(jean)));
        }
        helper.runAfterDelay(PhoenixAbilities.REGEN_PERIOD * 4 + 2, () -> {
            check(jean.getHealth() >= before + 3.0F, "she healed at least 3 in 4 of her periods (20 ticks), a player 0: " + jean.getHealth());
            check(jean.hasEffect(MobEffects.FIRE_RESISTANCE), "she carries the game's fire resistance, unseen");
            float health = jean.getHealth();
            ServerLevel level = helper.getLevel();
            jean.hurt(level.damageSources().lava(), 6.0F);
            jean.hurt(level.damageSources().inFire(), 6.0F);
            check(jean.getHealth() == health, "lava and fire do nothing to her");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herForceFieldTakesBlowsAndIsDrawn(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        PhoenixTests.sneakPress(jean, 2);
        check(PhoenixShield.isUp(jean), "Sneak + G raises her force field");
        PhoenixAbilities.tick(jean, Powers.get(jean));
        check(Powers.get(jean).is(Live.PHOENIX_SHIELD), "and the clients are told to draw it");
        PhoenixTests.sneakPress(jean, 2);
        PhoenixTests.sneakPress(jean, 2);
        check(PhoenixShield.isUp(jean), "a field nothing touched goes down and up freely");
        float health = jean.getHealth();
        DamageSource blow = helper.getLevel().damageSources().generic();
        jean.hurt(blow, 10.0F);
        check(jean.getHealth() == health && PhoenixShield.left(jean) == 160.0F, "it takes a blow of 10 for her: " + PhoenixShield.left(jean));
        jean.hurt(blow, 10.0F);
        check(PhoenixShield.left(jean) == 160.0F, "the same blow again at once does not count, as on a body");
        jean.hurt(blow, 15.0F);
        check(PhoenixShield.left(jean) == 155.0F, "of a harder one only what is more: " + PhoenixShield.left(jean));
        DamageSource fall = helper.getLevel().damageSources().fall();
        check(PhoenixShield.filter(jean, fall, 10.0F) == 10.0F, "a fall is not stopped by it");
        PhoenixTests.sneakPress(jean, 2);
        check(!PhoenixShield.isUp(jean) && !PhoenixShield.guarded(jean), "Sneak + G again lowers it");
        PhoenixTests.sneakPress(jean, 2);
        check(!PhoenixShield.isUp(jean), "a worn one must recover first");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herForceFieldBreaksAt170AndRests20Seconds(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        PhoenixTests.sneakPress(jean, 2);
        DamageSource blow = helper.getLevel().damageSources().generic();
        for (int i = 1; i <= 16; i++) {
            jean.invulnerableTime = 0;
            jean.hurt(blow, 10.0F);
        }
        float health = jean.getHealth();
        check(PhoenixShield.guarded(jean) && health == jean.getMaxHealth(), "160 damage does not break it");
        jean.invulnerableTime = 0;
        check(PhoenixShield.filter(jean, blow, 14.0F) == 4.0F, "170 does, and the 4 that are left reach her");
        check(!PhoenixShield.isUp(jean) && !PhoenixShield.guarded(jean) && !Powers.get(jean).is(Live.PHOENIX_SHIELD), "it is gone");
        long wait = Powers.get(jean).cooldownUntil(2) - helper.getLevel().getGameTime();
        check(wait == 400, "20 seconds until the next: " + wait);
        PhoenixTests.sneakPress(jean, 2);
        check(!PhoenixShield.isUp(jean), "it cannot be raised meanwhile");
        Powers.get(jean).startCooldown(2, helper.getLevel().getGameTime(), 0);
        PhoenixTests.sneakPress(jean, 2);
        check(PhoenixShield.left(jean) == 170.0F, "after them it is whole again");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void arrowsItThrowsBackWearHerForceField(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        PhoenixTests.sneakPress(jean, 2);
        net.minecraft.world.entity.projectile.Snowball shot = new net.minecraft.world.entity.projectile.Snowball(helper.getLevel(),
                jean.getX() + 3.0, jean.getY() + 1.0, jean.getZ());
        shot.setDeltaMovement(-1.0, 0.0, 0.0);
        helper.getLevel().addFreshEntity(shot);
        f.onClose(shot::discard);
        PhoenixAbilities.tick(jean, Powers.get(jean));
        check(shot.getDeltaMovement().x > 0.0, "it flies back");
        check(PhoenixShield.left(jean) == 170.0F - PhoenixShield.SHOT_COST, "and that wore the field: " + PhoenixShield.left(jean));
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sheReshapesMatter(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        BlockPos sand = helper.absolutePos(new BlockPos(13, 2, 10));
        helper.getLevel().setBlockAndUpdate(sand, Blocks.SAND.defaultBlockState());
        TestKit.lookAt(jean, Vec3.atCenterOf(sand));
        PhoenixTests.sneakPress(jean, 5);
        check(helper.getLevel().getBlockState(sand).is(Blocks.GLASS), "Sneak + N with an empty hand turns sand to glass");
        check(!PhoenixAbilities.isCharging(jean), "and it charges no Burst");

        check(PhoenixMatter.heldShape(new ItemStack(Items.DIAMOND_BLOCK)) == null && PhoenixMatter.heldShape(new ItemStack(Items.IRON_ORE)) == null
                && PhoenixMatter.heldShape(new ItemStack(Items.CHEST)) == null, "nothing precious or holding things is made from nothing");
        check(PhoenixMatter.heldShape(new ItemStack(Items.OAK_PLANKS)) != null, "but planks are");
        helper.runAfterDelay(PhoenixMatter.COOLDOWN_TICKS + 1, () -> {
            jean.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS));
            TestKit.lookAt(jean, Vec3.atCenterOf(sand));
            PhoenixTests.sneakPress(jean, 5);
            check(helper.getLevel().getBlockState(sand).is(Blocks.OAK_PLANKS), "with planks in her hand the glass becomes planks");
            jean.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void matterManipulationIsWandasBuildMagicInOrangeWithNoLimit(GameTestHelper helper) {
        // (3.19.3) Her Matter Manipulation is the Scarlet Witch's Build Magic: her numbers, no meter, in Jean's orange.
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        com.kolodkingal.enhanced.build.Limits limits = com.kolodkingal.enhanced.build.Limits.of(jean);
        check(limits != null && limits.hero() == Power.SCARLET_WITCH, "she has the Scarlet Witch's Build Magic");
        check(!limits.limited(), "with no limit: no meter, no rank caps");
        check(limits.reach() == com.kolodkingal.enhanced.build.Limits.wanda(limits.world()).reach(), "the Scarlet Witch's reach");
        check(com.kolodkingal.enhanced.custom.AbilityColors.color(jean,
                com.kolodkingal.enhanced.custom.HeroAbility.WANDA_BUILD_MAGIC, 0) == PhoenixAbilities.TK_ORANGE, "in her orange");
        check(PhoenixMatter.builds(Powers.get(jean)), "Sneak + N switches it");
        com.kolodkingal.enhanced.build.BuildMagic.setMode(jean, true);
        check(com.kolodkingal.enhanced.build.BuildSession.of(jean.getUUID()).mode(), "build mode turns on for her");
        com.kolodkingal.enhanced.build.BuildMagic.setMode(jean, false);
        check(!com.kolodkingal.enhanced.build.BuildSession.of(jean.getUUID()).mode(), "and off");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herBodyIsArmouredLikeIronAndHealsFast(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 10.5, 10.5);
        PhoenixAbilities.tick(jean, Powers.get(jean));
        check(jean.getAttributeValue(Attributes.ARMOR) == 15.0 && jean.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0.0,
                "a full set of iron armour's protection, with nothing on: " + jean.getAttributeValue(Attributes.ARMOR));
        double perSecond = 20.0 / PhoenixAbilities.REGEN_PERIOD;
        check(perSecond == 2.5 * com.kolodkingal.enhanced.config.HealingConfig.REGEN_PER_SECOND.getDefault(),
                "two and a half times Deadpool's healing in a fight: " + perSecond);
        Powers.setPower(jean, Power.NONE);
        PowerTicker.tick(jean);
        check(jean.getAttributeValue(Attributes.ARMOR) < 1.0, "it goes with her power");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sheTakesABodyForAsLongAsSheLikes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 3.5, 10.5);
        f.onClose(() -> MindLink.end(jean.server, jean.getUUID(), MindLink.End.LET_GO));
        Husk husk = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(9.5, FLOOR, 10.5));
        TestKit.lookAt(jean, husk);
        PhoenixTests.press(jean, 4);
        check(PhoenixAbilities.isHost(husk) && !MindLink.isLinked(jean), "B: the husk is her host, as before");
        TestKit.lookAt(jean, husk);
        PhoenixTests.press(jean, 4);
        check(MindLink.isHost(husk) && MindLink.isLinked(jean), "B at her host: her mind is in its body");
        for (int i = 0; i < 5; i++) {
            PowerTicker.tick(jean);
        }
        check(Powers.get(jean).is(Live.PHOENIX_SHIELD), "her own body wears her force field meanwhile");
        float health = jean.getHealth();
        jean.hurt(helper.getLevel().damageSources().generic(), 10.0F);
        check(MindLink.isLinked(jean), "a blow to her body does not bring her back, and there is no time limit");
        check(jean.getHealth() == health, "the field took the blow: " + (health - jean.getHealth()));
        PhoenixTests.press(jean, 4);
        check(!MindLink.isLinked(jean) && !MindLink.isHost(husk), "B again: she is back");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void wandaBillyAndSpiderManAreImmune(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer jean = PhoenixTests.jean(f, 3.5, 10.5);
        f.onClose(() -> MindLink.end(jean.server, jean.getUUID(), MindLink.End.LET_GO));
        f.pvp(true);
        Power[] immune = {Power.SCARLET_WITCH, Power.BILLY, Power.SPIDER_MAN};
        for (int i = 0; i < immune.length; i++) {
            Power power = immune[i];
            ServerPlayer other = f.player(8.5, FLOOR, 6.5 + 4.0 * i, power);
            TestKit.lookAt(jean, other);
            PhoenixTests.actionBarKeys(jean);
            PhoenixTests.press(jean, 4);
            check(!MindLink.isLinked(jean) && !MindLink.isHost(other), power + "'s mind is closed to her");
            check(PhoenixTests.actionBarKeys(jean).contains("message.enhanced.phoenix_body.immune"), "and she is told why (" + power + ")");
        }
        helper.succeed();
    }
}
