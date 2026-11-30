package com.kolodkingal.enhanced.client.render;

import net.minecraft.util.Mth;

/**
 * The pose of Iceman's ice slide (3.21.1, {@link Stance#ICEMAN_SLIDE}): he rides his stair of ice as on a board, side-on, the
 * front leg forward and the back leg behind, the arms out for balance, crouched a little, swaying as he goes. While he
 * slides his body is drawn down onto the ice ({@link IcemanFx#slideGap}), so his feet are on it and not over it.
 */
final class IcemanPoses {
    /** The crouch of the slide (blocks). */
    static final float CROUCH = 0.08F;
    /** How far forward he leans into the slide (degrees). */
    static final float LEAN = 8.0F;

    private IcemanPoses() {
    }

    static void ambient(PoseContext c) {
        float w = c.st.stance(Stance.ICEMAN_SLIDE);
        if (w <= 0.001F) {
            return;
        }
        float sway = 3.0F * Mth.sin(c.age * 0.18F);
        // the front leg forward, the back one behind, a little apart: a board's stance
        c.leg(true, -30.0F + sway, 6.0F, w);
        c.leg(false, 24.0F - sway, -7.0F, w);
        // the arms out for balance, the front one a little forward
        c.arm(true, -25.0F - sway, 0.0F, 58.0F, w);
        c.arm(false, 15.0F + sway, 0.0F, -62.0F, w);
        // side-on to where he goes
        c.twist(22.0F, w);
    }
}
