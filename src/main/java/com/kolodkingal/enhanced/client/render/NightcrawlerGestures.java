package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.network.NightcrawlerFxPayload;
import org.jetbrains.annotations.Nullable;

import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.E;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.I;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.O;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.S;
import static com.kolodkingal.enhanced.client.render.Gestures.define;

/**
 * The keys of Nightcrawler's gestures (3.24): an acrobat's, low and quick, every landing on his heels with a hand to
 * the ground as the films show him coming out of his smoke. Pure data (no Minecraft client classes), so the game tests
 * can check it. The main arm's {@code +z} swings it outward; the off arm's signs are mirrored by hand.
 */
public final class NightcrawlerGestures {
    private static final float[] REST = {0, 0, 0};

    static void register() {
        // Out of the smoke: he lands low, crouched on his heels, the off hand flat to the ground and the main arm flung
        // out behind for balance, the head up and looking about; then he rises.
        define(GestureId.NC_BAMF)
                .key(0, O).m(-30, 0, 50).o(-40, 0, -30).drop(0.35F).lean(28).legs(-70, -40).head(-30, 0, 0)
                .key(4, S).m(20, 0, 62).o(-58, 0, -14).drop(0.42F).lean(34).legs(-78, -46).head(-34, 18, 0)
                .key(9, S).m(10, 0, 40).o(-40, 0, -18).drop(0.22F).lean(18).legs(-40, -24).head(-16, -10, 0)
                .key(14, S).m(REST).o(REST).drop(0).lean(0).legs(0, 0).head(0, 0, 0);
        // The first kick: the knee up, the foot driven out straight at the foe (tick 3), the arms thrown back.
        define(GestureId.NC_KICK)
                .key(0, S).m(REST).o(REST).legs(0, 0).lean(0)
                .key(2, O).m(-40, 0, 30).o(-40, 0, -30).legs(-110, 8).lean(-6)
                .key(3, I).m(30, 0, 40).o(30, 0, -40).legs(-92, 14).lean(-14)
                .key(6, S).m(20, 0, 34).o(20, 0, -34).legs(-80, 10).lean(-10)
                .key(10, S).m(REST).o(REST).legs(0, 0).lean(0);
        // The kick from behind: a whole turn on the standing leg, the heel lashed round level, the arms out wide.
        define(GestureId.NC_KICK_SPIN)
                .key(0, S).m(REST).o(REST).yaw(0).legs(0, 0).lean(0)
                .key(2, O).m(-20, 0, 70).o(-20, 0, -70).legs(-60, 6).lean(-4)
                .key(5, I).m(-10, 0, 80).o(-10, 0, -80).yaw(360).legs(-98, 10).lean(-12)
                .key(11, S).m(REST).o(REST).yaw(360).legs(0, 0).lean(0);
        // The lash over the shoulder: down into a crouch and leaning in as the tail comes over (tick 4), the arms out
        // low like a fencer's, the head down out of the tail's way.
        define(GestureId.NC_WHIP_OVER)
                .key(0, S).m(REST).o(REST).drop(0).lean(0).head(0, 0, 0).legs(0, 0)
                .key(2, O).m(-20, 0, 40).o(-20, 0, -40).drop(0.1F).lean(-12).head(-12, 0, 0).legs(-18, -6)
                .key(4, I).m(-56, 0, 46).o(-56, 0, -46).drop(0.28F).lean(30).head(14, 0, 0).legs(-46, -20)
                .key(8, S).m(-40, 0, 40).o(-40, 0, -40).drop(0.2F).lean(20).head(6, 0, 0).legs(-34, -14)
                .key(12, S).m(REST).o(REST).drop(0).lean(0).head(0, 0, 0).legs(0, 0);
        // The sweep from the side: the shoulders turn away and whip back as the hips swing the tail round.
        define(GestureId.NC_WHIP_SIDE)
                .key(0, S).m(REST).o(REST).twist(0).drop(0).lean(0)
                .key(2, O).m(-30, 0, 56).o(-20, 0, -30).twist(30).drop(0.12F).lean(6)
                .key(4, I).m(-20, 0, 30).o(-50, 0, -64).twist(-34).drop(0.2F).lean(12)
                .key(8, S).m(-16, 0, 28).o(-34, 0, -50).twist(-20).drop(0.12F).lean(8)
                .key(12, S).m(REST).o(REST).twist(0).drop(0).lean(0);
        // The weapon to the tail: the main hand reaches down behind the hip, lingers, and comes back.
        define(GestureId.NC_TAIL_ARM)
                .key(0, S).m(REST).head(0, 0, 0).twist(0)
                .key(4, O).m(40, -30, 26).head(14, 40, 0).twist(-18)
                .key(9, S).m(46, -34, 24).head(16, 44, 0).twist(-20)
                .key(14, S).m(REST).head(0, 0, 0).twist(0);
        // A place marked: down to a crouch and the hand laid flat on the ground, then up.
        define(GestureId.NC_MARK)
                .key(0, S).m(REST).o(REST).drop(0).lean(0).legs(0, 0).head(0, 0, 0)
                .key(5, O).m(-46, 0, 8).o(-20, 0, -24).drop(0.45F).lean(30).legs(-80, -50).head(20, 0, 0)
                .key(12, S).m(-50, 0, 8).o(-20, 0, -24).drop(0.45F).lean(32).legs(-80, -50).head(24, 0, 0)
                .key(18, S).m(REST).o(REST).drop(0).lean(0).legs(0, 0).head(0, 0, 0);
        // He grabs the people near him: both arms flung wide, then snatched in round them.
        define(GestureId.NC_GRAB)
                .key(0, S).m(REST).o(REST)
                .key(3, O).m(-80, 0, 80).o(-80, 0, -80)
                .key(6, E).m(-80, 30, 20).o(-80, -30, -20)
                .key(8, S).m(-70, 30, 10).o(-70, -30, -10);
    }

    /** The gesture a payload of his starts, or null. */
    @Nullable
    public static GestureId gestureOf(int kind, int arg) {
        return switch (kind) {
            case NightcrawlerFxPayload.BAMF -> GestureId.NC_BAMF;
            case NightcrawlerFxPayload.KICK -> arg == 2 ? GestureId.NC_KICK_SPIN : GestureId.NC_KICK;
            case NightcrawlerFxPayload.WHIP -> (arg & 1) == 0 ? GestureId.NC_WHIP_OVER : GestureId.NC_WHIP_SIDE;
            case NightcrawlerFxPayload.TAIL_ARM -> GestureId.NC_TAIL_ARM;
            case NightcrawlerFxPayload.MARK -> GestureId.NC_MARK;
            case NightcrawlerFxPayload.GRAB -> GestureId.NC_GRAB;
            default -> null;
        };
    }

    private NightcrawlerGestures() {
    }
}
