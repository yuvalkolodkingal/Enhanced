package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The client plug-ins of the Fantastic Four (3.26.1): their stances. The Human Torch holds his arm out along his look while
 * his blast pours from his hand, opens his hand to a growing fireball and throws it as Jim Hammond does; the Invisible
 * Woman holds her hand out to what she grabs; Mister Fantastic and the Thing need nothing more than what is drawn for
 * them ({@link FantasticFx}).
 */
public final class FantasticClients {
    private FantasticClients() {
    }

    static final class Torch implements HeroClient {
        @Override
        public Power power() {
            return Power.HUMAN_TORCH;
        }

        @Override
        @Nullable
        public GestureId liveGesture(Live live) {
            return live == Live.JIM_THROW ? GestureId.JIM_THROW : null;
        }

        @Override
        public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
            on[Stance.VISION_BEAM.ordinal()] = data.is(Live.BEAM_FIRING);
            on[Stance.BEAM_HAND.ordinal()] = data.is(Live.JIM_FIREBALL_CHARGING);
        }
    }

    static final class Sue implements HeroClient {
        @Override
        public Power power() {
            return Power.INVISIBLE_WOMAN;
        }

        @Override
        public void stanceTargets(HeroAnimState s, AbstractClientPlayer p, PowerData data, boolean[] on, long now) {
            on[Stance.VISION_BEAM.ordinal()] = data.is(Live.SUE_GRABBING);
        }
    }

    static final class Reed implements HeroClient {
        @Override
        public Power power() {
            return Power.MISTER_FANTASTIC;
        }
    }

    static final class Thing implements HeroClient {
        @Override
        public Power power() {
            return Power.THING;
        }
    }
}
