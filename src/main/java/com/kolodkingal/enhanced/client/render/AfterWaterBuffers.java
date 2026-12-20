package com.kolodkingal.enhanced.client.render;
//#if <1.21.11

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Up to 1.21.4 (the level draws into buffers): the level's glows ({@link AfterWater}) are kept from the solid terrain
 * to the translucent terrain, even when the level's buffers are drawn in between (as they are just before the water),
 * and drawn after the water (mixins BufferSourceMixin, LevelRendererAfterWaterMixin).
 */
public final class AfterWaterBuffers {
    private static boolean keeping;
    /** The render types kept since the solid terrain (to draw them in the order they were first drawn). */
    private static final Set<RenderType> KEPT = new LinkedHashSet<>();

    private AfterWaterBuffers() {
    }

    /** Whether {@code buffers} are the level's own. */
    public static boolean isLevel(Object buffers) {
        return buffers == Minecraft.getInstance().renderBuffers().bufferSource();
    }

    /** Whether drawing {@code type} now waits for the water (and so it is remembered). */
    public static boolean keeps(RenderType type) {
        if (!keeping) {
            return false;
        }
        KEPT.add(type);
        return true;
    }

    /** The solid terrain is drawn: from now on the level's glows wait for the water. */
    public static void keep() {
        keeping = true;
    }

    /** The water is drawn (or the level is): draws the glows that waited. */
    public static void draw() {
        keeping = false;
        if (KEPT.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        List<RenderType> kept = new ArrayList<>(KEPT);
        KEPT.clear();
        for (RenderType type : kept) {
            buffers.endBatch(type);
        }
    }
}
//#endif
