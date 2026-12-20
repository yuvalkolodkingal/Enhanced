package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.beast.BeastAbilities;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How Beast and Nightcrawler climb (3.28, Yuval: "make the wall crawling better, by a lot, and let them be on the
 * ceiling, each in a different way"). Both turn to face the wall they are on and their strokes follow how far they go
 * (one stroke for every {@link Style#cycle} blocks along the wall or the ceiling, a slow breath of the grip hanging
 * still), and the body sways with each reach:
 * <ul>
 * <li>Beast climbs like a great ape: big reaches hand over hand, the arm that reaches high and out, the other pulling
 * down to his chest, the opposite knee driving him up, his body rolling with each pull. Under a ceiling he hangs by
 * his hands alone and swings hand over hand along it, his body a pendulum under his grip and his legs swinging.</li>
 * <li>Nightcrawler crawls like a gecko, flat to the wall, arms and legs splayed wide, his body snaking. Under a ceiling
 * he lies flat against it, his whole body to it, belly up, limbs splayed like a lizard's, and scuttles along it
 * snaking from side to side, his head turned to look ahead.</li>
 * </ul>
 * (Spider-Man's own crouch on a ceiling is in {@link SpiderPoses}.) The rows are written for a right-handed player.
 */
final class ClimbPoses {
    enum Style {
        BEAST(1.5F, 0.10F, 6.0F, 7.0F),
        NIGHTCRAWLER(1.0F, 0.12F, 10.0F, 5.0F);

        /** Blocks for one stroke (both hands). */
        final float cycle;
        /** How far the chest is moved toward the wall (blocks). */
        final float offset;
        /** How far the body leans into the wall (degrees). */
        final float lean;
        /** How far the body rolls with a reach on the wall (degrees). */
        final float sway;

        Style(float cycle, float offset, float lean, float sway) {
            this.cycle = cycle;
            this.offset = offset;
            this.lean = lean;
            this.sway = sway;
        }
    }

    /** Beast hangs from his hands: the pivot of his swing is his grip, this high over his feet. */
    static final float BEAST_GRIP = 1.95F;
    /** And his body hangs this much lower than it stands, so the hands reach the ceiling. */
    static final float BEAST_HANG_DROP = 0.19F;
    /** Nightcrawler flat to the ceiling: the turn (belly up, head first) and the lift to it. */
    static final float NC_FLAT_PITCH = 90.0F;
    static final float NC_FLAT_LIFT = 0.63F;

    private ClimbPoses() {
    }

    // ---- what he does ----

    static boolean onCeiling(Player p, PowerData data) {
        return BeastAbilities.onCeiling(p, data);
    }

    /** On a wall (off the ground, the climb on, a wall beside him) and not under a ceiling. */
    static boolean onWall(Player p, PowerData data) {
        return !p.onGround() && BeastAbilities.climbs(p, data) && BeastAbilities.wall(p) != null && !onCeiling(p, data);
    }

    static void stanceTargets(HeroAnimState s, Player p, PowerData data, boolean[] on) {
        boolean ceiling = onCeiling(p, data);
        on[Stance.HANG_CEILING.ordinal()] = ceiling;
        on[Stance.WOLVERINE_CLIMBING.ordinal()] = !s.onGround && !ceiling && onWall(p, data);
    }

    // ---- once per frame ----

    /**
     * The stroke's cycle (from how far he moved along the surface this tick), the turn to the wall and the chest against
     * it, the sway of each reach; under a ceiling, the hold of his style.
     */
    static void advance(HeroAnimState s, AbstractClientPlayer p, float dt, boolean snap, Style style) {
        float wall = s.stance(Stance.WOLVERINE_CLIMBING);
        float ceiling = s.stance(Stance.HANG_CEILING);
        if (wall <= 0.001F && ceiling <= 0.001F) {
            s.crawlAmp = 0.0F;
            s.faceSet = false;
            s.stanceYaw = 0.0F;
            s.clingOffX = 0.0F;
            s.clingOffZ = 0.0F;
            s.ceilingRoll = 0.0F;
            return;
        }
        Vec3 d = new Vec3(p.getX() - p.xOld, p.getY() - p.yOld, p.getZ() - p.zOld);
        Direction side = BeastAbilities.wallSide(p);
        if (side != null) {
            s.wallDir = new Vec3(side.getStepX(), 0, side.getStepZ());
        }
        float speed;
        if (ceiling > wall) {
            speed = (float) Math.hypot(d.x, d.z);
        } else {
            Vec3 n = s.wallDir;
            speed = (float) d.subtract(n.scale(d.dot(n))).length();
        }
        s.crawlSpeed = speed;
        float omega = Mth.TWO_PI * speed / style.cycle;
        float amp = CrawlMath.amp(speed);
        s.crawlOmega = snap ? omega : AnimMath.ease(s.crawlOmega, omega, dt, 3.0F);
        s.crawlPhase = CrawlMath.advance(s.crawlPhase, s.crawlOmega, dt);
        s.crawlAmp = snap ? amp : AnimMath.ease(s.crawlAmp, amp, dt, 3.0F);
        float k = Mth.sin(s.crawlPhase) * s.crawlAmp;
        float age = p.tickCount;
        float side1 = p.getMainArm() == HumanoidArm.RIGHT ? 1.0F : -1.0F;

        // On a wall: the body faces it whichever way the camera looks, the chest against it, swaying with each reach.
        if (wall > 0.001F && s.wallDir.lengthSqr() > 0.5) {
            float target = (float) (Math.atan2(-s.wallDir.x, s.wallDir.z) * Mth.RAD_TO_DEG);
            s.faceYaw = !s.faceSet || snap ? target : s.faceYaw + Mth.wrapDegrees(target - s.faceYaw) * (1.0F - (float) Math.exp(-dt / 3.0F));
            s.faceSet = true;
            s.stanceYaw = Mth.wrapDegrees(s.faceYaw - s.bodyYaw) * wall * side1;
            float yaw = s.bodyYaw * Mth.DEG_TO_RAD;
            float right = (float) (-s.wallDir.x * Mth.cos(yaw) - s.wallDir.z * Mth.sin(yaw));
            float forward = (float) (-s.wallDir.x * Mth.sin(yaw) + s.wallDir.z * Mth.cos(yaw));
            s.clingOffX = right * style.offset * wall;
            s.clingOffZ = -forward * style.offset * wall;
            s.hangRoll += style.sway * k * wall;
            // (each pull lifts him a little; Nightcrawler's spine snakes as he goes)
            s.hangLift += 0.05F * Mth.abs(Mth.sin(s.crawlPhase)) * s.crawlAmp * wall;
            if (style == Style.NIGHTCRAWLER) {
                s.stanceYaw += 7.0F * Mth.sin(s.crawlPhase + 0.8F) * s.crawlAmp * wall * side1;
            }
        } else {
            s.faceSet = false;
            s.stanceYaw = 0.0F;
            s.clingOffX = 0.0F;
            s.clingOffZ = 0.0F;
        }

        if (ceiling > 0.001F) {
            if (style == Style.BEAST) {
                // A pendulum under his grip: forward and back with each swing of his arms, a slow sway at rest.
                s.hangPivot = BEAST_GRIP;
                s.hangPivotW = ceiling;
                float rest = 1.0F - s.crawlAmp;
                s.hangPitch += (11.0F * Mth.cos(s.crawlPhase) * s.crawlAmp + 2.5F * Mth.sin(age * 0.05F) * rest) * ceiling;
                s.hangRoll += 9.0F * k * ceiling;
                s.hangLift += (-BEAST_HANG_DROP + 0.04F * Mth.abs(Mth.sin(s.crawlPhase)) * s.crawlAmp) * ceiling;
            } else {
                // Flat against it, belly up and head first (the roll is the ceiling's flip about his middle).
                s.ceilingRoll = 180.0F * ceiling;
                s.hangPitch += NC_FLAT_PITCH * ceiling;
                s.hangLift += NC_FLAT_LIFT * ceiling;
                s.stanceYaw += 9.0F * Mth.sin(s.crawlPhase + 0.8F) * s.crawlAmp * ceiling * side1;
                s.hangRoll += 3.0F * k * ceiling;
            }
        } else if (style == Style.NIGHTCRAWLER) {
            s.ceilingRoll = 0.0F;
        }
    }

    // ---- the rows ----

    static void aimed(PoseContext c, Style style) {
        HeroAnimState st = c.st;
        float wall = st.stance(Stance.WOLVERINE_CLIMBING);
        float ceiling = st.stance(Stance.HANG_CEILING);
        float p = st.crawlPhase;
        float amp = st.crawlAmp;
        float k = Mth.sin(p) * amp;
        // (k2 leads k a little: the hand that has reached goes out, then pulls in)
        float k2 = Mth.sin(p + 0.7F) * amp;
        float rest = 1.0F - amp;
        float breath = Mth.sin(c.age * 0.06F) * rest;
        if (wall > 0.001F) {
            // (the arms and legs move in the plane of the wall: out to the side and up over it, so the hands and feet
            // stay on it; the knee that drives comes up and out)
            float kneeR = Math.max(0.0F, -k);
            float kneeL = Math.max(0.0F, k);
            if (style == Style.BEAST) {
                // Hand over hand like a great ape: one arm high over his head, the other pulled down to his shoulder;
                // the opposite knee drives him up.
                c.arm(true, -8.0F, 0, 130.0F + 35.0F * k + 3.0F * breath, wall);
                c.arm(false, -8.0F, 0, -130.0F + 35.0F * k - 3.0F * breath, wall);
                c.leg(true, -10.0F - 22.0F * kneeR, 18.0F + 24.0F * kneeR, wall);
                c.leg(false, -10.0F - 22.0F * kneeL, -18.0F - 24.0F * kneeL, wall);
                c.head(-28.0F + 6.0F * Mth.abs(k), 14.0F * Mth.sin(c.age * 0.03F) * rest, 0, wall);
            } else {
                // A gecko: arms and legs splayed wide and flat on the wall, reaching in turn, the head up the wall.
                c.arm(true, -8.0F, 0, 120.0F + 35.0F * k2 + 3.0F * breath, wall);
                c.arm(false, -8.0F, 0, -120.0F + 35.0F * k2 - 3.0F * breath, wall);
                c.leg(true, -18.0F, 40.0F - 18.0F * k, wall);
                c.leg(false, -18.0F, -40.0F - 18.0F * k, wall);
                c.head(-38.0F, 20.0F * Mth.sin(c.age * 0.04F) * rest, 0, wall);
            }
            c.occupy(true, wall);
            c.occupy(false, wall);
        }
        if (ceiling > 0.001F) {
            if (style == Style.BEAST) {
                // By his hands alone: both straight up to the ceiling, one swung ahead as the other holds; the legs
                // hang with the knees drawn up a little and swing against his body.
                c.arm(true, -180.0F + 24.0F * k, 0, -12.0F + 4.0F * Mth.abs(k), ceiling);
                c.arm(false, -180.0F - 24.0F * k, 0, 12.0F - 4.0F * Mth.abs(k), ceiling);
                float legs = -18.0F - 14.0F * Mth.cos(p) * amp + 3.0F * breath;
                c.leg(true, legs + 10.0F * k, 6, ceiling);
                c.leg(false, legs - 10.0F * k, -6, ceiling);
                c.head(-8.0F, 0, 0, ceiling);
            } else {
                // Flat, belly up: the limbs splayed against the ceiling like a lizard's, sweeping forward and back
                // along it (in the plane of his body), each hand with the opposite foot; the head tipped back to look
                // ahead along it.
                c.arm(true, -22.0F, 0, 110.0F + 30.0F * k, ceiling);
                c.arm(false, -22.0F, 0, -110.0F + 30.0F * k, ceiling);
                c.leg(true, -20.0F, 45.0F - 15.0F * k, ceiling);
                c.leg(false, -20.0F, -45.0F - 15.0F * k, ceiling);
                c.head(-45.0F, 0, 0, ceiling);
            }
            c.occupy(true, ceiling);
            c.occupy(false, ceiling);
        }
    }

    static float lean(HeroAnimState st, Style style) {
        return style.lean * st.stance(Stance.WOLVERINE_CLIMBING);
    }

    /** First person: the hands reach up the wall in turn, or up over his head to the ceiling. */
    static void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        float k = Mth.sin(s.crawlPhase) * s.crawlAmp;
        float w = s.stance(Stance.WOLVERINE_CLIMBING);
        if (w > 0.001F) {
            main.add(w, 0.05F, 0.45F + 0.2F * k, -0.05F, -65, 0, 5);
            off.add(w, -0.05F, 0.45F - 0.2F * k, -0.05F, -65, 0, -5);
        }
        float c = s.stance(Stance.HANG_CEILING);
        if (c > 0.001F) {
            main.add(c, 0.1F, 0.75F + 0.12F * k, 0.05F, -100 + 12 * k, 0, 8);
            off.add(c, -0.1F, 0.75F - 0.12F * k, 0.05F, -100 - 12 * k, 0, -8);
        }
    }
}
