package com.kolodkingal.enhanced.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

/**
 * Blinded by the Sentry's Sun Beam (3.40): a creature sees nobody (it loses its target and finds no other, {@code
 * CommonEvents.onChangeTarget}), and a player sees nothing but light ({@code client.SunBlindOverlay}).
 */
public class SunBlindEffect extends MobEffect {
    public SunBlindEffect() {
        super(MobEffectCategory.HARMFUL, 0xFFE9A0);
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
        }
        return true;
    }
}
