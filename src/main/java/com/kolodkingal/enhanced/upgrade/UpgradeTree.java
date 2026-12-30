package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Characters;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What every hero has to upgrade (3.39): his abilities as {@link UpgradeNode}s, made from the table of his keys ({@link
 * HeroAbility}), the order his looks come in and his {@link Mission}s. A new ability or look of a hero is in his menu without
 * a word here; only its icon is to be drawn (tools/gen_comic_icons.py).
 */
public final class UpgradeTree {
    /** Rogue's: she has no keys of her own, so what she upgrades is how many powers she holds, and for how long. */
    public static final String ROGUE_TWO = "hold_two";
    public static final String ROGUE_FOUR = "hold_four";
    public static final String ROGUE_FOREVER = "hold_forever";
    public static final String ROGUE_ALL = "hold_all";
    public static final String WANDA_ULTIMATE = "ultimate_form";
    public static final String THOR_ALLFATHER = "all_father";
    public static final String VISION_SOURCE = "source_code";
    public static final String TEN_RINGS = "ten_rings";
    public static final String FLIGHT = "flight";

    private static final int FLIGHT_LEVELS = 8;
    private static final int LAST_LEVELS = 20;
    private static final int ULTIMATE_LEVELS = 30;

    private static final Map<Power, List<UpgradeNode>> NODES = new EnumMap<>(Power.class);

    private UpgradeTree() {
    }

    /** Whether this hero has an upgrade menu: every built-in one. */
    public static boolean has(Power hero) {
        return hero != Power.NONE && hero != Power.CUSTOM;
    }

    /** The hero's abilities, the one he starts with first, then by key, his strongest at the end. */
    public static List<UpgradeNode> of(Power hero) {
        synchronized (NODES) {
            return NODES.computeIfAbsent(hero, h -> has(h) ? List.copyOf(build(h)) : List.of());
        }
    }

    public static UpgradeNode first(Power hero) {
        return of(hero).get(0);
    }

    @Nullable
    public static UpgradeNode byId(Power hero, String id) {
        for (UpgradeNode node : of(hero)) {
            if (node.id().equals(id)) {
                return node;
            }
        }
        return null;
    }

    /** The ability a key press uses: the key's Sneak half when it has one of its own, else the key's. Null: none. */
    @Nullable
    public static UpgradeNode at(Power hero, int key, boolean sneak) {
        UpgradeNode main = null;
        for (UpgradeNode node : of(hero)) {
            if (node.key() == key) {
                if (node.sneak() == sneak) {
                    return node;
                }
                if (!node.sneak()) {
                    main = node;
                }
            }
        }
        return main;
    }

    /** The key of the ability a hero starts with: his most basic one that is of use alone. */
    private static int firstKey(Power hero) {
        return switch (hero) {
            // (the runners run; Jean lifts things and the Sentry too; the Hulks become the Hulk; Wolverine has his claws)
            case QUICKSILVER, TOMMY, WOLVERINE, FALCON -> 2;
            case PHOENIX, SENTRY -> 3;
            case HULK, RED_HULK, STORM -> 5;
            default -> 1;
        };
    }

    /** The hero's strongest ability, where the table alone would choose another. */
    @Nullable
    private static String lastId(Power hero) {
        return switch (hero) {
            case SCARLET_WITCH -> WANDA_ULTIMATE;
            case THOR -> THOR_ALLFATHER;
            case VISION -> VISION_SOURCE;
            case ROGUE -> ROGUE_ALL;
            case PHOENIX -> "burst";
            case SPIDER_MAN -> "instant_kill";
            case SENTRY -> "sun_gaze";
            default -> null;
        };
    }

    // ---- the abilities ----

    /** An ability before its price's last touches and its missions are known. */
    private record Draft(String id, int key, boolean sneak, int levels, String nameKey, String descKey, @Nullable String parent) {
    }

    private static int levels(int strength, boolean sneak) {
        return (strength <= 1 ? 3 : strength == 2 ? 6 : 10) + (sneak ? 2 : 0);
    }

    private static Draft draft(HeroAbility row, boolean sneak, @Nullable HeroAbility parent) {
        return new Draft(row.name, row.home, sneak, levels(row.costPerPoint, parent != null), row.nameKey(), row.descKey(),
                parent == null ? null : parent.name);
    }

    private static Draft own(String id, int key, boolean sneak, int levels, @Nullable String parent) {
        return new Draft(id, key, sneak, levels, "upgrade.enhanced." + id, "upgrade.enhanced." + id + ".desc", parent);
    }

    private static List<Draft> drafts(Power hero) {
        List<Draft> list = new ArrayList<>();
        if (hero == Power.ROGUE) {
            list.add(draft(HeroAbility.ROGUE_ABSORPTION, false, null));
            list.add(own(ROGUE_TWO, 0, false, 6, null));
            list.add(own(ROGUE_FOUR, 0, false, 10, ROGUE_TWO));
            list.add(own(ROGUE_FOREVER, 0, false, 12, null));
            list.add(own(ROGUE_ALL, 0, false, LAST_LEVELS, ROGUE_FOUR));
            return list;
        }
        if (hero == Power.SHANG_CHI) {
            // (Yuval: he starts without the Rings, a master of kung fu, and his first upgrade brings them; the rest is theirs)
            list.add(new Draft("kung_fu", 0, false, 0, HeroAbility.SHANG_CHI_BODY.nameKey(), HeroAbility.SHANG_CHI_BODY.descKey(), null));
            list.add(own(TEN_RINGS, 1, false, 3, null));
            for (int key = 2; key <= 5; key++) {
                HeroAbility row = HeroAbility.at(hero, key);
                Draft main = draft(row, false, null);
                list.add(new Draft(main.id(), key, false, main.levels(), main.nameKey(), main.descKey(), TEN_RINGS));
                if (row.variant() != null) {
                    list.add(draft(row.variant(), true, row));
                }
            }
            return list;
        }
        for (int key = 1; key <= com.kolodkingal.enhanced.custom.HeroKeys.Y; key++) {
            HeroAbility row = HeroAbility.at(hero, key);
            if (row != null) {
                list.add(draft(row, false, null));
                HeroAbility half = row.variant();
                // (the Hex's Sneak half only takes the Hex down again, the hammer's gold is the All-Father's, Cosmic Spider-Man needs Ultimate)
                if (half != null && !half.ultimate && half != HeroAbility.WANDA_HEX_DISSOLVE
                        && half != HeroAbility.THOR_GOLD_CHARGE && half != HeroAbility.SPIDER_COSMIC) {
                    list.add(draft(half, true, row));
                }
            } else if (hero.flightAbility() == key) {
                list.add(new Draft(FLIGHT, key, false, FLIGHT_LEVELS, hero.abilityKey(key),
                        hero == Power.ICEMAN ? "upgrade.enhanced.flight.desc.ice" : "upgrade.enhanced.flight.desc", null));
            }
            for (HeroAbility other : HeroAbility.of(hero)) {
                if (other.home == key && other.sneakOnly && !other.extra) {
                    list.add(draft(other, true, null));
                }
            }
        }
        switch (hero) {
            case SCARLET_WITCH -> {
                list.add(draft(HeroAbility.WANDA_CHAOS_PORTAL, true, null));
                list.add(new Draft(WANDA_ULTIMATE, 2, true, ULTIMATE_LEVELS, HeroAbility.WANDA_ULTIMATE.nameKey(),
                        "upgrade.enhanced.ultimate_form.desc", FLIGHT));
            }
            case BILLY -> list.add(draft(HeroAbility.BILLY_CHAOS_PORTAL, true, null));
            case VISION -> list.add(own(VISION_SOURCE, 0, false, LAST_LEVELS, null));
            case THOR -> list.add(new Draft(THOR_ALLFATHER, 4, true, LAST_LEVELS, HeroAbility.THOR_ALLFATHER.nameKey(),
                    "upgrade.enhanced.all_father.desc", null));
            default -> {
            }
        }
        return list;
    }

    private static List<UpgradeNode> build(Power hero) {
        List<Draft> drafts = drafts(hero);
        int firstKey = hero == Power.ROGUE || hero == Power.SHANG_CHI ? 0 : firstKey(hero);
        Draft first = drafts.stream().filter(d -> d.key() == firstKey && !d.sneak()).findFirst().orElse(drafts.get(0));
        String lastId = lastId(hero);
        Draft last = null;
        for (Draft d : drafts) {
            // (the strongest, but never the first one nor one that others stand on)
            boolean free = d != first && drafts.stream().noneMatch(o -> d.id().equals(o.parent()));
            if (lastId != null ? d.id().equals(lastId) : free && (last == null || d.levels() >= last.levels())) {
                last = d;
            }
        }
        Draft before = null;
        for (Draft d : drafts) {
            if (d != first && d != last && (before == null || d.levels() >= before.levels())) {
                before = d;
            }
        }
        List<Mission> early = Missions.of(hero).stream().filter(m -> !m.last()).toList();
        List<Mission> late = Missions.of(hero).stream().filter(Mission::last).toList();
        List<UpgradeNode> nodes = new ArrayList<>();
        nodes.add(node(hero, first, 0, List.of(), false));
        for (Draft d : drafts) {
            if (d != first && d != last) {
                nodes.add(node(hero, d, d.levels(), d == before ? early : List.of(), false));
            }
        }
        if (last != null) {
            nodes.add(node(hero, last, Math.max(LAST_LEVELS, last.levels()), before == null ? Missions.of(hero) : late, true));
        }
        return nodes;
    }

    private static UpgradeNode node(Power hero, Draft d, int levels, List<Mission> missions, boolean last) {
        return new UpgradeNode(hero, d.id(), d.key(), d.sneak(), levels, d.nameKey(), d.descKey(), d.parent(), missions, last);
    }

    // ---- the looks ----

    /**
     * The hero's looks in the order they are unlocked, the one he starts in first. Looks that are not there (the player's own
     * skin, another character's look, a form he takes) are never locked.
     */
    public static List<Variant> looks(Power hero) {
        List<String> order = switch (hero) {
            // (Yuval's own order: Civil War, the classic comics, House of M, the suit of WandaVision, the modern comics)
            case SCARLET_WITCH -> List.of("civil_war", "classic", "house_of_m", "suit", "modern", "sorcerer_supreme", "sorcerer_supreme_dark");
            case SPIDER_MAN -> List.of("homemade", "brand_new_day", "iron_spider", "doomsday");
            case BILLY -> List.of("halloween", "teen", "wiccan", "comics");
            case ULTRON -> List.of("sentry", "prime", "human");
            case APOCALYPSE -> List.of("en_sabah_nur", "apocalypse");
            case HELA -> List.of("arrival", "goddess");
            case LOVE -> List.of("film", "love");
            case DOCTOR_STRANGE -> List.of("sorcerer_supreme", "defender", "multiverse");
            case FALCON -> List.of("winter_soldier", "endgame");
            case SHANG_CHI -> List.of("mcu", "comics", "doomsday");
            case MYSTIQUE -> List.of("film", "classic", "doomsday");
            case ROGUE -> List.of("film", "classic");
            case NIGHTCRAWLER -> List.of("apocalypse", "film", "classic");
            case BEAST -> List.of("lab", "film", "classic");
            case STORM -> List.of("apocalypse", "film", "animated", "classic");
            case HULK -> List.of("ragnarok", "brand_new_day");
            case JIM_HAMMOND -> List.of("android", "classic");
            // (the Professor's age, a witch's colours and Tony's clothes are chosen, not earned)
            case PROFESSOR_X, DOOM_WITCH, IRON_MAN -> List.of();
            default -> null;
        };
        if (order != null) {
            return order.stream().map(id -> Variants.get(hero, id)).toList();
        }
        List<Variant> looks = new ArrayList<>();
        for (Variant look : Variants.of(hero)) {
            if (!look.ownSkin() && !Characters.characterLook(hero, look.id())) {
                looks.add(look);
            }
        }
        return looks;
    }

    /** How many abilities must be bought for the look at {@code index} of {@link #looks}: spread evenly to the last one. */
    public static int upgradesFor(Power hero, int index) {
        int steps = looks(hero).size() - 1;
        int abilities = of(hero).size() - 1;
        return index <= 0 || steps <= 0 ? 0 : Math.min(abilities, (index * abilities + steps - 1) / steps);
    }
}
