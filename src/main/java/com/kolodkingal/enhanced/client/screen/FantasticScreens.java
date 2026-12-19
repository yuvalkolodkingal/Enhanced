package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.client.fantastic.CosmicScreen;
import com.kolodkingal.enhanced.client.fantastic.ElevatorScreen;
import com.kolodkingal.enhanced.network.FantasticScreenPayload;
import net.minecraft.client.Minecraft;

/** Opens the screens of Earth-828 (3.26) the server asks for. */
public final class FantasticScreens {
    private FantasticScreens() {
    }

    public static void open(FantasticScreenPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        switch (payload.screen()) {
            case FantasticScreenPayload.ELEVATOR -> mc.setScreen(new ElevatorScreen(payload.arg()));
            case FantasticScreenPayload.COSMIC -> mc.setScreen(new CosmicScreen());
            default -> {
            }
        }
    }
}
