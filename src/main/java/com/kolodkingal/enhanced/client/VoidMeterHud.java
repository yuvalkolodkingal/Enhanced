package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.sentry.SentryVoid;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The Void's time (3.37), at the side of the screen: while the Void has the Sentry a black bar runs down with the time it still
 * has him, and the edges of his sight are dark. (3.40: there is no meter that fills any more; the Void comes when he is almost
 * dead.)
 */
public class VoidMeterHud implements LayeredDraw.Layer {
    private static final int WIDTH = 10;
    private static final int HEIGHT = 110;
    private static final int FROM_EDGE = 14;
    private static final int BLACK = 0xFF08060A;
    private static final int FRAME = 0xFFD8D4C8;
    /** Behind the fill: light enough for its black to stand out. */
    private static final int EMPTY = 0xFF6A6A70;
    private static final int TICKS_A_SECOND = 20;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || !player.isAlive()) {
            return;
        }
        PowerData data = Powers.get(player);
        if (data.fullPotential()) { // (3.44)
            Font font = mc.font;
            Component text = Component.translatable("hud.enhanced.sentry.full_potential");
            int x = graphics.guiWidth() - font.width(text) - 6;
            int y = (graphics.guiHeight() - HEIGHT) / 2;
            graphics.fill(x - 3, y - 3, graphics.guiWidth() - 3, y + font.lineHeight + 2, 0x90301800);
            graphics.drawString(font, text, x, y, 0xFFFFB030, true);
            return;
        }
        if (!data.isVoid()) {
            return;
        }
        darkness(graphics);
        float left = data.voidEnds() - player.level().getGameTime();
        float full = Mth.clamp(left / SentryVoid.TICKS, 0.0F, 1.0F);
        Font font = mc.font;
        int x = graphics.guiWidth() - FROM_EDGE - WIDTH;
        int y = (graphics.guiHeight() - HEIGHT) / 2;
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, FRAME);
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, EMPTY);
        graphics.fill(x, y + HEIGHT - Math.round(HEIGHT * full), x + WIDTH, y + HEIGHT, BLACK);
        right(graphics, font, Component.translatable("hud.enhanced.sentry.void").getString(), y - 12, 0xFFB0A8B8);
        right(graphics, font, time((long) left), y + HEIGHT + 4, 0xFFFF5A4A);
    }

    /** Minutes and seconds. */
    static String time(long ticks) {
        long seconds = Math.max(0L, ticks + TICKS_A_SECOND - 1) / TICKS_A_SECOND;
        return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** Text over or under the meter, ending near the edge of the screen. */
    private static void right(GuiGraphics graphics, Font font, String text, int y, int color) {
        int x = Math.min(graphics.guiWidth() - FROM_EDGE - WIDTH / 2 - font.width(text) / 2, graphics.guiWidth() - font.width(text) - 3);
        graphics.drawString(font, text, x, y, color, true);
    }

    /** The edges of his sight, dark. */
    private static void darkness(GuiGraphics graphics) {
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int deep = h / 3;
        graphics.fillGradient(0, 0, w, deep, 0xC8000000, 0x00000000);
        graphics.fillGradient(0, h - deep, w, h, 0x00000000, 0xC8000000);
        int step = Math.max(1, w / 60);
        for (int i = 0; i < 12; i++) {
            int shade = (int) (150 * (1.0F - i / 12.0F) * (1.0F - i / 12.0F)) << 24;
            graphics.fill(i * step, 0, (i + 1) * step, h, shade);
            graphics.fill(w - (i + 1) * step, 0, w - i * step, h, shade);
        }
    }
}
