package com.kolodkingal.enhanced.client.world;

import net.minecraft.util.Mth;

/** The colours of the sky of a made universe (3.38) through its day: pure, from its maker's colour and the time. */
public final class MadeSky {
    private MadeSky() {
    }

    /** How much of the day there is at the time of day (0 noon, 0.5 midnight): 1 by day, 0 at night. */
    public static float day(float time) {
        return Mth.clamp(Mth.cos(time * Mth.TWO_PI) * 2.0F + 0.5F, 0.0F, 1.0F);
    }

    /** The sky overhead: the maker's colour by day, a dark shade of it at night. */
    public static int zenith(int sky, float day) {
        return scale(sky, 0.05F + 0.95F * day);
    }

    /** The sky at the horizon, and the air: paler by day. */
    public static int horizon(int sky, float day) {
        int pale = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int c = sky >> shift & 255;
            pale |= (c + (255 - c) * 35 / 100) << shift;
        }
        return scale(pale, 0.06F + 0.94F * day);
    }

    private static int scale(int rgb, float by) {
        int r = (int) ((rgb >> 16 & 255) * by);
        int g = (int) ((rgb >> 8 & 255) * by);
        int b = (int) ((rgb & 255) * by);
        return r << 16 | g << 8 | b;
    }
}
