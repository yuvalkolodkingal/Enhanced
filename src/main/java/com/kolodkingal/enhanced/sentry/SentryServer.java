package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.build.BuildMagic;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of the Sentry (3.37), as a {@link HeroServer} plug-in over {@link SentryAbilities} and {@link SentryVoid}. */
public final class SentryServer implements HeroServer {
    @Override
    public Power power() {
        return Power.SENTRY;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        SentryAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        SentryAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        SentryAbilities.tick(player, data);
        SentryVoid.tick(player, data);
    }

    @Override
    public void everyPlayerTick(ServerPlayer player, PowerData data) {
        SentryVoid.everyPlayerTick(player, data);
        SentryPotential.everyPlayerTick(player, data);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        SentryAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        SentryAbilities.endGaze(player);
        SentryAbilities.endSpin(player);
        SentryHill.drop(player);
        SentryAbilities.forget(player.getUUID());
        SentryVoid.forget(player.getUUID());
        if (data.power() == Power.CUSTOM && data.has(HeroAbility.SENTRY_MATTER)) {
            // (a custom hero's Matter Manipulation ends with it; the Sentry's own when his power changes)
            BuildMagic.onPowerChanged(player, Power.SENTRY, Power.CUSTOM);
        }
    }

    @Override
    public void onLogout(ServerPlayer player) {
        SentryHill.drop(player);
        SentryAbilities.forget(player.getUUID());
        SentryVoid.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        SentryHill.drop(player);
        SentryPotential.onDeath(player);
        SentryAbilities.forget(player.getUUID());
        SentryVoid.onDeath(player);
    }

    @Override
    public void onChangeDimension(ServerPlayer player) {
        SentryHill.drop(player);
        SentryAbilities.forget(player.getUUID());
        SentryVoid.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        SentryAbilities.clear();
        SentryVoid.clear();
        SentryShadows.clear();
        SentryHill.clear();
        SentryPotential.clear();
    }
}
