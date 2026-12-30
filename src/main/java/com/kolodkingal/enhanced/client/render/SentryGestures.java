package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.network.SentryFxPayload;
import org.jetbrains.annotations.Nullable;

import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.I;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.O;
import static com.kolodkingal.enhanced.client.render.AnimMath.Ease.S;
import static com.kolodkingal.enhanced.client.render.Gestures.define;

/**
 * The keys of the Sentry's gestures (3.37). Pure data (no Minecraft client classes), so the game tests can check it. The main
 * arm's {@code +z} swings it outward; the off arm's signs are mirrored by hand.
 */
public final class SentryGestures {
    private static final float[] REST = {0, 0, 0};

    static void register() {
        // The fist that sends it into the sky: from low at the hip straight up past his own head.
        define(GestureId.SENTRY_STRIKE)
                .key(0, S).m(30, 0, 16).o(-40, 20, 0).twist(-10).lean(10)
                .key(1, O).m(38, 0, 18).o(-50, 24, 0).twist(-22).lean(14)
                .key(3, I).m(-168, -8, 0).o(24, 0, -18).twist(30).lean(-14)
                .key(7, S).m(-160, -6, 0).o(20, 0, -16).twist(24).lean(-10)
                .key(12, S).m(REST).o(REST).twist(0).lean(0);
        // Both fists joined over his head, and down with everything he has.
        define(GestureId.SENTRY_SMASH)
                .key(0, S).m(-172, 16, 0).o(-172, -16, 0).lean(-18)
                .key(1, O).m(-186, 18, 0).o(-186, -18, 0).lean(-24)
                .key(3, I).m(-34, 22, 0).o(-34, -22, 0).lean(34)
                .key(6, S).m(-28, 20, 0).o(-28, -20, 0).lean(30)
                .key(12, S).m(REST).o(REST).lean(0);
        // The Void: he doubles over with his hands at his head, then is flung open, and it stands there.
        define(GestureId.SENTRY_VOID)
                .key(0, S).m(REST).o(REST).lean(0).drop(0).head(0, 0, 0)
                .key(5, O).m(-138, -30, 0).o(-138, 30, 0).lean(34).drop(0.16F).head(26, 0, 0)
                .key(15, S).m(-144, -34, 0).o(-144, 34, 0).lean(38).drop(0.2F).head(30, 0, 0)
                .key(20, I).m(-20, 0, 86).o(-20, 0, -86).lean(-18).drop(0).head(-30, 0, 0)
                .key(32, S).m(-14, 0, 78).o(-14, 0, -78).lean(-12).drop(0).head(-20, 0, 0)
                .key(40, S).m(REST).o(REST).lean(0).drop(0).head(0, 0, 0);
        spin();
        // The Sun Beam: both palms at whom he looks at, and he leans into it.
        define(GestureId.SENTRY_BEAM)
                .key(0, S).m(-40, 20, 0).o(-40, -20, 0).lean(-6)
                .key(3, O).m(-94, -10, 0).o(-94, 10, 0).lean(8)
                .key(19, S).m(-90, -8, 0).o(-90, 8, 0).lean(6)
                .key(24, S).m(REST).o(REST).lean(0);
    }

    /** The arm that swings: up over his head, and round there, faster and faster (the server's own speed: SentryAbilities). */
    private static void spin() {
        Gestures.Builder keys = define(GestureId.SENTRY_SPIN)
                .key(0, O).m(-70, 0, 10).o(REST).lean(10).twist(0)
                .key(4, S).m(-150, 0, 0).o(-20, 0, -24).lean(0).twist(0);
        for (int t = 6, i = 0; t <= 42; t += 2, i++) {
            double a = i * (0.9 + i * 0.03);
            // (3.44: where that arm points is SentryActing.grip's: at the feet of the enemy in its hand)
            keys.key(t, S).m(-172, 0, 0).o(-24 + 6 * (float) Math.sin(a), 0, -34).lean(2 * (float) Math.cos(a)).twist(0);
        }
        keys.key(46, S).m(REST).o(REST).lean(0).twist(0);
    }

    /** The gesture a moment of his powers starts, or null. */
    @Nullable
    public static GestureId gestureOf(int kind) {
        return switch (kind) {
            case SentryFxPayload.STRIKE -> GestureId.SENTRY_STRIKE;
            case SentryFxPayload.SMASH -> GestureId.SENTRY_SMASH;
            case SentryFxPayload.VOID_COMES -> GestureId.SENTRY_VOID;
            case SentryFxPayload.SPIN -> GestureId.SENTRY_SPIN;
            case SentryFxPayload.BEAM, SentryFxPayload.GIANT_BEAM -> GestureId.SENTRY_BEAM;
            case SentryFxPayload.FREED -> GestureId.SENTRY_VOID; // (the light breaks out of him as the dark does)
            default -> null;
        };
    }

    private SentryGestures() {
    }
}
