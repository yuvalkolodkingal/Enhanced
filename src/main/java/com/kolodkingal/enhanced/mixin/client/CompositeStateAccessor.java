package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.5

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A render type's blending and write mask (AfterWater). */
@Mixin(RenderType.CompositeState.class)
public interface CompositeStateAccessor {
    @Accessor("transparencyState")
    RenderStateShard.TransparencyStateShard enhanced$transparency();

    @Accessor("writeMaskState")
    RenderStateShard.WriteMaskStateShard enhanced$writeMask();
}
//#endif
