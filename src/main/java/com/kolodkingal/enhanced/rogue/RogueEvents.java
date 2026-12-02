package com.kolodkingal.enhanced.rogue;

import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * Rogue's own game-bus event (3.23): a blow of her hand (her fist or what she holds in it) takes a heart more of the life of
 * what it strikes, and all {@link RogueAbilities#struck} takes; and the chaos magic she took from the Scarlet Witch or Billy
 * hits half as hard ({@link RogueRules#chaosFactor}).
 */
@Subscriber
public final class RogueEvents {

    /** After the defences have had their say (late), before the blow lands. */
    @Subscribe(priority = Priority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer rogue) || rogue == event.getEntity() || rogue.level().isClientSide()) {
            return;
        }
        PowerData data = Powers.get(rogue);
        boolean blow = source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() == rogue;
        if (data.power() == Power.ROGUE && !blow) {
            float factor = RogueRules.chaosFactor(data.borrowed());
            if (factor != 1.0F) {
                event.setAmount(event.getAmount() * factor);
            }
        }
        if (!blow || RogueAbilities.striking) {
            return;
        }
        if (data.power() != Power.ROGUE && !data.has(com.kolodkingal.enhanced.custom.HeroAbility.ROGUE_ABSORPTION)) {
            return;
        }
        event.setAmount(event.getAmount() + RogueAbilities.DRAIN);
        RogueAbilities.struck(rogue, event.getEntity());
    }

    private RogueEvents() {
    }
}
