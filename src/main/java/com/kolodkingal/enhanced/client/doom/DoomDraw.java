package com.kolodkingal.enhanced.client.doom;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The shapes of Doctor Doom's magic (3.29), in camera-relative coordinates (the camera at 0,0,0), for the quads of a
 * POSITION_COLOR render type: the additive glow ({@code ENERGY_BEAM}: green light) and the see-through veil
 * ({@code ENERGY_VEIL}: the black of his magic, which light cannot draw). Colours are ARGB.
 *
 * <p>The runes are his own alphabet: angular glyphs of a few strokes each ({@link #GLYPHS}), drawn flat in any plane.
 */
public final class DoomDraw {
    public static final Vec3 UP = new Vec3(0, 1, 0);

    /** Doom's runes: each a set of strokes {x0, y0, x1, y1} in a unit square (-0.5 to 0.5). */
    static final float[][][] GLYPHS = {
            {{-0.3F, -0.45F, -0.3F, 0.45F}, {-0.3F, 0.45F, 0.3F, 0.1F}, {-0.3F, 0.0F, 0.3F, -0.35F}},
            {{0.0F, -0.45F, 0.0F, 0.45F}, {-0.35F, 0.2F, 0.35F, 0.2F}, {-0.35F, -0.15F, 0.0F, 0.15F}},
            {{-0.35F, -0.45F, 0.0F, 0.45F}, {0.0F, 0.45F, 0.35F, -0.45F}, {-0.2F, -0.05F, 0.2F, -0.05F}},
            {{-0.3F, 0.45F, 0.3F, 0.45F}, {0.3F, 0.45F, -0.3F, -0.45F}, {-0.3F, -0.45F, 0.3F, -0.45F}},
            {{-0.3F, -0.45F, -0.3F, 0.45F}, {0.3F, -0.45F, 0.3F, 0.45F}, {-0.3F, 0.3F, 0.3F, -0.3F}},
            {{0.0F, -0.45F, 0.0F, 0.45F}, {-0.32F, 0.45F, 0.0F, 0.15F}, {0.32F, 0.45F, 0.0F, 0.15F}, {-0.25F, -0.25F, 0.25F, -0.25F}},
            {{-0.35F, 0.0F, 0.0F, 0.45F}, {0.0F, 0.45F, 0.35F, 0.0F}, {0.35F, 0.0F, 0.0F, -0.45F}, {0.0F, -0.45F, -0.35F, 0.0F}},
            {{-0.3F, 0.45F, -0.3F, -0.45F}, {-0.3F, -0.45F, 0.32F, -0.2F}, {-0.3F, 0.1F, 0.25F, 0.35F}},
            {{-0.35F, -0.4F, 0.35F, 0.4F}, {-0.35F, 0.4F, 0.35F, -0.4F}, {0.0F, -0.45F, 0.0F, 0.45F}},
            {{-0.28F, 0.45F, 0.28F, 0.45F}, {0.0F, 0.45F, 0.0F, -0.45F}, {-0.28F, -0.1F, 0.28F, -0.45F}},
            {{-0.32F, -0.45F, -0.32F, 0.2F}, {-0.32F, 0.2F, 0.0F, 0.45F}, {0.0F, 0.45F, 0.32F, 0.2F}, {0.32F, 0.2F, 0.32F, -0.45F}},
            {{-0.35F, 0.3F, 0.35F, 0.3F}, {-0.35F, -0.3F, 0.35F, -0.3F}, {-0.15F, 0.45F, 0.15F, -0.45F}},
    };

    private DoomDraw() {
    }

    public static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, int argb) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb);
    }

    public static void quad(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        vertex(pose, vc, a, ca);
        vertex(pose, vc, b, cb);
        vertex(pose, vc, c, cc);
        vertex(pose, vc, d, cd);
    }

    public static int argb(int rgb, float alpha) {
        return ((int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24) | (rgb & 0xFFFFFF);
    }

    /** {@code rgb} mixed toward {@code to} by {@code k}. */
    static int mix(int rgb, int to, float k) {
        int r = (int) Mth.lerp(k, rgb >> 16 & 0xFF, to >> 16 & 0xFF);
        int g = (int) Mth.lerp(k, rgb >> 8 & 0xFF, to >> 8 & 0xFF);
        int b = (int) Mth.lerp(k, rgb & 0xFF, to & 0xFF);
        return r << 16 | g << 8 | b;
    }

    /** Two axes of the plane facing the camera at {@code center}. */
    static Vec3[] facing(Vec3 center) {
        Vec3 dir = center.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : center.normalize();
        Vec3 right = dir.cross(UP);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(dir).normalize();
        return new Vec3[]{right, up};
    }

    /** Two axes of the plane whose normal is {@code n}. */
    static Vec3[] plane(Vec3 n) {
        Vec3 nn = n.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : n.normalize();
        Vec3 u = nn.cross(Math.abs(nn.y) > 0.95 ? new Vec3(1, 0, 0) : UP).normalize();
        Vec3 v = nn.cross(u).normalize();
        return new Vec3[]{u, v};
    }

    /** A soft round glow facing the camera: {@code center} colour at the middle, nothing at the rim. */
    public static void glow(Matrix4f pose, VertexConsumer vc, Vec3 center, float radius, int argb) {
        Vec3[] f = facing(center);
        disc(pose, vc, center, f[0], f[1], radius, argb, argb & 0xFFFFFF, 12);
    }

    /** A disc in the plane of {@code u}, {@code v}, from {@code middle} at the centre to {@code rim} at the edge. */
    public static void disc(Matrix4f pose, VertexConsumer vc, Vec3 center, Vec3 u, Vec3 v, float radius, int middle, int rim, int segments) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments;
            double a1 = Math.PI * 2 * (i + 1) / segments;
            Vec3 p0 = center.add(u.scale(Math.cos(a0) * radius)).add(v.scale(Math.sin(a0) * radius));
            Vec3 p1 = center.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
            quad(pose, vc, center, center, p0, p1, middle, middle, rim, rim);
        }
    }

    /** A flat ring from {@code r0} to {@code r1} in the plane of {@code u}, {@code v}. */
    static void annulus(Matrix4f pose, VertexConsumer vc, Vec3 center, Vec3 u, Vec3 v, float r0, float r1, int inner, int outer,
                        int segments) {
        arc(pose, vc, center, u, v, r0, r1, 0.0F, Mth.TWO_PI, inner, outer, segments);
    }

    /** A piece of a flat ring, from angle {@code a0} to {@code a1} (radians). */
    static void arc(Matrix4f pose, VertexConsumer vc, Vec3 center, Vec3 u, Vec3 v, float r0, float r1, float a0, float a1, int inner,
                    int outer, int segments) {
        for (int i = 0; i < segments; i++) {
            double t0 = a0 + (a1 - a0) * i / segments;
            double t1 = a0 + (a1 - a0) * (i + 1) / segments;
            Vec3 d0 = u.scale(Math.cos(t0)).add(v.scale(Math.sin(t0)));
            Vec3 d1 = u.scale(Math.cos(t1)).add(v.scale(Math.sin(t1)));
            quad(pose, vc, center.add(d0.scale(r0)), center.add(d0.scale(r1)), center.add(d1.scale(r1)), center.add(d1.scale(r0)),
                    inner, outer, outer, inner);
        }
    }

    /** A stroke of width {@code w} from {@code a} to {@code b} lying in the plane whose normal is {@code n}. */
    static void stroke(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 n, float w, int argb) {
        Vec3 d = b.subtract(a);
        Vec3 side = d.cross(n);
        if (side.lengthSqr() < 1.0E-10) {
            return;
        }
        side = side.normalize().scale(w * 0.5);
        // a little past each end, so the strokes of a glyph meet cleanly
        Vec3 ext = d.normalize().scale(w * 0.35);
        Vec3 a2 = a.subtract(ext);
        Vec3 b2 = b.add(ext);
        quad(pose, vc, a2.add(side), a2.subtract(side), b2.subtract(side), b2.add(side), argb, argb, argb, argb);
    }

    /** Rune {@code glyph} at {@code center}, {@code size} tall, in the plane of {@code u} (its right) and {@code v} (its up). */
    static void rune(Matrix4f pose, VertexConsumer vc, int glyph, Vec3 center, Vec3 u, Vec3 v, float size, float width, int argb) {
        float[][] strokes = GLYPHS[Math.floorMod(glyph, GLYPHS.length)];
        Vec3 n = u.cross(v);
        for (float[] s : strokes) {
            Vec3 a = center.add(u.scale(s[0] * size)).add(v.scale(s[1] * size));
            Vec3 b = center.add(u.scale(s[2] * size)).add(v.scale(s[3] * size));
            stroke(pose, vc, a, b, n, width, argb);
        }
    }

    /** A camera-facing ribbon from {@code a} to {@code b}, tapering from {@code wa} to {@code wb}. */
    static void ribbon(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, float wa, float wb, int ca, int cb) {
        Vec3 dir = b.subtract(a);
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 side = dir.cross(mid);
        if (side.lengthSqr() < 1.0E-10) {
            side = dir.cross(UP);
            if (side.lengthSqr() < 1.0E-10) {
                side = new Vec3(1, 0, 0);
            }
        }
        side = side.normalize();
        quad(pose, vc, a.add(side.scale(wa * 0.5)), a.subtract(side.scale(wa * 0.5)), b.subtract(side.scale(wb * 0.5)),
                b.add(side.scale(wb * 0.5)), ca, ca, cb, cb);
    }

    /** A point on the sphere round {@code center}: latitude {@code lat} up from the equator, longitude {@code lon}. */
    static Vec3 onSphere(Vec3 center, double radius, double lat, double lon) {
        double c = Math.cos(lat);
        return center.add(Math.cos(lon) * c * radius, Math.sin(lat) * radius, Math.sin(lon) * c * radius);
    }

    /** How much a surface with normal {@code n} at {@code p} is seen edge-on (0 face on, 1 edge on). */
    static float rim(Vec3 n, Vec3 p) {
        double len = p.length();
        if (len < 1.0E-4) {
            return 0.0F;
        }
        float facing = (float) Math.abs(n.dot(p) / len);
        return 1.0F - facing;
    }

    /** A smooth pseudo-random value in -1..1 for a seed and a time (a few sines). */
    static float wobble(float seed, float t) {
        return (Mth.sin(t * 0.37F + seed * 1.7F) + Mth.sin(t * 0.61F + seed * 3.1F) * 0.6F + Mth.sin(t * 1.13F + seed * 0.9F) * 0.3F) / 1.9F;
    }
}
