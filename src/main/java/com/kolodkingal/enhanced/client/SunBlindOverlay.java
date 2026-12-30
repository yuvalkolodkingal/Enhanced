package com.kolodkingal.enhanced.client;

import com.kolodkingal.enhanced.registry.ModEffects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

/** What a player blinded by the Sentry's Sun Beam sees (3.40): nothing but warm light, that fades in the last half second. */
public class SunBlindOverlay implements LayeredDraw.Layer {
    private static final int LIGHT = 0xFFF4CC;
    private static final float FADES = 12.0F;
    /** Not quite all: the shapes of the nearest things can still be guessed. */
    private static final float MOST = 0.97F;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        LocalPlayer player = Minecraft.getInstance().player;
        MobEffectInstance blind = player == null || player.isSpectator() ? null : player.getEffect(ModEffects.SUN_BLIND);
        if (blind == null) {
            return;
        }
        float left = blind.getDuration() - deltaTracker.getGameTimeDeltaPartialTick(true);
        int alpha = Math.round(255.0F * MOST * Mth.clamp(left / FADES, 0.0F, 1.0F));
        if (alpha > 3) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | LIGHT);
        }
    }
}
