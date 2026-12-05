package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Telepathy;
import com.kolodkingal.enhanced.config.StormConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.storm.StormAbilities;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;
import static com.kolodkingal.enhanced.gametest.TestKit.look;

/**
 * Storm (3.20): her four looks and their lightning, flight, the Lightning Blast from both hands and the bolt from the sky,
 * the Superstorm, the Weather Change that makes her lightning stronger, her mind closed to all but Ultimate Wanda and Jean
 * Grey, and her ordinary human body. Server-safe: no client class is loaded.
 */
public final class StormTests {
    private static void run(GameTestHelper helper, ServerPlayer player, int ticks, Runnable after) {
        for (int i = 1; i <= ticks; i++) {
            helper.runAfterDelay(i, () -> {
                player.tickCount++;
                PowerTicker.tick(player);
            });
        }
        helper.runAfterDelay(ticks + 1, after);
    }

    private static void clearSky(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        level.setWeatherParameters(6000, 0, false, false);
    }

    @EnhancedTest(template = ARENA)
    public static void stormHasFourLooksEachWithItsOwnLightning(GameTestHelper helper) {
        List<Variant> looks = Variants.of(Power.STORM);
        check(looks.size() == 5, "four suits and the own skin: " + looks.size());
        check(looks.get(0).id().equals("classic") && looks.get(1).id().equals("animated") && looks.get(2).id().equals("film")
                && looks.get(3).id().equals("apocalypse"), "in Eilon's order");
        int yellowish = 0;
        for (int i = 0; i < 2; i++) {
            int c = looks.get(i).color();
            check(((c >> 16) & 0xFF) > 0xE0 && ((c >> 8) & 0xFF) > 0xB0 && (c & 0xFF) < 0x60, "the comics and '97: yellow lightning");
            yellowish++;
        }
        for (int i = 2; i < 4; i++) {
            int c = looks.get(i).color();
            check((c & 0xFF) > ((c >> 16) & 0xFF), "the films: blue lightning");
            int g = looks.get(i).glow();
            check(((g >> 16) & 0xFF) > 0xE0 && (g & 0xFF) > 0xF0, "with a little white");
        }
        check(yellowish == 2, "two yellow");
        check(looks.get(0).cape() != null && looks.get(1).cape() != null && looks.get(2).cape() != null && looks.get(3).cape() == null,
                "capes on three of them; young Storm has none");
        check(Power.STORM.canFly() && Power.STORM.flightAbility() == 2, "she flies on G");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void herBodyIsAnOrdinaryHumans(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer storm = f.player(8.5, FLOOR, 8.5, Power.STORM);
        ServerPlayer plain = f.player(10.5, FLOOR, 8.5);
        run(helper, storm, 3, () -> {
            check(storm.getAttributeValue(Attributes.MAX_HEALTH) == plain.getAttributeValue(Attributes.MAX_HEALTH), "a normal player's health");
            check(storm.getAttributeValue(Attributes.ARMOR) == plain.getAttributeValue(Attributes.ARMOR), "and no armour of her own");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theLightningBlastStrikesWhatSheLooksAtWhileHeld(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer storm = f.player(3.5, FLOOR, 10.5, Power.STORM);
        clearSky(helper);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 10.5));
        look(storm, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(storm, 1, true);
        check(Powers.get(storm).is(Live.STORM_BLAST), "R held: lightning from both hands");
        run(helper, storm, 20, () -> {
            float lost = zombie.getMaxHealth() - zombie.getHealth();
            check(lost >= 2 * StormConfig.BLAST_DAMAGE.get() || !zombie.isAlive(), "it struck the zombie more than once: " + lost);
            AbilityHandler.onKey(storm, 1, false);
            check(!Powers.get(storm).is(Live.STORM_BLAST), "let go: it stops");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA)
    public static void sneakingCallsAStrongerBoltFromTheSky(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.config(StormConfig.SKY_BOLT_FIRE, false);
        clearSky(helper);
        ServerPlayer storm = f.player(3.5, FLOOR, 10.5, Power.STORM);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(9.5, FLOOR, 10.5));
        look(storm, TestKit.EAST, 0.0F);
        float before = zombie.getHealth();
        AbilityHandler.onKey(storm, 1, true, true);
        float lost = before - zombie.getHealth();
        check(lost >= StormConfig.SKY_BOLT_DAMAGE.get() * 0.9 || !zombie.isAlive(), "the bolt from the sky hit hard: " + lost);
        check(StormConfig.SKY_BOLT_DAMAGE.get() > StormConfig.BLAST_DAMAGE.get(), "stronger than one hit of the blast");
        check(!Powers.get(storm).is(Live.STORM_BLAST), "the Sneak press is not the held blast");
        check(!Powers.get(storm).isReady(HeroAbility.STORM_LIGHTNING, helper.getLevel().getGameTime()), "and it has a cooldown");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void theWeatherChangeMakesItStormAndHerLightningStronger(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        clearSky(helper);
        ServerPlayer storm = f.player(8.5, FLOOR, 8.5, Power.STORM);
        PowerData data = Powers.get(storm);
        check(StormAbilities.power(storm, data) == 1.0F, "under a clear sky her lightning is plain");
        AbilityHandler.onKey(storm, 4, true);
        check(data.is(Live.STORM_WEATHER), "B: the storm is on");
        check(storm.server.overworld().isThundering() || storm.server.overworld().getLevelData().isThundering(), "the sky thunders");
        check(StormAbilities.power(storm, data) == StormConfig.STORM_MULTIPLIER.get().floatValue() && StormAbilities.power(storm, data) > 1.0F,
                "and her lightning is stronger");
        helper.runAfterDelay(StormConfig.WEATHER_COOLDOWN.get() + 2, () -> {
            AbilityHandler.onKey(storm, 4, true);
            check(!data.is(Live.STORM_WEATHER), "B again: it passes");
            check(!storm.server.overworld().getLevelData().isThundering(), "the sky clears");
            helper.succeed();
        });
    }

    @EnhancedTest(template = ARENA, timeoutTicks = 200)
    public static void theSuperstormComesDownAndHurtsWhatIsInside(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        clearSky(helper);
        ServerPlayer storm = f.player(2.5, FLOOR, 8.5, Power.STORM);
        net.minecraft.world.entity.monster.Husk zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(9.5, FLOOR, 8.5));
        look(storm, TestKit.EAST, 0.0F);
        AbilityHandler.onKey(storm, 3, true);
        StormAbilities.Superstorm s = StormAbilities.stormOf(storm);
        check(s != null, "V: the Superstorm is called");
        check(s.radius >= StormConfig.SUPERSTORM_RADIUS.get() - 0.01, "a big storm: " + s.radius);
        check(Powers.get(storm).is(Live.STORM_CALLING), "her arms go up");
        float before = zombie.getHealth();
        run(helper, storm, StormAbilities.DESCENT_TICKS - 2, () -> {
            check(zombie.getHealth() == before, "nothing is hurt while it comes down from the sky");
            run(helper, storm, 40, () -> {
                check(zombie.getHealth() < before || !zombie.isAlive(), "once down it hurts what is inside");
                check(storm.getHealth() == storm.getMaxHealth(), "never her");
                helper.succeed();
            });
        });
    }

    @EnhancedTest(template = ARENA)
    public static void theHurricaneHurtsAndHurlsWhatSheLooksAtFarAway(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer storm = f.player(3.5, FLOOR, 8.5, Power.STORM);
        net.minecraft.world.entity.monster.Husk husk = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(9.5, FLOOR, 8.5));
        look(storm, TestKit.EAST, 0.0F);
        float before = husk.getHealth();
        check(StormAbilities.hurricane(storm, Powers.get(storm)) == 1, "N: the wind hits the husk she looks at, 6 blocks away");
        check(before - husk.getHealth() >= 7.0F, "it hurts: " + (before - husk.getHealth()));
        check(husk.getDeltaMovement().x > 2.0 && husk.getDeltaMovement().y > 0.5, "and hurls it far away from her: " + husk.getDeltaMovement());
        check(StormAbilities.hurricane(storm, Powers.get(storm)) == 0, "then a cooldown");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA)
    public static void herMindIsClosedToAllButUltimateWandaAndJean(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer storm = f.player(8.5, FLOOR, 8.5, Power.STORM);
        ServerPlayer charles = f.player(4.5, FLOOR, 8.5, Power.PROFESSOR_X);
        ServerPlayer wanda = f.player(5.5, FLOOR, 8.5, Power.SCARLET_WITCH);
        ServerPlayer jean = f.player(6.5, FLOOR, 8.5, Power.PHOENIX);
        ServerPlayer billy = f.player(7.5, FLOOR, 8.5, Power.BILLY);
        check(Telepathy.reach(charles, storm) == Telepathy.Verdict.SHIELDED, "Professor X cannot read or take her mind");
        check(Telepathy.reach(billy, storm) == Telepathy.Verdict.SHIELDED, "nor Billy");
        check(Telepathy.reach(wanda, storm) == Telepathy.Verdict.SHIELDED, "nor the plain Scarlet Witch");
        check(Telepathy.isShielded(charles, storm), "Cerebro does not find her");
        check(Telepathy.reach(jean, storm) == Telepathy.Verdict.OPEN, "Jean Grey can");
        Powers.get(wanda).set(Live.WANDA_ULTIMATE, true);
        check(Telepathy.reach(wanda, storm) == Telepathy.Verdict.OPEN, "and Ultimate Wanda can");
        Powers.get(wanda).set(Live.WANDA_ULTIMATE, false);
        helper.succeed();
    }
}
