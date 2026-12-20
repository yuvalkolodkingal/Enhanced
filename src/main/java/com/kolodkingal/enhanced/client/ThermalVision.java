package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.client.render.EnhancedRenderTypes;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
//#if <1.21.4
import net.minecraft.client.renderer.PostChain;
//#endif
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Thermal vision (Iceman's Sneak + G, the Human Torch's Sneak + G; 3.27.2, Yuval: "exactly like real thermal vision"): the
 * whole picture becomes a thermal camera's.
 * <ul>
 *   <li>A post effect ({@code thermal}) shows every pixel's heat in the ironbow palette: the world cold (black, deep blue,
 *   purple, by how bright it is), fire, lava and torches hot, a camera's grain and vignette.</li>
 *   <li>Warm creatures are drawn hot: each one in sight gets a body of heat (head, body, arms and legs, or a beast's body,
 *   head and legs), its middle hottest, drawn in the effect's key colour (magenta; the green says how hot) and the effect
 *   turns it orange to white-hot, glowing into the cold round it. The body of heat is drawn nearer the camera by its own
 *   size (and as much smaller, so it covers the creature exactly on the screen): the creature's own model does not hide it,
 *   a wall between does. Behind walls the creatures still show by the hot outline of their shape ({@code thermalColor}).</li>
 *   <li>The undead and the creatures of snow have no warmth: they stay as cold as the world.</li>
 * </ul>
 */
public final class ThermalVision {
    //#if >=1.21.4
    //$$ private static final ResourceLocation SHADER = Enhanced.id("thermal");
    //#else
    private static final ResourceLocation SHADER = Enhanced.id("post_chain/thermal.json");
    //#endif
    /** The key colour's green for a warm body's edge and its middle (the post effect reads it as the heat). */
    private static final float EDGE = 0.22F;
    private static final float CORE = 0.5F;
    private static final float FACE = 0.6F;
    private static boolean active;

    private ThermalVision() {
    }

    /** Whether the local player sees through thermal vision now. */
    public static boolean on(Minecraft mc) {
        return mc.player != null && mc.level != null && Powers.get(mc.player).is(Live.ICEMAN_THERMAL);
    }

    static void tick(Minecraft mc) {
        boolean wanted = on(mc);
        //#if >=1.21.4
        //$$ ResourceLocation current = mc.gameRenderer.currentPostEffect();
        //$$ if (wanted && !active && current == null) {
        //$$     mc.gameRenderer.setPostEffect(SHADER);
        //$$     active = true;
        //$$ } else if (!wanted && active) {
        //$$     if (current != null && current.equals(SHADER)) {
        //$$         mc.gameRenderer.clearPostEffect();
        //$$     }
        //$$     active = false;
        //$$ } else if (active && (current == null || !current.equals(SHADER))) {
        //$$     active = false;
        //$$ }
        //#else
        PostChain current = mc.gameRenderer.currentEffect();
        if (wanted && !active && current == null) {
            mc.gameRenderer.loadEffect(SHADER);
            active = true;
        } else if (!wanted && active) {
            if (current != null && current.getName().equals(SHADER.toString())) {
                mc.gameRenderer.shutdownEffect();
            }
            active = false;
        } else if (active && (current == null || !current.getName().equals(SHADER.toString()))) {
            active = false;
        }
        //#endif
    }

    /** Whether a creature is warm (the undead and the creatures of snow are not). */
    public static boolean warm(Entity entity) {
        return entity instanceof LivingEntity && !entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
                && entity.getType() != EntityType.SNOW_GOLEM && entity.getType() != EntityType.STRAY
                && entity.getType() != EntityType.IRON_GOLEM && !(entity instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    /** The key colour of a warm body's outline, seen through walls. */
    public static int outlineColor() {
        return 0xFF8CFF;
    }

    /** The bodies of heat of the warm creatures in sight (called with the world's effects). */
    public static void render(Minecraft mc, ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 camera,
                              float partialTick) {
        if (!on(mc)) {
            return;
        }
        double range = EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.THERMAL_RANGE.get() : 48;
        VertexConsumer vc = buffers.getBuffer(EnhancedRenderTypes.ENERGY_VEIL);
        boolean any = false;
        for (Entity e : level.entitiesForRendering()) {
            if (!warm(e) || !e.isAlive() || e.isInvisible() || (e == mc.player && mc.options.getCameraType().isFirstPerson())
                    || e.distanceToSqr(camera) > range * range) {
                continue;
            }
            if (!seen(level, e, camera, partialTick)) {
                continue;
            }
            body(pose, vc, (LivingEntity) e, camera, partialTick);
            any = true;
        }
        if (any) {
            buffers.endBatch(EnhancedRenderTypes.ENERGY_VEIL);
        }
    }

    /** A thermal camera sees no heat through a wall: the camera must see the creature's head or middle. */
    private static boolean seen(ClientLevel level, Entity e, Vec3 camera, float partialTick) {
        Vec3 foot = e.getPosition(partialTick);
        for (double f : new double[]{0.85, 0.5}) {
            Vec3 at = foot.add(0, e.getBbHeight() * f, 0);
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(camera, at,
                    net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, e));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }

    private static void body(Matrix4f pose, VertexConsumer vc, LivingEntity e, Vec3 camera, float partialTick) {
        Vec3 foot = e.getPosition(partialTick);
        float w = e.getBbWidth();
        float h = e.getBbHeight();
        float yaw = Mth.lerp(partialTick, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 r = new Vec3(-f.z, 0, f.x);
        double d = Math.max(0.5, foot.add(0, h * 0.5, 0).distanceTo(camera));
        double pull = Math.min(d * 0.8, Math.max(w, h * 0.4) * 0.8 + 0.3);
        // [centre: right, up, forward; radii: right, up, forward; how hot the middle is]
        double[][] parts;
        if (h > w * 1.3) {
            parts = new double[][]{
                    {0, h * 0.87, 0, w * 0.42, w * 0.42, w * 0.42, FACE},
                    {0, h * 0.6, 0, w * 0.56, h * 0.19, w * 0.32, CORE},
                    {w * 0.78, h * 0.58, 0, w * 0.18, h * 0.18, w * 0.18, CORE * 0.85},
                    {-w * 0.78, h * 0.58, 0, w * 0.18, h * 0.18, w * 0.18, CORE * 0.85},
                    {w * 0.24, h * 0.22, 0, w * 0.2, h * 0.23, w * 0.2, CORE * 0.8},
                    {-w * 0.24, h * 0.22, 0, w * 0.2, h * 0.23, w * 0.2, CORE * 0.8}};
        } else {
            parts = new double[][]{
                    {0, h * 0.56, 0, w * 0.42, h * 0.26, w * 0.7, CORE},
                    {0, h * 0.8, w * 0.62, w * 0.27, w * 0.27, w * 0.3, FACE},
                    {w * 0.28, h * 0.2, w * 0.4, w * 0.11, h * 0.21, w * 0.11, CORE * 0.7},
                    {-w * 0.28, h * 0.2, w * 0.4, w * 0.11, h * 0.21, w * 0.11, CORE * 0.7},
                    {w * 0.28, h * 0.2, -w * 0.4, w * 0.11, h * 0.21, w * 0.11, CORE * 0.7},
                    {-w * 0.28, h * 0.2, -w * 0.4, w * 0.11, h * 0.21, w * 0.11, CORE * 0.7}};
        }
        // the edges first, then the hot middles over them (a little nearer still)
        for (int layer = 0; layer < 2; layer++) {
            double s = (d - pull - layer * Math.min(0.8, d * 0.12)) / d;
            for (double[] p : parts) {
                Vec3 c = foot.add(r.scale(p[0])).add(0, p[1], 0).add(f.scale(p[2]));
                double k = layer == 0 ? 1.18 : 0.72;
                float heat = layer == 0 ? EDGE : (float) p[6];
                ellipsoid(pose, vc, c, r.scale(p[3] * k), new Vec3(0, p[4] * k, 0), f.scale(p[5] * k), camera, s, heat);
            }
        }
    }

    private static void ellipsoid(Matrix4f pose, VertexConsumer vc, Vec3 c, Vec3 ax, Vec3 ay, Vec3 az, Vec3 camera, double s, float heat) {
        int rings = 8;
        int segs = 12;
        for (int i = 0; i < rings; i++) {
            double la0 = Math.PI * i / rings - Math.PI / 2;
            double la1 = Math.PI * (i + 1) / rings - Math.PI / 2;
            for (int j = 0; j < segs; j++) {
                double lo0 = Math.PI * 2 * j / segs;
                double lo1 = Math.PI * 2 * (j + 1) / segs;
                vertex(pose, vc, point(c, ax, ay, az, la0, lo0), camera, s, heat);
                vertex(pose, vc, point(c, ax, ay, az, la1, lo0), camera, s, heat);
                vertex(pose, vc, point(c, ax, ay, az, la1, lo1), camera, s, heat);
                vertex(pose, vc, point(c, ax, ay, az, la0, lo1), camera, s, heat);
            }
        }
    }

    private static Vec3 point(Vec3 c, Vec3 ax, Vec3 ay, Vec3 az, double lat, double lon) {
        double cl = Math.cos(lat);
        return c.add(ax.scale(cl * Math.cos(lon))).add(ay.scale(Math.sin(lat))).add(az.scale(cl * Math.sin(lon)));
    }

    /** A point of a body of heat, drawn {@code s} of the way from the camera (the same place on the screen, nearer). */
    private static void vertex(Matrix4f pose, VertexConsumer vc, Vec3 p, Vec3 camera, double s, float heat) {
        Vec3 q = p.subtract(camera).scale(s);
        vc.addVertex(pose, (float) q.x, (float) q.y, (float) q.z).setColor(1.0F, heat, 1.0F, 1.0F);
    }
}
