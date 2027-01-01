package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Every universe the player made (3.47), the one he stands in first and then the newest first, each as its picture: a click
 * opens its rules to change them ({@link UniverseMakerScreen#edit}). The Multiverse screen has room for the newest six
 * alone; here are all of them.
 */
public class MyUniversesScreen extends Screen {
    private static final int TOP = 36;
    private static final int FOOT = 28;
    private static final int GAP = 10;
    private static final int LABEL = 14;

    private final List<MadeUniverses.Made> universes;
    private final int here;
    private int page;

    private MyUniversesScreen(LocalPlayer player) {
        super(Component.translatable("screen.enhanced.my_universes.title"));
        here = MadeUniverses.inOwn(player) ? Multiverse.universeAt(player.level(), player.blockPosition()) : 0;
        universes = MadeUniverses.of(player.getUUID(), true);
        for (int i = 1; i < universes.size(); i++) {
            if (universes.get(i).universe() == here) {
                universes.add(0, universes.remove(i));
            }
        }
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new MyUniversesScreen(mc.player));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- layout ----

    private int left() {
        return Math.max(8, width / 2 - 270);
    }

    private int columns() {
        return Mth.clamp((width - 2 * left() + GAP) / (92 + GAP), 2, 4);
    }

    private int pictureWidth() {
        return (width - 2 * left() - (columns() - 1) * GAP) / columns();
    }

    /** Low enough for two rows, or they would be a few to a page. */
    private int pictureHeight() {
        return Math.min(pictureWidth() * 3 / 5, (height - TOP - FOOT) / 2 - LABEL - 4);
    }

    private int rows() {
        return Math.max(1, (height - TOP - FOOT) / (pictureHeight() + LABEL + 4));
    }

    private int pages() {
        int each = columns() * rows();
        return Math.max(1, (universes.size() + each - 1) / each);
    }

    private int x(int slot) {
        return left() + slot % columns() * (pictureWidth() + GAP);
    }

    private int y(int slot) {
        return TOP + slot / columns() * (pictureHeight() + LABEL + 4);
    }

    /** The universe under the mouse, or -1. */
    private int at(double mouseX, double mouseY) {
        int each = columns() * rows();
        for (int slot = 0; slot < each && page * each + slot < universes.size(); slot++) {
            if (mouseX >= x(slot) && mouseX < x(slot) + pictureWidth() && mouseY >= y(slot) && mouseY < y(slot) + pictureHeight() + LABEL) {
                return page * each + slot;
            }
        }
        return -1;
    }

    @Override
    protected void init() {
        page = Math.min(page, pages() - 1);
        int foot = height - FOOT + 4;
        addRenderableWidget(new CreatorUi.BigButton(left(), foot, 90, 20, Component.translatable("screen.enhanced.universe_maker.back"), null,
                0xB0B0B0, this::onClose));
        if (pages() > 1) {
            addRenderableWidget(new CreatorUi.BigButton(width / 2 - 48, foot, 20, 20, Component.literal("\u25C0"), null, 0x7FC8FF, () -> turn(-1)));
            addRenderableWidget(new CreatorUi.BigButton(width / 2 + 28, foot, 20, 20, Component.literal("\u25B6"), null, 0x7FC8FF, () -> turn(1)));
        }
    }

    private void turn(int by) {
        page = Math.floorMod(page + by, pages());
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int index = button == 0 ? at(mouseX, mouseY) : -1;
        if (index < 0) {
            return false;
        }
        UniverseMakerScreen.edit(universes.get(index));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0.0) {
            turn(scrollY > 0.0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // ---- drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xF0050818, 0xF0101438);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), width / 2, 8, 0xB8E4FF);
        Component hint = Component.translatable("screen.enhanced.my_universes.hint");
        CreatorUi.drawFitted(g, font, hint, Math.max(left(), (width - font.width(hint)) / 2), 21, width - 2 * left(), 0xC0D0E8);
        Minecraft mc = Minecraft.getInstance();
        float time = mc.level == null ? 0.0F : mc.level.getGameTime() % 100000L + partialTick;
        int w = pictureWidth();
        int h = pictureHeight();
        int each = columns() * rows();
        int hovered = at(mouseX, mouseY);
        for (int slot = 0; slot < each && page * each + slot < universes.size(); slot++) {
            MadeUniverses.Made made = universes.get(page * each + slot);
            int x = x(slot);
            int y = y(slot);
            boolean current = made.universe() == here;
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, page * each + slot == hovered ? 0xFFFFFFFF : current ? 0xFFFFE08A : 0xFF3FA9FF);
            g.enableScissor(x, y, x + w, y + h);
            UniversePicture.draw(g, made.rules(), x, y, w, h, time);
            g.disableScissor();
            Component name = current ? Component.translatable("screen.enhanced.my_universes.here", made.rules().name())
                    : Component.literal(made.rules().name());
            CreatorUi.drawFitted(g, font, name, x + Math.max(0, (w - font.width(name)) / 2), y + h + 4, w, current ? 0xFFE08A : 0xFFFFFF);
        }
        if (pages() > 1) {
            g.drawCenteredString(font, Component.literal(page + 1 + " / " + pages()), width / 2, height - FOOT + 10, 0xFFFFFF);
        }
    }
}
