package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.LokiAbilities;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.mystique.MystiqueAbilities;
import com.kolodkingal.enhanced.mystique.Unnoticed;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Mystique (3.32): a random animal, the creature and the player she looks at, her own shape again, a boss she can't copy,
 * and her body; (3.33) her wings, what an animal's shape gives, no poison, and nobody after an animal. Server-safe.
 */
public final class MystiqueTests {
    private static final String BATCH = "mystique";

    private static String form(ServerPlayer player) {
        return Powers.get(player).form();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void rIsAnotherAnimalEachTime(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        // (whoever she looks at: R alone never copies)
        Husk husk = WolverineTests.husk(helper, 8.5, 4.5);
        TestKit.lookAt(raven, husk);
        Set<String> seen = new HashSet<>();
        String last = "";
        for (int i = 0; i < 40; i++) {
            WolverineTests.press(raven, 1, false);
            String now = form(raven);
            check(!now.equals(last), "never the animal she already is: " + now);
            check(MystiqueAbilities.ANIMALS.stream().anyMatch(a -> LokiForm.creature(a).serialize().equals(now)), "an animal: " + now);
            seen.add(now);
            last = now;
        }
        check(seen.size() >= 8, "random ones: " + seen);
        for (EntityType<?> animal : MystiqueAbilities.ANIMALS) {
            check(!animal.is(ModTags.SHAPESHIFT_IMMUNE), animal + " can be copied");
        }
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void sneakRIsWhoSheLooksAt(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        Husk husk = WolverineTests.husk(helper, 8.5, 4.5);
        husk.setTarget(raven);
        check(husk.getTarget() == raven, "it hunts her");
        TestKit.lookAt(raven, husk);
        WolverineTests.press(raven, 1, true);
        check(form(raven).equals("minecraft:husk"), "the husk's shape: " + form(raven));
        check(husk.getTarget() == null && LokiAbilities.passesAs(raven, EntityType.HUSK), "and husks take her for one of them");
        husk.setTarget(raven);
        check(husk.getTarget() == null, "for as long as she is one");

        ServerPlayer other = f.player(4.5, FLOOR, 8.5, Power.NONE);
        TestKit.lookAt(raven, other);
        WolverineTests.press(raven, 1, true);
        check(LokiForm.of(Powers.get(raven)).filter(shape -> other.getUUID().equals(shape.player())).isPresent(),
                "the player's face: " + form(raven));

        TestKit.look(raven, 0.0F, -90.0F);
        WolverineTests.press(raven, 1, true);
        check(form(raven).isEmpty(), "looking at no one, she is herself again");

        husk.discard();
        var boss = TestKit.spawnWithNoFreeWill(helper, EntityType.ELDER_GUARDIAN, new Vec3(9.5, FLOOR + 1.0, 4.5));
        TestKit.lookAt(raven, boss);
        WolverineTests.press(raven, 1, true);
        check(form(raven).isEmpty(), "a boss can't be copied");

        WolverineTests.press(raven, 1, false);
        check(!form(raven).isEmpty() && LokiAbilities.unmask(raven) && form(raven).isEmpty(), "the Soul Stone sees who she is");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herBodyIsTougherFasterAndStronger(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        check(raven.getMaxHealth() == 24.0F, "two more hearts: " + raven.getMaxHealth());
        check(raven.getAttributeValue(Attributes.ATTACK_DAMAGE) == 1.0 + MystiqueAbilities.ATTACK_BONUS,
                "stronger: " + raven.getAttributeValue(Attributes.ATTACK_DAMAGE));
        check(Math.abs(raven.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.125) < 0.001,
                "faster: " + raven.getAttributeValue(Attributes.MOVEMENT_SPEED));
        WolverineTests.press(raven, 1, false);
        raven.doTick();
        check(raven.getMaxHealth() == 24.0F, "in another shape too");
        check(!Power.MYSTIQUE.canFly() && HeroAbility.at(Power.MYSTIQUE, 1) == HeroAbility.MYSTIQUE_SHAPESHIFT
                && HeroAbility.at(Power.MYSTIQUE, 2) == HeroAbility.MYSTIQUE_WINGS, "the shapes on R, the wings on G");
        check(Variants.of(Power.MYSTIQUE).size() == 4, "three looks and her own skin");
        PowerData data = Powers.get(raven);
        Powers.awaken(raven, Power.BEAST);
        raven.doTick();
        check(data.form().isEmpty(), "another hero is not in her shape");
        helper.succeed();
    }

    /** (3.34.2, Yuval) every shapeshifter is as big as the creature they turned into. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aShapeshifterIsAsBigAsTheirShape(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        for (Power power : new Power[]{Power.MYSTIQUE, Power.LOKI}) {
            ServerPlayer player = FantasticTests.hero(f, 4.5, 4.5, power);
            float width = player.getBbWidth();
            float height = player.getBbHeight();
            for (EntityType<?> type : new EntityType<?>[]{EntityType.RABBIT, EntityType.HORSE, EntityType.COD, EntityType.IRON_GOLEM}) {
                shape(player, type);
                player.doTick();
                check(player.getBbWidth() == type.getWidth() && player.getBbHeight() == type.getHeight(),
                        power + " as " + type + ": " + player.getBbWidth() + " x " + player.getBbHeight());
                check(player.getEyeHeight() <= player.getBbHeight(), "eyes inside it: " + player.getEyeHeight());
            }
            // a roof one block up: no room for a horse, so she stays a rabbit's size until there is
            shape(player, EntityType.RABBIT);
            player.doTick();
            net.minecraft.core.BlockPos roof = player.blockPosition().above();
            player.level().setBlockAndUpdate(roof, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            shape(player, EntityType.HORSE);
            player.doTick();
            check(player.getBbHeight() == EntityType.RABBIT.getHeight(), "no room for a horse: " + player.getBbHeight());
            player.level().setBlockAndUpdate(roof, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            player.doTick();
            check(player.getBbHeight() == EntityType.HORSE.getHeight(), "and now there is: " + player.getBbHeight());
            shape(player, null);
            player.doTick();
            check(player.getBbWidth() == width && player.getBbHeight() == height, "their own size again");
            player.discard();
        }
        helper.succeed();
    }

    private static void shape(ServerPlayer player, EntityType<?> type) {
        PowerData data = Powers.get(player);
        data.setForm(type == null ? "" : LokiForm.creature(type).serialize());
        PowerTicker.applyPassives(player, data);
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void poisonDoesNothingToHer(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        ServerPlayer other = f.player(6.5, FLOOR, 6.5, Power.NONE);
        raven.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        other.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        check(!raven.hasEffect(MobEffects.POISON), "no poison takes on her");
        check(other.hasEffect(MobEffects.POISON), "it does on anyone else");
        raven.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
        check(raven.hasEffect(MobEffects.WITHER), "only poison");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void gGrowsHerWings(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        PowerData data = Powers.get(raven);
        check(!raven.mayFly(), "no wings, no flight");
        WolverineTests.press(raven, 2, false);
        check(data.is(Live.MYSTIQUE_WINGS) && raven.mayFly(), "G: wings, and they carry her");
        WolverineTests.press(raven, 2, false);
        check(!data.is(Live.MYSTIQUE_WINGS) && !raven.mayFly(), "G again: folded away");
        WolverineTests.press(raven, 2, false);
        WolverineTests.press(raven, 1, false);
        check(!data.is(Live.MYSTIQUE_WINGS), "an animal has no wings of hers");
        shape(raven, EntityType.HORSE);
        WolverineTests.press(raven, 2, false);
        check(!data.is(Live.MYSTIQUE_WINGS) && !raven.mayFly(), "nor can a horse grow them");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void anAnimalsShapeGivesWhatItCanDo(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        double walk = raven.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double jump = raven.getAttributeValue(Attributes.JUMP_STRENGTH);
        shape(raven, EntityType.BAT);
        check(raven.mayFly(), "a bat flies");
        shape(raven, EntityType.HORSE);
        check(!raven.mayFly() && raven.getAttributeValue(Attributes.MOVEMENT_SPEED) > walk * 1.3, "a horse runs, and doesn't fly");
        shape(raven, EntityType.GOAT);
        check(raven.getAttributeValue(Attributes.JUMP_STRENGTH) > jump + 0.3, "a goat jumps");
        shape(raven, EntityType.TURTLE);
        check(raven.getArmorValue() >= 12, "a turtle has its shell: " + raven.getArmorValue());
        shape(raven, EntityType.SPIDER);
        check(MystiqueAbilities.climbs(Powers.get(raven)), "a spider climbs");
        shape(raven, com.kolodkingal.enhanced.registry.ModEntities.ASGARDIAN.get());
        check(raven.getAttributeValue(Attributes.MOVEMENT_SPEED) == walk && !raven.mayFly(), "a person's shape gives nothing");
        ServerPlayer other = f.player(6.5, FLOOR, 6.5, Power.FALCON);
        Powers.get(raven).setForm(LokiForm.player(other.getUUID(), "x").serialize());
        PowerTicker.applyPassives(raven, Powers.get(raven));
        check(raven.getAttributeValue(Attributes.MOVEMENT_SPEED) == walk && !raven.mayFly(), "nor a hero's");
        shape(raven, null);
        check(raven.getAttributeValue(Attributes.JUMP_STRENGTH) == jump, "and all of it goes with the shape");
        helper.succeed();
    }

    /** (3.34.1) What a shape gives is modifiers and rules, not potions: nothing on her but the unseen sight in the dark. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void herShapesGiveNoPotionEffects(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        var swim = com.kolodkingal.enhanced.platform.Platform.get().attributes().swimSpeed();
        double swims = raven.getAttributeValue(swim);
        double gravity = raven.getAttributeValue(Attributes.GRAVITY);

        shape(raven, EntityType.DOLPHIN);
        raven.setAirSupply(20);
        raven.doTick();
        check(raven.getAttributeValue(swim) > swims * 2.0, "a dolphin swims fast: " + raven.getAttributeValue(swim));
        check(raven.getAirSupply() >= raven.getMaxAirSupply() - 1, "and never runs out of air");
        check(raven.getActiveEffects().isEmpty(), "with no potion effect: " + raven.getActiveEffects());

        shape(raven, EntityType.BLAZE);
        raven.doTick();
        raven.invulnerableTime = 0;
        float health = raven.getHealth();
        raven.hurt(raven.damageSources().lava(), 4.0F);
        check(raven.getHealth() == health, "lava does nothing to a blaze");
        check(raven.getActiveEffects().isEmpty(), "with no potion effect: " + raven.getActiveEffects());

        shape(raven, EntityType.CHICKEN);
        Vec3 up = raven.position().add(0.0, 4.0, 0.0);
        raven.setOnGround(false);
        for (int i = 0; i < 3; i++) {
            raven.setPos(up.x, up.y + i * 0.2, up.z);
            shape(raven, EntityType.CHICKEN);
            check(raven.getAttributeValue(Attributes.GRAVITY) == gravity, "on the way up a chicken weighs what she does");
        }
        raven.setPos(up.x, up.y, up.z);
        shape(raven, EntityType.CHICKEN);
        check(raven.getAttributeValue(Attributes.GRAVITY) < gravity * 0.2, "on the way down it flutters: "
                + raven.getAttributeValue(Attributes.GRAVITY));
        check(raven.getActiveEffects().isEmpty(), "with no potion effect: " + raven.getActiveEffects());
        raven.setOnGround(true);
        shape(raven, EntityType.CHICKEN);
        check(raven.getAttributeValue(Attributes.GRAVITY) == gravity, "and lands");

        shape(raven, EntityType.BAT);
        raven.doTick();
        check(raven.hasEffect(MobEffects.NIGHT_VISION)
                && raven.getActiveEffects().stream().noneMatch(e -> e.isVisible() || e.showIcon()), "a bat's sight is unseen");

        shape(raven, null);
        check(raven.getAttributeValue(swim) == swims, "it all goes with the shape");
        raven.invulnerableTime = 0;
        raven.hurt(raven.damageSources().lava(), 4.0F);
        check(raven.getHealth() < health, "and lava burns her again");
        helper.succeed();
    }

    /** (3.34.1) Wings folded in the air: she comes down gently, by her weight and not by a potion. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void foldedWingsLetHerDownGently(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        double gravity = raven.getAttributeValue(Attributes.GRAVITY);
        WolverineTests.press(raven, 2, false);
        Vec3 up = raven.position().add(0.0, 4.0, 0.0);
        raven.setPos(up);
        raven.setOnGround(false);
        raven.getAbilities().flying = true;
        WolverineTests.press(raven, 2, false);
        raven.setPos(up.x, up.y - 0.1, up.z);
        PowerTicker.applyPassives(raven, Powers.get(raven));
        raven.setPos(up.x, up.y - 0.2, up.z);
        PowerTicker.applyPassives(raven, Powers.get(raven));
        check(raven.getAttributeValue(Attributes.GRAVITY) < gravity * 0.2, "gently: " + raven.getAttributeValue(Attributes.GRAVITY));
        check(raven.getActiveEffects().isEmpty(), "with no potion effect: " + raven.getActiveEffects());
        raven.setOnGround(true);
        PowerTicker.applyPassives(raven, Powers.get(raven));
        check(raven.getAttributeValue(Attributes.GRAVITY) == gravity, "until she lands");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void nobodyAttacksAnAnimalUntilItAttacks(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer raven = FantasticTests.hero(f, 4.5, 4.5, Power.MYSTIQUE);
        Husk husk = WolverineTests.husk(helper, 6.5, 4.5);
        Husk second = WolverineTests.husk(helper, 8.5, 8.5);
        husk.setTarget(raven);
        check(husk.getTarget() == raven, "as herself she is hunted");
        WolverineTests.press(raven, 1, false);
        check(husk.getTarget() == null, "as an animal it loses her");
        husk.setTarget(raven);
        check(husk.getTarget() == null && Unnoticed.by(husk, raven), "and won't pick her");
        check(helper.getLevel().getNearestPlayer(TargetingConditions.forCombat().ignoreLineOfSight(), husk) != raven,
                "nor find her when it looks for someone to fight");
        float health = raven.getHealth();
        raven.hurt(raven.damageSources().mobAttack(husk), 4.0F);
        check(raven.getHealth() == health, "nor hurt her by brushing past");

        husk.hurt(raven.damageSources().playerAttack(raven), 1.0F);
        check(!Unnoticed.by(husk, raven), "it knows her once she strikes it");
        husk.setTarget(raven);
        check(husk.getTarget() == raven, "and hunts her");
        second.setTarget(raven);
        check(second.getTarget() == null, "the other one still sees an animal");

        WolverineTests.press(raven, 1, false);
        check(husk.getTarget() == null && Unnoticed.by(husk, raven), "a new shape, and it loses her again");
        TestKit.look(raven, 0.0F, -90.0F);
        WolverineTests.press(raven, 1, true);
        husk.setTarget(raven);
        check(form(raven).isEmpty() && husk.getTarget() == raven, "as herself she is hunted again");
        helper.succeed();
    }
}
