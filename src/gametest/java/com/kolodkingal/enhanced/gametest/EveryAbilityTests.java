package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.doom.DoomsMind;
import com.kolodkingal.enhanced.ability.UltimateWanda;
import net.minecraft.world.level.block.BaseFireBlock;
import com.kolodkingal.enhanced.ironman.IronSuits;
import com.kolodkingal.enhanced.ironman.IronManState;
import com.kolodkingal.enhanced.ability.CosmicSpider;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.custom.CustomHero;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.ultimate.Ultimate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static com.kolodkingal.enhanced.gametest.CustomKitSupport.def;
import static com.kolodkingal.enhanced.gametest.CustomKitSupport.press;
import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * Every card of the Hero Creator works in a custom hero's hands (3.34.5, Yuval: "All of the abilities from every hero should
 * be in the hero creator"): each hero ability with a key is given alone (with what it needs) to a custom hero, its key is held
 * for a while and let go before a creature, and something must come of it: a state, a cooldown, a blow, a move, something in the
 * world. A card whose code asks who the hero is, and not what he has, does nothing here.
 */
public final class EveryAbilityTests {
    private static final String BATCH = "every_ability_";
    private static final int GROUPS = 8;
    /** The ticks of one ability: he settles, the key goes down, the key comes up, the end. */
    private static final int DOWN = 4;
    private static final int UP = 14;
    private static final int END = 26;
    private static final int LIMIT = 1500;

    /** Abilities whose key only opens a screen of the client, so that the server has nothing to show for it. */
    private static final Set<HeroAbility> SCREENS = Set.of(HeroAbility.HEIMDALL_BIFROST, HeroAbility.NIGHTCRAWLER_PLACES,
            HeroAbility.WANDA_RED_PORTALS, HeroAbility.SPIDER_COSMIC_PORTALS, HeroAbility.BILLY_GIFT,
            HeroAbility.ICEMAN_WEAPONS);
    /**
     * Abilities that need a thing this arena has not (someone inside the shield, a Sentry of his own, a wound to heal, a shape
     * to leave, someone carried), and say nothing without it.
     */
    private static final Set<HeroAbility> NEEDS_MORE = Set.of(HeroAbility.SUE_SHIELD_EJECT, HeroAbility.ULTRON_COMMAND,
            HeroAbility.DEADPOOL_CHIMICHANGA, HeroAbility.WITCH_TRUE_FORM, HeroAbility.NIGHTCRAWLER_CARRY_TO);

    private static List<HeroAbility> group(int g) {
        List<HeroAbility> all = new ArrayList<>();
        for (HeroAbility a : HeroAbility.values()) {
            if (a.takesBox() && a.home >= 1 && a.home <= 5 && !SCREENS.contains(a) && !NEEDS_MORE.contains(a)) {
                all.add(a);
            }
        }
        List<HeroAbility> mine = new ArrayList<>();
        for (int i = g; i < all.size(); i += GROUPS) {
            mine.add(all.get(i));
        }
        return mine;
    }

    /** What can be seen of the hero and the world round him, as words. */
    private static Set<String> seen(ServerPlayer p, Husk husk, Vec3 start) {
        Set<String> s = new TreeSet<>();
        PowerData data = Powers.get(p);
        for (Live live : Live.values()) {
            if (data.is(live)) {
                s.add("live " + live);
            }
        }
        for (Toggle toggle : Toggle.values()) {
            if (data.toggle(toggle)) {
                s.add("toggle " + toggle);
            }
        }
        long now = p.level().getGameTime();
        for (int i = 1; i <= 5; i++) {
            if (data.cooldownUntil(i) > now) {
                s.add("cooldown");
            }
        }
        s.add("beam " + data.beamActive() + " shield " + data.chaosShieldActive() + " held " + (data.heldEntityId() != -1)
                + " phased " + data.visionPhased() + " slow " + data.slowMo() + " magnetic " + data.magneticShield()
                + " disguise " + data.disguise() + " walkman " + data.walkman() + " form " + data.form());
        for (MobEffectInstance e : p.getActiveEffects()) {
            s.add("effect " + e.getDescriptionId());
        }
        s.add("flying " + p.getAbilities().flying);
        if (p.position().distanceTo(start) > 0.6 || p.getDeltaMovement().length() > 0.3) {
            s.add("moved");
        }
        s.add("husk " + husk.isAlive() + " " + Math.round(husk.getHealth()) + " " + husk.isOnFire() + " " + husk.getActiveEffects().size());
        s.add("bracing " + IronSuits.state(p).has(IronManState.BRACING));
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (!p.getInventory().getItem(i).isEmpty()) {
                s.add("item " + p.getInventory().getItem(i));
            }
        }
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(24.0))) {
            if (e != husk && !(e instanceof Player)) {
                s.add("entity " + e.getType().getDescriptionId());
            }
        }
        BlockPos at = p.blockPosition();
        int hash = 0;
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-7, -2, -7), at.offset(9, 4, 9))) {
            hash = hash * 31 + p.level().getBlockState(b).hashCode();
        }
        s.add("blocks " + hash);
        return s;
    }

    private static void run(GameTestHelper helper, int g) {
        TestKit.Fixture f = TestKit.fixture(helper);
        List<HeroAbility> rows = group(g);
        List<String> silent = new ArrayList<>();
        ServerPlayer[] who = new ServerPlayer[1];
        Husk[] husk = new Husk[1];
        Vec3[] start = new Vec3[1];
        List<Set<String>> before = new ArrayList<>();
        boolean[] worked = new boolean[1];
        Set<String> changes = new TreeSet<>();
        f.everyTick(LIMIT, t -> {
            int i = (t - 1) / (END + 1);
            int k = (t - 1) % (END + 1);
            if (i >= rows.size()) {
                check(silent.isEmpty(), silent.size() + " cards do nothing: " + silent);
                return true;
            }
            HeroAbility a = rows.get(i);
            if (k == 0) {
                worked[0] = false;
                before.clear();
                changes.clear();
                CustomKitSupport.Def def = def();
                for (String need : a.requires()) {
                    def.pick(need, 5);
                }
                CustomHero hero = def.pick(a.id(), 5).key(1, a.id()).build();
                if (hero.pick(a) == null || hero.binding(1, false).isEmpty()) {
                    silent.add(a.id() + " (cannot be picked or bound)");
                }
                husk[0] = WolverineTests.husk(helper, a.hero == Power.DEADPOOL ? 8.5 : 10.5, 6.5);
                who[0] = CustomKitSupport.hero(f, 6.5, 6.5, hero);
                Ultimate.grant(who[0], true);
                start[0] = who[0].position();
                TestKit.lookAt(who[0], husk[0]);
            }
            ServerPlayer p = who[0];
            if (k == 1 && a.requires().contains("spider.cosmic")) {
                CosmicSpider.setEnergy(p, Powers.get(p), CosmicSpider.max());
                CosmicSpider.enter(p, Powers.get(p));
            }
            if (k > 0) {
                CustomKitSupport.tickN(p, 1);
            }
            if (k == DOWN) {
                before.add(seen(p, husk[0], start[0]));
                TestKit.sentPackets(p).clear();
                press(p, 1, false, true);
            } else if (k == UP) {
                press(p, 1, false, false);
            }
            if (k >= DOWN) {
                Set<String> news = seen(p, husk[0], start[0]);
                news.removeAll(before.get(0));
                changes.addAll(news);
                worked[0] = !changes.isEmpty();
            }
            if (k == END) {
                Enhanced.LOGGER.info("card {}: {}", a.id(), changes);
                if (!worked[0]) {
                    String said = "";
                    for (Object packet : TestKit.sentPackets(p)) {
                        if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                            said = chat.content().getString();
                        }
                    }
                    // (one that tells him what it needs, his axe, some metal, a wall, is at work)
                    if (said.isEmpty()) {
                        silent.add(a.id());
                    }
                    Enhanced.LOGGER.info("card {} says: {}", a.id(), said);
                }
                Powers.setPower(p, Power.NONE);
                p.discard();
                for (Entity e : helper.getLevel().getEntities((Entity) null, p.getBoundingBox().inflate(24.0), e -> !(e instanceof Player))) {
                    e.discard();
                }
                BlockPos at = BlockPos.containing(start[0]); // (the fires he lit go out before the next)
                for (BlockPos b : BlockPos.betweenClosed(at.offset(-7, -1, -7), at.offset(20, 5, 20))) {
                    if (helper.getLevel().getBlockState(b).getBlock() instanceof BaseFireBlock) {
                        helper.getLevel().removeBlock(b, false);
                    }
                }
            }
            return false;
        });
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "0", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething0(GameTestHelper helper) {
        run(helper, 0);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "1", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething1(GameTestHelper helper) {
        run(helper, 1);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "2", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething2(GameTestHelper helper) {
        run(helper, 2);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "3", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething3(GameTestHelper helper) {
        run(helper, 3);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "4", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething4(GameTestHelper helper) {
        run(helper, 4);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "5", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething5(GameTestHelper helper) {
        run(helper, 5);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "6", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething6(GameTestHelper helper) {
        run(helper, 6);
    }

    @EnhancedTest(template = ARENA, batch = BATCH + "7", timeoutTicks = LIMIT + 20)
    public static void everyCardDoesSomething7(GameTestHelper helper) {
        run(helper, 7);
    }

    // ---- what a hero's other forms give, and the rules they come with ----

    /** Anyone may put them in a hero, but the ultimate ones answer only to a player with Ultimate; the rest of him is not changed. */
    @EnhancedTest(template = ARENA, batch = BATCH + "rules", timeoutTicks = 60)
    public static void theUltimateOnesNeedUltimate(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer p = CustomKitSupport.hero(f, 6.5, 6.5, def().pick("wanda.ultimate_form", 5).key(1, "wanda.ultimate_form")
                .pick("wanda.chaos_beam", 5).key(2, "wanda.chaos_beam").build());
        PowerData data = Powers.get(p);
        check(!UltimateWanda.is(data), "one of her abilities does not make him Ultimate Wanda");
        CustomKitSupport.tap(p, 1, false);
        check(!data.is(Live.WANDA_ULTIMATE) && !UltimateWanda.is(data), "without Ultimate nothing happens");
        Ultimate.grant(p, true);
        CustomKitSupport.tap(p, 1, false);
        check(UltimateWanda.is(data) && !UltimateWanda.herself(data), "with it he has her might, and keeps his own look and keys");
        CustomKitSupport.tap(p, 1, false);
        check(!UltimateWanda.is(data), "and lets it go");
        helper.succeed();
    }

    /** Doctor Doom's: his shut mind goes with his armour, and the witches a custom hero calls stay with him. */
    @EnhancedTest(template = ARENA, batch = BATCH + "rules", timeoutTicks = 80)
    public static void doomsWitchesAndHisShutMind(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer p = CustomKitSupport.hero(f, 6.5, 6.5, def().pick("doctor_doom.summon_witches", 5)
                .key(1, "doctor_doom.summon_witches").pick(HeroAbility.DOOM_ARMOR.id(), 5).build());
        check(DoomsMind.is(p), "his mind is shut");
        ServerPlayer other = CustomKitSupport.hero(f, 3.5, 3.5, def().pick("doctor_doom.magic_blade", 5).key(1, "doctor_doom.magic_blade").build());
        check(!DoomsMind.is(other), "not one who only has the blade");
        CustomKitSupport.tap(p, 1, false);
        f.everyTick(60, t -> {
            CustomKitSupport.tickN(p, 1);
            if (t < 55) {
                return false;
            }
            int witches = helper.getLevel().getEntitiesOfClass(DoomWitchEntity.class, p.getBoundingBox().inflate(16.0)).size();
            check(witches == 3, "his three witches are still with him: " + witches);
            return true;
        });
    }

    /** The Human Torch's blast and fireballs wait on the key they are on, and Flame On is the only one that burns his body. */
    @EnhancedTest(template = ARENA, batch = BATCH + "rules", timeoutTicks = 60)
    public static void theTorchsFiresAreOnTheirOwnKeys(GameTestHelper helper) {
        PowerData data = CustomKitSupport.data(def().pick("human_torch.fireball", 5).key(5, "human_torch.fireball")
                .pick("human_torch.fire_blast", 5).key(2, "human_torch.fire_blast").build());
        check(data.has(HeroAbility.JIM_FIREBALL) && data.slot(HeroAbility.JIM_FIREBALL) == 5, "the fireballs on N");
        check(data.has(HeroAbility.JIM_BEAM) && data.slot(HeroAbility.JIM_BEAM) == 2, "the blast on G");
        check(!data.has(HeroAbility.JIM_FLAME_BODY) && !data.has(HeroAbility.JIM_FIRE_IMMUNITY) && !data.has(HeroAbility.JIM_NOVA),
                "and nothing he did not pick");
        PowerData flame = CustomKitSupport.data(def().pick("human_torch.flame_on", 5).build());
        check(flame.has(HeroAbility.JIM_FLAME_BODY) && flame.has(HeroAbility.JIM_FIRE_IMMUNITY) && !flame.has(HeroAbility.JIM_BEAM),
                "Flame On is the burning body, which no fire hurts");
        helper.succeed();
    }

    /** The flight style of Iceman is his ice slide: ice grows under the custom hero who flies in it. */
    @EnhancedTest(template = ARENA, batch = BATCH + "rules", timeoutTicks = 60)
    public static void icemansWayOfFlyingLaysHisSlide(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        CustomHero hero = def().pick("flight", 5).with(h -> h.withAnim(new CustomHero.Anim("iceman", CustomHero.AUTO, CustomHero.AUTO, CustomHero.AUTO))).build();
        ServerPlayer p = CustomKitSupport.hero(f, 6.5, 6.5, hero);
        check(IcemanAbilities.slides(Powers.get(p)), "he slides");
        p.getAbilities().flying = true;
        CustomKitSupport.tickN(p, 2);
        check(!IcemanAbilities.slidePieces(p, 6.0).isEmpty(), "ice under his feet");
        helper.succeed();
    }

    private EveryAbilityTests() {
    }
}
