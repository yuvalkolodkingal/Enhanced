package com.kolodkingal.enhanced.client.render;
//#norenames

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * 1.21.11's way of the 1.21.1 file (it says why): a render type is a render pipeline, which says whether it blends and
 * writes depth. The level's entities are submitted, so what they draw in such a render type is kept by compat.SubmitBuffers
 * and drawn after the translucent terrain.
 */
public final class AfterWater {
    private AfterWater() {
    }

    /** Whether {@code type} is drawn after the translucent terrain: it blends and writes no depth. */
    public static boolean applies(RenderType type) {
        if (type.isOutline()) {
            return false;
        }
        RenderPipeline pipeline = type.pipeline();
        return pipeline.getBlendFunction().isPresent() && !pipeline.isWriteDepth();
    }
}
