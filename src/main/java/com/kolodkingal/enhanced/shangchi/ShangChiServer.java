package com.kolodkingal.enhanced.shangchi;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Shang-Chi (3.36), as a {@link HeroServer} plug-in over {@link ShangChiAbilities}. */
public final class ShangChiServer implements HeroServer {
    @Override
    public Power power() {
        return Power.SHANG_CHI;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        ShangChiAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        ShangChiAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        ShangChiAbilities.tick(player, data);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        ShangChiAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        ShangChiAbilities.forget(player.getUUID());
    }

    @Override
    public void stopHold(PowerData data) {
        ShangChiAbilities.stopHold(data);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        ShangChiAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        ShangChiAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        ShangChiAbilities.clear();
    }
}
