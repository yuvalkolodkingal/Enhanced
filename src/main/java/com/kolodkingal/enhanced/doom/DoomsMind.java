package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.ability.MagnetoAbilities;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Doctor Doom's mind (3.29): no telepath reads it or takes it over (as Professor X cannot read Magneto in his helmet),
 * but Professor X's Freeze Minds still holds him, as it does any other body. A player who is Doctor Doom has such a mind;
 * so does any creature that implements this marker (the court's Doom boss). {@code ability.Telepathy},
 * {@code PhoenixAbilities} and {@code MindReading} ask {@link #is}; Freeze Minds asks {@link #freezable}.
 */
public interface DoomsMind {
    /** Whether {@code e} has Doom's mind (shut to reading and control). */
    static boolean is(Entity e) {
        if (e instanceof DoomsMind) {
            return true;
        }
        return e instanceof Player player && (Powers.get(player).power() == Power.DOCTOR_DOOM
                || Powers.get(player).has(com.kolodkingal.enhanced.custom.HeroAbility.DOOM_ARMOR));
    }

    /**
     * Whether a telepath's freeze still holds {@code e} although its mind is shut: Doom's mind, and nothing else shuts it
     * (no helmet of Magneto's, no telepathy-immune creature).
     */
    static boolean freezable(Entity e) {
        return is(e) && e instanceof LivingEntity living && !MagnetoAbilities.wearsHelmet(living)
                && !living.getType().is(ModTags.TELEPATHY_IMMUNE);
    }
}
