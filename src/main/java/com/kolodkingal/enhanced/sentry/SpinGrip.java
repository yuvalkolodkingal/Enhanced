package com.kolodkingal.enhanced.sentry;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * Where the Sentry's hand is while he swings an enemy round (3.44), for the server that moves the enemy and for the clients
 * that draw his arm and what hangs on it: one sum for both, so that the enemy's feet are in his fist and not somewhere near it.
 */
public final class SpinGrip {
    /** His shoulder: so far up, and so far out to the side of the arm he holds with. */
    private static final double SHOULDER_UP = 1.29;
    private static final double SHOULDER_OUT = 0.293;
    /** From the shoulder to the middle of the fist. */
    public static final double ARM = 0.56;
    /** How far his raised arm leans out after what it swings, and how far that hangs over the level (radians). */
    public static final double LEAN = Math.toRadians(12.0);
    public static final double RISE = Math.toRadians(30.0);

    private SpinGrip() {
    }

    /** How far round it is, so many ticks after he took hold of it (radians): slowly at first, then ever faster. */
    public static double turned(double ticks) {
        double t = Math.max(0.0, ticks);
        return SentryAbilities.SPIN_SLOW * t
                + (SentryAbilities.SPIN_FAST - SentryAbilities.SPIN_SLOW) * t * (t + 1.0) / (2.0 * SentryAbilities.SPIN_TICKS);
    }

    /** The way his arm points from the shoulder, while it swings towards {@code angle}. */
    public static Vec3 arm(double angle) {
        return new Vec3(Math.cos(angle) * Math.sin(LEAN), Math.cos(LEAN), Math.sin(angle) * Math.sin(LEAN));
    }

    /** The way the enemy's body lies from his fist: feet in it, head outward. */
    public static Vec3 along(double angle) {
        return new Vec3(Math.cos(angle) * Math.cos(RISE), Math.sin(RISE), Math.sin(angle) * Math.cos(RISE));
    }

    /** The middle of his fist, for a body that stands at {@code feet} and is turned so ({@code bodyYaw}, degrees). */
    public static Vec3 hand(Player player, Vec3 feet, float bodyYaw, double angle) {
        double yaw = Math.toRadians(bodyYaw);
        double side = player.getMainArm() == HumanoidArm.RIGHT ? SHOULDER_OUT : -SHOULDER_OUT;
        double size = player.getScale();
        // (his right hand is on the side of minus x as he looks along plus z)
        Vec3 shoulder = new Vec3(-Math.cos(yaw) * side, SHOULDER_UP, -Math.sin(yaw) * side);
        return feet.add(shoulder.add(arm(angle).scale(ARM)).scale(size));
    }
}
