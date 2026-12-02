package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;

/**
 * The client side of Beast (3.22), as a {@link HeroClient} plug-in. He needs little of his own: his climb is moved by
 * his own client from the shared player tick ({@code BeastAbilities.climb}), and his nose's glow is the Sniff's
 * ({@code ScentView}).
 */
public final class BeastClient implements HeroClient {
    @Override
    public Power power() {
        return Power.BEAST;
    }
}
