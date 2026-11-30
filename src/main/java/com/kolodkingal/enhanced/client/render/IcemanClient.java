package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * The client side of Iceman (3.21), as a {@link HeroClient} plug-in: his stance (the Freeze Ray holds both palms out along
 * the look, as Ultron fires), the ice slide (while he "flies" and walks forward he slides along his look, up or down a stair
 * of ice the server builds under him, {@code IcemanFx.slide}), his thermal vision ({@code IcemanFx.thermalReveals},
 * registered with {@code EntityGlow}) and, every tick, {@link IcemanFx}.
 */
public final class IcemanClient implements HeroClient {
    @Override
    public Power power() {
        return Power.ICEMAN;
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        on[Stance.ULTRON_FIRE.ordinal()] = data.is(Live.ICEMAN_RAY);
    }

    @Override
    public void aimed(PoseContext c) {
        UltronHeroPoses.aimed(c);
    }

    @Override
    public void tick(Minecraft mc) {
        IcemanFx.tick(mc);
        IcemanFx.slide(mc);
    }

    @Override
    public void clear() {
        IcemanFx.clear();
    }

    /** The ice slide's speed in blocks a tick, for this slide speed (a flight speed). */
    public static double slideBlocksPerTick(double slideSpeed, double scale) {
        return slideSpeed * 9.0 * (1.0 + Math.max(0.0, scale - 1.0) * 0.12);
    }
}
