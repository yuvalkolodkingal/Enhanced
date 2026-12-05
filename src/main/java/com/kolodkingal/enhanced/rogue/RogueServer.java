package com.kolodkingal.enhanced.rogue;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Rogue (3.23), as a {@link HeroServer} plug-in: her keys, body and tick are {@link RogueAbilities}. */
public final class RogueServer implements HeroServer {
    @Override
    public Power power() {
        return Power.ROGUE;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        RogueAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        RogueAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        RogueAbilities.tick(player, data);
    }

    @Override
    public void everyPlayerTick(ServerPlayer player, PowerData data) {
        RogueAbilities.everyPlayerTick(player);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        RogueAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        RogueAbilities.endAll(player, data);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        RogueAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        RogueAbilities.forget(player.getUUID());
    }

    @Override
    public void onServerStopped() {
        RogueAbilities.clear();
    }
}
