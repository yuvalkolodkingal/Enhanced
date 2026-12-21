package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.render.EnergyGeometry;
import com.kolodkingal.enhanced.client.render.WorldEffectsRenderer;
import com.kolodkingal.enhanced.doom.DoomSpellEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The standing spells of Doom (3.29) as they are drawn: the Dark Rune Trap (a great circle of green light on the ground,
 * its rings turning against each other, a sigil within, pillars of light round its rim, black runes turning on the ground
 * and black runes rising out of it), the giant dome (a hemisphere of green light, brightest at its edges, its lattice
 * flowing, two bands of black runes turning round it in opposite ways) and the grip of a mob's Magic Throw.
 */
final class DoomSpells {
    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);

    private DoomSpells() {
    }

    static void light(Minecraft mc, ClientLevel level, DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float age = spell.tickCount + partialTick;
        float s = spell.strength(age);
        if (s <= 0.01F) {
            return;
        }
        switch (spell.kind()) {
            case DoomSpellEntity.RUNES -> runesLight(spell, pose, vc, camera, partialTick, age, s);
            case DoomSpellEntity.DOME -> domeLight(level, spell, pose, vc, camera, partialTick, age, s);
            case DoomSpellEntity.THROW -> {
                Entity held = level.getEntity(spell.heldId());
                Entity caster = level.getEntity(spell.casterId());
                if (held != null) {
                    Vec3 hand = caster instanceof AbstractClientPlayer p ? WorldEffectsRenderer.handPosition(mc, p, partialTick).subtract(camera)
                            : caster instanceof LivingEntity living ? living.getEyePosition(partialTick).add(living.getViewVector(partialTick).scale(0.7))
                            .add(0, -0.15, 0).subtract(camera) : null;
                    DoomFx.grip(pose, vc, hand, held, camera, partialTick, age, spell.tint(), spell.getId());
                }
            }
            default -> {
            }
        }
    }

    static void dark(Minecraft mc, ClientLevel level, DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float age = spell.tickCount + partialTick;
        float s = spell.strength(age);
        if (s <= 0.01F) {
            return;
        }
        switch (spell.kind()) {
            case DoomSpellEntity.RUNES -> runesDark(spell, pose, vc, camera, partialTick, age, s);
            case DoomSpellEntity.DOME -> domeDark(level, spell, pose, vc, camera, partialTick, age, s);
            case DoomSpellEntity.THROW -> {
                Entity held = level.getEntity(spell.heldId());
                if (held != null) {
                    DoomFx.gripDark(pose, vc, held, camera, partialTick, age, spell.getId());
                }
            }
            default -> {
            }
        }
    }

    private static Vec3 center(DoomSpellEntity spell, float partialTick, Vec3 camera) {
        return new Vec3(Mth.lerp(partialTick, spell.xo, spell.getX()), Mth.lerp(partialTick, spell.yo, spell.getY()),
                Mth.lerp(partialTick, spell.zo, spell.getZ())).subtract(camera);
    }

    // ---- the rune circle ----

    private static void runesLight(DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float age, float s) {
        int tint = spell.tint();
        float r = spell.radius() * (0.4F + 0.6F * Math.min(1.0F, age / 12.0F));
        Vec3 c = center(spell, partialTick, camera).add(0, 0.04, 0);
        float pulse = 0.85F + 0.15F * Mth.sin(age * 0.25F);
        // the floor of light, the great outer ring, the inner ring, the band between
        DoomDraw.disc(pose, vc, c, X, Z, r, DoomDraw.argb(tint, 0.10F * s), DoomDraw.argb(tint, 0.22F * s), 48);
        DoomDraw.annulus(pose, vc, c, X, Z, r - 0.32F, r, DoomDraw.argb(tint, 0.35F * s), DoomDraw.argb(DoomFx.CORE, 0.95F * s * pulse), 64);
        DoomDraw.annulus(pose, vc, c, X, Z, r, r + 0.5F, DoomDraw.argb(tint, 0.6F * s), DoomDraw.argb(tint, 0.0F), 64);
        DoomDraw.annulus(pose, vc, c, X, Z, r * 0.78F, r * 0.78F + 0.12F, DoomDraw.argb(DoomFx.CORE, 0.8F * s), DoomDraw.argb(tint, 0.6F * s), 56);
        DoomDraw.annulus(pose, vc, c, X, Z, r * 0.62F, r * 0.62F + 0.08F, DoomDraw.argb(tint, 0.75F * s), DoomDraw.argb(tint, 0.75F * s), 48);
        // the sigil within: two triangles turning, and the spokes
        float turn = age * 0.012F;
        for (int tri = 0; tri < 2; tri++) {
            for (int i = 0; i < 3; i++) {
                double a0 = turn * (tri == 0 ? 1 : -1) + tri * Math.PI / 3 + i * (Math.PI * 2 / 3);
                double a1 = a0 + Math.PI * 2 / 3;
                Vec3 p0 = c.add(Math.cos(a0) * r * 0.62, 0.01, Math.sin(a0) * r * 0.62);
                Vec3 p1 = c.add(Math.cos(a1) * r * 0.62, 0.01, Math.sin(a1) * r * 0.62);
                DoomDraw.stroke(pose, vc, p0, p1, DoomDraw.UP, 0.12F, DoomDraw.argb(tint, 0.8F * s));
            }
        }
        for (int i = 0; i < 12; i++) {
            double a = -turn * 0.5 + i * (Math.PI / 6);
            Vec3 p0 = c.add(Math.cos(a) * r * 0.80, 0.01, Math.sin(a) * r * 0.80);
            Vec3 p1 = c.add(Math.cos(a) * (r - 0.34), 0.01, Math.sin(a) * (r - 0.34));
            DoomDraw.stroke(pose, vc, p0, p1, DoomDraw.UP, 0.07F, DoomDraw.argb(DoomFx.CORE, 0.7F * s));
        }
        DoomDraw.disc(pose, vc, c.add(0, 0.01, 0), X, Z, r * 0.22F, DoomDraw.argb(DoomFx.CORE, 0.55F * s * pulse), DoomDraw.argb(tint, 0.0F), 24);
        // the pillars of light rising round the rim
        for (int i = 0; i < 16; i++) {
            double a = turn * 0.7 + i * (Math.PI / 8);
            float h = (1.2F + 0.8F * Mth.sin(age * 0.15F + i * 1.3F)) * s;
            Vec3 foot = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            DoomDraw.ribbon(pose, vc, foot, foot.add(0, h, 0), 0.22F, 0.02F, DoomDraw.argb(tint, 0.6F * s), DoomDraw.argb(tint, 0.0F));
        }
        // halos behind the rising runes, so the black stands out on light
        for (int i = 0; i < 10; i++) {
            Vec3 p = risingRune(c, r, i, age);
            float life = risingLife(i, age);
            DoomDraw.glow(pose, vc, p, 0.75F, DoomDraw.argb(tint, 0.55F * s * Mth.sin(life * Mth.PI)));
        }
        // crackles across the circle
        long step = (long) (age / 3.0F);
        net.minecraft.util.RandomSource rs = net.minecraft.util.RandomSource.create(spell.getId() * 977L + step);
        for (int i = 0; i < 2; i++) {
            double a0 = rs.nextDouble() * Math.PI * 2;
            double a1 = a0 + (rs.nextDouble() - 0.5) * 2.0;
            EnergyGeometry.bolt(pose, vc, c.add(Math.cos(a0) * r, 0.05, Math.sin(a0) * r), c.add(Math.cos(a1) * r * 0.6, 0.05, Math.sin(a1) * r * 0.6),
                    0.05F, 0.4F, DoomDraw.argb(DoomFx.CORE, 0.8F * s), step * 5 + i);
        }
    }

    private static Vec3 risingRune(Vec3 c, float r, int i, float age) {
        double a = i * 2.39996;
        double d = r * (0.3 + 0.6 * ((i * 0.618) % 1.0));
        float life = risingLife(i, age);
        return c.add(Math.cos(a) * d, 0.3 + life * 2.6, Math.sin(a) * d);
    }

    private static float risingLife(int i, float age) {
        return ((age / 50.0F) + i * 0.137F) % 1.0F;
    }

    private static void runesDark(DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float age, float s) {
        float r = spell.radius() * (0.4F + 0.6F * Math.min(1.0F, age / 12.0F));
        Vec3 c = center(spell, partialTick, camera).add(0, 0.06, 0);
        float turn = age * 0.012F;
        int black = DoomDraw.argb(DoomFx.BLACK, 0.92F * s);
        // the ring of runes on the ground between the two rings, turning against the sigil
        int count = 18;
        float band = (r - 0.32F + r * 0.78F + 0.12F) * 0.5F;
        float size = Math.min(0.9F, (r - 0.32F - r * 0.78F - 0.12F) * 0.85F);
        for (int i = 0; i < count; i++) {
            double a = -turn + i * (Math.PI * 2 / count);
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 tangent = new Vec3(-Math.sin(a), 0, Math.cos(a));
            DoomDraw.rune(pose, vc, i * 5 + spell.getId(), c.add(dir.scale(band)), tangent, dir, size, 0.09F, black);
        }
        // the black runes rising out of it and fading
        for (int i = 0; i < 10; i++) {
            Vec3 p = risingRune(c, r, i, age);
            float life = risingLife(i, age);
            Vec3[] f = DoomDraw.facing(p);
            DoomDraw.rune(pose, vc, i * 3 + 1, p, f[0], f[1], 0.65F, 0.1F, DoomDraw.argb(DoomFx.BLACK, 0.95F * s * Mth.sin(life * Mth.PI)));
        }
        // a dark rim just outside the light
        DoomDraw.annulus(pose, vc, c.add(0, -0.01, 0), X, Z, r + 0.45F, r + 0.95F, DoomDraw.argb(DoomFx.BLACK, 0.45F * s), DoomDraw.argb(DoomFx.BLACK, 0.0F), 64);
    }

    // ---- the dome ----

    /** (3.29.3) The latitudes of the dome's four bands of runes (two above its equator, two below). */
    private static final double[] BANDS = {0.32, 0.72, -0.32, -0.72};

    private static Vec3 domeCenter(ClientLevel level, DoomSpellEntity spell, Vec3 camera, float partialTick) {
        Entity caster = level.getEntity(spell.casterId());
        if (caster != null) {
            // (3.29.3) a whole sphere round him, its middle at his waist
            return new Vec3(Mth.lerp(partialTick, caster.xo, caster.getX()), Mth.lerp(partialTick, caster.yo, caster.getY()) + DoomSpellEntity.DOME_LIFT,
                    Mth.lerp(partialTick, caster.zo, caster.getZ())).subtract(camera);
        }
        return center(spell, partialTick, camera);
    }

    private static void domeLight(ClientLevel level, DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float age,
                                  float s) {
        int tint = spell.tint();
        float grow = Math.min(1.0F, age / 10.0F);
        float ease = 1.0F - (1.0F - grow) * (1.0F - grow) * (1.0F - grow);
        float r = spell.radius() * ease;
        Vec3 c = domeCenter(level, spell, camera, partialTick);
        int segs = 40;
        int rings = 14;
        // the shell: faint face-on, bright edge-on; a light flowing up it in waves. (3.29.3, Yuval) a whole sphere, with
        // its floor under him too: flying, nothing comes at him from below either
        for (int ring = -rings; ring < rings; ring++) {
            double lat0 = Math.PI * 0.5 * ring / rings;
            double lat1 = Math.PI * 0.5 * (ring + 1) / rings;
            for (int seg = 0; seg < segs; seg++) {
                double lon0 = Math.PI * 2 * seg / segs;
                double lon1 = Math.PI * 2 * (seg + 1) / segs;
                Vec3 a = DoomDraw.onSphere(c, r, lat0, lon0);
                Vec3 b = DoomDraw.onSphere(c, r, lat0, lon1);
                Vec3 cc = DoomDraw.onSphere(c, r, lat1, lon1);
                Vec3 d = DoomDraw.onSphere(c, r, lat1, lon0);
                DoomDraw.quad(pose, vc, a, b, cc, d, shell(c, a, r, age, lat0, lon0, tint, s), shell(c, b, r, age, lat0, lon1, tint, s),
                        shell(c, cc, r, age, lat1, lon1, tint, s), shell(c, d, r, age, lat1, lon0, tint, s));
            }
        }
        // the lattice: meridians and parallels of brighter light
        for (int i = 0; i < 12; i++) {
            double lon = i * (Math.PI / 6) + age * 0.004;
            Vec3 prev = null;
            for (int j = -10; j <= 10; j++) {
                Vec3 p = DoomDraw.onSphere(c, r * 1.002, Math.PI * 0.5 * j / 10.0 * 0.97, lon);
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.07F, 0.07F, DoomDraw.argb(tint, 0.45F * s), DoomDraw.argb(tint, 0.45F * s));
                }
                prev = p;
            }
        }
        for (double lat : new double[]{-1.15, -0.85, -0.5, -0.18, 0.18, 0.5, 0.85, 1.15}) {
            Vec3 prev = null;
            for (int i = 0; i <= 40; i++) {
                Vec3 p = DoomDraw.onSphere(c, r * 1.002, lat, i * Math.PI * 2 / 40);
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.06F, 0.06F, DoomDraw.argb(DoomFx.CORE, 0.35F * s), DoomDraw.argb(DoomFx.CORE, 0.35F * s));
                }
                prev = p;
            }
        }
        // its burning equator, and the light behind the bands of runes (two above, two below)
        Vec3 prevEq = null;
        for (int i = 0; i <= 64; i++) {
            Vec3 p = DoomDraw.onSphere(c, r * 1.003, 0.0, i * Math.PI * 2 / 64);
            if (prevEq != null) {
                DoomDraw.ribbon(pose, vc, prevEq, p, 0.22F, 0.22F, DoomDraw.argb(DoomFx.CORE, 0.8F * s), DoomDraw.argb(tint, 0.6F * s));
            }
            prevEq = p;
        }
        for (int band = 0; band < 4; band++) {
            double lat = BANDS[band];
            Vec3 prev = null;
            for (int i = 0; i <= 48; i++) {
                Vec3 p = DoomDraw.onSphere(c, r * 1.004, lat, i * Math.PI * 2 / 48);
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.9F, 0.9F, DoomDraw.argb(tint, 0.3F * s), DoomDraw.argb(tint, 0.3F * s));
                }
                prev = p;
            }
        }
        // crackles over its face
        long step = (long) (age / 3.0F);
        net.minecraft.util.RandomSource rs = net.minecraft.util.RandomSource.create(spell.getId() * 313L + step);
        for (int i = 0; i < 2; i++) {
            double lat = (rs.nextDouble() * 2.0 - 1.0) * 1.3;
            double lon = rs.nextDouble() * Math.PI * 2;
            Vec3 a = DoomDraw.onSphere(c, r, lat, lon);
            Vec3 b = DoomDraw.onSphere(c, r, Math.max(0, lat + (rs.nextDouble() - 0.5) * 0.5), lon + (rs.nextDouble() - 0.5) * 0.6);
            EnergyGeometry.bolt(pose, vc, a, b, 0.07F, 0.4F, DoomDraw.argb(DoomFx.CORE, 0.85F * s), step * 3 + i);
        }
    }

    /** The colour of the dome's shell at {@code p}: faint face-on, bright edge-on and at its foot, a slow wave of light. */
    private static int shell(Vec3 c, Vec3 p, float r, float age, double lat, double lon, int tint, float s) {
        Vec3 n = p.subtract(c).scale(1.0 / Math.max(r, 0.01F));
        float rim = DoomDraw.rim(n, p);
        float wave = 0.5F + 0.5F * Mth.sin((float) (lat * 6.0 - age * 0.12 + Math.sin(lon * 3.0) * 0.6));
        float foot = (float) Math.max(0.0, 1.0 - Math.abs(lat) * 3.0);
        float alpha = (0.04F + 0.42F * rim * rim + 0.08F * wave + 0.2F * foot) * s;
        int color = DoomDraw.mix(tint, DoomFx.CORE, 0.25F * wave);
        return DoomDraw.argb(color, alpha);
    }

    private static void domeDark(ClientLevel level, DoomSpellEntity spell, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float age,
                                 float s) {
        float grow = Math.min(1.0F, age / 10.0F);
        float ease = 1.0F - (1.0F - grow) * (1.0F - grow) * (1.0F - grow);
        float r = spell.radius() * ease;
        Vec3 c = domeCenter(level, spell, camera, partialTick);
        int black = DoomDraw.argb(DoomFx.BLACK, 0.9F * s);
        // two bands of black runes turning round it, each its own way
        for (int band = 0; band < 4; band++) {
            double lat = BANDS[band];
            int count = Math.abs(lat) < 0.5 ? 26 : 18;
            double turn = (band % 2 == 0 ? 1 : -1) * age * 0.01;
            for (int i = 0; i < count; i++) {
                double lon = turn + i * Math.PI * 2 / count;
                Vec3 p = DoomDraw.onSphere(c, r * 1.01, lat, lon);
                Vec3 east = new Vec3(-Math.sin(lon), 0, Math.cos(lon));
                Vec3 north = new Vec3(-Math.cos(lon) * Math.sin(lat), Math.cos(lat), -Math.sin(lon) * Math.sin(lat));
                DoomDraw.rune(pose, vc, i * 7 + band, p, east, north, 0.7F, 0.11F, black);
            }
            // the band's dark edges
            for (int edge = -1; edge <= 1; edge += 2) {
                Vec3 prev = null;
                for (int i = 0; i <= 48; i++) {
                    Vec3 p = DoomDraw.onSphere(c, r * 1.008, lat + edge * 0.085, i * Math.PI * 2 / 48);
                    if (prev != null) {
                        DoomDraw.ribbon(pose, vc, prev, p, 0.08F, 0.08F, DoomDraw.argb(DoomFx.BLACK, 0.7F * s), DoomDraw.argb(DoomFx.BLACK, 0.7F * s));
                    }
                    prev = p;
                }
            }
        }
        // the great sigil of Doom on its crown, and under its floor
        for (int pole = -1; pole <= 1; pole += 2) {
            Vec3 at = c.add(0, pole * r * 1.01, 0);
            DoomDraw.annulus(pose, vc, at, X, Z, 0.9F, 1.05F, black, black, 32);
            DoomDraw.rune(pose, vc, 8, at, X, Z, 1.4F, 0.14F, black);
        }
    }
}
