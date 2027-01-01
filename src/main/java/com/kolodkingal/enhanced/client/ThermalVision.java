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
 * (3.35.1) That is {@link Style#CAMERA}. A player may choose {@link Style#THROUGH_WALLS} instead, drawn by {@code EntityGlow}
 * ({@code IcemanFx.thermalReveals}).
 */
public final class ThermalVision {
    //#if >=1.21.4
    //$$ private static final ResourceLocation SHADER = Enhanced.id("thermal");
    //#else
    private static final ResourceLocation SHADER = Enhanced.id("post_chain/thermal.json");
    //#endif
    private static boolean active;

    /** (3.35.1, Yuval) How thermal vision shows things: each player's own choice, in the client settings. */
    public enum Style {
        /** The whole picture is a thermal camera's; walls hide what is behind them. */
        CAMERA,
        /** As it was at first (3.21): the picture stays, and every living thing glows through the walls. */
        THROUGH_WALLS
    }

    private ThermalVision() {
    }

    /** Whether the local player sees through the thermal camera now. */
    public static boolean on(Minecraft mc) {
        return using(mc) && EnhancedClientConfig.thermalStyle() == Style.CAMERA;
    }

    /** Whether the local player sees the living glow through the walls now. */
    public static boolean throughWalls(Minecraft mc) {
        return using(mc) && EnhancedClientConfig.thermalStyle() == Style.THROUGH_WALLS;
    }

    private static boolean using(Minecraft mc) {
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
        return entity instanceof LivingEntity && temperature((LivingEntity) entity) >= 0.5F;
    }

    /**
     * (3.28.9, Yuval: real temperatures, each thing its own) How hot a creature shows, 0 (as cold as ice) to 1 (white-hot):
     * the undead and the creatures of snow cold, fish and frogs cool, creepers, spiders and insects tepid, beasts and birds
     * warm, people warmer, the creatures of fire hot, and the Human Torch in flames the hottest of all. Iceman is ice.
     */
    public static float temperature(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            com.kolodkingal.enhanced.power.PowerData data = Powers.get(player);
            if (data.is(Live.JIM_FLAMING)) {
                return 1.0F;
            }
            if (data.power() == com.kolodkingal.enhanced.power.Power.ICEMAN) {
                return 0.0F;
            }
            return 0.74F;
        }
        if (type == EntityType.SNOW_GOLEM || type == EntityType.STRAY) {
            return 0.03F;
        }
        if (type.is(net.minecraft.tags.EntityTypeTags.UNDEAD)) {
            return 0.1F;
        }
        if (type == EntityType.BLAZE || type == EntityType.MAGMA_CUBE || type == EntityType.STRIDER) {
            return 0.95F;
        }
        if (type == EntityType.GHAST) {
            return 0.8F;
        }
        if (type == EntityType.IRON_GOLEM || type == EntityType.SHULKER) {
            return 0.18F;
        }
        if (type == EntityType.COD || type == EntityType.SALMON || type == EntityType.TROPICAL_FISH || type == EntityType.PUFFERFISH
                || type == EntityType.SQUID || type == EntityType.GLOW_SQUID || type == EntityType.AXOLOTL || type == EntityType.FROG
                || type == EntityType.TADPOLE || type == EntityType.TURTLE || type == EntityType.SLIME || type == EntityType.GUARDIAN
                || type == EntityType.ELDER_GUARDIAN) {
            return 0.3F;
        }
        if (type == EntityType.ENDERMAN || type == EntityType.ENDERMITE || type == EntityType.CREEPER || type == EntityType.SPIDER
                || type == EntityType.CAVE_SPIDER || type == EntityType.SILVERFISH || type == EntityType.BEE || type == EntityType.ALLAY
                || type == EntityType.VEX || type == EntityType.PHANTOM || type == EntityType.BREEZE) {
            return 0.45F;
        }
        if (type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER || type == EntityType.WITCH
                || type.is(net.minecraft.tags.EntityTypeTags.RAIDERS)) {
            return 0.72F;
        }
        if (type == EntityType.POLAR_BEAR) {
            return 0.5F;
        }
        // beasts and birds
        return 0.64F;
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
        if (!on(mc) || entity instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return;
        }
        double range = EnhancedConfig.SPEC.isLoaded() ? IcemanConfig.THERMAL_RANGE.get() : 48;
        if (entity.distanceToSqr(mc.player) > range * range) {
            return;
        }
        boolean packs = com.kolodkingal.enhanced.client.render.ShaderPacks.inUse();
        if (packs && com.kolodkingal.enhanced.client.render.ShaderPacks.shadowPass()) {
            return; // (drawn for its shadow now: the shape is kept once, when the creature itself is drawn)
        }
        float heat = temperature(entity);
        // (the key: full red and blue, the green 0.8 of the red at the hottest; the post effect reads green over red)
        int g = Mth.clamp(Math.round(heat * 0.8F * 255), 0, 255);
        // (the post effect's cold key, pure cyan: an icy blue shape)
        int color = spirit ? 0xFF00FFFF : 0xFF000000 | 0xFF << 16 | g << 8 | 0xFF;
        // a hair bigger than the creature (about its middle), so the creature's own model, drawn at the same depth in any
        // order, never shows through its heat
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.75F, 0.0F);
        // (3.28.12) a body on fire shows a little bigger, its heat round it as well
        float grow = heat >= 0.99F ? 1.14F : 1.06F;
        poseStack.scale(grow, 1.04F + (grow - 1.06F) * 0.5F, grow);
        poseStack.translate(0.0F, -0.75F, 0.0F);
        model.renderToBuffer(poseStack, packs ? ThermalBodies.buffer()
                        : buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucentEmissive(WHITE)),
                net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, color);
        poseStack.popPose();
    }
}
