package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.mixin.client.CompositePipelineAccessor;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderType;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 1.21.5's way of the 1.21.1 file (it says why): a render type is a render pipeline, which says whether it blends and
 * writes depth.
 */
public final class AfterWater {
    private static final Map<RenderType, Boolean> KNOWN = new IdentityHashMap<>();

    private AfterWater() {
    }

    /** Whether {@code type} is drawn after the translucent terrain: it blends and writes no depth. */
    public static boolean applies(RenderType type) {
        Boolean known = KNOWN.get(type);
        if (known == null) {
            known = !type.isOutline() && type instanceof CompositePipelineAccessor composite && test(composite.enhanced$pipeline());
            KNOWN.put(type, known);
        }
        return known;
    }

    private static boolean test(RenderPipeline pipeline) {
        return pipeline != null && pipeline.getBlendFunction().isPresent() && !pipeline.isWriteDepth();
    }
}
