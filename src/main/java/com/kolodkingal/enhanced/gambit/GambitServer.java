package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.gambit.guild.VaultCracking;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Gambit (3.31), as a {@link HeroServer} plug-in over {@link GambitAbilities}. */
public final class GambitServer implements HeroServer {
    @Override
    public Power power() {
        return Power.GAMBIT;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        GambitAbilities.onKey(player, data, ability, down);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        GambitAbilities.tick(player, data);
    }

    @Override
    public void everyPlayerTick(ServerPlayer player, PowerData data) {
        GambitStaff.everyPlayerTick(player, data);
        VaultCracking.tick(player);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        GambitAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        GambitAbilities.endAll(player, data);
    }

    @Override
    public void stopHold(PowerData data) {
        data.set(Live.GAMBIT_CHARGING, false);
        data.set(Live.GAMBIT_THROWING, false);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        GambitAbilities.forget(player.getUUID());
        VaultCracking.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        GambitAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        GambitAbilities.clear();
        VaultCracking.clear();
    }
}
