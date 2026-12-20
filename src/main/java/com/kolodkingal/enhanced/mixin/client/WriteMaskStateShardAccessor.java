package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.5

import net.minecraft.client.renderer.RenderStateShard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a write mask writes depth (AfterWater). */
@Mixin(RenderStateShard.WriteMaskStateShard.class)
public interface WriteMaskStateShardAccessor {
    @Accessor("writeDepth")
    boolean enhanced$writeDepth();
}
//#endif
