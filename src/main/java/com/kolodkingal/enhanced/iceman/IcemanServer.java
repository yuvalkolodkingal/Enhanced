package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Iceman (3.21), as a {@link HeroServer} plug-in: his keys and tick are {@link IcemanAbilities}. */
public final class IcemanServer implements HeroServer {
    @Override
    public Power power() {
        return Power.ICEMAN;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        IcemanAbilities.onKey(player, data, ability, down, false);
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        IcemanAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        IcemanAbilities.tick(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        IcemanAbilities.endAll(player, data);
    }

    @Override
    public void stopHold(PowerData data) {
        data.set(Live.ICEMAN_RAY, false);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        IceWorks.meltAll(player.getUUID());
        IcemanAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        IceWorks.meltAll(player.getUUID());
        IcemanAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        IcemanAbilities.clear();
    }
}
