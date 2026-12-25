package com.kolodkingal.enhanced.client.world;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The sky of the universes Wanda and Billy make (3.38), the dimension effects {@code enhanced:made}: a dome of the colour
 * its maker chose ({@link MadeSky}: dark at night), the sun and the moon in theirs, and stars at night. The clouds and the
 * rain are the game's.
 */
public class MadeSkyEffects extends DimensionSpecialEffects {
    private static final ResourceLocation SUN = Enhanced.id("textures/environment/made_sun.png");
    private static final ResourceLocation MOON = Enhanced.id("textures/environment/made_moon.png");

    private VertexBuffer stars;

    public MadeSkyEffects() {
        super(192.0F, true, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor.multiply(brightness * 0.94F + 0.06F, brightness * 0.94F + 0.06F, brightness * 0.91F + 0.09F);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    // A NeoForge hook, not a vanilla method: no @Override (the port compiles this code against vanilla too).
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix,
                             boolean isFoggy, Runnable setupFog) {
        if (stars == null) {
            stars = buildStars();
        }
        Vec3 at = camera.getPosition();
        UniverseRules rules = MadeUniverses.rules(Multiverse.universeAt(level.dimension(), at.x, at.z), true);
        float time = level.getTimeOfDay(partialTick);
        float day = MadeSky.day(time);
        PoseStack pose = new PoseStack();
        pose.mulPose(modelViewMatrix);
        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        drawDome(pose.last().pose(), MadeSky.zenith(rules.sky(), day), MadeSky.horizon(rules.sky(), day));

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(time * 360.0F));
        if (day < 1.0F) {
            RenderSystem.setShader(GameRenderer::getPositionShader);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, (1.0F - day) * 0.8F);
            // (their faces look outwards)
            RenderSystem.disableCull();
            stars.bind();
            stars.drawWithShader(pose.last().pose(), projectionMatrix, GameRenderer.getPositionShader());
            VertexBuffer.unbind();
            RenderSystem.enableCull();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        // the sun and the moon as they were painted, over the sky (not added to it: a dark sun is a dark sun)
        RenderSystem.defaultBlendFunc();
        texturedQuad(pose.last().pose(), SUN, 100.0F, 48.0F, rules.sun());
        pose.mulPose(Axis.XP.rotationDegrees(180.0F));
        texturedQuad(pose.last().pose(), MOON, 100.0F, 40.0F, rules.moon());
        pose.popPose();

        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        setupFog.run();
        return true;
    }

    /** The dome: the sky's colour overhead, paler down to the horizon, and the same under it (an island hangs in it). */
    private static void drawDome(Matrix4f m, int top, int horizon) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float r = 100.0F;
        vertex(b, m, -r, r, -r, top);
        vertex(b, m, -r, r, r, top);
        vertex(b, m, r, r, r, top);
        vertex(b, m, r, r, -r, top);
        vertex(b, m, -r, -r, -r, horizon);
        vertex(b, m, r, -r, -r, horizon);
        vertex(b, m, r, -r, r, horizon);
        vertex(b, m, -r, -r, r, horizon);
        float[][] sides = {{-r, -r, r, -r}, {r, -r, r, r}, {r, r, -r, r}, {-r, r, -r, -r}};
        float band = r * 0.6F;
        for (float[] s : sides) {
            vertex(b, m, s[0], 0, s[1], horizon);
            vertex(b, m, s[2], 0, s[3], horizon);
            vertex(b, m, s[2], band, s[3], top);
            vertex(b, m, s[0], band, s[1], top);
            vertex(b, m, s[0], band, s[1], top);
            vertex(b, m, s[2], band, s[3], top);
            vertex(b, m, s[2], r, s[3], top);
            vertex(b, m, s[0], r, s[1], top);
            vertex(b, m, s[0], -r, s[1], horizon);
            vertex(b, m, s[2], -r, s[3], horizon);
            vertex(b, m, s[2], 0, s[3], horizon);
            vertex(b, m, s[0], 0, s[1], horizon);
        }
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
    }

    private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int rgb) {
        b.addVertex(m, x, y, z).setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255);
    }

    /** A square picture at {@code distance} straight up (+y) in the pose's frame, tinted {@code rgb}. */
    private static void texturedQuad(Matrix4f m, ResourceLocation texture, float distance, float size, int rgb) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F, 1.0F);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float s = size / 2.0F;
        b.addVertex(m, -s, distance, -s).setUv(0.0F, 0.0F);
        b.addVertex(m, s, distance, -s).setUv(1.0F, 0.0F);
        b.addVertex(m, s, distance, s).setUv(1.0F, 1.0F);
        b.addVertex(m, -s, distance, s).setUv(0.0F, 1.0F);
        RenderSystem.disableCull();
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** 1,200 stars on the whole sphere: little squares facing the centre. */
    private static VertexBuffer buildStars() {
        RandomSource random = RandomSource.create(0x4D414445L);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int i = 0; i < 1200; i++) {
            Vector3f dir = new Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
            if (dir.lengthSquared() < 1.0E-4F) {
                continue;
            }
            dir.normalize();
            float size = 0.12F + random.nextFloat() * 0.2F;
            Vector3f centre = new Vector3f(dir).mul(100.0F);
            Vector3f up = Math.abs(dir.y) < 0.9F ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            Vector3f u = new Vector3f(dir).cross(up).normalize().mul(size);
            Vector3f v = new Vector3f(dir).cross(u).normalize().mul(size);
            b.addVertex(centre.x - u.x - v.x, centre.y - u.y - v.y, centre.z - u.z - v.z);
            b.addVertex(centre.x + u.x - v.x, centre.y + u.y - v.y, centre.z + u.z - v.z);
            b.addVertex(centre.x + u.x + v.x, centre.y + u.y + v.y, centre.z + u.z + v.z);
            b.addVertex(centre.x - u.x + v.x, centre.y - u.y + v.y, centre.z - u.z + v.z);
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(b.buildOrThrow());
        VertexBuffer.unbind();
        return buffer;
    }
}
