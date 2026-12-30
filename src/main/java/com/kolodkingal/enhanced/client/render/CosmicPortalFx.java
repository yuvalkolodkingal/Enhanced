package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.doom.DoomDraw;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.strange.SlingPortalEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * The portals of Captain Universe, the cosmic Spider-Man (3.38.3, Yuval: they must not look like Doctor Strange's). Strands
 * of web made of light shoot out from one point and stick to the air, threads are spun between them, and the middle of the
 * web tears open on deep space: a many-pointed window of night blue and violet with drifting clouds and stars that twinkle.
 * Nothing in it spins and nothing sparks. It shuts as it opened: the window draws in and the strands are pulled after it.
 */
public final class CosmicPortalFx {
    private static final double DRAW_DISTANCE = 128.0;
    /** The strands of the web, each at its own angle (degrees, 0 to his right, 90 up) and length (blocks). */
    private static final float[] ANGLES = {8, 38, 66, 97, 128, 158, 189, 221, 251, 283, 312, 340};
    private static final float[] LENGTHS = {1.62F, 1.95F, 1.72F, 2.15F, 1.78F, 1.9F, 1.6F, 1.7F, 1.5F, 1.46F, 1.55F, 1.72F};
    /** How far along the strands the threads of the web are spun (blocks from the middle). */
    private static final float[] THREADS = {1.3F, 1.52F, 1.78F};
    /** The window's corners, on the strands, and how far the edge falls in between two of them. */
    private static final float WINDOW = 1.24F;
    private static final float DIP = 0.86F;
    private static final double CENTER_UP = 1.5;
    private static final int STARS = 46;

    private static final int SPACE_DEEP = 0x05061A;
    private static final int SPACE_EDGE = 0x1B2A78;
    private static final int VIOLET = 0x6A3FD0;
    private static final int TEAL = 0x1E78C8;
    private static final int WHITE = 0xF4FAFF;

    /** How far (0-1) the strands are out, and how far the window is open, at {@code age} of {@code life}. */
    static float strands(float age, float life) {
        return ease(Math.min(age / 5.0F, (life - age) / 5.0F));
    }

    static float window(float age, float life) {
        return ease(Math.min((age - 4.0F) / 7.0F, (life - 4.0F - age) / 6.0F));
    }

    private static float ease(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    static void render(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera, float partialTick) {
        List<SlingPortalEntity> portals = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof SlingPortalEntity portal && portal.cosmic() && e.position().distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                portals.add(portal);
            }
        }
        if (portals.isEmpty()) {
            return;
        }
        VertexConsumer veil = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        for (SlingPortalEntity portal : portals) {
            space(new Frame(portal, camera, partialTick), pose, veil);
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (SlingPortalEntity portal : portals) {
            light(new Frame(portal, camera, partialTick), pose, glow);
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    /** Where a portal stands (camera-relative), its plane, and how open it is. */
    private static final class Frame {
        final Vec3 center;
        final Vec3 right;
        /** Toward the viewer, out of its plane: what lies on the window is drawn a hair before it. */
        final Vec3 front;
        final float strands;
        final float window;
        final float time;
        final int tint;
        final int seed;

        Frame(SlingPortalEntity portal, Vec3 camera, float partialTick) {
            center = new Vec3(portal.getX(), portal.getY() + CENTER_UP, portal.getZ()).subtract(camera);
            Vec3 n = portal.normal();
            right = new Vec3(n.z, 0, -n.x);
            front = n.dot(center) > 0 ? n.scale(-1) : n;
            float age = portal.tickCount + partialTick;
            strands = strands(age, portal.life());
            window = window(age, portal.life());
            time = EnhancedClientConfig.reducedMotion() ? 0.0F : age;
            tint = portal.tint();
            seed = portal.getId();
        }

        /** The point at {@code angle} (radians) and {@code radius} of its plane, {@code before} blocks in front of it. */
        Vec3 at(double angle, double radius, double before) {
            return center.add(right.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0).add(front.scale(before));
        }
    }

    /** The edge of the window as a closed line of points: a corner on every strand, drawn in between them. */
    private static Vec3[] edge(Frame f, float scale, double before) {
        Vec3[] edge = new Vec3[ANGLES.length * 2];
        for (int i = 0; i < ANGLES.length; i++) {
            double a = Math.toRadians(ANGLES[i]);
            double b = Math.toRadians(ANGLES[(i + 1) % ANGLES.length] + (i + 1 == ANGLES.length ? 360 : 0));
            double breath = 1.0 + 0.025 * Math.sin(f.time * 0.11 + i * 1.7);
            edge[i * 2] = f.at(a, WINDOW * scale * breath, before);
            edge[i * 2 + 1] = f.at((a + b) * 0.5, WINDOW * DIP * scale, before);
        }
        return edge;
    }

    private static void fan(Matrix4f pose, VertexConsumer vc, Vec3 middle, Vec3[] edge, int inner, int outer) {
        for (int i = 0; i < edge.length; i++) {
            DoomDraw.quad(pose, vc, middle, middle, edge[i], edge[(i + 1) % edge.length], inner, inner, outer, outer);
        }
    }

    /** Deep space, all but hiding what is behind it. */
    private static void space(Frame f, Matrix4f pose, VertexConsumer vc) {
        if (f.window > 0.01F) {
            fan(pose, vc, f.center, edge(f, f.window, 0.0), DoomDraw.argb(SPACE_DEEP, 0.98F), DoomDraw.argb(SPACE_EDGE, 0.92F));
        }
    }

    private static void light(Frame f, Matrix4f pose, VertexConsumer vc) {
        if (f.window > 0.01F) {
            sky(f, pose, vc);
        }
        web(f, pose, vc);
    }

    /** The clouds and the stars in the window, and its burning edge. */
    private static void sky(Frame f, Matrix4f pose, VertexConsumer vc) {
        Vec3 up = DoomDraw.UP;
        for (int i = 0; i < 5; i++) {
            double a = i * 1.35 + 0.4 + f.time * 0.004;
            double r = (0.25 + 0.09 * i) * f.window;
            int color = i % 2 == 0 ? VIOLET : TEAL;
            DoomDraw.disc(pose, vc, f.at(a, r, 0.01), f.right, up, (0.58F - 0.05F * i) * f.window, DoomDraw.argb(color, 0.42F),
                    DoomDraw.argb(color, 0.0F), 16);
        }
        RandomSource random = RandomSource.create(f.seed * 7919L);
        for (int i = 0; i < STARS; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(random.nextDouble()) * WINDOW * DIP * 0.96 * f.window;
            float phase = random.nextFloat() * Mth.TWO_PI;
            float size = 0.012F + 0.02F * random.nextFloat() * random.nextFloat();
            float shine = 0.65F + 0.35F * Mth.sin(f.time * 0.17F + phase);
            Vec3 at = f.at(a, r, 0.02);
            DoomDraw.disc(pose, vc, at, f.right, up, size * 2.2F, DoomDraw.argb(WHITE, shine), DoomDraw.argb(f.tint, 0.0F), 6);
            if (i % 9 == 0) { // (a few great ones, with four rays)
                Vec3 h = f.right.scale(0.11 * shine);
                Vec3 v = up.scale(0.15 * shine);
                int bright = DoomDraw.argb(WHITE, 0.9F * shine);
                int none = DoomDraw.argb(f.tint, 0.0F);
                EnergyGeometry.ribbon(pose, vc, at, at.add(h), 0.022F, 0.0F, bright, none);
                EnergyGeometry.ribbon(pose, vc, at, at.subtract(h), 0.022F, 0.0F, bright, none);
                EnergyGeometry.ribbon(pose, vc, at, at.add(v), 0.022F, 0.0F, bright, none);
                EnergyGeometry.ribbon(pose, vc, at, at.subtract(v), 0.022F, 0.0F, bright, none);
            }
        }
        Vec3[] edge = edge(f, f.window, 0.03);
        for (int i = 0; i < edge.length; i++) {
            Vec3 next = edge[(i + 1) % edge.length];
            EnergyGeometry.ribbon(pose, vc, edge[i], next, 0.16F, DoomDraw.argb(f.tint, 0.4F), DoomDraw.argb(f.tint, 0.4F));
            EnergyGeometry.ribbon(pose, vc, edge[i], next, 0.045F, DoomDraw.argb(WHITE, 0.95F), DoomDraw.argb(WHITE, 0.95F));
        }
    }

    /** The web round the window: the strands, from its edge outward, and the sagging threads between them. */
    private static void web(Frame f, Matrix4f pose, VertexConsumer vc) {
        if (f.strands <= 0.01F) {
            return;
        }
        int count = ANGLES.length;
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(ANGLES[i]);
            float from = WINDOW * f.window;
            float to = LENGTHS[i] * f.strands;
            if (to <= from) {
                continue;
            }
            Vec3 p = f.at(a, from, 0.03);
            Vec3 q = f.at(a, to, 0.03);
            EnergyGeometry.ribbon(pose, vc, p, q, 0.13F, 0.05F, DoomDraw.argb(f.tint, 0.45F), DoomDraw.argb(f.tint, 0.1F));
            EnergyGeometry.ribbon(pose, vc, p, q, 0.04F, 0.015F, DoomDraw.argb(WHITE, 0.95F), DoomDraw.argb(WHITE, 0.6F));
            // a pulse of light running out along the strand
            float run = Mth.frac(f.time * 0.03F + i * 0.37F);
            DoomDraw.glow(pose, vc, p.lerp(q, run), 0.09F, DoomDraw.argb(WHITE, 0.8F * (1.0F - run)));
        }
        for (int t = 0; t < THREADS.length; t++) {
            float spun = Mth.clamp(f.window * 1.6F - t * 0.25F, 0.0F, 1.0F);
            if (spun <= 0.0F) {
                continue;
            }
            for (int i = 0; i < count; i++) {
                int j = (i + 1) % count;
                if (THREADS[t] > LENGTHS[i] || THREADS[t] > LENGTHS[j]) {
                    continue;
                }
                double a = Math.toRadians(ANGLES[i]);
                double b = Math.toRadians(ANGLES[j] + (j == 0 ? 360 : 0));
                double r = THREADS[t] * f.window;
                Vec3 prev = f.at(a, r, 0.03);
                for (int k = 1; k <= 4; k++) {
                    double s = k / 4.0;
                    double sag = 1.0 - 0.09 * 4.0 * s * (1.0 - s);
                    Vec3 p = f.at(a + (b - a) * s, r * sag, 0.03);
                    EnergyGeometry.ribbon(pose, vc, prev, p, 0.025F, DoomDraw.argb(f.tint, 0.85F * spun), DoomDraw.argb(f.tint, 0.85F * spun));
                    prev = p;
                }
            }
        }
        DoomDraw.glow(pose, vc, f.center.subtract(f.front.scale(0.05)), 2.3F * f.strands, DoomDraw.argb(f.tint, 0.16F));
    }

    /** The web is spun, or drawn in: a soft puff of starlight, every way alike. */
    static void burst(ClientLevel level, Vec3 at, int count, double speed) {
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(speed * (0.4 + 0.6 * random.nextDouble()));
            level.addParticle(new EnergyParticleOptions(i % 3 == 0 ? VIOLET : i % 3 == 1 ? WHITE : 0x8FD0FF, 0.4F), at.x, at.y, at.z, v.x, v.y, v.z);
        }
    }

    private CosmicPortalFx() {
    }
}
