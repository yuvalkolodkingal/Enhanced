package com.kolodkingal.enhanced.mixin;

import com.kolodkingal.enhanced.power.ShapeSize;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A player in a creature's shape has its size ({@link ShapeSize}). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyExpressionValue(method = "getDimensions", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getDefaultDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;"))
    private EntityDimensions enhanced$shapeSize(EntityDimensions own) {
        return (Object) this instanceof Player player ? ShapeSize.of(player, own) : own;
    }
}
