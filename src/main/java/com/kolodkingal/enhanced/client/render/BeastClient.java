package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The client side of Beast (3.22), as a {@link HeroClient} plug-in. His climb is moved by his own client from the shared
 * player tick ({@code BeastAbilities.climb}), and his nose's glow is the Sniff's ({@code ScentView}).
 *
 * <p>3.23.1 (Yuval: "a nice animation for the wall climb"): on a wall he climbs hand over hand, an arm reaching high
 * while the other pulls, his knees drawn up in turn and his head up to the top, his body close to the wall; the pace
 * follows how fast he goes up, and hanging still (Sneak) he only shifts his grip. His pounce is Wolverine's leap, so it
 * plays Wolverine's crouch, flight and strike (their payloads name him) and kicks up the same dust; his Sniff lifts his
 * head as Wolverine's does.
 *
 * <p>The plug-in is built when {@link HeroClients} loads, which the game tests do on a server: nothing here names a
 * client class except in a signature of {@link HeroClient}.
 */
public final class BeastClient implements HeroClient {
    @Override
    public Power power() {
        return Power.BEAST;
    }

    // ---- the climb ----

    @Override
    public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
        // (in a class of the client's own: the game tests load this plug-in on a server)
        BeastActing.stanceTargets(s, p, data, on);
    }

    @Override
    public void aimed(PoseContext c) {
        BeastActing.aimed(c);
    }

    @Override
    public float lean(HeroAnimState st) {
        return BeastActing.lean(st);
    }

    @Override
    public float drop(HeroAnimState st) {
        return BeastActing.drop(st);
    }

    @Override
    public void advance(HeroAnimState s, AbstractClientPlayer p, float dt, boolean snap) {
        BeastActing.advance(s, p, dt, snap);
    }

    @Override
    public void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        BeastActing.firstPerson(s, player, main, off);
    }

    // ---- the pounce and the sniff (Wolverine's gestures, started by their payloads) ----

    @Override
    @Nullable
    public GestureId liveGesture(Live live) {
        return live == Live.BEAST_POUNCING ? GestureId.WOLVERINE_POUNCE_CROUCH : null;
    }

    @Override
    public boolean startedElsewhere(GestureId id) {
        return id.name().startsWith("WOLVERINE_");
    }

    @Override
    public void gestureStarted(AbstractClientPlayer player, HeroAnimState state, GestureId id, float param) {
        BeastActing.gestureStarted(player, state, id, param);
    }
}
