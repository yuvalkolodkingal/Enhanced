package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;

/** The client side of Mystique (3.32): nothing of its own, her shapes are drawn by {@code client.Shapeshifts} as Loki's are. */
public final class MystiqueClient implements HeroClient {
    @Override
    public Power power() {
        return Power.MYSTIQUE;
    }
}
