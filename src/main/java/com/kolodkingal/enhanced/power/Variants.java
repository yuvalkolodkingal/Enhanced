package com.kolodkingal.enhanced.power;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Every hero's looks, in the order the Change Look key cycles through them. The first one is the default. Magneto
 * and Quicksilver choose their suit too, and put it on with the helmet and the goggles. The
 * Scarlet Witch puts hers on with her crown too, and chooses which: her own suit, the Sorceress Supreme's or one of the four of 3.38.1.
 */
public final class Variants {
    private static final Map<Power, List<Variant>> BY_POWER = new EnumMap<>(Power.class);

    static {
        add(Power.VISION,
                new Variant("vision", Power.VISION, Variant.suit("vision"), Variant.suit("vision_cape"), false, Power.VISION.color, Power.VISION.glow),
                new Variant("white_vision", Power.VISION, Variant.suit("white_vision"), Variant.suit("white_vision_cape"), false, 0xA6E2F0, 0xE8FBFF),
                // 3.12: earned from the Human Torch in Vision's mind (EarnedLooks)
                // (3.15: in the VisionQuest suit, which was meant for him, its eyes glowing as the VisionQuest look's do)
                // (3.16: his powers burn in fire's colours)
                new Variant("source_code", Power.VISION, Variant.suit("vision_visionquest"), Variant.suit("vision_cape"), false, 0xFF5A14, 0xFFB43C));
                // (3.16.1: the VisionQuest look is gone: its suit is the Source Code's alone, earned in Vision's mind)

        // ===== scarlet_witch =====
        // Her own suit (its id is the one a hero without looks has: HeroLooks.SUIT, so saved heroes still find it), and the
        // Sorceress Supreme (Russell Dauterman's design for Sorcerer Supreme, 2025; our own drawing, tools/gen_sorcerer_supreme.py)
        // with her ginger hair or the comic's dark hair. The Sorceress Supreme has no cape of the game's: the Cloak of
        // Levitation at her waist is a cloth of its own (render.SorcererCloakLayer), and her tiara is light
        // (render.SorcererGlowLayer). All of them are worn only with her crown on (SuitSkins).
        // ===== magneto (3.27) =====
        // His own suit (the id a hero without looks has, HeroLooks.SUIT, so saved heroes still find it) and Eilon's Avengers:
        // Doomsday skin, changed a little (tools/gen_doomsday.py). Like the Scarlet Witch's, worn only with his helmet on (3.27.3: old Magneto's head, with the helmet item).
        add(Power.MAGNETO,
                new Variant("suit", Power.MAGNETO, Variant.suit("magneto"), Variant.suit("magneto_cape"), false, Power.MAGNETO.color, Power.MAGNETO.glow),
                new Variant("doomsday", Power.MAGNETO, Variant.suit("magneto_doomsday"), null, true, Power.MAGNETO.color, Power.MAGNETO.glow));

        // ===== quicksilver (3.38.2) =====
        // His own suit and the two skins Yuval gave (tools/edit_given_skins.py), worn only with his goggles on, like Magneto's.
        add(Power.QUICKSILVER,
                new Variant("suit", Power.QUICKSILVER, Variant.suit("quicksilver"), null, false, Power.QUICKSILVER.color, Power.QUICKSILVER.glow),
                new Variant("apocalypse", Power.QUICKSILVER, Variant.suit("quicksilver_apocalypse"), null, false, Power.QUICKSILVER.color, Power.QUICKSILVER.glow),
                new Variant("comics", Power.QUICKSILVER, Variant.suit("quicksilver_comics"), null, false, Power.QUICKSILVER.color, Power.QUICKSILVER.glow));

        add(Power.SCARLET_WITCH,
                new Variant("suit", Power.SCARLET_WITCH, Variant.suit("scarlet_witch"), Variant.suit("scarlet_witch_cape"), true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                new Variant("sorcerer_supreme", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_sorcerer_supreme"), null, true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                new Variant("sorcerer_supreme_dark", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_sorcerer_supreme_dark"), null, true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                // (3.38.1) The skins Yuval gave; their capes are painted on the skins
                new Variant("civil_war", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_civil_war"), null, true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                new Variant("classic", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_classic"), null, true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                new Variant("modern", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_modern"), null, false, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow),
                new Variant("house_of_m", Power.SCARLET_WITCH, Variant.suit("scarlet_witch_house_of_m"), null, true, Power.SCARLET_WITCH.color, Power.SCARLET_WITCH.glow));

        add(Power.BILLY,
                new Variant("wiccan", Power.BILLY, Variant.suit("billy_wiccan"), Variant.suit("billy_wiccan_cape"), false, Power.BILLY.color, Power.BILLY.glow),
                new Variant("teen", Power.BILLY, Variant.suit("billy_teen"), null, false, Power.BILLY.color, Power.BILLY.glow),
                new Variant("halloween", Power.BILLY, Variant.suit("billy_halloween"), Variant.suit("billy_halloween_cape"), false, Power.BILLY.color, Power.BILLY.glow),
                new Variant("comics", Power.BILLY, Variant.suit("billy_comics"), Variant.suit("billy_comics_cape"), false, Power.BILLY.color, Power.BILLY.glow),
                own(Power.BILLY));

        add(Power.TOMMY,
                new Variant("halloween", Power.TOMMY, Variant.suit("tommy_halloween"), null, false, Power.TOMMY.color, Power.TOMMY.glow),
                new Variant("tracksuit", Power.TOMMY, Variant.suit("tommy_tracksuit"), null, false, Power.TOMMY.color, Power.TOMMY.glow),
                new Variant("speed", Power.TOMMY, Variant.suit("tommy_speed"), null, false, Power.TOMMY.color, Power.TOMMY.glow),
                own(Power.TOMMY));

        add(Power.LOKI,
                new Variant("loki", Power.LOKI, Variant.suit("loki"), Variant.suit("loki_cape"), false, Power.LOKI.color, Power.LOKI.glow),
                new Variant("tva", Power.LOKI, Variant.suit("loki_tva"), null, false, 0xC9A56B, 0xC8824B),
                new Variant("god_of_stories", Power.LOKI, Variant.suit("loki_god_of_stories"), Variant.suit("loki_god_of_stories_cape"), false, 0x82A659, 0xC9A54A),
                own(Power.LOKI));

        add(Power.THOR,
                new Variant("thor", Power.THOR, Variant.suit("thor"), Variant.suit("thor_cape"), false, Power.THOR.color, Power.THOR.glow),
                new Variant("ragnarok", Power.THOR, Variant.suit("thor_ragnarok"), Variant.suit("thor_ragnarok_cape"), false, Power.THOR.color, Power.THOR.glow),
                new Variant("love_and_thunder", Power.THOR, Variant.suit("thor_love_and_thunder"), Variant.suit("thor_love_and_thunder_cape"), false, Power.THOR.color, Power.THOR.glow),
                new Variant("love_and_thunder_helmet", Power.THOR, Variant.suit("thor_love_and_thunder_helmet"), Variant.suit("thor_love_and_thunder_cape"), false, Power.THOR.color, Power.THOR.glow),
                new Variant("mighty_thor", Power.THOR, Variant.suit("thor_mighty"), Variant.suit("thor_mighty_cape"), true, Power.THOR.color, Power.THOR.glow),
                // (3.27) Eilon's Avengers: Doomsday skin, changed a little (tools/gen_doomsday.py)
                new Variant("doomsday", Power.THOR, Variant.suit("thor_doomsday"), null, false, Power.THOR.color, Power.THOR.glow),
                own(Power.THOR));

        // The heroes of 3.0. Their skins are flat placeholders until the art of each lane lands (see DESIGN section 13
        // to 17).
        add(Power.PHOENIX,
                new Variant("apocalypse", Power.PHOENIX, Variant.suit("phoenix_apocalypse"), null, true, 0xFF8A1F, 0xFFD65A),
                new Variant("brand_new_day", Power.PHOENIX, Variant.suit("phoenix_brand_new_day"), null, true, 0xF2B632, 0xC4E88A),
                // (3.38.1) The skin Yuval gave
                new Variant("xmen_97", Power.PHOENIX, Variant.suit("phoenix_xmen_97"), null, true, 0xFF8A1F, 0xFFD65A),
                // (3.40.1) The green Phoenix suit, the skin Yuval gave
                new Variant("green", Power.PHOENIX, Variant.suit("phoenix_green"), null, false, 0xFF8A1F, 0xFFD65A),
                own(Power.PHOENIX));

        add(Power.SPIDER_MAN,
                new Variant("homemade", Power.SPIDER_MAN, Variant.suit("spider_homemade"), null, true, 0xC9232D, 0xB9CDE8),
                new Variant("iron_spider", Power.SPIDER_MAN, Variant.suit("spider_iron"), null, true, 0xC9A66B, 0xE7D8A8),
                new Variant("brand_new_day", Power.SPIDER_MAN, Variant.suit("spider_bnd"), null, true, 0xD9381E, 0x5BB6D6),
                // (3.27) Eilon's Avengers: Doomsday skin, changed a little (tools/gen_doomsday.py)
                new Variant("doomsday", Power.SPIDER_MAN, Variant.suit("spider_doomsday"), null, true, 0xD62A2A, 0x3A5BD6),
                own(Power.SPIDER_MAN));

        add(Power.THANOS,
                new Variant("infinity_war", Power.THANOS, Variant.suit("thanos_infinity_war"), null, false, 0x9B4DEB, 0xE6D2FF),
                new Variant("endgame", Power.THANOS, Variant.suit("thanos_endgame"), null, false, 0x9B4DEB, 0xE6D2FF),
                own(Power.THANOS));

        add(Power.ULTRON,
                new Variant("prime", Power.ULTRON, Variant.suit("ultron_prime"), null, false, 0xFFA23A, 0xFFE9B8),
                new Variant("sentry", Power.ULTRON, Variant.suit("ultron_sentry"), null, false, 0x45B4F5, 0xD8F0FF),
                new Variant("human", Power.ULTRON, Variant.suit("ultron_human"), null, false, 0xE23B2E, 0xFFD6CF),
                // 3.12: earned at the Horton manor's nanotech storage (EarnedLooks)
                new Variant("nano", Power.ULTRON, Variant.suit("ultron_nano"), null, false, 0xFF7A1A, 0xFFD2A0),
                // 3.12.2: Nano Ultron's human form (Characters: his looks are the nanotech body and this one)
                new Variant("nano_human", Power.ULTRON, Variant.suit("ultron_human"), null, false, 0xFF5A2A, 0xFFD2A0),
                own(Power.ULTRON));

        add(Power.APOCALYPSE,
                new Variant("apocalypse", Power.APOCALYPSE, Variant.suit("apocalypse"), Variant.suit("apocalypse_cape"), false, 0xF2B84B, 0xFFF0B8),
                new Variant("en_sabah_nur", Power.APOCALYPSE, Variant.suit("apocalypse_ancient"), null, false, 0xD9A93A, 0x7ADBC6),
                own(Power.APOCALYPSE));

        // ===== cyclops (3.3) =====
        // X-Men: Apocalypse's dark blue and black field suit, and the comics' blue and yellow. The visor is not in the skins:
        // it is his glasses, drawn by their own layer while they are on.
        add(Power.CYCLOPS,
                new Variant("apocalypse", Power.CYCLOPS, Variant.suit("cyclops_apocalypse"), null, false, 0xE8323A, 0xFFB3A8),
                new Variant("classic", Power.CYCLOPS, Variant.suit("cyclops_classic"), null, false, 0xF0303A, 0xFFD27A),
                // (3.27) Eilon's Avengers: Doomsday skin, changed a little (tools/gen_doomsday.py)
                new Variant("doomsday", Power.CYCLOPS, Variant.suit("cyclops_doomsday"), null, true, 0xF0303A, 0xF2C230),
                own(Power.CYCLOPS));
        // The hero of 3.3 (lane XAVIER): Charles Xavier young (First Class, Days of Future Past: he walks, thanks to
        // Hank's serum) and old (the professor in his wheelchair); he chooses one when he awakens.
        add(Power.PROFESSOR_X,
                new Variant("young", Power.PROFESSOR_X, Variant.suit("xavier_young"), null, false, 0x6F8CFF, 0xDCE4FF),
                new Variant("old", Power.PROFESSOR_X, Variant.suit("xavier_old"), null, false, 0x8FA6FF, 0xF2F5FF),
                own(Power.PROFESSOR_X));
        // 3.3. Agatha of WandaVision (her witch's dress, the brooch at the throat; Agnes no more) and of Agatha All Along
        // (the Witches' Road: dark green and black, and the hat, which AgathaHatLayer draws).
        add(Power.AGATHA,
                new Variant("wandavision", Power.AGATHA, Variant.suit("agatha_wandavision"), null, true, 0x9A3FE0, 0xE2C2FF),
                new Variant("all_along", Power.AGATHA, Variant.suit("agatha_all_along"), null, true, 0x8E4FD6, 0xB8E6A8),
                own(Power.AGATHA));

        // ===== heimdall (3.5) =====
        // The Guardian of the Bifrost in his golden armour (Thor, The Dark World; the horned helmet is a layer of his lane),
        // and the hooded cloak he wears in hiding (Ragnarok). Placeholder skins until lane L2's art lands.
        add(Power.HEIMDALL,
                new Variant("guardian", Power.HEIMDALL, Variant.suit("heimdall_guardian"), null, false, 0xE8B54A, 0xFFE7A3),
                new Variant("ragnarok", Power.HEIMDALL, Variant.suit("heimdall_ragnarok"), null, false, 0xB89A52, 0xFFE7A3),
                own(Power.HEIMDALL));
        // ===== odin (3.5) =====
        // The Allfather on his throne (armour, red cape, the winged helmet of his lane's layer) and the Wanderer in a long
        // dark coat. Placeholder skins until lane L3's art lands.
        add(Power.ODIN,
                new Variant("allfather", Power.ODIN, Variant.suit("odin_allfather"), Variant.suit("odin_cape"), false, 0xD9A63A, 0xFFF0C2),
                new Variant("wanderer", Power.ODIN, Variant.suit("odin_wanderer"), null, false, 0xC9A65A, 0xFFF0C2),
                own(Power.ODIN));
        // ===== hela (3.5) =====
        // The Goddess of Death (the black suit with emerald lines; the antlered headdress is a layer of her lane) and her
        // Arrival (a long black cloak). Placeholder skins until lane L4's art lands.
        add(Power.HELA,
                new Variant("goddess", Power.HELA, Variant.suit("hela_goddess"), null, true, 0x2E7D4F, 0x9CF2B5),
                new Variant("arrival", Power.HELA, Variant.suit("hela_arrival"), null, true, 0x24603D, 0x9CF2B5),
                own(Power.HELA));

        // ===== doctor_strange (3.6) =====
        // The Sorcerer Supreme of 2016 and Infinity War (navy tunic, the red Cloak of Levitation, the Eye on his
        // chest), the Multiverse of Madness look (the cloak with a navy patch) and the Defender, our own "other
        // universe" take. The Cloak and the Eye are layers of his lane. Placeholder skins until lane L3's art lands.
        add(Power.DOCTOR_STRANGE,
                new Variant("sorcerer_supreme", Power.DOCTOR_STRANGE, Variant.suit("strange_sorcerer_supreme"), null,
                        false, 0xF29A2E, 0xFFE0A8),
                new Variant("multiverse", Power.DOCTOR_STRANGE, Variant.suit("strange_multiverse"), null, false,
                        0xF29A2E, 0xFFE0A8),
                new Variant("defender", Power.DOCTOR_STRANGE, Variant.suit("strange_defender"), null, false, 0xE0802A,
                        0xFFD8A0),
                own(Power.DOCTOR_STRANGE));
        // ===== hulk (3.6) =====
        // The Hulk of Thor: Ragnarok (the gladiator, the default after the awakening), the bigger savage Hulk of
        // Spider-Man: Brand New Day, and two human looks: Bruce Banner, and the player's own skin as Banner
        // (HulkForms.isHuman). Lane L7 draws the Hulks with a model of their own (128 x 128 skins); these are
        // placeholder skins on the player model.
        add(Power.HULK,
                new Variant("ragnarok", Power.HULK, Variant.suit("hulk_ragnarok"), null, false, 0x5BA33A, 0xB6F27A),
                new Variant("brand_new_day", Power.HULK, Variant.suit("hulk_brand_new_day"), null, false, 0x4A8A2E,
                        0xB6F27A),
                new Variant("banner", Power.HULK, Variant.suit("hulk_banner"), null, false, 0x5BA33A, 0xB6F27A),
                own(Power.HULK));

        // ===== wolverine (3.7) =====
        // The classic yellow-and-blue suit (Deadpool & Wolverine, 2024: the comics' colours on screen at last) with the
        // cowl, and the black leather of X-Men (2000) with its orange-yellow piping (its colour, as black would not read
        // on the HUD); our own drawings by lane L2 (SCRATCH/v37/art/l2). Placeholder skins until then.
        add(Power.WOLVERINE,
                new Variant("classic", Power.WOLVERINE, Variant.suit("wolverine_classic"), null, false, 0xF2C230,
                        0xD9DEE3),
                new Variant("x_men_2000", Power.WOLVERINE, Variant.suit("wolverine_x_men_2000"), null, false, 0xE8A33A,
                        0xD9DEE3),
                // (3.27) Eilon's MCU skin, changed a little (tools/gen_doomsday.py)
                new Variant("mcu", Power.WOLVERINE, Variant.suit("wolverine_mcu"), null, false, 0xF2C230, 0xD9DEE3),
                own(Power.WOLVERINE));
        // ===== deadpool (3.7) =====
        // The red-and-black suit, the X-Men trainee's yellow-and-black with his red mask, and Kidpool (smaller, a short
        // red cape); our own drawings by lane L3 (SCRATCH/v37/art/l3/gen_deadpool.py), no logo of the films.
        add(Power.DEADPOOL,
                new Variant("classic", Power.DEADPOOL, Variant.suit("deadpool_classic"), null, false, 0xC8102E,
                        0xFF8A8A),
                new Variant("trainee", Power.DEADPOOL, Variant.suit("deadpool_trainee"), null, false, 0xE8C21E,
                        0xFF8A8A),
                new Variant("kidpool", Power.DEADPOOL, Variant.suit("deadpool_kidpool"),
                        Variant.suit("deadpool_kidpool_cape"), false, 0xC8102E,
                        0xFF8A8A),
                own(Power.DEADPOOL));

        // ===== captain (3.8) =====
        // The Avengers suit (Endgame) and the Winter Soldier's stealth suit; our own drawings by lane L1
        // (SCRATCH/v38/art/l1). Placeholder skins until then.
        add(Power.CAPTAIN_AMERICA,
                new Variant("classic", Power.CAPTAIN_AMERICA, Variant.suit("captain_america_classic"), null, false,
                        0x2A4BA0, 0xE8EEF5),
                new Variant("stealth", Power.CAPTAIN_AMERICA, Variant.suit("captain_america_stealth"), null, false,
                        0x4A5C80, 0xE8EEF5),
                // (3.19.1) The two who rule What If... Hydra Won?, earned by beating them: characters of their own.
                new Variant("red_skull", Power.CAPTAIN_AMERICA, Variant.suit("red_skull"), null, false, 0xB3201A, 0x3FA9FF),
                new Variant("captain_hydra", Power.CAPTAIN_AMERICA, Variant.suit("captain_hydra"), null, false, 0x22222C,
                        0xC8102E),
                own(Power.CAPTAIN_AMERICA));
        // ===== red_hulk (3.8) =====
        // Red Hulk (drawn by the Hulk's renderer, lane L2's seam); Ross's own form is the player's skin with his suit.
        add(Power.RED_HULK,
                new Variant("red_hulk", Power.RED_HULK, Variant.suit("red_hulk"), null, false, 0xC4231B, 0xFF7A3A),
                own(Power.RED_HULK));
        // ===== iron_man (3.8) =====
        // Tony under the suit (the suits are drawn by SuitLayer over this skin; lane L3). 3.8.1: our own drawings
        // (SCRATCH/v381/art/gen_tony.py): Tony in his dark T-shirt with the Arc Reactor shining through it, the same
        // with his tinted sunglasses and a blazer, and Workshop Tony in a grey tank top; the reactor glows in the dark
        // (IronManClient.eyes, the looks' _glow masks).
        add(Power.IRON_MAN,
                new Variant("tony", Power.IRON_MAN, Variant.suit("iron_man_tony"), null, false, 0xB3121B, 0x9FE8FF),
                new Variant("shades", Power.IRON_MAN, Variant.suit("iron_man_tony_shades"), null, false, 0xB3121B,
                        0x9FE8FF),
                new Variant("workshop", Power.IRON_MAN, Variant.suit("iron_man_tony_workshop"), null, false, 0xB3121B,
                        0x9FE8FF),
                own(Power.IRON_MAN));
        // ===== falcon (3.8) =====
        // Endgame's suit and the Winter Soldier's flight suit; our own drawings by lane L5 (SCRATCH/v38/art/l5).
        add(Power.FALCON,
                new Variant("endgame", Power.FALCON, Variant.suit("falcon_endgame"), null, false, 0x8A8F98, 0xE0313A),
                new Variant("winter_soldier", Power.FALCON, Variant.suit("falcon_winter_soldier"), null, false,
                        0x5A4E44,
                        0xE0313A),
                own(Power.FALCON));
        // ===== love (3.8) =====
        // Love's golden tunic and lilac cape (our own design by lane L8, SCRATCH/v38/art/l8).
        add(Power.LOVE,
                new Variant("love", Power.LOVE, Variant.suit("love"), Variant.suit("love_cape"), true, 0xB57BFF,
                        0xFFE59A),
                // (3.43, Yuval) as in Thor: Love and Thunder: our drawing after his pictures (tools/gen_love_film.py)
                new Variant("film", Power.LOVE, Variant.suit("love_film"), null, true, 0xB57BFF, 0xFFE59A),
                own(Power.LOVE));
        jim();
        storm();
        iceman();
        beast();
        nightcrawler();
        rogue();
        fantasticFour();
        doctorDoom();
        gambit();
        mystique();
        shangChi();
    }

    private static void shangChi() {
        // ===== shang-chi (3.36) =====
        // Eilon's three looks, his skins as he sent them (only the two gold bands painted on the arms of the Doomsday one are
        // gone: the Ten Rings are real there, and leave his arms).
        add(Power.SHANG_CHI,
                new Variant("mcu", Power.SHANG_CHI, Variant.suit("shang_chi_mcu"), null, true, 0xE08A1E, 0xFFE3A0),
                new Variant("doomsday", Power.SHANG_CHI, Variant.suit("shang_chi_doomsday"), null, true, 0xE08A1E, 0x8A4BE0),
                new Variant("comics", Power.SHANG_CHI, Variant.suit("shang_chi_comics"), null, true, 0xE08A1E, 0xC8102E),
                own(Power.SHANG_CHI));
        // ===== the sentry (3.37) =====
        // Eilon's skins as he sent them, with capes of ours (tools/gen_sentry.py). Each look has its Void ("_void", SuitSkins), which it turns into by itself.
        add(Power.SENTRY,
                new Variant("mcu", Power.SENTRY, Variant.suit("sentry_mcu"), Variant.suit("sentry_mcu_cape"), false, 0xF2B705, 0xFFF3B0),
                new Variant("comics", Power.SENTRY, Variant.suit("sentry_comics"), Variant.suit("sentry_comics_cape"), false, 0xF2B705, 0x2E6BD6),
                own(Power.SENTRY));
    }

    private static void mystique() {
        // ===== mystique (3.32) =====
        // Eilon's three looks (tools/gen_mystique.py): Avengers: Doomsday's white suit and the comics' white dress, those
        // skins as they are, and Days of Future Past's blue scales, drawn again in better detail.
        add(Power.MYSTIQUE,
                new Variant("doomsday", Power.MYSTIQUE, Variant.suit("mystique_doomsday"), null, true, 0x2F6FD6, 0xF4F0FA),
                new Variant("classic", Power.MYSTIQUE, Variant.suit("mystique_classic"), null, true, 0x2F6FD6, 0xE01038),
                new Variant("film", Power.MYSTIQUE, Variant.suit("mystique_film"), null, true, 0x2F6FD6, 0xF6E04A),
                own(Power.MYSTIQUE));
    }

    private static void gambit() {
        // ===== gambit (3.31) =====
        // The skin Eilon chose, as it is: the brown trench coat over the magenta breastplate, the black headband.
        add(Power.GAMBIT,
                new Variant("classic", Power.GAMBIT, Variant.suit("gambit_classic"), null, false, 0xE04BD8, 0xFFE3FB),
                // (3.31.1, Eilon: the comics' Gambit; a skin with slim arms)
                new Variant("comics", Power.GAMBIT, Variant.suit("gambit_comics"), null, true, 0xE04BD8, 0xFFE3FB),
                own(Power.GAMBIT));
    }

    private static void doctorDoom() {
        // ===== doctor doom (3.29) =====
        // Doom of Avengers: Doomsday (2026) in the skin Yuval chose, as it is: the dark green hood and cape, the silver mask,
        // the grey armour. His long green cape is a cloth of its own (client.doom.DoomCape), not the vanilla cape.
        add(Power.DOCTOR_DOOM,
                new Variant("doomsday", Power.DOCTOR_DOOM, Variant.suit("doctor_doom_doomsday"), null, false, 0x2BD957, 0xB8FFC8),
                // (3.38.2) The skin Yuval gave, its cape painted on it (tools/edit_given_skins.py)
                new Variant("comics", Power.DOCTOR_DOOM, Variant.suit("doctor_doom_comics"), null, false, 0x2BD957, 0xB8FFC8),
                own(Power.DOCTOR_DOOM));
        // The witches of his court (tools/doom/gen_witches.py): three dark sorceresses' suits, purple, green and orange,
        // each with the smooth black mask that shows no eyes (Sneak + use on the Dark Book takes it off: "_bare").
        add(Power.DOOM_WITCH,
                new Variant("purple", Power.DOOM_WITCH, Variant.suit("doom_witch_purple"), null, true, 0x7A2FD0, 0xC4FFD6),
                new Variant("green", Power.DOOM_WITCH, Variant.suit("doom_witch_green"), null, true, 0x2F9E4A, 0xC4FFD6),
                new Variant("orange", Power.DOOM_WITCH, Variant.suit("doom_witch_orange"), null, true, 0xE0761F, 0xC4FFD6),
                new Variant("purple_bare", Power.DOOM_WITCH, Variant.suit("doom_witch_purple_bare"), null, true, 0x7A2FD0, 0xC4FFD6),
                new Variant("green_bare", Power.DOOM_WITCH, Variant.suit("doom_witch_green_bare"), null, true, 0x2F9E4A, 0xC4FFD6),
                new Variant("orange_bare", Power.DOOM_WITCH, Variant.suit("doom_witch_orange_bare"), null, true, 0xE0761F, 0xC4FFD6),
                own(Power.DOOM_WITCH));
    }

    private static void fantasticFour() {
        // ===== the fantastic four (3.26) =====
        // Eilon's four Planet Minecraft skins of The Fantastic Four: First Steps (2025), as they are: the blue suits with
        // the white collars and the 4 on the chest; the Thing in his orange rock.
        add(Power.MISTER_FANTASTIC,
                new Variant("first_steps", Power.MISTER_FANTASTIC, Variant.suit("mister_fantastic_first_steps"), null, false, 0x2E6FD8, 0xDCEBFF),
                own(Power.MISTER_FANTASTIC));
        add(Power.INVISIBLE_WOMAN,
                new Variant("first_steps", Power.INVISIBLE_WOMAN, Variant.suit("invisible_woman_first_steps"), null, true, 0x7EC8FF, 0xE6F6FF),
                own(Power.INVISIBLE_WOMAN));
        add(Power.HUMAN_TORCH,
                new Variant("first_steps", Power.HUMAN_TORCH, Variant.suit("human_torch_first_steps"), null, false, 0xFF7A1A, 0xFFE15A),
                own(Power.HUMAN_TORCH));
        add(Power.THING,
                new Variant("first_steps", Power.THING, Variant.suit("thing_first_steps"), null, false, 0xD9832F, 0x3A8EE6),
                own(Power.THING));
    }

    private static void rogue() {
        // ===== rogue (3.23) =====
        // Eilon's two looks (tools/gen_rogue.py): the classic X-Men '97 green and yellow suit (the Planet Minecraft skin
        // "Rogue X-Men 97", as it is) and the films' black leather bodysuit with the X buckle, on the same face and hair.
        add(Power.ROGUE,
                new Variant("classic", Power.ROGUE, Variant.suit("rogue_classic"), null, true, 0x3E8E3A, 0xF2D13A),
                new Variant("film", Power.ROGUE, Variant.suit("rogue_film"), null, true, 0x2A2A30, 0xF2D13A),
                own(Power.ROGUE));
    }

    private static void nightcrawler() {
        // ===== nightcrawler (3.24) =====
        // Eilon's three looks (tools/gen_nightcrawler.py) on the head of the NameMC skin he sent (black hair, blue face,
        // yellow eyes): the 1975 comic suit (the skin itself), X2's tan coat and Apocalypse's combat leather. Every look,
        // the player's own skin too, gets the blue demon tail (NightcrawlerLayer).
        add(Power.NIGHTCRAWLER,
                new Variant("classic", Power.NIGHTCRAWLER, Variant.suit("nightcrawler_classic"), null, true, 0x0B4F6C, 0xFFD24A),
                new Variant("film", Power.NIGHTCRAWLER, Variant.suit("nightcrawler_film"), null, true, 0xB29D74, 0xFFD24A),
                new Variant("apocalypse", Power.NIGHTCRAWLER, Variant.suit("nightcrawler_apocalypse"), null, true, 0x23272E, 0xFFD24A),
                own(Power.NIGHTCRAWLER));
    }

    private static void beast() {
        // ===== beast (3.22) =====
        // Eilon's three looks (tools/gen_beast.py), one blue-furred body (the '97 skin from mcskincraft) in three suits.
        add(Power.BEAST,
                new Variant("classic", Power.BEAST, Variant.suit("beast_classic"), null, false, 0x2A5FD0, 0xA9C8FF),
                new Variant("film", Power.BEAST, Variant.suit("beast_film"), null, false, 0x2A5FD0, 0xF0B030),
                new Variant("lab", Power.BEAST, Variant.suit("beast_lab"), null, false, 0x2A5FD0, 0xEEF2F6),
                own(Power.BEAST));
    }

    private static void iceman() {
        // ===== iceman (3.21) =====
        // Eilon's two looks (tools/gen_iceman.py): the black leather suit of the X-Men films, and X-Men '97 (outofspace2's
        // skin, with the films' face put on it). Each has an ice form (the same name + "_ice", SuitSkins) made from the
        // '97 skin's ice.
        add(Power.ICEMAN,
                new Variant("film", Power.ICEMAN, Variant.suit("iceman_film"), null, false, 0x8FD3FF, 0xEAF8FF),
                new Variant("animated", Power.ICEMAN, Variant.suit("iceman_animated"), null, true, 0x7CC8FF, 0xF2FBFF),
                own(Power.ICEMAN));
    }

    private static void storm() {
        // ===== storm (3.20) =====
        // Eilon's four suits, each with its own lightning (our own drawings, tools/gen_storm.py): the comics' white suit with
        // gold trim and red X discs (yellow lightning), X-Men '97's white suit with black panels and a yellow outline (yellow
        // lightning), the film's black leather (blue lightning with a little white) and young Storm of X-Men: Apocalypse in
        // her silver armour (blue lightning with a little white).
        add(Power.STORM,
                new Variant("classic", Power.STORM, Variant.suit("storm_classic"), Variant.suit("storm_classic_cape"), true, 0xFFD83A, 0xFFF6C4),
                new Variant("animated", Power.STORM, Variant.suit("storm_animated"), Variant.suit("storm_animated_cape"), true, 0xFFE21F, 0xFFF8B0),
                new Variant("film", Power.STORM, Variant.suit("storm_film"), Variant.suit("storm_film_cape"), true, 0x5AA8FF, 0xEAF4FF),
                new Variant("apocalypse", Power.STORM, Variant.suit("storm_apocalypse"), null, true, 0x6FB6FF, 0xF2F8FF),
                own(Power.STORM));
    }

    private static void jim() {
        // ===== jim_hammond (3.17) =====
        // The white android suit of the comics (a 128 by 128 skin, with its long white cape), the classic red suit and the human
        // disguise. Each face is Vision's own face (his shape and shading) in the colours of that suit.
        add(Power.JIM_HAMMOND,
                new Variant("android", Power.JIM_HAMMOND, Variant.suit("jim_android"), Variant.suit("jim_android_cape"), false, 0xFF6A1F, 0xFFD27A),
                new Variant("classic", Power.JIM_HAMMOND, Variant.suit("jim_classic"), null, false, 0xFF5A14, 0xFFC04A),
                new Variant("human", Power.JIM_HAMMOND, Variant.suit("jim_human"), null, false, 0xC8841E, 0xF2D08A),
                own(Power.JIM_HAMMOND));
    }

    private static void add(Power power, Variant... variants) {
        BY_POWER.put(power, List.of(variants));
    }

    /** "Your own skin": the hero's powers and colours, the player's own look. */
    private static Variant own(Power power) {
        return new Variant("own", power, null, null, false, power.color, power.glow);
    }

    /** (3.17) The "own skin" look of any hero: his listed one, or the same look made for a hero that lists none. */
    public static Variant ownLook(Power power) {
        for (Variant v : of(power)) {
            if (v.ownSkin()) {
                return v;
            }
        }
        return OWN.get(power);
    }

    /**
     * (3.17) The look to DRAW: the player's own skin when he chose it (every hero, see {@link PowerData#ownSkin}), else the hero's
     * current look. What a look is for in the game (its colours, its armour, Banner the human) is always {@link #current}; the
     * costume (helmet, cowl, hat, visor, cape) follows this one, so with the own skin it is the own look's: none.
     */
    public static Variant drawn(PowerData data) {
        return data.ownSkin() ? ownLook(data.power()) : current(data);
    }

    /** The hero's looks, or an empty list if it has only its one suit. */
    public static List<Variant> of(Power power) {
        return BY_POWER.getOrDefault(power, List.of());
    }

    /** Whether the Change Look key does anything for this hero. */
    public static boolean hasChoice(Power power) {
        return of(power).size() > 1;
    }

    /** The look with this id, falling back to the hero's default look (or a plain one for heroes without looks). */
    public static Variant get(Power power, String id) {
        List<Variant> list = of(power);
        for (Variant v : list) {
            if (v.id().equals(id)) {
                return v;
            }
        }
        return list.isEmpty() ? plain(power) : list.get(0);
    }

    /** The look {@code step} places after (or, negative, before) {@code id} in the cycle. */
    public static Variant step(Power power, String id, int step) {
        List<Variant> list = of(power);
        if (list.isEmpty()) {
            return plain(power);
        }
        int index = list.indexOf(get(power, id));
        return list.get(Math.floorMod(index + step, list.size()));
    }

    /** The current look of a player's power data. */
    public static Variant current(PowerData data) {
        return get(data.power(), data.variant());
    }

    /** A single plain look per hero without looks (built up front: both the server and the client thread read it). */
    private static final Map<Power, Variant> PLAIN = new EnumMap<>(Power.class);

    static {
        for (Power power : Power.values()) {
            PLAIN.put(power, new Variant("default", power, null, null, false, power.color, power.glow));
        }
    }

    private static Variant plain(Power power) {
        return PLAIN.get(power);
    }

    /** The own-skin look of each hero (built up front, for the same reason as {@link #PLAIN}). */
    private static final Map<Power, Variant> OWN = new EnumMap<>(Power.class);

    static {
        for (Power power : Power.values()) {
            OWN.put(power, own(power));
        }
    }

    private Variants() {
    }
}
