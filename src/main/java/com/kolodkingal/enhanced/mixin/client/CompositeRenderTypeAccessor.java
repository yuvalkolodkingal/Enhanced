package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.5

import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A render type's states (AfterWater: whether it blends and writes depth). */
@Mixin(targets = "net.minecraft.client.renderer.RenderType$CompositeRenderType")
public interface CompositeRenderTypeAccessor {
    @Accessor("state")
    RenderType.CompositeState enhanced$state();
}
//#endif
