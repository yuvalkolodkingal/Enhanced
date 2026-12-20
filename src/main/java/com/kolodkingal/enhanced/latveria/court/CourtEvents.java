package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.platform.event.FMLCommonSetupEvent;
import com.kolodkingal.enhanced.platform.event.PlayerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import net.minecraft.server.level.ServerPlayer;

/**
 * The game's side of Doom's court (3.29): his words are registered at setup, and each player's tick keeps Doom on his
 * throne when the player is near it ({@link Court#tick}), looks at the player's deal wherever he is ({@link
 * CourtDeal#tick}: the day's tribute asked, the powers taken back when it is not brought) and carries on the
 * transformation of one who put on Doom's Mask ({@link DoomMaskItem#tick}).
 */
@Subscriber
public final class CourtEvents {
    @Subscribe
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(CourtDialogue::register);
    }

    @Subscribe
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Court.tick(player);
            CourtDeal.tick(player);
            DoomMaskItem.tick(player);
        }
    }

    private CourtEvents() {
    }
}
