package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.render.ShangChiActing;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.shangchi.RingPool;
import com.kolodkingal.enhanced.shangchi.ShangChiAbilities;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * How many of the Ten Rings Shang-Chi has on his arms now (3.36), beside the hotbar at all times: two rows of five, the left
 * arm's over the right's, gold where the ring is on the arm and dark where it is away, and the number over them (red when too
 * few are left for any power).
 */
public class RingsHud implements LayeredDraw.Layer {
    private static final ResourceLocation ON = Enhanced.id("textures/gui/shang_chi/ring_on.png");
    private static final ResourceLocation AWAY = Enhanced.id("textures/gui/shang_chi/ring_away.png");
    private static final int SIZE = 9;
    /** From the middle of the screen: past the hotbar, the off hand and the attack indicator. */
    private static final int FROM_MIDDLE = 120;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || !player.isAlive() || !ShangChiAbilities.wears(Powers.get(player))) {
            return;
        }
        Font font = mc.font;
        int count = ShangChiActing.count(player);
        int width = RingPool.PER_ARM * SIZE;
        int x = Math.min(graphics.guiWidth() / 2 + FROM_MIDDLE, graphics.guiWidth() - width - 4);
        int y = graphics.guiHeight() - 2 * SIZE - 4;
        graphics.fill(x - 3, y - 13, x + width + 3, y + 2 * SIZE + 2, 0x70000000);
        String text = count + "/" + RingPool.ALL;
        int color = count >= RingPool.ALL ? 0xFFFFD25A : count >= ShangChiAbilities.SHOT_RINGS ? 0xFFFFFFFF : 0xFFFF5A4A;
        graphics.drawString(font, text, x + (width - font.width(text)) / 2, y - 10, color, true);
        boolean mainRight = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        RenderSystem.enableBlend();
        for (int row = 0; row < 2; row++) {
            int on = ShangChiActing.count(player, (row == 1) == mainRight);
            for (int i = 0; i < RingPool.PER_ARM; i++) {
                graphics.blit(i < on ? ON : AWAY, x + i * SIZE, y + row * SIZE, SIZE, SIZE, 0, 0, 9, 9, 9, 9);
            }
        }
        RenderSystem.disableBlend();
    }
}
