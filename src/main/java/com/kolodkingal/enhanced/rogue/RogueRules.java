package com.kolodkingal.enhanced.rogue;

import com.kolodkingal.enhanced.ability.Demiurge;
import com.kolodkingal.enhanced.ability.UltimateWanda;
import com.kolodkingal.enhanced.apocalypse.ApocalypseEntity;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.hela.HelaEntity;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.thanos.ThanosEntity;
import com.kolodkingal.enhanced.ultron.UltronEntity;
import com.kolodkingal.enhanced.ultron.UltronSentryEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Whose powers Rogue can take, and which of them (3.23, Eilon's list):
 * <ul>
 * <li>Thor: his powers, yes, but never Mjolnir (it asks to be worthy, not strong): his hammer stays out of her hands, and
 * his divine power asks twice the blows ({@link #blowsPerStep});</li>
 * <li>(3.27.2, Yuval) the Scarlet Witch, Billy and Thor the All-Father (the Odin Force): never, their power refuses her;
 * their Ultimate forms (Ultimate Wanda, Billy the Demiurge) are cosmic beings: she cannot, and trying hurts her;</li>
 * <li>Jean Grey: her telepathy and telekinesis only, never the Phoenix (no fire shield, no Phoenix blast, no fire body);</li>
 * <li>the Hulk: yes, but the gamma hurts her the first time;</li>
 * <li>Ultron, Vision and the original Human Torch (Jim Hammond): no, they are machines.</li>
 * </ul>
 */
public final class RogueRules {
    private RogueRules() {
    }

    /** What touching a creature can give her. */
    public enum Verdict {
        /** Nothing to take (no powers, or one she does not take: another Rogue, a custom hero). */
        NONE,
        /** Its powers are hers to take. */
        TAKE,
        /** A machine: nothing living to take. */
        MACHINE,
        /** A cosmic being: it refuses her, and hurts her. */
        COSMIC,
        /** (3.27.2) A power she may never take (the Scarlet Witch's, Billy's, the All-Father's): it refuses her. */
        REFUSED
    }

    /** The hero whose powers a creature carries, or {@link Power#NONE}. */
    public static Power powerOf(LivingEntity target) {
        if (target instanceof Player player) {
            Power p = Powers.get(player).power();
            return p == Power.CUSTOM || p == Power.ROGUE ? Power.NONE : p;
        }
        if (target instanceof ThanosEntity) {
            return Power.THANOS;
        }
        if (target instanceof ApocalypseEntity) {
            return Power.APOCALYPSE;
        }
        if (target instanceof HelaEntity) {
            return Power.HELA;
        }
        if (target instanceof UltronEntity || target instanceof UltronSentryEntity) {
            return Power.ULTRON;
        }
        return Power.NONE;
    }

    public static Verdict verdict(LivingEntity target) {
        Power p = powerOf(target);
        if (p == Power.NONE || !p.hasPowers()) {
            return Verdict.NONE;
        }
        if (isMachine(p)) {
            return Verdict.MACHINE;
        }
        if (target instanceof Player player) {
            PowerData data = Powers.get(player);
            if (UltimateWanda.is(data) || Demiurge.is(data)) {
                return Verdict.COSMIC;
            }
            if (com.kolodkingal.enhanced.ability.ThorAllFather.is(data)) {
                return Verdict.REFUSED;
            }
        }
        if (p == Power.SCARLET_WITCH || p == Power.BILLY) {
            return Verdict.REFUSED;
        }
        return Verdict.TAKE;
    }

    /** Ultron, Vision and Jim Hammond (the android first Human Torch). */
    public static boolean isMachine(Power p) {
        return p == Power.ULTRON || p == Power.VISION || p == Power.JIM_HAMMOND;
    }

    /** How many blows in a row make one step of her hold on the power: two for Thor (his divine power), one for anyone else. */
    public static int blowsPerStep(Power p) {
        return p == Power.THOR ? 2 : 1;
    }

    /** Whether an absorbed hero's ability is hers (Thor's hammer and the Phoenix's fire never are). */
    public static boolean takes(HeroAbility a) {
        return switch (a) {
            case THOR_HAMMER, THOR_SHATTER, PHOENIX_BURST, PHOENIX_BODY, PHOENIX_PSIONIC_FIELD, PHOENIX_LAVA_SIGHT -> false;
            default -> true;
        };
    }

    /**
     * Whether a key of the absorbed hero answers her: Thor's R (Mjolnir), the Phoenix's N (the Phoenix blast and its matter
     * power), her Sneak + G (the fire shield) and Sneak + B (the burning psionic field) do not.
     */
    public static boolean keyAllowed(Power hero, int ability, boolean alt) {
        return switch (hero) {
            case THOR -> ability != 1;
            case PHOENIX -> !(ability == 5 || ability == 2 && alt || ability == 4 && alt);
            default -> true;
        };
    }

    /** The message for a key she cannot use, or null. */
    public static String refusal(Power hero) {
        return hero == Power.THOR ? "message.enhanced.rogue.not_worthy" : "message.enhanced.rogue.no_phoenix";
    }

    /** How much weaker the chaos magic she took is (the Scarlet Witch's and Billy's): it took them years to master. */
    public static float chaosFactor(Power borrowed) {
        return borrowed == Power.SCARLET_WITCH || borrowed == Power.BILLY ? 0.5F : 1.0F;
    }
}
