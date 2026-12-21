package com.kolodkingal.enhanced.storm;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Storm (3.20), as a {@link HeroServer} plug-in: her keys and tick are {@link StormAbilities}. */
public final class StormServer implements HeroServer {
    @Override
    public Power power() {
        return Power.STORM;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        StormAbilities.onKey(player, data, ability, down, false);
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        StormAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        StormAbilities.tick(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        StormAbilities.endAll(player, data);
    }

    @Override
    public void stopHold(PowerData data) {
        data.set(Live.STORM_BLAST, false);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        StormAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        StormAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        StormAbilities.clear();
    }
}
