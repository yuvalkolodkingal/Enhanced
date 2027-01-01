package com.kolodkingal.enhanced.hologram;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The ready-made symbols a hologram can show (3.46): the teams and organisations of the Marvel Cinematic Universe, great and
 * small. Each is a drawing, {@code assets/enhanced/hologram_symbols/<id>.svg}, which {@link SvgPixels} turns into pixels as
 * it does a player's own; {@code tools/gen_hologram_symbols.py} makes the drawings, their names and this list.
 */
public final class HologramSymbols {
    public static final List<String> ALL = List.of(
            "avengers", "new_avengers", "young_avengers", "thunderbolts", "revengers", "guardians",
            "guardians_multiverse", "fantastic_four", "x_men", "defenders", "eternals", "illuminati", "midnight_sons",
            "howling_commandos", "dora_milaje", "valkyrie", "warriors_three", "asgard", "einherjar",
            "masters_mystic_arts", "x_con", "shield", "sword", "hydra", "strike", "ssr", "damage_control", "nova_corps",
            "tva", "grc", "world_security_council", "socc", "wakanda", "war_dogs", "talokan", "oxe", "stark_industries",
            "hammer_industries", "pym", "aim", "roxxon", "daily_bugle", "whih", "feast", "glkh", "bestman_salvage",
            "tivan_group", "fisk", "ten_rings", "flag_smashers", "the_hand", "power_broker", "ravagers", "red_room",
            "black_order", "starforce", "skrulls", "council_of_kangs", "intelligencia", "marauders", "wrecking_crew",
            "tracksuit_mafia", "zealots", "red_daggers", "clandestines", "serpent_society", "salem_coven", "latveria",
            "ultron", "celestials", "ennead", "omnipotence_city");
    /** How many pixels a side the symbols are drawn with. */
    public static final int SIDE = 48;

    public static Component name(String id) {
        return Component.translatable("hologram.enhanced.symbol." + id);
    }

    private HologramSymbols() {
    }
}
