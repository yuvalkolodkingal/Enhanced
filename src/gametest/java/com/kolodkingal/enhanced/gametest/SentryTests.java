package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.build.Limits;
import com.kolodkingal.enhanced.build.BuildMagic;
import com.kolodkingal.enhanced.build.BuildData;
import com.kolodkingal.enhanced.build.BillyRanks;
import com.kolodkingal.enhanced.build.BillyMagic;
import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.sentry.SentryAbilities;
import com.kolodkingal.enhanced.sentry.SentryAbilities.Punch;
import com.kolodkingal.enhanced.sentry.SentryEvents;
import com.kolodkingal.enhanced.sentry.SentryHill;
import com.kolodkingal.enhanced.sentry.SentryPotential;
import com.kolodkingal.enhanced.sentry.SentryShadows;
import com.kolodkingal.enhanced.sentry.SentryVoid;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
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
 * The Sentry (3.37): his body, what does nothing to him and what does three times as much, the Sun Gaze, the telekinesis, the
 * Flying Punch, the Sun Beam, the Spin Grab, and the Void: when it comes, what it does to
 * live, what ends it, and the shadows round it. Server-safe.
 */
public final class SentryTests {
    private static final String BATCH = "sentry";
    /** Players hurt players in these: a batch of its own. */
    private static final String PVP = "sentry_pvp";

    private static ServerPlayer sentry(TestKit.Fixture f, double x, double z) {
        ServerPlayer bob = f.player(x, FLOOR, z, Power.SENTRY);
        f.onClose(() -> HeroLifecycle.onLogout(bob));
        PowerTicker.applyPassives(bob, Powers.get(bob));
        bob.doTick();
        TestKit.clearSpawnInvulnerability(bob);
        return bob;
    }

    private static float lost(LivingEntity e) {
        return WolverineTests.lost(e);
    }

    private static DamageSource source(ServerPlayer in, ResourceKey<DamageType> type) {
        return new DamageSource(in.serverLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }

    /** A pig with 200 health that can be thrown. */
    private static Pig pig(GameTestHelper helper, double x, double z) {
        Pig pig = TestKit.spawn(helper, EntityType.PIG, new Vec3(x, FLOOR, z));
        pig.goalSelector.removeAllGoals(g -> true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        pig.setHealth(200.0F);
        return pig;
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void whatHeIs(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        check(Variants.of(Power.SENTRY).stream().map(Variant::id).toList().equals(List.of("mcu", "comics", "own")), "his looks");
        check(HeroAbility.of(Power.SENTRY).size() == 12 && Power.SENTRY.canFly(), "five keys, a Sneak half, the body, five more, and the flight");
        check(bob.getAttributeValue(Attributes.ARMOR) == 20.0 && bob.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 12.0, "armour like netherite");
        check(bob.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 13.0, "immense strength");
        check(bob.mayFly() && Power.SENTRY.flightSpeed() > Power.THOR.flightSpeed(), "a fast flier");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void gunsAndBombsDoNothingAndMindsDoThreeTimesAsMuch(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 3.5);
        ServerPlayer plain = f.player(7.5, FLOOR, 7.5, Power.NONE);
        TestKit.clearSpawnInvulnerability(plain);
        bob.hurt(source(bob, ModDamageTypes.DEADPOOL_BULLET), 10.0F);
        bob.hurt(bob.damageSources().explosion(null, null), 15.0F);
        check(lost(bob) == 0.0F, "bullets and bombs do nothing: " + lost(bob));
        plain.hurt(source(bob, ModDamageTypes.DEADPOOL_BULLET), 4.0F);
        check(lost(plain) > 0.0F, "the bullet hurts another");
        plain.setHealth(20.0F);
        plain.invulnerableTime = 0;
        plain.hurt(source(bob, ModDamageTypes.MIND_BLAST), 2.0F);
        bob.hurt(source(bob, ModDamageTypes.MIND_BLAST), 2.0F);
        check(SentryEvents.ofTheMind(source(bob, ModDamageTypes.MIND_BLAST)) && lost(plain) > 0.0F, "a mind's blast hurts: " + lost(plain));
        // (his armour counts against a blow of the mind only if the blow lets it)
        check(lost(bob) > lost(plain) * 1.2F, "and him far more: " + lost(bob) + " against " + lost(plain));
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aLookBurnsAndHisEyesTire(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        TestKit.lookAt(bob, husk);
        AbilityHandler.onKey(bob, 1, true);
        check(SentryAbilities.gazing(bob), "he looks");
        WolverineTests.step(helper, 25, () -> {
            check(lost(husk) >= 14.0F && husk.isOnFire(), "it burns: " + lost(husk));
            check(!Powers.get(bob).isVoid(), "no power calls the Void any more");
            int magma = 0;
            for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(husk.blockPosition().offset(-2, -2, -2), husk.blockPosition().offset(2, 0, 2))) {
                magma += bob.level().getBlockState(p).is(Blocks.MAGMA_BLOCK) ? 1 : 0;
            }
            check(magma >= 5, "the floor turned to magma: " + magma);
            AbilityHandler.onKey(bob, 1, false);
            check(SentryAbilities.GAZE_REST == 140, "seven seconds");
            check(!SentryAbilities.gazing(bob) && !Powers.get(bob).isReady(HeroAbility.SENTRY_GAZE, bob.level().getGameTime()), "his eyes rest");
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void itSimplyRises(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        Pig pig = pig(helper, 7.5, 5.5);
        double y = pig.getY();
        TestKit.lookAt(bob, pig);
        WolverineTests.press(bob, 3, false);
        check(Telekinesis.holds(bob, pig), "he holds it");
        TestKit.look(bob, TestKit.EAST, -30.0F);
        WolverineTests.step(helper, 20, () -> {
            check(pig.getY() > y + 1.0, "it rises: " + (pig.getY() - y));
            WolverineTests.press(bob, 3, false);
            check(!Telekinesis.isHolding(bob), "and is thrown");
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 240)
    public static void theFlyingPunch(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 5.5);
        Pig pig = pig(helper, 5.5, 5.5);
        double y = pig.getY();
        TestKit.lookAt(bob, pig);
        WolverineTests.press(bob, 4, false);
        check(SentryAbilities.punch(bob) == Punch.DASH, "he goes for it");
        double[] top = {y};
        WolverineTests.until(helper, 120, () -> {
            top[0] = Math.max(top[0], pig.getY());
            return SentryAbilities.punch(bob) == Punch.NONE;
        }, () -> {
            check(top[0] > y + 5.0, "it flew into the sky: " + (top[0] - y));
            check(pig.getY() < y + 1.0, "and is on the ground again: " + (pig.getY() - y));
            check(lost(pig) >= 30.0F, "three blows: " + lost(pig));
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theFlyingPunchWithNobodyThereSaysSo(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 5.5);
        TestKit.look(bob, TestKit.EAST, -80.0F);
        TestKit.sentPackets(bob);
        WolverineTests.press(bob, 4, false);
        check(SentryAbilities.punch(bob) == Punch.NONE && Powers.get(bob).isReady(HeroAbility.SENTRY_PUNCH, bob.level().getGameTime()), "nothing is spent");
        check(WolverineTests.told(bob, "message.enhanced.sentry.no_target"), "and he is told");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 240)
    public static void theSpinGrab(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        Pig pig = pig(helper, 8.0, 5.5);
        double y = pig.getY();
        TestKit.lookAt(bob, pig);
        WolverineTests.press(bob, 5, false);
        check(SentryAbilities.spinning(bob), "he has hold of it");
        double[] top = {y};
        boolean[] sides = new boolean[2];
        WolverineTests.until(helper, 140, () -> {
            // (3.44: he holds it by its feet, lying outward from his raised fist: its middle is what goes round over his head)
            top[0] = Math.max(top[0], pig.getBoundingBox().getCenter().y);
            sides[pig.getX() > bob.getX() ? 1 : 0] = true;
            return !SentryAbilities.spinning(bob);
        }, () -> {
            check(top[0] > y + 1.8 && sides[0] && sides[1], "round over his head: " + (top[0] - y));
            check(pig.getY() < y + 1.0 && lost(pig) >= SentryAbilities.SLAM_DAMAGE - 1.0F, "and into the ground: " + lost(pig));
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theSunBeamBlinds(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        husk.setTarget(bob);
        TestKit.lookAt(bob, husk);
        AbilityHandler.onKey(bob, 1, true, true);
        check(!SentryAbilities.gazing(bob), "it is not the gaze");
        WolverineTests.step(helper, 24, () -> {
            check(lost(husk) > 0.0F && lost(husk) < 12.0F, "a little hurt: " + lost(husk));
            check(husk.hasEffect(ModEffects.SUN_BLIND) && husk.getEffect(ModEffects.SUN_BLIND).getDuration() > 40, "blind for three seconds more");
            husk.setTarget(bob);
            check(husk.getTarget() == null, "it sees nobody");
            helper.succeed();
        }, bob);
    }

    /** (3.42, Yuval) A health point every two seconds, and no faster while the Void has him. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void hisWoundsCloseAsFastInTheVoid(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        bob.getFoodData().setFoodLevel(10); // (nobody else heals so hungry)
        bob.setHealth(10.0F);
        WolverineTests.step(helper, 82, () -> {
            check(bob.getHealth() >= 12.0F && bob.getHealth() <= 13.0F, "two in four seconds: " + bob.getHealth());
            SentryVoid.take(bob, Powers.get(bob));
            WolverineTests.step(helper, 40, () -> {
                bob.setHealth(10.0F);
                WolverineTests.step(helper, 82, () -> {
                    check(Powers.get(bob).isVoid() && bob.getHealth() >= 12.0F && bob.getHealth() <= 13.0F, "the Void the same: " + bob.getHealth());
                    helper.succeed();
                }, bob);
            }, bob);
        }, bob);
    }

    // ---- his full potential (3.44) ----

    /** He, freed by a telepath of the same arena. */
    private static ServerPlayer freed(ServerPlayer telepath, ServerPlayer bob) {
        SentryPotential.free(telepath, bob);
        check(SentryPotential.has(bob), "he is free");
        PowerTicker.applyPassives(bob, Powers.get(bob));
        bob.doTick();
        return bob;
    }

    private static ServerPlayer telepath(TestKit.Fixture f, double x, double z) {
        ServerPlayer charles = f.player(x, FLOOR, z, Power.PROFESSOR_X);
        f.onClose(() -> HeroLifecycle.onLogout(charles));
        TestKit.clearSpawnInvulnerability(charles);
        return charles;
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void aTelepathFreesHimAndLocksHimAgain(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        ServerPlayer charles = telepath(f, 7.5, 5.5);
        ServerPlayer plain = f.player(5.5, FLOOR, 7.5, Power.NONE);
        PowerData data = Powers.get(bob);
        double strength = bob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double speed = bob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        float flight = bob.getAbilities().getFlyingSpeed();
        plain.setShiftKeyDown(true);
        plain.interactOn(bob, InteractionHand.MAIN_HAND);
        charles.setShiftKeyDown(false);
        charles.interactOn(bob, InteractionHand.MAIN_HAND);
        WolverineTests.step(helper, SentryPotential.LINK_TICKS + 5, () -> {
            check(!data.fullPotential(), "no touch of somebody else, nor one without Sneak");
            charles.setShiftKeyDown(true);
            charles.interactOn(bob, InteractionHand.MAIN_HAND);
            WolverineTests.step(helper, SentryPotential.LINK_TICKS / 2, () -> {
                check(!data.fullPotential(), "it takes three seconds");
                WolverineTests.step(helper, SentryPotential.LINK_TICKS / 2 + 5, () -> {
                    check(data.fullPotential() && data.freedBy().equals(charles.getStringUUID()), "he has his full potential");
                    check(bob.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 1.99 * strength, "twice as strong: " + bob.getAttributeValue(Attributes.ATTACK_DAMAGE));
                    check(bob.getAttributeValue(Attributes.MOVEMENT_SPEED) > 1.4 * speed, "faster on foot");
                    check(bob.getAbilities().getFlyingSpeed() > 1.4F * flight, "and in the air: " + bob.getAbilities().getFlyingSpeed());
                    bob.igniteForSeconds(5.0F);
                    bob.invulnerableTime = 0;
                    check(!bob.hurt(bob.damageSources().lava(), 10.0F) && lost(bob) == 0.0F, "no lava hurts him");
                    charles.interactOn(bob, InteractionHand.MAIN_HAND);
                    WolverineTests.step(helper, SentryPotential.LINK_TICKS + 5, () -> {
                        check(!bob.isOnFire(), "nor does he burn");
                        check(!data.fullPotential() && !data.isVoid(), "the same telepath locks it again, and no Void comes");
                        check(bob.getAttributeValue(Attributes.ATTACK_DAMAGE) < 1.1 * strength, "he is as strong as before");
                        helper.succeed();
                    }, bob, charles);
                }, bob, charles);
            }, bob, charles);
        }, bob, charles);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theOldProfessorFreesHimToo(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        com.kolodkingal.enhanced.asgard.npc.AsgardianEntity old = TestKit.spawn(helper,
                com.kolodkingal.enhanced.registry.ModEntities.ASGARDIAN.get(), new Vec3(7.0, FLOOR, 5.5));
        old.setRole(com.kolodkingal.enhanced.asgard.npc.Role.XAVIER, 0);
        old.setNoAi(true);
        f.onClose(old::discard);
        bob.setShiftKeyDown(true);
        bob.interactOn(old, InteractionHand.MAIN_HAND);
        WolverineTests.step(helper, SentryPotential.LINK_TICKS + 5, () -> {
            check(SentryPotential.has(bob), "the old Professor X frees him");
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void whoHurtsTheTelepathWakesTheVoid(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 3.5);
        ServerPlayer charles = telepath(f, 8.5, 8.5);
        Husk husk = WolverineTests.husk(helper, 8.5, 6.5);
        freed(charles, bob);
        charles.invulnerableTime = 0;
        charles.hurt(charles.damageSources().fall(), 2.0F);
        check(SentryPotential.has(bob), "a fall is nobody's blow");
        charles.invulnerableTime = 0;
        check(charles.hurt(husk.damageSources().mobAttack(husk), 4.0F), "it hurts him");
        PowerData data = Powers.get(bob);
        check(!data.fullPotential() && data.isVoid(), "and the Void has the Sentry at once");
        SentryVoid.release(bob, data);
        check(!data.fullPotential(), "he is not free again until a telepath frees him again");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theGiantBeamAndTheBurningFist(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        ServerPlayer charles = telepath(f, 2.5, 9.5);
        freed(charles, bob);
        Husk one = WolverineTests.husk(helper, 5.5, 5.5);
        Husk two = WolverineTests.husk(helper, 9.5, 5.5);
        TestKit.lookAt(bob, two);
        AbilityHandler.onKey(bob, 1, true, true);
        WolverineTests.step(helper, 24, () -> {
            check(lost(one) >= 35.0F && lost(two) >= 35.0F, "it goes through the first and does far more: " + lost(one) + " " + lost(two));
            check(one.isOnFire() && two.isOnFire() && !bob.isOnFire(), "and burns them");
            Pig pig = pig(helper, 3.5, 7.5);
            check(SentryPotential.has(bob) && !pig.isOnFire(), "a fresh one");
            TestKit.lookAt(bob, pig);
            bob.resetAttackStrengthTicker();
            bob.attack(pig);
            check(pig.isOnFire(), "each of his blows burns");
            helper.succeed();
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void aWholeHill(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        ServerPlayer charles = telepath(f, 2.5, 9.5);
        freed(charles, bob);
        TestKit.look(bob, TestKit.EAST, 50.0F);
        WolverineTests.press(bob, 3, false);
        check(SentryHill.over(bob) != null && !Telekinesis.isHolding(bob), "a hill rises");
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        WolverineTests.step(helper, 30, () -> {
            com.kolodkingal.enhanced.sentry.SentryHillEntity hill = SentryHill.over(bob);
            check(hill != null && hill.getY() > bob.getEyeY(), "and hangs over him");
            TestKit.lookAt(bob, husk);
            WolverineTests.press(bob, 3, false);
            check(SentryHill.over(bob) == null && hill.thrown(), "and is thrown");
            WolverineTests.until(helper, 60, hill::isRemoved, () -> {
                check(lost(husk) >= 40.0F, "it buries him: " + lost(husk));
                helper.succeed();
            }, bob);
        }, bob);
    }

    /** (3.44) What he swings is in his fist: its feet are where his hand is, all the way round. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void whatHeSwingsIsInHisHand(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        Pig pig = pig(helper, 7.5, 5.5);
        TestKit.lookAt(bob, pig);
        WolverineTests.press(bob, 5, false);
        double[] farthest = {0.0};
        int[] ticks = {0};
        WolverineTests.until(helper, 38, () -> {
            if (++ticks[0] > SentryAbilities.LIFT_TICKS + 6) {
                Vec3 out = pig.getBoundingBox().getCenter().subtract(bob.position().add(0.0, 1.9, 0.0));
                farthest[0] = Math.max(farthest[0], out.length());
            }
            return ticks[0] >= 34;
        }, () -> {
            check(farthest[0] < 1.9, "it never leaves the reach of his arm: " + farthest[0]);
            helper.succeed();
        }, bob);
    }

    // ---- the Void ----

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void almostDeadTheVoidTakesHim(GameTestHelper helper) {
        check(SentryVoid.TICKS == 3000 && SentryVoid.LOW == 3.0F, "two and a half minutes, at a heart and a half");
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 5.5);
        PowerData data = Powers.get(bob);
        bob.setHealth(12.0F);
        WolverineTests.step(helper, 2, () -> {
            check(!data.isVoid(), "not at six hearts");
            Husk husk = WolverineTests.husk(helper, 8.5, 5.5);
            bob.invulnerableTime = 0;
            bob.hurt(bob.damageSources().magic(), 500.0F);
            check(bob.isAlive() && bob.getHealth() == SentryVoid.LOW, "a blow that kills leaves him a heart and a half: " + bob.getHealth());
            WolverineTests.step(helper, 2, () -> {
                check(data.isVoid() && data.voidTicks() > SentryVoid.TICKS - 5 && SentryVoid.has(bob), "and the Void has him");
                TestKit.sentPackets(bob);
                WolverineTests.press(bob, 1, false);
                check(!SentryAbilities.gazing(bob) && WolverineTests.told(bob, "message.enhanced.sentry.no_control"), "his keys do nothing");
                bob.invulnerableTime = 0;
                check(!bob.hurt(bob.damageSources().magic(), 5.0F), "nothing hurts him while it comes");
                WolverineTests.until(helper, 200, () -> lost(husk) >= 20.0F, () -> {
                    check(bob.getHealth() >= 9.0F, "it has risen with half of his health: " + bob.getHealth());
                    data.setVoid(1, bob.level().getGameTime());
                    bob.setHealth(2.0F);
                    WolverineTests.step(helper, 3, () -> {
                        check(!data.isVoid(), "then he is himself, and it does not come again at once");
                        bob.invulnerableTime = 0;
                        bob.hurt(bob.damageSources().magic(), 500.0F);
                        check(!bob.isAlive(), "and now he can die");
                        helper.succeed();
                    }, bob);
                }, bob);
            }, bob);
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theVoidEatsWhatHeCarries(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        bob.getInventory().setItem(9, new ItemStack(Items.ROTTEN_FLESH, 3));
        bob.getInventory().setItem(20, new ItemStack(Items.COOKED_BEEF, 3));
        bob.getFoodData().setFoodLevel(6);
        SentryVoid.take(bob, Powers.get(bob));
        WolverineTests.step(helper, 40, () -> {
            bob.setHealth(5.0F);
            WolverineTests.step(helper, 60, () -> {
                check(bob.getInventory().getItem(20).getCount() < 3, "it eats the beef");
                check(bob.getInventory().getItem(9).getCount() == 3, "and not what is rotten");
                check(bob.getFoodData().getFoodLevel() > 6, "it fills him");
                check(bob.getHealth() < 10.0F, "but heals nothing at once: " + bob.getHealth());
                helper.succeed();
            }, bob);
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theVoidSlipsAsideFromAShot(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        SentryVoid.take(bob, Powers.get(bob));
        WolverineTests.step(helper, 40, () -> {
            bob.setHealth(20.0F);
            Vec3 at = bob.getBoundingBox().getCenter();
            net.minecraft.world.entity.projectile.Snowball ball = new net.minecraft.world.entity.projectile.Snowball(bob.level(), at.x - 4.0, at.y, at.z);
            ball.setNoGravity(true);
            ball.setDeltaMovement(0.35, 0.0, 0.0);
            bob.serverLevel().addFreshEntity(ball);
            f.onClose(ball::discard);
            WolverineTests.step(helper, 3, () -> {
                Vec3 v = bob.getDeltaMovement();
                Vec3 now = bob.getBoundingBox().getCenter();
                check(Math.abs(v.z) > 0.5 || v.y > 0.5 || Math.abs(now.z - at.z) > 0.8 || now.y - at.y > 0.8, "he slips out of its way: " + v + " " + now.subtract(at));
                helper.succeed();
            }, bob);
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void theWorldRoundTheVoidIsShadowUntilItGoes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        net.minecraft.core.BlockPos floor = bob.blockPosition().below();
        var level = bob.serverLevel();
        var real = level.getBlockState(floor);
        check(SentryShadows.shadow(level, floor, real).is(com.kolodkingal.enhanced.registry.ModBlocks.SHADOW.get()), "a full block is a block of shadow");
        check(SentryShadows.shadow(level, floor, Blocks.OAK_STAIRS.defaultBlockState()).is(com.kolodkingal.enhanced.registry.ModBlocks.SHADOW_STAIRS.get())
                && SentryShadows.shadow(level, floor, Blocks.CHEST.defaultBlockState()) == null
                && SentryShadows.shadow(level, floor, Blocks.WATER.defaultBlockState()) == null, "stairs stay stairs, a chest and water stay");
        SentryVoid.take(bob, Powers.get(bob));
        WolverineTests.step(helper, 30, () -> {
            check(SentryShadows.isDark(level, floor), "the floor under him is a shadow for whoever sees it");
            check(level.getBlockState(floor) == real, "and nothing in the world has changed");
            SentryVoid.release(bob, Powers.get(bob));
            WolverineTests.step(helper, 30, () -> {
                check(!SentryShadows.isDark(level, floor) && level.getBlockState(floor) == real, "it lifts with him");
                helper.succeed();
            }, bob);
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 240)
    public static void aTelepathBringsHimBackEvenWithoutPvp(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 7.5, 5.5);
        ServerPlayer charles = f.player(2.5, FLOOR, 5.5, Power.PROFESSOR_X);
        ServerPlayer thor = f.player(2.5, FLOOR, 8.5, Power.THOR);
        PowerData data = Powers.get(bob);
        SentryVoid.take(bob, data);
        check(!SentryVoid.calm(thor, bob) && data.isVoid(), "Thor is no telepath");
        TestKit.lookAt(charles, bob);
        for (int key : new int[]{1, 3, 4}) {
            SentryVoid.take(bob, data);
            check(data.isVoid(), "the Void has him");
            AbilityHandler.onKey(charles, key, true);
            check(!data.isVoid(), "key " + key + " of Professor X brings him back");
        }
        check(!bob.hasEffect(ModEffects.SPELLBOUND) && bob.getHealth() == bob.getMaxHealth(), "and he is neither held nor hurt");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 300)
    public static void theVoidFindsItsWayRoundAWall(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        // a room round the husk, open at the far side only
        for (int y = (int) FLOOR; y <= FLOOR + 3; y++) {
            for (int i = 3; i <= 7; i++) {
                helper.setBlock(7, y, i, Blocks.OBSIDIAN);
            }
            helper.setBlock(8, y, 3, Blocks.OBSIDIAN);
            helper.setBlock(8, y, 7, Blocks.OBSIDIAN);
        }
        SentryVoid.take(bob, Powers.get(bob));
        WolverineTests.until(helper, 260, () -> lost(husk) >= 15.0F, () -> helper.succeed(), bob);
    }

    // ---- Matter Manipulation ----

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void matterManipulationIsHalfOfBillysAndLearnedSooner(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 4.5, 5.5);
        ServerPlayer billy = f.player(6.5, FLOOR, 5.5, Power.BILLY);
        Limits half = Limits.of(bob);
        Limits whole = Limits.of(billy);
        check(half != null && half.limited(), "he builds, by Billy's rules");
        check(half.side() * 2 == whole.side() && half.reach() * 2 == whole.reach() && half.repeatCopies() * 2 == whole.repeatCopies()
                && half.magicSelect() * 2 == whole.magicSelect(), "half the side, the reach, the copies and the selection: " + half.side());
        BuildData his = ModAttachments.BUILD_DATA.get(bob);
        BuildData billys = ModAttachments.BUILD_DATA.get(billy);
        check(his.matter() && !billys.matter(), "his meter goes by his own rules");
        check(BillyMagic.top(his) * 2 == BillyMagic.top(billys) && BillyMagic.refill(his) * 2 == BillyMagic.refill(billys),
                "half the meter, and it fills half as fast: " + BillyMagic.top(his));
        for (int rank = 2; rank <= BillyRanks.MAX_RANK; rank++) {
            check(BillyRanks.practiceFor(rank, true) * 4 == BillyRanks.practiceFor(rank), "rank " + rank + " needs a quarter of Billy's practice");
        }
        long enough = BillyRanks.practiceFor(2, true);
        check(BillyMagic.practise(his, 0, enough).data().rank() == 2 && BillyMagic.practise(billys, 0, enough).data().rank() == 1,
                "what teaches him a rank does not teach Billy one");
        ModAttachments.BUILD_DATA.set(bob, BillyMagic.practise(his, 0, enough).data());
        Powers.setPower(bob, Power.BILLY);
        BuildData after = ModAttachments.BUILD_DATA.get(bob);
        check(!after.matter() && after.rank() == 1 && after.practice() == enough, "as Billy he has the practice, and Billy's rank for it");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theVoidBuildsNothing(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 4.5, 5.5);
        BuildMagic.setMode(bob, true);
        check(ModAttachments.BUILD_VIEW.get(bob).active(), "Y turns it on");
        SentryVoid.take(bob, Powers.get(bob));
        check(!ModAttachments.BUILD_VIEW.get(bob).active(), "the Void turns it off");
        BuildMagic.setMode(bob, true);
        check(!ModAttachments.BUILD_VIEW.get(bob).active(), "and it stays off");
        SentryVoid.release(bob, Powers.get(bob));
        BuildMagic.setMode(bob, true);
        check(ModAttachments.BUILD_VIEW.get(bob).active(), "until he is himself again");
        BuildMagic.leaveMode(bob, false);
        helper.succeed();
    }

    // ---- against players ----

    @EnhancedTest(template = ARENA, batch = PVP)
    public static void heHitsVisionWhoIsPhased(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.pvp(true);
        ServerPlayer bob = sentry(f, 4.5, 5.5);
        ServerPlayer thor = f.player(4.5, FLOOR, 7.5, Power.THOR);
        ServerPlayer vision = f.player(6.5, FLOOR, 5.5, Power.VISION);
        TestKit.clearSpawnInvulnerability(vision);
        Powers.get(vision).setVisionPhased(true);
        float before = vision.getHealth();
        TestKit.chargeAttack(thor);
        thor.attack(vision);
        check(vision.getHealth() == before, "Thor's blow goes through him");
        TestKit.chargeAttack(bob);
        bob.attack(vision);
        check(vision.getHealth() < before, "the Sentry's does not: " + vision.getHealth() + " of " + before);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = PVP)
    public static void aWeaponWearsOutSevenTimesAsFast(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.pvp(true);
        ServerPlayer bob = sentry(f, 4.5, 5.5);
        ServerPlayer foe = f.player(6.5, FLOOR, 5.5, Power.NONE);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        foe.setItemInHand(InteractionHand.MAIN_HAND, sword);
        TestKit.chargeAttack(foe);
        foe.attack(bob);
        check(lost(bob) > 0.0F, "the blow lands");
        check(sword.getDamageValue() == SentryEvents.WEAPON_WEAR, "worn " + sword.getDamageValue() + " for one blow");
        helper.succeed();
    }

    private SentryTests() {
    }
}
