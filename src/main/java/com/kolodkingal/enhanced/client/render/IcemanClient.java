package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * The client side of Iceman (3.21), as a {@link HeroClient} plug-in: his stances (the Freeze Ray holds both palms out along
 * the look, as Ultron fires; on the ice slide he rides it like a board, {@link IcemanPoses}, his body drawn down onto the
 * ice), the ice slide (while he "flies" and walks forward he slides along his look, up or down a stair of ice the server
 * builds under him, {@code IcemanFx.slide}), his thermal vision ({@code IcemanFx.thermalReveals}, registered with {@code
 * EntityGlow}) and, every tick, {@link IcemanFx}.
 */
public final class IcemanClient implements HeroClient {
    @Override
    public Power power() {
        return Power.ICEMAN;
    }

    @Override
    @org.jetbrains.annotations.Nullable
    public net.minecraft.network.chat.Component hudStatus(net.minecraft.client.player.LocalPlayer player, PowerData data, int ability, long now) {
        return IcemanFx.hudStatus(player, data, ability, now);
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        on[Stance.ULTRON_FIRE.ordinal()] = data.is(Live.ICEMAN_RAY);
        on[Stance.ICEMAN_SLIDE.ordinal()] = s.flyingEff && IcemanFx.sliding(p);
    }

    @Override
    public void ambient(PoseContext c) {
        IcemanPoses.ambient(c);
    }

    @Override
    public float lean(HeroAnimState st) {
        return IcemanPoses.LEAN * st.stance(Stance.ICEMAN_SLIDE);
    }

    @Override
    public float drop(HeroAnimState st) {
        float w = st.stance(Stance.ICEMAN_SLIDE);
        return w <= 0.001F ? 0.0F : w * (IcemanPoses.CROUCH + IcemanFx.slideGap(st.entityId));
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
