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
 * The Void's meter (3.37), at the side of the screen: how full of the Void the Sentry is, of 300, yellow when it is almost
 * empty and turning black as it fills. While the Void has him the meter is black, the time it still has him runs under it, and
 * the edges of his sight are dark.
 */
public class VoidMeterHud implements LayeredDraw.Layer {
    private static final int WIDTH = 10;
    private static final int HEIGHT = 110;
    private static final int FROM_EDGE = 14;
    private static final int YELLOW = 0xFFD21F;
    private static final int BLACK = 0x08060A;
    private static final int FRAME = 0xFFD8D4C8;
    /** Behind the fill: light enough for its black to stand out. */
    private static final int EMPTY = 0xFF6A6A70;
    private static final int TICKS_A_SECOND = 20;

    /** The level drawn: it follows the real one smoothly. */
    private float shown;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || !player.isAlive()) {
            return;
        }
        PowerData data = Powers.get(player);
        if (!SentryVoid.carries(data)) {
            shown = 0.0F;
            return;
        }
        boolean dark = data.isVoid();
        if (dark) {
            darkness(graphics);
        }
        float level = dark ? SentryVoid.FULL : data.voidLevel();
        shown = Mth.lerp(Math.min(1.0F, 0.25F * deltaTracker.getGameTimeDeltaPartialTick(true) + 0.05F), shown, level);
        if (Math.abs(shown - level) < 0.5F) {
            shown = level;
        }
        Font font = mc.font;
        int x = graphics.guiWidth() - FROM_EDGE - WIDTH;
        int y = (graphics.guiHeight() - HEIGHT) / 2;
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, FRAME);
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, EMPTY);
        int filled = Math.round(HEIGHT * shown / SentryVoid.FULL);
        graphics.fill(x, y + HEIGHT - filled, x + WIDTH, y + HEIGHT, 0xFF000000 | color(shown / SentryVoid.FULL));
        for (int mark = 1; mark < 3; mark++) {
            int at = y + HEIGHT - HEIGHT * mark / 3;
            graphics.fill(x, at, x + 3, at + 1, FRAME);
        }
        Component name = Component.translatable("hud.enhanced.sentry.void");
        right(graphics, font, name.getString(), y - 12, dark ? 0xFFB0A8B8 : 0xFFFFE27A);
        right(graphics, font, dark ? time(data.voidEnds() - player.level().getGameTime()) : (int) level + "/" + SentryVoid.FULL, y + HEIGHT + 4,
                dark ? 0xFFFF5A4A : 0xFFFFFFFF);
    }

    /** The meter's colour when it is this full (0-1): from yellow to black. */
    public static int color(float full) {
        float k = Mth.clamp(full, 0.0F, 1.0F);
        int r = Math.round(Mth.lerp(k, YELLOW >> 16 & 255, BLACK >> 16 & 255));
        int g = Math.round(Mth.lerp(k, YELLOW >> 8 & 255, BLACK >> 8 & 255));
        int b = Math.round(Mth.lerp(k, YELLOW & 255, BLACK & 255));
        return r << 16 | g << 8 | b;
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
