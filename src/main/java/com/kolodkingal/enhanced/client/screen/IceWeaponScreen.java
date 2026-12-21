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
 * Iceman's ice weapons (3.21, N): a row of the weapons he can make from his ice ({@link IcemanAbilities#WEAPONS}) and, under
 * it (3.21.1), his ice arrows, crystal ice and spiked ice wall; a click makes one weapon, or 64 arrows or blocks ({@code
 * IcemanWeaponPayload}) and the screen stays open, so he can make as many as he likes. Esc closes it. The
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

    /** The weapons in the first row, his arrows and blocks of ice (64 at a click) in the second. */
    private static final int PER_ROW = 6;
    private static final int ROW = 58;

    private int rowSize(int row) {
        int n = IcemanAbilities.WEAPONS.size();
        return Math.min(PER_ROW, n - row * PER_ROW);
    }

    private int cellX(int i) {
        int row = i / PER_ROW;
        return width / 2 - rowSize(row) * CELL / 2 + (i % PER_ROW) * CELL;
    }

    private int cellY(int i) {
        return top() + (i / PER_ROW) * ROW;
    }

    private int top() {
        return height / 2 - 52;
    }

    @Override
    protected void init() {
        clearWidgets();
        icons.clear();
        int n = IcemanAbilities.WEAPONS.size();
        for (int i = 0; i < n; i++) {
            net.minecraft.world.item.Item item = IcemanAbilities.WEAPONS.get(i).get();
            ItemStack stack = new ItemStack(item, IcemanAbilities.makes(item));
            icons.add(stack);
            final int index = i;
            addRenderableWidget(Button.builder(stack.getHoverName(), b -> Net.sendToServer(new IcemanWeaponPayload(index)))
                    .bounds(cellX(i) + 2, cellY(i) + 30, CELL - 4, 20).build());
        }
        int rows = (n + PER_ROW - 1) / PER_ROW;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 50, top() + rows * ROW + 6, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title.copy().withStyle(s -> s.withColor(0x9ED8FF).withBold(true)), width / 2, top() - 28, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("screen.enhanced.ice_weapons.hint"), width / 2, top() - 14, 0xBFE6FF);
        for (int i = 0; i < icons.size(); i++) {
            int x = cellX(i) + CELL / 2 - 8;
            int y = cellY(i);
            graphics.fill(x - 4, y + 4, x + 20, y + 28, 0x553A7FB0);
            graphics.renderFakeItem(icons.get(i), x, y + 8);
            graphics.renderItemDecorations(font, icons.get(i), x, y + 8);
        }
    }
}
