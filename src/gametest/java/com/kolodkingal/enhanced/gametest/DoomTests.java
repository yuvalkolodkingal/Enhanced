package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.Telepathy;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.doom.DoomAbilities;
import com.kolodkingal.enhanced.doom.DoomBoltEntity;
import com.kolodkingal.enhanced.doom.DoomMagic;
import com.kolodkingal.enhanced.doom.DoomSpellEntity;
import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.doom.DoomsMind;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.AABB;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Doctor Doom and his witch as heroes (3.29): their rows and keys, the ten orbs, the witches he summons, the power he
 * may absorb only once it was used on him, his shut mind (Xavier may freeze him, never read him), and Doom's magic
 * cast by a mob (the court's boss casts it so). Server-safe.
 */
public final class DoomTests {
    private static final String BATCH = "doom";

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void doomAndHisWitchHaveTheirKeys(GameTestHelper helper) {
        check(HeroAbility.at(Power.DOCTOR_DOOM, 1) == HeroAbility.DOOM_ORBS, "R: the orbs");
        check(HeroAbility.at(Power.DOCTOR_DOOM, 3) == HeroAbility.DOOM_THROW, "V: the Magic Throw");
        check(HeroAbility.at(Power.DOCTOR_DOOM, 4) == HeroAbility.DOOM_SHIELD, "B: the shield");
        check(HeroAbility.at(Power.DOCTOR_DOOM, 5) == HeroAbility.DOOM_WITCHES, "N: the witches");
        check(HeroAbility.at(Power.DOCTOR_DOOM, 6) == HeroAbility.DOOM_ABSORB, "Y: the absorption");
        check(Power.DOCTOR_DOOM.canFly() && Power.DOCTOR_DOOM.flightAbility() == 2, "he flies on G");
        check(Power.DOOM_WITCH.canFly() && Power.DOOM_WITCH.flightAbility() == 2, "she flies on G");
        check(HeroAbility.at(Power.DOOM_WITCH, 1) == HeroAbility.WITCH_ORBS
                && HeroAbility.at(Power.DOOM_WITCH, 3) == HeroAbility.WITCH_SHAPESHIFT, "her R and V");
        check(HeroAbility.at(Power.DOOM_WITCH, 4) == null && HeroAbility.at(Power.DOOM_WITCH, 5) == null, "her B and N are empty");
        check(Variants.of(Power.DOCTOR_DOOM).get(0).id().equals("doomsday"), "the Doomsday suit first");
        check(Variants.of(Power.DOOM_WITCH).size() == 7, "three masked witches, three bare, her own skin");
        for (HeroAbility a : HeroAbility.of(Power.DOCTOR_DOOM)) {
            check(a.costPerPoint <= 3, a + " costs at most 3");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void rSendsTenOrbs(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 4.5, 4.5, Power.DOCTOR_DOOM);
        Husk husk = WolverineTests.husk(helper, 14.5, 4.5);
        TestKit.lookAt(doom, husk);
        WolverineTests.press(doom, 1, false);
        ServerLevel level = helper.getLevel();
        List<DoomBoltEntity> bolts = level.getEntitiesOfClass(DoomBoltEntity.class, new AABB(doom.blockPosition()).inflate(4));
        check(bolts.size() == DoomAbilities.ORB_COUNT, "ten orbs: " + bolts.size());
        check(Powers.get(doom).is(Live.DOOM_CASTING), "the casting hand is up");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void nSummonsThreeWitches(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 8.5, 8.5, Power.DOCTOR_DOOM);
        WolverineTests.press(doom, 5, false);
        List<DoomWitchEntity> witches = DoomWitchEntity.of(helper.getLevel(), doom);
        check(witches.size() == 3, "three witches: " + witches.size());
        check(witches.stream().map(DoomWitchEntity::suit).distinct().count() == 3, "purple, green and orange");
        check(DoomMagic.sameCourt(witches.get(0), doom) && DoomMagic.sameCourt(witches.get(0), witches.get(1)), "one court");
        check(!DoomMagic.mayHurt(witches.get(0), doom, true), "they never hurt their master");
        DoomWitchEntity.dismissOf(helper.getLevel(), doom);
        helper.succeed();
    }

    /** (3.29.3, Yuval) The great shield: a whole sphere nobody gets into, 100 health, 27 seconds' rest from when it falls. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void theGreatShieldKeepsEveryoneOut(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 8.5, 8.5, Power.DOCTOR_DOOM);
        doom.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(helper.getLevel());
        pig.moveTo(doom.getX() + 1.5, doom.getY(), doom.getZ(), 0.0F, 0.0F);
        pig.setNoAi(true);
        helper.getLevel().addFreshEntity(pig);
        WolverineTests.press(doom, 4, true);
        com.kolodkingal.enhanced.doom.DoomSpellEntity dome = com.kolodkingal.enhanced.doom.DoomSpellEntity.of(doom,
                com.kolodkingal.enhanced.doom.DoomSpellEntity.DOME);
        check(dome != null, "Sneak+B raises the great shield");
        check(Math.abs(dome.getY() - (doom.getY() + com.kolodkingal.enhanced.doom.DoomSpellEntity.DOME_LIFT)) < 0.01,
                "a whole sphere round him, its middle at his waist");
        helper.runAfterDelay(3, () -> {
            double d = pig.position().add(0, pig.getBbHeight() * 0.5, 0).distanceTo(dome.position());
            check(d >= dome.radius(), "the pig inside it was put out of it: " + d);
            check(!dome.hurtDome(99.0F) && dome.isAlive(), "it holds under 99");
            check(dome.hurtDome(2.0F), "and breaks past 100");
            helper.runAfterDelay(2, () -> {
                check(!com.kolodkingal.enhanced.doom.DoomMagic.domeUp(doom), "it is down");
                long left = com.kolodkingal.enhanced.doom.DoomAbilities.restLeft(doom, com.kolodkingal.enhanced.custom.HeroAbility.DOOM_DOME);
                check(left > 500 && left <= 540, "27 seconds before the next: " + left);
                helper.succeed();
            });
        });
    }

    /** (3.29.2) Yuval: his witches went on following him once he was Odin. Another power sends them away at once. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void hisWitchesLeaveWhenHeIsAnotherHero(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 8.5, 8.5, Power.DOCTOR_DOOM);
        WolverineTests.press(doom, 5, false);
        check(DoomWitchEntity.of(helper.getLevel(), doom).size() == 3, "three witches first");
        com.kolodkingal.enhanced.power.Powers.awaken(doom, Power.ODIN);
        helper.runAfterDelay(3, () -> {
            long left = helper.getLevel().getEntitiesOfClass(DoomWitchEntity.class, doom.getBoundingBox().inflate(64),
                    w -> w.isAlive() && doom.getUUID().equals(w.ownerId())).size();
            check(left == 0, "his witches are gone once he is Odin: " + left);
            WolverineTests.press(doom, 5, false);
            helper.runAfterDelay(3, () -> {
                long any = helper.getLevel().getEntitiesOfClass(DoomWitchEntity.class, doom.getBoundingBox().inflate(64),
                        w -> w.isAlive() && doom.getUUID().equals(w.ownerId())).size();
                check(any == 0, "Odin's N calls no witches: " + any);
                helper.succeed();
            });
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void heTakesOnlyAPowerUsedOnHim(GameTestHelper helper) {
        // (3.29.3, Yuval) only from one caught in his Dark Rune Trap
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 4.5, 8.5, Power.DOCTOR_DOOM);
        ServerPlayer storm = FantasticTests.hero(f, 10.5, 8.5, Power.STORM);
        TestKit.lookAt(doom, storm);
        long now = helper.getLevel().getGameTime();
        DoomAbilities.seen(doom, storm);
        check(!DoomAbilities.absorb(doom, Powers.get(doom), now), "nothing taken while she is not in his rune trap");
        com.kolodkingal.enhanced.doom.DoomMagic.runeTrap(doom, storm.position(), 5.0, 200);
        check(DoomAbilities.trapped(doom, storm) && !DoomAbilities.trapped(doom, doom), "she is caught in it");
        check(DoomAbilities.absorb(doom, Powers.get(doom), now), "now he takes it");
        check(DoomAbilities.stacks(doom) == 1 && DoomAbilities.boost(doom) > 1.0F, "and his magic grows: " + DoomAbilities.boost(doom));
        check(Powers.get(doom).is(Live.DOOM_EMPOWERED), "the aura shows it");
        com.kolodkingal.enhanced.doom.DoomSpellEntity.endOf(helper.getLevel(), doom, com.kolodkingal.enhanced.doom.DoomSpellEntity.RUNES);
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hisMindIsShutButHeCanBeFrozen(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer doom = FantasticTests.hero(f, 4.5, 4.5, Power.DOCTOR_DOOM);
        ServerPlayer xavier = FantasticTests.hero(f, 8.5, 4.5, Power.PROFESSOR_X);
        check(Telepathy.reach(xavier, doom) == Telepathy.Verdict.SHIELDED, "his mind is shut to reading and control");
        check(DoomsMind.is(doom) && DoomsMind.freezable(doom), "but Xavier may freeze him");
        check(doom.getAttributeValue(Attributes.ARMOR) >= DoomAbilities.ARMOR, "netherite armour: " + doom.getAttributeValue(Attributes.ARMOR));
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void aMobCastsDoomsMagic(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Husk caster = WolverineTests.husk(helper, 4.5, 4.5);
        Husk target = WolverineTests.husk(helper, 12.5, 4.5);
        DoomMagic.orbs(caster, target, 4, 2.0F, DoomMagic.DOOM_GREEN);
        check(level.getEntitiesOfClass(DoomBoltEntity.class, new AABB(caster.blockPosition()).inflate(4)).size() == 4, "four orbs from a mob");
        DoomMagic.runeTrap(caster, target.position(), 4.0, 60);
        DoomMagic.dome(caster, 60);
        check(DoomMagic.domeUp(caster), "a mob's dome");
        check(level.getEntitiesOfClass(DoomSpellEntity.class, new AABB(caster.blockPosition()).inflate(16)).size() >= 2, "its runes and dome");
        DoomMagic.endDome(caster);
        DoomMagic.rot(level, caster, target, 40);
        List<DoomWitchEntity> witches = DoomWitchEntity.spawnTrio(level, caster, caster.position());
        check(witches.size() == 3 && witches.get(0).owner() == caster, "a mob's witches");
        DoomWitchEntity.dismissOf(level, caster);
        helper.succeed();
    }

    /** (3.29.5, Yuval) His portals to another universe are his tear in space and time, in his green, not a Sling Ring. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void hisPortalsAreHisTear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        com.kolodkingal.enhanced.strange.SlingPortalEntity ring = new com.kolodkingal.enhanced.strange.SlingPortalEntity(
                com.kolodkingal.enhanced.registry.ModEntities.SLING_PORTAL.get(), level);
        ring.setTint(com.kolodkingal.enhanced.doom.DoomMagic.DOOM_GREEN | com.kolodkingal.enhanced.strange.SlingPortalEntity.TEAR);
        check(ring.tear(), "a tear");
        check(ring.tint() == com.kolodkingal.enhanced.doom.DoomMagic.DOOM_GREEN, "in his green");
        ring.setTint(-1);
        check(!ring.tear() && ring.tint() == -1, "Strange's ring is a ring");
        ring.setTint(0x3355FF);
        check(!ring.tear() && ring.tint() == 0x3355FF, "a chosen colour is a ring");
        helper.succeed();
    }

    /** (3.30.2, Yuval: "it needs to count as both") Doom and his witch are sorcerers and magic users everywhere. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void doomAndHisWitchAreSorcerers(GameTestHelper helper) {
        for (Power power : new Power[]{Power.DOCTOR_DOOM, Power.DOOM_WITCH}) {
            java.util.Set<com.kolodkingal.enhanced.custom.Trait> traits = com.kolodkingal.enhanced.custom.Traits.of(power);
            check(traits.contains(com.kolodkingal.enhanced.custom.Trait.SORCERER), power + " is a sorcerer");
            check(traits.contains(com.kolodkingal.enhanced.custom.Trait.DARK_MAGIC), power + "'s magic is magic (dark)");
            check(com.kolodkingal.enhanced.vishanti.WardStrength.isSorcerer(power), power + " reads the books");
        }
        check(HeroAbility.DOOM_ORBS.traits().contains(com.kolodkingal.enhanced.custom.Trait.SORCERER)
                && HeroAbility.WITCH_ORBS.traits().contains(com.kolodkingal.enhanced.custom.Trait.SORCERER),
                "a custom hero with their magic is a sorcerer too");
        helper.succeed();
    }

    private DoomTests() {
    }
}
