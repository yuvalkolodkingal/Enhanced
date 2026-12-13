package com.kolodkingal.enhanced.nightcrawler;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Nightcrawler (3.24), as a {@link HeroServer} plug-in: his keys, body and tick are {@link NightcrawlerAbilities}. */
public final class NightcrawlerServer implements HeroServer {
    @Override
    public Power power() {
        return Power.NIGHTCRAWLER;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        NightcrawlerAbilities.onKey(player, data, ability, down, false);
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        NightcrawlerAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        NightcrawlerAbilities.tick(player, data);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        NightcrawlerAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        NightcrawlerAbilities.endAll(player, data);
    }

    @Override
    public void onLogout(ServerPlayer player) {
        NightcrawlerAbilities.forget(player.getUUID());
    }

    @Override
    public void onDeath(ServerPlayer player) {
        NightcrawlerAbilities.onDeath(player);
    }

    @Override
    public void onServerStopped() {
        NightcrawlerAbilities.clear();
    }
}
