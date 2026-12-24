package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.custom.AbilityColors;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.RingsFxPayload;
import com.kolodkingal.enhanced.shangchi.RingEntity;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities.Act;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Ten Rings away from Shang-Chi's arms (3.36), drawn in the world: the rings in flight and the steps in the air
 * ({@link RingEntity}), the whip and what it wraps round, the spinning shield, the golden vortex, the rings on their way back,
 * and the bursts of air. The metal is textured, the energy additive, the air a pale veil. (The rings on the arms are
 * {@link ShangChiRingsLayer}'s.)
 */
public final class ShangChiFx {
    static final ResourceLocation METAL = Enhanced.id("textures/entity/shang_chi/ring.png");
    private static final int GOLD = 0xFFA024;
    private static final int AIR = 0xF4FAFF;
    private static final double MAX_DISTANCE = 128.0;
    private static final int SEGMENTS = 18;
    /** How long a burst of air lasts (ticks), and the blast of the vortex. */
    private static final int BURST_TICKS = 9;
    private static final int BOOM_TICKS = 14;
    /** Energy closer to the eyes than this is drawn thinner, and a ring closer than the second is not drawn (blocks). */
    private static final double NEAR = 4.5;
    private static final double NEAREST = 1.3;
    /** How much of its light the energy adds over its own gold (all of it would turn the gold lemon yellow). */
    private static final float ADDED_LIGHT = 0.4F;
    /** What is being drawn now: all of the colour, or only its {@link #ADDED_LIGHT}. */
    private static float light = 1.0F;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    /** A moment in the world: a burst, or rings flying back. */
    private record Moment(int kind, int playerId, Vec3 at, Vec3 dir, float size, long born, int ticks) {
    }

    private static final List<Moment> MOMENTS = new ArrayList<>();

    private ShangChiFx() {
    }

    // ---- the moments ----

    static void add(ClientLevel level, RingsFxPayload p) {
        int ticks = switch (p.kind()) {
            case RingsFxPayload.RETURN -> Math.max(3, (int) p.dir().x);
            case RingsFxPayload.BOOM -> BOOM_TICKS;
            default -> BURST_TICKS;
        };
        float size = p.kind() == RingsFxPayload.RETURN ? p.size() : p.size() / 10.0F;
        MOMENTS.add(new Moment(p.kind(), p.entityId(), p.at(), p.dir(), size, level.getGameTime(), ticks));
        boolean full = !EnhancedClientConfig.reducedMotion();
        RandomSource r = level.random;
        switch (p.kind()) {
            case RingsFxPayload.BLAST, RingsFxPayload.PUNCH, RingsFxPayload.HURL -> {
                puff(level, p.at(), p.dir(), full ? 14 : 5, 0.35);
                level.addParticle(ParticleTypes.GUST, p.at().x, p.at().y, p.at().z, 0.0, 0.0, 0.0);
            }
            case RingsFxPayload.WAVE -> puff(level, p.at(), p.dir(), full ? 22 : 8, 0.8);
            case RingsFxPayload.BOOM -> {
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.at().x, p.at().y, p.at().z, 0.0, 0.0, 0.0);
                for (int i = 0; i < (full ? 70 : 20); i++) {
                    Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(0.3 + 0.5 * r.nextDouble());
                    level.addParticle(ParticleTypes.END_ROD, p.at().x, p.at().y, p.at().z, v.x, v.y, v.z);
                }
            }
            default -> {
            }
        }
    }

    private static void puff(ClientLevel level, Vec3 at, Vec3 dir, int n, double speed) {
        RandomSource r = level.random;
        for (int i = 0; i < n; i++) {
            Vec3 v = dir.scale(speed * (0.4 + r.nextDouble())).add(r.nextGaussian() * 0.12, r.nextGaussian() * 0.12, r.nextGaussian() * 0.12);
            level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, v.x, v.y, v.z);
        }
    }

    static void tick(ClientLevel level) {
        long now = level.getGameTime();
        MOMENTS.removeIf(m -> now - m.born >= m.ticks || now < m.born);
    }

    static void clear() {
        MOMENTS.clear();
    }

    // ---- drawing ----

    /** One ring to draw as metal: its middle, the way its hole faces, its radius and thickness. */
    private record Ring(Vec3 at, Vec3 normal, float radius, float thick) {
    }

    /** Draws everything of the Rings in the world (from WorldEffectsRenderer; it ends its own batches). */
    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        List<RingEntity> away = level.getEntitiesOfClass(RingEntity.class, new AABB(camera, camera).inflate(MAX_DISTANCE));
        List<AbstractClientPlayer> acting = new ArrayList<>();
        for (AbstractClientPlayer player : level.players()) {
            ShangChiActing.View v = ShangChiActing.view(player);
            if ((v.act != Act.NONE || v.steps) && player.position().distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE) {
                acting.add(player);
            }
        }
        if (away.isEmpty() && acting.isEmpty() && MOMENTS.isEmpty()) {
            return;
        }
        List<Ring> rings = new ArrayList<>();

        // 1: the energy and where the rings are. Light added to a bright sky is only white, so the gold is laid under it first
        for (RenderType type : List.of(EnhancedRenderTypes.ENERGY_VEIL, EnhancedRenderTypes.ENERGY_BEAM)) {
            light = type == EnhancedRenderTypes.ENERGY_BEAM ? ADDED_LIGHT : 1.0F;
            rings.clear();
            energy(mc, level, away, acting, rings, pose, buffers.getBuffer(type), camera, partialTick, time);
            buffers.endBatch(type);
        }
        light = 1.0F;

        // 2: the rings themselves
        if (!rings.isEmpty()) {
            RenderType type = RenderType.entityCutoutNoCull(METAL);
            VertexConsumer metal = buffers.getBuffer(type);
            for (Ring r : rings) {
                if (r.at.distanceToSqr(camera) < NEAREST * NEAREST) {
                    continue; // (in his own eyes: it would fill the screen)
                }
                torus(pose, metal, r.at.subtract(camera), r.normal, r.radius, r.thick);
            }
            buffers.endBatch(type);
        }

        // 3: the air
        VertexConsumer air = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        for (Moment m : MOMENTS) {
            float t = (level.getGameTime() - m.born + partialTick) / m.ticks;
            if (t >= 0.0F && t < 1.0F && m.kind != RingsFxPayload.RETURN) {
                burst(m, t, pose, air, camera);
            }
        }
        for (AbstractClientPlayer player : acting) {
            if (ShangChiActing.view(player).act == Act.SHIELD) {
                Vec3[] f = frame(mc, player, partialTick);
                int color = AbilityColors.color(player, HeroAbility.SHANG_CHI_SHIELD, GOLD);
                boolean own = own(mc, player);
                disc(pose, air, f[0].subtract(camera), f[1], f[2], shieldRadius(own) + 0.3F, color, own ? 0.05F : 0.16F, own ? 0.14F : 0.34F);
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
    }

    /** All the energy of the Rings, and into {@code rings} the metal that belongs to it. */
    private static void energy(Minecraft mc, ClientLevel level, List<RingEntity> away, List<AbstractClientPlayer> acting, List<Ring> rings,
                               Matrix4f pose, VertexConsumer glow, Vec3 camera, float partialTick, float time) {
        for (RingEntity ring : away) {
            awayRing(level, ring, rings, pose, glow, camera, partialTick);
        }
        for (AbstractClientPlayer player : acting) {
            ShangChiActing.View v = ShangChiActing.view(player);
            float t = level.getGameTime() - v.since + partialTick;
            int color = AbilityColors.color(player, rowOf(v.act), GOLD);
            if (v.steps) {
                waiting(player, v, away, rings, camera, partialTick, time);
            }
            switch (v.act) {
                case LASH -> lash(mc, player, t, color, rings, pose, glow, camera, partialTick, time);
                case CATCH -> caught(mc, level, player, v, t, color, rings, pose, glow, camera, partialTick, time);
                case SHIELD -> shield(mc, player, t, color, rings, pose, glow, camera, partialTick);
                case VORTEX_FLY, VORTEX_SPIN, VORTEX_CRUSH -> vortex(mc, level, player, v, t, color, rings, pose, glow, camera, partialTick);
                default -> {
                }
            }
        }
        for (Moment m : MOMENTS) {
            float t = (level.getGameTime() - m.born + partialTick) / m.ticks;
            if (t < 0.0F || t >= 1.0F) {
                continue;
            }
            if (m.kind == RingsFxPayload.RETURN) {
                comingBack(level, m, t, rings, pose, glow, camera, partialTick);
            } else if (m.kind == RingsFxPayload.BOOM) {
                boom(m, t, pose, glow, camera, time);
            }
        }
    }

    private static HeroAbility rowOf(Act act) {
        return switch (act) {
            case LASH -> HeroAbility.SHANG_CHI_WHIP;
            case CATCH -> HeroAbility.SHANG_CHI_CATCH;
            case SHIELD -> HeroAbility.SHANG_CHI_SHIELD;
            case VORTEX_FLY, VORTEX_SPIN, VORTEX_CRUSH -> HeroAbility.SHANG_CHI_VORTEX;
            default -> HeroAbility.SHANG_CHI_STEPS;
        };
    }

    private static boolean own(Minecraft mc, Player player) {
        return player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    // ---- energy that does not fill the screen when it starts at one's own hand ----

    /** How wide energy is drawn this far from the eyes: thinner and thinner within {@link #NEAR} blocks. */
    private static float near(Vec3 seen, float width) {
        return width * (float) Mth.clamp(seen.length() / NEAR, 0.12, 1.0);
    }

    private static int argb(int color, float alpha) {
        return EnergyGeometry.argb(color, Math.min(1.0F, alpha) * light);
    }

    private static void ribbon(Matrix4f pose, VertexConsumer glow, Vec3 a, Vec3 b, float wideA, float wideB, int colorA, int colorB) {
        EnergyGeometry.ribbon(pose, glow, a, b, near(a, wideA), near(b, wideB), colorA, colorB);
    }

    private static void line(Matrix4f pose, VertexConsumer glow, List<Vec3> path, float wide, int color) {
        for (int i = 1; i < path.size(); i++) {
            ribbon(pose, glow, path.get(i - 1), path.get(i), wide, wide, color, color);
        }
    }

    /** The middle of one of his fists. */
    private static Vec3 hand(Minecraft mc, AbstractClientPlayer player, boolean main, float pt) {
        if (main) {
            return WorldEffectsRenderer.handPosition(mc, player, pt);
        }
        Vec3 tracked = HandTracker.hand(player, player.getMainArm().getOpposite(), pt);
        if (tracked != null) {
            return tracked;
        }
        Vec3 look = player.getViewVector(pt);
        Vec3 side = sideOf(look).scale(player.getMainArm() == HumanoidArm.RIGHT ? -0.35 : 0.35);
        return player.getEyePosition(pt).add(look.scale(0.6)).add(side).add(0.0, -0.3, 0.0);
    }

    /** To the right of a look, level. */
    private static Vec3 sideOf(Vec3 look) {
        Vec3 side = look.cross(UP);
        return side.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
    }

    // ---- the rings in flight and the steps ----

    private static void awayRing(ClientLevel level, RingEntity ring, List<Ring> rings, Matrix4f pose, VertexConsumer glow, Vec3 camera, float pt) {
        int color = AbilityColors.color(level.getEntity(ring.ownerId()),
                ring.kind() == RingEntity.STEP ? HeroAbility.SHANG_CHI_STEPS : HeroAbility.SHANG_CHI_SHOT, GOLD);
        Vec3 at = ring.getPosition(pt);
        float age = ring.tickCount + pt;
        if (ring.kind() == RingEntity.STEP) {
            float grow = Mth.clamp(age / RingEntity.GROW_TICKS, 0.05F, 1.0F);
            grow = 1.0F - (1.0F - grow) * (1.0F - grow);
            float radius = RingEntity.STEP_WIDTH * 0.5F * grow;
            float thick = RingEntity.STEP_THICK * (0.4F + 0.6F * grow);
            Vec3 mid = at.add(0.0, RingEntity.STEP_THICK - thick * 0.5, 0.0);
            rings.add(new Ring(mid, UP, radius - thick * 0.5F, thick));
            Vec3 c = mid.subtract(camera);
            float pulse = 0.5F + 0.12F * Mth.sin(age * 0.4F);
            // the gold energy that holds his weight, inside the ring and in a thin line round it
            for (int i = 1; i <= 3; i++) {
                float k = ((age * 0.05F + i / 3.0F) % 1.0F);
                EnergyGeometry.ring(pose, glow, c, UP, radius * (1.0F - k), 0.05F, SEGMENTS, argb(color, pulse * k * grow));
            }
            EnergyGeometry.ring(pose, glow, c, UP, radius + 0.06F, 0.12F, SEGMENTS, argb(color, pulse));
            return;
        }
        // in flight: whirling, with a tail of energy behind it
        Vec3 moved = new Vec3(ring.getX() - ring.xOld, ring.getY() - ring.yOld, ring.getZ() - ring.zOld);
        Vec3 way = moved.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : moved.normalize();
        Vec3 side = sideOf(way);
        float a = age * 1.3F + ring.getId();
        Vec3 normal = side.scale(Mth.cos(a)).add(way.cross(side).scale(Mth.sin(a)));
        Vec3 mid = at.add(0.0, 0.25, 0.0);
        rings.add(new Ring(mid, normal, 0.26F, 0.1F));
        Vec3 c = mid.subtract(camera);
        double tail = Math.min(3.0, moved.length() * 1.8);
        ribbon(pose, glow, c, c.subtract(way.scale(tail)), 0.34F, 0.02F, argb(color, 0.7F), argb(color, 0.0F));
        EnergyGeometry.ring(pose, glow, c, normal, 0.32F, 0.1F, SEGMENTS, argb(color, 0.6F));
    }

    /** While he walks on the Rings, the ones that are not a step now wait at his feet. */
    private static void waiting(AbstractClientPlayer player, ShangChiActing.View v, List<RingEntity> away, List<Ring> rings, Vec3 camera, float pt, float time) {
        int laid = 0;
        for (RingEntity ring : away) {
            if (ring.ownerId() == player.getId() && ring.kind() != RingEntity.SHOT) {
                laid++;
            }
        }
        Vec3 feet = player.getPosition(pt);
        for (int i = Math.min(laid, ShangChiAbilities.STEP_RINGS); i < ShangChiAbilities.STEP_RINGS; i++) {
            rings.add(new Ring(feet.add(0.0, 0.16 + 0.22 * i + 0.04 * Mth.sin(time * 0.2F + i * 2.0F), 0.0), UP, 0.42F, 0.09F));
        }
    }

    // ---- the whip ----

    /** The lash: the whip comes round from behind his shoulder, the tip last, cracks before him and runs out. */
    private static void lash(Minecraft mc, AbstractClientPlayer player, float t, int color, List<Ring> rings, Matrix4f pose, VertexConsumer glow,
                             Vec3 camera, float pt, float time) {
        Vec3 from = hand(mc, player, true, pt);
        Vec3 look = player.getViewVector(pt);
        double mirror = player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0;
        Vec3 side = sideOf(look).scale(mirror);
        Vec3 up = side.scale(mirror).cross(look).normalize();
        float end = Mth.clamp((ShangChiAbilities.WHIP_TICKS - t) / 4.0F, 0.0F, 1.0F);
        float reach = (float) ShangChiAbilities.WHIP_REACH * Mth.clamp(0.35F + t / ShangChiAbilities.WHIP_CRACK * 0.65F, 0.0F, 1.0F) * (0.25F + 0.75F * end);
        int n = 20;
        List<Vec3> line = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n;
            // the farther along the whip, the later it follows the hand
            float u = Mth.clamp((t - 2.6F * s) / ShangChiAbilities.WHIP_CRACK, 0.0F, 1.6F);
            double angle = Math.toRadians(125.0 - 118.0 * u);
            Vec3 way = look.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
            double lift = 0.9 * Math.sin(Math.PI * s) * (1.0 - u * 0.7) + 0.16 * Math.sin(s * 9.0 - t * 1.4) * s;
            line.add(from.add(way.scale(reach * s)).add(up.scale(lift)));
        }
        rope(line, color, rings, pose, glow, camera, time, 0.2F + 0.8F * end);
    }

    /** The whip as it is drawn: a line of golden energy with sparks round it, and five rings along it. */
    private static void rope(List<Vec3> line, int color, List<Ring> rings, Matrix4f pose, VertexConsumer glow, Vec3 camera, float time, float alpha) {
        List<Vec3> seen = new ArrayList<>(line.size());
        for (Vec3 p : line) {
            seen.add(p.subtract(camera));
        }
        line(pose, glow, seen, 0.26F, argb(color, 0.35F * alpha));
        line(pose, glow, seen, 0.09F, argb(color, 0.95F * alpha));
        line(pose, glow, seen, 0.035F, argb(0xFFF6D8, alpha));
        int last = line.size() - 1;
        for (int i = 1; i <= ShangChiAbilities.WHIP_RINGS; i++) {
            int k = Math.max(1, last * i / ShangChiAbilities.WHIP_RINGS);
            Vec3 way = line.get(k).subtract(line.get(k - 1));
            if (way.lengthSqr() < 1.0E-8) {
                way = UP;
            }
            rings.add(new Ring(line.get(k), way.normalize(), 0.2F, 0.085F));
            EnergyGeometry.ring(pose, glow, seen.get(k), way, 0.27F, 0.07F, 12, argb(color, 0.6F * alpha));
        }
        long seed = (long) (time / 2.0F);
        for (int i = 0; i + 5 < line.size(); i += 5) {
            EnergyGeometry.bolt(pose, glow, seen.get(i), seen.get(i + 5), 0.025F, 0.22F, argb(color, 0.7F * alpha), seed * 31L + i);
        }
    }

    /** The whip holds a creature: a taut line from his hand, and three turns of it with rings round the body. */
    private static void caught(Minecraft mc, ClientLevel level, AbstractClientPlayer player, ShangChiActing.View v, float t, int color, List<Ring> rings,
                               Matrix4f pose, VertexConsumer glow, Vec3 camera, float pt, float time) {
        Entity target = level.getEntity(v.target);
        if (target == null) {
            return;
        }
        Vec3 from = hand(mc, player, true, pt);
        Vec3 feet = target.getPosition(pt);
        float wide = target.getBbWidth() * 0.62F + 0.14F;
        float tall = target.getBbHeight();
        float reach = Mth.clamp(t / 4.0F, 0.0F, 1.0F);
        Vec3 to = feet.add(0.0, tall * 0.72, 0.0);
        List<Vec3> line = new ArrayList<>();
        for (int i = 0; i <= 12; i++) {
            float s = i / 12.0F;
            double wave = 0.18 * Math.sin(s * 7.0 - time * 0.5) * Math.sin(Math.PI * s);
            line.add(from.lerp(to, s * reach).add(0.0, wave, 0.0));
        }
        List<Vec3> seen = new ArrayList<>();
        for (Vec3 p : line) {
            seen.add(p.subtract(camera));
        }
        float wrap = Mth.clamp((t - 4.0F) / 5.0F, 0.0F, 1.0F);
        List<Vec3> coil = new ArrayList<>();
        int turns = 60;
        for (int i = 0; i <= turns * wrap; i++) {
            float s = i / (float) turns;
            double a = s * Math.PI * 6.0 + time * 0.12;
            coil.add(feet.add(Math.cos(a) * wide, tall * (0.76 - 0.5 * s), Math.sin(a) * wide).subtract(camera));
        }
        float pulse = 0.8F + 0.2F * Mth.sin(time * 0.8F);
        for (List<Vec3> path : List.of(seen, coil)) {
            if (path.size() > 1) {
                line(pose, glow, path, 0.24F, argb(color, 0.35F * pulse));
                line(pose, glow, path, 0.08F, argb(color, 0.95F));
                line(pose, glow, path, 0.03F, argb(0xFFF6D8, 1.0F));
            }
        }
        for (int i = 0; i < 2; i++) {
            int k = 4 + 4 * i;
            rings.add(new Ring(line.get(k), line.get(k).subtract(line.get(k - 1)).normalize(), 0.2F, 0.085F));
        }
        for (int i = 0; i < 3; i++) {
            if (wrap * 3.0F > i) {
                Vec3 tilt = new Vec3(0.18 * Math.sin(i * 2.1 + time * 0.1), 1.0, 0.18 * Math.cos(i * 2.1 + time * 0.1)).normalize();
                rings.add(new Ring(feet.add(0.0, tall * (0.72 - 0.22 * i), 0.0), tilt, wide, 0.12F));
            }
        }
    }

    // ---- the shield ----

    private static float shieldRadius(boolean own) {
        return own ? 1.25F : 1.05F;
    }

    /** The middle of the shield before him, and the two directions across it. */
    private static Vec3[] frame(Minecraft mc, AbstractClientPlayer player, float pt) {
        Vec3 look = player.getViewVector(pt);
        Vec3 side = sideOf(look);
        Vec3 up = side.cross(look).normalize();
        double far = own(mc, player) ? 1.9 : 1.25;
        return new Vec3[]{player.getEyePosition(pt).add(look.scale(far)).add(up.scale(own(mc, player) ? 0.0 : -0.35)), side, up};
    }

    /** The ten rings in two circles that spin against each other, too fast for the eye: each leaves an arc of light. */
    private static void shield(Minecraft mc, AbstractClientPlayer player, float t, int color, List<Ring> rings, Matrix4f pose, VertexConsumer glow,
                               Vec3 camera, float pt) {
        Vec3[] f = frame(mc, player, pt);
        boolean own = own(mc, player);
        Vec3 look = player.getViewVector(pt);
        float open = Mth.clamp(t / 4.0F, 0.0F, 1.0F);
        float outer = shieldRadius(own) * open;
        float dim = own ? 0.45F : 1.0F;
        for (int c = 0; c < 2; c++) {
            float radius = c == 0 ? outer : outer * 0.52F;
            float spin = (c == 0 ? 1.0F : -1.35F) * (0.5F * t + 0.35F * Math.min(t, 20.0F));
            for (int i = 0; i < 5; i++) {
                float a = spin + Mth.TWO_PI * i / 5.0F;
                rings.add(new Ring(round(f, radius, a), look, c == 0 ? 0.28F : 0.22F, 0.09F));
                Vec3 before = round(f, radius, a).subtract(camera);
                for (int k = 1; k <= 6; k++) {
                    Vec3 next = round(f, radius, a - Math.signum(spin) * k * 0.17F).subtract(camera);
                    ribbon(pose, glow, before, next, 0.32F, 0.32F, argb(color, dim * 0.4F * (1.0F - (k - 1) / 6.0F)),
                            argb(color, dim * 0.4F * (1.0F - k / 6.0F)));
                    before = next;
                }
            }
            EnergyGeometry.ring(pose, glow, f[0].subtract(camera), look, radius + 0.3F, 0.06F, 32, argb(color, dim * 0.8F));
        }
    }

    private static Vec3 round(Vec3[] f, float radius, float a) {
        return f[0].add(f[1].scale(radius * Mth.cos(a))).add(f[2].scale(radius * Mth.sin(a)));
    }

    // ---- the vortex ----

    /** How far round the rings have gone after {@code t} ticks of spinning: faster and faster. */
    private static float spun(float t) {
        return 0.16F * t + 0.0085F * t * t;
    }

    /** Where ring {@code i} is on its own great circle round the creature. */
    private static Vec3 orbit(Vec3 mid, int i, float radius, float a) {
        double tilt = Math.PI * i / 10.0;
        double turn = Math.PI * 2.0 * i * 0.618;
        Vec3 u = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
        Vec3 w = new Vec3(-Math.sin(turn) * Math.cos(tilt), Math.sin(tilt), Math.cos(turn) * Math.cos(tilt));
        double b = a + i * 1.7;
        return mid.add(u.scale(radius * Math.cos(b))).add(w.scale(radius * Math.sin(b)));
    }

    /** All ten rings round the creature: they fly out, spin up a golden vortex, and close on it. */
    private static void vortex(Minecraft mc, ClientLevel level, AbstractClientPlayer player, ShangChiActing.View v, float t, int color, List<Ring> rings,
                               Matrix4f pose, VertexConsumer glow, Vec3 camera, float pt) {
        Entity target = level.getEntity(v.target);
        if (target == null) {
            return;
        }
        Vec3 mid = target.getPosition(pt).add(0.0, target.getBbHeight() * 0.5, 0.0);
        float full = Math.max(target.getBbWidth(), target.getBbHeight()) * 0.5F + 1.2F;
        float power = v.act == Act.VORTEX_FLY ? 0.0F : v.act == Act.VORTEX_SPIN ? Mth.clamp(t / ShangChiAbilities.VORTEX_SPIN, 0.0F, 1.0F)
                : Mth.clamp(v.spun / ShangChiAbilities.VORTEX_SPIN, 0.0F, 1.0F);
        float radius = full;
        float a = 0.0F;
        float fly = 1.0F;
        if (v.act == Act.VORTEX_FLY) {
            fly = Mth.clamp(t / ShangChiAbilities.VORTEX_FLY, 0.0F, 1.0F);
        } else if (v.act == Act.VORTEX_SPIN) {
            a = spun(t);
        } else {
            float in = Mth.clamp(t / ShangChiAbilities.VORTEX_CRUSH, 0.0F, 1.0F);
            a = spun(v.spun + t);
            radius = Mth.lerp(in * in, full, 0.3F);
            power = Math.min(1.0F, power + in);
        }
        float speed = v.act == Act.VORTEX_FLY ? 0.0F : 0.16F + 0.017F * (v.act == Act.VORTEX_SPIN ? t : v.spun);
        float arc = Math.min(2.6F, 0.4F + speed * 1.8F);
        for (int i = 0; i < ShangChiAbilities.VORTEX_RINGS; i++) {
            Vec3 at = orbit(mid, i, radius, a);
            if (fly < 1.0F) {
                // from his arms, each a moment after the other, in a curve
                float own = Mth.clamp(fly * 1.35F - i * 0.035F, 0.0F, 1.0F);
                Vec3 from = hand(mc, player, i % 2 == 0, pt);
                Vec3 bow = new Vec3(Math.sin(i * 2.4) * 1.2, 0.8 + 0.5 * Math.cos(i * 1.9), Math.cos(i * 2.4) * 1.2).scale(Math.sin(Math.PI * own));
                Vec3 to = at;
                at = from.lerp(to, own).add(bow);
                Vec3 behind = from.lerp(to, Math.max(0.0F, own - 0.16F)).add(bow.scale(0.8));
                ribbon(pose, glow, at.subtract(camera), behind.subtract(camera), 0.3F, 0.02F, argb(color, 0.7F),
                        argb(color, 0.0F));
            } else {
                Vec3 before = at.subtract(camera);
                int steps = 10;
                for (int k = 1; k <= steps; k++) {
                    Vec3 next = orbit(mid, i, radius, a - arc * k / steps).subtract(camera);
                    float f0 = 1.0F - (k - 1) / (float) steps;
                    float f1 = 1.0F - k / (float) steps;
                    ribbon(pose, glow, before, next, 0.3F * f0 + 0.03F, 0.3F * f1 + 0.03F, argb(color, 0.75F * f0),
                            argb(color, 0.75F * f1));
                    before = next;
                }
            }
            Vec3 out = at.subtract(mid);
            rings.add(new Ring(at, out.lengthSqr() < 1.0E-6 ? UP : out.normalize(), 0.34F, 0.12F));
        }
        if (v.act == Act.VORTEX_FLY) {
            return;
        }
        // the energy they gather: golden streams winding up round the creature, more and brighter
        float spin = a * 0.55F;
        float alpha = 0.15F + 0.5F * power;
        for (int h = 0; h < 6; h++) {
            List<Vec3> stream = new ArrayList<>();
            for (int k = 0; k <= 16; k++) {
                float s = k / 16.0F;
                double w = radius * (0.35 + 0.5 * Math.sin(Math.PI * s)) * (0.9 + 0.1 * Math.sin(spin + h));
                double b = spin + Math.PI * h / 3.0 + s * 4.2;
                stream.add(mid.add(Math.cos(b) * w, (s - 0.5) * radius * 1.8, Math.sin(b) * w).subtract(camera));
            }
            line(pose, glow, stream, 0.22F + 0.2F * power, argb(color, alpha * 0.6F));
            line(pose, glow, stream, 0.05F, argb(0xFFF0C0, alpha));
        }
        if (power > 0.25F) {
            long seed = (long) (level.getGameTime() / 2);
            for (int i = 0; i < 2 + (int) (6 * power); i++) {
                Vec3 p = orbit(mid, i, radius, a).subtract(camera);
                EnergyGeometry.bolt(pose, glow, p, mid.subtract(camera), 0.04F, 0.5F, argb(color, 0.8F * power), seed * 17L + i);
            }
        }
        if (v.act == Act.VORTEX_CRUSH) {
            float in = Mth.clamp(t / ShangChiAbilities.VORTEX_CRUSH, 0.0F, 1.0F);
            EnergyGeometry.veil(pose, glow, mid.subtract(camera), radius * 0.9F, 14, 8, color, (0.15F + 0.35F * in) * light, (0.4F + 0.5F * in) * light);
        }
    }

    // ---- the moments, drawn ----

    /** Rings on their way back to his arms, in a curve, one behind the other. */
    private static void comingBack(ClientLevel level, Moment m, float t, List<Ring> rings, Matrix4f pose, VertexConsumer glow, Vec3 camera, float pt) {
        if (!(level.getEntity(m.playerId) instanceof AbstractClientPlayer player)) {
            return;
        }
        int color = AbilityColors.color(player, HeroAbility.SHANG_CHI_SHOT, GOLD);
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < (int) m.size; i++) {
            float own = Mth.clamp(t * 1.3F - i * 0.03F, 0.0F, 1.0F);
            if (own >= 1.0F) {
                continue; // (on his arm)
            }
            own = own * own * (3.0F - 2.0F * own);
            Vec3 to = hand(mc, player, i % 2 == 0, pt);
            double far = Math.min(1.5, m.at.distanceTo(to) * 0.2);
            Vec3 bow = new Vec3(Math.sin(i * 2.4) * far, 0.6 * far * (1.0 + Math.cos(i * 1.9)), Math.cos(i * 2.4) * far);
            Vec3 at = m.at.lerp(to, own).add(bow.scale(Math.sin(Math.PI * own)));
            float before = Math.max(0.0F, own - 0.12F);
            Vec3 behind = m.at.lerp(to, before).add(bow.scale(Math.sin(Math.PI * before)));
            float a = (t * m.ticks) * 1.1F + i;
            rings.add(new Ring(at, new Vec3(Math.cos(a), Math.sin(a), 0.4 * Math.sin(a * 0.7)).normalize(), 0.24F, 0.1F));
            ribbon(pose, glow, at.subtract(camera), behind.subtract(camera), 0.26F, 0.02F, argb(color, 0.6F),
                    argb(color, 0.0F));
        }
    }

    /** The vortex goes off: a flash, golden shells and rings of light thrown out, and bolts. */
    private static void boom(Moment m, float t, Matrix4f pose, VertexConsumer glow, Vec3 camera, float time) {
        Vec3 c = m.at.subtract(camera);
        float out = 1.0F - (1.0F - t) * (1.0F - t);
        float fade = 1.0F - t;
        float radius = 0.4F + m.size * out;
        EnergyGeometry.veil(pose, glow, c, radius, 20, 12, GOLD, 0.35F * fade * light, 0.8F * fade * light);
        EnergyGeometry.veil(pose, glow, c, radius * 0.6F, 16, 10, 0xFFF0C0, 0.7F * fade * fade * light, 0.9F * fade * fade * light);
        for (int i = 0; i < 4; i++) {
            Vec3 n = new Vec3(Math.sin(i * 1.9) * 0.7, 1.0 - 0.3 * i, Math.cos(i * 1.9) * 0.7);
            EnergyGeometry.ring(pose, glow, c, n, radius * (1.1F + 0.15F * i), 0.28F * fade + 0.03F, 36, argb(GOLD, 0.9F * fade));
        }
        for (int i = 0; i < 10; i++) {
            RandomSource r = RandomSource.create(m.born * 31L + i);
            Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            EnergyGeometry.bolt(pose, glow, c, c.add(d.scale(radius * 1.2)), 0.07F, 0.7F, argb(0xFFE3A0, fade), (long) (time / 2.0F) * 13L + i);
        }
    }

    /** The air: pale rings that open as they run out along the blow. */
    private static void burst(Moment m, float t, Matrix4f pose, VertexConsumer air, Vec3 camera) {
        Vec3 c = m.at.subtract(camera);
        float out = 1.0F - (1.0F - t) * (1.0F - t);
        float fade = (1.0F - t) * (1.0F - t);
        switch (m.kind) {
            case RingsFxPayload.WAVE -> {
                for (int i = 0; i < 4; i++) {
                    float far = Math.max(0.0F, out * 1.2F - i * 0.14F);
                    EnergyGeometry.ring(pose, air, c.add(m.dir.scale(m.size * far)), m.dir, 0.8F + m.size * 0.45F * far, 0.12F + 0.5F * far, 36,
                            argb(AIR, 0.6F * fade));
                }
            }
            case RingsFxPayload.BLAST, RingsFxPayload.PUNCH, RingsFxPayload.HURL -> {
                for (int i = 0; i < 3; i++) {
                    float far = Math.max(0.0F, out * 1.15F - i * 0.18F);
                    EnergyGeometry.ring(pose, air, c.add(m.dir.scale(m.size * 0.9 * far)), m.dir, 0.25F + m.size * 0.55F * far, 0.1F + 0.3F * far, 28,
                            argb(AIR, 0.75F * fade));
                }
            }
            case RingsFxPayload.LEAP -> EnergyGeometry.ring(pose, air, c, UP, 0.5F + 1.1F * out, 0.14F, 28, argb(AIR, 0.6F * fade));
            case RingsFxPayload.BOOM -> EnergyGeometry.ring(pose, air, c, UP, m.size * 1.5F * out, 0.5F, 40, argb(AIR, 0.6F * fade));
            default -> {
            }
        }
    }

    /** A see-through disc, clearer in the middle than at its rim. */
    private static void disc(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 side, Vec3 up, float radius, int color, float middle, float rim) {
        int n = 28;
        int inner = argb(color, middle);
        int outer = argb(color, rim);
        for (int i = 0; i < n; i++) {
            float a = Mth.TWO_PI * i / n;
            float b = Mth.TWO_PI * (i + 1) / n;
            point(pose, vc, c, inner);
            point(pose, vc, c.add(side.scale(radius * Mth.cos(a))).add(up.scale(radius * Mth.sin(a))), outer);
            point(pose, vc, c.add(side.scale(radius * Mth.cos(b))).add(up.scale(radius * Mth.sin(b))), outer);
            point(pose, vc, c, inner);
        }
    }

    private static void point(Matrix4f pose, VertexConsumer vc, Vec3 p, int argb) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb);
    }

    // ---- the metal ----

    /** A ring of gold: a square band bent round, always lit (the Rings glow of themselves). */
    static void torus(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 normal, float radius, float thick) {
        Vec3 u = normal.cross(Math.abs(normal.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : UP).normalize();
        Vec3 v = normal.cross(u).normalize();
        double half = thick * 0.5;
        Vec3 up = normal.scale(half);
        for (int i = 0; i < SEGMENTS; i++) {
            double a = Math.PI * 2.0 * i / SEGMENTS;
            double b = Math.PI * 2.0 * (i + 1) / SEGMENTS;
            Vec3 da = u.scale(Math.cos(a)).add(v.scale(Math.sin(a)));
            Vec3 db = u.scale(Math.cos(b)).add(v.scale(Math.sin(b)));
            float s0 = (i % 6) / 6.0F;
            float s1 = s0 + 1.0F / 6.0F;
            Vec3 oa = c.add(da.scale(radius + half));
            Vec3 ob = c.add(db.scale(radius + half));
            Vec3 ia = c.add(da.scale(radius - half));
            Vec3 ib = c.add(db.scale(radius - half));
            face(pose, vc, oa.subtract(up), ob.subtract(up), ob.add(up), oa.add(up), s0, s1, 0.0F, 0.5F, da);
            face(pose, vc, ib.subtract(up), ia.subtract(up), ia.add(up), ib.add(up), s1, s0, 0.5F, 1.0F, da.scale(-1.0));
            face(pose, vc, oa.add(up), ob.add(up), ib.add(up), ia.add(up), s0, s1, 0.5F, 1.0F, normal);
            face(pose, vc, ob.subtract(up), oa.subtract(up), ia.subtract(up), ib.subtract(up), s1, s0, 0.5F, 1.0F, normal.scale(-1.0));
        }
    }

    private static void face(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, float v0, float v1, Vec3 n) {
        metal(pose, vc, a, u0, v1, n);
        metal(pose, vc, b, u1, v1, n);
        metal(pose, vc, c, u1, v0, n);
        metal(pose, vc, d, u0, v0, n);
    }

    private static void metal(Matrix4f pose, VertexConsumer vc, Vec3 p, float u, float v, Vec3 n) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal((float) n.x, (float) n.y, (float) n.z);
    }
}
