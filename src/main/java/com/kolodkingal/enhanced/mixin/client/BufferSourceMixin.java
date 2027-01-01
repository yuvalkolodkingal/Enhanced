package com.kolodkingal.enhanced.mixin.client;
//#if <1.21.11

import com.kolodkingal.enhanced.client.render.AfterWater;
import com.kolodkingal.enhanced.client.render.AfterWaterBuffers;
import com.kolodkingal.enhanced.client.render.ShaderPacks;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.SequencedMap;

/**
 * Ability effects over water (3.27.2, {@link AfterWater}): in the level's buffers a glow that blends and writes no
 * depth gets a buffer of its own the first time it is drawn there (not the one common buffer, which is drawn as soon as
 * another render type is drawn into it), and while the level's terrain is drawn its buffer is kept until the
 * translucent terrain (the water) is drawn ({@link AfterWaterBuffers}, mixin LevelRendererAfterWaterMixin).
 */
@Mixin(MultiBufferSource.BufferSource.class)
public abstract class BufferSourceMixin {
    @Shadow
    @Final
    protected SequencedMap<RenderType, ByteBufferBuilder> fixedBuffers;

    @Shadow
    @Final
    protected Map<RenderType, BufferBuilder> startedBuilders;

    @Inject(method = "getBuffer", at = @At("HEAD"), cancellable = true)
    private void enhanced$ownBuffer(RenderType type, CallbackInfoReturnable<VertexConsumer> cir) {
        if (ShaderPacks.leavesOut(type)) {
            cir.setReturnValue(ShaderPacks.Nowhere.INSTANCE); // (a glow has no shadow)
            return;
        }
        if (!fixedBuffers.containsKey(type) && !startedBuilders.containsKey(type) && AfterWaterBuffers.isLevel(this)
                && AfterWater.applies(type)) {
            fixedBuffers.put(type, new ByteBufferBuilder(type.bufferSize()));
        }
    }

    @Inject(method = "endBatch(Lnet/minecraft/client/renderer/RenderType;)V", at = @At("HEAD"), cancellable = true)
    private void enhanced$keep(RenderType type, CallbackInfo ci) {
        if (AfterWaterBuffers.isLevel(this) && AfterWater.applies(type) && AfterWaterBuffers.keeps(type)) {
            ci.cancel();
        }
    }
}
//#endif
