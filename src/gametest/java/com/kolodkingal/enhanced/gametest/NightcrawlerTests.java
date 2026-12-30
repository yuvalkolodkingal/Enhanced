package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.beast.BeastAbilities;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.nightcrawler.NightcrawlerAbilities;
import com.kolodkingal.enhanced.nightcrawler.NightcrawlerState;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Nightcrawler (3.24): his three looks, the teleport to where he looks, the teleport kick (two blows), the tail whip with
 * and without a weapon in the tail, the marks he teleports back to within 3000 blocks, taking people along (and the
 * nausea after), the wall climb, and the dark he hides in. Server-safe.
 */
public final class NightcrawlerTests {
    private static final String BATCH = "nightcrawler";

    static ServerPlayer kurt(TestKit.Fixture f, double x, double z) {
        ServerPlayer kurt = f.player(x, FLOOR, z, Power.NIGHTCRAWLER);
        f.onClose(() -> HeroLifecycle.onLogout(kurt));
        kurt.doTick();
        kurt.setHealth(kurt.getMaxHealth());
        return kurt;
    }

    static PowerData data(ServerPlayer p) {
        return Powers.get(p);
    }

    static Husk husk(GameTestHelper helper, double x, double z) {
        Husk husk = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(x, FLOOR, z));
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        husk.setHealth(200.0F);
        return husk;
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void nightcrawlerHasThreeLooksAndFiveKeys(GameTestHelper helper) {
        List<Variant> looks = Variants.of(Power.NIGHTCRAWLER);
        check(looks.size() == 4, "classic, X2, Apocalypse and the own skin: " + looks.size());
        check(looks.get(0).id().equals("classic") && looks.get(1).id().equals("film") && looks.get(2).id().equals("apocalypse"),
                "in Eilon's order");
        check(!Power.NIGHTCRAWLER.canFly() && Power.NIGHTCRAWLER.flightAbility() == -1, "he does not fly");
        for (int key = 1; key <= 5; key++) {
            check(HeroAbility.at(Power.NIGHTCRAWLER, key) != null, "key " + key + " has a row");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void rTeleportsHimWhereHeLooks(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 3.5);
        Vec3 spot = helper.absoluteVec(new Vec3(12.5, FLOOR, 12.5));
        TestKit.lookAt(kurt, spot);
        Vec3 start = kurt.position();
        WolverineTests.press(kurt, 1, false);
        check(kurt.position().distanceTo(start) > 8.0, "he moved: " + start + " -> " + kurt.position());
        check(kurt.position().distanceTo(spot) < 2.0, "to where he looked: " + kurt.position() + " vs " + spot);
        check(spot.distanceTo(NightcrawlerAbilities.lastArrival(kurt)) < 2.0, "recorded");
        Vec3 there = kurt.position();
        TestKit.lookAt(kurt, start);
        WolverineTests.press(kurt, 1, false);
        check(kurt.position().equals(there), "a short rest between teleports");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 120)
    public static void theTeleportKickLandsTwice(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 10.5);
        Husk prey = husk(helper, 12.5, 10.5);
        TestKit.lookAt(kurt, prey);
        WolverineTests.press(kurt, 1, true);
        check(NightcrawlerAbilities.kicking(kurt), "Sneak + R: the kick starts");
        check(kurt.position().distanceTo(prey.position()) < 3.0, "he came out before it: " + kurt.position());
        WolverineTests.until(helper, 60, () -> !NightcrawlerAbilities.kicking(kurt), () -> {
            check(NightcrawlerAbilities.kicksLanded(kurt) == 2, "kick, teleport behind, kick: " + NightcrawlerAbilities.kicksLanded(kurt));
            float lost = 200.0F - prey.getHealth();
            check(lost >= NightcrawlerAbilities.KICK_DAMAGE, "both kicks hurt: " + lost);
            helper.succeed();
        }, kurt);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 120)
    public static void theTailWhipsAndAWeaponAddsItsDamage(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 5.5, 10.5);
        Husk prey = husk(helper, 7.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        TestKit.lookAt(kurt, prey);
        float bare = NightcrawlerAbilities.whipDamage(kurt);
        check(bare == NightcrawlerAbilities.WHIP_DAMAGE, "the bare tail: " + bare);
        kurt.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        WolverineTests.press(kurt, 3, true);
        check(NightcrawlerAbilities.tailWeapon(kurt).is(Items.DIAMOND_SWORD) && kurt.getMainHandItem().isEmpty(),
                "Sneak + V: the sword goes to the tail");
        float armed = NightcrawlerAbilities.whipDamage(kurt);
        check(armed >= bare + 6.0F, "the sword's damage is added: " + armed);
        WolverineTests.press(kurt, 3, false);
        WolverineTests.step(helper, 8, () -> {
            check(NightcrawlerAbilities.lashesLanded(kurt) >= 1, "the lash hit");
            check(200.0F - prey.getHealth() >= bare, "it hurt: " + (200.0F - prey.getHealth()));
            WolverineTests.press(kurt, 3, true);
            check(NightcrawlerAbilities.tailWeapon(kurt).isEmpty() && kurt.getMainHandItem().is(Items.DIAMOND_SWORD),
                    "Sneak + V again: back to his hand");
            helper.succeed();
        }, kurt);
    }

    /** 3.24.1 (Yuval): a weapon on the tail fights as in the hand: a spear by his speed, a mace by his fall. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void tailWeaponsFightAsTheirOwn(GameTestHelper helper) {
        check(NightcrawlerAbilities.weaponKind(new ItemStack(Items.TRIDENT)) == NightcrawlerAbilities.WeaponKind.SPEAR, "a trident is a spear");
        check(NightcrawlerAbilities.weaponKind(new ItemStack(Items.MACE)) == NightcrawlerAbilities.WeaponKind.MACE, "a mace is a mace");
        check(NightcrawlerAbilities.weaponKind(new ItemStack(Items.DIAMOND_SWORD)) == NightcrawlerAbilities.WeaponKind.NONE, "a sword is neither");
        check(NightcrawlerAbilities.spearBonus(8.0F, 0.2) == 0.0F, "a spear at a walk: nothing more");
        float sprint = NightcrawlerAbilities.spearBonus(8.0F, 0.28);
        float dive = NightcrawlerAbilities.spearBonus(8.0F, 1.0);
        check(sprint > 0.0F && dive > sprint * 3.0F && dive <= 24.0F, "the faster, the harder: " + sprint + " < " + dive);
        check(NightcrawlerAbilities.maceBonus(1.0F) == 0.0F, "a mace with no fall: nothing more");
        check(NightcrawlerAbilities.maceBonus(3.0F) == 12.0F && NightcrawlerAbilities.maceBonus(8.0F) == 22.0F
                && NightcrawlerAbilities.maceBonus(20.0F) == 34.0F, "the mace's own smash: 4 a block, then 2, then 1");
        helper.succeed();
    }

    /** 3.24.1: a mace on the tail, lashing as he falls six blocks: the smash's 18 more, and he takes no fall. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 120)
    public static void theTailMaceSmashesFromAFall(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 5.5, 10.5);
        Husk prey = husk(helper, 7.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        TestKit.lookAt(kurt, prey);
        kurt.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
        WolverineTests.press(kurt, 3, true);
        check(NightcrawlerAbilities.tailWeapon(kurt).is(Items.MACE), "the mace goes to the tail");
        float base = NightcrawlerAbilities.whipDamage(kurt);
        kurt.setOnGround(false);
        kurt.fallDistance = 6;
        WolverineTests.press(kurt, 3, false);
        WolverineTests.step(helper, 8, () -> {
            check(NightcrawlerAbilities.lashesLanded(kurt) >= 1, "the lash hit");
            check(Math.abs(NightcrawlerAbilities.lastBonus(kurt) - 18.0F) < 0.01F, "the smash: " + NightcrawlerAbilities.lastBonus(kurt));
            check(200.0F - prey.getHealth() >= base + 18.0F - 0.01F, "it hurt that much more: " + (200.0F - prey.getHealth()));
            check(kurt.fallDistance == 0, "and he takes no fall");
            helper.succeed();
        }, kurt);
    }

    /** 3.24.1: a trident on the tail, lashing as he runs at the foe: more than standing still. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 120)
    public static void theTailSpearHurtsMoreAtACharge(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 10.5);
        Husk prey = husk(helper, 9.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        TestKit.lookAt(kurt, prey);
        kurt.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
        WolverineTests.press(kurt, 3, true);
        check(NightcrawlerAbilities.tailWeapon(kurt).is(Items.TRIDENT), "the trident goes to the tail");
        int[] t = {0};
        WolverineTests.until(helper, 20, () -> {
            t[0]++;
            if (t[0] <= 6) {
                kurt.setPos(kurt.getX() + 0.5, kurt.getY(), kurt.getZ()); // (ten blocks a second at the husk)
            }
            if (t[0] == 3) {
                WolverineTests.press(kurt, 3, false);
            }
            return t[0] > 9;
        }, () -> {
            check(NightcrawlerAbilities.lashesLanded(kurt) >= 1, "the lash hit");
            float bonus = NightcrawlerAbilities.lastBonus(kurt);
            check(bonus > 5.0F, "the charge adds: " + bonus);
            helper.succeed();
        }, kurt);
    }

    /** 3.38.3: V held with a trident on the tail: it stays levelled, and runs through whoever he charges into; not at a stand. */
    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 160)
    public static void theTailSpearStaysLevelledWhileVIsHeld(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 10.5);
        Husk prey = husk(helper, 12.5, 10.5);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        TestKit.lookAt(kurt, prey);
        kurt.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
        WolverineTests.press(kurt, 3, true);
        WolverineTests.press(kurt, 3, false);
        WolverineTests.step(helper, NightcrawlerAbilities.LANCE_DELAY + 4, () -> {
            check(!NightcrawlerAbilities.lancing(kurt), "a tap is only the lash");
            com.kolodkingal.enhanced.ability.AbilityHandler.onKey(kurt, 3, true);
            WolverineTests.step(helper, NightcrawlerAbilities.LANCE_DELAY + 6, () -> {
                check(NightcrawlerAbilities.lancing(kurt), "held, the spear is levelled");
                check(NightcrawlerAbilities.lancesLanded(kurt) == 0 && prey.getHealth() == 200.0F, "far away it hurts nobody");
                int[] t = {0};
                WolverineTests.until(helper, 40, () -> {
                    if (++t[0] <= 12) {
                        kurt.setPos(kurt.getX() + 0.5, kurt.getY(), kurt.getZ());
                    }
                    return NightcrawlerAbilities.lancesLanded(kurt) > 0;
                }, () -> {
                    check(200.0F - prey.getHealth() > NightcrawlerAbilities.whipDamage(kurt) + 5.0F, "it ran him through: " + (200.0F - prey.getHealth()));
                    int landed = NightcrawlerAbilities.lancesLanded(kurt);
                    WolverineTests.step(helper, 25, () -> {
                        check(NightcrawlerAbilities.lancing(kurt), "still levelled");
                        check(NightcrawlerAbilities.lancesLanded(kurt) <= landed + 1, "standing by the foe it does nothing more");
                        com.kolodkingal.enhanced.ability.AbilityHandler.onKey(kurt, 3, false);
                        check(!NightcrawlerAbilities.lancing(kurt), "let go, it comes down");
                        helper.succeed();
                    }, kurt);
                }, kurt);
            }, kurt);
        }, kurt);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void marksTakeHimBackWithin3000Blocks(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 3.5);
        Vec3 home = kurt.position();
        WolverineTests.press(kurt, 4, true);
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(kurt);
        check(s.marks().size() == 1, "Sneak + B marks this place");
        kurt.teleportTo(home.x + 12, home.y, home.z + 12);
        check(NightcrawlerAbilities.go(kurt, data(kurt), "m0", false), "he goes back to the mark");
        check(kurt.position().distanceTo(home) < 1.5, "at the mark: " + kurt.position());
        String dim = kurt.level().dimension().location().toString();
        ModAttachments.NIGHTCRAWLER.set(kurt, s.plusMark(new NightcrawlerState.Mark("far", dim, home.x + 4000, home.y, home.z),
                NightcrawlerAbilities.MAX_MARKS));
        int far = ModAttachments.NIGHTCRAWLER.get(kurt).marks().size() - 1;
        check(!NightcrawlerAbilities.entries(kurt).get(far).reach(), "the far mark is out of reach on the screen");
        WolverineTests.step(helper, NightcrawlerAbilities.PLACES_COOLDOWN + 1, () -> {
            Vec3 before = kurt.position();
            check(!NightcrawlerAbilities.go(kurt, data(kurt), "m" + far, false), "4000 blocks is too far");
            check(kurt.position().equals(before), "he stayed");
            helper.succeed();
        }, kurt);
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void nTakesThePeopleNearHimAndMakesHimDizzy(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 3.5, 3.5);
        Cow cow = TestKit.spawnWithNoFreeWill(helper, EntityType.COW, new Vec3(4.5, FLOOR, 5.0));
        Vec3 spot = helper.absoluteVec(new Vec3(14.5, FLOOR, 14.5));
        TestKit.lookAt(kurt, spot);
        check(NightcrawlerAbilities.near(kurt).contains(cow), "the cow is near him");
        WolverineTests.press(kurt, 5, false);
        WolverineTests.step(helper, 10, () -> {
            check(kurt.position().distanceTo(spot) < 2.5, "he went: " + kurt.position());
            check(cow.position().distanceTo(kurt.position()) < 4.0, "the cow came along: " + cow.position());
            check(kurt.hasEffect(MobEffects.CONFUSION), "nausea after carrying");
            helper.succeed();
        }, kurt);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void gTurnsTheWallClimbOff(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 5.5, 5.5);
        check(BeastAbilities.climbs(kurt, data(kurt)), "on from the start");
        WolverineTests.press(kurt, 2, false);
        check(data(kurt).toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF) && !BeastAbilities.climbs(kurt, data(kurt)), "G: off");
        WolverineTests.press(kurt, 2, false);
        check(BeastAbilities.climbs(kurt, data(kurt)), "G again: on");
        helper.succeed();
    }

    /** 3.28 (Yuval): he clings to a ceiling too, flat to it, and scuttles along it faster than Beast swings. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void heCrawlsAlongTheCeiling(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 5.5, 5.5);
        int roof = (int) Math.floor(FLOOR) + 4;
        for (int x = 3; x <= 8; x++) {
            for (int z = 3; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, roof, z), Blocks.STONE);
            }
        }
        kurt.setPos(helper.absoluteVec(new Vec3(5.5, roof - 1.85, 5.5)));
        kurt.setOnGround(false);
        check(BeastAbilities.onCeiling(kurt, data(kurt)), "he clings to the ceiling");
        kurt.zza = 1.0F;
        check(BeastAbilities.climb(kurt), "and holds on");
        double speed = kurt.getDeltaMovement().horizontalDistance();
        check(speed > BeastAbilities.CEILING_SPEED + 0.01, "scuttling faster than Beast swings: " + speed);
        WolverineTests.press(kurt, 2, false);
        check(!BeastAbilities.onCeiling(kurt, data(kurt)), "G: the climb off, he lets go");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void heSeesInTheDarkAndHidesInIt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer kurt = kurt(f, 10.5, 10.5);
        int y = (int) Math.floor(FLOOR);
        // a closed stone hut round him: no sky and no lamp
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    if (dx != 0 || dz != 0 || dy == 2) {
                        helper.setBlock(new BlockPos(10 + dx, y + dy, 10 + dz), Blocks.STONE);
                    }
                }
            }
        }
        WolverineTests.until(helper, 60, () -> NightcrawlerAbilities.inTheDark(kurt) && kurt.hasEffect(MobEffects.INVISIBILITY), () -> {
            check(kurt.hasEffect(MobEffects.NIGHT_VISION), "he sees in the dark");
            WolverineTests.step(helper, 2, () -> {
                check(kurt.isInvisible(), "almost invisible in it");
                helper.succeed();
            }, kurt);
        }, kurt);
    }
}
