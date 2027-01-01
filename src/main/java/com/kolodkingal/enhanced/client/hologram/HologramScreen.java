package com.kolodkingal.enhanced.client.hologram;

import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.client.custom.HeroFiles;
import com.kolodkingal.enhanced.client.custom.PreviewPuppet;
import com.kolodkingal.enhanced.client.render.HologramPuppets;
import com.kolodkingal.enhanced.hologram.HologramLooks;
import com.kolodkingal.enhanced.hologram.HologramShow;
import com.kolodkingal.enhanced.hologram.HologramSymbols;
import com.kolodkingal.enhanced.hologram.PixelPicture;
import com.kolodkingal.enhanced.ironman.IronSuits;
import com.kolodkingal.enhanced.network.HologramPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The menu of a hologram (3.46), for every player who clicks one: which hero and in which look or suit, or a ready-made
 * symbol and its colour, or a symbol of one's own (an SVG drawing turned into pixels, painted here, or taken from a banner),
 * and how big. What is chosen shows at once, here at the side and in the world.
 */
public final class HologramScreen extends Screen {
    private enum Tab {
        HEROES, SYMBOLS, MINE
    }

    /** What the page of one's own symbol shows. */
    private enum Mine {
        PAINT, FILES, BANNERS
    }

    private static final int TOP = 26;
    private static final int GAP = 3;
    private static final int FOOTER = 28;
    private static final int[] DETAILS = {16, 32, 48, 64};
    private static final int ERASER = -1;
    private static final int COLOR = 0x6FD0FF;
    /** A size of the slider is this many hundredths. */
    private static final int STEP = 5;
    /** The least ticks between two changes sent. */
    private static final int PACE = 4;

    private final BlockPos pos;
    private HologramShow show;
    private Tab tab;
    private final List<HologramLooks.Hero> heroes = HologramLooks.heroes();
    private HologramLooks.Hero hero;
    private final Grid heroGrid = new Grid();
    private final Grid lookGrid = new Grid();
    private final Grid symbolGrid = new Grid();
    private final Grid fileGrid = new Grid();
    private List<Grid> grids = List.of();

    private Mine mine = Mine.PAINT;
    private int detail = 32;
    private int[] canvas = new int[32 * 32];
    private int brush = 0xFFFFFF;
    /** The drawing the canvas holds, as long as nothing was painted on it: turned into pixels again for another detail. */
    @Nullable
    private byte[] source;
    /** The same drawing as it is (3.47), and whether the hologram shows it so, or in pixels. */
    @Nullable
    private PixelPicture.Raw drawn;
    private boolean sharp;
    private int canvasX;
    private int canvasY;
    private int canvasSide;
    private int lastX = -1;
    private int lastY = -1;
    private Component note = Component.empty();

    @Nullable
    private PreviewPuppet puppet;
    private String puppetLook = "";
    private boolean changed;
    private int clock;
    private int sent = -PACE;

    public static void open(BlockPos pos, HologramShow show) {
        Minecraft.getInstance().setScreen(new HologramScreen(pos, show));
    }

    public HologramScreen(BlockPos pos, HologramShow show) {
        super(Component.translatable("screen.enhanced.hologram.title"));
        this.pos = pos;
        this.show = show;
        tab = show.isPicture() ? Tab.MINE : show.symbol() != null ? Tab.SYMBOLS : Tab.HEROES;
        hero = heroes.get(0);
        for (HologramLooks.Hero h : heroes) {
            if (h.looks().stream().anyMatch(l -> l.ref().equals(show.shown()))) {
                hero = h;
            }
        }
        if (show.isPicture()) {
            PixelPicture picture = show.picture();
            if (picture.sharp()) {
                sharp = true;
                drawn = picture.raw();
                picture = inPixels(detail);
            }
            int longer = Math.max(picture.width(), picture.height());
            detail = Arrays.stream(DETAILS).filter(d -> d >= longer).findFirst().orElse(PixelPicture.MAX_SIDE);
            canvas = picture.centered(detail).argb();
        }
    }

    // ---- the layout ----

    private int previewWidth() {
        return Mth.clamp(width * 28 / 100, 84, 170);
    }

    private int left() {
        return 6 + previewWidth() + 6;
    }

    private int right() {
        return width - 6;
    }

    private int bottom() {
        return height - FOOTER;
    }

    /** A page of buttons in rows that the mouse wheel moves. */
    private final class Grid {
        private int x;
        private int y;
        private int w;
        private int h;
        private int scroll;
        private int rows;
        private int seen;

        private void lay(int x, int y, int w, int h, int cellW, int cellH, int count, Cell cell) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            int room = w - 6;
            int cols = Math.max(1, (room + GAP) / (cellW + GAP));
            int wide = cellW < 40 ? cellW : (room + GAP) / cols - GAP;
            rows = (count + cols - 1) / cols;
            seen = Math.max(1, (h + GAP) / (cellH + GAP));
            scroll = Mth.clamp(scroll, 0, Math.max(0, rows - seen));
            for (int i = scroll * cols; i < Math.min(count, (scroll + seen) * cols); i++) {
                addRenderableWidget(cell.at(i, x + i % cols * (wide + GAP), y + (i / cols - scroll) * (cellH + GAP), wide));
            }
        }

        private boolean wheel(double mouseX, double mouseY, double by) {
            if (mouseX < x || mouseX > x + w || mouseY < y || mouseY > y + h || rows <= seen) {
                return false;
            }
            int next = Mth.clamp(scroll - (int) Math.signum(by), 0, rows - seen);
            if (next != scroll) {
                scroll = next;
                rebuildWidgets();
            }
            return true;
        }

        private void bar(GuiGraphics g) {
            if (rows <= seen) {
                return;
            }
            int tall = seen * h / rows;
            int at = y + scroll * (h - tall) / (rows - seen);
            g.fill(x + w - 3, y, x + w - 1, y + h, 0x60FFFFFF);
            g.fill(x + w - 3, at, x + w - 1, at + tall, 0xFF000000 | COLOR);
        }
    }

    private interface Cell {
        AbstractWidget at(int index, int x, int y, int w);
    }

    @Override
    protected void init() {
        grids = List.of();
        int tabW = Math.min(110, (width - 12 - 2 * GAP) / 3);
        int tabX = (width - 3 * tabW - 2 * GAP) / 2;
        for (Tab t : Tab.values()) {
            addRenderableWidget(new CreatorUi.BigButton(tabX + t.ordinal() * (tabW + GAP), 4, tabW, 18,
                    Component.translatable("screen.enhanced.hologram.tab." + t.name().toLowerCase(java.util.Locale.ROOT)), null, COLOR, () -> {
                        tab = t;
                        mine = Mine.PAINT;
                        note = Component.empty();
                        rebuildWidgets();
                    }).selected(t == tab));
        }
        switch (tab) {
            case HEROES -> heroes();
            case SYMBOLS -> symbols();
            case MINE -> mine();
        }
        addRenderableWidget(new CreatorUi.IntSlider(6, height - 24, width - 12 - 76, 20, HologramShow.MIN_SIZE / STEP, HologramShow.MAX_SIZE / STEP,
                show.size() / STEP, v -> Component.translatable("screen.enhanced.hologram.size", v * STEP), v -> set(show.withSize(v * STEP))));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(width - 6 - 70, height - 24, 70, 20).build());
        dress();
    }

    private void heroes() {
        int x = left();
        int w = right() - x;
        int room = bottom() - TOP;
        int upper = room * 55 / 100;
        heroGrid.lay(x, TOP, w, upper, 96, 20, heroes.size(), (i, cx, cy, cw) -> {
            HologramLooks.Hero h = heroes.get(i);
            return new CreatorUi.BigButton(cx, cy, cw, 20, h.name(), null, h.color(), () -> {
                hero = h;
                lookGrid.scroll = 0;
                set(show.withShown(h.looks().get(0).ref()));
                rebuildWidgets();
            }).face(face(h)).selected(h == hero);
        });
        List<HologramLooks.Look> looks = hero.looks();
        lookGrid.lay(x, TOP + upper + 14, w, room - upper - 14, 96, 20, looks.size(), (i, cx, cy, cw) -> {
            HologramLooks.Look look = looks.get(i);
            CreatorUi.BigButton button = new CreatorUi.BigButton(cx, cy, cw, 20, look.name(), null, look.color(), () -> {
                set(show.withShown(look.ref()));
                rebuildWidgets();
            }).selected(look.ref().equals(show.shown()));
            return look.suit() != null ? button.icon(new ItemStack(IronSuits.item(look.suit()))) : button.face(look.skin());
        });
        grids = List.of(heroGrid, lookGrid);
    }

    /** The face on a hero's button: of their first look that is a skin. */
    @Nullable
    private static net.minecraft.resources.ResourceLocation face(HologramLooks.Hero hero) {
        for (HologramLooks.Look look : hero.looks()) {
            if (look.skin() != null) {
                return look.skin();
            }
        }
        return null;
    }

    private void symbols() {
        int x = left();
        int w = right() - x;
        int colors = swatches(x, bottom() - 13, w, null);
        symbolGrid.lay(x, TOP, w, bottom() - TOP - colors - 14, 30, 30, HologramSymbols.ALL.size(), (i, cx, cy, cw) -> {
            String id = HologramSymbols.ALL.get(i);
            Tile tile = new Tile(cx, cy, 30, HologramPictures.symbol(id), HologramSymbols.name(id), id.equals(show.symbol()), () -> {
                set(show.withShown(HologramShow.SYMBOL + id));
                rebuildWidgets();
            });
            tile.setTooltip(Tooltip.create(HologramSymbols.name(id)));
            return tile;
        });
        grids = List.of(symbolGrid);
    }

    /**
     * A row of colours over {@code y}: the brush's (with the eraser first), or the symbol's (its own colours first). Returns
     * how high it is.
     */
    private int swatches(int x, int y, int w, @Nullable Component erase) {
        int size = Mth.clamp((w - 30) / 16 - 1, 8, 14);
        int first = w - 16 * (size + 1);
        Component name = erase != null ? erase : Component.translatable("screen.enhanced.hologram.own_colors");
        boolean own = erase != null ? brush == ERASER : show.tint() < 0;
        AbstractWidget none = new CreatorUi.BigButton(x, y, Math.min(first - 3, 70), size, name, null, 0xFFFFFF, () -> {
            if (erase != null) {
                brush = ERASER;
            } else {
                set(show.withTint(-1));
            }
            rebuildWidgets();
        }).selected(own);
        none.setTooltip(Tooltip.create(name));
        addRenderableWidget(none);
        int i = 0;
        for (DyeColor dye : DyeColor.values()) {
            int rgb = dye.getTextureDiffuseColor() & 0xFFFFFF;
            addRenderableWidget(new CreatorUi.Swatch(x + first + i++ * (size + 1), y, size, rgb, c -> {
                if (erase != null) {
                    brush = c;
                } else {
                    set(show.withTint(c));
                }
                rebuildWidgets();
            }, () -> erase != null ? brush : show.tint()));
        }
        return size;
    }

    private void mine() {
        int x = left();
        int w = right() - x;
        if (mine != Mine.PAINT) {
            canvasSide = 0;
            list(x, w);
            return;
        }
        int tools = Math.min(96, w - 100);
        int most = Math.min(w - tools - 6, bottom() - TOP - 14 - 20 - 14);
        canvasSide = sharp ? Math.max(64, most / 8 * 8) : Math.max(detail, most / detail * detail);
        canvasX = x + 1;
        canvasY = TOP + 1;
        int tx = x + canvasSide + 8;
        int tw = Math.min(140, right() - tx);
        int y = TOP;
        y = tool(tx, y, tw, "load", () -> {
            mine = Mine.FILES;
            rebuildWidgets();
        });
        y = tool(tx, y, tw, "paste", this::paste);
        y = tool(tx, y, tw, "banner", () -> {
            mine = Mine.BANNERS;
            rebuildWidgets();
        });
        if (drawn != null) {
            Component is = Component.translatable(sharp ? "options.off" : "options.on");
            CreatorUi.BigButton pixelated = new CreatorUi.BigButton(tx, y, tw, 18, Component.translatable("screen.enhanced.hologram.pixelated", is), null,
                    COLOR, () -> {
                        sharp = !sharp;
                        show = show.withTint(-1);
                        painted();
                        note = Component.empty();
                        rebuildWidgets();
                    });
            pixelated.setTooltip(Tooltip.create(Component.translatable("screen.enhanced.hologram.pixelated.tooltip")));
            addRenderableWidget(pixelated);
            y += 18 + GAP;
        }
        if (!sharp) {
            addRenderableWidget(new CreatorUi.BigButton(tx, y, tw, 18, Component.translatable("screen.enhanced.hologram.detail", detail), null, COLOR, () -> {
                int i = 0;
                while (i < DETAILS.length - 1 && DETAILS[i] != detail) {
                    i++;
                }
                detail(DETAILS[(i + 1) % DETAILS.length]);
                rebuildWidgets();
            }));
            y += 18 + GAP;
        }
        tool(tx, y, tw, "clear", () -> {
            Arrays.fill(canvas, 0);
            noDrawing();
            rebuildWidgets();
        });
        int row = canvasY + canvasSide + 4;
        if (sharp) {
            swatches(x, row, w, null);
            return;
        }
        int size = swatches(x, row, w, Component.translatable("screen.enhanced.hologram.eraser"));
        int[] now = CreatorUi.hueBright(brush == ERASER ? 0xFF0000 : brush);
        int half = (w - GAP) / 2;
        addRenderableWidget(new CreatorUi.IntSlider(x, row + size + GAP, half, 16, 0, 359, now[0],
                v -> Component.translatable("screen.enhanced.hologram.color"), v -> brush = CreatorUi.hsv(v, Math.max(20, hueOf()[1]))));
        addRenderableWidget(new CreatorUi.IntSlider(x + half + GAP, row + size + GAP, w - half - GAP, 16, 0, 100, now[1],
                v -> Component.translatable("screen.enhanced.hologram.bright"), v -> brush = CreatorUi.hsv(hueOf()[0], v)));
    }

    private int[] hueOf() {
        return CreatorUi.hueBright(brush == ERASER ? 0xFF0000 : brush);
    }

    private int tool(int x, int y, int w, String id, Runnable action) {
        CreatorUi.BigButton button = new CreatorUi.BigButton(x, y, w, 18, Component.translatable("screen.enhanced.hologram." + id), null, COLOR, action);
        button.setTooltip(Tooltip.create(Component.translatable("screen.enhanced.hologram." + id + ".tooltip")));
        addRenderableWidget(button);
        return y + 18 + GAP;
    }

    /** The drawings in the folder, or the banners the player carries. */
    private void list(int x, int w) {
        int half = (w - GAP) / 2;
        addRenderableWidget(new CreatorUi.BigButton(x, TOP, mine == Mine.FILES ? 50 : half, 18, Component.translatable("gui.back"), null, 0xFFFFFF, this::paint));
        if (mine == Mine.FILES) {
            int each = HologramFiles.DIALOG ? (w - 53 - GAP) / 2 : w - 53;
            addRenderableWidget(new CreatorUi.BigButton(x + 53, TOP, each, 18, Component.translatable("screen.enhanced.hologram.folder"), null, COLOR,
                    () -> HeroFiles.open(HologramFiles.dir())));
            if (HologramFiles.DIALOG) {
                addRenderableWidget(new CreatorUi.BigButton(x + 53 + each + GAP, TOP, each, 18, Component.translatable("screen.enhanced.hologram.choose"), null,
                        COLOR, () -> HologramFiles.pick(Component.translatable("screen.enhanced.hologram.load").getString())
                                .thenAccept(CreatorUi.onRenderThread(file -> file.ifPresent(this::load)))));
            }
            List<Path> files = HologramFiles.files();
            fileGrid.lay(x, TOP + 22, w, bottom() - TOP - 22 - 24, 96, 18, files.size(), (i, cx, cy, cw) -> {
                Path file = files.get(i);
                return new CreatorUi.BigButton(cx, cy, cw, 18, Component.literal(file.getFileName().toString()), null, 0xFFFFFF, () -> load(file));
            });
        } else {
            List<ItemStack> banners = new ArrayList<>();
            var inventory = Minecraft.getInstance().player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (HologramFiles.isBanner(stack) && banners.stream().noneMatch(b -> ItemStack.isSameItemSameComponents(b, stack))) {
                    banners.add(stack);
                }
            }
            fileGrid.lay(x, TOP + 22, w, bottom() - TOP - 22 - 24, 96, 20, banners.size(), (i, cx, cy, cw) -> {
                ItemStack banner = banners.get(i);
                return new CreatorUi.BigButton(cx, cy, cw, 20, banner.getHoverName(), null, 0xFFFFFF, () -> {
                    PixelPicture picture = HologramFiles.banner(banner);
                    if (picture != null) {
                        noDrawing();
                        detail = 48;
                        put(picture);
                        paint();
                    }
                }).icon(banner);
            });
            if (banners.isEmpty()) {
                note = Component.translatable("screen.enhanced.hologram.no_banner");
            }
        }
        grids = List.of(fileGrid);
    }

    private void paint() {
        mine = Mine.PAINT;
        note = Component.empty();
        rebuildWidgets();
    }

    // ---- one's own symbol ----

    /** The canvas holds this picture, in its middle. */
    private void put(PixelPicture picture) {
        canvas = picture.centered(detail).argb();
        show = show.withTint(-1);
        painted();
    }

    /** What the canvas holds is no drawing (any more). */
    private void noDrawing() {
        source = null;
        drawn = null;
        sharp = false;
    }

    /** The drawing in so many pixels a side, or null if there is none. */
    @Nullable
    private PixelPicture inPixels(int side) {
        if (source != null) {
            return HologramFiles.pixels(source, side);
        }
        if (drawn == null) {
            return null;
        }
        PixelPicture.Raw small = drawn.pixelated(side);
        return PixelPicture.of(small.width(), small.height(), small.argb());
    }

    private void painted() {
        PixelPicture whole = sharp && drawn != null ? PixelPicture.sharp(drawn) : null;
        if (whole != null) {
            set(show.withPicture(whole));
            return;
        }
        PixelPicture picture = PixelPicture.of(detail, detail, canvas).cropped();
        if (!picture.isEmpty()) {
            set(show.withPicture(picture));
        }
    }

    private void load(Path file) {
        load(HologramFiles.read(file), file.getFileName().toString());
    }

    private void load(@Nullable byte[] file, String name) {
        PixelPicture picture = file == null ? null : HologramFiles.pixels(file, detail);
        PixelPicture.Raw raw = picture == null ? null : HologramFiles.sharp(file);
        tab = Tab.MINE;
        mine = Mine.PAINT;
        if (picture == null) {
            note = Component.translatable("screen.enhanced.hologram.bad_file", name).withStyle(s -> s.withColor(0xFF6060));
        } else {
            source = file;
            drawn = raw;
            // (a small PNG is pixels already)
            sharp = raw != null && (!HologramFiles.isPng(file) || raw.longer() > PixelPicture.MAX_SIDE);
            put(picture);
            note = Component.translatable(sharp ? "screen.enhanced.hologram.loaded_sharp" : "screen.enhanced.hologram.loaded", name).withStyle(s -> s.withColor(0x80FF80));
        }
        rebuildWidgets();
    }

    private void paste() {
        String text = Minecraft.getInstance().keyboardHandler.getClipboard();
        if (text == null || !text.contains("<svg")) {
            note = Component.translatable("screen.enhanced.hologram.bad_paste").withStyle(s -> s.withColor(0xFF6060));
            return;
        }
        load(text.getBytes(StandardCharsets.UTF_8), "SVG");
    }

    /** More or fewer pixels: of the drawing itself while it is untouched, else of what is on the canvas. */
    private void detail(int side) {
        PixelPicture again = inPixels(side);
        int[] old = canvas;
        int from = detail;
        detail = side;
        if (again != null) {
            canvas = again.centered(side).argb();
        } else {
            canvas = new int[side * side];
            for (int i = 0; i < canvas.length; i++) {
                canvas[i] = old[(2 * (i / side) + 1) * from / (2 * side) * from + (2 * (i % side) + 1) * from / (2 * side)];
            }
        }
        if (tab == Tab.MINE && !PixelPicture.of(side, side, canvas).isEmpty()) {
            painted();
        }
    }

    private boolean stroke(double mouseX, double mouseY, int button, boolean first) {
        if (tab != Tab.MINE || mine != Mine.PAINT || sharp || button > 1 || canvasSide == 0) {
            return false;
        }
        int px = canvasSide / detail;
        int x = Mth.floor((mouseX - canvasX) / px);
        int y = Mth.floor((mouseY - canvasY) / px);
        boolean inside = x >= 0 && y >= 0 && x < detail && y < detail;
        if (first && !inside || !first && lastX == Integer.MIN_VALUE) {
            lastX = Integer.MIN_VALUE;
            return false;
        }
        int fromX = first ? x : lastX;
        int fromY = first ? y : lastY;
        int steps = Math.max(1, Math.max(Math.abs(x - fromX), Math.abs(y - fromY)));
        int color = button == 1 || brush == ERASER ? 0 : 0xFF000000 | brush;
        for (int i = 0; i <= steps; i++) {
            int cx = fromX + Math.round((float) (x - fromX) * i / steps);
            int cy = fromY + Math.round((float) (y - fromY) * i / steps);
            if (cx >= 0 && cy >= 0 && cx < detail && cy < detail) {
                canvas[cy * detail + cx] = color;
            }
        }
        lastX = x;
        lastY = y;
        boolean was = drawn != null;
        noDrawing();
        painted();
        if (was) {
            rebuildWidgets(); // (nothing to show as it was any more)
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (stroke(mouseX, mouseY, button, true)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (stroke(mouseX, mouseY, button, false)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (Grid grid : grids) {
            if (grid.wheel(mouseX, mouseY, scrollY)) {
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_V && Screen.hasControlDown()) {
            tab = Tab.MINE;
            mine = Mine.PAINT;
            paste();
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onFilesDrop(List<Path> dropped) {
        for (Path file : dropped) {
            if (HologramFiles.fits(file)) {
                load(file);
                return;
            }
        }
        if (!dropped.isEmpty()) {
            load(null, dropped.get(0).getFileName().toString());
        }
    }

    // ---- what is chosen ----

    private void set(HologramShow next) {
        show = next;
        changed = true;
    }

    private void send() {
        if (changed) {
            changed = false;
            sent = clock;
            Net.sendToServer(new HologramPayload(pos, show));
        }
    }

    @Override
    public void tick() {
        clock++;
        if (minecraft.level == null || !minecraft.level.getBlockState(pos).is(ModBlocks.HOLOGRAM_MAKER.get())) {
            changed = false;
            onClose();
            return;
        }
        if (clock - sent >= PACE) {
            send();
        }
        dress();
        if (puppet != null) {
            puppet.tickPreview();
        }
    }

    @Override
    public void removed() {
        send();
        if (puppet != null) {
            puppet.release();
            puppet = null;
        }
        puppetLook = "";
        super.removed();
    }

    /** The puppet at the side wears the look chosen. */
    private void dress() {
        HologramLooks.Look look = show.look();
        String ref = look == null ? "" : look.ref();
        if (ref.equals(puppetLook)) {
            return;
        }
        puppetLook = ref;
        if (puppet != null) {
            puppet.release();
            puppet = null;
        }
        if (look != null && !PreviewPuppet.broken()) {
            puppet = HologramPuppets.wearing(look);
        }
    }

    // ---- drawing ----

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // (no blur: the hologram itself stays in view)
        g.fill(0, 0, width, TOP - 2, 0xB0060D18);
        g.fill(left() - 3, TOP - 2, width, bottom() + 2, 0xB0060D18);
        g.fill(0, bottom() + 2, width, height, 0xB0060D18);
        g.fillGradient(4, TOP, 6 + previewWidth(), bottom(), 0xD0081420, 0xD00C2C44);
        g.renderOutline(4, TOP, previewWidth() + 2, bottom() - TOP, 0xFF000000 | COLOR);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        for (Grid grid : grids) {
            grid.bar(g);
        }
        int x = left();
        int w = right() - x;
        if (tab == Tab.HEROES) {
            CreatorUi.drawFitted(g, font, Component.translatable("screen.enhanced.hologram.looks", hero.name()), x, lookGrid.y - 11, w, 0xFFFFFFFF);
        } else if (tab == Tab.MINE) {
            if (mine == Mine.PAINT) {
                canvas(g, mouseX, mouseY);
            } else if (mine == Mine.FILES) {
                CreatorUi.drawFitted(g, font, Component.translatable("screen.enhanced.hologram.drop"), x, bottom() - 20, w, 0xFFFFFFFF);
            }
            CreatorUi.drawFitted(g, font, note, x, bottom() - 9, w, 0xFFFFFFFF);
        }
        preview(g, partialTick);
    }

    private void canvas(GuiGraphics g, int mouseX, int mouseY) {
        g.renderOutline(canvasX - 1, canvasY - 1, canvasSide + 2, canvasSide + 2, 0xFF000000 | COLOR);
        // (an empty one is a chessboard of eighths)
        int square = canvasSide / 8;
        for (int i = 0; i < 64; i++) {
            int sx = canvasX + i % 8 * square;
            int sy = canvasY + i / 8 * square;
            g.fill(sx, sy, sx + square, sy + square, (i % 8 + i / 8) % 2 == 0 ? 0xFF1A2330 : 0xFF222D3D);
        }
        if (sharp) {
            PixelPicture picture = show.isPicture() ? HologramPictures.of(show) : null;
            if (picture != null) {
                HologramPictures.draw(g, picture, canvasX, canvasY, canvasSide);
            }
            return;
        }
        int px = canvasSide / detail;
        for (int y = 0; y < detail; y++) {
            int from = 0;
            while (from < detail) {
                int c = canvas[y * detail + from];
                int to = from + 1;
                while (to < detail && canvas[y * detail + to] == c) {
                    to++;
                }
                if (c != 0) {
                    g.fill(canvasX + from * px, canvasY + y * px, canvasX + to * px, canvasY + (y + 1) * px, c);
                }
                from = to;
            }
        }
        int mx = Math.floorDiv(mouseX - canvasX, px);
        int my = Math.floorDiv(mouseY - canvasY, px);
        if (mx >= 0 && my >= 0 && mx < detail && my < detail) {
            g.renderOutline(canvasX + mx * px - 1, canvasY + my * px - 1, px + 2, px + 2, 0xFFFFFFFF);
        }
    }

    private void preview(GuiGraphics g, float partialTick) {
        int x = 6;
        int w = previewWidth() - 2;
        int h = bottom() - TOP;
        int words = 26;
        HologramLooks.Look look = show.look();
        Component name;
        Component under = Component.empty();
        if (look != null) {
            name = look.heroName();
            under = look.name();
            if (puppet != null) {
                float big = (float) (1.0 + look.bigger());
                // (a big look is broader for its height: the Hulkbuster's arms stay in the box while it turns)
                float size = Math.min((h - words - 12) / 2.3F, w / (big > 1.0F ? 2.1F : 1.5F)) / big;
                puppet.draw(g, x + w / 2, bottom() - words - 6, size, -20.0F + 24.0F * Mth.sin((clock + partialTick) * 0.04F), partialTick, big);
            }
        } else {
            PixelPicture picture = HologramPictures.of(show);
            name = show.symbol() != null ? HologramSymbols.name(show.symbol()) : Component.translatable("screen.enhanced.hologram.tab.mine");
            int side = Math.min(w - 10, h - words - 12);
            if (picture != null) {
                HologramPictures.draw(g, picture, x + (w - side) / 2, TOP + (h - words - side) / 2, side);
            }
        }
        middle(g, name, x, bottom() - 23, w, 0xFFFFFFFF);
        if (!under.getString().equals(name.getString())) {
            middle(g, under, x, bottom() - 12, w, 0xFF9FD8FF);
        }
    }

    private void middle(GuiGraphics g, Component text, int x, int y, int w, int color) {
        int room = w - 6;
        int wide = Math.min(room, font.width(text));
        CreatorUi.drawFitted(g, font, text, x + (w - wide) / 2, y, room, color);
    }

    /** A ready-made symbol to click. */
    private static final class Tile extends AbstractButton {
        private final PixelPicture picture;
        private final boolean selected;
        private final Runnable action;

        private Tile(int x, int y, int side, PixelPicture picture, Component name, boolean selected, Runnable action) {
            super(x, y, side, side, name);
            this.picture = picture;
            this.selected = selected;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean lit = isHoveredOrFocused();
            g.fill(getX(), getY(), getX() + width, getY() + height, selected ? 0xF0283A52 : lit ? 0xE0182436 : 0xC0101824);
            g.renderOutline(getX(), getY(), width, height, selected ? 0xFFFFFFFF : lit ? 0xFF000000 | COLOR : 0xFF2A4054);
            HologramPictures.draw(g, picture, getX() + 3, getY() + 3, width - 6);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
