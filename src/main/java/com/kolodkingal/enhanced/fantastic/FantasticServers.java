package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * The server sides of the Fantastic Four (3.26), as {@link HeroServer} plug-ins: one for each of the four, each
 * handing its keys, its body and its tick to the hero's own abilities class.
 */
public final class FantasticServers {
    private FantasticServers() {
    }

    /** The four plug-ins (HeroServers registers them). */
    public static List<HeroServer> all() {
        return List.of(new Reed(), new Sue(), new Torch(), new Thing());
    }

    static final class Reed implements HeroServer {
        @Override
        public Power power() {
            return Power.MISTER_FANTASTIC;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            ReedAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            ReedAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            ReedAbilities.tick(player, data);
        }

        @Override
        public void applyBody(ServerPlayer player, PowerData data) {
            ReedAbilities.applyBody(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            ReedAbilities.endAll(player, data);
        }

        @Override
        public void stopHold(PowerData data) {
            data.set(Live.REED_STRETCHING, false);
        }

        @Override
        public void onLogout(ServerPlayer player) {
            ReedAbilities.forget(player.getUUID());
        }

        @Override
        public void onDeath(ServerPlayer player) {
            ReedAbilities.forget(player.getUUID());
        }

        @Override
        public void onServerStopped() {
            ReedAbilities.clear();
        }
    }

    static final class Sue implements HeroServer {
        @Override
        public Power power() {
            return Power.INVISIBLE_WOMAN;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            SueAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            SueAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            SueAbilities.tick(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            SueAbilities.endAll(player, data);
        }

        @Override
        public void onLogout(ServerPlayer player) {
            SueAbilities.release(player);
        }

        @Override
        public void onDeath(ServerPlayer player) {
            SueAbilities.release(player);
        }

        @Override
        public void onChangeDimension(ServerPlayer player) {
            SueAbilities.release(player);
        }

        @Override
        public void onServerStopped() {
            SueAbilities.clear();
        }
    }

    static final class Torch implements HeroServer {
        @Override
        public Power power() {
            return Power.HUMAN_TORCH;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            TorchAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            TorchAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            TorchAbilities.tick(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            TorchAbilities.endAll(player, data);
        }

        @Override
        public void stopHold(PowerData data) {
            data.set(Live.JIM_FIREBALL_CHARGING, false);
            data.set(Live.BEAM_FIRING, false);
        }

        @Override
        public void onLogout(ServerPlayer player) {
            TorchAbilities.forget(player.getUUID());
        }

        @Override
        public void onDeath(ServerPlayer player) {
            TorchAbilities.forget(player.getUUID());
        }

        @Override
        public void onServerStopped() {
            TorchAbilities.clear();
        }
    }

    static final class Thing implements HeroServer {
        @Override
        public Power power() {
            return Power.THING;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            ThingAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            ThingAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            ThingAbilities.tick(player, data);
        }

        @Override
        public void applyBody(ServerPlayer player, PowerData data) {
            ThingAbilities.applyBody(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            ThingAbilities.endAll(player, data);
        }

        @Override
        public void onLogout(ServerPlayer player) {
            ThingAbilities.forget(player.getUUID());
        }

        @Override
        public void onDeath(ServerPlayer player) {
            ThingAbilities.forget(player.getUUID());
        }

        @Override
        public void onServerStopped() {
            ThingAbilities.clear();
        }
    }
}
