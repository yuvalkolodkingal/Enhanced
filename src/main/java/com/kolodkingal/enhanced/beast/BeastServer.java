package com.kolodkingal.enhanced.beast;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Beast (3.22), as a {@link HeroServer} plug-in: his keys, body and tick are {@link BeastAbilities}. */
public final class BeastServer implements HeroServer {
    @Override
    public Power power() {
        return Power.BEAST;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        BeastAbilities.onKey(player, data, ability, down, false);
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        BeastAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        BeastAbilities.tick(player, data);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        BeastAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        BeastAbilities.endAll(player, data);
    }

    @Override
    public void stopHold(PowerData data) {
        data.set(Live.BEAST_POUNCING, false);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        BeastAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        BeastAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        BeastAbilities.clear();
    }
}
