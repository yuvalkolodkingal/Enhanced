package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.ScrapStorm;
import com.kolodkingal.enhanced.ability.ThorAbilities;
import com.kolodkingal.enhanced.ability.ThorAllFather;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.custom.HeroLooks;
import com.kolodkingal.enhanced.entity.ScrapBallEntity;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * 3.27 (Eilon): the Doomsday looks, Thor the All-Father (Gungnir: golden lightning, three times the strength, the golden
 * charge of his weapons) and Magneto's Scrap Storm. Server-safe.
 */
public final class DoomsdayTests {
    private static final String BATCH = "doomsday";

    static ServerPlayer hero(TestKit.Fixture f, double x, double z, Power power) {
        ServerPlayer p = f.player(x, FLOOR, z, power);
        f.onClose(() -> HeroLifecycle.onLogout(p));
        p.doTick();
        p.setHealth(p.getMaxHealth());
        return p;
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theNewLooksAreThere(GameTestHelper helper) {
        check(Variants.get(Power.THOR, "doomsday").id().equals("doomsday"), "Thor's Doomsday look");
        check(Variants.get(Power.SPIDER_MAN, "doomsday").id().equals("doomsday"), "Spider-Man's");
        check(Variants.get(Power.CYCLOPS, "doomsday").id().equals("doomsday"), "Cyclops's");
        check(Variants.get(Power.WOLVERINE, "mcu").id().equals("mcu"), "Wolverine's MCU suit");
        check(Variants.of(Power.MAGNETO).get(0).id().equals(HeroLooks.SUIT) && Variants.hasChoice(Power.MAGNETO)
                && Variants.get(Power.MAGNETO, "doomsday").slim(), "Magneto: his suit first, then Doomsday");
        check(Variants.get(Power.MAGNETO, "default").id().equals(HeroLooks.SUIT), "an old Magneto still wears his suit");
        check(HeroAbility.MAGNETO_SCRAP_STORM.hero() == Power.MAGNETO && HeroAbility.THOR_GOLD_CHARGE.hero() == Power.THOR,
                "the two Sneak variants");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 100)
    public static void gungnirMakesThorTheAllFather(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer thor = hero(f, 5.5, 5.5, Power.THOR);
        double health = thor.getMaxHealth();
        double armor = thor.getAttributeValue(Attributes.ARMOR);
        thor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STORMBREAKER.get()));
        thor.getInventory().add(new ItemStack(ModItems.GUNGNIR.get()));
        PowerTicker.tick(thor);
        PowerTicker.tick(thor);
        PowerData data = Powers.get(thor);
        check(data.is(Live.THOR_ALLFATHER) && ThorAllFather.is(thor), "Gungnir with him: the All-Father");
        check(thor.getMaxHealth() >= health * 2.9, "three times the health: " + health + " -> " + thor.getMaxHealth());
        check(thor.getAttributeValue(Attributes.ARMOR) >= armor * 2.9, "three times the armour");
        check(ThorAllFather.flightSpeed(0.11F) > 0.3F, "he flies three times as fast");
        WolverineTests.press(thor, 4, true);
        ItemStack axe = thor.getMainHandItem();
        long now = thor.level().getGameTime();
        check(ThorAllFather.charged(axe, now) && ThorAllFather.chargeFactor(axe, now) == ThorAllFather.CHARGED_FACTOR,
                "Sneak + B: the axe is golden");
        check(!data.toggle(com.kolodkingal.enhanced.power.Toggle.GOD_OF_THUNDER), "and the God of Thunder was not switched");
        ThorAllFather.expire(axe, now + ThorAllFather.CHARGE_TICKS + 1);
        check(!ThorAllFather.charged(axe, now + ThorAllFather.CHARGE_TICKS + 1), "a minute later the charge is gone");
        for (int slot = 0; slot < thor.getInventory().getContainerSize(); slot++) {
            if (thor.getInventory().getItem(slot).is(ModItems.GUNGNIR.get())) {
                thor.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        }
        PowerTicker.tick(thor);
        PowerTicker.tick(thor);
        // (3.27.2, Yuval: once he held it, the Odin Force is his for good)
        check(data.is(Live.THOR_ALLFATHER), "without the spear he is still the All-Father");
        check(com.kolodkingal.enhanced.registry.ModAttachments.ASGARD.get(thor).has(com.kolodkingal.enhanced.asgard.AsgardProgress.ALLFATHER),
                "and it is saved");
        check(ThorAllFather.GOLD == com.kolodkingal.enhanced.odin.OdinAbilities.GOLD, "his powers in the Odin Force's gold");
        ThorAllFather.forget(thor, data);
        PowerTicker.tick(thor);
        check(!data.is(Live.THOR_ALLFATHER), "Thor no more: the Odin Force leaves him");
        check(thor.getMaxHealth() <= health + 0.01, "his health is Thor's again");
        WolverineTests.press(thor, 4, true);
        check(!ThorAllFather.charged(thor.getMainHandItem(), thor.level().getGameTime()), "Thor alone cannot charge");
        check(ThorAbilities.holdsWeapon(thor), "the axe still in hand");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH, timeoutTicks = 260)
    public static void magnetosScrapStormThrowsSevenBalls(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer magneto = hero(f, 3.5, 10.5, Power.MAGNETO);
        Husk husk = WolverineTests.husk(helper, 16.5, 10.5);
        TestKit.lookAt(magneto, husk);
        WolverineTests.press(magneto, 3, true);
        check(ScrapStorm.running(magneto) && Powers.get(magneto).is(Live.MAGNETO_SCRAP_STORM), "Sneak + V: the storm");
        int[] seen = {0};
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        WolverineTests.step(helper, 7 * ScrapStorm.INTERVAL + 30, () -> {
            check(ids.size() == ScrapStorm.BALLS, "seven balls: " + ids.size());
            check(!ScrapStorm.running(magneto), "and the storm is over");
            check(husk.getHealth() < 200.0F, "the husk was struck: " + husk.getHealth());
            helper.succeed();
        }, magneto);
        helper.onEachTick(() -> {
            TestKit.lookAt(magneto, husk);
            for (ScrapBallEntity ball : magneto.serverLevel().getEntitiesOfClass(ScrapBallEntity.class,
                    new AABB(magneto.blockPosition()).inflate(64))) {
                ids.add(ball.getId());
            }
            seen[0]++;
        });
    }
}
