package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.iceman.IceWorks;
import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;
import static com.kolodkingal.enhanced.gametest.TestKit.look;

/**
 * Iceman (3.21): his two looks, the Freeze Ray and the Ice Eruption, the ice slide, thermal vision, the ice body and the
 * giant, the great shield and the dome, the ice weapons and the ice prison, and the cold, heat and blasts that barely touch
 * him. Server-safe: no client class is loaded.
 */
public final class IcemanTests {
    private static void run(GameTestHelper helper, ServerPlayer player, int ticks, Runnable after) {
        for (int i = 1; i <= ticks; i++) {
            helper.runAfterDelay(i, () -> {
                player.tickCount++;
                PowerTicker.tick(player);
            });
        }
        helper.runAfterDelay(ticks + 1, after);
    }

    @EnhancedTest(template = ARENA)
    public static void icemanHasTwoLooksAndSlides(GameTestHelper helper) {
        List<Variant> looks = Variants.of(Power.ICEMAN);
        check(looks.size() == 3, "the film's leather suit, X-Men '97 and the own skin: " + looks.size());
        check(looks.get(0).id().equals("film") && looks.get(1).id().equals("animated"), "in Eilon's order");
        for (int i = 0; i < 2; i++) {
            int c = looks.get(i).color();
            check((c & 0xFF) > ((c >> 16) & 0xFF), "icy blue: " + Integer.toHexString(c));
        }
        check(Power.ICEMAN.canFly() && Power.ICEMAN.flightAbility() == 2, "he slides on G");
        check(HeroAbility.of(Power.ICEMAN).size() == 9, "5 rows and 4 Sneak variants: " + HeroAbility.of(Power.ICEMAN).size());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void theFreezeRayHurtsAndFreezesWhatHeLooksAt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(3.5, FLOOR, 10.5, Power.ICEMAN);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 10.5));
        look(iceman, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(iceman, 1, true);
        check(Powers.get(iceman).is(Live.ICEMAN_RAY), "R held: the ray of cold");
        run(helper, iceman, 24, () -> {
            float lost = zombie.getMaxHealth() - zombie.getHealth();
            check(lost >= 1.5 * IcemanConfig.RAY_DAMAGE.get() || !zombie.isAlive(), "it hurt the zombie more than once (less its armour): " + lost);
            check(zombie.hasEffect(ModEffects.FROZEN), "and froze it in ice");
            AbilityHandler.onKey(iceman, 1, false);
            check(!Powers.get(iceman).is(Live.ICEMAN_RAY), "let go: it stops");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theFreezeRayTurnsWaterToIce(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(3.5, FLOOR, 10.5, Power.ICEMAN);
        BlockPos water = helper.absolutePos(new BlockPos(7, (int) FLOOR - 1, 10));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        TestKit.lookAt(iceman, Vec3.atCenterOf(water));
        AbilityHandler.onKey(iceman, 1, true);
        run(helper, iceman, 3, () -> {
            check(level.getBlockState(water).is(Blocks.ICE), "the water froze: " + level.getBlockState(water));
            AbilityHandler.onKey(iceman, 1, false);
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theIceEruptionHurtsAndHurlsWhatIsInItsWay(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(2.5, FLOOR, 8.5, Power.ICEMAN);
        Husk husk = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(8.5, FLOOR, 8.5));
        look(iceman, TestKit.EAST, 0.0F);
        float before = husk.getHealth();
        double[] up = {0.0};
        for (int i = 1; i <= 12; i++) {
            helper.runAfterDelay(i, () -> up[0] = Math.max(up[0], husk.getDeltaMovement().y));
        }
        AbilityHandler.onKey(iceman, 1, true, true);
        check(IcemanAbilities.eruptionOf(iceman) != null, "Sneak + R: ice bursts out of the ground");
        check(!Powers.get(iceman).is(Live.ICEMAN_RAY), "(not the held ray)");
        check(!Powers.get(iceman).isReady(HeroAbility.ICEMAN_FREEZE, helper.getLevel().getGameTime()), "and it has a cooldown");
        run(helper, iceman, 12, () -> {
            float lost = before - husk.getHealth();
            check(lost >= IcemanConfig.ERUPTION_DAMAGE.get() * 0.9 || !husk.isAlive(), "it hurt hard: " + lost);
            check(up[0] > 0.5, "and hurled the husk up: " + up[0]);
            check(iceman.getHealth() == iceman.getMaxHealth(), "never him");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theIceBodyIsTougherFasterAndStronger(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        ServerPlayer plain = f.player(10.5, FLOOR, 8.5);
        AbilityHandler.onKey(iceman, 3, true);
        check(Powers.get(iceman).is(Live.ICEMAN_ICE), "V: his body turns to ice");
        check(iceman.getAttributeValue(Attributes.ARMOR) >= plain.getAttributeValue(Attributes.ARMOR) + IcemanConfig.ICE_ARMOR.get(), "tougher");
        check(iceman.getAttributeValue(Attributes.MOVEMENT_SPEED) > plain.getAttributeValue(Attributes.MOVEMENT_SPEED), "faster");
        check(iceman.getAttributeValue(Attributes.ATTACK_DAMAGE) > plain.getAttributeValue(Attributes.ATTACK_DAMAGE), "stronger");
        AbilityHandler.onKey(iceman, 3, true);
        check(!Powers.get(iceman).is(Live.ICEMAN_ICE), "V again: flesh again");
        check(iceman.getAttributeValue(Attributes.ARMOR) == plain.getAttributeValue(Attributes.ARMOR), "and his armour goes");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, timeoutTicks = 200)
    public static void theIceGiantGrowsWithTwiceTheHealthAndStrongerPowers(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        PowerData data = Powers.get(iceman);
        float health = iceman.getMaxHealth();
        double range = IcemanAbilities.rayRange(iceman, data);
        AbilityHandler.onKey(iceman, 3, true, true);
        check(data.is(Live.ICEMAN_GIANT) && data.is(Live.ICEMAN_ICE), "Sneak + V: the giant, in his ice body");
        run(helper, iceman, IcemanConfig.GIANT_GROW_TICKS.get() + 2, () -> {
            check(iceman.getScale() >= IcemanConfig.GIANT_SCALE.get() - 0.01, "grown: " + iceman.getScale());
            check(Math.abs(iceman.getMaxHealth() - health * IcemanConfig.GIANT_HEALTH.get()) < 0.01, "twice the health: " + iceman.getMaxHealth());
            check(IcemanAbilities.rayRange(iceman, data) > range * 2, "his powers reach further");
            check(IcemanAbilities.boost(iceman, data) == IcemanConfig.GIANT_POWER.get().floatValue(), "and are stronger");
            AbilityHandler.onKey(iceman, 3, true, true);
            run(helper, iceman, IcemanConfig.GIANT_GROW_TICKS.get() + 2, () -> {
                check(Math.abs(iceman.getScale() - 1.0F) < 0.01, "back to his own size: " + iceman.getScale());
                check(iceman.getMaxHealth() == health, "and health");
                helper.succeed();
            });
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theGreatShieldStopsBlowsFromBeforeHimOnly(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        TestKit.clearSpawnInvulnerability(iceman);
        look(iceman, TestKit.EAST, 0.0F);
        Zombie front = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(10.5, FLOOR, 8.5));
        Zombie back = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(6.5, FLOOR, 8.5));
        AbilityHandler.onKey(iceman, 4, true);
        check(Powers.get(iceman).is(Live.ICEMAN_SHIELD), "B: the great shield");
        float health = iceman.getHealth();
        iceman.hurt(iceman.damageSources().mobAttack(front), 6.0F);
        check(iceman.getHealth() == health, "a blow from before him is stopped");
        check(IcemanAbilities.shieldLeft(iceman) < IcemanConfig.SHIELD_HEALTH.get(), "and wears the shield");
        iceman.invulnerableTime = 0;
        iceman.hurt(iceman.damageSources().mobAttack(back), 6.0F);
        check(iceman.getHealth() < health, "one from behind is not");
        IcemanAbilities.wear(iceman, Powers.get(iceman), 10000.0F);
        check(!Powers.get(iceman).is(Live.ICEMAN_SHIELD), "worn out, it shatters");
        check(!Powers.get(iceman).isReady(HeroAbility.ICEMAN_SHIELD, helper.getLevel().getGameTime()), "and needs time to form again");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void theDomeStopsBlowsAndEnergyFromEverySide(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        TestKit.clearSpawnInvulnerability(iceman);
        look(iceman, TestKit.EAST, 0.0F);
        Zombie back = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(6.5, FLOOR, 8.5));
        AbilityHandler.onKey(iceman, 4, true, true);
        check(Powers.get(iceman).is(Live.ICEMAN_DOME) && !Powers.get(iceman).is(Live.ICEMAN_SHIELD), "Sneak + B: the dome");
        float health = iceman.getHealth();
        iceman.hurt(iceman.damageSources().mobAttack(back), 6.0F);
        check(iceman.getHealth() == health, "a blow from behind is stopped");
        iceman.invulnerableTime = 0;
        float left = IcemanAbilities.shieldLeft(iceman);
        iceman.hurt(iceman.damageSources().indirectMagic(back, back), 6.0F);
        check(iceman.getHealth() == health, "and energy too");
        check(left - IcemanAbilities.shieldLeft(iceman) > 6.0F * 0.6F + 0.01F, "which wears it more than a blow");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void coldCannotHurtHimAndHeatAndBlastsBarelyDo(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        ServerPlayer plain = f.player(4.5, FLOOR, 4.5);
        TestKit.clearSpawnInvulnerability(iceman);
        TestKit.clearSpawnInvulnerability(plain);
        float health = iceman.getHealth();
        iceman.hurt(level.damageSources().freeze(), 6.0F);
        check(iceman.getHealth() == health, "freezing does not hurt him");
        iceman.invulnerableTime = 0;
        iceman.hurt(level.damageSources().inFire(), 10.0F);
        check(health - iceman.getHealth() <= 10.0F * IcemanConfig.HEAT_FACTOR.get() + 0.01, "fire barely: " + (health - iceman.getHealth()));
        iceman.setHealth(iceman.getMaxHealth());
        iceman.invulnerableTime = 0;
        float plainBefore = plain.getHealth();
        plain.hurt(level.damageSources().explosion(null, null), 15.0F);
        iceman.hurt(level.damageSources().explosion(null, null), 15.0F);
        float plainLost = plainBefore - plain.getHealth();
        float iceLost = iceman.getMaxHealth() - iceman.getHealth();
        check(plainLost > 5.0F && iceLost <= plainLost * 0.15F, "a great blast barely: " + iceLost + " against " + plainLost);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void heMakesAsManyIceWeaponsAsHeLikes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        check(IcemanAbilities.WEAPONS.size() >= 5, "a sword, a spear, an axe, a bow and more: " + IcemanAbilities.WEAPONS.size());
        check(IcemanAbilities.makeWeapon(iceman, 0), "the first");
        check(iceman.getMainHandItem().is(ModItems.ICE_SWORD.get()), "an ice sword in his hand");
        check(iceman.getMainHandItem().getMaxDamage() >= Items.NETHERITE_SWORD.getDefaultInstance().getMaxDamage(), "as hard as netherite");
        check(!IcemanAbilities.makeWeapon(iceman, 0), "(not a hundred in one click)");
        ServerPlayer plain = f.player(4.5, FLOOR, 4.5);
        check(!IcemanAbilities.makeWeapon(plain, 0), "nobody else makes them");
        helper.runAfterDelay(6, () -> {
            int bow = IcemanAbilities.WEAPONS.indexOf(IcemanAbilities.WEAPONS.stream()
                    .filter(w -> w.get() == ModItems.ICE_BOW.get()).findFirst().orElseThrow());
            check(IcemanAbilities.makeWeapon(iceman, bow), "and another");
            check(iceman.getInventory().countItem(ModItems.ICE_BOW.get()) == 1, "a bow of ice");
            check(iceman.getInventory().countItem(Items.ARROW) >= 32, "with arrows");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theIcePrisonTrapsWhatHeLooksAtAndMelts(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(2.5, FLOOR, 8.5, Power.ICEMAN);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(9.5, FLOOR, 8.5));
        look(iceman, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(iceman, 5, true, true);
        check(IceWorks.count(iceman.getUUID()) > 8, "Sneak + N: a cage of ice rises: " + IceWorks.count(iceman.getUUID()));
        check(zombie.hasEffect(ModEffects.FROZEN), "and the zombie is frozen in it");
        BlockPos wall = zombie.blockPosition().east(2);
        check(helper.getLevel().getBlockState(wall).is(Blocks.ICE), "a wall of ice beside it: " + helper.getLevel().getBlockState(wall));
        check(!Powers.get(iceman).isReady(HeroAbility.ICEMAN_WEAPONS, helper.getLevel().getGameTime()), "then a cooldown");
        IceWorks.meltAll(iceman.getUUID());
        check(IceWorks.count(iceman.getUUID()) == 0 && helper.getLevel().getBlockState(wall).isAir(), "it melts away");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void hisSlideLaysIceUnderHimThatMelts(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR + 3, 8.5, Power.ICEMAN);
        iceman.getAbilities().mayfly = true;
        iceman.getAbilities().flying = true;
        run(helper, iceman, 2, () -> {
            BlockPos under = iceman.blockPosition().below();
            check(helper.getLevel().getBlockState(under).is(Blocks.PACKED_ICE), "ice under his feet: " + helper.getLevel().getBlockState(under));
            check(IceWorks.isTemporary(helper.getLevel(), under), "his own, that will melt");
            IceWorks.meltAll(iceman.getUUID());
            check(helper.getLevel().getBlockState(under).isAir(), "and does");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void thermalVisionSeesInTheDark(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        AbilityHandler.onKey(iceman, 2, true, true);
        check(Powers.get(iceman).is(Live.ICEMAN_THERMAL), "Sneak + G: thermal vision");
        check(!iceman.getAbilities().flying, "(not the slide)");
        run(helper, iceman, 2, () -> {
            check(iceman.hasEffect(MobEffects.NIGHT_VISION), "he sees in the dark");
            AbilityHandler.onKey(iceman, 2, true, true);
            check(!Powers.get(iceman).is(Live.ICEMAN_THERMAL) && !iceman.hasEffect(MobEffects.NIGHT_VISION), "and off again");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, timeoutTicks = 300)
    public static void afterTheRayTheEruptionStillAnswers(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(2.5, FLOOR, 8.5);
        Powers.awaken(iceman, Power.ICEMAN, "animated", false);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(6.5, FLOOR, 8.5));
        look(iceman, TestKit.EAST, 10.0F);
        AbilityHandler.onKey(iceman, 3, true, false);
        AbilityHandler.onKey(iceman, 1, true, false);
        check(Powers.get(iceman).is(Live.ICEMAN_RAY), "the ray, after awakening as the '97 look: " + Powers.get(iceman).power());
        run(helper, iceman, 30, () -> {
            check(Powers.get(iceman).is(Live.ICEMAN_RAY), "still held");
            check(zombie.hasEffect(ModEffects.FROZEN), "the zombie is frozen");
            AbilityHandler.onKey(iceman, 1, false, false);
            run(helper, iceman, 90, () -> {
                long now = helper.getLevel().getGameTime();
                check(Powers.get(iceman).isReady(HeroAbility.ICEMAN_FREEZE, now), "no cooldown on R");
                AbilityHandler.onKey(iceman, 1, true, true);
                check(IcemanAbilities.eruptionOf(iceman) != null, "and Sneak + R erupts");
                helper.succeed();
            });
        });
    }
}
