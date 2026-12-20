package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.client.Minecraft;
//#if <1.21.4
import net.minecraft.client.renderer.PostChain;
//#endif
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Thermal vision (Iceman's Sneak + G, the Human Torch's Sneak + G; 3.27.2, Yuval: "exactly like real thermal vision"; 3.27.7:
 * "just show the shape of the people", no strange effects): the whole picture becomes a thermal camera's.
 * <ul>
 *   <li>A post effect ({@code thermal}) shows every pixel's heat in the ironbow palette: the world cold (black, deep blue,
 *   purple, by how bright it is), fire, lava and torches hot.</li>
 *   <li>Warm creatures show as their own shapes, hot ({@link #shape}): orange to yellow-white, hottest in the middle. A thermal
 *   camera sees no heat through a wall, and neither does this.</li>
 *   <li>The undead and the creatures of snow have no warmth: they stay as cold as the world.</li>
 * </ul>
 */
public final class ThermalVision {
    //#if >=1.21.4
    //$$ private static final ResourceLocation SHADER = Enhanced.id("thermal");
    //#else
    private static final ResourceLocation SHADER = Enhanced.id("post_chain/thermal.json");
    //#endif
    /** The key colour's green for a person's body and a beast's (the post effect reads it as the heat). */
    private static final float PERSON = 0.5F;
    private static final float BEAST = 0.36F;
    private static boolean active;

    private ThermalVision() {
    }

    /** Whether the local player sees through thermal vision now. */
    public static boolean on(Minecraft mc) {
        return mc.player != null && mc.level != null && Powers.get(mc.player).is(Live.ICEMAN_THERMAL);
    }

    static void tick(Minecraft mc) {
        boolean wanted = on(mc) && !Boolean.getBoolean("enhanced.thermal.nopost"); // (dev: the key colours, unprocessed)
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


    /** (3.27.7) A plain white skin: a warm creature's own model is drawn in the key colour over itself with it. */
    private static final ResourceLocation WHITE = Enhanced.id("textures/entity/thermal/white.png");

    /**
     * (3.27.7, Yuval: "just show the shape of the people") A warm creature seen through thermal vision: its own model, as it
     * moves, drawn again over itself, unlit, in the key colour (the post effect turns it orange to white-hot). Only what the
     * camera sees of it shows: a wall hides it as it hides the creature. Called by every creature's {@code WhatIfLayer}.
     */
    public static void shape(net.minecraft.client.model.Model model, com.mojang.blaze3d.vertex.PoseStack poseStack,
                             MultiBufferSource buffers, LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        // (3.27.7, Yuval) the invisible are seen too (by their heat), all but a spirit out of its body: that shows cold
        boolean spirit = entity instanceof net.minecraft.world.entity.player.Player p
                && com.kolodkingal.enhanced.strange.AstralProjection.isAstral(p);
        if (!on(mc) || !spirit && !warm(entity)) {
            return;
        }
        if (Boolean.getBoolean("enhanced.thermal.debug") && entity.tickCount % 100 == 0) {
            Enhanced.LOGGER.info("thermal shape: {}", entity);
        }
        double range = EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.THERMAL_RANGE.get() : 48;
        if (entity.distanceToSqr(mc.player) > range * range) {
            return;
        }
        // people (and the Human Torch most of all) are the hottest, beasts a little less
        float heat = entity instanceof net.minecraft.world.entity.player.Player || entity.getType().is(net.minecraft.tags.EntityTypeTags.RAIDERS)
                || entity.getType() == EntityType.VILLAGER || entity.getType() == EntityType.WANDERING_TRADER ? PERSON : BEAST;
        int g = Mth.clamp(Math.round(heat * 255), 0, 255);
        // (the post effect's cold key, pure cyan: an icy blue shape)
        int color = spirit ? 0xFF00FFFF : 0xFF000000 | 0xFF << 16 | g << 8 | 0xFF;
        // a hair bigger than the creature (about its middle), so the creature's own model, drawn at the same depth in any
        // order, never shows through its heat
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.75F, 0.0F);
        poseStack.scale(1.06F, 1.04F, 1.06F);
        poseStack.translate(0.0F, -0.75F, 0.0F);
        model.renderToBuffer(poseStack, buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucentEmissive(WHITE)),
                net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }
}
