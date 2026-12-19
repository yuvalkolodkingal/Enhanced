package com.kolodkingal.enhanced.client.fantastic;

import com.kolodkingal.enhanced.fantastic.world.Baxter;
import com.kolodkingal.enhanced.network.FantasticChoicePayload;
import com.kolodkingal.enhanced.network.FantasticScreenPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The Baxter Building's elevator (3.26): a white panel with a button for each floor it stops at, top floor first, the
 * floor he is on lit and not pressable.
 */
public class ElevatorScreen extends Screen {
    private final int current;

    public ElevatorScreen(int current) {
        super(Component.translatable("screen.enhanced.elevator.title"));
        this.current = current;
    }

    @Override
    protected void init() {
        int n = Baxter.FLOORS.length;
        int top = height / 2 - n * 12;
        for (int i = n - 1; i >= 0; i--) {
            int floor = i;
            int row = n - 1 - i;
            Button b = Button.builder(Component.translatable("screen.enhanced.elevator." + Baxter.FLOOR_IDS[i]), btn -> {
                Net.sendToServer(new FantasticChoicePayload(FantasticScreenPayload.ELEVATOR, floor));
                onClose();
            }).bounds(width / 2 - 70, top + row * 24, 140, 20).build();
            b.active = floor != current;
            addRenderableWidget(b);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
        int n = Baxter.FLOORS.length;
        int top = height / 2 - n * 12;
        g.fillGradient(width / 2 - 84, top - 30, width / 2 + 84, top + n * 24 + 8, 0xEEF2F6FA, 0xEEC8D4E2);
        g.renderOutline(width / 2 - 84, top - 30, 168, n * 24 + 38, 0xFF2E6FD8);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int top = height / 2 - Baxter.FLOORS.length * 12;
        g.drawCenteredString(font, title, width / 2, top - 22, 0xFF2E6FD8);
        if (current >= 0) {
            g.drawCenteredString(font, Component.translatable("screen.enhanced.elevator.here",
                    Component.translatable("screen.enhanced.elevator." + Baxter.FLOOR_IDS[current])), width / 2, top - 11, 0xFF404858);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
