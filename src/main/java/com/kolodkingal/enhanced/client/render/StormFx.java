package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.config.StormConfig;
import com.kolodkingal.enhanced.network.StormFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.storm.StormAbilities;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What Storm's power looks like (3.20): the Lightning Blast pouring from both her hands while R is held, the bolts that fall
 * from the sky ({@link StormFxPayload#BOLT}) and the Superstorm ({@link StormFxPayload#SUPERSTORM}): a ceiling of dark
 * cloud that gathers high above the place and a whirling funnel of grey cloud that comes down from it to the ground, full
 * of grey smoke, with her lightning striking inside. Every bolt in her look's colours. Drawn from
 * {@link WorldEffectsRenderer} (the {@code AFTER_PARTICLES} stage); ticked by {@link StormClient}.
 */
public final class StormFx {
    private static final ResourceLocation CLOUD = Enhanced.id("textures/entity/custom/sand_swirl_grey.png");
    private static final int BOLT_TICKS = 9;
    private static final double MAX_DISTANCE = 192.0;
    /** How high above the ground the Superstorm's cloud ceiling hangs. */
    private static final double CEILING = 26.0;

    private record Bolt(Vec3 top, Vec3 end, int color, int glow, float size, long start, long seed) {
    }

    private record Storm(Vec3 centre, double radius, long start, long end, int color, int glow) {
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final Map<Integer, Storm> STORMS = new HashMap<>();

    private StormFx() {
    }

    public static void add(StormFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        if (p.kind() == StormFxPayload.BOLT) {
            if (BOLTS.size() < 64) {
                BOLTS.add(new Bolt(p.a(), p.b(), p.color(), p.glow(), Math.max(4, p.ticks()) / 10.0F, now, mc.level.random.nextLong()));
            }
        } else if (p.kind() == StormFxPayload.SUPERSTORM) {
            if (p.ticks() <= 0) {
                STORMS.remove(p.entityId());
            } else {
                STORMS.put(p.entityId(), new Storm(p.a(), p.radius() / 10.0, now, now + p.ticks(), p.color(), p.glow()));
            }
        }
    }

    /** How far down from the ceiling the funnel has come (0 to 1) at this time. */
    static float descent(long start, float time) {
        return Mth.clamp((time - start) / (float) StormAbilities.DESCENT_TICKS, 0.0F, 1.0F);
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        BOLTS.removeIf(b -> now - b.start > BOLT_TICKS);
        RandomSource random = level.random;
        for (Iterator<Storm> it = STORMS.values().iterator(); it.hasNext(); ) {
            Storm s = it.next();
            if (now >= s.end) {
                it.remove();
                continue;
            }
            if (mc.player != null && mc.player.position().distanceToSqr(s.centre) > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            float down = descent(s.start, now);
            // grey cloud rolling inside the funnel, and the rain under the ceiling
            int n = (int) (6 + s.radius * 1.5);
            for (int i = 0; i < n; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double h = CEILING * (1.0 - down * random.nextDouble());
                double r = s.radius * (0.35 + 0.65 * h / CEILING) * (0.6 + 0.4 * random.nextDouble());
                double x = s.centre.x + Math.cos(a) * r;
                double z = s.centre.z + Math.sin(a) * r;
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, s.centre.y + h, z,
                        -Math.sin(a) * 0.12, -0.02, Math.cos(a) * 0.12);
            }
            for (int i = 0; i < n / 2; i++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double r = Math.sqrt(random.nextDouble()) * s.radius * 1.3;
                level.addParticle(ParticleTypes.FALLING_WATER, s.centre.x + Math.cos(a) * r, s.centre.y + CEILING * (1.0 - down * 0.9),
                        s.centre.z + Math.sin(a) * r, 0, 0, 0);
            }
        }
    }

    public static void clear() {
        BOLTS.clear();
        STORMS.clear();
    }

    // ---- drawing ----

    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        boolean blasting = false;
        for (AbstractClientPlayer player : level.players()) {
            if (Powers.get(player).is(Live.STORM_BLAST)) {
                blasting = true;
                break;
            }
        }
        if (BOLTS.isEmpty() && STORMS.isEmpty() && !blasting) {
            return;
        }
        // 1: the clouds of the Superstorm (see-through grey, not glowing)
        if (!STORMS.isEmpty()) {
            VertexConsumer cloud = buffers.getBuffer(SandRenderTypes.textured(CLOUD));
            for (Storm s : STORMS.values()) {
                if (s.centre.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                    funnel(s, pose, cloud, camera, time);
                }
            }
            buffers.endBatch(SandRenderTypes.textured(CLOUD));
            VertexConsumer flat = buffers.getBuffer(SandRenderTypes.FLAT);
            for (Storm s : STORMS.values()) {
                if (s.centre.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                    float fade = fade(s, time);
                    Vec3 c = s.centre.add(0, CEILING + 0.5, 0).subtract(camera);
                    SandShapes.flatDisc(pose, flat, c, s.radius * 2.6, 48, EnergyGeometry.argb(0x2E3138, 0.85F * fade),
                            EnergyGeometry.argb(0x4A4E57, 0.0F));
                    SandShapes.flatDisc(pose, flat, c.add(0, -1.5, 0), s.radius * 1.8, 40, EnergyGeometry.argb(0x3A3E46, 0.7F * fade),
                            EnergyGeometry.argb(0x585C66, 0.0F));
                }
            }
            buffers.endBatch(SandRenderTypes.FLAT);
        }
        // 2: the lightning (additive)
        VertexConsumer beams = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        long now = level.getGameTime();
        for (Bolt b : BOLTS) {
            if (b.end.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                bolt(b, now, partialTick, pose, beams, camera);
            }
        }
        for (Storm s : STORMS.values()) {
            // the cloud ceiling flickers with lightning inside it
            float fade = fade(s, time);
            RandomSource r = EnergyGeometry.shape(s.start * 31L + s.color, (long) (time / 3.0F));
            if (r.nextFloat() < 0.5F) {
                double a = r.nextDouble() * Math.PI * 2.0;
                double d = r.nextDouble() * s.radius * 1.6;
                Vec3 p = s.centre.add(Math.cos(a) * d, CEILING, Math.sin(a) * d).subtract(camera);
                Vec3 q = p.add((r.nextDouble() - 0.5) * 8.0, -1.0 - r.nextDouble() * 2.0, (r.nextDouble() - 0.5) * 8.0);
                List<Vec3> path = EnergyGeometry.lightningPath(p, q, 0.8, r);
                EnergyGeometry.polyline(pose, beams, path, 0.35F, EnergyGeometry.argb(s.color, 0.35F * fade));
                EnergyGeometry.polyline(pose, beams, path, 0.1F, EnergyGeometry.argb(s.glow, 0.8F * fade));
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.STORM_BLAST)) {
                blast(mc, player, data, pose, beams, camera, partialTick, time);
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    private static float fade(Storm s, float time) {
        return AnimMath.ss(0.0F, 10.0F, time - s.start) * AnimMath.ss(0.0F, 15.0F, s.end - time);
    }

    /** The funnel: wide under the ceiling, narrowing as it comes down to the ground, whirling. */
    private static void funnel(Storm s, Matrix4f pose, VertexConsumer vc, Vec3 camera, float time) {
        float down = descent(s.start, time);
        float fade = fade(s, time);
        double height = CEILING * (0.15 + 0.85 * down);
        Vec3 base = s.centre.add(0, CEILING - height, 0).subtract(camera);
        double bottom = Mth.lerp(down, s.radius * 1.4, s.radius * 0.55);
        float scroll = time * 0.05F;
        SandShapes.funnel(pose, vc, base, bottom, s.radius * 1.5, height, 40, 8, 5.0F, scroll, time * 0.09F, 0x5A5F69,
                0.55F * fade, 0.8F * fade);
        SandShapes.funnel(pose, vc, base, bottom * 0.7, s.radius * 1.1, height, 32, 7, 4.0F, -scroll * 1.6F, -time * 0.13F, 0x3C4049,
                0.6F * fade, 0.75F * fade);
    }

    /** A bolt from the sky: a jagged path with a halo, its body and a white-hot core, fading over a few ticks. */
    private static void bolt(Bolt b, long now, float partialTick, Matrix4f pose, VertexConsumer vc, Vec3 camera) {
        float age = now - b.start + partialTick;
        float alpha = age < 2.0F ? 1.0F : Mth.clamp(1.0F - (age - 2.0F) / (BOLT_TICKS - 2.0F), 0.0F, 1.0F);
        // the bolt flashes: brighter on alternate ticks
        alpha *= ((int) age % 2 == 0) ? 1.0F : 0.7F;
        Vec3 a = b.top.subtract(camera);
        Vec3 e = b.end.subtract(camera);
        RandomSource r = EnergyGeometry.shape(b.seed, 0);
        List<Vec3> path = EnergyGeometry.lightningPath(a, e, 2.4, r);
        float s = b.size;
        EnergyGeometry.polyline(pose, vc, path, 1.4F * s, EnergyGeometry.argb(b.color, 0.25F * alpha));
        EnergyGeometry.polyline(pose, vc, path, 0.55F * s, EnergyGeometry.argb(b.color, 0.8F * alpha));
        EnergyGeometry.polyline(pose, vc, path, 0.2F * s, EnergyGeometry.argb(b.glow, alpha));
        // forks
        for (int i = 0; i < 4 && path.size() > 4; i++) {
            Vec3 from = path.get(1 + r.nextInt(path.size() - 3));
            Vec3 to = from.add((r.nextDouble() - 0.5) * 8.0, -2.0 - r.nextDouble() * 6.0, (r.nextDouble() - 0.5) * 8.0);
            List<Vec3> fork = EnergyGeometry.lightningPath(from, to, 0.8, r);
            EnergyGeometry.polyline(pose, vc, fork, 0.3F * s, EnergyGeometry.argb(b.color, 0.6F * alpha));
            EnergyGeometry.polyline(pose, vc, fork, 0.1F * s, EnergyGeometry.argb(b.glow, 0.8F * alpha));
        }
        // the flash where it strikes
        EnergyGeometry.ring(pose, vc, e.add(0, 0.05, 0), new Vec3(0, 1, 0), 1.6F * s, 1.2F * s, 20, EnergyGeometry.argb(b.color, 0.35F * alpha));
    }

    /**
     * Where a bolt of the Lightning Blast leaves this hand (3.20.1: it used to be a fixed guess under her eyes, so the bolts
     * started above or below the fists whenever she looked up or down). Seen from outside, the fist as it was drawn this
     * frame; in first person, where the arm is drawn on the screen, turned with the view (up and right are the camera's).
     */
    static Vec3 handOf(Minecraft mc, AbstractClientPlayer player, HumanoidArm arm, Vec3 eye, Vec3 look, boolean firstPerson,
                       float partialTick) {
        if (!firstPerson) {
            Vec3 tracked = HandTracker.hand(player, arm, partialTick);
            if (tracked != null) {
                // a little way past the fist, along the aim: the lightning pours from the palm, not from inside the arm
                return tracked.add(look.scale(0.12));
            }
        }
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(look).normalize();
        double side = arm == HumanoidArm.RIGHT ? 1.0 : -1.0;
        if (firstPerson) {
            float[] fp = new float[3];
            if (player == mc.player) {
                FirstPersonArms.mainHand(mc.player, fp);
            }
            return eye.add(look.scale(0.6 + 0.4 * fp[2])).add(right.scale(side * (0.24 + 0.4 * Math.abs(fp[0]))))
                    .add(up.scale(-0.2 + 0.4 * fp[1]));
        }
        // before the body has been drawn: her arms are held out along the aim at shoulder height
        Vec3 shoulders = BodyLean.follow(player, eye, partialTick).add(0, -0.35, 0);
        return shoulders.add(right.scale(side * 0.36)).add(look.scale(0.7));
    }

    /** The Lightning Blast: a bolt from each of her hands to what she looks at, writhing. */
    private static void blast(Minecraft mc, AbstractClientPlayer player, PowerData data, Matrix4f pose, VertexConsumer vc, Vec3 camera,
                              float partialTick, float time) {
        int[] colours = StormAbilities.colours(data);
        double range = EnhancedConfig.SPEC.isLoaded() ? StormConfig.BLAST_RANGE.get() : 32;
        Vec3 target = Raycasts.any(player, range, e -> e != player && WandaAbilities.BEAM_TARGET.test(e), partialTick).getLocation();
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson() && player == mc.getCameraEntity();
        long seed = player.getId() * 7919L;
        float phase = time / BeamRenderer.SHAPE_TICKS;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 hand = handOf(mc, player, side > 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT, eye, look, firstPerson, partialTick);
            Vec3 a = hand.subtract(camera);
            Vec3 b = target.subtract(camera);
            double length = a.distanceTo(b);
            if (length < 0.05) {
                continue;
            }
            float flicker = 0.85F + 0.15F * Mth.sin(time * 3.1F + side);
            double jitter = Math.max(0.12, Math.min(1.2, length * 0.04));
            List<Vec3> path = EnergyGeometry.flowingPath(a, b, jitter, seed + side * 101L, phase);
            EnergyGeometry.polyline(pose, vc, path, 0.26F, EnergyGeometry.argb(colours[0], 0.3F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.11F, EnergyGeometry.argb(colours[0], 0.8F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.04F, EnergyGeometry.argb(colours[1], 0.95F));
            EnergyGeometry.crossfade(seed + side * 37L, phase, (random, weight) -> {
                List<Vec3> strand = EnergyGeometry.lightningPath(a, b, jitter * 1.7, random);
                EnergyGeometry.polyline(pose, vc, strand, 0.04F, EnergyGeometry.argb(colours[0], 0.55F * weight));
            });
            EnergyGeometry.ring(pose, vc, a, a.scale(-1), 0.12F, 0.1F, 12, EnergyGeometry.argb(colours[1], 0.8F * flicker));
        }
    }
}
