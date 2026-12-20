package com.kolodkingal.enhanced.client.doom;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.render.CloakLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Doctor Doom's long green cape (3.29), as in Avengers: Doomsday: heavy dark-green wool hung from his shoulders, wrapped
 * forward round them, falling to his ankles; it sways with his steps, streams out behind him in flight, and its hem
 * glides over the ground when he stands. A cloth of its own (a grid of quads: the outside and the near-black lining), not
 * the vanilla cape; its texture {@code doctor_doom_cape.png} (tools/doom/gen_doom_cape.py) has the outside at x 0-31,
 * y 0-47 and the lining at x 32-63.
 *
 * <p><b>For any body</b> (the court lane's Doom boss too): in a render layer of a humanoid model, with the pose stack at
 * the model's root,
 * <pre>{@code
 * DoomCape.draw(poseStack, buffers, light, overlay, model.body, DoomCape.sway(entity, partialTick, ageInTicks, flying));
 * }</pre>
 * {@code flying}: whether the body is in the air on purpose (the cape lifts and streams); {@link DoomLayer} does this
 * for Doom players.
 */
public final class DoomCape {
    public static final ResourceLocation TEXTURE = Enhanced.id("textures/entity/suit/doctor_doom_cape.png");
    private static final int NX = 12;
    private static final int NY = 16;
    /** Its length (body pixels from the shoulders; the feet are at 24), its half-widths, and where it hangs behind. */
    private static final float LENGTH = 23.5F;
    private static final float TOP_HALF = 5.6F;
    private static final float HEM_HALF = 9.0F;
    private static final float BACK = 2.25F;
    /** Standing, the hem goes no lower than this (just over the ground). */
    private static final float FLOOR = 23.6F;
    /** Each body's smoothed motion (entity id to {forward, side, up}), for bodies that are not players. */
    private static final Map<Integer, float[]> MOTION = new HashMap<>();

    private DoomCape() {
    }

    /** How the cape hangs this frame on {@code body}: from its motion, its steps and whether it flies. */
    public static CloakLayer.Sway sway(LivingEntity body, float partial, float age, boolean flying) {
        double dx;
        double dy;
        double dz;
        if (body instanceof Player p) {
            dx = Mth.lerp(partial, p.xCloakO, p.xCloak) - Mth.lerp(partial, p.xo, p.getX());
            dy = Mth.lerp(partial, p.yCloakO, p.yCloak) - Mth.lerp(partial, p.yo, p.getY());
            dz = Mth.lerp(partial, p.zCloakO, p.zCloak) - Mth.lerp(partial, p.zo, p.getZ());
        } else {
            float[] m = MOTION.computeIfAbsent(body.getId(), k -> new float[3]);
            float k = 0.15F;
            m[0] = Mth.lerp(k, m[0], (float) (body.xo - body.getX()) * 4.0F);
            m[1] = Mth.lerp(k, m[1], (float) (body.yo - body.getY()) * 4.0F);
            m[2] = Mth.lerp(k, m[2], (float) (body.zo - body.getZ()) * 4.0F);
            dx = m[0];
            dy = m[1];
            dz = m[2];
            if (MOTION.size() > 256) {
                MOTION.clear();
            }
        }
        float yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw);
        double cos = -Mth.cos(yaw);
        float up = Mth.clamp((float) dy * 10.0F, -6.0F, 32.0F);
        float forward = Mth.clamp((float) (dx * sin + dz * cos) * 100.0F, 0.0F, 150.0F);
        float side = Mth.clamp((float) (dx * cos - dz * sin) * 100.0F, -20.0F, 20.0F);
        float walk = body.walkAnimation.speed(partial);
        up += Mth.sin(body.walkAnimation.position(partial) * 0.6662F * 2.0F) * 6.0F * Mth.clamp(walk, 0.0F, 1.0F);
        if (body.isCrouching()) {
            up += 25.0F;
        }
        float billow = Mth.clamp(4.0F + forward / 2.2F + up, 2.0F, 100.0F);
        if (flying) {
            billow = Mth.clamp(billow, 18.0F, 70.0F);
        }
        float fall = (float) -body.getDeltaMovement().y;
        float catchUp = !flying && !body.onGround() && fall > 0.35F ? Mth.clamp((fall - 0.35F) * 140.0F, 0.0F, 80.0F) : 0;
        return new CloakLayer.Sway(billow, side, catchUp, age, EnhancedClientConfig.reducedMotion());
    }

    /** Draws the cape on {@code body} (the pose stack at the model's root). */
    public static void draw(PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, ModelPart body, CloakLayer.Sway sway) {
        poseStack.pushPose();
        body.translateAndRotate(poseStack);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Vec3[][] grid = cloth(sway);
        for (int j = 0; j < NY; j++) {
            for (int i = 0; i < NX; i++) {
                Vec3 a = grid[j][i];
                Vec3 b = grid[j][i + 1];
                Vec3 c = grid[j + 1][i + 1];
                Vec3 d = grid[j + 1][i];
                Vector3f n = normal(a, b, d);
                float u0 = (float) i / NX * 32.0F / 64.0F;
                float u1 = (float) (i + 1) / NX * 32.0F / 64.0F;
                float v0 = (float) j / NY * 48.0F / 64.0F;
                float v1 = (float) (j + 1) / NY * 48.0F / 64.0F;
                quad(vc, pose, a, b, c, d, u0, u1, v0, v1, n, light, overlay);
                Vec3 in = new Vec3(n.x(), n.y(), n.z()).scale(-0.14);
                quad(vc, pose, a.add(in), d.add(in), c.add(in), b.add(in), 0.5F + u0, 0.5F + u1, v0, v1, new Vector3f(n).negate(), light, overlay);
            }
        }
        poseStack.popPose();
    }

    /**
     * The cloth's grid points (body pixels: x across, y down, z behind): the top row along the shoulders, wrapped far
     * forward round them (the cape is a mantle over his pauldrons); each row below swung out by the sway, more toward the
     * hem, the folds of heavy wool waving slowly across it, and a hem that never goes through the ground while he stands.
     */
    static Vec3[][] cloth(CloakLayer.Sway sway) {
        Vec3[][] grid = new Vec3[NY + 1][NX + 1];
        float wave = sway.calm() ? 0.0F : 1.0F;
        float stream = Mth.clamp((sway.billow() - 14.0F) / 50.0F, 0.0F, 1.0F);
        for (int i = 0; i <= NX; i++) {
            float fx = (float) i / NX * 2.0F - 1.0F;
            float y = -0.4F;
            float z = BACK;
            for (int j = 0; j <= NY; j++) {
                float v = (float) j / NY;
                float half = Mth.lerp(v, TOP_HALF, HEM_HALF + sway.billow() * 0.025F);
                // folds: a soft ripple across the cloth, deeper toward the hem
                float fold = Mth.sin(fx * 9.0F + v * 1.5F) * 0.45F * v;
                float x = fx * half;
                // over the shoulders the top rows wrap far forward, round the pauldrons
                float wrap = Math.max(0.0F, 1.0F - v * 3.2F) * 4.6F * fx * fx;
                grid[j][i] = new Vec3(x + sway.side() * 0.05F * v, y, z - wrap + fold);
                if (j == NY) {
                    break;
                }
                float angle = sway.billow() * (0.25F + 0.75F * v) + sway.catchUp() * v * v
                        + wave * (3.0F + 3.0F * stream) * Mth.sin(sway.time() * 0.09F - v * 4.5F + fx * 1.8F)
                        + wave * 1.6F * Mth.sin(sway.time() * 0.055F + fx * 2.9F) * v
                        + wave * stream * 5.0F * Mth.sin(sway.time() * 0.31F - v * 7.0F + fx * 2.2F) * v;
                angle = Mth.clamp(angle, 0.0F, 165.0F) * Mth.DEG_TO_RAD;
                float step = LENGTH / NY;
                float dy = step * Mth.cos(angle);
                if (sway.billow() < 18.0F && y + dy > FLOOR) {
                    dy = Math.max(0.0F, FLOOR - y);
                }
                float dz = Mth.sqrt(Math.max(0.0F, step * step - dy * dy));
                y += dy;
                z += dz;
            }
        }
        return grid;
    }

    private static Vector3f normal(Vec3 a, Vec3 b, Vec3 d) {
        Vec3 n = b.subtract(a).cross(d.subtract(a));
        return n.lengthSqr() < 1.0E-8 ? new Vector3f(0, 0, 1) : n.normalize().toVector3f();
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, float v0, float v1,
                             Vector3f n, int light, int overlay) {
        vertex(vc, pose, a, u0, v0, n, light, overlay);
        vertex(vc, pose, b, u1, v0, n, light, overlay);
        vertex(vc, pose, c, u1, v1, n, light, overlay);
        vertex(vc, pose, d, u0, v1, n, light, overlay);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, Vector3f n, int light, int overlay) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(overlay)
                .setLight(light).setNormal(pose, n.x(), n.y(), n.z());
    }
}
