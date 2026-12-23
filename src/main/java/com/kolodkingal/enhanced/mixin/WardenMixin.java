package com.kolodkingal.enhanced.mixin;

import com.kolodkingal.enhanced.mystique.Unnoticed;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Warden has its own rule for whom it may hunt: not Mystique while she passes as an animal (3.33). */
@Mixin(Warden.class)
public abstract class WardenMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void enhanced$animalsAreLeftAlone(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Unnoticed.by((Entity) (Object) this, entity)) {
            cir.setReturnValue(false);
        }
    }
}
