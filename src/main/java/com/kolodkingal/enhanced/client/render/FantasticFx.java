package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The client side of the Fantastic Four (3.26): what {@link FantasticFxPayload} says happened, drawn in the world (from
 * {@code WorldEffectsRenderer}): Mister Fantastic's arm stretched out to his punch, his neck stretched out with his head at
 * its end (and, for himself, his eyes there), his ball; the Invisible Woman's force waves, the fields round what she holds
 * and the fields she hurls, and the faint edge of her field of invisibility; the Torch's Supernova ring; the Thing's quakes.
 * Who is unseen is decided here too ({@link #hidden}): Sue while invisible, and every player in her field.
 */
public final class FantasticFx {
    private static final int REED_BLUE = 0x2E6FD8;
    private static final int REED_SKIN = 0xE7B897;
    private static final int SUE_BLUE = 0x9FDCFF;
    private static final double DRAW_DISTANCE = 128.0;

    /** A moment drawn for a while: kind, who, where, since when, how long. */
    private record Moment(int kind, int entityId, Vec3 a, Vec3 b, int arg, int arg2, long start, int life) {
    }

    private static final List<Moment> MOMENTS = new ArrayList<>();
    /** Reed's heads out: player id → where. */
    private static final Map<Integer, Vec3> HEADS = new HashMap<>();
    /** Sue's fields of invisibility: her id → (center, radius). */
    private static final Map<Integer, double[]> FIELDS = new HashMap<>();
    /** Sue's grabs: target id → her id. */
    private static final Map<Integer, Integer> GRABS = new HashMap<>();
    /** Sue's hurled fields: id → moment. */
    private static final Map<Integer, Moment> HURLS = new HashMap<>();

    private static ArmorStand eye;

    private FantasticFx() {
    }

    // ---- what the server says ----

    public static void onPayload(FantasticFxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        switch (p.kind()) {
            case FantasticFxPayload.STRETCH -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), 0, now, Math.max(2, p.arg())));
            case FantasticFxPayload.HEAD -> {
                if (p.arg() == 1) {
                    HEADS.put(p.entityId(), p.a());
                } else {
                    HEADS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.PUSH -> {
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), 0, now, 10));
                for (int i = 0; i < 30; i++) {
                    Vec3 at = p.a().add(p.b().scale(1.5 + mc.level.random.nextDouble() * p.arg()));
                    mc.level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, p.b().x * 0.6, p.b().y * 0.6, p.b().z * 0.6);
                }
            }
            case FantasticFxPayload.GRAB -> {
                if (p.arg2() == 1) {
                    GRABS.put(p.arg(), p.entityId());
                } else {
                    GRABS.remove(p.arg());
                }
            }
            case FantasticFxPayload.HURL -> HURLS.put(p.arg(), new Moment(p.kind(), p.entityId(), p.a(), p.b(), p.arg(), 0, now, 80));
            case FantasticFxPayload.HURL_END -> {
                HURLS.remove(p.arg());
                MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, 3, 0, now, 10));
            }
            case FantasticFxPayload.FIELD -> {
                if (p.arg2() == 1) {
                    FIELDS.put(p.entityId(), new double[] {p.a().x, p.a().y, p.a().z, p.arg() / 10.0});
                } else {
                    FIELDS.remove(p.entityId());
                }
            }
            case FantasticFxPayload.COSMIC -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), 0, now, 60));
            case FantasticFxPayload.NOVA -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), 0, now, 20));
            case FantasticFxPayload.QUAKE -> MOMENTS.add(new Moment(p.kind(), p.entityId(), p.a(), Vec3.ZERO, p.arg(), p.arg2(), now,
                    p.arg2() == 1 ? 16 : 8));
            default -> {
            }
        }
    }

    // ---- who is unseen ----

    /** Whether this player is not drawn: Sue invisible, or anyone in one of her fields (not to herself in first person). */
    public static boolean hidden(Player player) {
        PowerData data = Powers.get(player);
        if (data.is(Live.SUE_INVISIBLE) || data.is(Live.REED_BALL)) {
            return true;
        }
        if (FIELDS.isEmpty()) {
            return false;
        }
        Vec3 at = player.position().add(0, player.getBbHeight() * 0.5, 0);
        for (double[] f : FIELDS.values()) {
            double dx = at.x - f[0];
            double dy = at.y - f[1];
            double dz = at.z - f[2];
            if (dx * dx + dy * dy + dz * dz <= f[3] * f[3]) {
                return true;
            }
        }
        return false;
    }

    // ---- every tick ----

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            MOMENTS.clear();
            HEADS.clear();
            FIELDS.clear();
            GRABS.clear();
            HURLS.clear();
            dropEye(mc);
            return;
        }
        long now = mc.level.getGameTime();
        MOMENTS.removeIf(m -> now - m.start() > m.life());
        HURLS.values().removeIf(m -> now - m.start() > m.life());
        // Reed's eyes go out with his head
        Vec3 head = HEADS.get(mc.player.getId());
        if (head != null && Powers.get(mc.player).is(Live.REED_HEAD)) {
            if (eye == null) {
                eye = new ArmorStand(mc.level, head.x, head.y, head.z);
                eye.setInvisible(true);
                eye.setNoGravity(true);
            }
            eye.setPos(head.x, head.y - eye.getEyeHeight(), head.z);
            eye.xo = eye.getX();
            eye.yo = eye.getY();
            eye.zo = eye.getZ();
            eye.xOld = eye.getX();
            eye.yOld = eye.getY();
            eye.zOld = eye.getZ();
            turnEye(mc);
            if (mc.getCameraEntity() != eye) {
                mc.setCameraEntity(eye);
            }
        } else {
            dropEye(mc);
        }
        // the fire of the Torch, the glow of a grab
        for (Map.Entry<Integer, Integer> grab : GRABS.entrySet()) {
            Entity e = mc.level.getEntity(grab.getKey());
            if (e != null && mc.level.random.nextInt(3) == 0) {
                mc.level.addParticle(ParticleTypes.END_ROD, e.getRandomX(0.8), e.getRandomY(), e.getRandomZ(0.8), 0, 0.01, 0);
            }
        }
    }

    private static void turnEye(Minecraft mc) {
        if (eye == null || mc.player == null) {
            return;
        }
        eye.yRotO = eye.getYRot();
        eye.xRotO = eye.getXRot();
        eye.setYRot(mc.player.getYRot());
        eye.setXRot(mc.player.getXRot());
        eye.setYHeadRot(mc.player.getYRot());
        eye.yHeadRotO = eye.yRotO;
    }

    private static void dropEye(Minecraft mc) {
        if (eye != null) {
            if (mc.getCameraEntity() == eye && mc.player != null) {
                mc.setCameraEntity(mc.player);
            }
            eye = null;
        }
    }

    // ---- drawing ----

    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick, float time) {
        boolean any = !MOMENTS.isEmpty() || !HEADS.isEmpty() || !FIELDS.isEmpty() || !GRABS.isEmpty() || !HURLS.isEmpty();
        List<AbstractClientPlayer> balls = new ArrayList<>();
        List<AbstractClientPlayer> torches = new ArrayList<>();
        for (AbstractClientPlayer player : level.players()) {
            PowerData data = Powers.get(player);
            if (data.is(Live.REED_BALL)) {
                balls.add(player);
            }
        }
        if (!any && balls.isEmpty() && torches.isEmpty()) {
            return;
        }
        turnEye(mc);
        long now = level.getGameTime();
        float t = now + partialTick;
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        // Reed: his arm, his neck and head, his ball
        for (Moment m : MOMENTS) {
            if (m.kind() == FantasticFxPayload.STRETCH && level.getEntity(m.entityId()) instanceof AbstractClientPlayer reed) {
                float k = (t - m.start()) / m.life();
                float out = k < 0.5F ? k * 2 : (1 - k) * 2;
                out = Mth.clamp(out * 1.4F, 0, 1);
                Vec3 shoulder = shoulder(reed, partialTick);
                Vec3 fist = shoulder.add(m.a().subtract(shoulder).scale(out));
                tube(pose, vc, shoulder.subtract(camera), fist.subtract(camera), 0.13F, REED_BLUE, 0.98F);
                EnergyGeometry.veil(pose, vc, fist.subtract(camera), 0.2F, 10, 6, REED_SKIN, 0.98F, 0.0F);
            }
        }
        for (Map.Entry<Integer, Vec3> head : HEADS.entrySet()) {
            if (level.getEntity(head.getKey()) instanceof AbstractClientPlayer reed && reed.position().distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                Vec3 neck = reed.getPosition(partialTick).add(0, reed.getBbHeight() * 0.8, 0);
                Vec3 at = head.getValue();
                tube(pose, vc, neck.subtract(camera), at.subtract(camera), 0.09F, REED_SKIN, 0.98F);
                if (!(mc.getCameraEntity() == eye && reed == mc.player)) {
                    cube(pose, vc, at.subtract(camera), 0.25F, REED_SKIN, 0.98F);
                }
            }
        }
        for (AbstractClientPlayer reed : balls) {
            Vec3 at = reed.getPosition(partialTick).add(0, 0.55, 0).subtract(camera);
            EnergyGeometry.veil(pose, vc, at, 0.6F, 16, 10, REED_BLUE, 0.97F, 0.0F);
            float roll = (float) ((reed.getX() + reed.getZ()) * 1.5);
            Vec3 axis = new Vec3(Mth.cos(roll), 0, Mth.sin(roll));
            EnergyGeometry.ring(pose, vc, at, axis, 0.61F, 0.08F, 20, EnergyGeometry.argb(0x111111, 1.0F));
        }
        // Sue: her fields of invisibility (only a shimmer at the edge), the grabs, the hurled fields
        for (double[] f : FIELDS.values()) {
            Vec3 c = new Vec3(f[0], f[1], f[2]);
            if (c.distanceToSqr(camera) < DRAW_DISTANCE * DRAW_DISTANCE) {
                EnergyGeometry.veil(pose, vc, c.subtract(camera), (float) f[3], 32, 16, SUE_BLUE, 0.0F,
                        0.08F + 0.03F * Mth.sin(t * 0.1F));
            }
        }
        for (Map.Entry<Integer, Integer> grab : GRABS.entrySet()) {
            Entity e = level.getEntity(grab.getKey());
            if (e != null) {
                Vec3 c = e.getPosition(partialTick).add(0, e.getBbHeight() * 0.5, 0).subtract(camera);
                float r = (float) Math.max(e.getBbWidth(), e.getBbHeight()) * 0.75F + 0.2F;
                EnergyGeometry.veil(pose, vc, c, r, 20, 12, SUE_BLUE, 0.12F, 0.55F);
            }
        }
        for (Moment m : HURLS.values()) {
            float age = t - m.start();
            Vec3 c = m.a().add(m.b().scale(age)).subtract(camera);
            EnergyGeometry.veil(pose, vc, c, 1.1F, 16, 10, SUE_BLUE, 0.15F, 0.6F);
        }
        for (Moment m : MOMENTS) {
            float k = Mth.clamp((t - m.start()) / m.life(), 0, 1);
            switch (m.kind()) {
                case FantasticFxPayload.PUSH -> {
                    Vec3 c = m.a().add(m.b().scale(1.5 + k * m.arg())).subtract(camera);
                    EnergyGeometry.ring(pose, vc, c, m.b(), 1.0F + k * m.arg() * 0.5F, 0.35F, 28,
                            EnergyGeometry.argb(SUE_BLUE, 0.6F * (1 - k)));
                }
                case FantasticFxPayload.HURL_END -> EnergyGeometry.veil(pose, vc, m.a().subtract(camera), 1.0F + k * m.arg(), 16, 10,
                        SUE_BLUE, 0.3F * (1 - k), 0.5F * (1 - k));
                case FantasticFxPayload.NOVA -> {
                    Vec3 c = m.a().add(0, 1.0, 0).subtract(camera);
                    float r = 1.0F + k * m.arg();
                    EnergyGeometry.ring(pose, vc, c, new Vec3(0, 1, 0), r, 1.2F, 48, EnergyGeometry.argb(0xFF7A1A, 0.85F * (1 - k)));
                    EnergyGeometry.ring(pose, vc, c, new Vec3(0, 1, 0), r * 0.85F, 0.7F, 48, EnergyGeometry.argb(0xFFE15A, 0.8F * (1 - k)));
                    EnergyGeometry.veil(pose, vc, c, r * 0.6F, 20, 12, 0xFF9A3A, 0.2F * (1 - k), 0.35F * (1 - k));
                }
                case FantasticFxPayload.COSMIC -> {
                    Vec3 c = m.a().subtract(camera);
                    float fade = k < 0.2F ? k * 5 : 1 - (k - 0.2F) / 0.8F;
                    EnergyGeometry.veil(pose, vc, c, m.arg() * (0.4F + k), 24, 16, 0x9A6BFF, 0.12F * fade, 0.5F * fade);
                    EnergyGeometry.veil(pose, vc, c, m.arg() * (0.25F + k * 0.6F), 24, 16, 0x6FD6FF, 0.1F * fade, 0.4F * fade);
                }
                case FantasticFxPayload.QUAKE -> {
                    Vec3 c = m.a().add(0, 0.15, 0).subtract(camera);
                    float r = 0.5F + k * m.arg();
                    EnergyGeometry.ring(pose, vc, c, new Vec3(0, 1, 0), r, m.arg2() == 1 ? 0.8F : 0.4F, 40,
                            EnergyGeometry.argb(0x8A6A4A, 0.7F * (1 - k)));
                }
                default -> {
                }
            }
        }
        buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
    }

    /** His right shoulder, as the body turns. */
    private static Vec3 shoulder(AbstractClientPlayer player, float partialTick) {
        float yaw = Mth.lerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 base = player.getPosition(partialTick).add(0, player.getBbHeight() * 0.75, 0);
        double scale = player.getScale();
        return base.add(-Mth.cos(yaw) * 0.35 * scale, 0, -Mth.sin(yaw) * 0.35 * scale);
    }

    /** An eight-sided tube from {@code a} to {@code b}. */
    static void tube(Matrix4f pose, VertexConsumer vc, Vec3 a, Vec3 b, float radius, int rgb, float alpha) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1.0E-6) {
            return;
        }
        d = d.normalize();
        Vec3 n = d.cross(Math.abs(d.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 m = d.cross(n).normalize();
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float bl = (rgb & 0xFF) / 255F;
        int sides = 8;
        for (int i = 0; i < sides; i++) {
            double a0 = Math.PI * 2 * i / sides;
            double a1 = Math.PI * 2 * (i + 1) / sides;
            Vec3 o0 = n.scale(Math.cos(a0) * radius).add(m.scale(Math.sin(a0) * radius));
            Vec3 o1 = n.scale(Math.cos(a1) * radius).add(m.scale(Math.sin(a1) * radius));
            float shade = 0.75F + 0.25F * (float) Math.cos(a0);
            vertex(pose, vc, a.add(o0), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, a.add(o1), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, b.add(o1), r * shade, g * shade, bl * shade, alpha);
            vertex(pose, vc, b.add(o0), r * shade, g * shade, bl * shade, alpha);
        }
    }

    /** A cube of half-size {@code h} round {@code c} (his head at the end of his neck). */
    static void cube(Matrix4f pose, VertexConsumer vc, Vec3 c, float h, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255F;
        float g = ((rgb >> 8) & 0xFF) / 255F;
        float b = (rgb & 0xFF) / 255F;
        double x0 = c.x - h, x1 = c.x + h, y0 = c.y - h, y1 = c.y + h, z0 = c.z - h, z1 = c.z + h;
        double[][][] faces = {
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
                {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},
                {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},
                {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}};
        float[] shades = {0.6F, 1.0F, 0.8F, 0.8F, 0.7F, 0.7F};
        for (int f = 0; f < faces.length; f++) {
            for (double[] v : faces[f]) {
                vc.addVertex(pose, (float) v[0], (float) v[1], (float) v[2]).setColor(r * shades[f], g * shades[f], b * shades[f], alpha);
            }
        }
    }

    private static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, float r, float g, float b, float a) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }

    /** Clears everything on leaving a world. */
    public static void clear() {
        MOMENTS.clear();
        HEADS.clear();
        FIELDS.clear();
        GRABS.clear();
        HURLS.clear();
        eye = null;
    }

    static Iterator<Moment> moments() {
        return MOMENTS.iterator();
    }
}
