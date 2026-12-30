package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.iceman.IceSlideEntity;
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
        check(HeroAbility.of(Power.ICEMAN).size() == 10, "5 rows, 4 Sneak variants and (3.34.5) his thermal vision: " + HeroAbility.of(Power.ICEMAN).size());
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
            check(iceman.getInventory().countItem(Items.ARROW) == 0, "(3.21.1: no plain arrows with it)");
            helper.runAfterDelay(6, () -> {
                check(IcemanAbilities.makeWeapon(iceman, index(ModItems.ICE_ARROW.get())), "ice arrows");
                check(iceman.getInventory().countItem(ModItems.ICE_ARROW.get()) == 64, "64 at a click: " + iceman.getInventory().countItem(ModItems.ICE_ARROW.get()));
                helper.runAfterDelay(6, () -> {
                    check(IcemanAbilities.makeWeapon(iceman, index(ModItems.ICE_CRYSTAL.get())), "crystal ice");
                    check(iceman.getInventory().countItem(ModItems.ICE_CRYSTAL.get()) == 64, "64 blocks of it");
                    helper.runAfterDelay(6, () -> {
                        check(IcemanAbilities.makeWeapon(iceman, index(ModItems.ICE_SPIKES.get())), "the spiked wall");
                        check(iceman.getInventory().countItem(ModItems.ICE_SPIKES.get()) == 64, "64 of it");
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static int index(net.minecraft.world.item.Item item) {
        for (int i = 0; i < IcemanAbilities.WEAPONS.size(); i++) {
            if (IcemanAbilities.WEAPONS.get(i).get() == item) {
                return i;
            }
        }
        throw new AssertionError("not on the screen: " + item);
    }

    /** 3.21.1: the sword, the spear and the axe are the game's own kinds of weapon, as strong as netherite's. */
    @EnhancedTest(template = ARENA)
    public static void hisIceWeaponsWorkLikeTheGamesOwn(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(8.5, FLOOR, 8.5);
        check(ModItems.ICE_AXE.get() instanceof net.minecraft.world.item.AxeItem, "the ice axe is an axe");
        check(ModItems.ICE_SWORD.get() instanceof net.minecraft.world.item.SwordItem, "the ice sword a sword");
        net.minecraft.world.item.ItemStack axe = new net.minecraft.world.item.ItemStack(ModItems.ICE_AXE.get());
        check(axe.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) >= Items.NETHERITE_AXE.getDefaultInstance()
                .getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()), "it chops like a netherite axe");
        double[] blows = new double[3];
        net.minecraft.world.item.Item[] items = {ModItems.ICE_SWORD.get(), ModItems.ICE_AXE.get(), ModItems.ICE_SPEAR.get()};
        for (int i = 0; i < 3; i++) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(items[i]));
            player.doTick();
            blows[i] = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }
        check(Math.abs(blows[0] - 8.0) < 1.0E-6, "the sword hits for a netherite sword's 8: " + blows[0]);
        check(Math.abs(blows[1] - 10.0) < 1.0E-6, "the axe for a netherite axe's 10: " + blows[1]);
        check(blows[2] > blows[0], "the spear harder than the sword: " + blows[2]);
        helper.succeed();
    }

    /**
     * 3.28.10 (Yuval: "exactly like the netherite counterparts"): the ice sword and axe are netherite's in everything that
     * is not their ice: the same hit, speed, durability and enchanting value, the same enchantments, repaired with a
     * netherite ingot, and fire and lava do not burn them. The spear, dagger and hammer (no netherite one on 1.21.1) are
     * netherite swords; the bow takes a bow's enchantments.
     */
    @EnhancedTest(template = ARENA)
    public static void hisIceWeaponsAreNetheriteInEverything(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer player = f.player(8.5, FLOOR, 8.5);
        net.minecraft.core.HolderLookup.RegistryLookup<net.minecraft.world.item.enchantment.Enchantment> enchantments =
                helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        net.minecraft.world.item.Item[][] pairs = {{ModItems.ICE_SWORD.get(), Items.NETHERITE_SWORD}, {ModItems.ICE_AXE.get(), Items.NETHERITE_AXE},
                {ModItems.ICE_SPEAR.get(), Items.NETHERITE_SWORD}, {ModItems.ICE_DAGGER.get(), Items.NETHERITE_SWORD},
                {ModItems.ICE_HAMMER.get(), Items.NETHERITE_SWORD}, {ModItems.ICE_BOW.get(), Items.BOW}};
        for (net.minecraft.world.item.Item[] pair : pairs) {
            net.minecraft.world.item.ItemStack ice = new net.minecraft.world.item.ItemStack(pair[0]);
            net.minecraft.world.item.ItemStack netherite = new net.minecraft.world.item.ItemStack(pair[1]);
            String name = ice.getItem().toString();
            check(ice.getMaxDamage() == 2031, name + ": netherite's durability, " + ice.getMaxDamage());
            check(ice.has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT), name + ": fire and lava do not burn it");
            check(ice.getEnchantmentValue() == netherite.getEnchantmentValue(), name + ": enchants like " + pair[1] + ", "
                    + ice.getEnchantmentValue() + " vs " + netherite.getEnchantmentValue());
            for (var enchantment : enchantments.listElements().toList()) {
                boolean on = enchantment.value().canEnchant(netherite), onIce = enchantment.value().canEnchant(ice);
                check(on == onIce, name + ": " + enchantment.key().location() + " goes on it as on " + pair[1] + ": " + onIce);
            }
            if (pair[1] != Items.BOW) {
                check(ice.getItem().isValidRepairItem(ice, new net.minecraft.world.item.ItemStack(Items.NETHERITE_INGOT)), name + ": mended with netherite");
            }
        }
        for (int i = 0; i < 2; i++) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(pairs[i][1]));
            player.doTick();
            double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE), speed = player.getAttributeValue(Attributes.ATTACK_SPEED);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(pairs[i][0]));
            player.doTick();
            check(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - damage) < 1.0E-6, pairs[i][0] + ": the same hit");
            check(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - speed) < 1.0E-6, pairs[i][0] + ": the same speed");
        }
        net.minecraft.world.item.ItemStack sword = new net.minecraft.world.item.ItemStack(ModItems.ICE_SWORD.get());
        check(sword.getDestroySpeed(Blocks.COBWEB.defaultBlockState()) == Items.NETHERITE_SWORD.getDefaultInstance()
                .getDestroySpeed(Blocks.COBWEB.defaultBlockState()), "it cuts cobweb like a netherite sword");
        helper.succeed();
    }

    /** 3.21.1: what he shoots from his ice bow is ice: it can't be picked up, hits twice as hard and freezes. */
    @EnhancedTest(template = ARENA)
    public static void hisIceBowShootsArrowsOfIce(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(2.5, FLOOR, 8.5, Power.ICEMAN);
        ServerPlayer plain = f.player(2.5, FLOOR, 4.5);
        iceman.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.ICE_BOW.get()));
        plain.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.ICE_BOW.get()));
        net.minecraft.world.entity.projectile.AbstractArrow ice = shoot(level, iceman);
        net.minecraft.world.entity.projectile.AbstractArrow other = shoot(level, plain);
        check(com.kolodkingal.enhanced.iceman.IcemanArrows.isIce(ice), "Iceman's arrow is ice");
        check(ice.pickup == net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED, "and can't be picked up");
        check(!com.kolodkingal.enhanced.iceman.IcemanArrows.isIce(other), "anyone else's is a plain arrow");
        Zombie a = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 8.5));
        Zombie b = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 4.5));
        float before = a.getHealth();
        a.hurt(level.damageSources().arrow(ice, iceman), 3.0F);
        b.hurt(level.damageSources().arrow(other, plain), 3.0F);
        float iceHit = before - a.getHealth();
        float plainHit = before - b.getHealth();
        check(iceHit >= plainHit * IcemanConfig.ARROW_DAMAGE.get() - 0.01, "it hits harder: " + iceHit + " to " + plainHit);
        check(a.hasEffect(ModEffects.FROZEN), "and freezes");
        helper.succeed();
    }

    private static net.minecraft.world.entity.projectile.AbstractArrow shoot(ServerLevel level, ServerPlayer shooter) {
        net.minecraft.world.entity.projectile.Arrow arrow = EntityType.ARROW.create(level);
        arrow.setOwner(shooter);
        arrow.setPos(shooter.getX(), shooter.getEyeY(), shooter.getZ());
        level.addFreshEntity(arrow);
        return arrow;
    }

    /** 3.21.1: crystal ice is as hard as obsidian, but an explosion breaks it and fire melts it. */
    @EnhancedTest(template = ARENA)
    public static void crystalIceIsHardButFireAndBlastsBreakIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.level.block.state.BlockState crystal = com.kolodkingal.enhanced.registry.ModBlocks.ICE_CRYSTAL.get().defaultBlockState();
        check(crystal.getDestroySpeed(level, BlockPos.ZERO) == Blocks.OBSIDIAN.defaultBlockState().getDestroySpeed(level, BlockPos.ZERO),
                "as hard as obsidian");
        check(crystal.requiresCorrectToolForDrops(), "and needs a pickaxe");
        check(com.kolodkingal.enhanced.registry.ModBlocks.ICE_CRYSTAL.get().getExplosionResistance() < Blocks.STONE.getExplosionResistance(),
                "but weaker to blasts than stone");
        BlockPos at = helper.absolutePos(new BlockPos(8, (int) FLOOR + 1, 8));
        level.setBlockAndUpdate(at, crystal);
        level.setBlockAndUpdate(at.above(), com.kolodkingal.enhanced.registry.ModBlocks.ICE_SPIKES.get().defaultBlockState());
        check(IceWorks.meltCrystal(level, at, 1) == 2, "a fireball melts it, and the spiked wall");
        check(level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir(), "gone");
        level.setBlockAndUpdate(at, crystal);
        level.explode(null, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 2.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        check(level.getBlockState(at).isAir(), "an explosion breaks it");
        helper.succeed();
    }

    /** 3.21.1: the spiked ice wall pricks what comes against its spikes, not what is on its home side, nor Iceman. */
    @EnhancedTest(template = ARENA)
    public static void theSpikedWallPricksFromItsSpikedSideOnly(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(8, (int) FLOOR, 8));
        net.minecraft.world.level.block.state.BlockState spikes = com.kolodkingal.enhanced.registry.ModBlocks.ICE_SPIKES.get().defaultBlockState()
                .setValue(com.kolodkingal.enhanced.block.IceSpikesBlock.FACING, net.minecraft.core.Direction.EAST);
        level.setBlockAndUpdate(at, spikes);
        Zombie front = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(9.3, FLOOR, 8.5));
        Zombie back = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(7.7, FLOOR, 8.5));
        ServerPlayer iceman = f.player(9.3, FLOOR, 8.5, Power.ICEMAN);
        check(com.kolodkingal.enhanced.block.IceSpikesBlock.pricks(spikes, at, front), "the spikes prick what comes from their side");
        check(!com.kolodkingal.enhanced.block.IceSpikesBlock.pricks(spikes, at, back), "not what is on the home side");
        check(!com.kolodkingal.enhanced.block.IceSpikesBlock.pricks(spikes, at, iceman), "nor Iceman");
        float health = front.getHealth();
        spikes.entityInside(level, at, front);
        check(front.getHealth() < health, "it hurts: " + front.getHealth());
        helper.succeed();
    }

    /** 3.21.1: the ice giant lasts its time ({@code giantSeconds}, 45), then shrinks back and rests a while. */
    @EnhancedTest(template = ARENA, timeoutTicks = 300)
    public static void theIceGiantLastsItsTimeThenRests(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        PowerData data = Powers.get(iceman);
        check(IcemanConfig.GIANT_SECONDS.get() == 45, "about 45 seconds: " + IcemanConfig.GIANT_SECONDS.get());
        IcemanConfig.GIANT_SECONDS.set(3);
        AbilityHandler.onKey(iceman, 3, true, true);
        check(data.is(Live.ICEMAN_GIANT), "the giant");
        run(helper, iceman, 3 * 20 + 5, () -> {
            IcemanConfig.GIANT_SECONDS.set(45);
            check(!data.is(Live.ICEMAN_GIANT), "his time is up: he shrinks back");
            check(!data.isReady(HeroAbility.ICEMAN_GIANT, helper.getLevel().getGameTime()), "and must rest");
            AbilityHandler.onKey(iceman, 3, true, true);
            check(!data.is(Live.ICEMAN_GIANT), "before he can grow again");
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

    /**
     * 3.24.1 (Yuval: in the slide of ice blocks he got stuck and choked): his slide is pieces of ice, never blocks, laid
     * along his way; they let him through while he glides, hold up anyone else (a zombie stands on one), and shatter.
     */
    @EnhancedTest(template = ARENA, timeoutTicks = 260)
    public static void hisSlideIsIceToStandOnNotBlocks(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(3.5, FLOOR + 3, 8.5, Power.ICEMAN);
        iceman.getAbilities().mayfly = true;
        iceman.getAbilities().flying = true;
        run(helper, iceman, 1, () -> {
            BlockPos under = iceman.blockPosition().below();
            check(level.getBlockState(under).isAir(), "no block of ice under him: " + level.getBlockState(under));
            List<IceSlideEntity> pieces = IcemanAbilities.slidePieces(iceman, 4.0);
            check(pieces.size() == 1, "a piece of the slide under him: " + pieces.size());
            IceSlideEntity first = pieces.get(0);
            check(Math.abs(first.top() - iceman.getY()) < 0.01, "its top at his feet: " + first.top() + " / " + iceman.getY());
            check(first.getBbWidth() >= 2.99F, "three blocks wide: " + first.getBbWidth());
            check(!first.solid(), "it never stops him while he glides by");
            // he slides on, four blocks east and one down: pieces all along the way, tilted along it, none a block
            iceman.setPos(iceman.getX() + 4.0, iceman.getY() - 1.0, iceman.getZ());
            run(helper, iceman, 1, () -> {
                List<IceSlideEntity> along = IcemanAbilities.slidePieces(iceman, 8.0);
                check(along.size() >= 6, "a piece every 0.7 blocks of his way: " + along.size());
                check(along.stream().anyMatch(p -> p.getXRot() > 5.0F), "tilted down along his way");
                for (int k = 0; k <= 4; k++) {
                    check(level.getBlockState(under.east(k)).isAir(), "no block " + k + " along: " + level.getBlockState(under.east(k)));
                }
                // he glides away: the slide behind him is solid, a zombie dropped on it stands on it
                iceman.setPos(iceman.getX() + 30.0, iceman.getY(), iceman.getZ());
                check(first.solid(), "away from him, solid");
                Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(3.5, FLOOR + 1, 8.5));
                zombie.setPos(first.getX(), first.top() + 1.2, first.getZ());
                helper.runAfterDelay(25, () -> {
                    check(Math.abs(zombie.getY() - first.top()) < 0.05 && zombie.onGround(),
                            "the zombie stands on the slide: " + zombie.getY() + " / " + first.top());
                    // and it shatters at its time
                    int life = IcemanConfig.SLIDE_ICE_TICKS.get();
                    helper.runAfterDelay(Math.max(1, life - first.tickCount + 2), () -> {
                        check(!first.isAlive(), "the piece has shattered");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** 3.24.1: he stops gliding (G off) over his slide: it holds him, he can stand on it. */
    @EnhancedTest(template = ARENA)
    public static void heCanStandOnHisOwnSlide(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR + 3, 8.5, Power.ICEMAN);
        iceman.getAbilities().mayfly = true;
        iceman.getAbilities().flying = true;
        run(helper, iceman, 1, () -> {
            IceSlideEntity piece = IcemanAbilities.slidePieces(iceman, 4.0).get(0);
            check(!piece.solid(), "gliding: it lets him through");
            iceman.getAbilities().flying = false;
            check(piece.solid(), "not gliding: it holds him");
            check(!helper.getLevel().getEntityCollisions(iceman, iceman.getBoundingBox().expandTowards(0, -0.5, 0)).isEmpty(),
                    "the ice is under his feet to stand on");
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
        com.kolodkingal.enhanced.upgrade.Upgrades.unlockAll(iceman);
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

    /**
     * 3.21.2: what he freezes stays where it was frozen: a zombie pushed and thrown up every tick does not move or rise,
     * a slime's own leaps take it nowhere, and it keeps facing the way it did.
     */
    @EnhancedTest(template = ARENA, timeoutTicks = 200)
    public static void whatHeFreezesCannotMoveOrLeap(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(3.5, FLOOR, 3.5, Power.ICEMAN);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 8.5));
        net.minecraft.world.entity.monster.Slime slime = helper.spawn(EntityType.SLIME, new Vec3(12.5, FLOOR, 12.5));
        slime.setSize(2, true);
        helper.runAfterDelay(20, () -> {
            check(IcemanAbilities.freeze(iceman, zombie, 160) && IcemanAbilities.freeze(iceman, slime, 160), "both frozen");
            Vec3 z0 = zombie.position();
            Vec3 s0 = slime.position();
            float yaw = zombie.getYRot();
            for (int i = 1; i <= 60; i++) {
                helper.runAfterDelay(20 + i, () -> {
                    zombie.setDeltaMovement(0.6, 0.5, 0.3); // (a push and a leap, every tick)
                    zombie.hurtMarked = true;
                });
            }
            helper.runAfterDelay(20 + 62, () -> {
                Vec3 z1 = zombie.position();
                Vec3 s1 = slime.position();
                check(Math.abs(z1.x - z0.x) < 0.01 && Math.abs(z1.z - z0.z) < 0.01, "the zombie did not move: " + z0 + " -> " + z1);
                check(z1.y <= z0.y + 0.01, "nor rise: " + z0.y + " -> " + z1.y);
                check(Math.abs(s1.x - s0.x) < 0.01 && Math.abs(s1.z - s0.z) < 0.01 && s1.y <= s0.y + 0.01,
                        "the slime's leaps took it nowhere: " + s0 + " -> " + s1);
                check(Math.abs(zombie.getYRot() - yaw) < 0.01F, "and it faces the way it did");
                helper.succeed();
            });
        });
    }

    /** 3.21.2: a frozen player is put back where he was frozen. */
    @EnhancedTest(template = ARENA)
    public static void aFrozenPlayerIsHeldWhereHeWasFrozen(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(3.5, FLOOR, 3.5, Power.ICEMAN);
        ServerPlayer frozen = f.player(8.5, FLOOR, 8.5);
        check(IcemanAbilities.freeze(iceman, frozen, 100), "frozen");
        com.kolodkingal.enhanced.iceman.FrozenHold.hold(frozen);
        frozen.setPos(frozen.getX() + 2.0, frozen.getY() + 1.0, frozen.getZ());
        com.kolodkingal.enhanced.iceman.FrozenHold.hold(frozen);
        Vec3 at = helper.absoluteVec(new Vec3(8.5, FLOOR, 8.5));
        check(Math.abs(frozen.getX() - at.x) < 0.01 && Math.abs(frozen.getY() - at.y) < 0.01,
                "he walked and leapt away, and is put back: " + frozen.position() + " vs " + at);
        helper.succeed();
    }

    /** 3.21.2: a frozen hand strikes nothing: a frozen zombie's blow and a frozen player's both do no harm. */
    @EnhancedTest(template = ARENA)
    public static void aFrozenHandStrikesNothing(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(3.5, FLOOR, 3.5, Power.ICEMAN);
        ServerPlayer victim = f.player(8.5, FLOOR, 10.5);
        TestKit.clearSpawnInvulnerability(victim);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 8.5));
        Husk target = TestKit.spawnWithNoFreeWill(helper, EntityType.HUSK, new Vec3(10.5, FLOOR, 10.5));
        ServerPlayer striker = f.player(9.5, FLOOR, 10.5);
        striker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(Items.DIAMOND_SWORD));
        check(IcemanAbilities.freeze(iceman, zombie, 100) && IcemanAbilities.freeze(iceman, striker, 100), "both frozen");
        float health = victim.getHealth();
        victim.hurt(victim.damageSources().mobAttack(zombie), 6.0F);
        check(victim.getHealth() == health, "the frozen zombie's blow does nothing");
        float husk = target.getHealth();
        striker.attack(target);
        check(target.getHealth() == husk, "nor the frozen player's sword: " + target.getHealth());
        helper.succeed();
    }

    /**
     * 3.21.2: a hero with superpowers (Thor) frozen in the ice throws his powers at it: three abilities (30 of its 30) and
     * it breaks and he is free. One without powers cannot.
     */
    @EnhancedTest(template = ARENA)
    public static void aHeroWithPowersBreaksOutOfTheIce(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(3.5, FLOOR, 3.5, Power.ICEMAN);
        ServerPlayer thor = f.player(8.5, FLOOR, 8.5, Power.THOR);
        ServerPlayer plain = f.player(12.5, FLOOR, 12.5);
        check(IcemanConfig.FREEZE_BREAK_HEALTH.get() == 30.0, "about 30: " + IcemanConfig.FREEZE_BREAK_HEALTH.get());
        check(IcemanAbilities.freeze(iceman, thor, 400) && IcemanAbilities.freeze(iceman, plain, 400), "both frozen");
        AbilityHandler.onKey(thor, 1, true);
        AbilityHandler.onKey(thor, 1, false);
        AbilityHandler.onKey(thor, 2, true);
        AbilityHandler.onKey(thor, 2, false);
        check(thor.hasEffect(ModEffects.FROZEN), "two blows: the ice holds");
        check(Math.abs(com.kolodkingal.enhanced.iceman.FrozenHold.iceLeft(thor) - 10.0F) < 0.01F,
                "with 10 of it left: " + com.kolodkingal.enhanced.iceman.FrozenHold.iceLeft(thor));
        AbilityHandler.onKey(thor, 3, true);
        AbilityHandler.onKey(thor, 3, false);
        check(!thor.hasEffect(ModEffects.FROZEN), "the third breaks it: he is free");
        for (int k = 1; k <= 5; k++) {
            AbilityHandler.onKey(plain, k, true);
            AbilityHandler.onKey(plain, k, false);
        }
        check(plain.hasEffect(ModEffects.FROZEN), "one without powers stays in the ice");
        helper.succeed();
    }

    /** 3.21.2: the great shield stops 50 before it shatters, and his HUD is told how much is left. */
    @EnhancedTest(template = ARENA)
    public static void theGreatShieldStopsFiftyAndHisHudKnows(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        PowerData data = Powers.get(iceman);
        check(IcemanConfig.SHIELD_HEALTH.get() == 50.0, "50, not 120: " + IcemanConfig.SHIELD_HEALTH.get());
        AbilityHandler.onKey(iceman, 4, true);
        float max = IcemanAbilities.shieldMax(iceman);
        check(max >= 50.0F && Math.abs(IcemanAbilities.shieldLeft(iceman) - max) < 0.01F, "a fresh shield is whole: " + max);
        IcemanAbilities.wear(iceman, data, 20.0F);
        check(Math.abs(IcemanAbilities.shieldLeft(iceman) - (max - 20.0F)) < 0.01F, "20 of it gone: " + IcemanAbilities.shieldLeft(iceman));
        IcemanAbilities.wear(iceman, data, max - 20.0F);
        check(!data.is(Live.ICEMAN_SHIELD), "and the rest shatters it");
        AbilityHandler.onKey(iceman, 3, true, true);
        long until = IcemanAbilities.giantUntil(iceman);
        check(data.is(Live.ICEMAN_GIANT) && until - helper.getLevel().getGameTime() == IcemanConfig.GIANT_SECONDS.get() * 20L,
                "the giant's end is known, for the seconds on his HUD: " + until);
        helper.succeed();
    }

    /** 3.23.1 (Yuval): after the giant he rests 120 seconds before he can grow again. */
    @EnhancedTest(template = ARENA)
    public static void theIceGiantRestsTwoMinutes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer iceman = f.player(8.5, FLOOR, 8.5, Power.ICEMAN);
        PowerData data = Powers.get(iceman);
        check(IcemanConfig.GIANT_COOLDOWN.get() == 120, "120 seconds: " + IcemanConfig.GIANT_COOLDOWN.get());
        AbilityHandler.onKey(iceman, 3, true, true);
        check(data.is(Live.ICEMAN_GIANT), "the giant");
        IcemanAbilities.giant(iceman, data, false);
        long now = helper.getLevel().getGameTime();
        check(!data.isReady(HeroAbility.ICEMAN_GIANT, now + 119 * 20) && data.isReady(HeroAbility.ICEMAN_GIANT, now + 120 * 20),
                "not again for 120 seconds, then yes");
        helper.succeed();
    }

    /** 3.23.1 (Yuval): fire melts ice: a frozen creature set alight is free, his ice beside fire melts. */
    @EnhancedTest(template = ARENA)
    public static void fireMeltsHisIce(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(3.5, FLOOR, 8.5, Power.ICEMAN);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(8.5, FLOOR, 8.5));
        check(IcemanAbilities.freeze(iceman, zombie, 200), "frozen");
        zombie.invulnerableTime = 0;
        zombie.hurt(level.damageSources().inFire(), 1.0F);
        check(!zombie.hasEffect(ModEffects.FROZEN), "the fire melts it free");
        BlockPos ice = helper.absolutePos(new BlockPos(10, (int) Math.floor(FLOOR), 3));
        check(IceWorks.place(iceman.getUUID(), level, ice, Blocks.PACKED_ICE, 400), "his ice");
        level.setBlock(ice.east(), Blocks.FIRE.defaultBlockState(), 3);
        if (!level.getBlockState(ice.east()).is(Blocks.FIRE)) {
            level.setBlock(ice.east(), Blocks.LAVA.defaultBlockState(), 3);
        }
        long now = level.getGameTime();
        IceWorks.tick(iceman.getUUID(), now - now % 10 + 10);
        check(level.getBlockState(ice).isAir(), "the fire beside it melts his ice: " + level.getBlockState(ice));
        helper.succeed();
    }

    /** 3.23.1 (Yuval): Iceman freezes fire: the Freeze Ray puts out fires and burning creatures and freezes fireballs. */
    @EnhancedTest(template = ARENA)
    public static void theFreezeRayPutsOutFire(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer iceman = f.player(3.5, FLOOR, 8.5, Power.ICEMAN);
        Zombie zombie = TestKit.spawnWithNoFreeWill(helper, EntityType.ZOMBIE, new Vec3(7.5, FLOOR, 8.5));
        zombie.igniteForSeconds(10);
        net.minecraft.world.entity.projectile.SmallFireball ball = new net.minecraft.world.entity.projectile.SmallFireball(
                EntityType.SMALL_FIREBALL, level);
        Vec3 at = helper.absoluteVec(new Vec3(5.5, FLOOR + 1.5, 8.5));
        ball.setPos(at.x, at.y, at.z);
        level.addFreshEntity(ball);
        Vec3 eye = iceman.getEyePosition();
        int n = IcemanAbilities.quench(iceman, level, eye, helper.absoluteVec(new Vec3(9.5, FLOOR + 1.5, 8.5)));
        check(!zombie.isOnFire(), "the burning zombie is put out");
        check(!ball.isAlive(), "the fireball is frozen out of the air");
        check(n >= 2, "two fires: " + n);
        helper.succeed();
    }

}
