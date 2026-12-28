package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.ability.CosmicSpider;
import com.kolodkingal.enhanced.ability.Demiurge;
import com.kolodkingal.enhanced.ability.ThorAllFather;
import com.kolodkingal.enhanced.ability.UltimateWanda;
import com.kolodkingal.enhanced.boss.BossKind;
import com.kolodkingal.enhanced.captain.RedSkull;
import com.kolodkingal.enhanced.config.UpgradeConfig;
import com.kolodkingal.enhanced.config.UpgradeConfig.KeepProgress;
import com.kolodkingal.enhanced.power.EarnedLooks;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModSounds;
import com.kolodkingal.enhanced.spellbook.SpellLevels;
import com.kolodkingal.enhanced.ultimate.Ultimate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The hero upgrades (3.39, Yuval): a player who becomes a hero starts with one basic ability and one look. The other abilities
 * cost experience levels, more for the stronger ones, in the upgrade menu ({@code client.screen.UpgradeScreen}); the looks come
 * one after the other as he upgrades; and the strongest abilities ask for a {@link Mission} too.
 *
 * <p>The progress is kept for each hero on its own ({@link HeroUpgrades}), so one who comes back to a hero goes on from where
 * he was. A hero a player already was before 3.39 has no entry, and everything open. A custom hero has no upgrades, but the witches of
 * the spellbooks buy the levels of their magic there too ({@link WitchUpgrades}).
 */
public final class Upgrades {
    /** How often the inventory is looked through for what the missions ask. */
    private static final int LOOK_TICKS = 20;
    /** The missions a player has been told he has everything for, so that he is told once. */
    private static final Map<ServerPlayer, Set<String>> TOLD = new WeakHashMap<>();

    private Upgrades() {
    }

    // ---- what is open (both sides) ----

    private static boolean enabled() {
        // (the developers' tours of the powers show heroes with everything, but the tour of the upgrades itself)
        if (Boolean.getBoolean("enhanced.mindtour") && !"upgrades".equals(System.getProperty("enhanced.mindtour.mode"))) {
            return false;
        }
        return !EnhancedConfig.SPEC.isLoaded() || UpgradeConfig.ENABLED.get();
    }

    /** The player's progress with the hero he is now while it counts, or null when everything is open to him. */
    @Nullable
    public static HeroProgress active(Player player) {
        return active(player, Powers.power(player));
    }

    @Nullable
    private static HeroProgress active(Player player, Power hero) {
        if (!UpgradeTree.has(hero) || !enabled()) {
            return null;
        }
        HeroProgress progress = ModAttachments.UPGRADES.get(player).of(hero);
        return progress == null || progress.full() ? null : progress;
    }

    // ---- the menu's path (both sides): a hero's, or a witch's ----

    /** Whether the player has an upgrade menu: a built-in hero, or a witch of a spellbook. */
    public static boolean has(Player player) {
        return UpgradeTree.has(Powers.power(player)) || enabled() && WitchUpgrades.source(player) != 0;
    }

    public static List<UpgradeNode> nodes(Player player) {
        Power hero = Powers.power(player);
        return hero == Power.CUSTOM ? WitchUpgrades.nodes(player) : UpgradeTree.of(hero);
    }

    public static List<Mission> missions(Player player) {
        Power hero = Powers.power(player);
        return hero == Power.CUSTOM ? WitchUpgrades.missions(WitchUpgrades.source(player)) : Missions.of(hero);
    }

    /** {@link #active}, or a witch's progress. */
    @Nullable
    public static HeroProgress progress(Player player) {
        if (Powers.power(player) == Power.CUSTOM) {
            return enabled() && WitchUpgrades.source(player) != 0 ? WitchUpgrades.progress(player) : null;
        }
        return active(player);
    }

    @Nullable
    public static UpgradeNode node(Player player, String id) {
        return nodes(player).stream().filter(n -> n.id().equals(id)).findFirst().orElse(null);
    }

    /** An ability as the menu shows it: Captain America's key as Red Skull, whose first three do something else. */
    public static UpgradeNode shown(Player player, UpgradeNode node) {
        String own = node.hero() != Power.CAPTAIN_AMERICA || !RedSkull.is(Powers.get(player)) ? null
                : node.key() == 1 ? node.sneak() ? "luger" : "blast"
                : node.sneak() ? null : node.key() == 2 ? "dust" : node.key() == 3 ? "jump" : null;
        return own == null ? node : new UpgradeNode(node.hero(), "skull_" + own, node.key(), node.sneak(), node.levels(),
                "upgrade.enhanced.red_skull." + own, "upgrade.enhanced.red_skull." + own + ".desc", node.parent(), node.missions(), node.last());
    }

    /** Whether the hero has this ability of his ({@link UpgradeNode#id}) open. */
    public static boolean open(Player player, String node) {
        HeroProgress progress = active(player);
        return progress == null || progress.nodes().contains(node);
    }

    /** The ability a key press would use that the player has still to buy, or null when the key is his. */
    @Nullable
    public static UpgradeNode locked(Player player, int key, boolean sneak) {
        HeroProgress progress = active(player);
        if (progress == null) {
            return null;
        }
        PowerData data = Powers.get(player);
        // (another hero's powers on his keys, and the ultimate forms an operator gives, are not his to upgrade)
        if (data.borrowed() != Power.NONE || UltimateWanda.is(data) || CosmicSpider.isCosmic(data) || Demiurge.is(data)
                || sneak && ultimateKey(data.power(), key) && Ultimate.allowed(player)) {
            return null;
        }
        UpgradeNode node = UpgradeTree.at(data.power(), key, sneak);
        return node == null || progress.nodes().contains(node.id()) ? null : shown(player, node);
    }

    /** Whether nothing but his own rules keeps this hero from flying: his flight is bought. */
    public static boolean flies(Player player) {
        int key = Powers.power(player).flightAbility();
        return key < 1 || locked(player, key, false) == null;
    }

    /** The Sneak halves that call an ultimate form (or give of it). */
    private static boolean ultimateKey(Power hero, int key) {
        return switch (hero) {
            case SCARLET_WITCH -> key == 2;
            case SPIDER_MAN -> key == 5;
            case BILLY -> key == 5 || key == 2;
            default -> false;
        };
    }

    /** Whether the player has bought the Scarlet Witch's Ultimate Form (it needs no operator then). */
    public static boolean ultimateWanda(Object holder) {
        HeroProgress progress = ModAttachments.UPGRADES.get(holder).of(Power.SCARLET_WITCH);
        return progress != null && !progress.full() && progress.nodes().contains(UpgradeTree.WANDA_ULTIMATE);
    }

    /** Whether the player may wear the look: always, for one that is not unlocked by upgrades. */
    public static boolean lookOpen(Player player, Variant look) {
        HeroProgress progress = active(player, look.power());
        return progress == null || progress.looks().contains(look.id())
                || UpgradeTree.looks(look.power()).stream().noneMatch(l -> l.id().equals(look.id()));
    }

    /** How many powers Rogue can hold at once. */
    public static int roguePowers(Player player) {
        return open(player, UpgradeTree.ROGUE_ALL) ? Integer.MAX_VALUE : open(player, UpgradeTree.ROGUE_FOUR) ? 4
                : open(player, UpgradeTree.ROGUE_TWO) ? 2 : 1;
    }

    /** The experience levels an ability costs this player (nothing in Creative). */
    public static int price(Player player, UpgradeNode node) {
        double scale = EnhancedConfig.SPEC.isLoaded() ? UpgradeConfig.COST_SCALE.get() : 1.0;
        return player.getAbilities().instabuild ? 0 : Mth.ceil(node.levels() * scale);
    }

    /** What stands between a player and an ability. */
    public enum Need {
        NOTHING, OWNED, PARENT, OTHERS, MISSION, LEVELS
    }

    public static Need need(Player player, HeroProgress progress, UpgradeNode node) {
        if (progress.nodes().contains(node.id())) {
            return Need.OWNED;
        }
        if (node.parent() != null && !progress.nodes().contains(node.parent())) {
            return Need.PARENT;
        }
        if (node.last()) {
            for (UpgradeNode other : nodes(player)) {
                // (not what comes only after it)
                if (!other.id().equals(node.id()) && !node.id().equals(other.parent()) && !progress.nodes().contains(other.id())) {
                    return Need.OTHERS;
                }
            }
        }
        if (!node.missions().stream().allMatch(m -> m.done(player, progress))) {
            return Need.MISSION;
        }
        return player.experienceLevel < price(player, node) ? Need.LEVELS : Need.NOTHING;
    }

    /** How many abilities were bought: the one he started with is not counted. */
    public static int bought(HeroProgress progress) {
        return Math.max(0, progress.nodes().size() - 1);
    }

    // ---- becoming a hero (server) ----

    private static void put(ServerPlayer player, Power hero, HeroProgress progress) {
        ModAttachments.UPGRADES.set(player, ModAttachments.UPGRADES.get(player).with(hero, progress));
    }

    /** Keeps the progress of who he is now: a hero's, or a witch's missions. */
    private static void keep(ServerPlayer player, HeroProgress progress) {
        int witch = WitchUpgrades.source(player);
        if (witch != 0) {
            ModAttachments.UPGRADES.set(player, ModAttachments.UPGRADES.get(player).with(WitchUpgrades.key(witch), progress));
        } else {
            put(player, Powers.power(player), progress);
        }
    }

    /** He is about to be this hero no more: one he was before the upgrades stays open to him if he comes back. */
    public static void leaving(ServerPlayer player, Power hero) {
        if (UpgradeTree.has(hero) && ModAttachments.UPGRADES.get(player).of(hero) == null) {
            put(player, hero, HeroProgress.FULL);
        }
    }

    /** The setting of the server: what stays of a hero's upgrades when the player becomes another. */
    public static KeepProgress keepProgress() {
        return EnhancedConfig.SPEC.isLoaded() ? UpgradeConfig.KEEP_PROGRESS.get() : KeepProgress.EASY;
    }

    /** That setting in a line of words, for the menu and for who has just become a hero. */
    public static MutableComponent keepLine() {
        return Component.translatable("message.enhanced.upgrade.keep." + keepProgress().name().toLowerCase(Locale.ROOT));
    }

    /**
     * (3.41) He has become another hero: what he had bought with those before goes, unless the server's setting keeps it. What
     * was open without upgrades (a hero from before them, an operator's gift) stays. Losing a power and getting the same one
     * back is no change of hero.
     *
     * @param now the entry of {@link HeroUpgrades} he goes on with, or "" (a hero of his own)
     */
    private static void forgetOthers(ServerPlayer player, String now) {
        if (!enabled() || keepProgress() == KeepProgress.EASY) {
            return;
        }
        HeroUpgrades all = ModAttachments.UPGRADES.get(player);
        HeroUpgrades kept = all;
        for (Map.Entry<String, HeroProgress> entry : all.heroes().entrySet()) {
            Power hero = Power.byName(entry.getKey());
            if (hero == null || entry.getKey().equals(now) || entry.getValue().full()
                    || keepProgress() == KeepProgress.EASIER && complete(hero, entry.getValue())) {
                continue; // (a witch's entry has no hero: WitchUpgrades looks after it)
            }
            kept = kept.without(entry.getKey());
            if (hero == Power.THOR) {
                ThorAllFather.lose(player);
            }
        }
        kept = WitchUpgrades.forgetOthers(player, kept, now);
        if (kept != all) {
            ModAttachments.UPGRADES.set(player, kept);
        }
    }

    /** Whether every ability of the hero is bought. */
    private static boolean complete(Power hero, HeroProgress progress) {
        return UpgradeTree.of(hero).stream().allMatch(n -> progress.nodes().contains(n.id()));
    }

    /** He has just become a hero of his own making, or a witch (or a witch's level has changed). */
    public static void beginCustom(ServerPlayer player) {
        int witch = WitchUpgrades.source(player);
        forgetOthers(player, witch == 0 ? "" : WitchUpgrades.key(witch));
    }

    /** He has just become this hero: a new one begins with his first ability and look, a known one goes on. */
    public static void begin(ServerPlayer player, Power hero) {
        if (!UpgradeTree.has(hero)) {
            return;
        }
        forgetOthers(player, hero.getSerializedName());
        HeroProgress progress = ModAttachments.UPGRADES.get(player).of(hero);
        if (progress == null) {
            if (!enabled()) {
                return;
            }
            put(player, hero, fresh(hero));
        }
        if (active(player, hero) != null) {
            switches(player);
            player.sendSystemMessage(Component.translatable("message.enhanced.upgrade.begin", shown(player, UpgradeTree.first(hero)).name(),
                    Component.keybind("key.enhanced.upgrades")).withStyle(ChatFormatting.YELLOW));
            player.sendSystemMessage(keepLine().withStyle(ChatFormatting.GRAY));
        }
    }

    private static HeroProgress fresh(Power hero) {
        HeroProgress progress = HeroProgress.NEW.withNode(UpgradeTree.first(hero).id());
        List<Variant> looks = UpgradeTree.looks(hero);
        return looks.isEmpty() ? progress : progress.withLook(looks.get(0).id());
    }

    /** The look he starts in: the furthest one he has unlocked. */
    public static Variant look(ServerPlayer player, Power hero) {
        HeroProgress progress = active(player, hero);
        Variant best = Variants.get(hero, "");
        if (progress != null) {
            for (Variant look : UpgradeTree.looks(hero)) {
                if (progress.looks().contains(look.id())) {
                    best = look;
                }
            }
        }
        return best;
    }

    /** A look that comes with the way he became the hero (or from an operator) is unlocked. */
    public static void grantLook(ServerPlayer player, Variant look) {
        HeroProgress progress = active(player, look.power());
        if (progress != null) {
            put(player, look.power(), progress.withLook(look.id()));
        }
    }

    /** What is on by itself without a key (sticking to walls, the senses): off while its ability is not bought. */
    private static void switches(ServerPlayer player) {
        PowerData data = Powers.get(player);
        switch (data.power()) {
            case SPIDER_MAN -> {
                data.setToggle(Toggle.WALL_CRAWL, open(player, "crawl"));
                data.setToggle(Toggle.SPIDER_SENSE, open(player, "sense"));
            }
            case TOMMY -> data.setToggle(Toggle.TOMMY_WALL_RUN_OFF, !open(player, "wall_run"));
            case QUICKSILVER -> data.setWallRun(open(player, "wall_run"));
            case NIGHTCRAWLER -> data.setToggle(Toggle.NIGHTCRAWLER_CLIMB_OFF, !open(player, "wall_climb"));
            case SHANG_CHI -> data.setToggle(Toggle.SHANG_CHI_NO_RINGS, !open(player, UpgradeTree.TEN_RINGS));
            default -> {
            }
        }
        Powers.syncIfDirty(player);
    }

    // ---- the menu's buttons (server) ----

    /** Buys an ability of the hero he is, if nothing stands in the way. Returns whether he has it now. */
    public static boolean buy(ServerPlayer player, String id) {
        HeroProgress progress = progress(player);
        Power hero = Powers.power(player);
        UpgradeNode node = progress == null ? null : node(player, id);
        if (node == null || !player.isAlive() || player.isSpectator() || need(player, progress, node) != Need.NOTHING) {
            return false;
        }
        int price = price(player, node);
        if (price > 0) {
            player.giveExperienceLevels(-price);
        }
        if (hero == Power.CUSTOM) {
            WitchUpgrades.raise(player, WitchUpgrades.levelOf(node));
            WitchUpgrades.announce(player, WitchUpgrades.levelOf(node));
            return true;
        }
        put(player, hero, progress.withNode(id));
        PowerData data = Powers.get(player);
        switch (id) {
            case "crawl", "sense", "wall_run", "wall_climb", UpgradeTree.TEN_RINGS -> switches(player);
            case UpgradeTree.VISION_SOURCE -> {
                Variant source = Variants.get(Power.VISION, "source_code");
                EarnedLooks.earn(player, source);
                Powers.setOwnSkin(player, false);
                Powers.setVariant(player, source);
            }
            case UpgradeTree.THOR_ALLFATHER -> ThorAllFather.tick(player, data);
            default -> {
            }
        }
        Variant look = Powers.variant(player);
        Powers.burst(player.serverLevel(), player.getX(), player.getY() + 1.0, player.getZ(), look.color(), node.last() ? 120 : 40, 0.7);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.AWAKEN.get(), SoundSource.PLAYERS,
                node.last() ? 1.2F : 0.5F, node.last() ? 1.0F : 1.5F);
        nextLooks(player, hero);
        return true;
    }

    /** Unlocks the looks he has come far enough for, and puts the newest on. */
    private static void nextLooks(ServerPlayer player, Power hero) {
        HeroProgress progress = active(player, hero);
        if (progress == null) {
            return;
        }
        List<Variant> looks = UpgradeTree.looks(hero);
        Variant newest = null;
        for (int i = 1; i < looks.size(); i++) {
            Variant look = looks.get(i);
            if (!progress.looks().contains(look.id()) && bought(progress) >= UpgradeTree.upgradesFor(hero, i)) {
                progress = progress.withLook(look.id());
                newest = look;
                player.sendSystemMessage(Component.translatable("message.enhanced.upgrade.look", look.displayName())
                        .withStyle(s -> s.withColor(look.color())));
            }
        }
        if (newest == null) {
            return;
        }
        put(player, hero, progress);
        // (it is put on him, unless he is in a look of another kind: his own skin, the Source Code, Bruce Banner)
        PowerData data = Powers.get(player);
        String worn = Variants.current(data).id();
        if (!data.ownSkin() && looks.stream().anyMatch(l -> l.id().equals(worn))) {
            Powers.setVariant(player, newest);
        }
    }

    /** Puts on a look of the menu's row of looks, if he has unlocked it. */
    public static void wear(ServerPlayer player, String id) {
        for (Variant look : UpgradeTree.looks(Powers.power(player))) {
            // (not over the look of another character, or a form he is in)
            if (look.id().equals(id) && lookOpen(player, look) && UpgradeTree.looks(look.power()).stream()
                    .anyMatch(l -> l.id().equals(Variants.current(Powers.get(player)).id()))) {
                Powers.setOwnSkin(player, false);
                Powers.setVariant(player, look);
            }
        }
    }

    /** The hero he is starts from the beginning: one ability and one look (missions done stay done). */
    public static void restart(ServerPlayer player) {
        Power hero = Powers.power(player);
        WitchUpgrades.raise(player, 1); // (a witch)
        if (!UpgradeTree.has(hero) || !enabled()) {
            return;
        }
        HeroProgress before = ModAttachments.UPGRADES.get(player).of(hero);
        HeroProgress now = fresh(hero);
        if (before != null) {
            now = new HeroProgress(false, now.nodes(), now.looks(), before.missions(), before.kills());
        }
        PowerData data = Powers.get(player);
        com.kolodkingal.enhanced.ability.PowerTicker.endPower(player, data);
        if (hero == Power.THOR) {
            ThorAllFather.forget(player, data);
        }
        put(player, hero, now);
        com.kolodkingal.enhanced.ability.PowerTicker.applyPassives(player, data);
        if (!UpgradeTree.looks(hero).isEmpty()) {
            Powers.setVariant(player, look(player, hero));
        }
        switches(player);
    }

    /** An operator's gift: everything of the hero he is. */
    public static void unlockAll(ServerPlayer player) {
        Power hero = Powers.power(player);
        WitchUpgrades.raise(player, SpellLevels.MAX); // (a witch)
        if (UpgradeTree.has(hero)) {
            put(player, hero, HeroProgress.FULL);
            PowerData data = Powers.get(player);
            switch (hero) {
                case SPIDER_MAN -> {
                    data.setToggle(Toggle.WALL_CRAWL, true);
                    data.setToggle(Toggle.SPIDER_SENSE, true);
                }
                case TOMMY -> data.setToggle(Toggle.TOMMY_WALL_RUN_OFF, false);
                case QUICKSILVER -> data.setWallRun(true);
                case NIGHTCRAWLER -> data.setToggle(Toggle.NIGHTCRAWLER_CLIMB_OFF, false);
                case SHANG_CHI -> data.setToggle(Toggle.SHANG_CHI_NO_RINGS, false);
                default -> {
                }
            }
            Powers.syncIfDirty(player);
        }
    }

    // ---- the keys (server) ----

    /** Whether the key he pressed is an ability he has still to buy: he is told so, and nothing happens. */
    public static boolean refuse(ServerPlayer player, int key, boolean sneak) {
        UpgradeNode node = locked(player, key, sneak);
        if (node == null) {
            return false;
        }
        player.displayClientMessage(lockedLine(node), true);
        return true;
    }

    public static Component lockedLine(UpgradeNode node) {
        return Component.translatable("message.enhanced.upgrade.locked", node.name(), Component.keybind("key.enhanced.upgrades"))
                .withStyle(ChatFormatting.GOLD);
    }

    // ---- the missions (server) ----

    /** Every tick of a player: now and then, whether he has what his hero's missions ask for. What is to be handed in waits for his click. */
    public static void tick(ServerPlayer player) {
        if (player.tickCount % LOOK_TICKS != 0 || player.isSpectator()) {
            return;
        }
        // (the Rings follow it when an operator turns the upgrades off or on)
        PowerData data = Powers.get(player);
        if (data.power() == Power.SHANG_CHI && data.toggle(Toggle.SHANG_CHI_NO_RINGS) == open(player, UpgradeTree.TEN_RINGS)) {
            switches(player);
        }
        HeroProgress progress = progress(player);
        if (progress == null) {
            return;
        }
        for (Mission mission : missions(player)) {
            if (mission.kind() == Mission.Kind.ABILITIES || progress.missions().contains(mission.id())) {
                continue;
            }
            boolean all = mission.progress(player, progress) >= mission.count();
            if (!mission.takes()) {
                if (all) {
                    done(player, mission);
                }
                continue;
            }
            Set<String> told = TOLD.computeIfAbsent(player, p -> new HashSet<>());
            if (!all) {
                told.remove(mission.id());
            } else if (told.add(mission.id())) {
                player.sendSystemMessage(Component.translatable("message.enhanced.upgrade.mission.ready", mission.title(),
                        Component.keybind("key.enhanced.upgrades")).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** (3.42) He hands in what a mission asks for: it is taken, and the mission is done. Returns whether it was. */
    public static boolean handIn(ServerPlayer player, String id) {
        HeroProgress progress = progress(player);
        if (progress == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        for (Mission mission : missions(player)) {
            if (mission.id().equals(id) && mission.takes() && !progress.missions().contains(id)
                    && mission.progress(player, progress) >= mission.count()) {
                mission.take(player);
                done(player, mission);
                return true;
            }
        }
        return false;
    }

    /** Something died: one more for the hero who defeated it, if a mission of his asks for it. */
    public static void onDeath(LivingEntity dead, @Nullable net.minecraft.world.entity.Entity killer) {
        ServerPlayer player = killer instanceof ServerPlayer direct ? direct
                : dead.getKillCredit() instanceof ServerPlayer credited ? credited : null;
        if (player == null || player == dead) {
            return;
        }
        String kind = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        for (Mission mission : missions(player)) {
            if (mission.kind() == Mission.Kind.DEFEAT
                    && (mission.target().equals(kind) || mission.target().equals(Mission.ANY_MONSTER) && dead instanceof Enemy)) {
                count(player, mission);
            }
        }
    }

    /** He took part in the fall of one of the great bosses. */
    public static void bossBeaten(ServerPlayer player, BossKind boss) {
        bossBeaten(player, boss.id());
    }

    public static void bossBeaten(ServerPlayer player, String boss) {
        for (Mission mission : missions(player)) {
            if (mission.kind() == Mission.Kind.BOSS && mission.target().equals(boss)) {
                count(player, mission);
            }
        }
    }

    private static void count(ServerPlayer player, Mission mission) {
        HeroProgress progress = progress(player);
        if (progress == null || progress.missions().contains(mission.id())) {
            return;
        }
        int kills = progress.kills().getOrDefault(mission.id(), 0) + 1;
        keep(player, progress.withKills(mission.id(), kills));
        if (kills >= mission.count()) {
            done(player, mission);
        } else {
            player.displayClientMessage(Component.translatable("message.enhanced.upgrade.mission.progress", mission.title(), kills, mission.count())
                    .withStyle(ChatFormatting.YELLOW), true);
        }
    }

    private static void done(ServerPlayer player, Mission mission) {
        HeroProgress progress = progress(player);
        if (progress == null) {
            return;
        }
        keep(player, progress.withMission(mission.id()));
        player.sendSystemMessage(Component.translatable("message.enhanced.upgrade.mission.done", mission.title(),
                Component.keybind("key.enhanced.upgrades")).withStyle(ChatFormatting.GREEN));
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 0.8F, 1.2F);
    }
}
