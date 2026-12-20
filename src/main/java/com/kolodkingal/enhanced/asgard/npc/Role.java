package com.kolodkingal.enhanced.asgard.npc;

import com.kolodkingal.enhanced.power.Power;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The roles of the Asgardians (3.5), the one entity {@code enhanced:asgardian}: the eight named gods and warriors (one
 * each in the city, the "fixtures"), the Einherjar guards and the citizens. Saved by name: append only. 3.7: the three
 * of Agatha's Cottage ({@link #cottage()}: Agatha, her son Nicky and Rio Vidal), of the second entity type {@code
 * enhanced:cottage_resident}.
 *
 * <p>Each role carries what makes it itself on the server: its health, armour and blow, its size (Volstagg is big), the
 * colour of its name on the talk screen, the pitch of its murmur, whether it fights beside the players, whether it trades,
 * and how many skins it has (Einherjar 4, citizens 8, every named one 1).
 */
public enum Role {
    HEIMDALL(60, 8, 9, 1.0F, 0xFFD36B, Voice.LOW, true, false, 1, false),
    ODIN(80, 10, 9, 1.0F, 0xFFE9B0, Voice.LOW, false, false, 1, false),
    FRIGGA(40, 4, 6, 1.0F, 0xF3E3B6, Voice.HIGH, false, false, 1, true),
    SIF(40, 8, 8, 1.0F, 0xC9D3E0, Voice.HIGH, true, true, 1, true),
    VALKYRIE(40, 8, 8, 1.0F, 0x8FC8FF, Voice.HIGH, true, true, 1, true),
    VOLSTAGG(60, 7, 8, 1.15F, 0xE0784A, Voice.LOW, true, true, 1, false),
    FANDRAL(40, 6, 7, 1.0F, 0x9AD86E, Voice.MID, true, false, 1, false),
    HOGUN(40, 7, 8, 1.0F, 0x9FB3D9, Voice.LOW, true, false, 1, false),
    EINHERJAR(30, 6, 6, 1.0F, 0xE8C26A, Voice.MID, true, false, 4, false),
    CITIZEN(30, 0, 2, 1.0F, 0xE6D8B8, Voice.MID, false, false, 8, false),
    // 3.7: the family of Agatha's Cottage (the entity enhanced:cottage_resident, the same class; lane L6). Appended:
    // the roles above keep their ordinals.
    AGATHA(30, 2, 2, 1.0F, 0x9A3FE0, Voice.HIGH, false, true, 1, true),
    NICKY(20, 0, 1, 0.75F, 0x7FD8B8, Voice.HIGH, false, false, 1, false),
    RIO(30, 2, 2, 1.0F, 0x4FA35A, Voice.MID, false, true, 1, true),
    // 3.19.1: the people of the What If universes (WhatIfPeople): Hydra's citizens, and the last survivors of the
    // zombies, the Gamma Bomb and Ultron. Appended. Each skin is a person of his own (a name, a face, his own words):
    // 8 citizens; survivors 0-7 of 2149, 8-15 of the Gamma Bomb's world, 16-19 of Ultron's.
    HYDRA_CITIZEN(20, 0, 1, 1.0F, 0xB8B0A4, Voice.MID, false, false, 8, false),
    SURVIVOR(24, 1, 2, 1.0F, 0xD9A65A, Voice.MID, false, false, 20, false),
    // 3.25.0: the old Professor X in his wheelchair in the study of the Mutant School (school.XavierQuest), who asks a
    // player to be the X-Men's scientist and makes him Beast. Appended. He never leaves his chair.
    XAVIER(40, 0, 1, 1.0F, 0x8FA6FF, Voice.LOW, false, false, 1, false),
    // 3.26: the Fantastic Four at home in the Baxter Building of Earth-828 (fantastic.world.FantasticWorld): Reed in his
    // laboratory, Sue, Johnny and Ben in their home; and the people of Earth-828's city of the future. Appended.
    REED(40, 2, 3, 1.0F, 0x4A8BF0, Voice.MID, false, false, 1, false),
    SUE(40, 2, 3, 1.0F, 0x8FD0FF, Voice.HIGH, false, false, 1, true),
    JOHNNY(40, 2, 4, 1.0F, 0xFF8A2A, Voice.MID, false, false, 1, false),
    BEN(80, 16, 9, 1.4F, 0xE08A3A, Voice.LOW, false, false, 1, false),
    FUTURE_CITIZEN(20, 0, 1, 1.0F, 0xB9E4F2, Voice.MID, false, false, 8, false),
    // 3.26.3 (Eilon): H.E.R.B.I.E., the Fantastic Four's robot, in their home: he heats a meal and brings it. Appended.
    HERBIE(30, 4, 1, 0.9F, 0x5FC8FF, Voice.HIGH, false, false, 1, false),
    // 3.29: the people of Latveria (latveria.LatveriaWorld): its townsfolk in their winter coats (each a person of his
    // own, afraid of Doom and full of his praise), the keepers of its market's food stalls (they trade), and Doom's
    // iron guards, the Doombots, who stand at their posts. Appended.
    LATVERIAN(20, 0, 1, 1.0F, 0xC8D9C0, Voice.MID, false, false, 10, false),
    LATVERIAN_VENDOR(20, 0, 1, 1.0F, 0xE6C98F, Voice.MID, false, true, 4, false),
    DOOMBOT(80, 18, 8, 1.1F, 0x8FB89A, Voice.LOW, false, false, 1, false),
    // 3.29: Doctor Doom on his throne in Latveria (latveria.court): the entity enhanced:doctor_doom_boss, not an
    // Asgardian; the role is his name, his colour and his words on the talk screen. Appended.
    DOCTOR_DOOM(500, 20, 10, 1.0F, 0x2BD957, Voice.LOW, false, false, 1, false);

    /** The pitch of a role's murmur ({@code npc_talk_low|mid|high}). */
    public enum Voice { LOW, MID, HIGH }

    private final double health;
    private final double armor;
    private final double damage;
    private final float scale;
    private final int color;
    private final Voice voice;
    private final boolean warrior;
    private final boolean trader;
    private final int skins;
    private final boolean slim;

    Role(double health, double armor, double damage, float scale, int color, Voice voice, boolean warrior, boolean trader,
         int skins, boolean slim) {
        this.health = health;
        this.armor = armor;
        this.damage = damage;
        this.scale = scale;
        this.color = color;
        this.voice = voice;
        this.warrior = warrior;
        this.trader = trader;
        this.skins = skins;
        this.slim = slim;
    }

    /** Whether there is exactly one of this role in the city (the eight named ones). */
    public boolean named() {
        return this != EINHERJAR && this != CITIZEN && !whatIf();
    }

    /** The id in lang keys and slots: {@code heimdall}, {@code einherjar}... */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The lang key of a What If person's own name (3.19.1): {@code entity.enhanced.asgardian.<role>.<variant>}; each
     * skin of those roles is one person.
     */
    public String personaKey(int variant) {
        return nameKey() + "." + Math.floorMod(variant, skins);
    }

    /** The lang key of the role's name: {@code entity.enhanced.asgardian.<role>}. */
    public String nameKey() {
        return "entity.enhanced.asgardian." + id();
    }

    public double health() {
        return health;
    }

    public double armor() {
        return armor;
    }

    public double damage() {
        return damage;
    }

    /** The size of the role's body (1 = a player's). */
    public float scale() {
        return scale;
    }

    /** The colour of the role's name. */
    public int color() {
        return color;
    }

    public Voice voice() {
        return voice;
    }

    /** The voice of a skin variant: the citizens who are women (odd variants) hum high. */
    public Voice voice(int variant) {
        return (this == CITIZEN || whatIf()) && variant % 2 == 1 ? Voice.HIGH : voice;
    }

    /**
     * Whether the role fights Hela's army beside the players ({@code DefendAsgardGoal}): Heimdall, Sif, Valkyrie, the
     * Warriors Three and the Einherjar. Odin, Frigga and the citizens do not (the citizens flee).
     */
    public boolean warrior() {
        return warrior;
    }

    /** Whether the role trades through the vanilla merchant screen (Sif, Valkyrie, Volstagg). */
    public boolean trader() {
        return trader;
    }

    /** How many skins the role has ({@code variant} is below this). */
    public int skins() {
        return skins;
    }

    /** Whether this role's skin {@code variant} has slim (3-pixel) arms: Frigga, Sif, Valkyrie and the odd citizens. */
    public boolean slim(int variant) {
        return this == CITIZEN ? variant % 2 == 1 : slim;
    }

    /**
     * The playable hero this role is (3.5.1): Heimdall and Odin are both, else null. There is one of each character: while
     * a player is the role's hero, the role's Asgardian {@link #yieldsToHero() yields} to him.
     */
    @Nullable
    public Power hero() {
        return switch (this) {
            case HEIMDALL -> Power.HEIMDALL;
            case ODIN -> Power.ODIN;
            // (3.7: the cottage's Agatha is away while a player is Agatha.)
            case AGATHA -> Power.AGATHA;
            default -> null;
        };
    }

    /**
     * Whether the role's Asgardian leaves the city while any player online is its {@link #hero()} (the keeper sends him
     * away in a gold shimmer and brings him back when nobody is): every role with a hero but Heimdall, who stays and hands
     * his post to the player for a while instead.
     */
    public boolean yieldsToHero() {
        return hero() != null && this != HEIMDALL;
    }

    /** Whether the role lives in Agatha's Cottage (3.7: Agatha, Nicky, Rio), not in Asgard. */
    public boolean cottage() {
        return this == AGATHA || this == NICKY || this == RIO;
    }

    /** Whether the role is the old Professor X of the Mutant School's study (3.25.0), who stays in his wheelchair. */
    public boolean seatedInChair() {
        return this == XAVIER;
    }

    /**
     * Whether the role lives in a What If universe (3.19.1: Hydra's citizens, the survivors; 3.26: Earth-828's people;
     * 3.29: Latveria's townsfolk and stall keepers), not in Asgard: each skin is a person with a name of his own.
     */
    public boolean whatIf() {
        return this == HYDRA_CITIZEN || this == SURVIVOR || this == FUTURE_CITIZEN || this == LATVERIAN || this == LATVERIAN_VENDOR;
    }

    /** Whether the role keeps one place in Latveria (3.29): a stall's keeper behind his counter, a Doombot at his post. */
    public boolean latverianPost() {
        return this == LATVERIAN_VENDOR || this == DOOMBOT;
    }

    /** Whether the role is one of the Fantastic Four at home in the Baxter Building (3.26), who keep to their places. */
    public boolean fantastic() {
        return this == REED || this == SUE || this == JOHNNY || this == BEN || this == HERBIE;
    }

    /** The Warriors Three. */
    public boolean warriorsThree() {
        return this == VOLSTAGG || this == FANDRAL || this == HOGUN;
    }

    /** The role saved under {@code name}, or CITIZEN for an unknown name. */
    public static Role byName(String name) {
        for (Role role : values()) {
            if (role.name().equals(name)) {
                return role;
            }
        }
        return CITIZEN;
    }
}
