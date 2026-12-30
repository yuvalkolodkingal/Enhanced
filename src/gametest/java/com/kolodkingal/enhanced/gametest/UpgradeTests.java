package com.kolodkingal.enhanced.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.AbilityHandler;
import com.kolodkingal.enhanced.ability.HeroLifecycle;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.UltimateWanda;
import com.kolodkingal.enhanced.config.UpgradeConfig;
import com.kolodkingal.enhanced.platform.Platform;
import com.kolodkingal.enhanced.platform.test.EnhancedTest;
import com.kolodkingal.enhanced.power.EarnedLooks;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.kolodkingal.enhanced.spellbook.Spellbook;
import com.kolodkingal.enhanced.spellbook.Spellbooks;
import com.kolodkingal.enhanced.spellbook.WitchLevels;
import com.kolodkingal.enhanced.upgrade.HeroProgress;
import com.kolodkingal.enhanced.upgrade.HeroUpgrades;
import com.kolodkingal.enhanced.upgrade.Mission;
import com.kolodkingal.enhanced.upgrade.Missions;
import com.kolodkingal.enhanced.upgrade.UpgradeNode;
import com.kolodkingal.enhanced.upgrade.UpgradeTree;
import com.kolodkingal.enhanced.upgrade.Upgrades;
import com.kolodkingal.enhanced.upgrade.WitchUpgrades;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.kolodkingal.enhanced.gametest.TestKit.ARENA;
import static com.kolodkingal.enhanced.gametest.TestKit.FLOOR;
import static com.kolodkingal.enhanced.gametest.TestKit.check;

/**
 * The hero upgrades (3.39): every hero's abilities, missions and looks are whole; a new hero has one ability and one look, buys
 * the others with levels in the order the menu shows, and the missions count what they ask for. Server-safe.
 */
public final class UpgradeTests {
    private static final String BATCH = "upgrades";

    private static ServerPlayer hero(TestKit.Fixture f, Power hero) {
        ServerPlayer bob = f.player(5.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(bob));
        Powers.awaken(bob, hero);
        return bob;
    }

    private static HeroProgress progress(ServerPlayer player) {
        HeroProgress progress = Upgrades.active(player);
        check(progress != null, "the upgrades count for " + Powers.power(player));
        return progress;
    }

    private static Upgrades.Need need(ServerPlayer player, String id) {
        return Upgrades.need(player, progress(player), UpgradeTree.byId(Powers.power(player), id));
    }

    /** The missions are looked at once a second. */
    private static void look(ServerPlayer player) {
        player.tickCount = 20;
        Upgrades.tick(player);
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    /** Hands in the items of every mission he has them for. Returns how many missions that was. */
    private static int handIn(ServerPlayer player) {
        return (int) Upgrades.missions(player).stream().filter(m -> Upgrades.handIn(player, m.id())).count();
    }

    private static void defeat(GameTestHelper helper, ServerPlayer player, EntityType<? extends net.minecraft.world.entity.Mob> kind, int count) {
        for (int i = 0; i < count; i++) {
            Upgrades.onDeath(TestKit.spawn(helper, kind, new Vec3(7.5, FLOOR, 5.5)), player);
        }
    }

    /** Buys everything that can be bought until nothing more can. */
    private static void buyAll(ServerPlayer player) {
        boolean more = true;
        while (more) {
            more = false;
            for (UpgradeNode node : UpgradeTree.of(Powers.power(player))) {
                player.setExperienceLevels(100);
                more |= Upgrades.buy(player, node.id());
            }
        }
    }

    private static JsonObject lang(String name) {
        Path file = Platform.get().modResource("assets/" + Enhanced.MODID + "/lang/" + name + ".json").orElseThrow();
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** (3.43, Yuval) Too hard for a mission. */
    private static final Set<String> GREAT_BOSSES = Set.of("enhanced:doctor_doom_boss", "enhanced:thanos", "enhanced:apocalypse", "enhanced:ultron",
            "enhanced:hela", "minecraft:wither", "minecraft:warden");

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void everyHeroCanBeUpgradedToTheEnd(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        List<JsonObject> langs = List.of(lang("en_us"), lang("he_il"));
        for (Power hero : Power.values()) {
            if (!UpgradeTree.has(hero)) {
                continue;
            }
            List<UpgradeNode> nodes = UpgradeTree.of(hero);
            Set<String> ids = new HashSet<>();
            Set<Mission> asked = new HashSet<>();
            for (UpgradeNode node : nodes) {
                String name = hero + "/" + node.id();
                if (!ids.add(node.id())) {
                    wrong.add(name + " is there twice");
                }
                asked.addAll(node.missions());
                for (JsonObject lang : langs) {
                    if (!lang.has(node.nameKey()) || !lang.has(node.descKey())) {
                        wrong.add(name + " has no words");
                    }
                }
                ResourceLocation icon = node.icon();
                if (Platform.get().modResource("assets/" + icon.getNamespace() + "/" + icon.getPath()).isEmpty()) {
                    wrong.add(name + " has no symbol");
                }
                if (node.parent() != null && UpgradeTree.byId(hero, node.parent()) == null) {
                    wrong.add(name + " stands on nothing");
                }
            }
            if (nodes.size() < 3 || nodes.stream().filter(UpgradeNode::last).count() != 1 || nodes.get(0).levels() != 0
                    || nodes.get(0).parent() != null || !nodes.get(0).missions().isEmpty()) {
                wrong.add(hero + " has no way from a first ability to a last one");
            }
            if (!asked.equals(new HashSet<>(Missions.of(hero))) || Missions.of(hero).size() < 2) {
                wrong.add(hero + " has missions that open nothing");
            }
            for (Mission mission : Missions.of(hero)) {
                if (GREAT_BOSSES.contains(mission.target())) {
                    wrong.add(hero + " is asked for a great boss: " + mission);
                }
                boolean real = switch (mission.kind()) {
                    case GET, HAVE -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(mission.target()));
                    case BREW -> BuiltInRegistries.POTION.containsKey(ResourceLocation.parse(mission.target()));
                    case DEFEAT -> mission.target().equals(Mission.ANY_MONSTER)
                            || BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(mission.target()));
                    case ABILITIES -> mission.target().equals(hero.getSerializedName()) && mission.count() == nodes.size() - 1;
                };
                if (!real || !BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(mission.icon()))) {
                    wrong.add(hero + " is asked for what is not there: " + mission);
                }
            }
            List<Variant> looks = UpgradeTree.looks(hero);
            for (int i = 0; i < looks.size(); i++) {
                if (looks.get(i).power() != hero || looks.stream().distinct().count() != looks.size()
                        || UpgradeTree.upgradesFor(hero, i) > nodes.size() - 1 || i > 0 && UpgradeTree.upgradesFor(hero, i) < 1) {
                    wrong.add(hero + "'s look " + looks.get(i).id() + " can't be reached");
                }
            }
        }
        check(wrong.isEmpty(), wrong.toString());
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aNewHeroHasOneAbilityAndBuysTheOthers(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = hero(f, Power.SCARLET_WITCH);
        check(progress(bob).nodes().equals(Set.of("chaos_beam")) && Powers.variant(bob).id().equals("civil_war"), "one ability and one look");
        PowerTicker.applyPassives(bob, Powers.get(bob));
        check(!bob.mayFly(), "she can't fly yet");
        check(Upgrades.locked(bob, 1, false) == null && Upgrades.locked(bob, 3, false) != null, "only the first key is hers");
        check(Upgrades.refuse(bob, 2, false), "and the others are refused");
        check(!EarnedLooks.has(bob, Variants.get(Power.SCARLET_WITCH, "suit")), "nor may she change into her other looks");

        UpgradeNode flight = UpgradeTree.byId(Power.SCARLET_WITCH, "flight");
        bob.setExperienceLevels(flight.levels() - 1);
        check(!Upgrades.buy(bob, "flight") && need(bob, "flight") == Upgrades.Need.LEVELS, "a level short");
        bob.setExperienceLevels(flight.levels() + 2);
        check(Upgrades.buy(bob, "flight") && bob.experienceLevel == 2, "it takes the levels");
        PowerTicker.applyPassives(bob, Powers.get(bob));
        check(bob.mayFly() && Upgrades.locked(bob, 2, false) == null, "and she flies");
        check(!Upgrades.buy(bob, "flight") && !Upgrades.buy(bob, "no_such_thing"), "once");
        helper.succeed();
    }

    /** Yuval's order of her looks, and (3.42) the three missions before her strongest form. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theScarletWitchClimbsToHerUltimateForm(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = hero(f, Power.SCARLET_WITCH);
        check(UpgradeTree.looks(Power.SCARLET_WITCH).stream().map(Variant::id).limit(5).toList()
                .equals(List.of("civil_war", "classic", "house_of_m", "suit", "modern")), "the looks in order");
        buyAll(bob);
        check(!progress(bob).nodes().contains(UpgradeTree.WANDA_ULTIMATE) && !UltimateWanda.allowed(bob), "not before her missions");
        List<Mission> last = Missions.of(Power.SCARLET_WITCH).stream().filter(Mission::last).toList();
        check(last.size() == 3 && last.get(2).kind() == Mission.Kind.ABILITIES && !last.get(2).done(bob, progress(bob)), "three before the last one");
        defeat(helper, bob, EntityType.WITCH, 10);
        buyAll(bob);
        check(last.get(2).done(bob, progress(bob)), "every other ability is hers: " + progress(bob).nodes());
        bob.getInventory().add(item("enhanced:darkhold"));
        look(bob);
        check(need(bob, UpgradeTree.WANDA_ULTIMATE) == Upgrades.Need.MISSION && bob.getInventory().contains(item("enhanced:darkhold")),
                "to have it is not enough");
        check(handIn(bob) == 1 && !bob.getInventory().contains(item("enhanced:darkhold")), "the Darkhold is taken");
        buyAll(bob);
        check(need(bob, UpgradeTree.WANDA_ULTIMATE) == Upgrades.Need.MISSION, "the Eye is still missing");
        bob.getInventory().add(item("enhanced:eye_of_agamotto"));
        check(handIn(bob) == 1 && !bob.getInventory().contains(item("enhanced:eye_of_agamotto")), "and so is the Eye");
        buyAll(bob);
        check(need(bob, UpgradeTree.WANDA_ULTIMATE) == Upgrades.Need.OWNED && UltimateWanda.allowed(bob), "it is hers");
        List<Variant> looks = UpgradeTree.looks(Power.SCARLET_WITCH);
        check(looks.stream().allMatch(l -> Upgrades.lookOpen(bob, l)), "with every look");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void visionNeedsTheSourceCodeAndThorTheSpear(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer vision = hero(f, Power.VISION);
        vision.getInventory().add(new ItemStack(Items.REDSTONE_BLOCK, 16));
        handIn(vision);
        buyAll(vision);
        check(need(vision, UpgradeTree.VISION_SOURCE) == Upgrades.Need.MISSION, "Vision looks for his Source Code");
        vision.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("enhanced:source_code"))));
        handIn(vision);
        buyAll(vision);
        check(Powers.variant(vision).id().equals("source_code"), "and is restored from it");

        ServerPlayer thor = hero(f, Power.THOR);
        thor.getInventory().add(new ItemStack(Items.LIGHTNING_ROD, 8));
        handIn(thor);
        buyAll(thor);
        check(need(thor, UpgradeTree.THOR_ALLFATHER) == Upgrades.Need.MISSION, "Thor needs Gungnir");
        thor.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("enhanced:gungnir"))));
        handIn(thor);
        buyAll(thor);
        check(need(thor, UpgradeTree.THOR_ALLFATHER) == Upgrades.Need.OWNED, "the All-Father");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void missionsCountWhatTheyAskFor(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer spider = hero(f, Power.SPIDER_MAN);
        Mission webs = Missions.of(Power.SPIDER_MAN).get(0);
        spider.getInventory().add(new ItemStack(Items.COBWEB, 49));
        look(spider);
        check(!Upgrades.handIn(spider, webs.id()) && !progress(spider).missions().contains(webs.id()) && webs.progress(spider, progress(spider)) == 49, "49 cobwebs");
        spider.getInventory().add(new ItemStack(Items.COBWEB));
        look(spider);
        check(!progress(spider).missions().contains(webs.id()), "50, but they wait for his click");
        spider.getInventory().add(new ItemStack(Items.COBWEB, 5));
        check(Upgrades.handIn(spider, webs.id()) && progress(spider).missions().contains(webs.id())
                && spider.getInventory().countItem(Items.COBWEB) == 5, "50 are taken, and no more");
        check(!Upgrades.handIn(spider, webs.id()) && spider.getInventory().countItem(Items.COBWEB) == 5, "once");

        ServerPlayer beast = hero(f, Power.BEAST);
        beast.getInventory().add(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        check(handIn(beast) == 0, "not any potion");
        beast.getInventory().add(PotionContents.createItemStack(Items.POTION, Potions.STRONG_LEAPING));
        check(handIn(beast) == 1 && beast.getInventory().countItem(Items.POTION) == 1, "Beast's potion, strong too; the other stays");

        ServerPlayer rogue = hero(f, Power.ROGUE);
        Husk husk = TestKit.spawn(helper, EntityType.HUSK, new Vec3(7.5, FLOOR, 5.5));
        husk.hurt(rogue.damageSources().playerAttack(rogue), 1000.0F);
        check(progress(rogue).kills().values().stream().mapToInt(i -> i).sum() == 1, "a monster she defeated: " + progress(rogue).kills());
        check(Upgrades.roguePowers(rogue) == 1, "she holds one power at first");
        buyAll(rogue);
        check(Upgrades.roguePowers(rogue) == 4, "then four");
        helper.succeed();
    }

    /** (3.42, Yuval) Doctor Strange keeps his two books; Love's crystals are taken; Gambit defeats thieves. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void theBooksStayAndTheCrystalsGo(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer strange = hero(f, Power.DOCTOR_STRANGE);
        for (String book : List.of("enhanced:darkhold", "enhanced:book_of_the_vishanti")) {
            strange.getInventory().add(item(book));
        }
        look(strange);
        check(Missions.of(Power.DOCTOR_STRANGE).stream().allMatch(m -> m.done(strange, progress(strange))) && handIn(strange) == 0,
                "both are done by having them");
        check(strange.getInventory().contains(item("enhanced:darkhold")) && strange.getInventory().contains(item("enhanced:book_of_the_vishanti")),
                "and he keeps them");

        ServerPlayer love = hero(f, Power.LOVE);
        love.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 64));
        check(handIn(love) == 1 && love.getInventory().countItem(Items.AMETHYST_SHARD) == 0, "Love's crystals are gone");
        check(Powers.variant(love).id().equals("film") && !Upgrades.lookOpen(love, Variants.get(Power.LOVE, "love")), "(3.43) she starts as in the film");
        ModAttachments.UPGRADES.set(love, ModAttachments.UPGRADES.get(love).with(Power.LOVE, HeroProgress.NEW.withNode("axe").withLook("love")));
        check(Upgrades.lookOpen(love, Variants.get(Power.LOVE, "film")), "and one from before 3.43 may wear it too");

        ServerPlayer gambit = hero(f, Power.GAMBIT);
        Mission thieves = Missions.of(Power.GAMBIT).get(0);
        defeat(helper, gambit, ModEntities.THIEVES_GUILD_GUARD.get(), 9);
        check(!thieves.done(gambit, progress(gambit)), "nine thieves");
        defeat(helper, gambit, ModEntities.THIEVES_GUILD_GUARD.get(), 1);
        check(thieves.done(gambit, progress(gambit)), "ten");
        helper.succeed();
    }

    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aHeroFromBeforeKeepsEverything(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.EASY);
        ServerPlayer bob = f.player(5.5, FLOOR, 5.5, Power.MAGNETO);
        f.onClose(() -> HeroLifecycle.onLogout(bob));
        check(Upgrades.active(bob) == null && Upgrades.locked(bob, 5, false) == null, "a Magneto from before 3.39 has all of it");
        Powers.awaken(bob, Power.THANOS);
        check(Upgrades.locked(bob, 2, false) != null, "his new hero starts from the beginning");
        bob.setExperienceLevels(100);
        Upgrades.buy(bob, "titan_slam");
        Powers.awaken(bob, Power.MAGNETO);
        check(Upgrades.active(bob) == null, "Magneto is still whole when he comes back");
        Upgrades.restart(bob);
        check(progress(bob).nodes().equals(Set.of("metal")), "unless he starts him from the beginning himself");
        Powers.awaken(bob, Power.THANOS);
        check(progress(bob).nodes().contains("titan_slam"), "and Thanos goes on from where he was");
        Upgrades.unlockAll(bob);
        check(Upgrades.active(bob) == null, "an operator's gift opens everything");

        HeroUpgrades saved = ModAttachments.UPGRADES.get(bob);
        HeroUpgrades read = HeroUpgrades.CODEC.parse(JsonOps.INSTANCE, HeroUpgrades.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow();
        check(read.of(Power.MAGNETO).equals(saved.of(Power.MAGNETO)) && read.of(Power.THANOS).full(), "it is saved as it is");
        helper.succeed();
    }

    /** Buys the first abilities of the hero he is, becomes Loki and comes back: whether they are still his. */
    private static boolean comesBackWith(ServerPlayer bob, Power hero, String node) {
        Powers.awaken(bob, Power.LOKI);
        Powers.awaken(bob, hero);
        return progress(bob).nodes().contains(node);
    }

    /** Yuval's three settings: progress lost on every change of hero, kept of a finished hero only, or always kept. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void whatStaysWhenHeChangesHeroes(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        check(UpgradeConfig.KEEP_PROGRESS.getDefault() == UpgradeConfig.KeepProgress.NORMAL, "normal by default");
        ServerPlayer bob = hero(f, Power.THANOS);
        bob.setExperienceLevels(100);
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.NORMAL);
        check(Upgrades.buy(bob, "titan_slam"), "bought");
        Powers.setPower(bob, Power.NONE);
        Powers.awaken(bob, Power.THANOS);
        check(progress(bob).nodes().contains("titan_slam"), "the same hero again is no change");
        check(!comesBackWith(bob, Power.THANOS, "titan_slam"), "normal: gone");

        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.EASIER);
        bob.setExperienceLevels(100);
        check(Upgrades.buy(bob, "titan_slam") && !comesBackWith(bob, Power.THANOS, "titan_slam"), "easier: gone in the middle");
        HeroProgress whole = progress(bob);
        for (UpgradeNode node : UpgradeTree.of(Power.THANOS)) {
            whole = whole.withNode(node.id());
        }
        ModAttachments.UPGRADES.set(bob, ModAttachments.UPGRADES.get(bob).with(Power.THANOS, whole));
        check(comesBackWith(bob, Power.THANOS, "titan_slam"), "easier: a finished hero stays");
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.NORMAL);
        check(!comesBackWith(bob, Power.THANOS, "titan_slam"), "normal: a finished one goes too");

        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.EASY);
        bob.setExperienceLevels(100);
        check(Upgrades.buy(bob, "titan_slam") && comesBackWith(bob, Power.THANOS, "titan_slam"), "easy: always his");
        helper.succeed();
    }

    /** The same for the witches' levels. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void whatStaysOfAWitchsMagic(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = f.player(5.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(bob));
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.NORMAL);
        Spellbooks.become(bob, Spellbook.ETHEREAL);
        bob.setExperienceLevels(100);
        check(Upgrades.buy(bob, "ethereal_2") && WitchLevels.level(bob) == 2, "her level rises, and nothing is lost by it");
        Spellbooks.become(bob, Spellbook.GREEN);
        Spellbooks.become(bob, Spellbook.ETHEREAL);
        check(WitchLevels.level(bob) == 1, "normal: another book, and it is gone");
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.EASIER);
        WitchLevels.setLevel(bob, Spellbook.ETHEREAL.id, 5);
        Powers.awaken(bob, Power.LOKI);
        Powers.setPower(bob, Power.NONE);
        Spellbooks.become(bob, Spellbook.ETHEREAL);
        check(WitchLevels.level(bob) == 5, "easier: all five levels stay");
        f.config(UpgradeConfig.KEEP_PROGRESS, UpgradeConfig.KeepProgress.EASY);
        WitchLevels.setLevel(bob, Spellbook.ETHEREAL.id, 3);
        Powers.awaken(bob, Power.LOKI);
        Powers.setPower(bob, Power.NONE);
        Spellbooks.become(bob, Spellbook.ETHEREAL);
        check(WitchLevels.level(bob) == 3, "easy: whatever she had");
        helper.succeed();
    }

    /** The key itself: nothing happens while the ability is locked, and turning the upgrades off opens everything. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aLockedKeyDoesNothing(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = hero(f, Power.LOKI);
        AbilityHandler.onKey(bob, 5, true, false);
        AbilityHandler.onKey(bob, 5, false, false);
        for (int key = 2; key <= 5; key++) {
            check(Powers.get(bob).cooldownUntil(key) <= bob.level().getGameTime(), "key " + key + " was not used");
        }
        f.config(UpgradeConfig.ENABLED, false);
        check(Upgrades.locked(bob, 5, false) == null && Upgrades.active(bob) == null, "off: he has everything");
        helper.succeed();
    }

    /** Yuval: Shang-Chi starts without the Ten Rings, and his first upgrade brings them. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void shangChiEarnsTheRings(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = hero(f, Power.SHANG_CHI);
        check(!ShangChiAbilities.wears(Powers.get(bob)), "his arms are bare");
        for (int key = 1; key <= 5; key++) {
            check(Upgrades.locked(bob, key, false) != null, "key " + key + " waits for the Rings");
        }
        bob.setExperienceLevels(100);
        check(!Upgrades.buy(bob, "ring_steps"), "nothing before the Rings");
        check(Upgrades.buy(bob, UpgradeTree.TEN_RINGS) && ShangChiAbilities.wears(Powers.get(bob)), "the first upgrade brings them");
        check(Upgrades.locked(bob, 1, false) == null && Upgrades.buy(bob, "ring_steps"), "and opens the rest");
        Upgrades.restart(bob);
        check(!ShangChiAbilities.wears(Powers.get(bob)), "from the beginning: without them again");
        f.config(UpgradeConfig.ENABLED, false);
        look(bob);
        check(ShangChiAbilities.wears(Powers.get(bob)), "with the upgrades off he has them");
        helper.succeed();
    }

    private static Upgrades.Need need(ServerPlayer witch) {
        return Upgrades.need(witch, Upgrades.progress(witch), Upgrades.node(witch, "ethereal_5"));
    }

    /** The witches of the spellbooks buy the levels of their magic in the same menu. */
    @EnhancedTest(template = ARENA, batch = BATCH)
    public static void aWitchBuysTheLevelsOfHerMagic(GameTestHelper helper) {
        TestKit.Fixture f = TestKit.fixture(helper);
        ServerPlayer bob = f.player(5.5, FLOOR, 5.5);
        f.onClose(() -> HeroLifecycle.onLogout(bob));
        check(!Upgrades.has(bob), "no hero, no menu");
        Spellbooks.become(bob, Spellbook.ETHEREAL);
        check(Upgrades.has(bob) && Upgrades.nodes(bob).size() == 5 && WitchLevels.level(bob) == 1, "a new witch, five levels");
        bob.setExperienceLevels(100);
        check(!Upgrades.buy(bob, "ethereal_3"), "one after the other");
        check(Upgrades.buy(bob, "ethereal_2") && WitchLevels.level(bob) == 2 && bob.experienceLevel == 95, "the second level");
        check(Upgrades.buy(bob, "ethereal_3") && !Upgrades.buy(bob, "ethereal_4"), "a mission before the fourth");
        bob.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 32));
        check(handIn(bob) == 1 && Upgrades.buy(bob, "ethereal_4") && !Upgrades.buy(bob, "ethereal_5"), "and one before the last");
        for (int i = 0; i < 10; i++) {
            Upgrades.onDeath(TestKit.spawn(helper, EntityType.WITCH, new Vec3(7.5, FLOOR, 5.5)), bob);
        }
        check(need(bob) == Upgrades.Need.NOTHING, "the last level waits for " + need(bob) + ", " + Upgrades.progress(bob) + ", " + bob.experienceLevel);
        check(Upgrades.buy(bob, "ethereal_5") && WitchLevels.level(bob) == 5, "all of her magic");
        for (int source = 1; source <= 4; source++) {
            for (UpgradeNode node : WitchUpgrades.all(source)) {
                check(Platform.get().modResource("assets/" + node.icon().getNamespace() + "/" + node.icon().getPath()).isPresent(), node.id());
                check(lang("he_il").has(node.nameKey()) && lang("en_us").has(node.nameKey()), node.nameKey());
            }
        }
        helper.succeed();
    }
}
