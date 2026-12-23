package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The client side of Gambit (3.31), as a {@link HeroClient} plug-in: the arm held out while a thing charges in his hand, and
 * the flick of the throw. The energy round the thing is particles from the server ({@code GambitAbilities}), the thing in
 * flight its own entity ({@link ChargedItemRenderer}), and the staff an item like any weapon.
 */
public final class GambitClient implements HeroClient {
    @Override
    public Power power() {
        return Power.GAMBIT;
    }

    @Override
    public void registerGestures() {
        // Back over the shoulder in a tick, then flicked forward along the look with a turn of the body: short, so each card
        // of a volley has its own throw. (A positive x turns the arm backward, a negative forward.)
        Gestures.define(GestureId.GAMBIT_THROW)
                .key(0, AnimMath.Ease.S).m(-60, 0, 0).lean(0).twist(0)
                .key(1, AnimMath.Ease.O).m(-150, -10, 18).lean(-3).twist(-12)
                .key(3, AnimMath.Ease.I).m(-80, -18, -10).lean(6).twist(14)
                .key(8, AnimMath.Ease.S).m(0, 0, 0).lean(0).twist(0);
    }

    @Override
    @Nullable
    public GestureId liveGesture(Live live) {
        return live == Live.GAMBIT_THROWING ? GestureId.GAMBIT_THROW : null;
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        on[Stance.BEAM_HAND.ordinal()] = data.is(Live.GAMBIT_CHARGING);
    }
}
