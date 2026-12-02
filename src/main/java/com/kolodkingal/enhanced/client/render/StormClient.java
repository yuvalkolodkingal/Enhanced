package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * The client side of Storm (3.20), as a {@link HeroClient} plug-in: her stances (the Lightning Blast holds both palms out
 * along the look, as Ultron fires; calling the Superstorm flings both arms wide and up, as Apocalypse raises his
 * Sandstorm) and, every tick, the clouds and rain of her Superstorm ({@link StormFx}). She flies as Vision does.
 */
public final class StormClient implements HeroClient {
    @Override
    public Power power() {
        return Power.STORM;
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        on[Stance.ULTRON_FIRE.ordinal()] = data.is(Live.STORM_BLAST);
        on[Stance.APOC_STORM.ordinal()] = data.is(Live.STORM_CALLING);
    }

    @Override
    public void aimed(PoseContext c) {
        UltronHeroPoses.aimed(c);
        ApocalypseActing.aimed(c);
    }

    @Override
    public void tick(Minecraft mc) {
        StormFx.tick(mc);
    }

    @Override
    public void clear() {
        StormFx.clear();
    }
}
