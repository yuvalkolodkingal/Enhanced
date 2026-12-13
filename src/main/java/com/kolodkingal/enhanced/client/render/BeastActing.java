package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.beast.BeastAbilities;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * How Beast acts his climb (3.23.1, Yuval: "a nice animation for the wall climb"): on a wall he climbs hand over hand, an
 * arm reaching high while the other pulls, his knees drawn up in turn and his head up to the top, leaning into the wall;
 * the pace follows how fast he goes up, and hanging still (Sneak) he only shifts his grip. Here, not in {@link
 * BeastClient}: the server loads that one.
 */
final class BeastActing {
    private BeastActing() {
    }

    static void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on) {
        on[Stance.WOLVERINE_CLIMBING.ordinal()] = !s.onGround && BeastAbilities.climbs(p, data) && BeastAbilities.wall(p) != null;
    }

    /** How fast his climbing stroke goes: quick going up, a slow shift of the grip hanging still. */
    private static float pace(double up) {
        return up > 0.02 ? 0.55F : 0.12F;
    }

    static void aimed(PoseContext c) {
        float w = c.st.stance(Stance.WOLVERINE_CLIMBING);
        if (w <= 0.001F) {
            return;
        }
        double up = c.player == null ? 0.0 : c.player.getY() - c.player.yo;
        float k = Mth.sin(c.age * pace(up));
        // (the arm reaching up stretches high and a little out; the one pulling comes down to the shoulder)
        c.arm(true, -150.0F - 35.0F * k, 0, 14.0F + 6.0F * k, w);
        c.arm(false, -150.0F + 35.0F * k, 0, -14.0F + 6.0F * k, w);
        // (the knee on the side of the lower hand comes up to push)
        c.leg(true, -40.0F + 30.0F * k, 6, w);
        c.leg(false, -40.0F - 30.0F * k, -6, w);
        c.head(-25.0F, 0, 0, w);
        c.occupy(true, w);
        c.occupy(false, w);
    }

    /** Close to the wall: a little forward. */
    static float lean(HeroAnimState st) {
        return 12.0F * st.stance(Stance.WOLVERINE_CLIMBING);
    }

    static void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        float w = s.stance(Stance.WOLVERINE_CLIMBING);
        if (w > 0.001F) {
            float k = Mth.sin((float) s.time * pace(player.getY() - player.yo));
            main.add(w, 0.0F, 0.45F + 0.18F * k, -0.05F, -65, 0, 0);
            off.add(w, 0.0F, 0.45F - 0.18F * k, -0.05F, -65, 0, 0);
        }
    }

    /** His pounce is Wolverine's leap: the same dust at his feet. */
    static void gestureStarted(AbstractClientPlayer player, HeroAnimState state, GestureId id, float param) {
        WolverineActing.gestureStarted(player, state, id, param);
    }
}
