package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.network.RingsFxPayload;
import org.jetbrains.annotations.Nullable;

import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.I;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.O;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.S;
import static com.kolodkingal.enhanced.client.render.Gestures.define;

/**
 * The keys of Shang-Chi's gestures (3.36): round, flowing arms that end in a sharp strike, as in his film. Pure data (no
 * Minecraft client classes), so the game tests can check it. The main arm's {@code +z} swings it outward; the off arm's
 * signs are mirrored by hand.
 */
public final class ShangChiGestures {
    private static final float[] REST = {0, 0, 0};

    static void register() {
        // The Ring Shot: both arms drawn back beside the ribs, then both palms thrust out as the rings leave them.
        define(GestureId.SC_SHOT)
                .key(0, S).m(-30, 0, 20).o(-30, 0, -20).lean(0)
                .key(1, O).m(-20, 20, 34).o(-20, -20, -34).lean(-6)
                .key(3, I).m(-90, -6, 0).o(-90, 6, 0).lean(10)
                .key(6, S).m(-88, -4, 4).o(-88, 4, -4).lean(8)
                .key(10, S).m(REST).o(REST).lean(0);
        // The ringed fist: chambered at the hip, then driven out with the whole turn of the waist.
        define(GestureId.SC_PUNCH)
                .key(0, S).m(10, 0, 14).o(-70, 20, 0).twist(0).lean(0)
                .key(1, O).m(30, 0, 18).o(-80, 24, 0).twist(-24).lean(-4)
                .key(3, I).m(-92, -10, 0).o(20, 0, -16).twist(38).lean(14)
                .key(5, S).m(-90, -8, 0).o(18, 0, -16).twist(32).lean(12)
                .key(9, S).m(REST).o(REST).twist(0).lean(0);
        // The Ring Whip: the arm swept out behind him, round over the shoulder, and cracked across (tick 5).
        define(GestureId.SC_WHIP)
                .key(0, S).m(-30, 0, 60).o(-20, 0, -30).twist(0).lean(0)
                .key(2, O).m(-100, 20, 60).o(-60, 10, -20).twist(-34).lean(-6)
                .key(5, I).m(-84, -44, 0).o(20, 0, -44).twist(38).lean(14)
                .key(9, S).m(-60, -50, 0).o(10, 0, -36).twist(28).lean(8)
                .key(14, S).m(REST).o(REST).twist(0).lean(0);
        // What the whip holds is swung round and let go.
        define(GestureId.SC_HURL)
                .key(0, S).m(-90, 0, 0).o(-60, 0, 0).twist(0).lean(0)
                .key(2, O).m(-110, 30, 50).o(-80, 40, 0).twist(-40).lean(-8)
                .key(6, I).m(-80, -40, 0).o(-20, 0, -50).twist(42).lean(16)
                .key(12, S).m(REST).o(REST).twist(0).lean(0);
        // The Energy Vortex begins: both arms rise in a wide circle and send all ten rings away.
        define(GestureId.SC_LAUNCH)
                .key(0, S).m(-20, 0, 30).o(-20, 0, -30).lean(0)
                .key(4, O).m(-150, 0, 40).o(-150, 0, -40).lean(-10)
                .key(7, I).m(-90, -6, 0).o(-90, 6, 0).lean(12)
                .key(10, S).m(-88, -4, 6).o(-88, 4, -6).lean(8);
        // He closes his fists and pulls the vortex in to his chest (tick 5); it goes off, and his arms open slowly.
        define(GestureId.SC_CRUSH)
                .key(0, S).m(-88, 24, 10).o(-88, -24, -10).lean(6).drop(0).head(0, 0, 0)
                .key(5, I).m(-56, -52, 0).o(-56, 52, 0).lean(12).drop(0.12F).head(8, 0, 0)
                .key(7, S).m(-54, -54, 0).o(-54, 54, 0).lean(14).drop(0.14F).head(8, 0, 0)
                .key(10, O).m(-30, 0, 50).o(-30, 0, -50).lean(-6).drop(0.04F).head(-6, 0, 0)
                .key(20, S).m(REST).o(REST).lean(0).drop(0).head(0, 0, 0);
        // A leap off a ring in the air: the arms swept down, one knee drawn up.
        define(GestureId.SC_LEAP)
                .key(0, S).m(REST).o(REST).legs(0, 0)
                .key(2, O).m(20, 0, 40).o(20, 0, -40).legs(-70, 14)
                .key(5, S).m(-10, 0, 54).o(-10, 0, -54).legs(-50, 20)
                .key(9, S).m(REST).o(REST).legs(0, 0);
    }

    /** The gesture a moment of the Rings starts, or null. */
    @Nullable
    public static GestureId gestureOf(int kind) {
        return switch (kind) {
            case RingsFxPayload.THROW -> GestureId.SC_SHOT;
            case RingsFxPayload.PUNCH -> GestureId.SC_PUNCH;
            case RingsFxPayload.HURL -> GestureId.SC_HURL;
            case RingsFxPayload.LEAP -> GestureId.SC_LEAP;
            default -> null;
        };
    }

    private ShangChiGestures() {
    }
}
