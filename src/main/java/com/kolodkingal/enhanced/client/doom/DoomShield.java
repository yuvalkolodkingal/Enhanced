package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.render.EnergyGeometry;
import com.kolodkingal.enhanced.doom.DoomAbilities;
import com.kolodkingal.enhanced.power.PowerData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Doom's one-way mystic shield (3.29) as it is drawn: a curved wall of green light before him, a piece of a sphere round
 * his head turned to his look, as wide as his outstretched arms and taller than him. Its face is faint, its edges and its
 * rune lattice bright, light flows across it in slow waves; black runes turn in a ring on it round a great sigil at its
 * heart. It grows out from the middle as it forms, and flickers as its strength runs low.
 */
final class DoomShield {
    static final double RADIUS = 2.1;
    /** Half its width and half its height, as angles round his look (radians). */
    static final double HALF_YAW = Math.toRadians(62);
    static final double HALF_PITCH = Math.toRadians(50);
    private static final int NU = 16;
    private static final int NV = 12;

    private DoomShield() {
    }

    /** Its centre (camera-relative) and the three axes of its frame: forward (his look), right, up. */
    private static Vec3[] frame(AbstractClientPlayer player, Vec3 camera, float partialTick) {
        Vec3 look = player.getViewVector(partialTick);
        Vec3 right = look.cross(DoomDraw.UP);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        Vec3 eye = player.getEyePosition(partialTick).subtract(look.scale(0.4)).subtract(camera);
        return new Vec3[]{eye, look, right, up};
    }

    private static Vec3 point(Vec3[] f, double yaw, double pitch, double radius) {
        Vec3 dir = f[1].scale(Math.cos(yaw) * Math.cos(pitch)).add(f[2].scale(Math.sin(yaw) * Math.cos(pitch))).add(f[3].scale(Math.sin(pitch)));
        return f[0].add(dir.scale(radius));
    }

    private static float formed(AbstractClientPlayer player, PowerData data, float partialTick) {
        float p = data.chaosShieldProgress(player.level().getGameTime() + partialTick);
        return 1.0F - (1.0F - p) * (1.0F - p);
    }

    private static float flicker(PowerData data, float t) {
        float left = data.shieldStrength() / DoomAbilities.SHIELD_STRENGTH;
        if (left > 0.3F) {
            return 1.0F;
        }
        return 0.6F + 0.4F * Math.abs(Mth.sin(t * 1.7F));
    }

    static void light(AbstractClientPlayer player, PowerData data, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float g = formed(player, data, partialTick);
        if (g <= 0.01F) {
            return;
        }
        float fl = flicker(data, t);
        Vec3[] f = frame(player, camera, partialTick);
        int tint = DoomFx.GREEN;
        double hy = HALF_YAW * g;
        double hp = HALF_PITCH * g;
        for (int i = 0; i < NU; i++) {
            for (int j = 0; j < NV; j++) {
                double y0 = -hy + 2 * hy * i / NU;
                double y1 = -hy + 2 * hy * (i + 1) / NU;
                double p0 = -hp + 2 * hp * j / NV;
                double p1 = -hp + 2 * hp * (j + 1) / NV;
                DoomDraw.quad(pose, vc, point(f, y0, p0, RADIUS), point(f, y1, p0, RADIUS), point(f, y1, p1, RADIUS), point(f, y0, p1, RADIUS),
                        cell(y0, p0, hy, hp, t, tint, fl), cell(y1, p0, hy, hp, t, tint, fl), cell(y1, p1, hy, hp, t, tint, fl),
                        cell(y0, p1, hy, hp, t, tint, fl));
            }
        }
        // its burning edge
        int edge = DoomDraw.argb(DoomFx.CORE, 0.9F * fl);
        for (int i = 0; i < NU; i++) {
            double y0 = -hy + 2 * hy * i / NU;
            double y1 = -hy + 2 * hy * (i + 1) / NU;
            DoomDraw.ribbon(pose, vc, point(f, y0, hp, RADIUS), point(f, y1, hp, RADIUS), 0.08F, 0.08F, edge, edge);
            DoomDraw.ribbon(pose, vc, point(f, y0, -hp, RADIUS), point(f, y1, -hp, RADIUS), 0.08F, 0.08F, edge, edge);
        }
        for (int j = 0; j < NV; j++) {
            double p0 = -hp + 2 * hp * j / NV;
            double p1 = -hp + 2 * hp * (j + 1) / NV;
            DoomDraw.ribbon(pose, vc, point(f, hy, p0, RADIUS), point(f, hy, p1, RADIUS), 0.08F, 0.08F, edge, edge);
            DoomDraw.ribbon(pose, vc, point(f, -hy, p0, RADIUS), point(f, -hy, p1, RADIUS), 0.08F, 0.08F, edge, edge);
        }
        // the lattice of rings round its heart, and the spokes
        for (int ring = 1; ring <= 3; ring++) {
            double a = ring * 0.27 * g;
            Vec3 prev = null;
            for (int s = 0; s <= 36; s++) {
                double th = s * Math.PI * 2 / 36;
                double yaw = Math.cos(th) * a;
                double pit = Math.sin(th) * a;
                if (Math.abs(yaw) > hy || Math.abs(pit) > hp) {
                    prev = null;
                    continue;
                }
                Vec3 p = point(f, yaw, pit, RADIUS * 0.995);
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.05F, 0.05F, DoomDraw.argb(ring == 2 ? DoomFx.CORE : tint, 0.7F * fl),
                            DoomDraw.argb(tint, 0.7F * fl));
                }
                prev = p;
            }
        }
        for (int s = 0; s < 8; s++) {
            double th = s * Math.PI / 4 + t * 0.01;
            Vec3 prev = null;
            for (int k = 0; k <= 6; k++) {
                double a = 0.81 * g * k / 6.0;
                double yaw = Math.cos(th) * a;
                double pit = Math.sin(th) * a;
                if (Math.abs(yaw) > hy || Math.abs(pit) > hp) {
                    break;
                }
                Vec3 p = point(f, yaw, pit, RADIUS * 0.995);
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.035F, 0.035F, DoomDraw.argb(tint, 0.5F * fl), DoomDraw.argb(tint, 0.5F * fl));
                }
                prev = p;
            }
        }
        // the light behind the black sigil at its heart, and lightning along its face
        DoomDraw.glow(pose, vc, point(f, 0, 0, RADIUS * 0.99), 0.9F * g, DoomDraw.argb(DoomFx.CORE, 0.45F * fl));
        long step = (long) (t / 2.0F);
        RandomSource rs = RandomSource.create(player.getId() * 7907L + step);
        for (int i = 0; i < 2; i++) {
            Vec3 a = point(f, (rs.nextDouble() * 2 - 1) * hy, (rs.nextDouble() * 2 - 1) * hp, RADIUS);
            Vec3 b = point(f, (rs.nextDouble() * 2 - 1) * hy, (rs.nextDouble() * 2 - 1) * hp, RADIUS);
            EnergyGeometry.bolt(pose, vc, a, b, 0.04F, 0.25F, DoomDraw.argb(DoomFx.CORE, 0.6F * fl), step * 3 + i);
        }
    }

    /** The colour of a corner of its face: faint in the middle, bright at the edges, a wave of light flowing across. */
    private static int cell(double yaw, double pitch, double hy, double hp, float t, int tint, float fl) {
        double ey = Math.abs(yaw) / Math.max(hy, 1.0E-3);
        double ep = Math.abs(pitch) / Math.max(hp, 1.0E-3);
        float edge = (float) Math.pow(Math.max(ey, ep), 4.0);
        float wave = 0.5F + 0.5F * Mth.sin((float) (yaw * 5.0 + pitch * 3.0 - t * 0.2));
        float alpha = (0.07F + 0.35F * edge + 0.1F * wave) * fl;
        return DoomDraw.argb(DoomDraw.mix(tint, DoomFx.CORE, 0.3F * wave), alpha);
    }

    static void dark(AbstractClientPlayer player, PowerData data, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float g = formed(player, data, partialTick);
        if (g <= 0.01F) {
            return;
        }
        float fl = flicker(data, t);
        Vec3[] f = frame(player, camera, partialTick);
        int black = DoomDraw.argb(DoomFx.BLACK, 0.88F * fl);
        // the ring of runes turning on it
        int count = 12;
        double a = 0.54 * g;
        for (int i = 0; i < count; i++) {
            double th = t * 0.015 + i * Math.PI * 2 / count;
            double yaw = Math.cos(th) * a;
            double pit = Math.sin(th) * a;
            Vec3 p = point(f, yaw, pit, RADIUS * 0.985);
            Vec3 out = point(f, Math.cos(th) * (a + 0.05), Math.sin(th) * (a + 0.05), RADIUS * 0.985).subtract(p).normalize();
            Vec3 n = p.subtract(f[0]).normalize();
            Vec3 tangent = n.cross(out).normalize();
            DoomDraw.rune(pose, vc, i * 5 + 2, p, tangent, out, 0.32F * g, 0.055F, black);
        }
        // the great sigil at its heart: a ring, and Doom's rune within
        Vec3 heart = point(f, 0, 0, RADIUS * 0.985);
        DoomDraw.annulus(pose, vc, heart, f[2], f[3], 0.42F * g, 0.5F * g, black, black, 28);
        DoomDraw.rune(pose, vc, 8, heart, f[2], f[3], 0.6F * g, 0.08F, black);
    }
}
