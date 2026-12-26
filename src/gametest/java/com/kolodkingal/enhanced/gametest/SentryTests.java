package com.kolodkingal.enhanced.gametest;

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
import com.kolodkingal.enhanced.sentry.SentryAbilities;
import com.kolodkingal.enhanced.sentry.SentryAbilities.Punch;
import com.kolodkingal.enhanced.sentry.SentryEvents;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The Sentry (3.37): his body, what does nothing to him and what does three times as much, the Sun Gaze, the telekinesis, the
 * Flying Punch, and the Void: the meter that fills and drains, and the ten minutes in which he is not himself. Server-safe.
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
        check(HeroAbility.of(Power.SENTRY).size() == 8 && Power.SENTRY.canFly(), "three keys, the body, four more, and the flight");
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
            check(lost(husk) >= 8.0F && husk.isOnFire(), "it burns: " + lost(husk));
            check(Powers.get(bob).voidLevel() > 5.0F, "and the meter rises: " + Powers.get(bob).voidLevel());
            AbilityHandler.onKey(bob, 1, false);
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
        check(Powers.get(bob).voidLevel() >= 8.0F, "it costs him");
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
            check(Powers.get(bob).voidLevel() > 15.0F, "it costs him");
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
        check(SentryAbilities.punch(bob) == Punch.NONE && Powers.get(bob).voidLevel() == 0.0F, "nothing is spent");
        check(WolverineTests.told(bob, "message.enhanced.sentry.no_target"), "and he is told");
        helper.succeed();
    }

    // ---- the Void ----

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 240)
    public static void aLittleDrainsAndMuchStays(GameTestHelper helper) {
        check(SentryVoid.drain(50, 50) == 0.0F && SentryVoid.drain(50, 200) > 0.0F, "a little drains soon");
        check(SentryVoid.drain(150, 200) == 0.0F && SentryVoid.drain(150, 1000) > 0.0F, "more waits longer");
        check(SentryVoid.drain(250, 1000) == 0.0F && SentryVoid.drain(250, 3000) > 0.0F, "much stays very long");
        check(SentryVoid.drain(250, 3000) < SentryVoid.drain(150, 3000) && SentryVoid.drain(150, 3000) < SentryVoid.drain(50, 3000), "and goes slower");
        check(SentryVoid.FULL == 300 && SentryVoid.TICKS == 12000, "300, and ten minutes");
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 5.5, 5.5);
        PowerData data = Powers.get(bob);
        SentryVoid.setLevel(bob, data, 20.0F);
        WolverineTests.step(helper, 60, () -> {
            check(data.voidLevel() == 20.0F, "not yet: " + data.voidLevel());
            WolverineTests.step(helper, 80, () -> {
                check(data.voidLevel() < 20.0F && data.voidLevel() > 10.0F, "it drains: " + data.voidLevel());
                helper.succeed();
            }, bob);
        }, bob);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 240)
    public static void whenItIsFullTheVoidTakesHim(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = sentry(f, 3.5, 5.5);
        PowerData data = Powers.get(bob);
        SentryVoid.setLevel(bob, data, 299.0F);
        check(!data.isVoid(), "not at 299");
        Husk husk = WolverineTests.husk(helper, 8.5, 5.5);
        SentryVoid.use(bob, data, 2.0F);
        check(data.isVoid() && data.voidTicks() == SentryVoid.TICKS && SentryVoid.has(bob), "the Void has him for ten minutes");
        TestKit.sentPackets(bob);
        WolverineTests.press(bob, 1, false);
        check(!SentryAbilities.gazing(bob) && WolverineTests.told(bob, "message.enhanced.sentry.no_control"), "his keys do nothing");
        WolverineTests.until(helper, 180, () -> lost(husk) >= 20.0F, () -> {
            check(data.isVoid() && data.voidTicks() < SentryVoid.TICKS, "and it attacks what is near, by itself");
            data.setVoid(SentryVoid.FULL, 1, bob.level().getGameTime());
            WolverineTests.step(helper, 2, () -> {
                check(!data.isVoid() && data.voidLevel() < 1.0F, "then he is himself, and the meter is empty: " + data.voidLevel());
                helper.succeed();
            }, bob);
        }, bob);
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
