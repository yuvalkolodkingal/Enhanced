package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.power.Power;

import java.util.List;

import static com.kolodkingal.enhanced.upgrade.Mission.Kind.ABILITIES;
import static com.kolodkingal.enhanced.upgrade.Mission.Kind.BOSS;
import static com.kolodkingal.enhanced.upgrade.Mission.Kind.BREW;
import static com.kolodkingal.enhanced.upgrade.Mission.Kind.DEFEAT;
import static com.kolodkingal.enhanced.upgrade.Mission.Kind.GET;
import static com.kolodkingal.enhanced.upgrade.Mission.Kind.HAVE;

/** Every hero's missions (3.39): first the ones on the way, then the ones before his strongest ability. */
public final class Missions {
    private Missions() {
    }

    public static List<Mission> of(Power hero) {
        return switch (hero) {
            case NONE, CUSTOM -> List.of();
            case MAGNETO -> List.of(get("iron_ingot", 200), apocalypse());
            case SCARLET_WITCH -> List.of(defeat("minecraft:witch", 10, "minecraft:cauldron", false),
                    // (3.42, Yuval: three before her Ultimate Form)
                    own(GET, "eye_of_agamotto", true), own(GET, "darkhold", true),
                    new Mission(ABILITIES, hero.getSerializedName(), 1, "enhanced:wanda_crown", true));
            case QUICKSILVER -> List.of(get("sugar", 64), apocalypse());
            case VISION -> List.of(get("redstone_block", 16), own(GET, "source_code", true));
            case BILLY -> List.of(get("lapis_lazuli", 64), doom());
            case TOMMY -> List.of(get("rabbit_foot", 2), ultron());
            case LOKI -> List.of(get("gold_ingot", 64), thanos());
            case THOR -> List.of(get("lightning_rod", 8), hela(), own(GET, "gungnir", true));
            case PHOENIX -> List.of(get("blaze_powder", 32), apocalypse());
            case SPIDER_MAN -> List.of(get("cobweb", 50), thanos());
            case THANOS -> List.of(defeat(Mission.ANY_MONSTER, 100, "minecraft:iron_sword", false), ultron());
            case ULTRON -> List.of(get("iron_block", 16), defeat("minecraft:iron_golem", 5, "minecraft:poppy", true));
            case APOCALYPSE -> List.of(get("gold_block", 16), dragon());
            case AGATHA -> List.of(get("amethyst_shard", 64), defeat("minecraft:witch", 10, "minecraft:cauldron", true));
            case CYCLOPS -> List.of(get("redstone", 128), apocalypse());
            case PROFESSOR_X -> List.of(get("ender_eye", 16), apocalypse());
            case HEIMDALL -> List.of(get("ender_pearl", 16), hela());
            case ODIN -> List.of(get("gold_block", 16), hela());
            case HELA -> List.of(get("bone", 128), wither());
            case DOCTOR_STRANGE -> List.of(own(HAVE, "darkhold", false), own(HAVE, "book_of_the_vishanti", true));
            case HULK -> List.of(get("slime_ball", 32), warden());
            case WOLVERINE -> List.of(get("iron_block", 9), defeat("enhanced:hydra_soldier", 20, "enhanced:hydra_blaster", true));
            case DEADPOOL -> List.of(new Mission(GET, "enhanced:chimichanga", 10, "enhanced:chimichanga", false),
                    defeat("minecraft:pillager", 25, "minecraft:crossbow", true));
            case CAPTAIN_AMERICA -> // (his shield stays his: he throws it and fights with it)
                    List.of(own(HAVE, "vibranium_shield", false), defeat("enhanced:hydra_officer", 5, "enhanced:hydra_blaster", true));
            case RED_HULK -> List.of(get("magma_block", 64), wither());
            case IRON_MAN -> List.of(get("beacon", 1), get("iron_ingot", 64), get("gold_ingot", 32), ultron());
            case FALCON -> List.of(get("feather", 64), defeat("minecraft:phantom", 10, "minecraft:phantom_membrane", true));
            case LOVE -> List.of(get("poppy", 32), new Mission(GET, "minecraft:amethyst_shard", 64, "minecraft:amethyst_shard", true));
            case JIM_HAMMOND -> List.of(get("fire_charge", 16), defeat("enhanced:hydra_soldier", 20, "enhanced:hydra_blaster", true));
            case STORM -> List.of(get("lightning_rod", 8), apocalypse());
            case ICEMAN -> List.of(get("blue_ice", 16), defeat("minecraft:blaze", 20, "minecraft:blaze_rod", true));
            case BEAST -> List.of(new Mission(BREW, "minecraft:leaping", 1, "minecraft:potion", false), apocalypse());
            case ROGUE -> List.of(defeat(Mission.ANY_MONSTER, 40, "minecraft:leather_chestplate", false), apocalypse());
            case NIGHTCRAWLER -> List.of(get("chorus_fruit", 32), defeat("minecraft:enderman", 20, "minecraft:ender_pearl", true));
            case MISTER_FANTASTIC -> List.of(get("slime_ball", 64), doom());
            case INVISIBLE_WOMAN -> List.of(get("glass", 128), doom());
            case HUMAN_TORCH -> List.of(get("blaze_rod", 16), doom());
            case THING -> List.of(get("bricks", 128), doom());
            case DOCTOR_DOOM -> List.of(get("emerald_block", 8), thanos());
            case DOOM_WITCH -> List.of(get("fermented_spider_eye", 8), defeat("minecraft:evoker", 3, "minecraft:totem_of_undying", true));
            case GAMBIT -> List.of(defeat("enhanced:thieves_guild_guard", 10, "enhanced:thieves_guild_emblem", false),
                    defeat("minecraft:vindicator", 10, "minecraft:iron_axe", true));
            case MYSTIQUE -> List.of(get("name_tag", 3), apocalypse());
            case SHANG_CHI -> List.of(get("gold_ingot", 100), dragon());
            case SENTRY -> List.of(get("sunflower", 32), warden());
        };
    }

    static Mission get(String item, int count) {
        return new Mission(GET, "minecraft:" + item, count, "minecraft:" + item, false);
    }

    /** One of the mod's own items. */
    private static Mission own(Mission.Kind kind, String item, boolean last) {
        return new Mission(kind, "enhanced:" + item, 1, "enhanced:" + item, last);
    }

    static Mission defeat(String kind, int count, String icon, boolean last) {
        return new Mission(DEFEAT, kind, count, icon, last);
    }

    private static Mission thanos() {
        return new Mission(BOSS, "thanos", 1, "enhanced:infinity_gauntlet", true);
    }

    private static Mission apocalypse() {
        return new Mission(BOSS, "apocalypse", 1, "enhanced:essence", true);
    }

    private static Mission ultron() {
        return new Mission(BOSS, "ultron", 1, "enhanced:ultron_core", true);
    }

    private static Mission hela() {
        return new Mission(BOSS, "hela", 1, "enhanced:hela_headdress", true);
    }

    /** (He never dies: {@code latveria.court.DoomBossEntity} says when he falls.) */
    private static Mission doom() {
        return new Mission(BOSS, "doctor_doom_boss", 1, "enhanced:doom_mask", true);
    }

    private static Mission dragon() {
        return defeat("minecraft:ender_dragon", 1, "minecraft:dragon_egg", true);
    }

    private static Mission wither() {
        return defeat("minecraft:wither", 1, "minecraft:nether_star", true);
    }

    private static Mission warden() {
        return defeat("minecraft:warden", 1, "minecraft:sculk_catalyst", true);
    }
}
