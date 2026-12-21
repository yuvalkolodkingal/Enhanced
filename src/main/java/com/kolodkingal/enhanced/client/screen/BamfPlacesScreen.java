package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.network.NightcrawlerChoicePayload;
import com.kolodkingal.enhanced.network.NightcrawlerPlacesPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Nightcrawler's teleport screen (3.24): B (alone) or Sneak + N (with the people near him). Two columns: the places he
 * marked and the players he has met, each with how far it is; one out of reach (more than 3000 blocks, or in another
 * world) is greyed. A click teleports him there and closes the screen; "Mark this place" marks where he stands; the
 * small x forgets a mark. The checkbox at the top says whether the people near him go too. The game goes on behind it.
 */
public class BamfPlacesScreen extends Screen {
    private static final int ROW = 22;
    private static final int COL = 170;
    private static final int PER_COLUMN = 8;
    private final NightcrawlerPlacesPayload places;
    private boolean carry;
    private int page;

    public BamfPlacesScreen(NightcrawlerPlacesPayload places) {
        super(Component.translatable("screen.enhanced.nightcrawler.title"));
        this.places = places;
        this.carry = places.carry();
    }

    /** Opens the screen (the server answered his B or Sneak + N), or refreshes the one open. */
    public static void open(NightcrawlerPlacesPayload places) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null && !(mc.screen instanceof BamfPlacesScreen)) {
            return;
        }
        int page = mc.screen instanceof BamfPlacesScreen old ? old.page : 0;
        BamfPlacesScreen screen = new BamfPlacesScreen(places);
        screen.page = page;
        mc.setScreen(screen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<NightcrawlerPlacesPayload.Entry> of(char kind) {
        List<NightcrawlerPlacesPayload.Entry> list = new ArrayList<>();
        for (NightcrawlerPlacesPayload.Entry e : places.entries()) {
            if (e.key().charAt(0) == kind) {
                list.add(e);
            }
        }
        return list;
    }

    private int top() {
        return height / 2 - 100;
    }

    @Override
    protected void init() {
        clearWidgets();
        int left = width / 2 - COL - 6;
        int right = width / 2 + 6;
        int y0 = top() + 46;
        addRenderableWidget(Button.builder(carryLabel(), b -> {
            carry = !carry;
            b.setMessage(carryLabel());
        }).bounds(width / 2 - 110, top() + 18, 220, 20).build());
        List<NightcrawlerPlacesPayload.Entry> marks = of('m');
        List<NightcrawlerPlacesPayload.Entry> met = of('p');
        int pages = Math.max(1, (Math.max(marks.size(), met.size()) + PER_COLUMN - 1) / PER_COLUMN);
        page = Math.min(page, pages - 1);
        column(marks, left, y0, true);
        column(met, right, y0, false);
        int bottom = y0 + PER_COLUMN * ROW + 6;
        addRenderableWidget(Button.builder(Component.translatable("screen.enhanced.nightcrawler.mark_here"),
                b -> Net.sendToServer(new NightcrawlerChoicePayload(NightcrawlerChoicePayload.MARK, "", carry)))
                .bounds(left, bottom, COL, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(right, bottom, COL, 20).build());
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                page = (page + pages - 1) % pages;
                init();
            }).bounds(width / 2 - 24, bottom + 24, 20, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                page = (page + 1) % pages;
                init();
            }).bounds(width / 2 + 4, bottom + 24, 20, 20).build());
        }
    }

    private Component carryLabel() {
        return Component.translatable(carry ? "screen.enhanced.nightcrawler.carry.on" : "screen.enhanced.nightcrawler.carry.off");
    }

    private void column(List<NightcrawlerPlacesPayload.Entry> list, int x, int y0, boolean marks) {
        for (int i = page * PER_COLUMN; i < Math.min(list.size(), (page + 1) * PER_COLUMN); i++) {
            NightcrawlerPlacesPayload.Entry e = list.get(i);
            int y = y0 + (i - page * PER_COLUMN) * ROW;
            Component far = e.distance() < 0 ? Component.translatable("screen.enhanced.nightcrawler.elsewhere")
                    : Component.translatable("screen.enhanced.nightcrawler.blocks", e.distance());
            Component label = Component.literal(e.name() + "  ").append(far);
            Button go = Button.builder(label, b -> {
                Net.sendToServer(new NightcrawlerChoicePayload(NightcrawlerChoicePayload.GO, e.key(), carry));
                onClose();
            }).bounds(x, y, marks ? COL - 22 : COL, 20).build();
            go.active = e.reach();
            addRenderableWidget(go);
            if (marks) {
                addRenderableWidget(Button.builder(Component.literal("x"),
                        b -> Net.sendToServer(new NightcrawlerChoicePayload(NightcrawlerChoicePayload.FORGET, e.key(), carry)))
                        .bounds(x + COL - 20, y, 20, 20).build());
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title.copy().withStyle(s -> s.withColor(0x3FA7D6).withBold(true)), width / 2, top() - 6, 0xFFFFFF);
        int left = width / 2 - COL - 6;
        int right = width / 2 + 6;
        graphics.drawString(font, Component.translatable("screen.enhanced.nightcrawler.marks"), left, top() + 46 - 11, 0xFFD24A);
        graphics.drawString(font, Component.translatable("screen.enhanced.nightcrawler.met"), right, top() + 46 - 11, 0xFFD24A);
        if (of('m').isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.enhanced.nightcrawler.no_marks"), left, top() + 52, 0x9AA3B0);
        }
        if (of('p').isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.enhanced.nightcrawler.no_met"), right, top() + 52, 0x9AA3B0);
        }
        graphics.drawCenteredString(font, Component.translatable("screen.enhanced.nightcrawler.hint"), width / 2,
                top() + 46 + PER_COLUMN * ROW + 52, 0x9ED8FF);
    }
}
