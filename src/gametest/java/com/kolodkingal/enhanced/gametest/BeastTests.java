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
        check(HeroAbility.of(Power.BEAST).size() == 6, "4 keys (3.28: the Claw Dash), his body and (3.34.5) his Track: " + HeroAbility.of(Power.BEAST).size());
        for (int key = 1; key <= 3; key++) {
            check(HeroAbility.at(Power.BEAST, key) != null, "key " + key + " has a row");
        }
        check(HeroAbility.at(Power.BEAST, 4) == HeroAbility.BEAST_DASH && HeroAbility.at(Power.BEAST, 5) == null,
                "Yuval: B is the Claw Dash (3.28), no roar on N");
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

    /** 3.28 (Yuval): back climbs down, no key hangs still, Sneak lets go. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void onTheWallBackGoesDownAndNoKeyHangs(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 5.5, 5.5);
        for (int y = 0; y < 5; y++) {
            helper.setBlock(new BlockPos(6, FLOOR_Y() + y, 5), Blocks.STONE);
        }
        hank.setPos(helper.absoluteVec(new Vec3(5.69, FLOOR + 2.0, 5.5)));
        hank.setOnGround(false);
        hank.horizontalCollision = false;
        hank.zza = 0.0F;
        check(BeastAbilities.climb(hank) && Math.abs(hank.getDeltaMovement().y) < 1.0E-6, "no key: he hangs still");
        hank.zza = -1.0F;
        check(BeastAbilities.climb(hank) && hank.getDeltaMovement().y < -0.1, "back: down the wall");
        check(hank.getDeltaMovement().x >= 0.0, "and he does not drift off it: " + hank.getDeltaMovement());
        hank.zza = 0.0F;
        hank.setShiftKeyDown(true);
        check(!BeastAbilities.climb(hank), "Sneak lets go");
        helper.succeed();
    }

    /** 3.28 (Yuval: "be in the ceiling"): he hangs from a ceiling and walks along it; Sneak drops him. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void heHangsFromTheCeilingAndWalksAlongIt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 5.5, 5.5);
        int roof = FLOOR_Y() + 4;
        for (int x = 3; x <= 8; x++) {
            for (int z = 3; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, roof, z), Blocks.STONE);
            }
        }
        double feet = roof - 1.8 - 0.05;
        hank.setPos(helper.absoluteVec(new Vec3(5.5, feet, 5.5)));
        hank.setOnGround(false);
        check(BeastAbilities.ceiling(hank) != null, "the stone over his head is a ceiling");
        check(BeastAbilities.onCeiling(hank, data(hank)), "he hangs from it");
        hank.zza = 1.0F;
        hank.setYRot(0.0F);
        check(BeastAbilities.climb(hank) && hank.getDeltaMovement().y > 0.0, "he holds on (pushed up to it)");
        check(hank.getDeltaMovement().horizontalDistance() > 0.1, "and walks along it: " + hank.getDeltaMovement());
        check(BeastAbilities.fallGuarded(hank), "no fall hurts him under it");
        hank.setShiftKeyDown(true);
        check(!BeastAbilities.onCeiling(hank, data(hank)) && !BeastAbilities.climb(hank), "Sneak drops him");
        hank.setShiftKeyDown(false);
        // (in a passage two blocks high a jump does not stick him to its roof)
        helper.setBlock(new BlockPos(5, roof - 3, 5), Blocks.STONE);
        hank.setPos(helper.absoluteVec(new Vec3(5.5, feet, 5.5)));
        check(!BeastAbilities.onCeiling(hank, data(hank)), "no room under his feet: no hanging");
        helper.succeed();
    }

    /** 3.28 (Yuval): B, the Claw Dash: he dashes at the husk and his claws take two and a half hearts. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 80)
    public static void bDashesAtTheEnemyWithTheClaws(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer hank = beast(f, 3.5, 5.5);
        Husk prey = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(10.5, FLOOR, 5.5));
        prey.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        prey.setHealth(100.0F);
        TestKit.lookAt(hank, prey);
        WolverineTests.press(hank, 4, false);
        check(BeastAbilities.dashing(hank), "he dashes");
        check(!data(hank).isReady(HeroAbility.BEAST_DASH, hank.level().getGameTime()), "its cooldown runs");
        WolverineTests.until(helper, 40, () -> prey.getUUID().equals(BeastAbilities.lastDashed(hank)), () -> {
            float lost = 100.0F - prey.getHealth();
            check(lost >= BeastAbilities.DASH_DAMAGE - 0.01F && lost <= BeastAbilities.DASH_DAMAGE * 1.6F,
                    "two and a half hearts of claws: " + lost);
            check(!BeastAbilities.dashing(hank), "and the dash ends there");
            helper.succeed();
        }, hank);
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
