package com.kolodkingal.enhanced.client.world;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;

/**
 * The look of a dimension with a sky, clouds or weather of the mod's own (3.47). NeoForge asks for them by other arguments on
 * 1.21.4, and the methods of 1.21.1, which carry no {@code @Override}, were then never asked: Asgard, the Nexus, Eternity and
 * the made universes had no sky there. Here 1.21.4's questions are passed on to them.
 */
public abstract class OwnSkyEffects extends DimensionSpecialEffects {
    protected OwnSkyEffects(float cloudLevel, boolean hasGround, SkyType skyType, boolean forceBrightLightmap, boolean constantAmbientLight) {
        super(cloudLevel, hasGround, skyType, forceBrightLightmap, constantAmbientLight);
    }

    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix,
                             boolean isFoggy, Runnable setupFog) {
        return false;
    }

    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ,
                                Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        return false;
    }

    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture, double camX, double camY,
                                     double camZ) {
        return false;
    }

    // 1.21.4's

    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix,
                             Runnable setupFog) {
        return renderSky(level, ticks, partialTick, modelViewMatrix, camera, projectionMatrix, false, setupFog);
    }

    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, double camX, double camY, double camZ,
                                Matrix4f modelViewMatrix, Matrix4f projectionMatrix) {
        return renderClouds(level, ticks, partialTick, new PoseStack(), camX, camY, camZ, modelViewMatrix, projectionMatrix);
    }

    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, double camX, double camY, double camZ) {
        return renderSnowAndRain(level, ticks, partialTick, Minecraft.getInstance().gameRenderer.lightTexture(), camX, camY, camZ);
    }
}
