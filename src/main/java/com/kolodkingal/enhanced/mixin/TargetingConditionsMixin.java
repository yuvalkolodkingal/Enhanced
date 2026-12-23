package com.kolodkingal.enhanced.mixin;

import com.kolodkingal.enhanced.mystique.Unnoticed;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nobody looking for someone to fight picks Mystique while she passes as an animal (3.33). */
@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {
    @Shadow
    @Final
    private boolean isCombat;

    @Inject(method = "test", at = @At("HEAD"), cancellable = true)
    private void enhanced$animalsAreLeftAlone(@Nullable LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (isCombat && Unnoticed.by(attacker, target)) {
            cir.setReturnValue(false);
        }
    }
}
