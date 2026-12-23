package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.FireStops;
import com.kolodkingal.enhanced.fantastic.SueShield;
import com.kolodkingal.enhanced.fantastic.TorchAbilities;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * (3.32.1, Yuval) Shields stop the Human Torch's fire (one held up, and a dome), and the Invisible Woman's force shield
 * works like a shield: beams, blasts, shots, effects and pushes from outside stop at it and wear it down. Server-safe.
 */
public final class ShieldTests {
    private static final String BATCH = "shields";

    /** A husk that holds a shield up towards the west (yaw 90), where the Torch stands. */
    private static Husk shieldBearer(GameTestHelper helper, double x, double z) {
        Husk husk = FantasticTests.husk(helper, x, z);
        husk.setYRot(90.0F);
        husk.setYHeadRot(90.0F);
        husk.setYBodyRot(90.0F);
        husk.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        husk.startUsingItem(InteractionHand.OFF_HAND);
        return husk;
    }

    private static void unhurt(LivingEntity e, String what) {
        check(e.getHealth() == e.getMaxHealth(), what + " is not hurt: " + e.getHealth());
        check(e.getRemainingFireTicks() <= 0, what + " does not burn: " + e.getRemainingFireTicks());
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void aShieldHeldUpStopsTheTorchsFire(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer johnny = FantasticTests.hero(f, 3.5, 10.5, Power.HUMAN_TORCH);
        Husk bearer = shieldBearer(helper, 8.5, 10.5);
        Husk behind = FantasticTests.husk(helper, 13.5, 10.5);
        TestKit.look(johnny, TestKit.EAST, 0.0F);
        WolverineTests.step(helper, 8, () -> {
            check(bearer.isBlocking() && FireStops.heldUp(bearer, johnny.getEyePosition()), "the shield is up, towards him");
            AbilityHandler.onKey(johnny, 1, true);
            WolverineTests.step(helper, 24, () -> {
                unhurt(bearer, "the one with the shield (the blast)");
                unhurt(behind, "the one behind the shield (the blast)");
                AbilityHandler.onKey(johnny, 1, false);
                AbilityHandler.onKey(johnny, 3, true);
                AbilityHandler.onKey(johnny, 3, false);
                WolverineTests.step(helper, 20, () -> {
                    unhurt(bearer, "the one with the shield (the fireball)");
                    check(TorchAbilities.supernova(johnny, Powers.get(johnny), johnny.level().getGameTime()), "the nova goes off");
                    unhurt(bearer, "the one with the shield (the nova)");
                    check(behind.getHealth() < 200.0F && behind.getRemainingFireTicks() > 0, "one with no shield burns");
                    bearer.stopUsingItem();
                    float before = bearer.getHealth();
                    AbilityHandler.onKey(johnny, 1, false);
                    check(FireStops.heldEnd(johnny, johnny.getEyePosition(), behind.getEyePosition()).equals(behind.getEyePosition()),
                            "a shield that is down stops nothing");
                    check(before == 200.0F, "still whole");
                    helper.succeed();
                }, johnny);
            }, johnny);
        }, johnny);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void theTorchsBlastBurnsWhoeverHasNoShield(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer johnny = FantasticTests.hero(f, 3.5, 10.5, Power.HUMAN_TORCH);
        Husk prey = FantasticTests.husk(helper, 8.5, 10.5);
        TestKit.look(johnny, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(johnny, 1, true);
        WolverineTests.step(helper, 12, () -> {
            check(prey.getHealth() < 200.0F && prey.getRemainingFireTicks() > 0, "hurt and alight: " + prey.getHealth());
            AbilityHandler.onKey(johnny, 1, false);
            helper.succeed();
        }, johnny);
    }

    @EnhancedTest(template = ARENA, batch = "shields_pvp_doom", timeoutTicks = 200)
    public static void doomsDomeEndsTheTorchsBlast(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.pvp(true);
        ServerPlayer doom = FantasticTests.hero(f, 12.5, 10.5, Power.DOCTOR_DOOM);
        ServerPlayer johnny = FantasticTests.hero(f, 2.5, 10.5, Power.HUMAN_TORCH);
        WolverineTests.press(doom, 4, true);
        check(com.kolodkingal.enhanced.doom.DoomMagic.domeUp(doom), "his dome is up");
        TestKit.look(johnny, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(johnny, 1, true);
        WolverineTests.step(helper, 12, () -> {
            Vec3 end = FireStops.streamEnd(johnny, 40.0, 1.0F);
            AbilityHandler.onKey(johnny, 1, false);
            check(end.distanceTo(johnny.getEyePosition()) < 4.0, "the blast ends at the dome: " + end.distanceTo(johnny.getEyePosition()));
            check(doom.getHealth() == doom.getMaxHealth() && doom.getRemainingFireTicks() <= 0, "Doom is not touched");
            com.kolodkingal.enhanced.doom.DoomMagic.endDome(doom);
            helper.succeed();
        }, johnny, doom);
    }

    @EnhancedTest(template = ARENA, batch = "shields_pvp_sue", timeoutTicks = 200)
    public static void suesDomeStopsTheTorchsFireAndWearsDown(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.pvp(true);
        ServerPlayer sue = FantasticTests.hero(f, 14.5, 10.5, Power.INVISIBLE_WOMAN);
        ServerPlayer johnny = FantasticTests.hero(f, 4.5, 10.5, Power.HUMAN_TORCH);
        Husk friend = FantasticTests.husk(helper, 12.5, 10.5);
        WolverineTests.press(sue, 5, false);
        check(SueShield.shielded(friend), "he is in the dome");
        TestKit.look(johnny, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(johnny, 1, true);
        WolverineTests.step(helper, 12, () -> {
            AbilityHandler.onKey(johnny, 1, false);
            unhurt(friend, "the one in the dome (the blast)");
            float left = SueShield.health(sue);
            check(left > 0 && left < SueShield.HEALTH, "the dome takes the blast: " + left);
            AbilityHandler.onKey(johnny, 3, true);
            AbilityHandler.onKey(johnny, 3, false);
            WolverineTests.step(helper, 14, () -> {
                unhurt(friend, "the one in the dome (the fireball)");
                float now = SueShield.health(sue);
                check(now > 0 && now < left, "and the fireball: " + now);
                check(TorchAbilities.supernova(johnny, Powers.get(johnny), johnny.level().getGameTime()), "the nova goes off");
                unhurt(friend, "the one in the dome (the nova)");
                unhurt(sue, "Sue (the nova)");
                check(SueShield.health(sue) < now, "and the nova, once: " + SueShield.health(sue));
                WolverineTests.press(sue, 5, false);
                helper.succeed();
            }, johnny, sue);
        }, johnny, sue);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 200)
    public static void suesDomeStopsShotsBlastsEffectsAndPushes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer sue = FantasticTests.hero(f, 14.5, 10.5, Power.INVISIBLE_WOMAN);
        Husk friend = FantasticTests.husk(helper, 12.5, 10.5);
        Husk foe = FantasticTests.husk(helper, 4.5, 10.5);
        friend.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        WolverineTests.press(sue, 5, false);
        Vec3 stood = friend.position();
        friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1), foe);
        check(!friend.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a curse from outside does not take");
        StonePowers.shove(friend, foe.position(), 2.0, 0.5, foe);
        check(friend.getDeltaMovement().horizontalDistance() < 0.1, "nor does a push: " + friend.getDeltaMovement());
        Arrow arrow = new Arrow(EntityType.ARROW, f.level());
        arrow.setOwner(foe);
        arrow.setPos(foe.getX() + 1.0, friend.getEyeY(), friend.getZ());
        arrow.setDeltaMovement(3.0, 0.0, 0.0);
        f.level().addFreshEntity(arrow);
        WolverineTests.step(helper, 6, () -> {
            check(!arrow.isAlive(), "the arrow is stopped");
            unhurt(friend, "the one in the dome (the arrow)");
            float left = SueShield.health(sue);
            check(left == SueShield.HEALTH - SueShield.SHOT_COST, "it cost the dome once: " + left);
            Vec3 at = helper.absoluteVec(new Vec3(8.6, FLOOR + 1.0, 10.5));
            f.level().explode(foe, at.x, at.y, at.z, 4.0F, false, Level.ExplosionInteraction.NONE);
            unhurt(friend, "the one in the dome (the blast)");
            check(SueShield.health(sue) < left, "the dome takes the blast: " + SueShield.health(sue));
            check(friend.position().distanceTo(stood) < 0.3 && friend.getDeltaMovement().horizontalDistance() < 0.1, "he stands where he stood");
            WolverineTests.press(sue, 5, false);
            helper.succeed();
        }, sue);
    }
}
