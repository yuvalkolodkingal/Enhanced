package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The client side of Shang-Chi (3.36), as a {@link HeroClient} plug-in: his gestures ({@link ShangChiGestures}), the stances
 * of the shield and the vortex, his hands in first person and what the HUD says of each power ({@link ShangChiActing}). The
 * rings themselves are {@link ShangChiRingsLayer}'s (on his arms) and {@link ShangChiFx}'s (away from them).
 *
 * <p>The plug-in is built when {@link HeroClients} loads, which the game tests do on a server: nothing here names a client
 * class except in a signature of {@link HeroClient}.
 */
public final class ShangChiClient implements HeroClient {
    @Override
    public Power power() {
        return Power.SHANG_CHI;
    }

    @Override
    @Nullable
    public Component hudStatus(LocalPlayer player, PowerData data, int ability, long now) {
        return ShangChiActing.hudStatus(player, data, ability, now);
    }

    @Override
    public void registerGestures() {
        ShangChiGestures.register();
    }

    @Override
    public boolean startedElsewhere(GestureId id) {
        // (every gesture of his is started by a payload of the Rings, which names him)
        return id.name().startsWith("SC_");
    }

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        ShangChiActing.stanceTargets(p, on);
    }

    @Override
    public void aimed(PoseContext c) {
        ShangChiActing.aimed(c);
    }

    @Override
    public float lean(HeroAnimState st) {
        return 6.0F * st.stance(Stance.SHANG_SHIELD);
    }

    @Override
    public float drop(HeroAnimState st) {
        return 0.08F * st.stance(Stance.SHANG_SHIELD) + 0.12F * st.stance(Stance.SHANG_VORTEX);
    }

    @Override
    public void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        ShangChiActing.firstPerson(s, player, main, off);
    }

    @Override
    public void tick(Minecraft mc) {
        ShangChiActing.tick(mc);
    }

    @Override
    public void clear() {
        ShangChiActing.clear();
    }
}
