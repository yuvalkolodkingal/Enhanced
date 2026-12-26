package com.kolodkingal.enhanced.client.render;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The client side of the Sentry (3.37), as a {@link HeroClient} plug-in: his eyes that glow while he looks (and always, white,
 * while the Void has him), the gestures of the Flying Punch and of the Void's coming ({@link SentryGestures}), and what the HUD
 * says ({@link SentryActing}). What is seen in the world is {@link SentryFx}'s, the meter {@code VoidMeterHud}'s.
 *
 * <p>The plug-in is built when {@link HeroClients} loads, which the game tests do on a server: nothing here names a client
 * class except in a signature of {@link HeroClient}.
 */
public final class SentryClient implements HeroClient {
    @Override
    public Power power() {
        return Power.SENTRY;
    }

    @Override
    @Nullable
    public Component hudStatus(LocalPlayer player, PowerData data, int ability, long now) {
        return SentryActing.hudStatus(player, data, ability, now);
    }

    @Override
    @Nullable
    public RenderType eyes(AbstractClientPlayer player, PowerData data) {
        return SentryActing.eyes(player, data);
    }

    @Override
    public void registerGestures() {
        SentryGestures.register();
    }

    @Override
    public boolean startedElsewhere(GestureId id) {
        // (the payloads of his powers, which name him)
        return id == GestureId.SENTRY_STRIKE || id == GestureId.SENTRY_SMASH || id == GestureId.SENTRY_VOID
                || id == GestureId.SENTRY_SPIN || id == GestureId.SENTRY_BEAM;
    }

    @Override
    public void firstPerson(HeroAnimState s, LocalPlayer player, FirstPersonArms.Offset main, FirstPersonArms.Offset off) {
        SentryActing.firstPerson(s, main, off);
    }

    @Override
    public void tick(Minecraft mc) {
        SentryActing.tick(mc);
    }

    @Override
    public void clear() {
        SentryActing.clear();
    }
}
