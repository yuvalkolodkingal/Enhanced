package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;

/**
 * (3.40) The Sentry's Matter Manipulation, on Y: Billy's Build Magic at half of its strength ({@code Limits.of}: the meter, how
 * fast it fills, the reach, the sizes, the brush, the counts), whose ranks come sooner ({@link #PRACTICE}). It is his own power
 * over matter and no witchcraft: gold, with ranks of its own names, and no help from the Scarlet Witch. While the Void has him
 * there is none of it. What Build Magic never copies ({@code OneOfAKind}) this does not either: it is the same code.
 */
public final class SentryMatter {
    /** The share of Billy's strength at the same rank. */
    public static final double STRENGTH = 0.5;
    /**
     * The share of Billy's practice each rank needs. His meter gives half as many blocks in the same time, so a half would take
     * him just as long as Billy: with a quarter he learns twice as fast.
     */
    public static final double PRACTICE = 0.25;

    /** Whether this hero's Build Magic is Matter Manipulation: the Sentry, or a custom hero with it. */
    public static boolean builds(PowerData data) {
        return data.power() == Power.SENTRY || data.power() == Power.CUSTOM && data.has(HeroAbility.SENTRY_MATTER);
    }

    private SentryMatter() {
    }
}
