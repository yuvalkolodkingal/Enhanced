package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The court's own pictures in the air (3.29), drawn on the server with particles so every player sees the same: the green
 * lightning that crackles round Doom's hands (the film's look: his magic is green lightning, rocks floating round him),
 * the bolts of his storm, the stones of the floor lifting, the ring of the shock when he ascends, and the portal he leaves
 * through. His spells themselves are {@code doom.DoomMagic}'s; these are only what is round them.
 */
public final class CourtFx {
    private CourtFx() {
    }

    /**
     * A jagged arc of green lightning from {@code from} to {@code to}: a bright pale core along a zig-zag path, a green
     * sheath round it, a black fleck here and there, and now and then a short fork.
     */
    public static void arc(ServerLevel level, Vec3 from, Vec3 to, int color, RandomSource random) {
        Vec3 path = to.subtract(from);
        double length = path.length();
        if (length < 1.0E-3) {
            return;
        }
        int kinks = Mth.clamp((int) (length * 2.5), 3, 24);
        double jag = Math.min(0.35, length * 0.12);
        Vec3 last = from;
        for (int i = 1; i <= kinks; i++) {
            double k = i / (double) kinks;
            Vec3 next = from.add(path.scale(k));
            if (i < kinks) {
                next = next.add((random.nextDouble() - 0.5) * 2.0 * jag, (random.nextDouble() - 0.5) * 2.0 * jag, (random.nextDouble() - 0.5) * 2.0 * jag);
            }
            segment(level, last, next, color);
            if (i < kinks && random.nextFloat() < 0.12F) {
                Vec3 fork = next.add((random.nextDouble() - 0.5) * jag * 4.0, (random.nextDouble() - 0.5) * jag * 4.0, (random.nextDouble() - 0.5) * jag * 4.0);
                segment(level, next, fork, color);
            }
            last = next;
        }
    }

    /** One straight piece of an arc: a dot every tenth of a block or so. */
    private static void segment(ServerLevel level, Vec3 a, Vec3 b, int color) {
        Vec3 d = b.subtract(a);
        int dots = Math.max(1, (int) (d.length() * 9.0));
        for (int j = 0; j < dots; j++) {
            Vec3 p = a.add(d.scale(j / (double) dots));
            level.sendParticles(new EnergyParticleOptions(Court.CORE, 0.32F), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            if (j % 2 == 0) {
                level.sendParticles(new EnergyParticleOptions(color, 0.6F), p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
            if (j % 7 == 3) {
                level.sendParticles(new EnergyParticleOptions(Court.BLACK, 0.55F), p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.0);
            }
        }
    }

    /** A bolt of the green storm from the air down to the floor, with the flash where it strikes. */
    public static void bolt(ServerLevel level, Vec3 sky, Vec3 ground, RandomSource random) {
        arc(level, sky, ground, Court.GREEN, random);
        arc(level, sky.add(0.3, 0.0, -0.2), ground, Court.GREEN, random);
        level.sendParticles(new EnergyParticleOptions(Court.CORE, 2.2F), ground.x, ground.y + 0.2, ground.z, 3, 0.1, 0.05, 0.1, 0.0);
        level.sendParticles(new EnergyParticleOptions(Court.GREEN, 1.2F), ground.x, ground.y + 0.1, ground.z, 24, 0.6, 0.05, 0.6, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, ground.x, ground.y + 0.2, ground.z, 6, 0.3, 0.1, 0.3, 0.02);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ground.x, ground.y + 0.2, ground.z, 12, 0.4, 0.2, 0.4, 0.3);
    }

    /** The stones of the floor round {@code centre} lift into the air, as round him in the film (pictures, not blocks). */
    public static void debris(ServerLevel level, BlockPos centre, double radius, int pieces, RandomSource random) {
        for (int i = 0; i < pieces; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = 1.0 + random.nextDouble() * radius;
            BlockPos at = BlockPos.containing(centre.getX() + 0.5 + Math.cos(a) * r, centre.getY() - 1, centre.getZ() + 0.5 + Math.sin(a) * r);
            BlockState state = level.getBlockState(at);
            if (state.isAir()) {
                continue;
            }
            // (count 0: the offsets are the motion; the block's crumbs fly up out of the floor)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, 0,
                    (random.nextDouble() - 0.5) * 0.2, 1.0, (random.nextDouble() - 0.5) * 0.2, 0.5 + random.nextDouble() * 0.4);
            level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, state), at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 3,
                    0.3, 0.0, 0.3, 0.1);
        }
    }

    /** A ring of green light thrown out along the floor from {@code centre} (the shock of his ascent). */
    public static void shockRing(ServerLevel level, Vec3 centre, double reach) {
        int spokes = 72;
        for (int i = 0; i < spokes; i++) {
            double a = i * Mth.TWO_PI / spokes;
            double cx = Math.cos(a);
            double sz = Math.sin(a);
            level.sendParticles(new EnergyParticleOptions(Court.GREEN, 1.4F), centre.x + cx * 0.6, centre.y, centre.z + sz * 0.6, 0, cx, 0.0, sz, reach * 0.06);
            level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.6F), centre.x + cx * 0.4, centre.y + 0.2, centre.z + sz * 0.4, 0, cx, 0.02, sz, reach * 0.045);
        }
    }

    /**
     * A standing ring of green fire facing {@code yaw}, {@code radius} wide, turning with {@code time}: the portal Doom
     * leaves through, a black heart inside a green rim with sparks thrown off it.
     */
    public static void portalRing(ServerLevel level, Vec3 centre, float yaw, double radius, int time) {
        if (radius < 0.05) {
            return;
        }
        double y = yaw * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(-Math.cos(y), 0.0, -Math.sin(y));
        int dots = 28;
        for (int i = 0; i < dots; i++) {
            double a = i * Mth.TWO_PI / dots + time * 0.25;
            Vec3 p = centre.add(side.scale(Math.cos(a) * radius)).add(0.0, Math.sin(a) * radius * 1.25, 0.0);
            level.sendParticles(new EnergyParticleOptions(i % 4 == 0 ? Court.CORE : Court.GREEN, 0.7F), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            if (i % 5 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.05);
            }
        }
        level.sendParticles(new EnergyParticleOptions(Court.BLACK, (float) (radius * 1.6)), centre.x, centre.y, centre.z, 3, radius * 0.3, radius * 0.4,
                radius * 0.3, 0.0);
    }
}
