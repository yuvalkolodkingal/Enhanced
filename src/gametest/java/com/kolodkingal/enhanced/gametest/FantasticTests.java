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
        check(Role.REED.hero() == null && Role.BEN.scale() > 1.0F && Role.HERBIE.ordinal() == 21,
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
        check(Powers.get(reed).is(Live.REED_STRETCHING), "the arm is out");
        // (3.30) the fist flies there: a far blow lands a tick or so later
        helper.runAfterDelay(5, () -> {
            float lost = 200.0F - prey.getHealth();
            check(lost >= 10.0F, "a punch 12 blocks away: " + lost);
            helper.succeed();
        });
    }

    /** (3.30, Yuval: "interactive, the feeling") R held winds the punch up: let go after a second and it hits harder. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void reedsWoundUpPunchHitsHarder(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 2.5, 3.5, Power.MISTER_FANTASTIC);
        Husk quick = husk(helper, 5.5, 3.5);
        TestKit.lookAt(reed, quick);
        WolverineTests.press(reed, 1, false);
        helper.runAfterDelay(30, () -> {
            float plain = 200.0F - quick.getHealth();
            check(plain > 0.0F, "a quick punch hits: " + plain);
            quick.discard();
            Husk wound = husk(helper, 5.5, 3.5);
            TestKit.lookAt(reed, wound);
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(reed, 1, true);
            helper.runAfterDelay(22, () -> {
                check(200.0F - wound.getHealth() == 0.0F, "held: nothing thrown yet");
                com.kolodkingal.enhanced.ability.AbilityHandler.onKey(reed, 1, false);
                helper.runAfterDelay(4, () -> {
                    float charged = 200.0F - wound.getHealth();
                    check(charged > plain * 1.3F, "wound up " + charged + " vs quick " + plain);
                    helper.succeed();
                });
            });
        });
    }

    /** (3.27.3, Yuval) B: the stretch swing holds on a block only; Sneak + B grabs and drags; N binds and lets go. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void reedSwingsOnBlocksGrabsAndBinds(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 3.5, 3.5, Power.MISTER_FANTASTIC);
        // nothing but open air above and ahead: the arm finds nothing to hold (never the air)
        TestKit.lookAt(reed, reed.getEyePosition().add(4, 8, 4));
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        check(ReedAbilities.anchorFor(reed, Vec3.ZERO) == null || ReedAbilities.anchorFor(reed, Vec3.ZERO).kind()
                == com.kolodkingal.enhanced.ability.SwingAssist.Kind.BLOCK, "only ever a block");
        // a tall pillar ahead: he swings on it while B is held
        for (int y = 2; y <= 12; y++) {
            for (int dx = 0; dx <= 1; dx++) {
                helper.setBlock(new net.minecraft.core.BlockPos(11 + dx, y, 3), net.minecraft.world.level.block.Blocks.STONE);
                helper.setBlock(new net.minecraft.core.BlockPos(11 + dx, y, 4), net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        Vec3 top = Vec3.atCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(11, 11, 3)));
        TestKit.lookAt(reed, top);
        reed.setShiftKeyDown(false);
        com.kolodkingal.enhanced.ability.AbilityHandler.onKey(reed, 4, true);
        check(Powers.get(reed).is(Live.REED_SWINGING) && ReedAbilities.swingAnchor(reed) != null, "B: he holds on to the pillar");
        Vec3 hold = ReedAbilities.swingAnchor(reed);
        check(hold.y > reed.getY() + 2.0 && hold.x > reed.getX() + 5.0, "on the pillar, above him: " + hold);
        // (3.34.3) held long: letting go of B lets go of the pillar
        ReedAbilities.heldSince(reed, reed.level().getGameTime() - 40);
        com.kolodkingal.enhanced.ability.AbilityHandler.onKey(reed, 4, false);
        check(!Powers.get(reed).is(Live.REED_SWINGING) && ReedAbilities.swingAnchor(reed) == null, "let go of B: he lets go");
        // Sneak + B: the grab (after the swing's short cooldown)
        Husk prey = husk(helper, 3.5, 14.5);
        helper.runAfterDelay(10, () -> {
        TestKit.lookAt(reed, prey);
        WolverineTests.press(reed, 4, true);
        check(prey.getHealth() <= 200.0F - 4.0F + 0.01F, "the grab strikes: " + prey.getHealth());
        // N: the bind holds it fast, N again lets it go
        WolverineTests.press(reed, 5, false);
        check(Powers.get(reed).is(Live.REED_WRAPPING) && ReedAbilities.wrapped(reed) == prey.getId(), "N: bound");
        WolverineTests.press(reed, 5, false);
        check(!Powers.get(reed).is(Live.REED_WRAPPING) && ReedAbilities.wrapped(reed) == -1, "N again: let go");
        helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void reedsRubberTakesBlowsAndHisBallIsKnockedAway(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer reed = hero(f, 5.5, 5.5, Power.MISTER_FANTASTIC);
        Husk husk = husk(helper, 7.5, 5.5);
        check(ReedAbilities.rubber(reed.damageSources().fall(), 10.0F) == 0.0F, "a fall does nothing");
        check(Math.abs(ReedAbilities.rubber(reed.damageSources().explosion(null, null), 10.0F) - 3.0F) < 0.01F, "a bomb a third");
        check(Math.abs(ReedAbilities.rubber(reed.damageSources().mobAttack(husk), 10.0F) - 4.0F) < 0.01F, "a punch less than half");
        WolverineTests.press(reed, 2, false);
        check(ReedAbilities.balled(reed) && Powers.get(reed).is(Live.REED_BALL), "G: a ball");
        // (3.27.7) the ball takes the blow and is knocked away (it does not hurt the one who hit it)
        check(ReedAbilities.bounce(reed, reed.damageSources().mobAttack(husk), 8.0F), "the ball takes the blow");
        check(husk.getHealth() >= 200.0F, "no harm back to the husk: " + husk.getHealth());
        check(reed.getDeltaMovement().x < -0.1, "the ball flies off away from the husk: " + reed.getDeltaMovement());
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
        check(200.0F - prey.getHealth() >= 6.0F, "the first wave hurts: " + (200.0F - prey.getHealth()));
        check(prey.getDeltaMovement().x > 0.5, "thrown away from her: " + prey.getDeltaMovement());
        check(com.kolodkingal.enhanced.fantastic.SueAbilities.PUSH_RANGE >= 30, "far: 30 blocks");
        // 3.26.3 (Eilon): five more waves, half a second apart; 3.27.1 (Eilon): three hearts a push, 20 seconds apart
        float first = prey.getHealth();
        helper.runAfterDelay(com.kolodkingal.enhanced.fantastic.SueAbilities.PUSH_GAP * 2 + 3, () -> {
            check(prey.getHealth() == first,
                    "the later waves push but hurt no more: three hearts a push: " + (200.0F - prey.getHealth()));
            check(!Powers.get(sue).isReady(com.kolodkingal.enhanced.custom.HeroAbility.SUE_PUSH, sue.level().getGameTime() + 300),
                    "20 seconds before the next push");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void suesShieldKeepsThoseInsideAndOthersOut(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer sue = hero(f, 5.5, 5.5, Power.INVISIBLE_WOMAN);
        Husk friend = husk(helper, 7.5, 5.5);
        Husk outside = husk(helper, 13.5, 5.5);
        friend.setNoAi(true);
        outside.setNoAi(true);
        WolverineTests.press(sue, 5, false);
        check(Powers.get(sue).is(Live.SUE_SHIELD), "N: the shield is up");
        check(com.kolodkingal.enhanced.fantastic.SueShield.shielded(friend) && com.kolodkingal.enhanced.fantastic.SueShield.shielded(sue),
                "the one who was inside is shielded with her");
        check(!com.kolodkingal.enhanced.fantastic.SueShield.shielded(outside), "not the one outside");
        float before = friend.getHealth();
        friend.hurt(f.level().damageSources().mobAttack(outside), 5.0F);
        check(friend.getHealth() == before, "a blow from outside does not reach him");
        check(com.kolodkingal.enhanced.fantastic.SueShield.health(sue) == com.kolodkingal.enhanced.fantastic.SueShield.HEALTH - 5.0F,
                "the shield takes it: " + com.kolodkingal.enhanced.fantastic.SueShield.health(sue));
        Vec3 in = helper.absoluteVec(new Vec3(5.5, FLOOR, 8.5));
        outside.teleportTo(in.x, in.y, in.z);
        com.kolodkingal.enhanced.fantastic.SueShield.serverTick(f.level().getServer());
        Vec3 mid = sue.position().add(0, 1, 0);
        check(outside.position().add(0, outside.getBbHeight() * 0.5, 0).distanceTo(mid) > com.kolodkingal.enhanced.fantastic.SueShield.RADIUS,
                "nobody gets in: " + outside.position());
        TestKit.lookAt(sue, friend);
        WolverineTests.press(sue, 5, true);
        check(!com.kolodkingal.enhanced.fantastic.SueShield.shielded(friend), "Sneak + N throws him out");
        WolverineTests.press(sue, 5, false);
        check(!Powers.get(sue).is(Live.SUE_SHIELD) && com.kolodkingal.enhanced.fantastic.SueShield.health(sue) < 0, "N again lowers it");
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
        for (Role role : new Role[]{Role.REED, Role.SUE, Role.JOHNNY, Role.BEN, Role.HERBIE}) {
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
        // 3.27.1 (Yuval): nobody could get in, in the game: it refuses riders on a type it cannot save
        check(com.kolodkingal.enhanced.registry.ModEntities.FLYING_CAR.get().canSerialize()
                && com.kolodkingal.enhanced.registry.ModEntities.FANTASTIC_ROCKET.get().canSerialize(), "the car and the rocket take riders");
        check(driver.startRiding(car) && driver.getVehicle() == car && car.getFirstPassenger() == driver, "the first one in drives");
        // 3.27.1: the server flies it from the keys its driver's client sends
        Vec3 start = car.position();
        com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.input(driver, 0, 0, 1);
        for (int i = 0; i < 20; i++) {
            car.tick();
        }
        check(car.getY() > start.y + 1.0, "Space lifts it, on the server: " + start + " -> " + car.position());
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

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herbieHeatsWhatYouBringAndBringsItHot(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(5.5, FLOOR, 5.5, Power.NONE);
        com.kolodkingal.enhanced.fantastic.world.FantasticTalk.register();
        Vec3 at = helper.absoluteVec(new Vec3(8.5, FLOOR, 5.5));
        com.kolodkingal.enhanced.asgard.npc.AsgardianEntity herbie = com.kolodkingal.enhanced.registry.ModEntities.ASGARDIAN.get().create(f.level());
        herbie.setRole(Role.HERBIE, 0);
        herbie.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        check(f.level().addFreshEntity(herbie), "H.E.R.B.I.E. is there");
        f.onClose(herbie::discard);
        player.getInventory().clearContent();
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEEF, 2));
        check(com.kolodkingal.enhanced.fantastic.world.HerbieKitchen.order(player, herbie), "he takes the order");
        check(!com.kolodkingal.enhanced.fantastic.world.HerbieKitchen.order(player, herbie), "one meal at a time");
        check(player.getInventory().countItem(net.minecraft.world.item.Items.BEEF) == 1, "he took one raw beef to cook");
        helper.runAfterDelay(com.kolodkingal.enhanced.fantastic.world.HerbieKitchen.HEAT_TICKS + 5, () -> {
            check(player.getInventory().countItem(net.minecraft.world.item.Items.COOKED_BEEF) == 1, "and brings it back cooked");
            check(herbie.getMainHandItem().isEmpty() && !com.kolodkingal.enhanced.fantastic.world.HerbieKitchen.pending(player), "done");
            helper.succeed();
        });
    }

    private static boolean solid(net.minecraft.world.level.block.state.BlockState state) {
        return state != null && !state.isAir();
    }
}
