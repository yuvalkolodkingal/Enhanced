package com.kolodkingal.enhanced.mystique;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

/** The server side of Mystique (3.32), as a {@link HeroServer} plug-in over {@link MystiqueAbilities}. */
public final class MystiqueServer implements HeroServer {
    @Override
    public Power power() {
        return Power.MYSTIQUE;
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        onKey(player, data, ability, down, player.isShiftKeyDown());
    }

    @Override
    public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        MystiqueAbilities.onKey(player, data, ability, down, alt);
    }

    @Override
    public void tick(ServerPlayer player, PowerData data) {
        MystiqueAbilities.tick(player, data);
    }

    @Override
    public void applyBody(ServerPlayer player, PowerData data) {
        MystiqueAbilities.applyBody(player, data);
    }

    @Override
    public void endAll(ServerPlayer player, PowerData data) {
        MystiqueAbilities.endAll(data);
        Unnoticed.forget(player.getUUID());
        AnimalGifts.forget(player.getUUID());
    }

    @Override
    public void stopHold(PowerData data) {
        data.set(com.kolodkingal.enhanced.power.Live.MYSTIQUE_WINGS, false); // (the dead don't fly)
    }
}
