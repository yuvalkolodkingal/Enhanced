package com.kolodkingal.enhanced.mixin.client;

import com.kolodkingal.enhanced.client.render.ShaderPacks;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (3.47) Which dimension a shader pack takes one of the mod's space worlds for ({@link ShaderPacks#likeDimension}). Iris need
 * not be there, and an Iris without this method keeps its own way.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public abstract class IrisDimensionMixin {
    @Dynamic
    @Inject(method = "getCurrentDimension", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void enhanced$spaceIsLikeTheEnd(CallbackInfoReturnable<Object> cir) {
        Object like = ShaderPacks.likeDimension(cir.getReturnValue());
        if (like != null) {
            cir.setReturnValue(like);
        }
    }
}
