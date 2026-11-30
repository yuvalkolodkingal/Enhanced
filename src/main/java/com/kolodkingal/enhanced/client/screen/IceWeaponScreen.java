package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.iceman.IcemanAbilities;
import com.kolodkingal.enhanced.network.IcemanWeaponPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Iceman's ice weapons (3.21, N): a row of the weapons he can make from his ice ({@link IcemanAbilities#WEAPONS}); a click
 * makes one ({@code IcemanWeaponPayload}) and the screen stays open, so he can make as many as he likes. Esc closes it. The
 * game goes on behind it.
 */
public class IceWeaponScreen extends Screen {
    private static final int CELL = 64;
    private final List<ItemStack> icons = new ArrayList<>();

    public IceWeaponScreen() {
        super(Component.translatable("screen.enhanced.ice_weapons.title"));
    }

    /** Opens the screen (the server answered his N). */
    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null) {
            mc.setScreen(new IceWeaponScreen());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return width / 2 - IcemanAbilities.WEAPONS.size() * CELL / 2;
    }

    private int top() {
        return height / 2 - 30;
    }

    @Override
    protected void init() {
        clearWidgets();
        icons.clear();
        for (int i = 0; i < IcemanAbilities.WEAPONS.size(); i++) {
            ItemStack stack = new ItemStack(IcemanAbilities.WEAPONS.get(i).get());
            icons.add(stack);
            final int index = i;
            addRenderableWidget(Button.builder(stack.getHoverName(), b -> Net.sendToServer(new IcemanWeaponPayload(index)))
                    .bounds(left() + i * CELL + 2, top() + 30, CELL - 4, 20).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 50, top() + 64, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title.copy().withStyle(s -> s.withColor(0x9ED8FF).withBold(true)), width / 2, top() - 28, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.enhanced.ice_weapons.hint"), width / 2, top() - 14, 0xBFE6FF);
        for (int i = 0; i < icons.size(); i++) {
            int x = left() + i * CELL + CELL / 2 - 8;
            graphics.fill(x - 4, top() + 4, x + 20, top() + 28, 0x553A7FB0);
            graphics.renderFakeItem(icons.get(i), x, top() + 8);
        }
    }
}
