package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.multiverse.made.MadeUniverses;
import com.kolodkingal.enhanced.multiverse.made.UniverseRules;
import com.kolodkingal.enhanced.network.EditUniversePayload;
import com.kolodkingal.enhanced.network.MakeUniversePayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The rules of a new universe (3.38), opened from the Multiverse screen by Wanda or Billy: three pages (the rules, the
 * colours of the sky, the creatures) beside a picture of the universe as it will be, and "Create World", which sends the
 * rules to the server ({@link MakeUniversePayload}): it makes the universe and opens a portal to it. (3.47) The same pages
 * edit a universe the player made before ({@link #edit}): then the button saves its new rules ({@link EditUniversePayload}).
 */
public class UniverseMakerScreen extends Screen {
    private enum Page {
        RULES, SKY, CREATURES
    }

    private static final int ACCENT = 0x7FC8FF;
    private static final int GOOD = 0x7CFC7C;
    private static final int BAD = 0xFF7070;
    private static final int TOP = 42;
    private static final int FOOT = 28;
    /** The colours to pick with one click. */
    private static final int[] PALETTE = {0x78A7FF, 0x3FA9F5, 0x1E3A8A, 0x00ACC1, 0x43A047, 0xA5E887, 0xFDD835, 0xFB8C00, 0xE53935,
            0x7A0C0C, 0xD81B60, 0xFF9ED2, 0x8E24AA, 0x3A1A6E, 0xFFFFFF, 0x9E9E9E, 0x212121, 0xFFF4C8};

    /** What the player chose last for a new universe, kept while the game runs: a closed screen forgets nothing. */
    private static UniverseRules draft = UniverseRules.DEFAULT;

    private UniverseRules rules;
    /** (3.47) The universe being edited, or null for a new one. */
    @Nullable
    private final MadeUniverses.Made edited;

    private Page page = Page.RULES;
    /** Which colour the sky page paints: the sky (0), the sun (1), the moon (2). */
    private int painted;
    private int hue;
    private int bright;
    private final List<EntityType<?>> kinds = new ArrayList<>();
    private CreatureGrid grid;

    private UniverseMakerScreen(@Nullable MadeUniverses.Made edited) {
        super(edited == null ? Component.translatable("screen.enhanced.universe_maker.title")
                : Component.translatable("screen.enhanced.universe_maker.edit_title", edited.rules().name()));
        this.edited = edited;
        this.rules = edited == null ? draft : edited.rules();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new UniverseMakerScreen(null));
    }

    /** (3.47) The rules of a universe the player made, to change them. */
    public static void edit(MadeUniverses.Made universe) {
        Minecraft.getInstance().setScreen(new UniverseMakerScreen(universe));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void set(UniverseRules now) {
        rules = now;
        if (edited == null) {
            draft = now;
        }
    }

    // ---- layout ----

    /** The picture's width: a third of the screen, on the right. */
    private int pictureWidth() {
        return Mth.clamp(width * 36 / 100, 96, 260);
    }

    private int left() {
        return Math.max(8, width / 2 - 270);
    }

    private int right() {
        return width - left();
    }

    /** The width of the choices beside the picture. */
    private int choices() {
        return right() - left() - pictureWidth() - 10;
    }

    @Override
    protected void init() {
        int x = left();
        int tab = Math.min(110, (right() - x - 8) / 3);
        int tabs = width / 2 - (tab * 3 + 8) / 2;
        for (Page p : Page.values()) {
            addRenderableWidget(new CreatorUi.BigButton(tabs + p.ordinal() * (tab + 4), 20, tab, 18,
                    Component.translatable("screen.enhanced.universe_maker.page." + p.name().toLowerCase(Locale.ROOT)), null,
                    p == page ? ACCENT : 0xA0A0A0, () -> show(p)).selected(p == page));
        }
        switch (page) {
            case RULES -> initRules(x, choices());
            case SKY -> initSky(x, choices());
            case CREATURES -> initCreatures(x);
        }
        int foot = height - FOOT + 4;
        int make = Math.min(180, (right() - x) * 55 / 100);
        addRenderableWidget(new CreatorUi.BigButton(right() - make, foot, make, 20,
                Component.translatable(edited == null ? "screen.enhanced.universe_maker.create" : "screen.enhanced.universe_maker.save"),
                null, GOOD, this::done)
                .icon(new ItemStack(Items.END_CRYSTAL)));
        addRenderableWidget(new CreatorUi.BigButton(x, foot, Math.min(90, (right() - x) / 4), 20,
                Component.translatable("screen.enhanced.universe_maker.back"), null, 0xB0B0B0, this::onClose));
    }

    private void show(Page page) {
        this.page = page;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void initRules(int x, int w) {
        int y = TOP;
        EditBox name = new EditBox(font, x + 1, y + 1, w - 2, 16, Component.translatable("screen.enhanced.universe_maker.name"));
        name.setMaxLength(UniverseRules.MAX_NAME);
        name.setHint(Component.translatable("screen.enhanced.universe_maker.name").withStyle(ChatFormatting.DARK_GRAY));
        name.setValue(rules.name());
        name.setResponder(value -> set(rules.withName(value)));
        addRenderableWidget(name);
        y += 21;
        ItemLike[] icons = {Items.GRASS_BLOCK, Items.NETHERRACK, Items.END_STONE, ModBlocks.ASGARD_GOLD_PLATING.get()};
        String[] styles = {"normal", "nether", "end", "asgard"};
        int[] colors = {0x8BE06A, 0xFF7A5A, 0xE8EAA8, 0xF2C94C};
        int each = (w - 3 * 3) / 4;
        for (int i = 0; i < UniverseRules.STYLES; i++) {
            int style = i;
            addRenderableWidget(new CreatorUi.BigButton(x + i * (each + 3), y, each, 31,
                    Component.translatable("screen.enhanced.universe_maker.style." + styles[i]), null, colors[i], () -> {
                set(rules.withStyle(style));
                rebuild();
            }).icon(new ItemStack(icons[i])).stacked().selected(rules.style() == i));
        }
        y += 34;
        addRenderableWidget(new CreatorUi.IntSlider(x, y, w, 18, UniverseRules.POOREST, UniverseRules.RICHEST, rules.resources(),
                v -> Component.translatable("screen.enhanced.universe_maker.resources", v), v -> set(rules.withResources(v))));
        y += 21;
        int h = Mth.clamp((height - FOOT - y) / 3 - 3, 18, 24);
        toggle(x, y, w, h, "monsters", Items.ZOMBIE_HEAD, rules.monsters(), () -> set(rules.withMonsters(!rules.monsters())));
        toggle(x, y + h + 3, w, h, "gravity", Items.FEATHER, rules.gravity(), () -> set(rules.withGravity(!rules.gravity())));
        toggle(x, y + 2 * (h + 3), w, h, "stones", com.kolodkingal.enhanced.registry.ModItems.stone(com.kolodkingal.enhanced.thanos.StoneKind.SPACE),
                rules.stones(), () -> set(rules.withStones(!rules.stones())));
    }

    private void toggle(int x, int y, int w, int h, String rule, ItemLike icon, boolean on, Runnable turn) {
        addRenderableWidget(new CreatorUi.BigButton(x, y, w, h,
                Component.translatable("screen.enhanced.universe_maker." + rule + (on ? ".on" : ".off")), null, on ? GOOD : BAD, () -> {
            turn.run();
            rebuild();
        }).icon(new ItemStack(icon)));
    }

    private int colour() {
        return painted == 0 ? rules.sky() : painted == 1 ? rules.sun() : rules.moon();
    }

    private void paint(int rgb) {
        set(rules.withColours(painted == 0 ? rgb : rules.sky(), painted == 1 ? rgb : rules.sun(), painted == 2 ? rgb : rules.moon()));
    }

    private void readSliders() {
        int[] hb = CreatorUi.hueBright(colour());
        hue = hb[0];
        bright = Math.max(5, hb[1]);
    }

    private void initSky(int x, int w) {
        readSliders();
        int y = TOP;
        String[] names = {"sky", "sun", "moon"};
        int[] now = {rules.sky(), rules.sun(), rules.moon()};
        int each = (w - 6) / 3;
        for (int i = 0; i < 3; i++) {
            int which = i;
            addRenderableWidget(new CreatorUi.BigButton(x + i * (each + 3), y, each, 20,
                    Component.translatable("screen.enhanced.universe_maker.colour." + names[i]), null, now[i] | 0x404040, () -> {
                painted = which;
                rebuild();
            }).selected(painted == i));
        }
        y += 25;
        int size = 15;
        int per = Math.max(1, (w + 3) / (size + 3));
        for (int i = 0; i < PALETTE.length; i++) {
            int rgb = PALETTE[i];
            addRenderableWidget(new CreatorUi.Swatch(x + i % per * (size + 3), y + i / per * (size + 3), size, rgb, chosen -> {
                paint(rgb);
                rebuild();
            }, this::colour));
        }
        y += (PALETTE.length + per - 1) / per * (size + 3) + 4;
        addRenderableWidget(new CreatorUi.IntSlider(x, y, w, 18, 0, 359, hue,
                v -> Component.translatable("screen.enhanced.hero_creator.color.hue", v), v -> {
            hue = v;
            paint(CreatorUi.hsv(hue, bright));
        }));
        y += 21;
        addRenderableWidget(new CreatorUi.IntSlider(x, y, w, 18, 5, 100, bright,
                v -> Component.translatable("screen.enhanced.hero_creator.color.brightness", v), v -> {
            bright = v;
            paint(CreatorUi.hsv(hue, bright));
        }));
        y += 22;
        addRenderableWidget(new CreatorUi.BigButton(x, y, w, 18, Component.translatable("screen.enhanced.universe_maker.colour.usual"),
                null, 0xB0B0B0, () -> {
            paint(painted == 0 ? UniverseRules.SKY : painted == 1 ? UniverseRules.SUN : UniverseRules.MOON);
            rebuild();
        }));
    }

    // ---- the creatures ----

    /** The kinds that live in the wild: the animals first, then (while there are any) the monsters. */
    private void listKinds() {
        kinds.clear();
        List<EntityType<?>> monsters = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() == MobCategory.MISC || Enhanced.MODID.equals(EntityType.getKey(type).getNamespace())
                    || Minecraft.getInstance().level != null && !type.isEnabled(Minecraft.getInstance().level.enabledFeatures())) {
                continue;
            }
            if (type.getCategory() != MobCategory.MONSTER) {
                kinds.add(type);
            } else if (rules.monsters()) {
                monsters.add(type);
            }
        }
        java.util.Comparator<EntityType<?>> byName = java.util.Comparator.comparing(type -> type.getDescription().getString());
        kinds.sort(byName);
        monsters.sort(byName);
        kinds.addAll(monsters);
    }

    private void initCreatures(int x) {
        if (grid == null || kinds.isEmpty() || gridMonsters != rules.monsters()) {
            listKinds();
            gridMonsters = rules.monsters();
            grid = new CreatureGrid(kinds.stream().map(type -> new CreatureGrid.Entry(type.getDescription(), 1.0F, level -> type.create(level))).toList());
        }
        int y = TOP + 14;
        grid.layout(x, y, right() - x, height - FOOT - 22 - y);
        int row = height - FOOT - 19;
        int side = Math.min(100, (right() - x) / 4);
        addRenderableWidget(new CreatorUi.BigButton(width / 2 - 52, row, 20, 18, Component.literal("\u25C0"), null, ACCENT, () -> grid.turn(-1)));
        addRenderableWidget(new CreatorUi.BigButton(width / 2 + 32, row, 20, 18, Component.literal("\u25B6"), null, ACCENT, () -> grid.turn(1)));
        addRenderableWidget(new CreatorUi.BigButton(x, row, side, 18, Component.translatable("screen.enhanced.universe_maker.all"), null,
                GOOD, () -> set(rules.withBanned(java.util.Set.of()))));
        addRenderableWidget(new CreatorUi.BigButton(right() - side, row, side, 18, Component.translatable("screen.enhanced.universe_maker.none"),
                null, BAD, () -> {
            java.util.Set<String> all = new java.util.TreeSet<>();
            kinds.forEach(type -> all.add(EntityType.getKey(type).toString()));
            set(rules.withBanned(all));
        }));
    }

    private boolean gridMonsters;

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int index = page == Page.CREATURES && grid != null ? grid.at(mouseX, mouseY) : -1;
        if (index < 0) {
            return false;
        }
        set(rules.toggled(EntityType.getKey(kinds.get(index)).toString()));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == Page.CREATURES && grid != null && scrollY != 0.0) {
            grid.turn(scrollY > 0.0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void tick() {
        super.tick();
        if (grid != null) {
            grid.tick();
        }
    }

    // ---- done ----

    private void done() {
        Minecraft mc = Minecraft.getInstance();
        if (edited != null) {
            if (!rules.equals(edited.rules())) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SPACE_STONE.get(), 0.7F, 0.8F));
                Net.sendToServer(new EditUniversePayload(edited.universe(), rules.sane()));
            }
            onClose();
            return;
        }
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.SPACE_STONE.get(), 0.7F, 0.8F));
        Net.sendToServer(new MakeUniversePayload(rules.sane()));
        // (the next one starts from the same choices, but it is another universe: another name)
        set(rules.withName(""));
        onClose();
    }

    // ---- drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xF0050818, 0xF0101438);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.BOLD), width / 2, 6, 0xB8E4FF);
        if (page == Page.CREATURES) {
            Component hint = Component.translatable("screen.enhanced.universe_maker.creatures_hint", rules.banned().size());
            CreatorUi.drawFitted(g, font, hint, Math.max(left(), (width - font.width(hint)) / 2), TOP + 2, right() - left(), 0xC0D0E8);
            if (grid != null) {
                java.util.function.IntPredicate out = i -> rules.banned().contains(EntityType.getKey(kinds.get(i)).toString());
                grid.render(g, font, mouseX, mouseY, partialTick, ACCENT, out);
                grid.renderMarks(g, out);
                g.drawCenteredString(font, Component.literal(grid.page() + 1 + " / " + grid.pages()), width / 2, height - FOOT - 14, 0xFFFFFF);
            }
            return;
        }
        int w = pictureWidth();
        int x = right() - w;
        int h = Math.min(w * 3 / 4, height - FOOT - TOP - 52);
        Minecraft mc = Minecraft.getInstance();
        float time = mc.level == null ? 0.0F : mc.level.getGameTime() % 100000L + partialTick;
        g.fill(x - 2, TOP - 2, x + w + 2, TOP + h + 2, 0xFF000000 | ACCENT);
        g.enableScissor(x, TOP, x + w, TOP + h);
        UniversePicture.draw(g, rules, x, TOP, w, h, time);
        g.disableScissor();
        int y = TOP + h + 6;
        // (3.47) what an edit does to the land there is already, as soon as one of these is changed
        boolean land = edited != null && page == Page.RULES && rules.style() != edited.rules().style();
        boolean riches = edited != null && page == Page.RULES && !land && rules.resources() != edited.rules().resources();
        Component about = Component.translatable(page == Page.SKY ? "screen.enhanced.universe_maker.sky_hint"
                : land ? "screen.enhanced.universe_maker.land_hint" : riches ? "screen.enhanced.universe_maker.riches_hint"
                : edited != null ? "screen.enhanced.universe_maker.edit_hint" : "screen.enhanced.universe_maker.power_hint");
        for (FormattedCharSequence line : font.split(about, w)) {
            if (y > height - FOOT - 9) {
                break;
            }
            g.drawString(font, line, x, y, land || riches ? 0xFFE08A : 0xC0D0E8, true);
            y += 10;
        }
    }
}
