package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * What is seen of the Sentry's powers in the world (3.37): the bursts of the Flying Punch, and
 * the shadows of the Void (his look is not seen: what it rests on just burns). All of it is laid as a see-through veil, not as added light: the Void's black could not be seen as
 * light, and sunlight added to a bright sky is only white.
 */
public final class SentryFx {
    private static final int SUN = 0xFFC21A;
    private static final int BLACK = 0x050308;
    private static final double MAX_DISTANCE = 128.0;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    /** A moment in the world: a blow, the crash, the Void's coming or going. */
    private record Moment(int kind, Vec3 from, Vec3 at, boolean dark, long born, int ticks) {
    }

    private static final List<Moment> MOMENTS = new ArrayList<>();

    private SentryFx() {
    }

    // ---- the moments ----

    static void add(ClientLevel level, SentryFxPayload p) {
        boolean dark = p.kind() == SentryFxPayload.VOID_COMES || p.kind() == SentryFxPayload.VOID_GOES
                || level.getEntity(p.entityId()) instanceof AbstractClientPlayer player && Powers.get(player).isVoid();
        int ticks = switch (p.kind()) {
            case SentryFxPayload.VOID_COMES -> 40;
            case SentryFxPayload.VOID_GOES -> 24;
            case SentryFxPayload.CRASH -> 14;
            case SentryFxPayload.BEAM -> 6;
            default -> 9;
        };
        MOMENTS.add(new Moment(p.kind(), p.kind() == SentryFxPayload.BEAM ? hands(level, p) : p.at(), p.at(), dark, level.getGameTime(), ticks));
        int n = EnhancedClientConfig.reducedMotion() ? 8 : 30;
        RandomSource r = level.random;
        ParticleOptions what = dark ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD;
        switch (p.kind()) {
            case SentryFxPayload.STRIKE, SentryFxPayload.SMASH -> {
                double y = p.kind() == SentryFxPayload.STRIKE ? 0.4 : -0.5;
                for (int i = 0; i < n / 2; i++) {
                    level.addParticle(what, p.at().x, p.at().y, p.at().z, r.nextGaussian() * 0.16, y * r.nextDouble(), r.nextGaussian() * 0.16);
                }
            }
            case SentryFxPayload.CRASH -> {
                if (!dark) {
                    level.addParticle(ParticleTypes.EXPLOSION_EMITTER, p.at().x, p.at().y + 0.4, p.at().z, 0.0, 0.0, 0.0);
                }
                BlockState ground = level.getBlockState(net.minecraft.core.BlockPos.containing(p.at().x, p.at().y - 0.3, p.at().z));
                for (int i = 0; i < n * 2; i++) {
                    float a = Mth.TWO_PI * i / (n * 2);
                    double speed = 0.3 + 0.3 * r.nextDouble();
                    level.addParticle(what, p.at().x, p.at().y + 0.2, p.at().z, Mth.cos(a) * speed, 0.05 + 0.1 * r.nextDouble(), Mth.sin(a) * speed);
                    if (!ground.isAir()) {
                        level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), p.at().x + Mth.cos(a), p.at().y + 0.2, p.at().z + Mth.sin(a),
                                Mth.cos(a) * 4.0 * speed, 4.0 * r.nextDouble(), Mth.sin(a) * 4.0 * speed);
                    }
                }
            }
            case SentryFxPayload.VOID_COMES -> {
                for (int i = 0; i < n * 3; i++) {
                    Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(0.15 + 0.3 * r.nextDouble());
                    level.addParticle(i % 2 == 0 ? ParticleTypes.SQUID_INK : ParticleTypes.LARGE_SMOKE, p.at().x, p.at().y + 1.0, p.at().z, v.x, v.y, v.z);
                }
            }
            case SentryFxPayload.VOID_GOES -> {
                for (int i = 0; i < n * 2; i++) {
                    Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(0.1 + 0.2 * r.nextDouble());
                    level.addParticle(ParticleTypes.END_ROD, p.at().x, p.at().y + 1.0, p.at().z, v.x, v.y, v.z);
                }
            }
            case SentryFxPayload.BEAM -> {
                for (int i = 0; i < n / 4; i++) {
                    level.addParticle(ParticleTypes.END_ROD, p.at().x, p.at().y, p.at().z, r.nextGaussian() * 0.12, r.nextGaussian() * 0.12,
                            r.nextGaussian() * 0.12);
                }
            }
            default -> {
            }
        }
    }

    /** Where a ray of the Sun Beam leaves him: from one palm, then from the other. */
    private static Vec3 hands(ClientLevel level, SentryFxPayload p) {
        if (!(level.getEntity(p.entityId()) instanceof AbstractClientPlayer player)) {
            return p.at();
        }
        Vec3 look = player.getLookAngle();
        Vec3 side = look.cross(UP).normalize().scale(level.getGameTime() / 2 % 2 == 0 ? 0.28 : -0.28);
        return player.getEyePosition().add(look.scale(0.7)).add(side).subtract(0.0, 0.3, 0.0);
    }

    static void tick(ClientLevel level) {
        long now = level.getGameTime();
        MOMENTS.removeIf(m -> now - m.born >= m.ticks || now < m.born);
    }

    static void clear() {
        MOMENTS.clear();
    }

    // ---- drawing ----

    /** Draws everything of the Sentry in the world (from WorldEffectsRenderer; it ends its own batch). */
    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        List<AbstractClientPlayer> acting = new ArrayList<>();
        for (AbstractClientPlayer player : level.players()) {
            if (player.position().distanceToSqr(camera) < MAX_DISTANCE * MAX_DISTANCE && (Powers.get(player).isVoid() || SentryActing.gazing(player))) {
                acting.add(player);
            }
        }
        if (acting.isEmpty() && MOMENTS.isEmpty()) {
            return;
        }
        VertexConsumer veil = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        for (AbstractClientPlayer player : acting) {
            boolean dark = Powers.get(player).isVoid();
            Entity target = SentryActing.gazedAt(player);
            if (dark && target != null) {
                shroud(target, pose, veil, camera, partialTick, time); // (the Sentry's own look needs nothing: it just burns)
            }
            if (dark) {
                Entity held = level.getEntity(Powers.get(player).heldEntityId());
                if (held != null) {
                    shroud(held, pose, veil, camera, partialTick, time);
                }
                if (!player.isSpectator() && !(player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) {
                    pool(player, pose, veil, camera, partialTick, time);
                }
            }
        }
        for (Moment m : MOMENTS) {
            float t = (level.getGameTime() - m.born + partialTick) / m.ticks;
            if (t >= 0.0F && t < 1.0F) {
                moment(m, t, pose, veil, camera);
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
    }

    private static Vec3 middle(Entity e, float pt) {
        return e.getPosition(pt).add(0.0, e.getBbHeight() * 0.5, 0.0);
    }

    /** What the Void holds, or looks at, is wrapped in a shadow. */
    private static void shroud(Entity held, Matrix4f pose, VertexConsumer veil, Vec3 camera, float pt, float time) {
        float size = Math.max(held.getBbWidth(), held.getBbHeight()) * 0.66F;
        EnergyGeometry.veil(pose, veil, middle(held, pt).subtract(camera), size * (1.0F + 0.05F * Mth.sin(time * 0.4F)), 16, 10, BLACK, 0.3F, 0.8F);
    }

    /** The dark pool of the Void on the ground it stands on. (3.40: no shadows wave off its back, they trailed it like a tail.) */
    private static void pool(AbstractClientPlayer player, Matrix4f pose, VertexConsumer veil, Vec3 camera, float pt, float time) {
        if (!player.onGround()) {
            return;
        }
        Vec3 feet = player.getPosition(pt).subtract(camera);
        for (int i = 0; i < 4; i++) {
            float r = 0.35F + 0.34F * i + 0.06F * Mth.sin(time * 0.1F + i);
            EnergyGeometry.ring(pose, veil, feet.add(0.0, 0.02 + 0.004 * i, 0.0), UP, r, 0.36F, 28, EnergyGeometry.argb(BLACK, 0.7F - 0.16F * i));
        }
    }

    private static void moment(Moment m, float t, Matrix4f pose, VertexConsumer veil, Vec3 camera) {
        Vec3 c = m.at.subtract(camera);
        float out = 1.0F - (1.0F - t) * (1.0F - t);
        float fade = 1.0F - t;
        int color = m.dark ? BLACK : SUN;
        switch (m.kind) {
            case SentryFxPayload.STRIKE, SentryFxPayload.SMASH -> {
                double way = m.kind == SentryFxPayload.STRIKE ? 1.0 : -1.0;
                for (int i = 0; i < 3; i++) {
                    float far = Math.max(0.0F, out * 1.2F - i * 0.2F);
                    EnergyGeometry.ring(pose, veil, c.add(0.0, way * 2.6 * far, 0.0), UP, 0.3F + 1.5F * far, 0.1F + 0.3F * far, 28,
                            EnergyGeometry.argb(i == 1 ? m.dark ? 0x241433 : 0xFFF6D8 : color, 0.8F * fade));
                }
            }
            case SentryFxPayload.CRASH -> {
                for (int i = 0; i < 3; i++) {
                    float far = Math.max(0.0F, out * 1.15F - i * 0.15F);
                    EnergyGeometry.ring(pose, veil, c.add(0.0, 0.12 + 0.1 * i, 0.0), UP, 0.4F + 4.4F * far, 0.25F + 0.5F * far, 40,
                            EnergyGeometry.argb(i == 1 ? m.dark ? 0x241433 : 0xFFF6D8 : color, 0.85F * fade));
                }
            }
            case SentryFxPayload.BEAM -> {
                // a bolt of light that has crossed the air at once, and burns out: a wide golden glow round a white heart
                Vec3 from = m.from.subtract(camera);
                EnergyGeometry.ribbon(pose, veil, from, c, 0.16F + 0.1F * fade, 0.34F * fade + 0.08F, EnergyGeometry.argb(SUN, 0.55F * fade),
                        EnergyGeometry.argb(SUN, 0.7F * fade));
                EnergyGeometry.ribbon(pose, veil, from, c, 0.09F * fade + 0.02F, 0.15F * fade + 0.02F, EnergyGeometry.argb(0xFFFBEA, 0.95F * fade),
                        EnergyGeometry.argb(0xFFFBEA, 0.95F * fade));
                EnergyGeometry.veil(pose, veil, c, 0.35F + 0.9F * out, 14, 8, 0xFFF1B8, 0.5F * fade, 0.85F * fade);
                EnergyGeometry.veil(pose, veil, from, 0.12F + 0.14F * fade, 10, 6, 0xFFFBEA, 0.8F * fade, 0.9F * fade);
            }
            case SentryFxPayload.VOID_BLOW -> EnergyGeometry.veil(pose, veil, c, 0.3F + 0.8F * out, 14, 8, BLACK, 0.4F * fade, 0.8F * fade);
            case SentryFxPayload.VOID_COMES -> {
                // it draws in round him for half of the time, and bursts
                float in = Mth.clamp(t * 2.0F, 0.0F, 1.0F);
                float burst = Mth.clamp(t * 2.0F - 1.0F, 0.0F, 1.0F);
                Vec3 mid = c.add(0.0, 1.0, 0.0);
                if (burst <= 0.0F) {
                    EnergyGeometry.veil(pose, veil, mid, 5.0F - 3.4F * in, 24, 14, BLACK, 0.5F * in, 0.85F * in);
                } else {
                    float o = 1.0F - (1.0F - burst) * (1.0F - burst);
                    EnergyGeometry.veil(pose, veil, mid, 1.6F + 8.0F * o, 28, 16, BLACK, 0.55F * (1.0F - burst), 0.9F * (1.0F - burst));
                    EnergyGeometry.ring(pose, veil, c.add(0.0, 0.15, 0.0), UP, 1.0F + 11.0F * o, 1.2F, 48, EnergyGeometry.argb(BLACK, 0.8F * (1.0F - burst)));
                }
            }
            case SentryFxPayload.VOID_GOES -> {
                EnergyGeometry.veil(pose, veil, c.add(0.0, 1.0, 0.0), 0.8F + 4.0F * out, 24, 14, SUN, 0.35F * fade, 0.8F * fade);
                EnergyGeometry.ring(pose, veil, c.add(0.0, 0.15, 0.0), UP, 0.6F + 6.0F * out, 0.6F, 40, EnergyGeometry.argb(0xFFF6D8, 0.8F * fade));
            }
            default -> {
            }
        }
    }
}
