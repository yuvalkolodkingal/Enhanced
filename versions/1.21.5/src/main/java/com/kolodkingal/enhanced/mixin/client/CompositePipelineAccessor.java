package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.11

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 1.21.5: a render type's pipeline (AfterWater: whether it blends and writes depth). */
@Mixin(targets = "net.minecraft.client.renderer.RenderType$CompositeRenderType")
public interface CompositePipelineAccessor {
    @Accessor("renderPipeline")
    RenderPipeline enhanced$pipeline();
}
//#endif
