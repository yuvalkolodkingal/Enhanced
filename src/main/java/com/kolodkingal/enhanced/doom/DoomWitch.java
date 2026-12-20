package com.kolodkingal.enhanced.doom;

import net.minecraft.server.level.ServerPlayer;

/**
 * A player who is one of Doctor Doom's witches (Power.DOOM_WITCH, 3.29), given by his Dark Book. Her looks are the three
 * witches' suits, each with the black eyeless mask on or off: variants {@code purple}, {@code green}, {@code orange}
 * (mask on) and {@code purple_bare}, {@code green_bare}, {@code orange_bare} (mask off).
 *
 * <p>SKELETON: the Doom-hero lane fills these in; the court lane (the Dark Book: Sneak + use puts the mask on or off)
 * calls them.
 */
public final class DoomWitch {
    public static final String[] SUITS = {"purple", "green", "orange"};

    private DoomWitch() {
    }

    /** Whether she wears the mask now. */
    public static boolean masked(ServerPlayer player) {
        return false;
    }

    /** Puts her mask on or takes it off (her look changes between her suit's two variants). */
    public static void setMask(ServerPlayer player, boolean on) {
    }
}
