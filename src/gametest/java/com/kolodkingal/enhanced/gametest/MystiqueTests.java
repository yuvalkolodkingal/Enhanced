package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.LokiAbilities;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.mystique.MystiqueAbilities;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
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
 * and her body. Server-safe.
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
                && HeroAbility.at(Power.MYSTIQUE, 2) == null, "one power, on R");
        check(Variants.of(Power.MYSTIQUE).size() == 4, "three looks and her own skin");
        PowerData data = Powers.get(raven);
        Powers.awaken(raven, Power.BEAST);
        raven.doTick();
        check(data.form().isEmpty(), "another hero is not in her shape");
        helper.succeed();
    }
}
