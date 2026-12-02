package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.beast.BeastAbilities;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Beast (3.22): his three looks on one body, his body (three hearts more, stronger, faster, quick healing), the wall
 * climb, the pounce (3.23.1: Wolverine's leap) with the claws and the throw, the scent (3.23.1: with trails, and Sneak +
 * V tracks); B and N are empty since 3.23.1. Server-safe.
 */
public final class BeastTests {
    private static final String BATCH = "beast";

    static ServerPlayer beast(TestKit.Fixture f, double x, double z) {
        ServerPlayer hank = f.player(x, FLOOR, z, Power.BEAST);
        f.onClose(() -> HeroLifecycle.onLogout(hank));
        hank.doTick();
        hank.setHealth(hank.getMaxHealth());
        return hank;
    }

    static PowerData data(ServerPlayer p) {
        return Powers.get(p);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void beastHasThreeLooksAndThreeKeys(GameTestHelper helper) {
        List<Variant> looks = Variants.of(Power.BEAST);
        check(looks.size() == 4, "classic, film, lab and the own skin: " + looks.size());
        check(looks.get(0).id().equals("classic") && looks.get(1).id().equals("film") && looks.get(2).id().equals("lab"),
                "in Eilon's order");
        check(!Power.BEAST.canFly() && Power.BEAST.flightAbility() == -1, "he does not fly");
        check(HeroAbility.of(Power.BEAST).size() == 4, "3 keys and his body: " + HeroAbility.of(Power.BEAST).size());
        for (int key = 1; key <= 3; key++) {
            check(HeroAbility.at(Power.BEAST, key) != null, "key " + key + " has a row");
        }
        check(HeroAbility.at(Power.BEAST, 4) == null && HeroAbility.at(Power.BEAST, 5) == null,
                "Yuval: no bound and no roar on B and N");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hisBodyIsStrongerFasterAndHealsFast(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 5.5, 5.5);
        check(hank.getMaxHealth() >= 26.0F, "three hearts more: " + hank.getMaxHealth());
        check(hank.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 5.0, "stronger: " + hank.getAttributeValue(Attributes.ATTACK_DAMAGE));
        check(hank.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.1 * 1.15, "faster: " + hank.getAttributeValue(Attributes.MOVEMENT_SPEED));
        hank.setHealth(10.0F);
        WolverineTests.step(helper, 61, () -> {
            check(hank.getHealth() >= 12.0F, "he healed at least 2 in 3 seconds: " + hank.getHealth());
            helper.succeed();
        }, hank);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theClimbIsOnAndRTurnsItOff(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 5.5, 5.5);
        check(BeastAbilities.climbs(hank, data(hank)), "on from the start");
        helper.setBlock(new BlockPos(6, FLOOR_Y(), 5), Blocks.GLASS);
        helper.setBlock(new BlockPos(6, FLOOR_Y() + 1, 5), Blocks.GLASS);
        hank.setPos(helper.absoluteVec(new Vec3(5.69, FLOOR, 5.5)));
        check(BeastAbilities.wall(hank) != null, "the glass beside him is a wall he can climb");
        hank.horizontalCollision = true;
        check(BeastAbilities.climb(hank) && hank.getDeltaMovement().y > 0.1, "he goes up it");
        WolverineTests.press(hank, 1, false);
        check(data(hank).toggle(Toggle.BEAST_CLIMB_OFF) && !BeastAbilities.climbs(hank, data(hank)), "R: off");
        WolverineTests.press(hank, 1, false);
        check(BeastAbilities.climbs(hank, data(hank)), "R again: on");
        helper.succeed();
    }

    private static int FLOOR_Y() {
        return (int) Math.floor(FLOOR);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 140)
    public static void thePounceClawsAndThrows(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 3.5, 3.5);
        Husk prey = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(10.5, FLOOR, 3.5));
        prey.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        prey.setHealth(200.0F);
        TestKit.lookAt(hank, prey);
        WolverineTests.press(hank, 2, false);
        check(BeastAbilities.pouncing(hank) && data(hank).is(Live.BEAST_POUNCING), "he leaps");
        check(com.kolodkingal.enhanced.wolverine.Pounce.leaping(hank), "Wolverine's leap");
        Vec3 start = prey.position();
        WolverineTests.until(helper, 80, () -> !BeastAbilities.pouncing(hank), () -> {
            check(prey.getUUID().equals(BeastAbilities.lastThrown(hank)), "he caught and threw the husk");
            float lost = 200.0F - prey.getHealth();
            check(lost >= BeastAbilities.CLAW_DAMAGE, "the claws and the throw: " + lost);
            check(prey.getDeltaMovement().horizontalDistance() > 0.5 || prey.position().distanceTo(start) > 2.0,
                    "hurled: " + prey.getDeltaMovement());
            helper.succeed();
        }, hank);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theScentFindsCreaturesAndAnimals(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 3.5, 3.5);
        TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(12.5, FLOOR, 12.5));
        TestKit.spawnWithNoFreeWill(helper, EntityType.COW, new Vec3(10.5, FLOOR, 4.5));
        WolverineTests.press(hank, 3, false);
        check(data(hank).is(Live.BEAST_SCENT), "his nose is open");
        List<LivingEntity> smelled = BeastAbilities.smell(hank, 30);
        check(smelled.stream().anyMatch(e -> e instanceof Zombie) && smelled.stream().anyMatch(e -> e instanceof Cow),
                "a monster and an animal: " + smelled);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sneakVTracksAScentAsWolverineDoes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 3.5, 3.5);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(10.5, FLOOR, 3.5));
        TestKit.lookAt(hank, zombie);
        WolverineTests.press(hank, 3, true);
        check(zombie.getUUID().equals(com.kolodkingal.enhanced.wolverine.Senses.tracked(hank)), "he has its scent");
        WolverineTests.press(hank, 3, true);
        check(com.kolodkingal.enhanced.wolverine.Senses.tracked(hank) == null && !data(hank).isReady(HeroAbility.BEAST_SCENT,
                hank.level().getGameTime()), "Sneak + V again: Track ends, his nose rests");
        helper.succeed();
    }

}
