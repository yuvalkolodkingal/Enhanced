package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.11

import com.kolodkingal.enhanced.client.render.AfterWaterBuffers;
import com.kolodkingal.enhanced.client.render.ShaderPacks;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ability effects over water (3.27.2, {@link AfterWaterBuffers}): once the solid terrain is drawn the level's glows are
 * kept, and once the translucent terrain (the water) is drawn they are drawn, over it; at the end of the level anything
 * still kept is drawn.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererAfterWaterMixin {
    @Inject(method = "renderSectionLayer", at = @At("TAIL"))
    private void enhanced$afterLayer(RenderType layer, double x, double y, double z, Matrix4f modelView, Matrix4f projection,
                                     CallbackInfo ci) {
        if (ShaderPacks.shadowPass()) {
            return; // (a shader pack draws the terrain once more, for its shadows, before the level itself)
        }
        if (layer == RenderType.solid()) {
            AfterWaterBuffers.keep();
        } else if (layer == RenderType.translucent()) {
            AfterWaterBuffers.draw();
        }
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void enhanced$afterLevel(CallbackInfo ci) {
        AfterWaterBuffers.draw();
    }
}
//#endif
