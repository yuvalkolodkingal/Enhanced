package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;

/**
 * The client side of Rogue (3.23), as a {@link HeroClient} plug-in. She needs nothing of her own: her touch's glow is
 * particles from the server, and with a power on her keys the HUD shows that hero's ({@code Demiurge.keysOf}).
 */
public final class RogueClient implements HeroClient {
    @Override
    public Power power() {
        return Power.ROGUE;
    }
}
