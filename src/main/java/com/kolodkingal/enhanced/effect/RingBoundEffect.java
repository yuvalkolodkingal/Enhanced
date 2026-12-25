package com.kolodkingal.enhanced.effect;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/**
 * Bound by Shang-Chi's Ten Rings (3.36): in the coils of the whip, or in the golden vortex. It cannot walk, jump, strike or
 * use anything, a mob forgets whom it hunted, and a hero's held powers stop. Where it hangs is the Rings' own business
 * ({@code ShangChiAbilities} renews the effect while it holds the creature).
 */
public class RingBoundEffect extends MobEffect {
    public RingBoundEffect() {
        super(MobEffectCategory.HARMFUL, 0xFFB52E);
        AttributeModifier.Operation total = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        addAttributeModifier(Attributes.MOVEMENT_SPEED, Enhanced.id("ring_bound_movement"), -1.0, total);
        addAttributeModifier(Attributes.FLYING_SPEED, Enhanced.id("ring_bound_flying"), -1.0, total);
        addAttributeModifier(Attributes.JUMP_STRENGTH, Enhanced.id("ring_bound_jump"), -1.0, total);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, Enhanced.id("ring_bound_attack"), -1.0, total);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            mob.getNavigation().stop();
        } else if (entity instanceof ServerPlayer player) {
            PowerTicker.stopHoldAbilities(Powers.get(player));
        }
        return true;
    }
}
