package com.kolodkingal.enhanced.registry;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.effect.ConfusedEffect;
import com.kolodkingal.enhanced.effect.DrainedEffect;
import com.kolodkingal.enhanced.effect.EmpoweredEffect;
import com.kolodkingal.enhanced.effect.EntombedEffect;
import com.kolodkingal.enhanced.effect.PossessedEffect;
import com.kolodkingal.enhanced.effect.RadioactiveBiteEffect;
import com.kolodkingal.enhanced.effect.SpellboundEffect;
import com.kolodkingal.enhanced.effect.StoneEffect;
import com.kolodkingal.enhanced.effect.WebbedEffect;
import com.kolodkingal.enhanced.platform.reg.RegEntry;
import com.kolodkingal.enhanced.platform.reg.Registrar;
import com.kolodkingal.enhanced.platform.reg.Registrars;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;

public final class ModEffects {
    public static final Registrar<MobEffect> EFFECTS = Registrars.create(Registries.MOB_EFFECT, Enhanced.MODID);

    /** Billy's Freeze: held in place, unable to move, jump or hurt anyone. */
    public static final RegEntry<MobEffect, SpellboundEffect> SPELLBOUND = EFFECTS.register("spellbound", SpellboundEffect::new);

    /** What Loki's Scepter does to a creature it hits: it forgets its target, can't pick another and stumbles about. */
    public static final RegEntry<MobEffect, ConfusedEffect> CONFUSED = EFFECTS.register("confused", ConfusedEffect::new);

    // The effects of 3.0, in one region per hero (the // ===== lines).

    // ===== phoenix =====
    /** A creature whose mind the Phoenix has taken over. */
    public static final RegEntry<MobEffect, PossessedEffect> POSSESSED = EFFECTS.register("possessed", PossessedEffect::new);

    // ===== spider =====
    public static final RegEntry<MobEffect, WebbedEffect> WEBBED = EFFECTS.register("webbed", WebbedEffect::new);
    public static final RegEntry<MobEffect, RadioactiveBiteEffect> RADIOACTIVE_BITE = EFFECTS.register("radioactive_bite",
            RadioactiveBiteEffect::new);

    // ===== thanos =====
    public static final RegEntry<MobEffect, StoneEffect> PETRIFIED = EFFECTS.register("petrified",
            () -> new StoneEffect(StoneEffect.Kind.PETRIFIED));
    public static final RegEntry<MobEffect, StoneEffect> SOULWORLD = EFFECTS.register("soulworld",
            () -> new StoneEffect(StoneEffect.Kind.SOULWORLD));
    public static final RegEntry<MobEffect, StoneEffect> TIME_LOCKED = EFFECTS.register("time_locked",
            () -> new StoneEffect(StoneEffect.Kind.TIME_LOCKED));

    // ===== iceman (3.21) =====
    /** Frozen in Iceman's ice: it cannot move, strike or use anything until the ice lets go. */
    public static final RegEntry<MobEffect, StoneEffect> FROZEN = EFFECTS.register("frozen",
            () -> new StoneEffect(StoneEffect.Kind.FROZEN));

    // ===== shang-chi (3.36) =====
    /** Bound by the Ten Rings: it cannot move, strike or use anything until they let go. */
    public static final RegEntry<MobEffect, com.kolodkingal.enhanced.effect.RingBoundEffect> RING_BOUND = EFFECTS.register("ring_bound",
            com.kolodkingal.enhanced.effect.RingBoundEffect::new);

    // ===== the sentry (3.40) =====
    /** Blinded by the Sun Beam: it sees nothing for three seconds. */
    public static final RegEntry<MobEffect, com.kolodkingal.enhanced.effect.SunBlindEffect> SUN_BLIND = EFFECTS.register("sun_blind",
            com.kolodkingal.enhanced.effect.SunBlindEffect::new);

    // ===== ultron =====

    // ===== apocalypse =====
    public static final RegEntry<MobEffect, EntombedEffect> ENTOMBED = EFFECTS.register("entombed", EntombedEffect::new);
    public static final RegEntry<MobEffect, EmpoweredEffect> EMPOWERED = EFFECTS.register("empowered", EmpoweredEffect::new);

    // ===== agatha (3.3) =====
    /** A hero whose power Agatha has drained: no ability, no flight, for a while. */
    public static final RegEntry<MobEffect, DrainedEffect> DRAINED = EFFECTS.register("drained", DrainedEffect::new);

    // ===== hulk (3.6) =====
    /** What the Hulk's Roar does to a hostile creature: it runs from him (lane L7). */
    public static final RegEntry<MobEffect,
            com.kolodkingal.enhanced.effect.FrightenedEffect> FRIGHTENED = EFFECTS.register(
            "frightened", com.kolodkingal.enhanced.effect.FrightenedEffect::new);

    private ModEffects() {
    }
}
