package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.config.UpgradeConfig.KeepProgress;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.spellbook.SpellLevels;
import com.kolodkingal.enhanced.spellbook.Spellbook;
import com.kolodkingal.enhanced.spellbook.SpellbookData;
import com.kolodkingal.enhanced.spellbook.WitchLevelView;
import com.kolodkingal.enhanced.spellbook.WitchLevels;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The upgrades of the witches (3.39, Yuval): the caster of a spellbook, or of the Demiurge's gift, has the five levels of her
 * magic ({@link WitchLevels}) as the panels of the upgrade menu, and buys the next one with experience levels there like every
 * hero. The magic she practises still raises her level by itself too, so what she owns is her level, kept where it always was;
 * only her missions are kept with the heroes' progress ({@link #key}).
 */
public final class WitchUpgrades {
    /** What each level costs, in experience levels (the first is hers when she opens the book). */
    private static final int[] LEVELS = {0, 5, 10, 15, 25};
    private static final int GIFT = 4;

    private WitchUpgrades() {
    }

    /** Her source of magic by the number the client knows it by too ({@link WitchLevels.Source#wire}), or 0: no witch. */
    public static int source(Player player) {
        if (Powers.power(player) != Power.CUSTOM) {
            return 0;
        }
        if (player instanceof ServerPlayer server) {
            WitchLevels.Source source = WitchLevels.source(server);
            return source == null ? 0 : source.wire();
        }
        return WitchLevelView.source();
    }

    private static int level(Player player) {
        return player instanceof ServerPlayer server ? WitchLevels.level(server) : WitchLevelView.level();
    }

    private static int maxLevel(Player player) {
        return Math.min(SpellLevels.MAX, player instanceof ServerPlayer ? WitchLevels.maxLevel() : WitchLevelView.maxLevel());
    }

    private static String magic(int source) {
        return source == GIFT ? WitchLevels.GIFT_KEY : Spellbook.values()[source - 1].id;
    }

    /** The entry of {@link HeroUpgrades} her missions are kept in. */
    public static String key(int source) {
        return "witch/" + magic(source);
    }

    /** The five levels of a source of magic. */
    public static List<UpgradeNode> all(int source) {
        List<UpgradeNode> nodes = new ArrayList<>();
        for (int level = 1; level <= SpellLevels.MAX; level++) {
            boolean last = level == SpellLevels.MAX;
            boolean before = level == SpellLevels.MAX - 1;
            nodes.add(new UpgradeNode(Power.CUSTOM, id(source, level), 0, false, LEVELS[level - 1], WitchLevels.levelTitleKey(source, level),
                    "upgrade.enhanced.witch.desc", level == 1 ? null : id(source, level - 1),
                    last || before ? missions(source).stream().filter(m -> m.last() == last).toList() : List.of(), last));
        }
        return nodes;
    }

    /** The levels this witch can reach. */
    public static List<UpgradeNode> nodes(Player player) {
        int source = source(player);
        return source == 0 ? List.of() : all(source).subList(0, Math.max(1, maxLevel(player)));
    }

    private static String id(int source, int level) {
        return magic(source) + "_" + level;
    }

    /** The level a panel stands for (1-5). */
    public static int levelOf(UpgradeNode node) {
        return node.id().charAt(node.id().length() - 1) - '0';
    }

    public static List<Mission> missions(int source) {
        return switch (source) {
            case 1 -> List.of(Missions.get("amethyst_shard", 32), Missions.defeat("minecraft:witch", 10, "minecraft:cauldron", true));
            case 2 -> List.of(Missions.get("ender_pearl", 16), Missions.defeat("minecraft:evoker", 3, "minecraft:totem_of_undying", true));
            case 3 -> List.of(Missions.get("moss_block", 32), Missions.defeat("minecraft:creeper", 15, "minecraft:creeper_head", true));
            default -> List.of();
        };
    }

    /** Her progress as the menu reads it: the levels she has, and the missions she has done. */
    public static HeroProgress progress(Player player) {
        int source = source(player);
        Set<String> nodes = new TreeSet<>();
        for (int level = 1; level <= Math.max(1, level(player)); level++) {
            nodes.add(id(source, level));
        }
        HeroProgress kept = ModAttachments.UPGRADES.get(player).heroes().get(key(source));
        return new HeroProgress(false, nodes, Set.of(), kept == null ? Set.of() : kept.missions(), kept == null ? Map.of() : kept.kills());
    }

    /**
     * What a player who became another hero (or another witch) keeps of the magic he had: by the server's setting, like a hero's
     * upgrades ({@link Upgrades#keepProgress}). Magic that goes is back at level 1, its missions undone.
     */
    static HeroUpgrades forgetOthers(ServerPlayer player, HeroUpgrades upgrades, String now) {
        if (!WitchLevels.enabled()) {
            return upgrades;
        }
        SpellbookData data = ModAttachments.SPELLBOOK.get(player);
        for (int source = 1; source <= GIFT; source++) {
            String magic = magic(source);
            if (key(source).equals(now) || !data.begun(magic) || Upgrades.keepProgress() == KeepProgress.EASIER
                    && WitchLevels.level(data, magic) >= Math.min(SpellLevels.MAX, WitchLevels.maxLevel())) {
                continue;
            }
            // (to 0, not away: magic never begun is that of a witch from before the levels, who has all of it)
            if (data.xp(magic) > 0) {
                data = data.withXp(magic, 0);
                ModAttachments.SPELLBOOK.set(player, data);
            }
            if (upgrades.heroes().containsKey(key(source))) {
                upgrades = upgrades.without(key(source));
            }
        }
        return upgrades;
    }

    /** Her magic rises to the level of a panel she bought. */
    static void raise(ServerPlayer player, int level) {
        WitchLevels.Source source = WitchLevels.source(player);
        if (source != null) {
            WitchLevels.setLevel(player, source.key(), level);
        }
    }

    static void announce(ServerPlayer player, int level) {
        WitchLevels.Source source = WitchLevels.source(player);
        if (source != null) {
            WitchLevels.announce(player, source, level);
        }
    }
}
