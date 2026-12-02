package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.custom.Trait;
import com.kolodkingal.enhanced.custom.Traits;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.rogue.RogueAbilities;
import com.kolodkingal.enhanced.rogue.RogueRules;
import com.kolodkingal.enhanced.rogue.RogueState;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Rogue (3.23): her looks, her body, the absorption (blows in a row hold a power 20 minutes, an hour, three hours, for
 * ever; a cold chain starts again), the life she steals, the powers on her keys (H), and Eilon's limits: Thor twice the
 * blows and never Mjolnir, the Ultimate witches refuse and hurt her, the machines give nothing, the plain witches and the
 * Hulk cost her life, Jean Grey's mind but not the Phoenix. Server-safe.
 */
public final class RogueTests {
    private static final String BATCH = "rogue";

    static ServerPlayer rogue(TestKit.Fixture f, double x, double z) {
        ServerPlayer anna = f.player(x, FLOOR, z, Power.ROGUE);
        f.onClose(() -> HeroLifecycle.onLogout(anna));
        anna.doTick();
        anna.setHealth(anna.getMaxHealth());
        return anna;
    }

    static ServerPlayer hero(TestKit.Fixture f, double x, double z, Power power) {
        ServerPlayer p = f.player(x, FLOOR, z, power);
        f.onClose(() -> HeroLifecycle.onLogout(p));
        return p;
    }

    static PowerData data(ServerPlayer p) {
        return Powers.get(p);
    }

    /** One blow more in the chain (as if a moment had passed since the last). */
    static long blow(ServerPlayer rogue, ServerPlayer target) {
        RogueAbilities.nextBlow(rogue, target);
        return RogueAbilities.struck(rogue, target);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void rogueHasTwoLooksFliesAndHasFourKeys(GameTestHelper helper) {
        List<Variant> looks = Variants.of(Power.ROGUE);
        check(looks.size() == 3, "classic, film and the own skin: " + looks.size());
        check(looks.get(0).id().equals("classic") && looks.get(1).id().equals("film"), "in Eilon's order");
        check(Power.ROGUE.canFly() && Power.ROGUE.flightAbility() == 2, "she flies on G");
        check(HeroAbility.of(Power.ROGUE).size() == 6, "4 keys, her absorption and her body: " + HeroAbility.of(Power.ROGUE).size());
        for (int key : new int[]{1, 3, 4, 5}) {
            check(HeroAbility.at(Power.ROGUE, key) != null, "key " + key + " has a row");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herBodyIsMsMarvelsStrength(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 5.5, 5.5);
        check(anna.getAttributeValue(Attributes.ATTACK_DAMAGE) >= 5.0, "stronger: " + anna.getAttributeValue(Attributes.ATTACK_DAMAGE));
        check(anna.getAttributeValue(Attributes.ARMOR) >= 8.0, "tougher: " + anna.getAttributeValue(Attributes.ARMOR));
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void blowsInARowHoldAPowerLonger(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        ServerPlayer ororo = hero(f, 5.5, 3.5, Power.STORM);
        check(RogueAbilities.struck(anna, ororo) == RogueAbilities.TWENTY_MINUTES, "one blow: 20 minutes");
        check(data(anna).borrowed() == Power.STORM, "her first power goes onto her keys");
        check(data(anna).has(HeroAbility.STORM_LIGHTNING) && !data(anna).has(HeroAbility.ROGUE_TOUCH),
                "Storm's keys are hers now, in place of her own");
        check(blow(anna, ororo) == RogueAbilities.ONE_HOUR, "two in a row: an hour");
        check(blow(anna, ororo) == RogueAbilities.THREE_HOURS, "three: three hours");
        long until = RogueState.held(data(anna)).get(Power.STORM);
        RogueAbilities.coolChain(anna, ororo);
        check(RogueAbilities.struck(anna, ororo) == RogueAbilities.TWENTY_MINUTES && RogueAbilities.blows(anna, ororo) == 1,
                "a cold chain begins again at one blow");
        check(RogueState.held(data(anna)).get(Power.STORM) >= until, "and never shortens the hold she has");
        for (int i = 0; i < 9; i++) {
            blow(anna, ororo);
        }
        check(RogueAbilities.blows(anna, ororo) == 10 && RogueState.held(data(anna)).get(Power.STORM) == RogueState.PERMANENT,
                "ten in a row: hers for ever");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void everyBlowStealsLife(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        Husk husk = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(5.5, FLOOR, 3.5));
        float max = anna.getMaxHealth();
        check(RogueAbilities.struck(anna, husk) == 0, "a husk has no powers to take");
        check(RogueAbilities.stolen(anna) == RogueAbilities.DRAIN && anna.getMaxHealth() >= max + RogueAbilities.DRAIN - 0.01F,
                "but its life is hers for a while: " + anna.getMaxHealth());
        check(RogueState.held(data(anna)).isEmpty(), "and nothing is held");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void thorTakesTwiceTheBlowsAndNeverMjolnir(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        ServerPlayer thor = hero(f, 5.5, 3.5, Power.THOR);
        check(RogueAbilities.struck(anna, thor) == 0, "his divine power resists the first blow");
        check(blow(anna, thor) == RogueAbilities.TWENTY_MINUTES, "two blows: 20 minutes");
        check(data(anna).borrowed() == Power.THOR, "his powers on her keys");
        check(data(anna).has(HeroAbility.THOR_LIGHTNING) && !data(anna).has(HeroAbility.THOR_HAMMER),
                "his lightning, never his hammer");
        check(!RogueRules.keyAllowed(Power.THOR, 1, false) && !Traits.has(anna, Trait.WORTHY), "Mjolnir asks the worthy");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void cosmicBeingsAndMachinesGiveNothing(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        ServerPlayer wanda = hero(f, 5.5, 3.5, Power.SCARLET_WITCH);
        data(wanda).set(Live.WANDA_ULTIMATE, true);
        ServerPlayer vision = hero(f, 3.5, 5.5, Power.VISION);
        anna.setHealth(10.0F);
        check(RogueAbilities.struck(anna, wanda) == 0, "Ultimate Wanda refuses her");
        check(anna.getHealth() <= 10.0F + RogueAbilities.DRAIN - RogueAbilities.COSMIC_PRICE + 0.01F,
                "and it burns her: " + anna.getHealth());
        check(RogueAbilities.struck(anna, vision) == 0, "Vision is a machine");
        check(RogueState.held(data(anna)).isEmpty(), "nothing taken: " + data(anna).rogue());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theWitchesAndTheHulkCostHerLife(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        ServerPlayer wanda = hero(f, 5.5, 3.5, Power.SCARLET_WITCH);
        ServerPlayer hulk = hero(f, 3.5, 5.5, Power.HULK);
        anna.setHealth(12.0F);
        check(RogueAbilities.struck(anna, wanda) > 0, "the plain Scarlet Witch she can take");
        check(anna.getHealth() <= 12.0F + RogueAbilities.DRAIN - RogueAbilities.CHAOS_PRICE + 0.01F, "at a price: " + anna.getHealth());
        check(RogueRules.chaosFactor(data(anna).borrowed()) == 0.5F, "and her chaos is weaker");
        anna.invulnerableTime = 0;
        float before = anna.getHealth();
        check(RogueAbilities.struck(anna, hulk) > 0, "the Hulk she can take");
        check(anna.getHealth() <= before + RogueAbilities.DRAIN - RogueAbilities.GAMMA_PRICE + 0.01F, "the gamma hurts: " + anna.getHealth());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void jeanGreysMindButNotThePhoenix(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        ServerPlayer jean = hero(f, 5.5, 3.5, Power.PHOENIX);
        check(RogueAbilities.struck(anna, jean) > 0, "Jean Grey's power taken");
        PowerData d = data(anna);
        check(d.borrowed() == Power.PHOENIX, "on her keys");
        check(d.has(HeroAbility.PHOENIX_MIND) && d.has(HeroAbility.PHOENIX_TELEKINESIS), "telepathy and telekinesis");
        check(!d.has(HeroAbility.PHOENIX_BURST) && !d.has(HeroAbility.PHOENIX_BODY), "no Phoenix blast, no fire");
        check(!RogueRules.keyAllowed(Power.PHOENIX, 5, false) && !RogueRules.keyAllowed(Power.PHOENIX, 2, true)
                && RogueRules.keyAllowed(Power.PHOENIX, 1, false), "the Phoenix's keys stay shut, the mind's open");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hStepsThroughHerPowersAndTimeTakesThem(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 3.5, 3.5);
        PowerData d = data(anna);
        long now = RogueAbilities.now(anna);
        LinkedHashMap<Power, Long> held = new LinkedHashMap<>();
        held.put(Power.STORM, now + 1000);
        held.put(Power.ICEMAN, RogueState.PERMANENT);
        RogueState.write(d, Power.NONE, held);
        check(RogueAbilities.cycle(anna, d, 1) && d.borrowed() == Power.STORM, "H: Storm");
        check(RogueAbilities.cycle(anna, d, 1) && d.borrowed() == Power.ICEMAN, "H: Iceman");
        check(RogueAbilities.cycle(anna, d, 1) && d.borrowed() == Power.NONE, "H: her own keys again");
        check(!RogueAbilities.cycle(anna, d, -1), "Sneak + H is her look");
        RogueAbilities.cycle(anna, d, 1);
        held.put(Power.STORM, now - 1);
        RogueState.write(d, Power.STORM, held);
        RogueAbilities.expire(anna, d);
        check(!RogueState.held(d).containsKey(Power.STORM) && d.borrowed() == Power.NONE,
                "Storm's time is up: gone from her and from her keys");
        check(RogueState.held(d).get(Power.ICEMAN) == RogueState.PERMANENT, "Iceman's is for ever");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theDrainTakesFromEveryEnemyRoundHer(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer anna = rogue(f, 6.5, 6.5);
        Husk a = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(9.5, FLOOR, 6.5));
        Husk b = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(6.5, FLOOR, 9.5));
        List<?> drained = RogueAbilities.drain(anna, data(anna));
        check(drained.contains(a) && drained.contains(b), "both husks: " + drained);
        check(RogueAbilities.stolen(anna) >= RogueAbilities.DRAIN_AMOUNT, "their life is hers: " + RogueAbilities.stolen(anna));
        helper.succeed();
    }
}
