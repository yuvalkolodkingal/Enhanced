package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.UniverseRecipe;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.network.UniverseNamePayload;
import com.kolodkingal.enhanced.network.UniverseChoicePayload;
import com.kolodkingal.enhanced.network.UniverseScreenPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The Multiverse screen (3.19): seven universes to choose from (616, 10005, 2149, the series' three What Ifs and a random
 * universe), drawn as windows on a starfield as the Space Stone's Realm Picker draws its realms, each a little picture
 * made in code: the green hills of 616, the X-Men's school under a blue sky in 10005, a red sky over the dead in 2149, a
 * giant in green gamma light, Hydra's grey city with its smoking chimneys, Ultron's ruins under red eyes, and the
 * Watcher's great eye over the random universe, in the colour of its sky. A universe the server does not allow now is
 * dimmed, with the reason on it. Choosing one (a click, or the keys 1-7) sends {@link UniverseChoicePayload}; typing a
 * name in the box under the windows and pressing Enter (3.19.1) sends {@link UniverseNamePayload}, the universe those
 * words make. The server checks again. The title says how one travels (the Darkhold's Dream Walking, the Sling Ring,
 * Reed Richards' bridge). (3.38) For Wanda and Billy the universes they made are here too, and a last window that makes a
 * new one ({@link UniverseMakerScreen}). (3.47) A pencil on a window of their own opens its rules to change them, and a button
 * beside the name's box shows all they made ({@link MyUniversesScreen}).
 */
public class UniverseScreen extends Screen {
    /** The multiverse's blue, for the frames. */
    private static final int BLUE = 0x3FA9FF;
    private static final int PALE = 0xB8E4FF;

    private final List<UniverseScreenPayload.UniverseOption> realms;
    private int hovered = -1;
    private EditBox nameBox;
    private String typed = "";
    /** (3.38) Whether the last window makes a new universe (Wanda's and Billy's own magic), and is not one there is. */
    private final boolean maker;

    private UniverseScreen(int mode, List<UniverseScreenPayload.UniverseOption> realms) {
        super(Component.translatable("screen.enhanced.multiverse.title." + (mode == 0 ? "dream" : mode == 1 ? "ring" : mode == 3 ? "chaos" : "bridge")));
        this.realms = realms;
        Minecraft mc = Minecraft.getInstance();
        this.maker = mode == UniverseTravel.CHAOS && mc.player != null && UniverseTravel.makesUniverses(mc.player);
    }

    /** The server asks for the screen with the universes it allows now. */
    public static void open(UniverseScreenPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || payload.universes().isEmpty()) {
            return;
        }
        mc.setScreen(new UniverseScreen(payload.mode(), payload.universes()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- layout ----

    private int count() {
        return Math.min(UniverseScreenPayload.MAX, realms.size()) + (maker ? 1 : 0);
    }

    /** (3.38) Whether the window makes a new universe. */
    private boolean makes(int index) {
        return maker && index == count() - 1;
    }

    private boolean allowed(int index) {
        return makes(index) || realms.get(index).allowed();
    }

    /** Room above the windows for the title, under each window for its name, between the rows, for the name box and the hint. */
    private static final int TITLE_SPACE = 24;
    private static final int LABEL_SPACE = 16;
    private static final int ROW_GAP = 6;
    private static final int HINT_SPACE = 44;
    /** (3.29.1) Two rows: four windows a row up to eight, five for nine or ten; (3.38) then a third row. */
    private int columns() {
        return count() <= 10 ? Math.max(4, (count() + 1) / 2) : (count() + 2) / 3;
    }

    private int rows() {
        return Math.max(2, (count() + columns() - 1) / columns());
    }

    private static final int GAP = 12;

    /** The windows' width: as wide as the screen allows, but low enough that both rows, names, box and hint fit. */
    private int windowWidth() {
        int byHeight = (height - TITLE_SPACE - HINT_SPACE - rows() * LABEL_SPACE - (rows() - 1) * ROW_GAP - 8) / rows() * 5 / 3;
        return Mth.clamp(Math.min((width - 24 - GAP * (columns() - 1)) / columns(), byHeight), 50, 130);
    }

    private int windowHeight() {
        return windowWidth() * 3 / 5;
    }

    private int left(int index) {
        int w = windowWidth();
        int inRow = Math.min(columns(), count() - (index / columns()) * columns());
        return (width - (inRow * w + (inRow - 1) * GAP)) / 2 + (index % columns()) * (w + GAP);
    }

    private int top(int index) {
        int row = windowHeight() + LABEL_SPACE + ROW_GAP;
        int block = TITLE_SPACE + rows() * row - ROW_GAP + HINT_SPACE;
        return Math.max(0, (height - block) / 2) + TITLE_SPACE + (index / columns()) * row;
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        // (3.38) in a universe of one's own, beside the box: whom to call into it
        Component summon = Component.translatable("screen.enhanced.summon.open");
        int button = maker && mc.player != null && MadeUniverses.inOwn(mc.player) ? font.width(summon) + 14 : 0;
        // (3.47) and the universes one made, to edit them
        Component edit = Component.translatable("screen.enhanced.my_universes.open");
        int list = maker && mc.player != null && !MadeUniverses.of(mc.player.getUUID(), true).isEmpty() ? font.width(edit) + 20 : 0;
        // (a small window has no room for both at their size: their words shrink, and the box stays wide enough to type in)
        int room = Math.max(80, width - 40 - 110);
        if (button + list > room) {
            button = button * room / (button + list);
            list = Math.min(list, room - button);
        }
        int boxWidth = Math.min(220, width - 40 - button - list);
        int boxTop = top(columns() * (rows() - 1)) + windowHeight() + LABEL_SPACE + 2;
        nameBox = new EditBox(font, (width - boxWidth - button - list) / 2, Math.min(height - 34, boxTop), boxWidth, 18,
                Component.translatable("screen.enhanced.multiverse.name"));
        nameBox.setMaxLength(UniverseNamePayload.MAX);
        // (3.47: the game does not cut a hint to its box, and it ran under the buttons beside it)
        String hint = Component.translatable("screen.enhanced.multiverse.name_hint").getString();
        if (font.width(hint) > boxWidth - 8) {
            hint = font.plainSubstrByWidth(hint, boxWidth - 8 - font.width("...")).stripTrailing() + "...";
        }
        nameBox.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        nameBox.setValue(typed);
        nameBox.setResponder(value -> typed = value);
        addRenderableWidget(nameBox);
        if (button > 0) {
            addRenderableWidget(new CreatorUi.BigButton(nameBox.getX() + boxWidth + 4, nameBox.getY(), button - 4, 18, summon, null, 0xD8A6FF,
                    SummonScreen::open));
        }
        if (list > 0) {
            addRenderableWidget(new CreatorUi.BigButton(nameBox.getX() + boxWidth + button + 4, nameBox.getY(), list - 4, 18, edit, null, 0xFFE08A,
                    MyUniversesScreen::open));
        }
    }

    /** (3.47) The side of the pencil in the corner of a window of one's own. */
    private static final int PENCIL = 13;

    /** (3.47) The universe of that window, if the player made it (and can edit it), or null. */
    @Nullable
    private MadeUniverses.Made own(int index) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!maker || makes(index) || player == null) {
            return null;
        }
        MadeUniverses.Made made = MadeUniverses.of(realms.get(index).universe(), true);
        return made != null && made.owner().equals(player.getUUID()) ? made : null;
    }

    private boolean onPencil(int index, double mouseX, double mouseY) {
        int x = left(index) + windowWidth() - PENCIL;
        int y = top(index);
        return mouseX >= x && mouseX < x + PENCIL && mouseY >= y && mouseY < y + PENCIL;
    }

    private static void pencil(GuiGraphics g, int x, int y, boolean lit) {
        g.fill(x, y, x + PENCIL, y + PENCIL, lit ? 0xFFFFE08A : 0xD0101824);
        int wood = lit ? 0xFF101824 : 0xFFFFE08A;
        for (int i = 0; i < 6; i++) {
            g.fill(x + 3 + i, y + 8 - i, x + 5 + i, y + 10 - i, i == 0 ? lit ? 0xFF7A4A10 : 0xFFFFFFFF : wood);
        }
    }

    private int at(double mouseX, double mouseY) {
        for (int i = 0; i < count(); i++) {
            int x = left(i);
            int y = top(i);
            if (mouseX >= x && mouseX < x + windowWidth() && mouseY >= y && mouseY < y + windowHeight() + 12) {
                return i;
            }
        }
        return -1;
    }

    // ---- drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float time = time(partialTick);
        g.fillGradient(0, 0, width, height, 0xF0050818, 0xF0101438);
        // The starfield: stars that stay where they are and twinkle.
        for (int i = 0; i < 160; i++) {
            int x = (int) (hash(i * 3) * width);
            int y = (int) (hash(i * 3 + 1) * height);
            float twinkle = 0.45F + 0.55F * (0.5F + 0.5F * Mth.sin(time * (0.05F + hash(i * 3 + 2) * 0.1F) + i));
            int size = hash(i * 7) > 0.92F ? 2 : 1;
            g.fill(x, y, x + size, y + size, argb(i % 9 == 0 ? PALE : 0xFFFFFF, twinkle));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        float time = time(partialTick);
        hovered = at(mouseX, mouseY);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), width / 2, Math.max(4, top(0) - 18),
                PALE);
        Component tip = null;
        for (int i = 0; i < count(); i++) {
            UniverseScreenPayload.UniverseOption realm = makes(i) ? NEW : realms.get(i);
            int x = left(i);
            int y = top(i);
            int w = windowWidth();
            int h = windowHeight();
            boolean hover = i == hovered && realm.allowed();
            int frame = hover ? 0xFFFFFFFF : realm.allowed() ? argb(BLUE, 1.0F) : 0xFF4A5060;
            g.fill(x - 2, y - 2, x + w + 2, y + h + 2, frame);
            g.enableScissor(x, y, x + w, y + h);
            if (realm == NEW) {
                newWorld(g, x, y, w, h, time);
            } else if (MadeUniverses.isNumber(realm.universe())) {
                UniversePicture.draw(g, MadeUniverses.rules(realm.universe(), true), x, y, w, h, time);
            } else {
                picture(g, realm.universe(), x, y, w, h, time);
            }
            g.disableScissor();
            if (!realm.allowed()) {
                g.fill(x, y, x + w, y + h, 0xA0101018);
            } else if (hover) {
                g.fill(x, y, x + w, y + h, 0x2050B0FF);
            }
            if (own(i) != null) {
                boolean lit = onPencil(i, mouseX, mouseY);
                pencil(g, x + w - PENCIL, y, lit);
                if (lit) {
                    tip = Component.translatable("screen.enhanced.my_universes.edit", MadeUniverses.name(realm.universe()));
                }
            }
            Component label = switch (realm.universe()) {
                case Multiverse.GAMMA -> Component.translatable("screen.enhanced.multiverse.gamma");
                case Multiverse.HYDRA -> Component.translatable("screen.enhanced.multiverse.hydra");
                case Multiverse.FANTASTIC -> Component.translatable("screen.enhanced.multiverse.fantastic");
                case Multiverse.LATVERIA -> Component.translatable("screen.enhanced.multiverse.latveria");
                case Multiverse.ULTRON -> Component.translatable("screen.enhanced.multiverse.ultron");
                case 0 -> Component.translatable("screen.enhanced.multiverse.create");
                default -> MadeUniverses.isNumber(realm.universe()) ? MadeUniverses.name(realm.universe())
                        : Component.translatable("screen.enhanced.multiverse.earth", realm.universe());
            };
            Component name = realm == NEW ? label : Component.literal((i + 1) + ". ").append(label);
            if (font.width(name) > w) {
                CreatorUi.drawFitted(g, font, name, x, y + h + 4, w, realm.allowed() ? 0xFFFFFF : 0x8890A0);
            } else {
                g.drawCenteredString(font, name, x + w / 2, y + h + 4, realm == NEW ? 0xFFE08A : realm.allowed() ? 0xFFFFFF : 0x8890A0);
            }
            if (realm != NEW && Multiverse.isWhatIf(realm.universe())) {
                List<FormattedCharSequence> what = font.split(UniverseRecipe.of(realm.universe()).title(), w + 10);
                if (!what.isEmpty()) {
                    g.drawCenteredString(font, what.get(0), x + w / 2, y + 3, 0xFFF2C0);
                }
            }
            if (!realm.allowed() && !realm.reason().isEmpty()) {
                List<FormattedCharSequence> lines = font.split(Component.translatable(realm.reason()), w - 6);
                for (int l = 0; l < Math.min(3, lines.size()); l++) {
                    g.drawCenteredString(font, lines.get(l), x + w / 2, y + h / 2 - 10 + l * 10, 0xFFD0D0);
                }
            }
        }
        g.drawCenteredString(font, Component.translatable("screen.enhanced.multiverse.hint"), width / 2,
                Math.min(height - 12, nameBox.getY() + 24), 0x8AA0C0);
        if (tip != null) {
            g.renderTooltip(font, tip, mouseX, mouseY);
        }
    }

    /** (3.38) The window of a universe that is not made yet. */
    private static final UniverseScreenPayload.UniverseOption NEW = new UniverseScreenPayload.UniverseOption(0, true, "");

    /** (3.38) A universe not made yet: chaos magic turning round a seed of light, and a plus. */
    private static void newWorld(GuiGraphics g, int x, int y, int w, int h, float time) {
        g.fillGradient(x, y, x + w, y + h, 0xFF14061E, 0xFF3A0A2A);
        int cx = x + w / 2;
        int cy = y + h / 2;
        for (int i = 0; i < 60; i++) {
            float turn = i * 0.42F + time * 0.04F;
            float out = i / 60.0F;
            int px = cx + (int) (Mth.cos(turn) * out * w * 0.45F);
            int py = cy + (int) (Mth.sin(turn) * out * h * 0.45F);
            g.fill(px, py, px + 2, py + 2, argb(i % 2 == 0 ? 0xFF3050 : 0x50A8FF, 1.0F - out * 0.7F));
        }
        int arm = h / 6;
        disc(g, cx, cy, arm + 4, argb(0xFFF0C0, 0.25F + 0.1F * Mth.sin(time * 0.1F)));
        g.fill(cx - arm, cy - 1, cx + arm + 1, cy + 2, 0xFFFFFFFF);
        g.fill(cx - 1, cy - arm, cx + 2, cy + arm + 1, 0xFFFFFFFF);
    }

    /** The universe's picture, in its window. */
    private static void picture(GuiGraphics g, int universe, int x, int y, int w, int h, float time) {
        switch (universe) {
            case Multiverse.MAIN -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF5AA8F0, 0xFFBFE4FF);
                disc(g, x + w * 3 / 4, y + h / 4, h / 8, 0xFFFFF2A8);
                for (int c = 0; c < 3; c++) {
                    int cx = x + (int) ((hash(c + 300) * w + time * 0.15F * (c + 1)) % (w + 30)) - 15;
                    ellipse(g, cx, y + h / 6 + c * h / 10, w / 10, h / 22, 0xD0FFFFFF);
                }
                hills(g, x, y, w, h, 0.62F, 0.16F, 1.3F, 0xFF4E9A3A, 0.0F);
                hills(g, x, y, w, h, 0.74F, 0.1F, 2.1F, 0xFF3C7F2C, 1.0F);
                g.fill(x, y + h * 88 / 100, x + w, y + h, 0xFF6B4A2B);
            }
            case Multiverse.XMEN -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF2E6FD0, 0xFFA8D2FF);
                hills(g, x, y, w, h, 0.72F, 0.08F, 1.6F, 0xFF3E8A34, 0.5F);
                // The school: a long house with a roof and two towers, its windows lit.
                int base = y + h * 78 / 100;
                int left = x + w / 5;
                int right = x + w * 4 / 5;
                g.fill(left, base - h / 4, right, base, 0xFF8A6A52);
                for (int r = 0; r < h / 8; r++) {
                    g.fill(left + r, base - h / 4 - r, right - r, base - h / 4 - r + 1, 0xFF4A3A44);
                }
                g.fill(left - w / 20, base - h * 2 / 5, left + w / 20, base, 0xFF7A5C48);
                g.fill(right - w / 20, base - h * 2 / 5, right + w / 20, base, 0xFF7A5C48);
                for (int wx = left + w / 20; wx < right - w / 20; wx += Math.max(4, w / 14)) {
                    float lit = 0.6F + 0.4F * Mth.sin(time * 0.05F + wx);
                    g.fill(wx, base - h / 6, wx + 2, base - h / 6 + 3, argb(0xFFE08A, lit));
                }
                // The X, in the sky.
                int cx = x + w / 2;
                int cy = y + h / 5;
                for (int d = -h / 10; d <= h / 10; d++) {
                    g.fill(cx + d - 1, cy + d, cx + d + 1, cy + d + 1, 0xFFFFD23A);
                    g.fill(cx - d - 1, cy + d, cx - d + 1, cy + d + 1, 0xFFFFD23A);
                }
                g.fill(x, base, x + w, y + h, 0xFF356E2C);
            }
            case Multiverse.ZOMBIES -> {
                g.fillGradient(x, y, x + w, y + h, 0xFF3A0A0A, 0xFF8A3A1A);
                disc(g, x + w / 4, y + h / 4, h / 9, 0xFFD8C090);
                hills(g, x, y, w, h, 0.7F, 0.1F, 1.8F, 0xFF2E2A22, 0.0F);
                // The dead walk: green heads under iron helmets, swaying.
                for (int z = 0; z < 6; z++) {
                    int zx = x + w * (8 + z * 16) / 100;
                    int sway = (int) (Mth.sin(time * 0.08F + z * 1.7F) * 2.0F);
                    int top = y + h * 62 / 100 + (z % 2) * h / 14;
                    int s = Math.max(3, w / 22);
                    g.fill(zx - s + sway, top, zx + s + sway, top + s * 2, 0xFF4F8A3A);
                    g.fill(zx - s - 1 + sway, top - 2, zx + s + 1 + sway, top + 2, 0xFF9AA0A8);
                    g.fill(zx - s + 1 + sway, top + s, zx - s + 3 + sway, top + s + 2, 0xFF1A1A1A);
                    g.fill(zx + s - 3 + sway, top + s, zx + s - 1 + sway, top + s + 2, 0xFF1A1A1A);
                    g.fill(zx - s / 2 + sway, top + s * 2, zx + s / 2 + sway, y + h, 0xFF2E5A7A);
                }
            }
            case Multiverse.GAMMA -> {
                // Green gamma light, and a giant of it stepping over the hills.
                g.fillGradient(x, y, x + w, y + h, 0xFF0E3A10, 0xFF6BE04A);
                float pulse = 0.5F + 0.5F * Mth.sin(time * 0.08F);
                disc(g, x + w * 3 / 4, y + h / 4, h / 7, argb(0xD8FF9A, 0.6F + 0.4F * pulse));
                hills(g, x, y, w, h, 0.78F, 0.08F, 1.4F, 0xFF2E6A1E, 0.3F);
                int gx = x + w / 3;
                int base = y + h * 82 / 100;
                int s = Math.max(4, h / 7);
                g.fill(gx - s, base - s * 4, gx + s, base - s * 2, 0xFF3F9A2E);        // the body
                g.fill(gx - s / 2, base - s * 5, gx + s / 2, base - s * 4, 0xFF4FB43A); // the head
                g.fill(gx - s * 2, base - s * 4, gx - s, base - s * 2 - s / 2, 0xFF3F9A2E); // the arms
                g.fill(gx + s, base - s * 4, gx + s * 2, base - s * 2 - s / 2, 0xFF3F9A2E);
                g.fill(gx - s, base - s * 2, gx - s / 4, base, 0xFF4A2E7A);            // purple trousers
                g.fill(gx + s / 4, base - s * 2, gx + s, base, 0xFF4A2E7A);
                for (int i = 0; i < 10; i++) {
                    int sx = x + (int) (hash(i + 40) * w);
                    int sy = y + (int) ((hash(i + 60) * h + time * 0.3F * (1 + i % 3)) % h);
                    g.fill(sx, sy, sx + 1, sy + 1, 0xFFC8FF9A);
                }
            }
            case Multiverse.FANTASTIC -> {
                // (3.26) Earth-828: a city of the future at sunset, white towers with saucers, the Baxter Building, a flying car.
                g.fillGradient(x, y, x + w, y + h, 0xFF4FA8E8, 0xFFFFD9A8);
                int base = y + h * 86 / 100;
                for (int b = 0; b < 6; b++) {
                    int bx = x + w * (5 + b * 17) / 100;
                    int bh = (int) (h * (0.3F + hash(b + 520) * 0.3F));
                    g.fill(bx, base - bh, bx + w / 14, base, 0xFFEFF4F8);
                    g.fill(bx - w / 40, base - bh - 2, bx + w / 14 + w / 40, base - bh + 1, 0xFFDDE8F0);
                    g.fill(bx + 1, base - bh + 3, bx + w / 14 - 1, base - bh + 5, 0xFF7FC8F0);
                }
                int cx = x + w / 2;
                g.fill(cx - w / 10, y + h / 6, cx + w / 10, base, 0xFFF4F6F8);
                g.fill(cx - w / 10 + 2, y + h / 6 + 4, cx + w / 10 - 2, base, 0xFF2A4C8A);
                g.fill(cx - w / 10, y + h / 6 - h / 10, cx - w / 10 + 2, y + h / 6, 0xFFF4F6F8);
                g.fill(cx + w / 10 - 2, y + h / 6 - h / 10, cx + w / 10, y + h / 6, 0xFFF4F6F8);
                disc(g, cx, y + h / 4 + 2, Math.max(3, h / 14), 0xFFFFFFFF);
                disc(g, cx, y + h / 4 + 2, Math.max(2, h / 14 - 1), 0xFF2E6FD8);
                int carX = x + (int) ((time * 0.6F) % (w + 20)) - 10;
                int carY = y + h / 3;
                ellipse(g, carX, carY, Math.max(4, w / 16), 2, 0xFFE0745E);
                ellipse(g, carX, carY - 2, Math.max(2, w / 32), 2, 0xC0BFEFFF);
                g.fill(x, base, x + w, y + h, 0xFFD8DEE4);
            }
            case Multiverse.LATVERIA -> {
                // (3.29) Latveria: a grey snowy sky, white mountains, steep roofs of a little town under snow and Castle
                // Doom over them: a black monolith, its top slanting, a green slit down it and the glowing mask, snow falling.
                g.fillGradient(x, y, x + w, y + h, 0xFF6F7A86, 0xFFC4CCD4);
                int base = y + h * 84 / 100;
                for (int m = 0; m < 5; m++) {
                    int mx = x + w * (m * 24 + 4) / 100;
                    int mh = (int) (h * (0.3F + hash(m + 290) * 0.25F));
                    for (int r = 0; r < mh; r++) {
                        int half = (mh - r) * w / (h * 3) + 1;
                        g.fill(mx - half, base - r - 1, mx + half, base - r, r > mh * 2 / 3 ? 0xFFF4F7FA : 0xFF8B95A2);
                    }
                }
                int cx = x + w / 2;
                int tw = Math.max(5, w / 9);
                int top = y + h / 8;
                // the monolith: its top slants down outwards from the slit, each half a little lower to the east
                for (int c = -tw; c <= tw; c++) {
                    int drop = Math.abs(c) * h / (tw * 14) + (c > 0 ? 1 : 0);
                    g.fill(cx + c, top + drop, cx + c + 1, base, Math.abs(c) == tw ? 0xFF2A2C34 : 0xFF15161C);
                }
                float glow = 0.75F + 0.25F * (float) Math.sin(time * 0.08F);
                int green = 0xFF000000 | (int) (110 * glow) << 16 | (int) (255 * glow) << 8 | (int) (110 * glow);
                // the green slit from the top down to the door, the round emblem across it
                g.fill(cx, top + 1, cx + 1, base - h / 14, green);
                int ey = top + (base - top) / 3;
                int er = Math.max(2, tw * 2 / 3);
                disc(g, cx, ey, er, green);
                disc(g, cx, ey, Math.max(1, er - 1), 0xFF0C0D10);
                g.fill(cx - er / 2, ey - 1, cx + er / 2 + 1, ey, green);
                g.fill(cx, ey, cx + 1, ey + er / 2 + 1, green);
                g.fill(cx - 1, base - h / 14, cx + 2, base, green);
                // the four statues on the stepped plaza
                for (int st = -2; st <= 2; st++) {
                    if (st != 0) {
                        int sx = cx + st * (tw + 3) / 2 + (st > 0 ? tw / 2 : -tw / 2);
                        g.fill(sx - 1, base - h / 9, sx + 1, base, 0xFF3A3D46);
                    }
                }
                for (int b = 0; b < 7; b++) {
                    int bx = x + w * (b * 14 + 3) / 100;
                    if (Math.abs(bx + w / 20 - cx) < tw + 2) {
                        continue;
                    }
                    int bh = h / 8 + (int) (hash(b + 77) * h / 10);
                    g.fill(bx, base - bh, bx + w / 10, base, (b & 1) == 0 ? 0xFFD9CDB8 : 0xFF8A7A6A);
                    for (int r = 0; r < w / 20 + 1; r++) {
                        g.fill(bx + r, base - bh - r - 1, bx + w / 10 - r, base - bh - r, r > w / 40 ? 0xFFF4F7FA : 0xFF6E3A32);
                    }
                }
                g.fill(x, base, x + w, y + h, 0xFFE9EEF2);
                for (int s = 0; s < 26; s++) {
                    int sx = x + (int) (hash(s + 900) * w);
                    int sy = y + (int) ((hash(s + 950) * h + time * (0.3F + hash(s + 990) * 0.4F)) % h);
                    g.fill(sx, sy, sx + 1, sy + 1, 0xE0FFFFFF);
                }
            }
            case Multiverse.HYDRA -> {
                // A grey city under smog: blocks of flats with red stripes, chimneys smoking, the black Citadel.
                g.fillGradient(x, y, x + w, y + h, 0xFF4A4642, 0xFF8A8278);
                int base = y + h * 86 / 100;
                for (int b = 0; b < 7; b++) {
                    int bx = x + b * w / 7;
                    int bh = (int) (h * (0.25F + hash(b + 120) * 0.35F));
                    g.fill(bx + 1, base - bh, bx + w / 7 - 1, base, 0xFF6E6C6A);
                    g.fill(bx + w / 14 - 1, base - bh, bx + w / 14 + 1, base, 0xFFB02020);
                }
                int cx = x + w / 2;
                g.fill(cx - w / 12, y + h / 8, cx + w / 12, base, 0xFF141416);
                g.fill(cx - 1, y + h / 8, cx + 1, base, 0xFFC0141E);
                for (int c = 0; c < 2; c++) {
                    int sx = x + w * (15 + c * 65) / 100;
                    g.fill(sx, base - h / 2, sx + 3, base, 0xFF7A3A2A);
                    for (int puff = 0; puff < 4; puff++) {
                        float t = (time * 0.04F + puff * 0.25F + c * 0.5F) % 1.0F;
                        ellipse(g, sx + 1 + (int) (t * 8), base - h / 2 - (int) (t * h / 3), 2 + (int) (t * 4), 1 + (int) (t * 2),
                                argb(0x3A3836, 0.7F * (1.0F - t)));
                    }
                }
                g.fill(x, base, x + w, y + h, 0xFF202022);
            }
            case Multiverse.ULTRON -> {
                // A dead city under a red sky, and Ultron's eyes in the dark.
                g.fillGradient(x, y, x + w, y + h, 0xFF1A0606, 0xFF5A1A12);
                int base = y + h * 86 / 100;
                for (int b = 0; b < 8; b++) {
                    int bx = x + b * w / 8;
                    int bh = (int) (h * (0.15F + hash(b + 220) * 0.4F));
                    for (int col = bx + 1; col < bx + w / 8 - 1; col++) {
                        int jag = (int) (hash(col * 7 + b) * h * 0.08F);
                        g.fill(col, base - bh + jag, col + 1, base, 0xFF2A2626);
                    }
                }
                for (int e = 0; e < 4; e++) {
                    int ex = x + (int) ((hash(e + 300) * w + time * 0.2F * (e + 1)) % w);
                    int ey = y + h / 6 + (int) (hash(e + 310) * h / 3) + (int) (Mth.sin(time * 0.1F + e) * 2);
                    float glow = 0.6F + 0.4F * Mth.sin(time * 0.2F + e);
                    g.fill(ex, ey, ex + 2, ey + 1, argb(0xFF2A1A, glow));
                    g.fill(ex + 3, ey, ex + 5, ey + 1, argb(0xFF2A1A, glow));
                }
                g.fill(x, base, x + w, y + h, 0xFF141010);
            }
            default -> {
                // The Watcher's eye over the infinite multiverse, in the colour of the universe's sky.
                int sky = UniverseRecipe.of(universe).fog();
                g.fillGradient(x, y, x + w, y + h, 0xFF0A0420, sky < 0 ? 0xFF2A1050 : 0xFF000000 | darker(sky));
                for (int i = 0; i < 40; i++) {
                    int sx = x + (int) (hash(i + universe % 1000 + 700) * w);
                    int sy = y + (int) (hash(i + universe % 1000 + 800) * h);
                    g.fill(sx, sy, sx + 1, sy + 1, argb(0xE0D0FF, 0.4F + 0.6F * hash(i + 900)));
                }
                int cx = x + w / 2;
                int cy = y + h / 2 + 4;
                for (int ring = 3; ring >= 1; ring--) {
                    float pulse = 0.5F + 0.5F * Mth.sin(time * 0.1F + ring);
                    ellipse(g, cx, cy, w * ring / 9, h * ring / 14, argb(ring == 1 ? 0xFFFFFF : 0x9A70FF, 0.25F + 0.2F * pulse));
                }
                ellipse(g, cx, cy, w / 5, h / 9, 0xFFF4EEFF);
                disc(g, cx, cy, h / 12, 0xFF6A3AC8);
                disc(g, cx, cy, h / 24, 0xFF100820);
            }
        }
    }

    /** A row of rolling hills up from {@code level} (a fraction of the height), {@code swing} high (below: hanging). */
    private static void hills(GuiGraphics g, int x, int y, int w, int h, float level, float swing, float waves,
                              int color, float phase) {
        for (int i = 0; i < w; i++) {
            float t = (float) i / w;
            int top = y + (int) (h * (level - swing * 0.5F * (1.0F + Mth.sin(t * waves * Mth.TWO_PI + phase))));
            if (swing < 0.0F) {
                g.fill(x + i, y, x + i + 1, top, color);
            } else {
                g.fill(x + i, top, x + i + 1, y + h, color);
            }
        }
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private static void ellipse(GuiGraphics g, int cx, int cy, int rx, int ry, int color) {
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) (rx * Math.sqrt(1.0 - (double) dy * dy / Math.max(1, ry * ry)));
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (nameBox != null && nameBox.isMouseOver(mouseX, mouseY)) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int index = at(mouseX, mouseY);
        MadeUniverses.Made own = button == 0 && index >= 0 && onPencil(index, mouseX, mouseY) ? own(index) : null;
        if (own != null) {
            UniverseMakerScreen.edit(own);
            return true;
        }
        if (button == 0 && index >= 0 && allowed(index)) {
            choose(index);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (nameBox != null && nameBox.isFocused()) {
            if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !typed.isBlank()) {
                travelTo(typed.trim());
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }
        // 1-7 choose a universe from the keyboard.
        int index = key - GLFW.GLFW_KEY_1;
        if (index >= 0 && index < Math.min(9, count()) && allowed(index)) {
            choose(index);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** The typed name: the universe those words make. */
    private void travelTo(String words) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SPACE_STONE.get(), 0.8F, 0.5F));
        Net.sendToServer(new UniverseNamePayload(words));
        onClose();
    }

    private void choose(int index) {
        Minecraft mc = Minecraft.getInstance();
        if (makes(index)) {
            UniverseMakerScreen.open();
            return;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SPACE_STONE.get(), 0.8F, 0.6F));
        Net.sendToServer(new UniverseChoicePayload(index));
        onClose();
    }

    // ---- helpers ----

    private static float time(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null ? mc.level.getGameTime() + partialTick : 0.0F;
    }

    /** A steady pseudo-random number in [0, 1) for {@code i}: the stars stay where they are. */
    private static float hash(int i) {
        int h = i * 0x27D4EB2D;
        h ^= h >>> 15;
        h *= 0x165667B1;
        h ^= h >>> 13;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static int darker(int rgb) {
        return (((rgb >> 16) & 0xFF) * 3 / 5 << 16) | (((rgb >> 8) & 0xFF) * 3 / 5 << 8) | ((rgb & 0xFF) * 3 / 5);
    }

    private static int argb(int rgb, float alpha) {
        return ((int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255) << 24) | (rgb & 0xFFFFFF);
    }
}
