package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.client.render.EnergyGeometry;
import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.client.render.HandTracker;
import com.kolodkingal.enhanced.client.render.WorldEffectsRenderer;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.doom.DoomBoltEntity;
import com.kolodkingal.enhanced.doom.DoomMagic;
import com.kolodkingal.enhanced.doom.DoomSpellEntity;
import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.strange.SlingPortalEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Doctor Doom's magic as every player sees it (3.29), drawn in the world from {@code WorldEffectsRenderer} and ticked by
 * his {@code HeroClient}. Emerald light with a black heart, crackling green lightning, black smoke and black runes:
 * <ul>
 * <li>the orbs (a glowing green sphere, a black core, sparks of lightning, a tapering trail) and the barrage's great bolts
 * (a roaring core in swirling strands and black smoke) of every {@link DoomBoltEntity};</li>
 * <li>the standing spells of every {@link DoomSpellEntity}: the rune circle (rings of green light, black runes turning on
 * the ground and rising out of it), the dome (a green hemisphere with turning bands of black runes) and a Magic Throw's
 * grip (chains of magic, rings round what it holds);</li>
 * <li>on each Doom: his crackling casting hand, both palms pouring the torrent, the curved one-way shield of runes before
 * him, the aura of the powers he took, and the chains round what his Magic Throw holds;</li>
 * <li>the moments the server tells ({@link DoomFxPayload}): smoke, the shock ring, the rot, the blade's slashes, the
 * portals, the drain, a mob's cast and the shield's ripples.</li>
 * </ul>
 * Light is additive ({@code ENERGY_BEAM}); black is drawn after it, see-through ({@code ENERGY_VEIL}).
 */
public final class DoomFx {
    static final int GREEN = DoomMagic.DOOM_GREEN;
    static final int CORE = DoomMagic.DOOM_CORE;
    static final int BLACK = DoomMagic.DOOM_BLACK;
    static final int DEEP = 0x0E7A2E;
    private static final double DRAW_DISTANCE = 160.0;
    private static final int TRAIL = 9;

    private record Moment(int kind, int entityId, Vec3 a, Vec3 b, int arg, int arg2, long start, int life) {
    }

    private static final List<Moment> MOMENTS = new ArrayList<>();
    /** The rotting: entity id to until (game time). */
    private static final Map<Integer, Long> ROT = new HashMap<>();
    /** A mob caster's crackling hand: entity id to until. */
    private static final Map<Integer, Long> CASTS = new HashMap<>();
    /** The last positions of each bolt, newest first. */
    private static final Map<Integer, ArrayDeque<Vec3>> TRAILS = new HashMap<>();
    /** Whether each Doom with his blade out was swinging last tick (a new swing draws a slash). */
    private static final Map<Integer, Boolean> SWINGING = new HashMap<>();

    private DoomFx() {
    }

    // ------------------------------------------------------------------------------------------------------------
    // What the server says

    public static void onPayload(DoomFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        switch (p.kind()) {
            case DoomFxPayload.SMOKE -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, 34));
            case DoomFxPayload.RING -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, 16));
            case DoomFxPayload.ROT -> ROT.merge(p.entityId(), now + p.arg(), Math::max);
            case DoomFxPayload.SLASH -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, 8));
            case DoomFxPayload.PORTAL -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, 40));
            case DoomFxPayload.DRAIN -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, Math.max(10, p.arg2())));
            case DoomFxPayload.CAST -> {
                CASTS.merge(p.entityId(), now + p.arg(), Math::max);
                if (p.arg2() == 1) {
                    MOMENTS.add(new Moment(DoomFxPayload.PORTAL, p.entityId(), p.a(), Vec3.ZERO, GREEN, 1, now, 40));
                }
            }
            case DoomFxPayload.SHIELD_HIT -> {
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), p.arg2(), now, p.arg() == 1 ? 18 : 12));
                RandomSource r = level.random;
                int n = p.arg() == 1 ? 50 : 10;
                for (int i = 0; i < n; i++) {
                    Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(0.1 + r.nextDouble() * (p.arg() == 1 ? 0.5 : 0.2));
                    level.addParticle(new EnergyParticleOptions(i % 4 == 0 ? CORE : (p.arg2() == 0 ? GREEN : p.arg2()), 0.6F),
                            p.a().x, p.a().y, p.a().z, v.x, v.y, v.z);
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Every client tick

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        DoomLayer.tick(level);
        long now = level.getGameTime();
        MOMENTS.removeIf(m -> now - m.start() > m.life() + 2);
        ROT.values().removeIf(until -> until < now);
        CASTS.values().removeIf(until -> until < now);
        RandomSource r = level.random;
        // the trails of the bolts
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof DoomBoltEntity bolt && bolt.flying()) {
                ArrayDeque<Vec3> trail = TRAILS.computeIfAbsent(bolt.getId(), k -> new ArrayDeque<>());
                trail.addFirst(bolt.position().add(0, bolt.getBbHeight() * 0.5, 0));
                while (trail.size() > TRAIL) {
                    trail.removeLast();
                }
                seen.add(bolt.getId());
            } else if (e instanceof DoomSpellEntity spell) {
                spellParticles(level, spell, r);
            }
        }
        TRAILS.keySet().retainAll(seen);
        // the rot: green decay and black ash rising off what it eats
        for (Map.Entry<Integer, Long> rot : ROT.entrySet()) {
            if (level.getEntity(rot.getKey()) instanceof LivingEntity victim && victim.isAlive()) {
                if (r.nextInt(2) == 0) {
                    level.addParticle(new EnergyParticleOptions(r.nextInt(3) == 0 ? 0x7CFF3A : DEEP, 0.45F), victim.getRandomX(0.6),
                            victim.getY() + r.nextDouble() * victim.getBbHeight(), victim.getRandomZ(0.6), 0, 0.03 + r.nextDouble() * 0.02, 0);
                }
                if (r.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, victim.getRandomX(0.5), victim.getY() + r.nextDouble() * victim.getBbHeight(),
                            victim.getRandomZ(0.5), 0, 0.02, 0);
                }
                if (r.nextInt(12) == 0) {
                    level.addParticle(ParticleTypes.SCULK_SOUL, victim.getRandomX(0.4), victim.getY() + victim.getBbHeight() * 0.6,
                            victim.getRandomZ(0.4), 0, 0.03, 0);
                }
            }
        }
        // the casters: sparks from the hands, motes of the aura, the blade's new swings
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.power() != Power.DOCTOR_DOOM && data.power() != Power.DOOM_WITCH) {
                SWINGING.remove(player.getId());
                continue;
            }
            int tint = tint(player, data);
            if (data.is(Live.DOOM_CASTING) || data.is(Live.DOOM_BARRAGE)) {
                Vec3 hand = WorldEffectsRenderer.handPosition(mc, player, 1.0F);
                for (int i = 0; i < (data.is(Live.DOOM_BARRAGE) ? 4 : 2); i++) {
                    Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).scale(0.04);
                    level.addParticle(new EnergyParticleOptions(i == 0 ? CORE : tint, 0.35F), hand.x, hand.y, hand.z, v.x, v.y + 0.02, v.z);
                }
                if (r.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, hand.x, hand.y, hand.z, 0, 0.02, 0);
                }
            }
            if (data.is(Live.DOOM_EMPOWERED) && r.nextInt(2) == 0) {
                double a = r.nextDouble() * Math.PI * 2;
                level.addParticle(new EnergyParticleOptions(r.nextBoolean() ? GREEN : CORE, 0.5F), player.getX() + Math.cos(a) * 0.6,
                        player.getY() + r.nextDouble() * 0.4, player.getZ() + Math.sin(a) * 0.6, 0, 0.06 + r.nextDouble() * 0.04, 0);
                if (r.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SQUID_INK, player.getX() + Math.cos(a) * 0.5, player.getY() + 0.2,
                            player.getZ() + Math.sin(a) * 0.5, 0, 0.05, 0);
                }
            }
            if (data.is(Live.DOOM_BLADE)) {
                boolean swinging = player.swinging;
                Boolean was = SWINGING.put(player.getId(), swinging);
                if (swinging && (was == null || !was)) {
                    Vec3 look = player.getLookAngle();
                    MOMENTS.add(new Moment(DoomFxPayload.SLASH, player.getId(), player.getEyePosition().add(look.scale(1.6)).add(0, -0.35, 0),
                            look, GREEN, 1, now, 8));
                }
                if (r.nextInt(3) == 0) {
                    Vec3 hand = HandTracker.hand(player, HumanoidArm.RIGHT, 1.0F);
                    if (hand != null) {
                        level.addParticle(new EnergyParticleOptions(GREEN, 0.3F), hand.x, hand.y, hand.z, 0, -0.01, 0);
                    }
                }
            } else {
                SWINGING.remove(player.getId());
            }
        }
    }

    private static void spellParticles(ClientLevel level, DoomSpellEntity spell, RandomSource r) {
        float radius = spell.radius();
        Vec3 c = spell.position();
        switch (spell.kind()) {
            case DoomSpellEntity.RUNES -> {
                for (int i = 0; i < 3; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double d = Math.sqrt(r.nextDouble()) * radius;
                    level.addParticle(new EnergyParticleOptions(i == 0 ? CORE : spell.tint(), 0.4F), c.x + Math.cos(a) * d, c.y + 0.05,
                            c.z + Math.sin(a) * d, 0, 0.04 + r.nextDouble() * 0.05, 0);
                }
                if (r.nextInt(2) == 0) {
                    double a = r.nextDouble() * Math.PI * 2;
                    level.addParticle(ParticleTypes.SQUID_INK, c.x + Math.cos(a) * radius * 0.9, c.y + 0.1, c.z + Math.sin(a) * radius * 0.9,
                            0, 0.06, 0);
                }
            }
            case DoomSpellEntity.DOME -> {
                if (r.nextInt(2) == 0) {
                    double lon = r.nextDouble() * Math.PI * 2;
                    double lat = r.nextDouble() * Math.PI * 0.5;
                    Vec3 p = DoomDraw.onSphere(c, radius, lat, lon);
                    level.addParticle(new EnergyParticleOptions(spell.tint(), 0.45F), p.x, p.y, p.z, 0, -0.01, 0);
                }
            }
            default -> {
            }
        }
    }

    public static void clear() {
        MOMENTS.clear();
        ROT.clear();
        CASTS.clear();
        TRAILS.clear();
        SWINGING.clear();
        DoomLayer.clear();
    }

    /** The tint of a player's magic. */
    static int tint(AbstractClientPlayer player, PowerData data) {
        return data.power() == Power.DOOM_WITCH ? com.kolodkingal.enhanced.doom.DoomWitch.tint(player) : GREEN;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Drawing

    /** Draws it all (from WorldEffectsRenderer, after the beams; it ends its own batches). */
    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        List<DoomBoltEntity> bolts = new ArrayList<>();
        List<DoomSpellEntity> spells = new ArrayList<>();
        List<LivingEntity> casters = new ArrayList<>();
        List<SlingPortalEntity> tears = new ArrayList<>();
        for (Entity e : level.entitiesForRendering()) {
            if (e.position().distanceToSqr(camera) > DRAW_DISTANCE * DRAW_DISTANCE) {
                continue;
            }
            if (e instanceof DoomBoltEntity bolt && bolt.flying()) {
                bolts.add(bolt);
            } else if (e instanceof DoomSpellEntity spell) {
                spells.add(spell);
            } else if (e instanceof SlingPortalEntity portal && portal.tear()) {
                tears.add(portal);
            } else if (e instanceof DoomWitchEntity witch && witch.casting() != 0 && witch.disguise().isEmpty()) {
                casters.add(witch);
            } else if (CASTS.containsKey(e.getId()) && e instanceof LivingEntity living && !(e instanceof AbstractClientPlayer)) {
                casters.add(living);
            }
        }
        List<AbstractClientPlayer> dooms = new ArrayList<>();
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if ((data.power() == Power.DOCTOR_DOOM || data.power() == Power.DOOM_WITCH) && !player.isInvisible()
                    && player.position().distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                dooms.add(player);
            }
        }
        if (bolts.isEmpty() && spells.isEmpty() && casters.isEmpty() && dooms.isEmpty() && MOMENTS.isEmpty() && ROT.isEmpty()
                && tears.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        float t = now + partialTick;
        // ---- the light ----
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (DoomSpellEntity spell : spells) {
            DoomSpells.light(mc, level, spell, pose, glow, camera, partialTick, t);
        }
        for (DoomBoltEntity bolt : bolts) {
            boltLight(bolt, pose, glow, camera, partialTick, t);
        }
        for (AbstractClientPlayer player : dooms) {
            casterLight(mc, player, Powers.get(player), pose, glow, camera, partialTick, t);
        }
        for (LivingEntity caster : casters) {
            mobCastLight(caster, pose, glow, camera, partialTick, t);
        }
        for (Moment m : MOMENTS) {
            momentLight(level, m, pose, glow, camera, partialTick, t);
        }
        for (SlingPortalEntity portal : tears) {
            Vec3[] f = tearFrame(portal, camera, partialTick);
            float age = portal.tickCount + partialTick;
            tearLight(pose, glow, f[0], f[1], tearOpen(portal, age), age, t, portal.tint() < 0 ? GREEN : portal.tint(),
                    portal.getId());
        }
        rotLight(level, pose, glow, camera, partialTick, t);
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
        // ---- the black ----
        VertexConsumer veil = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        for (DoomSpellEntity spell : spells) {
            DoomSpells.dark(mc, level, spell, pose, veil, camera, partialTick, t);
        }
        for (DoomBoltEntity bolt : bolts) {
            boltDark(bolt, pose, veil, camera, partialTick, t);
        }
        for (AbstractClientPlayer player : dooms) {
            casterDark(mc, player, Powers.get(player), pose, veil, camera, partialTick, t);
        }
        for (Moment m : MOMENTS) {
            momentDark(level, m, pose, veil, camera, partialTick, t);
        }
        for (SlingPortalEntity portal : tears) {
            Vec3[] f = tearFrame(portal, camera, partialTick);
            float age = portal.tickCount + partialTick;
            tearDark(pose, veil, f[0], f[1], tearOpen(portal, age), age);
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
    }

    // ---- the bolts ----

    private static Vec3 at(Entity e, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, e.xo, e.getX()), Mth.lerp(partialTick, e.yo, e.getY()) + e.getBbHeight() * 0.5,
                Mth.lerp(partialTick, e.zo, e.getZ()));
    }

    private static void boltLight(DoomBoltEntity bolt, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        Vec3 c = at(bolt, partialTick).subtract(camera);
        int tint = bolt.tint();
        boolean big = bolt.barrage();
        float pulse = 0.85F + 0.15F * Mth.sin(t * 1.7F + bolt.getId());
        float r = big ? 0.55F : 0.27F;
        orb(pose, vc, c, r, big ? 0.22F : 0.18F, pulse, tint, CORE, 1.0F);
        if (big) {
            DoomDraw.glow(pose, vc, c, r * 0.9F, DoomDraw.argb(CORE, 0.85F));
        }
        // its trail
        ArrayDeque<Vec3> trail = TRAILS.get(bolt.getId());
        if (trail != null && trail.size() > 1) {
            List<Vec3> points = new ArrayList<>(trail);
            points.set(0, c.add(camera));
            trail(pose, vc, points, camera, big ? 1.1F : 0.42F, tint, CORE);
            if (big) {
                // the swirling strands of the torrent round its path
                Vec3 axis = points.get(0).subtract(points.get(points.size() - 1));
                if (axis.lengthSqr() > 1.0E-4) {
                    Vec3[] pl = DoomDraw.plane(axis);
                    for (int s = 0; s < 3; s++) {
                        Vec3 prev = null;
                        for (int i = 0; i < points.size(); i++) {
                            float k = (float) i / (points.size() - 1);
                            double ang = t * 0.9 + s * (Math.PI * 2 / 3) + k * 5.0;
                            double rad = 0.55 * (1.0 - 0.6 * k);
                            Vec3 p = points.get(i).subtract(camera).add(pl[0].scale(Math.cos(ang) * rad)).add(pl[1].scale(Math.sin(ang) * rad));
                            if (prev != null) {
                                DoomDraw.ribbon(pose, vc, prev, p, 0.16F * (1 - k), 0.12F * (1 - k), DoomDraw.argb(s == 0 ? CORE : tint, 0.75F * (1 - k)),
                                        DoomDraw.argb(tint, 0.6F * (1 - k)));
                            }
                            prev = p;
                        }
                    }
                }
            }
        }
        arcs(pose, vc, c, r, big ? 5 : 3, big ? 0.9F : 0.4F, big ? 0.8F : 0.35F, big ? 0.05F : 0.03F, tint, CORE, 1.0F,
                bolt.getId() * 7919L + (long) (t / 2.0F));
    }

    /** A ball of light at {@code c}: its halo, its body, its bright rim ({@code core}: the pale colour of its heart). */
    static void orb(Matrix4f pose, VertexConsumer vc, Vec3 c, float r, float halo, float pulse, int tint, int core, float alpha) {
        DoomDraw.glow(pose, vc, c, r * 3.6F * pulse, DoomDraw.argb(tint, halo * alpha));
        DoomDraw.glow(pose, vc, c, r * 2.0F, DoomDraw.argb(tint, 0.55F * alpha));
        EnergyGeometry.veil(pose, vc, c, r, 12, 8, tint, 0.25F * alpha, 0.95F * alpha);
        EnergyGeometry.veil(pose, vc, c, r * 0.82F, 10, 6, core, 0.05F * alpha, 0.6F * alpha);
    }

    /** The tapering trail of light through {@code points} (in the world, newest first). */
    static void trail(Matrix4f pose, VertexConsumer vc, List<Vec3> points, Vec3 camera, float width, int tint, int core) {
        for (int i = 1; i < points.size(); i++) {
            float k0 = 1.0F - (float) (i - 1) / (points.size() - 1);
            float k1 = 1.0F - (float) i / (points.size() - 1);
            Vec3 a = points.get(i - 1).subtract(camera);
            Vec3 b = points.get(i).subtract(camera);
            DoomDraw.ribbon(pose, vc, a, b, width * k0, width * k1, DoomDraw.argb(tint, 0.55F * k0), DoomDraw.argb(tint, 0.55F * k1));
            DoomDraw.ribbon(pose, vc, a, b, width * 0.35F * k0, width * 0.35F * k1, DoomDraw.argb(core, 0.7F * k0), DoomDraw.argb(core, 0.7F * k1));
        }
    }

    /** Lightning crackling out of a ball of light: {@code count} arcs, each {@code min} to {@code min + more} long. */
    static void arcs(Matrix4f pose, VertexConsumer vc, Vec3 c, float r, int count, float min, float more, float width, int tint, int core,
                     float alpha, long seed) {
        RandomSource rs = RandomSource.create(seed);
        for (int i = 0; i < count; i++) {
            Vec3 dir = new Vec3(rs.nextGaussian(), rs.nextGaussian(), rs.nextGaussian()).normalize();
            float len = min + rs.nextFloat() * more;
            EnergyGeometry.bolt(pose, vc, c.add(dir.scale(r * 0.6)), c.add(dir.scale(r + len)), width, 0.25F,
                    DoomDraw.argb(i % 2 == 0 ? core : tint, 0.9F * alpha), seed + i * 31L);
        }
    }

    private static void boltDark(DoomBoltEntity bolt, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        Vec3 c = at(bolt, partialTick).subtract(camera);
        boolean big = bolt.barrage();
        if (!big) {
            // the black heart of the orb
            EnergyGeometry.veil(pose, vc, c, 0.13F, 10, 6, BLACK, 0.92F, 0.08F);
            return;
        }
        // the black smoke wrapping the great bolt, churning
        Vec3[] f = DoomDraw.facing(c);
        for (int i = 0; i < 5; i++) {
            float a = t * 0.25F + i * 1.26F;
            Vec3 off = f[0].scale(Mth.cos(a) * 0.45).add(f[1].scale(Mth.sin(a) * 0.38));
            DoomDraw.disc(pose, vc, c.add(off), f[0], f[1], 0.55F + 0.12F * DoomDraw.wobble(i, t), DoomDraw.argb(BLACK, 0.42F), BLACK & 0xFFFFFF, 10);
        }
        ArrayDeque<Vec3> trail = TRAILS.get(bolt.getId());
        if (trail != null) {
            int i = 0;
            for (Vec3 p : trail) {
                if (i > 0 && i % 2 == 0) {
                    float k = (float) i / TRAIL;
                    Vec3 q = p.subtract(camera);
                    Vec3[] g = DoomDraw.facing(q);
                    DoomDraw.disc(pose, vc, q, g[0], g[1], 0.45F + 0.5F * k, DoomDraw.argb(BLACK, 0.35F * (1 - k)), BLACK & 0xFFFFFF, 10);
                }
                i++;
            }
        }
        EnergyGeometry.veil(pose, vc, c, 0.2F, 10, 6, BLACK, 0.55F, 0.05F);
    }

    // ---- the casters ----

    private static Vec3 offHand(Minecraft mc, AbstractClientPlayer player, float partialTick) {
        HumanoidArm off = player.getMainArm().getOpposite();
        Vec3 tracked = HandTracker.hand(player, off, partialTick);
        if (tracked != null) {
            return tracked;
        }
        Vec3 main = WorldEffectsRenderer.handPosition(mc, player, partialTick);
        Vec3 look = player.getViewVector(partialTick);
        Vec3 right = look.cross(DoomDraw.UP);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        return main.subtract(right.scale(0.5));
    }

    private static void casterLight(Minecraft mc, AbstractClientPlayer player, PowerData data, Matrix4f pose, VertexConsumer vc, Vec3 camera,
                                    float partialTick, float t) {
        int tint = tint(player, data);
        boolean barrage = data.is(Live.DOOM_BARRAGE);
        Vec3 look = player.getViewVector(partialTick);
        if (data.is(Live.DOOM_CASTING) || barrage || data.is(Live.DOOM_SUMMONING)) {
            Vec3 hand = WorldEffectsRenderer.handPosition(mc, player, partialTick).subtract(camera);
            crackle(pose, vc, hand, tint, player.getId(), t, barrage ? 1.4F : 1.0F);
            if (barrage || data.is(Live.DOOM_SUMMONING)) {
                Vec3 off = offHand(mc, player, partialTick).subtract(camera);
                crackle(pose, vc, off, tint, player.getId() + 17, t, barrage ? 1.4F : 1.0F);
                if (barrage) {
                    torrent(pose, vc, hand, off, look, tint, player.getId(), t);
                }
            }
        }
        if (data.chaosShieldActive() && data.has(HeroAbility.DOOM_SHIELD)) {
            DoomShield.light(player, data, pose, vc, camera, partialTick, t);
        }
        if (data.is(Live.DOOM_EMPOWERED)) {
            aura(player, pose, vc, camera, partialTick, t, tint);
        }
        if (data.heldEntityId() != -1 && data.has(HeroAbility.DOOM_THROW) && player.level().getEntity(data.heldEntityId()) instanceof Entity held) {
            Vec3 hand = WorldEffectsRenderer.handPosition(mc, player, partialTick).subtract(camera);
            grip(pose, vc, hand, held, camera, partialTick, t, tint, player.getId());
        }
    }

    private static void casterDark(Minecraft mc, AbstractClientPlayer player, PowerData data, Matrix4f pose, VertexConsumer vc, Vec3 camera,
                                   float partialTick, float t) {
        if (data.chaosShieldActive() && data.has(HeroAbility.DOOM_SHIELD)) {
            DoomShield.dark(player, data, pose, vc, camera, partialTick, t);
        }
        if (data.is(Live.DOOM_CASTING) || data.is(Live.DOOM_BARRAGE)) {
            Vec3 hand = WorldEffectsRenderer.handPosition(mc, player, partialTick).subtract(camera);
            EnergyGeometry.veil(pose, vc, hand, 0.07F, 8, 5, BLACK, 0.9F, 0.1F);
        }
        if (data.is(Live.DOOM_EMPOWERED)) {
            // black wisps rising in the aura
            Vec3 base = new Vec3(Mth.lerp(partialTick, player.xo, player.getX()), Mth.lerp(partialTick, player.yo, player.getY()),
                    Mth.lerp(partialTick, player.zo, player.getZ())).subtract(camera);
            for (int s = 0; s < 2; s++) {
                Vec3 prev = null;
                for (int i = 0; i <= 10; i++) {
                    float k = i / 10.0F;
                    double a = t * 0.12 + s * Math.PI + k * 4.0;
                    Vec3 p = base.add(Math.cos(a) * 0.62, k * 2.0, Math.sin(a) * 0.62);
                    if (prev != null) {
                        DoomDraw.ribbon(pose, vc, prev, p, 0.12F, 0.12F, DoomDraw.argb(BLACK, 0.45F * Mth.sin(k * Mth.PI)), DoomDraw.argb(BLACK, 0.45F * Mth.sin(k * Mth.PI)));
                    }
                    prev = p;
                }
            }
        }
        if (data.heldEntityId() != -1 && data.has(HeroAbility.DOOM_THROW) && player.level().getEntity(data.heldEntityId()) instanceof Entity held) {
            gripDark(pose, vc, held, camera, partialTick, t, player.getId());
        }
    }

    /** Green lightning crackling round a casting hand, with the glowing heart of the spell in the palm. */
    static void crackle(Matrix4f pose, VertexConsumer vc, Vec3 hand, int tint, int id, float t, float scale) {
        crackle(pose, vc, hand, tint, CORE, id, t, scale);
    }

    /** The same with {@code core} for the pale colour of its heart. */
    static void crackle(Matrix4f pose, VertexConsumer vc, Vec3 hand, int tint, int core, int id, float t, float scale) {
        float pulse = 0.85F + 0.15F * Mth.sin(t * 2.3F + id);
        DoomDraw.glow(pose, vc, hand, 0.75F * scale * pulse, DoomDraw.argb(tint, 0.35F));
        DoomDraw.glow(pose, vc, hand, 0.32F * scale, DoomDraw.argb(core, 0.75F));
        EnergyGeometry.veil(pose, vc, hand, 0.14F * scale, 10, 6, tint, 0.3F, 0.9F);
        // (a small ball, close to the camera, has thin lightning)
        float thin = Math.min(1.0F, scale);
        long step = (long) (t / 1.5F);
        RandomSource rs = RandomSource.create(id * 92821L + step);
        for (int i = 0; i < 5; i++) {
            Vec3 dir = new Vec3(rs.nextGaussian(), rs.nextGaussian() * 0.7, rs.nextGaussian()).normalize();
            float len = (0.35F + rs.nextFloat() * 0.6F) * scale;
            EnergyGeometry.bolt(pose, vc, hand.add(dir.scale(0.08)), hand.add(dir.scale(len)), 0.035F * thin, 0.22F,
                    DoomDraw.argb(i % 2 == 0 ? core : tint, 0.9F), id * 31L + step * 7L + i);
        }
        // now and then a longer arc leaps out from the hand
        if ((step + id) % 5 == 0) {
            Vec3 dir = new Vec3(rs.nextGaussian(), rs.nextGaussian(), rs.nextGaussian()).normalize();
            EnergyGeometry.bolt(pose, vc, hand, hand.add(dir.scale(1.6 * scale)), 0.045F * thin, 0.4F, DoomDraw.argb(tint, 0.85F), id * 13L + step);
        }
    }

    /** The barrage pours from both palms: a converging torrent of green light thrown forward. */
    private static void torrent(Matrix4f pose, VertexConsumer vc, Vec3 right, Vec3 left, Vec3 look, int tint, int id, float t) {
        Vec3 mid = right.add(left).scale(0.5);
        Vec3 focus = mid.add(look.scale(2.4));
        for (Vec3 palm : new Vec3[]{right, left}) {
            for (int s = 0; s < 3; s++) {
                List<Vec3> path = EnergyGeometry.flowingPath(palm, focus, 0.18, id * 101L + s * 7L + (palm == left ? 3 : 0), t / 2.0F);
                for (int i = 1; i < path.size(); i++) {
                    float k = (float) i / path.size();
                    DoomDraw.ribbon(pose, vc, path.get(i - 1), path.get(i), 0.22F * (1 - k * 0.5F), 0.22F * (1 - k * 0.5F),
                            DoomDraw.argb(s == 0 ? CORE : tint, 0.5F), DoomDraw.argb(tint, 0.35F));
                }
            }
        }
        DoomDraw.glow(pose, vc, focus, 1.2F, DoomDraw.argb(tint, 0.3F));
        // the ripples in the air before his hands
        Vec3[] pl = DoomDraw.plane(look);
        for (int i = 0; i < 3; i++) {
            float k = ((t * 0.12F) + i / 3.0F) % 1.0F;
            DoomDraw.annulus(pose, vc, mid.add(look.scale(0.5 + k * 2.5)), pl[0], pl[1], 0.2F + k * 0.9F, 0.3F + k * 1.0F,
                    DoomDraw.argb(tint, 0.0F), DoomDraw.argb(tint, 0.45F * (1 - k)), 20);
        }
    }

    /** The aura of the powers he took: rising strands of green round him, a glow at his feet. */
    private static void aura(AbstractClientPlayer player, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t, int tint) {
        Vec3 base = new Vec3(Mth.lerp(partialTick, player.xo, player.getX()), Mth.lerp(partialTick, player.yo, player.getY()),
                Mth.lerp(partialTick, player.zo, player.getZ())).subtract(camera);
        for (int s = 0; s < 3; s++) {
            Vec3 prev = null;
            for (int i = 0; i <= 12; i++) {
                float k = i / 12.0F;
                double a = -t * 0.15 + s * (Math.PI * 2 / 3) + k * 5.0;
                double rad = 0.55 + 0.1 * Math.sin(t * 0.2 + k * 6);
                Vec3 p = base.add(Math.cos(a) * rad, k * 2.1, Math.sin(a) * rad);
                if (prev != null) {
                    float alpha = 0.6F * Mth.sin(k * Mth.PI);
                    DoomDraw.ribbon(pose, vc, prev, p, 0.09F, 0.09F, DoomDraw.argb(s == 0 ? CORE : tint, alpha), DoomDraw.argb(tint, alpha));
                }
                prev = p;
            }
        }
        DoomDraw.annulus(pose, vc, base.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.3F, 1.0F, DoomDraw.argb(tint, 0.35F),
                DoomDraw.argb(tint, 0.0F), 24);
        // a crackle over him now and then
        long step = (long) (t / 3.0F);
        if ((step + player.getId()) % 3 == 0) {
            RandomSource rs = RandomSource.create(player.getId() * 31L + step);
            Vec3 a = base.add((rs.nextFloat() - 0.5) * 0.8, 0.3 + rs.nextFloat() * 1.4, (rs.nextFloat() - 0.5) * 0.8);
            Vec3 b = a.add((rs.nextFloat() - 0.5) * 1.4, (rs.nextFloat() - 0.5) * 0.8, (rs.nextFloat() - 0.5) * 1.4);
            EnergyGeometry.bolt(pose, vc, a, b, 0.03F, 0.25F, DoomDraw.argb(CORE, 0.8F), step);
        }
    }

    /** The chains of a Magic Throw from the hand to what it holds, and the rings of magic round it. */
    static void grip(Matrix4f pose, VertexConsumer vc, @Nullable Vec3 hand, Entity held, Vec3 camera, float partialTick, float t, int tint, int id) {
        Vec3 c = at(held, partialTick).subtract(camera);
        float size = Math.max(0.6F, Math.max(held.getBbWidth(), held.getBbHeight()) * 0.75F);
        if (hand != null) {
            for (int i = 0; i < 3; i++) {
                EnergyGeometry.bolt(pose, vc, hand, c, 0.05F - i * 0.01F, 0.3F + i * 0.15F, DoomDraw.argb(i == 0 ? CORE : tint, 0.75F),
                        id * 17L + i * 5L, t / 3.0F + i);
            }
        }
        for (int i = 0; i < 3; i++) {
            float a = t * (0.06F + i * 0.03F) + i * 2.1F;
            Vec3 n = new Vec3(Mth.sin(a), 0.6 + 0.3 * i, Mth.cos(a));
            Vec3[] pl = DoomDraw.plane(n);
            DoomDraw.annulus(pose, vc, c, pl[0], pl[1], size * (0.95F + i * 0.12F), size * (1.05F + i * 0.12F), DoomDraw.argb(tint, 0.85F),
                    DoomDraw.argb(CORE, 0.6F), 28);
        }
        DoomDraw.glow(pose, vc, c, size * 1.6F, DoomDraw.argb(tint, 0.18F));
    }

    static void gripDark(Matrix4f pose, VertexConsumer vc, Entity held, Vec3 camera, float partialTick, float t, int id) {
        Vec3 c = at(held, partialTick).subtract(camera);
        float size = Math.max(0.6F, Math.max(held.getBbWidth(), held.getBbHeight()) * 0.75F);
        // black runes orbiting what it holds
        for (int i = 0; i < 6; i++) {
            double a = t * 0.08 + i * (Math.PI / 3);
            Vec3 p = c.add(Math.cos(a) * size * 1.25, Math.sin(t * 0.1 + i) * size * 0.4, Math.sin(a) * size * 1.25);
            Vec3[] f = DoomDraw.facing(p);
            DoomDraw.rune(pose, vc, i + id, p, f[0], f[1], 0.34F, 0.06F, DoomDraw.argb(BLACK, 0.9F));
        }
    }

    private static void mobCastLight(LivingEntity caster, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        int tint = caster instanceof DoomWitchEntity witch ? DoomMagic.WITCH_TINTS[witch.suit()] : GREEN;
        Vec3 eye = new Vec3(Mth.lerp(partialTick, caster.xo, caster.getX()), Mth.lerp(partialTick, caster.yo, caster.getY()) + caster.getEyeHeight(),
                Mth.lerp(partialTick, caster.zo, caster.getZ()));
        Vec3 look = caster.getViewVector(partialTick);
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 hand = eye.add(look.scale(0.7)).add(right.scale(0.38)).add(0, -0.15, 0).subtract(camera);
        crackle(pose, vc, hand, tint, caster.getId(), t, 1.0F);
        if (caster instanceof DoomWitchEntity witch && witch.casting() == 2) {
            Vec3 left = eye.add(look.scale(0.7)).subtract(right.scale(0.38)).add(0, -0.15, 0).subtract(camera);
            crackle(pose, vc, left, tint, caster.getId() + 5, t, 1.0F);
        }
    }

    // ---- the rot ----

    private static void rotLight(ClientLevel level, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        for (Map.Entry<Integer, Long> rot : ROT.entrySet()) {
            if (!(level.getEntity(rot.getKey()) instanceof LivingEntity victim) || !victim.isAlive()) {
                continue;
            }
            long step = (long) (t / 2.0F);
            RandomSource rs = RandomSource.create(victim.getId() * 131L + step);
            Vec3 base = at(victim, partialTick).subtract(camera).add(0, -victim.getBbHeight() * 0.5, 0);
            // the sickly veins of green crawling over it
            for (int i = 0; i < 2; i++) {
                Vec3 a = base.add((rs.nextFloat() - 0.5) * victim.getBbWidth(), rs.nextFloat() * victim.getBbHeight(), (rs.nextFloat() - 0.5) * victim.getBbWidth());
                Vec3 b = a.add((rs.nextFloat() - 0.5) * 0.6, (rs.nextFloat() - 0.5) * 0.6, (rs.nextFloat() - 0.5) * 0.6);
                EnergyGeometry.bolt(pose, vc, a, b, 0.025F, 0.15F, DoomDraw.argb(0x6CFF3A, 0.7F), step * 3 + i);
            }
            DoomDraw.glow(pose, vc, base.add(0, victim.getBbHeight() * 0.5, 0), victim.getBbHeight() * 0.8F, DoomDraw.argb(DEEP, 0.18F));
        }
    }

    // ---- the moments ----

    private static void momentLight(ClientLevel level, Moment m, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float age = t - m.start();
        float k = Mth.clamp(age / m.life(), 0.0F, 1.0F);
        switch (m.kind()) {
            case DoomFxPayload.SMOKE -> {
                int tint = m.arg();
                Vec3 c = m.a().subtract(camera);
                // her colour spiralling up through the smoke, and the flash at its foot
                for (int s = 0; s < 3; s++) {
                    Vec3 prev = null;
                    for (int i = 0; i <= 14; i++) {
                        float h = i / 14.0F;
                        double a = age * 0.35 + s * (Math.PI * 2 / 3) + h * 7.0;
                        double rad = (0.3 + 0.7 * h) * (0.6 + k);
                        Vec3 p = c.add(Math.cos(a) * rad, -1.0 + h * 2.6 * (0.5 + k), Math.sin(a) * rad);
                        if (prev != null) {
                            float alpha = 0.7F * (1 - k) * Mth.sin(h * Mth.PI);
                            DoomDraw.ribbon(pose, vc, prev, p, 0.12F, 0.12F, DoomDraw.argb(s == 1 ? GREEN : tint, alpha), DoomDraw.argb(s == 1 ? GREEN : tint, alpha));
                        }
                        prev = p;
                    }
                }
                DoomDraw.annulus(pose, vc, c.add(0, -0.95, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.2F + k * 1.6F, 0.4F + k * 2.0F,
                        DoomDraw.argb(tint, 0.0F), DoomDraw.argb(tint, 0.7F * (1 - k)), 28);
                DoomDraw.glow(pose, vc, c, 1.6F * (1 - k * 0.5F), DoomDraw.argb(tint, 0.35F * (1 - k)));
            }
            case DoomFxPayload.RING -> {
                int tint = m.arg2() == 0 ? GREEN : m.arg2();
                Vec3 c = m.a().subtract(camera);
                float radius = m.arg() / 20.0F;
                float out = 1.0F - (1.0F - k) * (1.0F - k);
                float fade = 1.0F - k;
                // the shock ring along the ground, the one facing the eye, the flash
                DoomDraw.annulus(pose, vc, c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius * out * 1.6F, radius * out * 1.6F + 0.45F,
                        DoomDraw.argb(tint, 0.85F * fade), DoomDraw.argb(CORE, 0.0F), 36);
                Vec3[] f = DoomDraw.facing(c);
                DoomDraw.annulus(pose, vc, c, f[0], f[1], radius * out, radius * out + 0.3F, DoomDraw.argb(CORE, 0.9F * fade),
                        DoomDraw.argb(tint, 0.0F), 32);
                DoomDraw.glow(pose, vc, c, radius * (0.6F + out), DoomDraw.argb(tint, 0.5F * fade * fade));
                DoomDraw.glow(pose, vc, c, radius * 0.5F, DoomDraw.argb(CORE, 0.8F * fade * fade));
                RandomSource rs = RandomSource.create(m.start() * 17 + m.entityId());
                for (int i = 0; i < 7; i++) {
                    Vec3 dir = new Vec3(rs.nextGaussian(), Math.abs(rs.nextGaussian()) * 0.6, rs.nextGaussian()).normalize();
                    EnergyGeometry.bolt(pose, vc, c, c.add(dir.scale(radius * (0.7F + out))), 0.05F, 0.35F, DoomDraw.argb(i % 2 == 0 ? CORE : tint, fade),
                            m.start() * 7 + i + (long) (age / 2));
                }
            }
            case DoomFxPayload.SLASH -> {
                int tint = m.arg() == 0 ? GREEN : m.arg();
                Vec3 dir = m.b().lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : m.b().normalize();
                Vec3 side = dir.cross(DoomDraw.UP);
                side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
                // the arc tilts down from his right shoulder across to his left hip
                Vec3 tilt = side.scale(Math.cos(0.45)).add(DoomDraw.UP.scale(Math.sin(0.45))).normalize();
                Vec3 center = m.a().subtract(dir.scale(1.3)).subtract(camera);
                float sweep = Mth.clamp(age / 3.0F, 0.0F, 1.0F);
                float fade = Mth.clamp(1.0F - (age - 2.0F) / (m.life() - 2.0F), 0.0F, 1.0F);
                float a0 = -1.35F;
                float a1 = a0 + 2.7F * sweep;
                DoomDraw.arc(pose, vc, center, dir, tilt, 2.15F, 2.6F, a0, a1, DoomDraw.argb(CORE, 0.95F * fade), DoomDraw.argb(tint, 0.0F), 24);
                DoomDraw.arc(pose, vc, center, dir, tilt, 1.5F, 2.15F, a0, a1, DoomDraw.argb(tint, 0.0F), DoomDraw.argb(tint, 0.85F * fade), 24);
                DoomDraw.arc(pose, vc, center, dir, tilt, 2.6F, 3.0F, a0, a1, DoomDraw.argb(tint, 0.45F * fade), DoomDraw.argb(tint, 0.0F), 24);
            }
            case DoomFxPayload.PORTAL -> portalLight(level, m, pose, vc, camera, partialTick, t, age);
            case DoomFxPayload.DRAIN -> {
                Entity victim = level.getEntity(m.arg());
                Entity doom = level.getEntity(m.entityId());
                Vec3 from = (victim != null ? at(victim, partialTick) : m.a()).subtract(camera);
                Vec3 to = (doom instanceof AbstractClientPlayer p ? WorldEffectsRenderer.handPosition(Minecraft.getInstance(), p, partialTick)
                        : doom != null ? at(doom, partialTick) : m.b()).subtract(camera);
                float fade = Mth.clamp(Math.min(age / 4.0F, (m.life() - age) / 6.0F), 0.0F, 1.0F);
                for (int i = 0; i < 4; i++) {
                    EnergyGeometry.bolt(pose, vc, from, to, 0.12F - i * 0.022F, 0.25F + i * 0.18F, DoomDraw.argb(i == 0 ? CORE : GREEN, 0.85F * fade),
                            m.start() + i * 13L, age / 2.5F + i);
                }
                // the motes of the power flowing into him
                for (int i = 0; i < 8; i++) {
                    float f = ((age * 0.07F) + i / 8.0F) % 1.0F;
                    Vec3 p = from.lerp(to, f).add(0, Mth.sin(f * Mth.PI) * 0.4, 0);
                    DoomDraw.glow(pose, vc, p, 0.25F, DoomDraw.argb(CORE, 0.8F * fade));
                }
                DoomDraw.glow(pose, vc, from, 1.3F, DoomDraw.argb(GREEN, 0.3F * fade));
                DoomDraw.glow(pose, vc, to, 0.9F, DoomDraw.argb(CORE, 0.45F * fade));
            }
            case DoomFxPayload.SHIELD_HIT -> {
                int tint = m.arg2() == 0 ? GREEN : m.arg2();
                Vec3 c = m.a().subtract(camera);
                Vec3 n = m.a().subtract(m.b());
                Vec3[] pl = DoomDraw.plane(n);
                float big = m.arg() == 1 ? 2.5F : 1.0F;
                float fade = 1.0F - k;
                for (int i = 0; i < 3; i++) {
                    float r = (0.15F + k * 1.6F * big) * (1.0F - i * 0.25F);
                    DoomDraw.annulus(pose, vc, c, pl[0], pl[1], r, r + 0.12F, DoomDraw.argb(i == 0 ? CORE : tint, 0.9F * fade), DoomDraw.argb(tint, 0.0F), 28);
                }
                DoomDraw.glow(pose, vc, c, 0.8F * big * fade, DoomDraw.argb(CORE, 0.8F * fade));
            }
            default -> {
            }
        }
    }

    private static void momentDark(ClientLevel level, Moment m, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t) {
        float age = t - m.start();
        float k = Mth.clamp(age / m.life(), 0.0F, 1.0F);
        switch (m.kind()) {
            case DoomFxPayload.SMOKE -> {
                // the churning column of black smoke
                Vec3 c = m.a().subtract(camera);
                for (int i = 0; i < 12; i++) {
                    float h = i / 12.0F;
                    double a = age * 0.2 + i * 2.4;
                    double rad = (0.25 + 0.55 * h) * (0.6 + k);
                    Vec3 p = c.add(Math.cos(a) * rad, -0.9 + h * 2.4 * (0.6 + 0.6 * k), Math.sin(a) * rad);
                    Vec3[] f = DoomDraw.facing(p);
                    float alpha = 0.55F * (1 - k) * (0.6F + 0.4F * Mth.sin(h * Mth.PI));
                    DoomDraw.disc(pose, vc, p, f[0], f[1], (0.45F + 0.5F * h) * (0.7F + 0.8F * k), DoomDraw.argb(BLACK, alpha), BLACK & 0xFFFFFF, 10);
                }
            }
            case DoomFxPayload.RING -> {
                Vec3 c = m.a().subtract(camera);
                float radius = m.arg() / 20.0F;
                float out = 1.0F - (1.0F - k) * (1.0F - k);
                DoomDraw.annulus(pose, vc, c.add(0, 0.02, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), Math.max(0, radius * out * 1.6F - 0.5F),
                        radius * out * 1.6F, DoomDraw.argb(BLACK, 0.0F), DoomDraw.argb(BLACK, 0.6F * (1 - k)), 36);
                Vec3[] f = DoomDraw.facing(c);
                for (int i = 0; i < 6; i++) {
                    double a = i * 1.05 + m.start();
                    Vec3 p = c.add(f[0].scale(Math.cos(a) * radius * out * 0.8)).add(f[1].scale(Math.sin(a) * radius * out * 0.8));
                    DoomDraw.disc(pose, vc, p, f[0], f[1], 0.6F + out, DoomDraw.argb(BLACK, 0.4F * (1 - k)), BLACK & 0xFFFFFF, 10);
                }
            }
            case DoomFxPayload.SLASH -> {
                Vec3 dir = m.b().lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : m.b().normalize();
                Vec3 side = dir.cross(DoomDraw.UP);
                side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
                Vec3 tilt = side.scale(Math.cos(0.45)).add(DoomDraw.UP.scale(Math.sin(0.45))).normalize();
                Vec3 center = m.a().subtract(dir.scale(1.3)).subtract(camera);
                float sweep = Mth.clamp(age / 3.0F, 0.0F, 1.0F);
                float fade = Mth.clamp(1.0F - (age - 2.0F) / (m.life() - 2.0F), 0.0F, 1.0F);
                // the black heart of the blade's path, just inside its light
                DoomDraw.arc(pose, vc, center, dir, tilt, 1.9F, 2.1F, -1.35F, -1.35F + 2.7F * sweep, DoomDraw.argb(BLACK, 0.0F),
                        DoomDraw.argb(BLACK, 0.7F * fade), 24);
            }
            case DoomFxPayload.PORTAL -> portalDark(level, m, pose, vc, camera, partialTick, t, age);
            case DoomFxPayload.DRAIN -> {
                Entity victim = level.getEntity(m.arg());
                Entity doom = level.getEntity(m.entityId());
                Vec3 from = (victim != null ? at(victim, partialTick) : m.a()).subtract(camera);
                Vec3 to = (doom != null ? at(doom, partialTick) : m.b()).subtract(camera);
                float fade = Mth.clamp(Math.min(age / 4.0F, (m.life() - age) / 6.0F), 0.0F, 1.0F);
                EnergyGeometry.bolt(pose, vc, from, to, 0.08F, 0.55F, DoomDraw.argb(BLACK, 0.6F * fade), m.start() + 99, age / 2.0F);
                EnergyGeometry.bolt(pose, vc, from, to, 0.06F, 0.75F, DoomDraw.argb(BLACK, 0.5F * fade), m.start() + 199, age / 2.0F + 0.5F);
            }
            default -> {
            }
        }
    }

    /** Where a portal stands and which way it faces. */
    private static Vec3[] portalFrame(ClientLevel level, Moment m, Vec3 camera, float partialTick) {
        Vec3 c;
        Vec3 n;
        if (m.arg2() == 1 && level.getEntity(m.entityId()) instanceof Entity caster) {
            // the multiverse opening before him while he chooses
            Vec3 look = caster.getViewVector(partialTick).multiply(1, 0, 1);
            look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
            c = at(caster, partialTick).add(look.scale(1.6)).add(0, 0.25, 0);
            n = look;
        } else {
            c = m.a().add(0, 1.1, 0);
            Vec3 d = m.b().subtract(m.a()).multiply(1, 0, 1);
            n = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
        }
        return new Vec3[]{c.subtract(camera), n};
    }

    private static float portalOpen(Moment m, float age) {
        float open = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float close = Mth.clamp((m.life() - age) / 8.0F, 0.0F, 1.0F);
        float s = Math.min(open, close);
        return s * s * (3 - 2 * s);
    }

    private static void portalLight(ClientLevel level, Moment m, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t, float age) {
        Vec3[] frame = portalFrame(level, m, camera, partialTick);
        tearLight(pose, vc, frame[0], frame[1], portalOpen(m, age), age, t, m.arg() == 0 ? GREEN : m.arg(), m.start());
    }

    /**
     * His tear in space and time, light part: centre {@code c} (camera-relative) facing {@code n}, open {@code s} (0 to
     * 1). The moment he chooses a universe and (3.29.5) the portals he opens to it are this same tear.
     */
    static void tearLight(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 n, float s, float age, float t, int tint, long seed) {
        if (s <= 0.01F) {
            return;
        }
        Vec3 u = n.cross(DoomDraw.UP).normalize();
        Vec3 v = DoomDraw.UP.scale(1.3);
        float r = 1.25F * s;
        // the rim, burning; the inner rings turning; the spiral arms
        DoomDraw.annulus(pose, vc, c, u, v, r * 0.92F, r * 1.08F, DoomDraw.argb(CORE, 0.95F), DoomDraw.argb(tint, 0.0F), 40);
        DoomDraw.annulus(pose, vc, c, u, v, r * 0.8F, r * 0.95F, DoomDraw.argb(tint, 0.0F), DoomDraw.argb(tint, 0.8F), 40);
        DoomDraw.annulus(pose, vc, c, u, v, r * 1.05F, r * 1.4F, DoomDraw.argb(tint, 0.35F), DoomDraw.argb(tint, 0.0F), 40);
        for (int arm = 0; arm < 6; arm++) {
            Vec3 prev = null;
            for (int i = 0; i <= 12; i++) {
                float f = i / 12.0F;
                double a = -age * 0.25 + arm * (Math.PI / 3) + f * 3.4;
                double rad = r * (0.95 - 0.85 * f);
                Vec3 p = c.add(u.scale(Math.cos(a) * rad)).add(v.scale(Math.sin(a) * rad));
                if (prev != null) {
                    DoomDraw.ribbon(pose, vc, prev, p, 0.12F * (1 - f) + 0.03F, 0.12F * (1 - f), DoomDraw.argb(arm % 2 == 0 ? CORE : tint, 0.7F * (1 - f * 0.5F)),
                            DoomDraw.argb(tint, 0.6F * (1 - f)));
                }
                prev = p;
            }
        }
        // sparks thrown off its rim
        RandomSource rs = RandomSource.create((long) (t / 2) + seed);
        for (int i = 0; i < 6; i++) {
            double a = rs.nextDouble() * Math.PI * 2;
            Vec3 p = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
            Vec3 q = p.add(u.scale(Math.cos(a) * 0.5)).add(v.scale(Math.sin(a) * 0.5)).add(n.scale((rs.nextDouble() - 0.5) * 0.6));
            EnergyGeometry.bolt(pose, vc, p, q, 0.03F, 0.15F, DoomDraw.argb(CORE, 0.85F), (long) (t / 2) * 11 + i);
        }
        DoomDraw.glow(pose, vc, c, r * 2.2F, DoomDraw.argb(tint, 0.2F));
    }

    private static void portalDark(ClientLevel level, Moment m, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float t, float age) {
        Vec3[] frame = portalFrame(level, m, camera, partialTick);
        tearDark(pose, vc, frame[0], frame[1], portalOpen(m, age), age);
    }

    /** His tear, dark part: the void within and the black runes on its rim. */
    static void tearDark(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 n, float s, float age) {
        if (s <= 0.01F) {
            return;
        }
        Vec3 u = n.cross(DoomDraw.UP).normalize();
        Vec3 v = DoomDraw.UP.scale(1.3);
        float r = 1.25F * s;
        // the void within, deepest at its heart, and black runes turning on the rim
        DoomDraw.disc(pose, vc, c, u, v, r * 0.85F, DoomDraw.argb(BLACK, 0.9F), DoomDraw.argb(BLACK, 0.35F), 32);
        for (int i = 0; i < 10; i++) {
            double a = age * 0.05 + i * (Math.PI / 5);
            Vec3 dir = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            Vec3 p = c.add(dir.scale(r * 1.22));
            Vec3 tangent = u.scale(-Math.sin(a)).add(v.scale(Math.cos(a))).normalize();
            DoomDraw.rune(pose, vc, i, p, tangent, dir.normalize(), 0.3F * s, 0.05F, DoomDraw.argb(BLACK, 0.85F));
        }
    }

    /** (3.29.5) Where a portal of his stands (its feet + {@link #TEAR_UP}, camera-relative) and which way it faces. */
    private static Vec3[] tearFrame(SlingPortalEntity portal, Vec3 camera, float partialTick) {
        Vec3 c = new Vec3(Mth.lerp(partialTick, portal.xo, portal.getX()), Mth.lerp(partialTick, portal.yo, portal.getY()) + TEAR_UP,
                Mth.lerp(partialTick, portal.zo, portal.getZ()));
        return new Vec3[]{c.subtract(camera), portal.normal()};
    }

    /** How high over its feet a portal's tear is centred: its void clears the ground. */
    static final double TEAR_UP = 1.6;

    /** How open a portal's tear is: as the moment's, over its first six ticks and its last eight. */
    private static float tearOpen(SlingPortalEntity portal, float age) {
        float open = Mth.clamp(age / 6.0F, 0.0F, 1.0F);
        float close = Mth.clamp((portal.life() - age) / 8.0F, 0.0F, 1.0F);
        float s = Math.min(open, close);
        return s * s * (3 - 2 * s);
    }
}
