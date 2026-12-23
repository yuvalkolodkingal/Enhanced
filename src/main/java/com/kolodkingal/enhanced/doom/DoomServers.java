package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.ability.HeroServer;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** The server sides of Doctor Doom and of his witch as heroes (3.29), as {@link HeroServer} plug-ins. */
public final class DoomServers {
    private DoomServers() {
    }

    /** The two plug-ins (HeroServers registers them). */
    public static List<HeroServer> all() {
        return List.of(new Doom(), new Witch());
    }

    static final class Doom implements HeroServer {
        @Override
        public Power power() {
            return Power.DOCTOR_DOOM;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            DoomAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            DoomAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            DoomAbilities.tick(player, data);
        }

        @Override
        public void applyBody(ServerPlayer player, PowerData data) {
            DoomAbilities.applyBody(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            DoomAbilities.endAll(player, data);
        }

        @Override
        public void stopHold(PowerData data) {
            if (data.has(HeroAbility.DOOM_SHIELD) && data.chaosShieldActive()) {
                data.setChaosShieldActive(false);
            }
        }

        @Override
        public void onLogout(ServerPlayer player) {
            DoomWitchEntity.dismissOf(player.serverLevel(), player);
            DoomMagic.endDome(player);
            DoomAbilities.forget(player.getUUID());
        }

        @Override
        public void onDeath(ServerPlayer player) {
            DoomWitchEntity.dismissOf(player.serverLevel(), player);
            DoomMagic.endDome(player);
            DoomAbilities.forget(player.getUUID());
        }

        @Override
        public void onChangeDimension(ServerPlayer player) {
            DoomMagic.endDome(player);
        }

        @Override
        public void onServerStopped() {
            DoomAbilities.clear();
        }
    }

    static final class Witch implements HeroServer {
        @Override
        public Power power() {
            return Power.DOOM_WITCH;
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
            DoomWitchAbilities.onKey(player, data, ability, down, player.isShiftKeyDown());
        }

        @Override
        public void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
            DoomWitchAbilities.onKey(player, data, ability, down, alt);
        }

        @Override
        public void tick(ServerPlayer player, PowerData data) {
            DoomWitchAbilities.tick(player, data);
        }

        @Override
        public void endAll(ServerPlayer player, PowerData data) {
            DoomWitchAbilities.endAll(player, data);
        }

        @Override
        public void onLogout(ServerPlayer player) {
            DoomAbilities.forget(player.getUUID());
        }

        @Override
        public void onDeath(ServerPlayer player) {
            DoomAbilities.forget(player.getUUID());
        }
    }
}
