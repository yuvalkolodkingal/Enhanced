package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.network.IcemanFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What Iceman's power looks like (3.21): the Freeze Ray streaming white-blue cold from both his hands; a block of clear ice
 * round every creature he froze ({@link IcemanFxPayload#FREEZE}); the Ice Eruption ({@link IcemanFxPayload#ERUPTION}): one
 * cluster after another of great jagged crystals of ice bursting up out of the ground, standing, then shattering; his great
 * shield, a curved wall of thick ice before him; and his dome of ice. The ice is the game's own ice texture, tinted and
 * see-through, with a white glow on its edges. Drawn from {@link WorldEffectsRenderer}; ticked by {@link IcemanClient}.
 */
public final class IcemanFx {
    private static final ResourceLocation ICE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/ice.png");
    private static final double MAX_DISTANCE = 160.0;
    private static final int GROW_TICKS = 4;
    private static final int SHATTER_TICKS = 8;

    private record Frozen(int entityId, long until) {
    }

    /** One cluster of crystals of an eruption. */
    private record Spike(Vec3 at, float size, long rise, long seed) {
    }

    private static final Map<Integer, Frozen> FROZEN = new HashMap<>();
    private static final List<Spike> SPIKES = new ArrayList<>();

    private IcemanFx() {
    }

    public static void add(IcemanFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        switch (p.kind()) {
            case IcemanFxPayload.FREEZE -> FROZEN.put(p.entityId(), new Frozen(p.entityId(), now + p.ticks()));
            case IcemanFxPayload.ERUPTION -> {
                Vec3 dir = p.b().subtract(p.a());
                double length = dir.length();
                if (length < 1.0E-3) {
                    return;
                }
                dir = dir.scale(1.0 / length);
                float size = Math.max(1.0F, p.ticks() / 10.0F);
                double speed = IcemanAbilities.ERUPTION_SPEED * Math.max(1.0, size * 0.75);
                RandomSource r = RandomSource.create(p.extra());
                for (double d = 1.0; d <= length + 1.0E-3 && SPIKES.size() < 400; d += 1.0) {
                    Vec3 at = p.a().add(dir.scale(d));
                    BlockPos ground = IcemanAbilities.groundAt(level, at, 3, 6);
                    double y = ground == null ? at.y : ground.getY() + 1.0;
                    // a little to either side of the line, so it is a jagged wall of ice and not a fence
                    Vec3 side = new Vec3(-dir.z, 0, dir.x).scale((r.nextDouble() - 0.5) * 0.8 * size);
                    float grow = 0.75F + r.nextFloat() * 0.5F;
                    // (the spikes further along are a little taller: the wave builds up)
                    float s = size * grow * (float) (0.8 + 0.4 * Math.min(1.0, d / Math.max(1.0, length)));
                    SPIKES.add(new Spike(new Vec3(at.x, y, at.z).add(side), s, now + (long) Math.ceil((d - 1.0) / speed), r.nextLong()));
                }
            }
            case IcemanFxPayload.SHATTER -> {
                RandomSource r = level.random;
                double radius = p.extra() / 10.0;
                for (int i = 0; i < 60; i++) {
                    Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
                    Vec3 at = p.a().add(dir.scale(radius * r.nextDouble()));
                    level.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, dir.x * 0.3, dir.y * 0.3, dir.z * 0.3);
                }
            }
            default -> {
            }
        }
    }

    /**
     * While Iceman slides (his flight) and walks forward, he glides straight along where he looks: up it, down it, as on a
     * ramp of ice (the server lays the ice under him). (Here, not in {@link IcemanClient}: the server loads that one.)
     */
    static void slide(Minecraft mc) {
        net.minecraft.client.player.LocalPlayer player = mc.player;
        if (player == null || mc.isPaused()) {
            return;
        }
        PowerData data = Powers.get(player);
        if (data.power() != com.kolodkingal.enhanced.power.Power.ICEMAN || !player.getAbilities().flying || player.zza <= 0.0F) {
            return;
        }
        double speed = IcemanClient.slideBlocksPerTick(EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.SLIDE_SPEED.get() : 0.06, player.getScale());
        if (player.isSprinting()) {
            speed *= 1.4;
        }
        player.setDeltaMovement(player.getLookAngle().scale(speed));
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        FROZEN.values().removeIf(f -> now >= f.until || level.getEntity(f.entityId) == null);
        RandomSource random = level.random;
        for (Iterator<Spike> it = SPIKES.iterator(); it.hasNext(); ) {
            Spike s = it.next();
            long age = now - s.rise;
            if (age > IcemanAbilities.SPIKE_TICKS + SHATTER_TICKS) {
                it.remove();
                continue;
            }
            if (age == 0) {
                // it bursts out of the ground in a spray of ice and snow
                for (int i = 0; i < 8 * s.size; i++) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                            s.at.x + (random.nextDouble() - 0.5) * s.size, s.at.y + 0.1, s.at.z + (random.nextDouble() - 0.5) * s.size,
                            (random.nextDouble() - 0.5) * 0.4, 0.3 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.4);
                }
            } else if (age == IcemanAbilities.SPIKE_TICKS) {
                // and shatters
                for (int i = 0; i < 10 * s.size; i++) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()),
                            s.at.x + (random.nextDouble() - 0.5) * s.size, s.at.y + random.nextDouble() * 2.5 * s.size,
                            s.at.z + (random.nextDouble() - 0.5) * s.size, 0, 0, 0);
                }
            } else if (age > 0 && age < IcemanAbilities.SPIKE_TICKS && random.nextInt(6) == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, s.at.x + (random.nextDouble() - 0.5) * s.size,
                        s.at.y + random.nextDouble() * 3.0 * s.size, s.at.z + (random.nextDouble() - 0.5) * s.size, 0, -0.02, 0);
            }
        }
        // the Freeze Ray's cold: snow drifting along it
        for (AbstractClientPlayer player : level.players()) {
            if (Powers.get(player).is(Live.ICEMAN_RAY)) {
                Vec3 eye = player.getEyePosition();
                Vec3 to = target(player, 1.0F);
                for (int i = 0; i < 3; i++) {
                    Vec3 at = eye.lerp(to, random.nextDouble()).add(player.getLookAngle().scale(0.4));
                    level.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y - 0.25, at.z, (random.nextDouble() - 0.5) * 0.05, 0,
                            (random.nextDouble() - 0.5) * 0.05);
                }
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.ITEM_SNOWBALL, to.x, to.y, to.z, 0, 0.05, 0);
                }
            }
        }
    }

    public static void clear() {
        FROZEN.clear();
        SPIKES.clear();
    }

    /** How many spikes of the Ice Eruption the client has now (for the dev tour). */
    public static int spikeCount() {
        return SPIKES.size();
    }

    /** Whether the client has this creature frozen in ice (for tests and the renderer). */
    public static boolean isFrozen(int entityId) {
        return FROZEN.containsKey(entityId);
    }

    private static Vec3 target(AbstractClientPlayer player, float partialTick) {
        double range = (EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.RAY_RANGE.get() : 7.0)
                * (1.0 + (player.getScale() > 1.5F ? (EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.GIANT_POWER.get() : 2.5) - 1.0 : 0.0));
        return Raycasts.any(player, range, e -> e != player && WandaAbilities.BEAM_TARGET.test(e), partialTick).getLocation();
    }

    // ---- drawing ----

    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        boolean any = !FROZEN.isEmpty() || !SPIKES.isEmpty();
        if (!any) {
            for (AbstractClientPlayer player : level.players()) {
                PowerData data = Powers.get(player);
                if (data.is(Live.ICEMAN_RAY) || data.is(Live.ICEMAN_SHIELD) || data.is(Live.ICEMAN_DOME)) {
                    any = true;
                    break;
                }
            }
        }
        if (!any) {
            return;
        }
        long now = level.getGameTime();
        // 1: the ice (see-through, textured)
        VertexConsumer ice = buffers.getBuffer(SandRenderTypes.textured(ICE));
        for (Frozen f : FROZEN.values()) {
            Entity e = level.getEntity(f.entityId);
            if (e != null && e.position().distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                float melt = Mth.clamp((f.until - now - partialTick) / 10.0F, 0.0F, 1.0F);
                AABB box = e.getBoundingBox().move(e.getPosition(partialTick).subtract(e.position())).inflate(0.18, 0.12, 0.18);
                cube(pose, ice, box.move(-camera.x, -camera.y, -camera.z), 0xCFEFFF, 0.55F * melt);
            }
        }
        for (Spike s : SPIKES) {
            if (s.at.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                spike(pose, ice, s, now, partialTick, camera, false);
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.ICEMAN_SHIELD)) {
                wall(pose, ice, player, partialTick, camera, time);
            }
            if (data.is(Live.ICEMAN_DOME)) {
                Vec3 c = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.5, 0).subtract(camera);
                SandShapes.dome(pose, ice, c, (float) IcemanAbilities.domeRadius(player), 28, 16, 6.0F, 3.0F, 0.0F, 0xD8F2FF,
                        0.38F, 0.4F, 0.1F, Mth.PI);
            }
        }
        buffers.endBatch(SandRenderTypes.textured(ICE));
        // 2: the glow (additive): the ray, and the bright edges of the ice
        VertexConsumer glow = buffers.getBuffer(EnhancedRenderTypes.ENERGY_BEAM);
        for (Spike s : SPIKES) {
            if (s.at.distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                spike(pose, glow, s, now, partialTick, camera, true);
            }
        }
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.ICEMAN_RAY)) {
                ray(mc, player, pose, glow, camera, partialTick, time);
            }
            if (data.is(Live.ICEMAN_DOME)) {
                Vec3 c = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.5, 0).subtract(camera);
                float r = (float) IcemanAbilities.domeRadius(player);
                EnergyGeometry.ring(pose, glow, c.add(0, -player.getBbHeight() * 0.5 + 0.05, 0), new Vec3(0, 1, 0), r, 0.15F * player.getScale(), 40,
                        EnergyGeometry.argb(0xE6F8FF, 0.6F));
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_BEAM);
    }

    /** The Freeze Ray: a stream of white-blue cold from each of his hands to what he looks at, swirling. */
    private static void ray(Minecraft mc, AbstractClientPlayer player, Matrix4f pose, VertexConsumer vc, Vec3 camera, float partialTick, float time) {
        Vec3 target = target(player, partialTick);
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        boolean firstPerson = mc.options.getCameraType().isFirstPerson() && player == mc.getCameraEntity();
        long seed = player.getId() * 104729L;
        float phase = time / BeamRenderer.SHAPE_TICKS;
        float w = Math.max(1.0F, player.getScale() * 0.5F);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 hand = StormFx.handOf(mc, player, side > 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT, eye, look, firstPerson, partialTick);
            Vec3 a = hand.subtract(camera);
            Vec3 b = target.subtract(camera);
            double length = a.distanceTo(b);
            if (length < 0.05) {
                continue;
            }
            float flicker = 0.85F + 0.15F * Mth.sin(time * 2.3F + side);
            List<Vec3> path = EnergyGeometry.flowingPath(a, b, Math.min(0.25, length * 0.03), seed + side * 13L, phase);
            EnergyGeometry.polyline(pose, vc, path, 0.42F * w, EnergyGeometry.argb(0x5FB8FF, 0.22F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.2F * w, EnergyGeometry.argb(0xA8DEFF, 0.6F * flicker));
            EnergyGeometry.polyline(pose, vc, path, 0.07F * w, EnergyGeometry.argb(0xF4FCFF, 0.95F));
            // the cold spirals round the stream
            List<Vec3> spiral = new ArrayList<>();
            Vec3 dir = b.subtract(a).normalize();
            Vec3 u = dir.cross(new Vec3(0, 1, 0));
            u = u.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : u.normalize();
            Vec3 v = dir.cross(u).normalize();
            int steps = Math.max(8, (int) (length * 4));
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                double angle = t * length * 3.0 - time * 0.6 + side;
                double rad = 0.12 * w * (0.4 + t);
                spiral.add(a.add(dir.scale(t * length)).add(u.scale(Math.cos(angle) * rad)).add(v.scale(Math.sin(angle) * rad)));
            }
            EnergyGeometry.polyline(pose, vc, spiral, 0.05F * w, EnergyGeometry.argb(0xDDF4FF, 0.7F));
            if (!firstPerson) {
                // (not in first person: there the hands are right before the eye, and the ring would fill the view)
                EnergyGeometry.ring(pose, vc, a, a.scale(-1), 0.14F * w, 0.1F * w, 12, EnergyGeometry.argb(0xEAF8FF, 0.8F * flicker));
            }
        }
        // a burst of frost where it strikes
        Vec3 b = target.subtract(camera);
        EnergyGeometry.ring(pose, vc, b, look.scale(-1), 0.5F * w, 0.25F * w, 16, EnergyGeometry.argb(0xBFE8FF, 0.45F));
    }

    /**
     * One cluster of the Ice Eruption: three to five jagged crystals of ice, leaning out from one point, each a hexagonal
     * prism with a pointed top. They burst up in {@link #GROW_TICKS} ticks (overshooting a little), stand, then sink and
     * fade as they shatter. {@code glow}: only their bright white edges, for the additive pass.
     */
    private static void spike(Matrix4f pose, VertexConsumer vc, Spike s, long now, float partialTick, Vec3 camera, boolean glow) {
        float age = now - s.rise + partialTick;
        if (age < 0.0F) {
            return;
        }
        float grow = age < GROW_TICKS ? AnimMath.ss(0.0F, 1.0F, age / GROW_TICKS) * 1.12F
                : age < GROW_TICKS + 3 ? Mth.lerp((age - GROW_TICKS) / 3.0F, 1.12F, 1.0F) : 1.0F;
        float fade = age < IcemanAbilities.SPIKE_TICKS ? 1.0F : Mth.clamp(1.0F - (age - IcemanAbilities.SPIKE_TICKS) / SHATTER_TICKS, 0.0F, 1.0F);
        if (fade <= 0.0F) {
            return;
        }
        RandomSource r = RandomSource.create(s.seed);
        int n = 3 + r.nextInt(3);
        Vec3 base = s.at.subtract(camera);
        for (int i = 0; i < n; i++) {
            double tiltDir = r.nextDouble() * Math.PI * 2.0;
            double tilt = i == 0 ? r.nextDouble() * 0.2 : 0.25 + r.nextDouble() * 0.45;
            double height = s.size * (i == 0 ? 2.6 + r.nextDouble() * 1.2 : 1.2 + r.nextDouble() * 1.4) * grow;
            double radius = s.size * (i == 0 ? 0.42 : 0.22 + r.nextDouble() * 0.15);
            Vec3 axis = new Vec3(Math.sin(tilt) * Math.cos(tiltDir), Math.cos(tilt), Math.sin(tilt) * Math.sin(tiltDir));
            Vec3 foot = base.add(axis.x * 0.15 * s.size - axis.x * 0.4, -0.35 * s.size, axis.z * 0.15 * s.size - axis.z * 0.4);
            // (sinking into the ground as it shatters)
            foot = foot.add(0, -(1.0F - fade) * height * 0.5, 0);
            crystal(pose, vc, foot, axis, radius * (0.6 + 0.4 * fade), height, r.nextDouble() * Math.PI, fade, glow);
        }
    }

    /** A hexagonal crystal from {@code foot} along {@code axis}: six faces up to its shoulder, then a point. */
    private static void crystal(Matrix4f pose, VertexConsumer vc, Vec3 foot, Vec3 axis, double radius, double height, double roll,
                                float fade, boolean glow) {
        Vec3 u = axis.cross(new Vec3(0, 0, 1));
        u = u.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = axis.cross(u).normalize();
        double shoulder = height * 0.72;
        Vec3 top = foot.add(axis.scale(height));
        Vec3[] low = new Vec3[6];
        Vec3[] high = new Vec3[6];
        for (int k = 0; k < 6; k++) {
            double a = roll + k * Math.PI / 3.0;
            Vec3 off = u.scale(Math.cos(a) * radius).add(v.scale(Math.sin(a) * radius));
            low[k] = foot.add(off);
            high[k] = foot.add(axis.scale(shoulder)).add(off.scale(0.92));
        }
        if (glow) {
            int edge = EnergyGeometry.argb(0xEAF8FF, 0.45F * fade);
            for (int k = 0; k < 6; k += 2) {
                EnergyGeometry.ribbon(pose, vc, low[k], high[k], (float) (radius * 0.12), edge, edge);
                EnergyGeometry.ribbon(pose, vc, high[k], top, (float) (radius * 0.12), edge, EnergyGeometry.argb(0xFFFFFF, 0.7F * fade));
            }
            return;
        }
        for (int k = 0; k < 6; k++) {
            int k1 = (k + 1) % 6;
            // the faces darker towards the foot, lighter at the point: deep ice
            float shade = 0.75F + 0.25F * (float) Math.abs(Math.cos(roll + k));
            texQuad(pose, vc, low[k], low[k1], high[k1], high[k], 0.0F, 1.0F, 0.0F, (float) (shoulder / 2.0), 0.62F * shade, 0.84F * shade, 1.0F,
                    0.78F * fade);
            texQuad(pose, vc, high[k], high[k1], top, top, 0.0F, 1.0F, 0.0F, 0.6F, 0.85F, 0.95F, 1.0F, 0.85F * fade);
        }
    }

    /** His great shield: a curved wall of thick ice before him, as tall as two of him, facing where he looks. */
    private static void wall(Matrix4f pose, VertexConsumer vc, AbstractClientPlayer player, float partialTick, Vec3 camera, float time) {
        float yaw = Mth.lerp(partialTick, player.yRotO, player.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 face = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 side = new Vec3(-face.z, 0, face.x);
        Vec3 feet = player.getPosition(partialTick).subtract(camera);
        double dist = IcemanAbilities.shieldDistance(player);
        double half = IcemanAbilities.shieldHalfWidth(player);
        double height = IcemanAbilities.shieldHeight(player);
        double thick = 0.35 * player.getScale();
        int columns = 10;
        float shimmer = 0.08F * Mth.sin(time * 0.15F);
        for (int i = 0; i < columns; i++) {
            double s0 = -half + 2.0 * half * i / columns;
            double s1 = -half + 2.0 * half * (i + 1) / columns;
            // curved: the ends bend back towards him
            double d0 = dist - 0.35 * (s0 * s0) / half;
            double d1 = dist - 0.35 * (s1 * s1) / half;
            // a ragged top: each column of ice its own height
            RandomSource r = RandomSource.create(player.getId() * 31L + i);
            double h = height * (0.85 + 0.15 * r.nextDouble());
            Vec3 a = feet.add(face.scale(d0)).add(side.scale(s0)).add(0, -0.3, 0);
            Vec3 b = feet.add(face.scale(d1)).add(side.scale(s1)).add(0, -0.3, 0);
            Vec3 up = new Vec3(0, h, 0);
            float u0 = (float) (i / 2.0);
            float u1 = (float) ((i + 1) / 2.0);
            float vTop = (float) (h / 2.0);
            texQuad(pose, vc, a, b, b.add(up), a.add(up), u0, u1, 0.0F, vTop, 0.72F, 0.9F, 1.0F, 0.6F + shimmer);
            Vec3 back = face.scale(-thick);
            texQuad(pose, vc, a.add(back), b.add(back), b.add(back).add(up), a.add(back).add(up), u0, u1, 0.0F, vTop, 0.65F, 0.85F, 1.0F, 0.45F);
            // the top of the column
            texQuad(pose, vc, a.add(up), b.add(up), b.add(back).add(up), a.add(back).add(up), u0, u1, 0.0F, 0.2F, 0.9F, 0.97F, 1.0F, 0.7F);
            // a point of ice on top of every other column
            if (i % 2 == 0) {
                Vec3 tip = a.add(b).scale(0.5).add(back.scale(0.5)).add(0, h + 0.6 * player.getScale() * (0.5 + r.nextDouble()), 0);
                texQuad(pose, vc, a.add(up), b.add(up), tip, tip, u0, u1, 0.0F, 0.5F, 0.85F, 0.95F, 1.0F, 0.7F);
            }
        }
    }

    /** A see-through cube of ice (a frozen creature's). */
    private static void cube(Matrix4f pose, VertexConsumer vc, AABB b, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float bl = (rgb & 0xFF) / 255F;
        Vec3[] c = {new Vec3(b.minX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.maxZ),
                new Vec3(b.minX, b.minY, b.maxZ), new Vec3(b.minX, b.maxY, b.minZ), new Vec3(b.maxX, b.maxY, b.minZ),
                new Vec3(b.maxX, b.maxY, b.maxZ), new Vec3(b.minX, b.maxY, b.maxZ)};
        float w = (float) b.getXsize();
        float h = (float) b.getYsize();
        float d = (float) b.getZsize();
        texQuad(pose, vc, c[0], c[1], c[5], c[4], 0, w, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[1], c[2], c[6], c[5], 0, d, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[2], c[3], c[7], c[6], 0, w, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[3], c[0], c[4], c[7], 0, d, 0, h, r, g, bl, alpha);
        texQuad(pose, vc, c[4], c[5], c[6], c[7], 0, w, 0, d, r, g, bl, alpha * 1.1F);
        texQuad(pose, vc, c[0], c[1], c[2], c[3], 0, w, 0, d, r, g, bl, alpha);
    }

    private static void texQuad(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, float v0, float v1,
                                float r, float g, float bl, float alpha) {
        float al = Mth.clamp(alpha, 0.0F, 1.0F);
        vc.addVertex(pose, (float) a.x, (float) a.y, (float) a.z).setUv(u0, v1).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) b.x, (float) b.y, (float) b.z).setUv(u1, v1).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) c.x, (float) c.y, (float) c.z).setUv(u1, v0).setColor(r, g, bl, al);
        vc.addVertex(pose, (float) d.x, (float) d.y, (float) d.z).setUv(u0, v0).setColor(r, g, bl, al);
    }

    // ---- thermal vision (here, not in IcemanClient: the server loads that one) ----

    /** Whether the local player's thermal vision shows this creature through the walls. */
    public static boolean thermalReveals(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        Player me = mc.player;
        if (me == null || entity == me || !(entity instanceof LivingEntity) || !entity.isAlive()
                || !Powers.get(me).is(Live.ICEMAN_THERMAL)) {
            return false;
        }
        double range = EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.THERMAL_RANGE.get() : 48;
        return entity.distanceToSqr(me) <= range * range;
    }

    /** Warm creatures glow orange and red; the cold ones (the undead, the creatures of snow) blue. */
    public static int thermalColor(Entity entity) {
        if (entity instanceof LivingEntity && (entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
                || entity.getType() == net.minecraft.world.entity.EntityType.SNOW_GOLEM
                || entity.getType() == net.minecraft.world.entity.EntityType.STRAY)) {
            return 0x4FA8FF;
        }
        if (entity instanceof Player) {
            return 0xFF4A1A;
        }
        return entity instanceof net.minecraft.world.entity.monster.Enemy ? 0xFF7A1E : 0xFFC23A;
    }
}
