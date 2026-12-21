package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * (3.28: his climb and his hold on a ceiling are {@link ClimbPoses}'; his Claw Dash is drawn here.)
 * How Beast acts his climb (3.23.1, Yuval: "a nice animation for the wall climb"): on a wall he climbs hand over hand, an
 * arm reaching high while the other pulls, his knees drawn up in turn and his head up to the top, leaning into the wall;
 * the pace follows how fast he goes up, and hanging still (Sneak) he only shifts his grip. Here, not in {@link
 * BeastClient}: the server loads that one.
 */
final class BeastActing {
    private BeastActing() {
    }

    static void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on) {
        // (3.28: the climb and the ceiling are ClimbPoses', in his own style)
        ClimbPoses.stanceTargets(s, p, data, on);
        on[Stance.BEAST_DASH.ordinal()] = dashing(p);
    }

    /** (3.28) His Claw Dash, seen by any client: he races along the ground faster than anyone runs. */
    static boolean dashing(AbstractClientPlayer p) {
        return Math.hypot(p.getX() - p.xOld, p.getZ() - p.zOld) > DASH_SEEN && !p.isPassenger() && !p.isFallFlying();
    }

    /** Blocks a tick: his dash goes 1.25, his sprint not half of that. */
    static final double DASH_SEEN = 0.7;

    static void advance(HeroAnimState s, AbstractClientPlayer p, float dt, boolean snap) {
        ClimbPoses.advance(s, p, dt, snap, ClimbPoses.Style.BEAST);
    }

    static void aimed(PoseContext c) {
        ClimbPoses.aimed(c, ClimbPoses.Style.BEAST);
        float w = c.st.stance(Stance.BEAST_DASH);
        if (w > 0.001F) {
            // Low and forward, the arms swept back with the claws out, the legs in a long stride, the head up at the prey.
            float stride = Mth.sin(c.age * 1.1F);
            c.arm(true, 55.0F, 0, 28.0F, w);
            c.arm(false, 55.0F, 0, -28.0F, w);
            c.leg(true, -35.0F * stride, 4, w);
            c.leg(false, 35.0F * stride, -4, w);
            c.head(-30.0F, 0, 0, w);
            c.occupy(true, w);
            c.occupy(false, w);
        }
    }

    /** Close to the wall; low in the dash. */
    static float lean(HeroAnimState st) {
        return ClimbPoses.lean(st, ClimbPoses.Style.BEAST) + 32.0F * st.stance(Stance.BEAST_DASH);
    }

    static float drop(HeroAnimState st) {
        return 0.12F * st.stance(Stance.BEAST_DASH);
    }

    static void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        ClimbPoses.firstPerson(s, player, main, off);
    }

    /** His pounce is Wolverine's leap: the same dust at his feet. */
    static void gestureStarted(AbstractClientPlayer player, HeroAnimState state, GestureId id, float param) {
        WolverineActing.gestureStarted(player, state, id, param);
    }
}
