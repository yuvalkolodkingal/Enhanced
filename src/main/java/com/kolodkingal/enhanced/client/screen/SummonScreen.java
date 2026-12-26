package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.multiverse.made.Summons;
import com.kolodkingal.enhanced.network.SummonPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Whom to call into a universe of one's own (3.38): everyone of {@link Summons#KINDS} as a live model. A click calls one to
 * where the maker looks, and a crowd of them while that is switched on; another button sends everyone near away.
 */
public class SummonScreen extends Screen {
    private static final int ACCENT = 0xD8A6FF;
    private static final int TOP = 36;
    private static final int FOOT = 28;
    private static boolean crowd;

    private final CreatureGrid grid = new CreatureGrid(Summons.KINDS.stream()
            .map(kind -> new CreatureGrid.Entry(kind.name(), kind.id().equals("ben") ? 0.75F : 1.0F, level -> kind.maker().apply(level, 0))).toList());

    public SummonScreen() {
        super(Component.translatable("screen.enhanced.summon.title"));
    }

    public static void open() {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().setScreen(new SummonScreen());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int left() {
        return Math.max(8, width / 2 - 270);
    }

    @Override
    protected void init() {
        int x = left();
        int w = width - 2 * x;
        grid.layout(x, TOP, w, height - FOOT - 4 - TOP);
        int foot = height - FOOT + 4;
        int side = Math.min(130, w / 3 - 8);
        addRenderableWidget(new CreatorUi.BigButton(x, foot, side, 20, Component.translatable(crowd ? "screen.enhanced.summon.crowd"
                : "screen.enhanced.summon.one", Summons.CROWD), null, ACCENT, () -> {
            crowd = !crowd;
            clearWidgets();
            init();
        }).selected(crowd));
        addRenderableWidget(new CreatorUi.BigButton(x + w - side, foot, side, 20, Component.translatable("screen.enhanced.summon.away"), null,
                0xFF7070, () -> send(Summons.AWAY)));
        addRenderableWidget(new CreatorUi.BigButton(width / 2 - 48, foot, 20, 20, Component.literal("\u25C0"), null, ACCENT, () -> grid.turn(-1)));
        addRenderableWidget(new CreatorUi.BigButton(width / 2 + 28, foot, 20, 20, Component.literal("\u25B6"), null, ACCENT, () -> grid.turn(1)));
    }

    private void send(int index) {
        Net.sendToServer(new SummonPayload(index, crowd));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int index = grid.at(mouseX, mouseY);
        if (index < 0) {
            return false;
        }
        send(index);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0.0) {
            grid.turn(scrollY > 0.0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void tick() {
        super.tick();
        grid.tick();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xD0100818, 0xE0281040);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), width / 2, 8, 0xE8D0FF);
        Component hint = Component.translatable("screen.enhanced.summon.hint");
        CreatorUi.drawFitted(g, font, hint, Math.max(left(), (width - font.width(hint)) / 2), 21, width - 2 * left(), 0xC0B0D8);
        grid.render(g, font, mouseX, mouseY, partialTick, ACCENT, i -> false);
        g.drawCenteredString(font, Component.literal(grid.page() + 1 + " / " + grid.pages()), width / 2, height - FOOT + 10, 0xFFFFFF);
    }
}
