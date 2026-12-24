package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.shangchi.RingEntity;
import com.kolodkingal.enhanced.shangchi.RingPool;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities.Act;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Shang-Chi (3.36): the ten rings are counted off his arms and back on; the shot, the steps, the whip, the capture, the
 * shield, the vortex and the ringed fist; and with too few rings nothing works. Server-safe.
 */
public final class ShangChiTests {
    private static final String BATCH = "shang_chi";

    private static ServerPlayer shangChi(TestKit.Fixture f, double x, double z) {
        ServerPlayer shang = f.player(x, FLOOR, z, Power.SHANG_CHI);
        f.onClose(() -> HeroLifecycle.onLogout(shang));
        // (a world of the first builds still has their extra health saved on him: it must go)
        shang.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(
                new AttributeModifier(ShangChiAbilities.OLD_HEALTH, 8.0, AttributeModifier.Operation.ADD_VALUE));
        PowerTicker.applyPassives(shang, Powers.get(shang));
        shang.doTick();
        shang.setHealth(shang.getMaxHealth());
        return shang;
    }

    private static List<RingEntity> away(ServerPlayer near) {
        return near.serverLevel().getEntitiesOfClass(RingEntity.class, near.getBoundingBox().inflate(40.0), r -> r.ownerId() == near.getId());
    }

    private static float lost(LivingEntity e) {
        return WolverineTests.lost(e);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theRingsAreCounted(GameTestHelper helper) {
        RingPool pool = new RingPool();
        check(pool.main() == 5 && pool.off() == 5 && pool.left() == 10, "five on each arm");
        RingPool.Loan whip = pool.take(5, true);
        check(whip != null && pool.main() == 0 && pool.off() == 5, "the whip takes one arm's five");
        RingPool.Loan shot = pool.take(2, false);
        check(shot != null && pool.left() == 3 && pool.take(5, true) == null && pool.left() == 3, "with three left, five cannot be taken, and none is lost");
        pool.comeBack(whip, 20);
        pool.tick(19);
        check(pool.left() == 3, "still flying back");
        check(pool.tick(20) && pool.left() == 8, "and home");
        pool.giveBack(shot);
        check(pool.main() == 5 && pool.off() == 5, "all ten again");
        check(Variants.of(Power.SHANG_CHI).stream().map(Variant::id).toList().equals(List.of("mcu", "doomsday", "comics", "own")), "his three looks");
        check(HeroAbility.of(Power.SHANG_CHI).size() == 8 && !Power.SHANG_CHI.canFly(), "five keys, the capture, the fist and the body, no flight");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theShotStrikesAndComesBack(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 2.5, 5.5);
        check(shang.getMaxHealth() == 20.0F, "no extra health: " + shang.getMaxHealth());
        check(shang.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.13
                && shang.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 7.0, "fast and strong");
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        TestKit.lookAt(shang, husk);
        WolverineTests.press(shang, 1, false);
        check(ShangChiAbilities.rings(shang) == 8 && away(shang).size() == 2, "two rings fly, eight are left: " + ShangChiAbilities.rings(shang));
        WolverineTests.step(helper, 40, () -> {
            check(lost(husk) >= ShangChiAbilities.SHOT_DAMAGE, "they struck the husk: " + lost(husk));
            check(ShangChiAbilities.rings(shang) == 10 && away(shang).isEmpty(), "and are back on his arms: " + ShangChiAbilities.rings(shang));
            helper.succeed();
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theStepsHoldHimInTheAir(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 5.5, 5.5);
        WolverineTests.press(shang, 2, false);
        check(ShangChiAbilities.stepping(shang) && ShangChiAbilities.rings(shang) == 8, "two rings carry him");
        Vec3 high = shang.position().add(0.0, 5.0, 0.0);
        shang.moveTo(high.x, high.y, high.z);
        shang.setOnGround(false);
        shang.fallDistance = 5.0F;
        WolverineTests.step(helper, 3, () -> {
            List<RingEntity> steps = away(shang).stream().filter(RingEntity::solid).toList();
            check(!steps.isEmpty(), "a ring lies down under him");
            RingEntity step = steps.get(0);
            check(step.canBeCollidedWith() && step.top() < high.y && step.top() > high.y - 3.0, "solid, a little under his feet: " + step.top() + " / " + high.y);
            check(shang.fallDistance < 1.0F, "his fall is forgotten: " + shang.fallDistance);
            ShangChiAbilities.leapt(shang);
            check(away(shang).stream().filter(RingEntity::solid).count() <= 2, "never more than two steps");
            WolverineTests.press(shang, 2, false);
            check(!ShangChiAbilities.stepping(shang) && away(shang).stream().noneMatch(RingEntity::solid), "called back");
            WolverineTests.step(helper, 40, () -> {
                check(ShangChiAbilities.rings(shang) == 10 && away(shang).isEmpty(), "all ten on his arms");
                helper.succeed();
            }, shang);
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theWhipLashesAndTooFewRingsDoNothing(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 7.5, 5.5);
        TestKit.lookAt(shang, husk);
        WolverineTests.press(shang, 3, false);
        check(ShangChiAbilities.acting(shang) == Act.LASH && ShangChiAbilities.rings(shang) == 5, "five rings in the whip");
        AbilityHandler.onKey(shang, 4, true);
        AbilityHandler.onKey(shang, 4, false);
        check(ShangChiAbilities.acting(shang) == Act.LASH && ShangChiAbilities.rings(shang) == 5, "no shield meanwhile");
        WolverineTests.press(shang, 1, false);
        WolverineTests.press(shang, 2, false);
        check(ShangChiAbilities.rings(shang) == 1, "the shot and the steps take four more: " + ShangChiAbilities.rings(shang));
        WolverineTests.step(helper, 12, () -> {
            check(lost(husk) >= ShangChiAbilities.WHIP_DAMAGE, "the husk is lashed: " + lost(husk));
            helper.succeed();
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theWhipHoldsAndDisarms(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 7.5, 5.5);
        husk.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        TestKit.lookAt(shang, husk);
        WolverineTests.press(shang, 3, true);
        check(ShangChiAbilities.acting(shang) == Act.CATCH && husk.getMainHandItem().isEmpty(), "caught, and its sword is gone");
        WolverineTests.step(helper, 10, () -> {
            check(husk.hasEffect(ModEffects.RING_BOUND), "it is bound");
            WolverineTests.press(shang, 3, false);
            check(ShangChiAbilities.acting(shang) == Act.NONE && !husk.hasEffect(ModEffects.RING_BOUND)
                    && lost(husk) >= ShangChiAbilities.HURL_DAMAGE, "V again hurls it: " + lost(husk));
            helper.succeed();
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theShieldGuardsOneSide(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 5.5, 5.5);
        Husk before = WolverineTests.husk(helper, 8.5, 5.5);
        Husk behind = WolverineTests.husk(helper, 2.5, 5.5);
        TestKit.lookAt(shang, before);
        AbilityHandler.onKey(shang, 4, true);
        check(ShangChiAbilities.acting(shang) == Act.SHIELD && ShangChiAbilities.rings(shang) == 0, "all ten spin before him");
        TestKit.clearSpawnInvulnerability(shang);
        shang.hurt(shang.damageSources().mobAttack(before), 6.0F);
        check(shang.getHealth() == shang.getMaxHealth(), "nothing from the front: " + shang.getHealth());
        shang.hurt(shang.damageSources().mobAttack(behind), 6.0F);
        check(shang.getHealth() < shang.getMaxHealth(), "his back is open");
        WolverineTests.step(helper, 8, () -> {
            check(ShangChiAbilities.acting(shang) == Act.SHIELD, "while the key is held");
            AbilityHandler.onKey(shang, 4, false);
            check(ShangChiAbilities.acting(shang) == Act.NONE, "and no longer");
            WolverineTests.step(helper, 8, () -> {
                check(ShangChiAbilities.rings(shang) == 10, "the rings are back: " + ShangChiAbilities.rings(shang));
                helper.succeed();
            }, shang);
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theVortexHoldsAndExplodes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 2.5, 5.5);
        Husk husk = WolverineTests.husk(helper, 9.5, 5.5);
        TestKit.lookAt(shang, husk);
        WolverineTests.press(shang, 5, false);
        check(ShangChiAbilities.rings(shang) == 0 && ShangChiAbilities.acting(shang) == Act.VORTEX_FLY, "all ten fly to it");
        WolverineTests.step(helper, 20, () -> {
            check(ShangChiAbilities.acting(shang) == Act.VORTEX_SPIN && husk.hasEffect(ModEffects.RING_BOUND), "it is held in the vortex");
            check(lost(husk) == 0.0F, "not hurt yet");
            WolverineTests.step(helper, 75, () -> {
                check(lost(husk) > ShangChiAbilities.VORTEX_MOST * 0.9F, "the full charge goes off in it: " + lost(husk));
                WolverineTests.step(helper, 25, () -> {
                    check(ShangChiAbilities.rings(shang) == 10 && ShangChiAbilities.acting(shang) == Act.NONE, "and the rings are back");
                    helper.succeed();
                }, shang);
            }, shang);
        }, shang);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theFistIsHarderWithRings(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer shang = shangChi(f, 4.5, 5.5);
        Husk ringed = WolverineTests.husk(helper, 6.0, 5.5);
        Husk bare = WolverineTests.husk(helper, 4.5, 7.0);
        TestKit.lookAt(shang, ringed);
        TestKit.chargeAttack(shang);
        shang.attack(ringed);
        WolverineTests.press(shang, 3, false); // (the whip takes the five of that arm)
        TestKit.lookAt(shang, bare);
        TestKit.chargeAttack(shang);
        shang.attack(bare);
        float more = lost(ringed) - lost(bare);
        TestKit.assertNear(more, 5 * ShangChiAbilities.PUNCH_PER_RING, 0.6, "what five rings add to the blow (" + lost(ringed) + " / " + lost(bare) + ")");
        helper.succeed();
    }
}
