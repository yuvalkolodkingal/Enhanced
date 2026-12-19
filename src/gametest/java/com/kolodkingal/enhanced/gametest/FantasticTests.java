package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.fantastic.ReedAbilities;
import com.kolodkingal.enhanced.fantastic.SueAbilities;
import com.kolodkingal.enhanced.fantastic.ThingAbilities;
import com.kolodkingal.enhanced.fantastic.TorchAbilities;
import com.kolodkingal.enhanced.fantastic.world.Baxter;
import com.kolodkingal.enhanced.fantastic.world.CosmicRays;
import com.kolodkingal.enhanced.fantastic.world.Elevator;
import com.kolodkingal.enhanced.fantastic.world.FutureCityGenerator;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The Fantastic Four (3.26): the four heroes' keys (Reed's reach, rubber and ball; Sue's field, push and grab; Johnny's
 * nova and the rest after it; Ben's rock body and ground pound), the cosmic rays' choice, the elevator, and Earth-828's
 * Baxter Building. Server-safe.
 */
public final class FantasticTests {
    private static final String BATCH = "fantastic";

    static ServerPlayer hero(TestKit.Fixture f, double x, double z, Power power) {
        ServerPlayer p = f.player(x, FLOOR, z, power);
        f.onClose(() -> HeroLifecycle.onLogout(p));
        p.doTick();
        p.setHealth(p.getMaxHealth());
        return p;
    }

    static Husk husk(GameTestHelper helper, double x, double z) {
        Husk husk = WolverineTests.husk(helper, x, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        husk.setHealth(200.0F);
        return husk;
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theFourAreAppendedWithTheirKeys(GameTestHelper helper) {
        for (Power p : new Power[]{Power.MISTER_FANTASTIC, Power.INVISIBLE_WOMAN, Power.HUMAN_TORCH, Power.THING}) {
            check(Variants.of(p).get(0).id().equals("first_steps"), p + " wears the First Steps suit first");
            check(HeroAbility.at(p, 1) != null, p + " has a first key");
        }
        check(Power.HUMAN_TORCH.canFly() && Power.HUMAN_TORCH.flightAbility() == 2, "the Torch flies on G");
        check(!Power.THING.canFly() && !Power.MISTER_FANTASTIC.canFly() && !Power.INVISIBLE_WOMAN.canFly(), "the others walk");
        check(HeroAbility.SUE_FIELD.hero() == Power.INVISIBLE_WOMAN, "Sneak + R is her field");
        check(Multiverse.named("828") == Multiverse.FANTASTIC && Multiverse.named("Earth-828") == Multiverse.FANTASTIC,
                "Earth-828 names itself");
        check(!Multiverse.isWhatIf(Multiverse.FANTASTIC), "828 is its own world, not a What If");
        check(Role.REED.hero() == null && Role.BEN.scale() > 1.0F && Role.FUTURE_CITIZEN.ordinal() == Role.values().length - 1,
                "the four at home and the city's people are appended roles");
        check(CosmicRays.CHOICES.length == 4, "four choices in the rocket");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void reedsArmReachesFar(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 2.5, 10.5, Power.MISTER_FANTASTIC);
        Husk prey = husk(helper, 14.5, 10.5);
        TestKit.lookAt(reed, prey);
        WolverineTests.press(reed, 1, false);
        float lost = 200.0F - prey.getHealth();
        check(lost >= 10.0F, "a punch 12 blocks away: " + lost);
        check(Powers.get(reed).is(Live.REED_STRETCHING), "the arm is out");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void reedsRubberTakesBlowsAndHisBallSendsThemBack(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 5.5, 5.5, Power.MISTER_FANTASTIC);
        Husk husk = husk(helper, 7.5, 5.5);
        check(ReedAbilities.rubber(reed.damageSources().fall(), 10.0F) == 0.0F, "a fall does nothing");
        check(Math.abs(ReedAbilities.rubber(reed.damageSources().explosion(null, null), 10.0F) - 3.0F) < 0.01F, "a bomb a third");
        check(Math.abs(ReedAbilities.rubber(reed.damageSources().mobAttack(husk), 10.0F) - 4.0F) < 0.01F, "a punch less than half");
        WolverineTests.press(reed, 2, false);
        check(ReedAbilities.balled(reed) && Powers.get(reed).is(Live.REED_BALL), "G: a ball");
        check(ReedAbilities.bounce(reed, reed.damageSources().mobAttack(husk), 8.0F), "the blow bounces");
        check(husk.getHealth() < 200.0F, "back to the husk: " + husk.getHealth());
        WolverineTests.press(reed, 2, false);
        check(!ReedAbilities.balled(reed), "G again: himself");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void suesFieldHidesThoseInsideAndHerGrabHolds(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer sue = hero(f, 5.5, 5.5, Power.INVISIBLE_WOMAN);
        Husk near = husk(helper, 8.5, 5.5);
        Husk far = husk(helper, 18.5, 18.5);
        WolverineTests.press(sue, 1, true);
        check(Powers.get(sue).is(Live.SUE_FIELD), "Sneak + R: the field");
        check(SueAbilities.inField(near) && !SueAbilities.inField(far), "it holds who is within 6 blocks");
        PowerData data = Powers.get(sue);
        check(SueAbilities.grab(sue, data, far, sue.level().getGameTime()), "she grabs the far one");
        Vec3 at = far.position();
        WolverineTests.step(helper, 40, () -> {
            check(SueAbilities.held(far), "still held");
            check(far.position().distanceTo(at) < 0.5, "it cannot move: " + far.position());
            check(far.getHealth() < 200.0F, "the field squeezes: " + far.getHealth());
            check(near.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "the one in the field is unseen");
            WolverineTests.press(sue, 3, false);
            check(!SueAbilities.held(far), "V again: she lets go");
            WolverineTests.press(sue, 1, true);
            check(!Powers.get(sue).is(Live.SUE_FIELD), "Sneak + R again: the field ends");
            helper.succeed();
        }, sue);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void reedSteersHisHeadAndSuesFieldGoesWithHer(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 3.5, 3.5, Power.MISTER_FANTASTIC);
        TestKit.look(reed, -90.0F, 0.0F);
        WolverineTests.press(reed, 3, false);
        Vec3 head = ReedAbilities.headAt(reed);
        check(head != null && Powers.get(reed).is(Live.REED_HEAD), "V: the neck goes out");
        Vec3 step = head.add(0, 1.0, 0);
        check(ReedAbilities.steerHead(reed, step) && ReedAbilities.headAt(reed).equals(step), "he steers it up a block");
        check(!ReedAbilities.steerHead(reed, step.add(5, 0, 0)), "but not in a jump");
        check(!ReedAbilities.steerHead(reed, reed.getEyePosition().add(0, ReedAbilities.HEAD_RANGE + 1, 0)), "nor out of reach");
        WolverineTests.press(reed, 3, false);
        check(ReedAbilities.headAt(reed) == null, "V again: it comes back");
        ServerPlayer sue = hero(f, 5.5, 14.5, Power.INVISIBLE_WOMAN);
        Husk near = husk(helper, 16.5, 14.5);
        WolverineTests.press(sue, 1, true);
        check(!SueAbilities.inField(near), "the husk is far from her");
        Vec3 to = helper.absoluteVec(new Vec3(14.5, FLOOR, 14.5));
        sue.teleportTo(to.x, to.y, to.z);
        WolverineTests.step(helper, 2, () -> {
            check(SueAbilities.inField(near), "she walked to it: her field came with her");
            helper.succeed();
        }, sue);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void suesPushThrowsAndHurts(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer sue = hero(f, 3.5, 10.5, Power.INVISIBLE_WOMAN);
        Husk prey = husk(helper, 8.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        TestKit.lookAt(sue, prey);
        WolverineTests.press(sue, 2, false);
        check(200.0F - prey.getHealth() >= 10.0F, "heavy damage: " + (200.0F - prey.getHealth()));
        check(prey.getDeltaMovement().x > 0.5, "thrown away from her: " + prey.getDeltaMovement());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theNovaBurnsAllRoundThenTheTorchRests(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer johnny = hero(f, 10.5, 10.5, Power.HUMAN_TORCH);
        Husk a = husk(helper, 14.5, 10.5);
        Husk b = husk(helper, 6.5, 12.5);
        long now = johnny.level().getGameTime();
        check(TorchAbilities.supernova(johnny, Powers.get(johnny), now), "the nova goes off");
        check(a.getHealth() < 190.0F && b.getHealth() < 190.0F, "both sides burn: " + a.getHealth() + ", " + b.getHealth());
        check(TorchAbilities.resting(johnny, now + 1) && !TorchAbilities.resting(johnny, now + TorchAbilities.REST_TICKS + 1),
                "then no powers for a few seconds");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void theThingIsBigAndHisPoundShakesTheGround(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer ben = hero(f, 10.5, 10.5, Power.THING);
        check(Math.abs(ben.getAttributeValue(Attributes.SCALE) - 1.5) < 0.01, "Ragnarok's Hulk size: " + ben.getAttributeValue(Attributes.SCALE));
        check(ben.getAttributeValue(Attributes.ARMOR) >= ThingAbilities.ARMOR, "diamond-hard rock: " + ben.getAttributeValue(Attributes.ARMOR));
        Husk prey = husk(helper, 16.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        WolverineTests.press(ben, 2, false);
        check(Powers.get(ben).is(Live.THING_POUNDING), "G: he beats the ground");
        WolverineTests.step(helper, ThingAbilities.QUAKE_AT + 4, () -> {
            check(prey.getHealth() < 200.0F, "the quake reaches 6 blocks: " + prey.getHealth());
            helper.succeed();
        }, ben);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theRaysLetTheRiderChooseAndTheElevatorWantsItsPanel(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer rider = f.player(5.5, FLOOR, 5.5, Power.NONE);
        f.onClose(() -> {
            CosmicRays.forget(rider);
            HeroLifecycle.onLogout(rider);
        });
        check(!CosmicRays.choose(rider, 1), "no choice without the rays");
        CosmicRays.strike(rider);
        check(CosmicRays.pending(rider), "struck: the choice is open");
        check(CosmicRays.choose(rider, 1), "he chooses");
        check(Powers.power(rider) == Power.HUMAN_TORCH, "the Human Torch: " + Powers.power(rider));
        check(!CosmicRays.pending(rider) && !CosmicRays.choose(rider, 0), "one choice only");
        check(!Elevator.ride(rider, Baxter.LAB), "no elevator without its panel");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theBaxterBuildingStandsInTheCity(GameTestHelper helper) {
        for (int floor = 0; floor < Baxter.FLOORS.length; floor++) {
            check(Baxter.floorAt(Baxter.standY(floor)) == floor, "the elevator knows floor " + Baxter.FLOOR_IDS[floor]);
        }
        check(Baxter.inBlock((int) Baxter.CX, (int) Baxter.CZ), "the tower's block");
        check(solid(FutureCityGenerator.block((int) Baxter.CX, Baxter.GROUND + Baxter.HEIGHT - 20, Baxter.FRONT_Z)),
                "its glass front stands high");
        check(!solid(FutureCityGenerator.block(Baxter.ARRIVAL.getX(), Baxter.ARRIVAL.getY() + 1, Baxter.ARRIVAL.getZ())),
                "and the plaza is open where travellers arrive");
        check(!solid(FutureCityGenerator.block((int) Baxter.CX, Baxter.GROUND + Baxter.HEIGHT + 60, (int) Baxter.CZ)), "sky above");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theFourAndTheCitysPeopleTalk(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(5.5, FLOOR, 5.5, Power.NONE);
        com.kolodkingal.enhanced.fantastic.world.FantasticTalk.register();
        Vec3 at = helper.absoluteVec(new Vec3(7.5, FLOOR, 5.5));
        for (Role role : new Role[]{Role.REED, Role.SUE, Role.JOHNNY, Role.BEN}) {
            com.kolodkingal.enhanced.asgard.npc.AsgardianEntity npc = com.kolodkingal.enhanced.registry.ModEntities.ASGARDIAN.get().create(f.level());
            npc.setRole(role, 0);
            npc.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            check(f.level().addFreshEntity(npc), role + " is there");
            f.onClose(npc::discard);
            check(com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(player, npc)
                    && "hello".equals(com.kolodkingal.enhanced.asgard.npc.AsgardTalk.currentNode(player)), role + " says hello");
            com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(player);
            npc.discard();
        }
        com.kolodkingal.enhanced.asgard.npc.AsgardianEntity citizen = com.kolodkingal.enhanced.multiverse.WhatIfPeople.person(f.level(),
                Role.FUTURE_CITIZEN, 3, at.x, at.y, at.z, null);
        check(f.level().addFreshEntity(citizen), "a citizen");
        f.onClose(citizen::discard);
        check(com.kolodkingal.enhanced.asgard.npc.AsgardTalk.begin(player, citizen)
                && "p3".equals(com.kolodkingal.enhanced.asgard.npc.AsgardTalk.currentNode(player)), "a citizen talks in her own words");
        com.kolodkingal.enhanced.asgard.npc.AsgardTalk.end(player);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theRocketStandsAndTheCarsFly(GameTestHelper helper) {
        // 3.26.2: the pad's wait overflowed (Long.MIN_VALUE), so no rocket was ever made
        check(!com.kolodkingal.enhanced.fantastic.world.FantasticWorld.rocketWaits(0)
                && !com.kolodkingal.enhanced.fantastic.world.FantasticWorld.rocketWaits(5_000_000L), "a new world's pad gets its rocket");
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer driver = f.player(5.5, FLOOR, 5.5, Power.NONE);
        Vec3 at = helper.absoluteVec(new Vec3(7.5, FLOOR, 5.5));
        var car = new com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity(com.kolodkingal.enhanced.registry.ModEntities.FLYING_CAR.get(), f.level());
        car.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        car.park(2, 0.0F);
        check(f.level().addFreshEntity(car), "a car to fly");
        f.onClose(car::discard);
        check(car.isPickable() && car.shouldBeSaved(), "it can be clicked and is kept");
        check(driver.startRiding(car) && car.getControllingPassenger() == driver, "the first one in drives");
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 60; i++) {
            v = com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.steer(v, 0.0F, -30.0F, 1, 0, 0);
        }
        check(v.length() > 0.9 * com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.DRIVE_SPEED && v.y > 0.4 && v.z > 0.8,
                "W flies along the look and climbs: " + v);
        for (int i = 0; i < 60; i++) {
            v = com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.steer(v, 0.0F, 0.0F, 0, 0, 0);
        }
        check(v.length() < 0.01, "no keys: it slows to a stop " + v);
        driver.stopRiding();
        helper.succeed();
    }

    private static boolean solid(net.minecraft.world.level.block.state.BlockState state) {
        return state != null && !state.isAir();
    }
}
