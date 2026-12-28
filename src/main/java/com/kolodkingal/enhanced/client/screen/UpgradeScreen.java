package com.kolodkingal.enhanced.client.screen;

import com.google.gson.JsonObject;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.EnhancedClientConfig;
import com.kolodkingal.enhanced.client.KeyBindings;
import com.kolodkingal.enhanced.client.build.BuildKeys;
import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.kolodkingal.enhanced.client.custom.PreviewPuppet;
import com.kolodkingal.enhanced.custom.CustomHeroes;
import com.kolodkingal.enhanced.network.UpgradePayload;
import com.kolodkingal.enhanced.platform.client.Keys;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Characters;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.spellbook.SpellLevels;
import com.kolodkingal.enhanced.spellbook.WitchLevelView;
import com.kolodkingal.enhanced.upgrade.HeroProgress;
import com.kolodkingal.enhanced.upgrade.Mission;
import com.kolodkingal.enhanced.upgrade.UpgradeNode;
import com.kolodkingal.enhanced.upgrade.UpgradeTree;
import com.kolodkingal.enhanced.upgrade.Upgrades;
import com.kolodkingal.enhanced.upgrade.WitchUpgrades;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The upgrade menu (3.39), a page of a comic book: the hero in the big panel at the side, and beside him a panel for each of
 * his abilities, with its comic symbol, its price in experience levels and a lock while it is not his. Two more pages show his
 * missions and the row of his looks. The panels pop in one after the other when a page opens, and an ability that is bought
 * bursts out of its panel with a POW.
 *
 * <p>Everything is read from the player's own synced progress every frame, so the page is right the moment the server has
 * answered; the buttons only ask ({@link UpgradePayload}).
 */
public class UpgradeScreen extends Screen {
    private enum Page {
        ABILITIES, MISSIONS, LOOKS
    }

    private static final ResourceLocation RAYS = Enhanced.id("textures/gui/upgrade/ui_rays.png");
    private static final ResourceLocation DOTS = Enhanced.id("textures/gui/upgrade/ui_dots.png");
    private static final ResourceLocation BURST = Enhanced.id("textures/gui/upgrade/ui_burst.png");
    private static final ResourceLocation LOCK = Enhanced.id("textures/gui/upgrade/ui_lock.png");
    private static final ResourceLocation CHECK = Enhanced.id("textures/gui/upgrade/ui_check.png");

    private static final int INK = 0xFF0B0B12;
    private static final int PAPER = 0xFFFFF8E4;
    private static final int CAPTION = 0xFFFFE24A;
    private static final int TOP = 34;
    /** How long a panel takes to pop in, and how far apart they start (in ticks). */
    private static final float POP = 6.0F;
    private static final float STAGGER = 1.1F;
    /** How long the burst of an ability just bought lasts (ticks). */
    private static final int BOUGHT = 34;
    private static final int WORDS = 6;

    /** One panel of a page: where it stands. */
    private record Cell(int x, int y, int w, int h) {
        boolean has(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Power hero;
    private Page page = Page.ABILITIES;
    private int chosen;
    private int clock;
    /** When the page was opened: its panels pop in from then on. */
    private int opened;
    private Set<String> had = Set.of();
    @Nullable
    private String boughtId;
    private int boughtAt = -1000;
    private boolean sure;
    @Nullable
    private PreviewPuppet puppet;
    private String puppetLook = "";

    public UpgradeScreen(Power hero) {
        super(Component.translatable("screen.enhanced.upgrades.title"));
        this.hero = hero;
    }

    /** Opens the menu of the hero the player is, or says why there is none. */
    public static void open() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Power hero = Powers.power(player);
        if (!Upgrades.has(player)) {
            player.displayClientMessage(Component.translatable(hero == Power.CUSTOM ? "message.enhanced.upgrade.custom"
                    : "message.enhanced.upgrade.no_hero").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        Minecraft.getInstance().setScreen(new UpgradeScreen(hero));
    }

    // ---- what is shown ----

    private LocalPlayer me() {
        return Minecraft.getInstance().player;
    }

    @Nullable
    private HeroProgress progress() {
        return Upgrades.progress(me());
    }

    private List<UpgradeNode> nodes() {
        return Upgrades.nodes(me());
    }

    /** The hero's colour, or the witch's magic's. */
    private int color() {
        return hero == Power.CUSTOM ? ModAttachments.CUSTOM_HERO.get(me()).color() : hero.color;
    }

    /** What an ability does; a level of a witch's magic says which spells it opens. */
    private Component description(UpgradeNode node) {
        if (node.hero() != Power.CUSTOM) {
            return Upgrades.shown(me(), node).description();
        }
        MutableComponent spells = Component.empty();
        for (String[] spell : WitchLevelView.opens(WitchUpgrades.levelOf(node))) {
            if (!spells.getSiblings().isEmpty()) {
                spells.append(", ");
            }
            spells.append(SpellLevels.label(spell[2]));
        }
        return Component.translatable(node.descKey(), spells);
    }

    private UpgradeNode chosenNode() {
        return nodes().get(Mth.clamp(chosen, 0, nodes().size() - 1));
    }

    private boolean still() {
        return EnhancedClientConfig.reducedMotion();
    }

    // ---- layout ----

    private int left() {
        return Math.max(6, width / 2 - 290);
    }

    private int right() {
        return width - left();
    }

    private int bottom() {
        return Math.min(height - 6, TOP + 330);
    }

    private int heroWidth() {
        return Mth.clamp((right() - left()) * 27 / 100, 86, 160);
    }

    /** Where the pages' panels stand, right of the hero's. */
    private int pageLeft() {
        return left() + heroWidth() + 7;
    }

    private int detailHeight() {
        return 58;
    }

    private Cell abilityCell(int index) {
        int count = nodes().size();
        int w = right() - pageLeft();
        int h = bottom() - detailHeight() - 5 - TOP;
        // As many columns as make the panels biggest.
        int columns = 1;
        int best = 0;
        for (int c = 2; c <= 8; c++) {
            int rows = (count + c - 1) / c;
            int side = Math.min((w - (c - 1) * 5) / c, ((h - (rows - 1) * 5) / rows) * 10 / 11);
            if (side > best) {
                best = side;
                columns = c;
            }
        }
        int rows = (count + columns - 1) / columns;
        int cw = Math.min((w - (columns - 1) * 5) / columns, 92);
        int ch = Math.min((h - (rows - 1) * 5) / rows, 84);
        int row = index / columns;
        int inRow = Math.min(columns, count - row * columns);
        int start = pageLeft() + (w - (inRow * cw + (inRow - 1) * 5)) / 2;
        int top = TOP + (h - (rows * ch + (rows - 1) * 5)) / 2;
        return new Cell(start + index % columns * (cw + 5), top + row * (ch + 5), cw, ch);
    }

    private Cell buyButton() {
        int w = Mth.clamp((right() - pageLeft()) * 30 / 100, 76, 120);
        return new Cell(right() - w - 6, bottom() - 30, w, 22);
    }

    private Cell tab(Page which) {
        int each = Math.min(100, (right() - pageLeft() - 8) / 3);
        return new Cell(pageLeft() + which.ordinal() * (each + 4), 10, each, 18);
    }

    private Cell missionCell(int index) {
        int count = Math.max(1, Upgrades.missions(me()).size());
        int h = Mth.clamp((bottom() - TOP - 14 - (count - 1) * 5) / count, 30, 58);
        return new Cell(pageLeft(), TOP + 14 + index * (h + 5), right() - pageLeft(), h);
    }

    /** The button of a mission that hands its items in. */
    private Cell handInButton(int index) {
        Cell c = missionCell(index);
        int w = Mth.clamp(c.w / 4, 44, 74);
        return new Cell(c.x + c.w - w - 7, c.y + (c.h - 20) / 2, w, 20);
    }

    private Cell lookCell(int index) {
        int count = UpgradeTree.looks(hero).size();
        int w = right() - pageLeft();
        // (more than four go in two rows or more: a row of seven is too narrow for their names)
        int rows = count <= 4 ? 1 : Math.max(2, (count + 5) / 6);
        int columns = (count + rows - 1) / rows;
        int cw = Math.min((w - (columns - 1) * 5) / columns, 84);
        int ch = Math.min((bottom() - TOP - 16 - (rows - 1) * 5) / rows, 150);
        int row = index / columns;
        int inRow = Math.min(columns, count - row * columns);
        int start = pageLeft() + (w - (inRow * cw + (inRow - 1) * 5)) / 2;
        return new Cell(start + index % columns * (cw + 5), TOP + 16 + row * (ch + 5), cw, ch);
    }

    /** The button that starts a hero from before the upgrades from the beginning. */
    private Cell restartButton() {
        return new Cell(left() + 5, bottom() - 25, heroWidth() - 10, 20);
    }

    // ---- the hero in his panel ----

    @Override
    protected void init() {
        opened = clock;
        HeroProgress progress = progress();
        had = progress == null ? Set.of() : progress.nodes();
        dress();
    }

    /** The puppet wears what the player wears now. */
    private void dress() {
        PowerData data = Powers.get(me());
        String look = (data.ownSkin() ? "own/" : "") + (data.toggle(Toggle.SHANG_CHI_NO_RINGS) ? "bare/" : "") + Variants.current(data).id();
        if (puppet != null && look.equals(puppetLook) || PreviewPuppet.broken()) {
            return;
        }
        if (puppet != null) {
            puppet.release();
        }
        puppetLook = look;
        puppet = PreviewPuppet.create();
        if (puppet == null) {
            return;
        }
        JsonObject json = new JsonObject();
        json.addProperty("power", hero.getSerializedName());
        json.addProperty("variant", Variants.current(data).id());
        json.addProperty("own_skin", data.ownSkin());
        PowerData worn = PowerData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        worn.setToggle(Toggle.SHANG_CHI_NO_RINGS, data.toggle(Toggle.SHANG_CHI_NO_RINGS));
        if (hero == Power.CUSTOM) {
            ModAttachments.CUSTOM_HERO.set(puppet, ModAttachments.CUSTOM_HERO.get(me()));
        }
        ModAttachments.POWER.set(puppet, worn);
        // (the three whose suit comes with what is on their head)
        ItemStack head = switch (hero) {
            case MAGNETO -> new ItemStack(ModItems.MAGNETO_HELMET.get());
            case SCARLET_WITCH -> new ItemStack(ModItems.WANDA_CROWN.get());
            case QUICKSILVER -> new ItemStack(ModItems.QUICKSILVER_GOGGLES.get());
            default -> ItemStack.EMPTY;
        };
        puppet.setItemSlot(EquipmentSlot.HEAD, head);
    }

    @Override
    public void tick() {
        clock++;
        if (Powers.power(me()) != hero) {
            onClose();
            return;
        }
        dress();
        if (puppet != null) {
            puppet.tickPreview();
        }
        HeroProgress progress = progress();
        Set<String> now = progress == null ? Set.of() : progress.nodes();
        for (String id : now) {
            if (!had.contains(id) && !had.isEmpty()) {
                boughtId = id;
                boughtAt = clock;
                sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.6F);
                sound(SoundEvents.PLAYER_LEVELUP, 1.3F, 0.5F);
            }
        }
        had = now;
    }

    @Override
    public void removed() {
        if (puppet != null) {
            puppet.release();
            puppet = null;
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void sound(net.minecraft.sounds.SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private static void click() {
        sound(SoundEvents.BOOK_PAGE_TURN, 1.1F, 1.0F);
    }

    // ---- the mouse and the keys ----

    /** For the developers' tour: turns to a page (0-2) and picks a panel. */
    public void show(int page, int panel) {
        turn(Page.values()[page]);
        chosen = panel;
    }

    private void turn(Page to) {
        if (page != to) {
            page = to;
            opened = clock;
            click();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        for (Page p : Page.values()) {
            if (tab(p).has(mouseX, mouseY)) {
                turn(p);
                return true;
            }
        }
        HeroProgress progress = progress();
        if (progress == null && restartButton().has(mouseX, mouseY)) {
            if (sure) {
                Net.sendToServer(new UpgradePayload(UpgradePayload.RESTART, ""));
                sound(SoundEvents.TOTEM_USE, 1.4F, 0.4F);
                opened = clock;
            } else {
                click();
            }
            sure = !sure;
            return true;
        }
        sure = false;
        switch (page) {
            case ABILITIES -> {
                if (buyButton().has(mouseX, mouseY)) {
                    buy();
                    return true;
                }
                for (int i = 0; i < nodes().size(); i++) {
                    if (abilityCell(i).has(mouseX, mouseY)) {
                        chosen = i;
                        click();
                        return true;
                    }
                }
            }
            case MISSIONS -> {
                List<Mission> missions = Upgrades.missions(me());
                for (int i = 0; i < missions.size() && progress != null; i++) {
                    Mission mission = missions.get(i);
                    if (mission.takes() && !mission.done(me(), progress) && handInButton(i).has(mouseX, mouseY)) {
                        if (mission.progress(me(), progress) >= mission.count()) {
                            Net.sendToServer(new UpgradePayload(UpgradePayload.HAND_IN, mission.id()));
                            click();
                        } else {
                            sound(SoundEvents.VILLAGER_NO, 1.2F, 0.5F);
                        }
                        return true;
                    }
                }
            }
            case LOOKS -> {
                List<Variant> looks = UpgradeTree.looks(hero);
                for (int i = 0; i < looks.size(); i++) {
                    if (lookCell(i).has(mouseX, mouseY) && Upgrades.lookOpen(me(), looks.get(i))) {
                        Net.sendToServer(new UpgradePayload(UpgradePayload.WEAR, looks.get(i).id()));
                        click();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void buy() {
        HeroProgress progress = progress();
        if (progress != null && Upgrades.need(me(), progress, chosenNode()) == Upgrades.Need.NOTHING) {
            Net.sendToServer(new UpgradePayload(UpgradePayload.BUY, chosenNode().id()));
        } else {
            sound(SoundEvents.VILLAGER_NO, 1.2F, 0.5F);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.matches(KeyBindings.UPGRADES, com.mojang.blaze3d.platform.InputConstants.getKey(key, scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // ---- drawing: the comic's pieces ----

    private static void picture(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int tw, int th) {
        RenderSystem.enableBlend();
        g.blit(texture, x, y, w, h, 0, 0, tw, th, tw, th);
        RenderSystem.disableBlend();
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(Mth.lerp(t, a >> 16 & 255, b >> 16 & 255));
        int gr = Math.round(Mth.lerp(t, a >> 8 & 255, b >> 8 & 255));
        int bl = Math.round(Mth.lerp(t, a & 255, b & 255));
        return 0xFF000000 | r << 16 | gr << 8 | bl;
    }

    /** A panel of a comic: a white frame with an ink line round it, its picture's ground in two colours. */
    private static void panel(GuiGraphics g, int x, int y, int w, int h, int top, int bottom, int frame) {
        g.fill(x + 2, y + 3, x + w + 2, y + h + 3, 0x70000000);
        g.fill(x, y, x + w, y + h, INK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, frame);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, INK);
        g.fillGradient(x + 4, y + 4, x + w - 4, y + h - 4, top, bottom);
    }

    /** A yellow caption box with ink letters, squeezed to fit. */
    private void caption(GuiGraphics g, Component text, int x, int y, int w, int ground, int ink) {
        g.fill(x, y, x + w, y + 13, INK);
        g.fill(x + 1, y + 1, x + w - 1, y + 12, ground);
        words(g, text.copy().withStyle(ChatFormatting.BOLD), x + w / 2.0F, y + 3, w - 6, 1.0F, ink, false);
    }

    /** Words centred on {@code cx}, at {@code scale} or smaller to fit the room. */
    private void words(GuiGraphics g, Component text, float cx, float y, int room, float scale, int color, boolean shadow) {
        int w = font.width(text);
        float s = Math.min(scale, room / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(cx, y + (scale - s) * 4.0F, 0.0F);
        g.pose().scale(s, s, 1.0F);
        g.drawString(font, text, -w / 2, 0, color, shadow);
        g.pose().popPose();
    }

    /** Big comic letters: colour with an ink outline. */
    private void shout(GuiGraphics g, Component text, float scale, int color) {
        Component bold = text.copy().withStyle(ChatFormatting.BOLD);
        int x = -font.width(bold) / 2;
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1.0F);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    g.drawString(font, bold, x + dx, dy - 4, INK, false);
                }
            }
        }
        g.drawString(font, bold, x, -4, color, false);
        g.pose().popPose();
    }

    /** How far a panel has popped in: 0, then over 1 and back to 1. */
    private float pop(int index, float partial) {
        if (still()) {
            return 1.0F;
        }
        float t = Mth.clamp((clock - opened + partial - index * STAGGER) / POP, 0.0F, 1.0F);
        float u = t - 1.0F;
        return 1.0F + 2.6F * u * u * u + 1.6F * u * u;
    }

    /** Starts drawing a panel that pops in: around its middle, a little turned until it lands. */
    private void land(GuiGraphics g, Cell cell, float pop, float tilt, float grow) {
        g.pose().pushPose();
        g.pose().translate(cell.x + cell.w / 2.0F, cell.y + cell.h / 2.0F, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(tilt + (1.0F - pop) * 40.0F));
        g.pose().scale(pop * grow, pop * grow, 1.0F);
        g.pose().translate(-(cell.x + cell.w / 2.0F), -(cell.y + cell.h / 2.0F), 0.0F);
    }

    // ---- drawing: the page ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int color = color();
        g.fillGradient(0, 0, width, height, mix(color, 0x05060C, 0.72F), mix(color, 0x05060C, 0.9F));
        int drift = still() ? 0 : clock / 2 % 64;
        RenderSystem.enableBlend();
        for (int x = -drift; x < width; x += 64) {
            for (int y = -drift; y < height; y += 64) {
                g.blit(DOTS, x, y, 64, 64, 0, 0, 64, 64, 64, 64);
            }
        }
        RenderSystem.disableBlend();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        HeroProgress progress = progress();
        heroPanel(g, progress, mouseX, mouseY, partialTick);
        for (Page p : Page.values()) {
            Cell c = tab(p);
            boolean on = p == page;
            int y = on ? c.y - 2 : c.has(mouseX, mouseY) ? c.y - 1 : c.y;
            g.fill(c.x + 2, y + 2, c.x + c.w + 2, c.y + c.h + 2, 0x70000000);
            g.fill(c.x, y, c.x + c.w, c.y + c.h, INK);
            g.fill(c.x + 1, y + 1, c.x + c.w - 1, c.y + c.h - 1, on ? CAPTION : 0xFFD8D2C0);
            words(g, Component.translatable("screen.enhanced.upgrades." + p.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.BOLD),
                    c.x + c.w / 2.0F, y + 6, c.w - 6, 1.0F, on ? INK : 0xFF4A4638, false);
        }
        switch (page) {
            case ABILITIES -> abilities(g, progress, mouseX, mouseY, partialTick);
            case MISSIONS -> missions(g, progress, mouseX, mouseY, partialTick);
            case LOOKS -> looks(g, progress, mouseX, mouseY, partialTick);
        }
    }

    /** The big panel at the side: the hero in front of turning rays, his name, his levels and how far he has come. */
    private void heroPanel(GuiGraphics g, @Nullable HeroProgress progress, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = 10;
        int w = heroWidth();
        int h = bottom() - y;
        panel(g, x, y, w, h, mix(color(), 0xFFFFFF, 0.25F), mix(color(), 0x0A0A14, 0.55F), PAPER);
        g.enableScissor(x + 4, y + 4, x + w - 4, y + h - 4);
        g.pose().pushPose();
        g.pose().translate(x + w / 2.0F, y + h * 0.42F, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(still() ? 0.0F : (clock + partialTick) * 0.35F));
        int far = h;
        picture(g, RAYS, -far, -far, far * 2, far * 2, 256, 256);
        g.pose().popPose();
        int footer = 58;
        if (puppet != null) {
            float size = Math.min((h - footer - 34) / 2.05F, w / 1.35F);
            float yaw = still() ? -20.0F : -20.0F + 16.0F * Mth.sin((clock + partialTick) * 0.04F);
            puppet.draw(g, x + w / 2, y + h - footer - 4, size, yaw, partialTick);
        }
        g.disableScissor();
        // (in front of the hero, who is drawn deep)
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);
        caption(g, hero == Power.CUSTOM ? CustomHeroes.name(me()) : Characters.name(Powers.get(me())), x + 6, y + 6, w - 12, CAPTION, INK);
        int fy = y + h - footer;
        g.fill(x + 4, fy, x + w - 4, y + h - 4, 0xE00B0B12);
        words(g, Component.translatable("screen.enhanced.upgrades.levels", me().experienceLevel).withStyle(ChatFormatting.BOLD),
                x + w / 2.0F, fy + 5, w - 14, 1.0F, 0xFF9CFF5A, true);
        if (progress == null) {
            words(g, Component.translatable("screen.enhanced.upgrades.full"), x + w / 2.0F, fy + 17, w - 12, 1.0F, 0xFFFFE9A0, true);
            Cell c = restartButton();
            boolean lit = c.has(mouseX, mouseY);
            g.fill(c.x, c.y, c.x + c.w, c.y + c.h, INK);
            g.fill(c.x + 1, c.y + 1, c.x + c.w - 1, c.y + c.h - 1, sure ? 0xFFE8463A : lit ? 0xFFFFF0A0 : 0xFFD8D2C0);
            words(g, Component.translatable(sure ? "screen.enhanced.upgrades.restart.sure" : "screen.enhanced.upgrades.restart")
                    .withStyle(ChatFormatting.BOLD), c.x + c.w / 2.0F, c.y + 6, c.w - 6, 1.0F, sure ? 0xFFFFFFFF : INK, false);
        } else {
            int all = nodes().size();
            int have = (int) nodes().stream().filter(n -> progress.nodes().contains(n.id())).count();
            int bx = x + 9;
            int bw = w - 18;
            g.fill(bx, fy + 18, bx + bw, fy + 27, 0xFFFFFFFF);
            g.fill(bx + 1, fy + 19, bx + bw - 1, fy + 26, INK);
            g.fillGradient(bx + 2, fy + 20, bx + 2 + (bw - 4) * have / all, fy + 25, 0xFFFFE24A, 0xFFFF8A1F);
            words(g, Component.translatable("screen.enhanced.upgrades.progress", have, all), x + w / 2.0F, fy + 31, w - 14, 1.0F,
                    0xFFFFFFFF, true);
            // (3.41) what becomes of it when he changes heroes
            words(g, Upgrades.keepLine(), x + w / 2.0F, fy + 43, w - 12, 1.0F, 0xFFFFE9A0, true);
        }
        g.pose().popPose();
    }

    private Component keyName(UpgradeNode node) {
        Component key = node.key() == com.kolodkingal.enhanced.custom.HeroKeys.Y ? BuildKeys.MAGIC.getTranslatedKeyMessage()
                : KeyBindings.ability(node.key()).getTranslatedKeyMessage();
        return node.sneak() ? Component.translatable("screen.enhanced.upgrades.sneak_key", key) : key;
    }

    private void abilities(GuiGraphics g, @Nullable HeroProgress progress, int mouseX, int mouseY, float partialTick) {
        int hovered = -1;
        for (int i = 0; i < nodes().size(); i++) {
            if (abilityCell(i).has(mouseX, mouseY)) {
                hovered = i;
            }
        }
        int bought = -1;
        for (int i = 0; i < nodes().size(); i++) {
            if (nodes().get(i).id().equals(boughtId) && clock - boughtAt < BOUGHT) {
                bought = i;
            } else if (i != hovered) {
                ability(g, progress, i, false, partialTick);
            }
        }
        // (the one pointed at, then the one just bought, over the others)
        if (hovered >= 0 && hovered != bought) {
            ability(g, progress, hovered, true, partialTick);
        }
        if (bought >= 0) {
            ability(g, progress, bought, false, partialTick);
            burst(g, abilityCell(bought), bought, partialTick);
        }
        details(g, progress, nodes().get(hovered >= 0 && progress == null ? hovered : Mth.clamp(chosen, 0, nodes().size() - 1)),
                mouseX, mouseY);
    }

    private void ability(GuiGraphics g, @Nullable HeroProgress progress, int index, boolean hover, float partialTick) {
        UpgradeNode node = nodes().get(index);
        UpgradeNode shown = Upgrades.shown(me(), node);
        Cell c = abilityCell(index);
        float pop = pop(index, partialTick);
        if (pop <= 0.01F) {
            return;
        }
        Upgrades.Need need = progress == null ? Upgrades.Need.OWNED : Upgrades.need(me(), progress, node);
        boolean mine = need == Upgrades.Need.OWNED;
        boolean ready = need == Upgrades.Need.NOTHING;
        float shake = ready && !still() ? Mth.sin((clock + partialTick) * 0.25F + index) * 0.8F : 0.0F;
        land(g, c, pop, (index % 3 - 1) * 1.1F + shake, hover ? 1.08F : 1.0F);
        int ground = color();
        panel(g, c.x, c.y, c.w, c.h, mine ? mix(ground, 0xFFFFFF, 0.45F) : 0xFF8E8C94, mine ? mix(ground, 0x101018, 0.25F) : 0xFF3C3A44,
                index == chosen ? 0xFFFFD21F : ready ? 0xFFB8FF7A : PAPER);
        int name = 11;
        int side = Math.min(c.w - 12, c.h - name - 10);
        int px = c.x + (c.w - side) / 2;
        int py = c.y + 5 + (c.h - name - 9 - side) / 2;
        picture(g, shown.icon(), px, py, side, side, 64, 64);
        if (!mine) {
            g.fill(c.x + 4, c.y + 4, c.x + c.w - 4, c.y + c.h - 4, ready ? 0x30101018 : 0x8C101018);
        }
        // Its name along the bottom.
        g.fill(c.x + 4, c.y + c.h - name - 4, c.x + c.w - 4, c.y + c.h - 4, node.last() ? 0xFFE8362C : mine ? CAPTION : 0xFFD8D2C0);
        g.fill(c.x + 4, c.y + c.h - name - 5, c.x + c.w - 4, c.y + c.h - name - 4, INK);
        words(g, shown.name(), c.x + c.w / 2.0F, c.y + c.h - name - 2, c.w - 12, 1.0F, node.last() ? 0xFFFFFFFF : INK, false);
        // Its key in the corner.
        if (node.key() > 0) {
            Component key = keyName(node).copy().withStyle(ChatFormatting.BOLD);
            int kw = Math.min(font.width(key) + 5, c.w / 2);
            g.fill(c.x + 4, c.y + 4, c.x + 5 + kw, c.y + 15, INK);
            g.fill(c.x + 4, c.y + 4, c.x + 4 + kw, c.y + 14, 0xFFFFFFFF);
            words(g, key, c.x + 4 + kw / 2.0F, c.y + 5, kw - 3, 1.0F, INK, false);
        }
        // Its price in a star, or its lock, or a tick.
        int badge = Mth.clamp(c.w / 3, 18, 26);
        int bx = c.x + c.w - badge - 1;
        int by = c.y - 1;
        if (mine) {
            picture(g, CHECK, c.x + c.w - badge * 3 / 4 - 3, c.y + 3, badge * 3 / 4, badge * 3 / 4, 32, 32);
        } else {
            picture(g, BURST, bx - 2, by - 2, badge + 4, badge + 4, 64, 64);
            words(g, Component.literal(String.valueOf(Upgrades.price(me(), node))).withStyle(ChatFormatting.BOLD), bx + badge / 2.0F + 0.5F,
                    by + badge / 2.0F - 3.5F, badge - 7, 1.0F, need == Upgrades.Need.LEVELS ? 0xFFC41E1E : INK, false);
            if (!ready && need != Upgrades.Need.LEVELS) {
                int lock = Math.min(22, side / 2);
                picture(g, LOCK, c.x + (c.w - lock) / 2, py + (side - lock) / 2, lock, lock, 32, 32);
            }
        }
        g.pose().popPose();
    }

    /** The star that bursts out of a panel just bought, with its word. */
    private void burst(GuiGraphics g, Cell c, int index, float partialTick) {
        float t = (clock - boughtAt + partialTick) / BOUGHT;
        if (t >= 1.0F) {
            return;
        }
        float grow = still() ? 1.0F : t < 0.25F ? 1.35F * Mth.sin(t / 0.25F * Mth.HALF_PI) : t < 0.35F ? Mth.lerp((t - 0.25F) / 0.1F, 1.35F, 1.0F)
                : t > 0.85F ? (1.0F - t) / 0.15F : 1.0F;
        if (t < 0.12F && !still()) {
            g.fill(0, 0, width, height, (int) ((0.12F - t) / 0.12F * 150.0F) << 24 | 0xFFFFFF);
        }
        int size = Math.max(c.w, c.h) * 3 / 2;
        g.pose().pushPose();
        g.pose().translate(c.x + c.w / 2.0F, c.y + c.h / 2.0F, 100.0F);
        g.pose().scale(grow, grow, 1.0F);
        g.pose().pushPose();
        g.pose().mulPose(Axis.ZP.rotationDegrees(still() ? 0.0F : -12.0F + t * 24.0F));
        picture(g, BURST, -size / 2, -size / 2, size, size, 64, 64);
        g.pose().popPose();
        g.pose().mulPose(Axis.ZP.rotationDegrees(-10.0F));
        Component word = Component.translatable("screen.enhanced.upgrades.pow." + Math.floorMod(index + boughtAt, WORDS));
        shout(g, word, size * 0.62F / Math.max(20, font.width(word) + 8), 0xFFE8362C);
        g.pose().popPose();
    }

    /** The strip under the abilities: the chosen one's name and what it does, what it needs, and the button that buys it. */
    private void details(GuiGraphics g, @Nullable HeroProgress progress, UpgradeNode node, int mouseX, int mouseY) {
        int x = pageLeft();
        int y = bottom() - detailHeight();
        int w = right() - x;
        g.fill(x + 2, y + 3, x + w + 2, bottom() + 3, 0x70000000);
        g.fill(x, y, x + w, bottom(), INK);
        g.fill(x + 1, y + 1, x + w - 1, bottom() - 1, PAPER);
        Cell c = buyButton();
        Component name = Upgrades.shown(me(), node).name().copy().withStyle(ChatFormatting.BOLD);
        g.drawString(font, name, x + 6, y + 5, 0xFFB3121B, false);
        Upgrades.Need need = progress == null ? Upgrades.Need.OWNED : Upgrades.need(me(), progress, node);
        Component why = switch (need) {
            case NOTHING, OWNED -> null;
            case PARENT -> {
                UpgradeNode parent = Upgrades.node(me(), node.parent());
                yield Component.translatable("screen.enhanced.upgrades.need.parent", parent == null ? Component.empty() : Upgrades.shown(me(), parent).name());
            }
            case OTHERS -> Component.translatable("screen.enhanced.upgrades.need.others");
            case MISSION -> node.missions().stream().filter(m -> !m.done(me(), progress)).findFirst()
                    .map(m -> Component.translatable("screen.enhanced.upgrades.need.mission", m.title())).orElse(Component.empty());
            case LEVELS -> Component.translatable("screen.enhanced.upgrades.need.levels", Upgrades.price(me(), node) - me().experienceLevel);
        };
        int room = c.x - x - 12;
        int ty = y + 16;
        if (why != null) {
            ty = paragraph(g, Component.literal("! ").append(why), x + 6, ty, room, 1, 0xFFC41E1E);
        }
        paragraph(g, description(node), x + 6, ty, room, (bottom() - 3 - ty) / 9, 0xFF2A2830);
        boolean ready = need == Upgrades.Need.NOTHING;
        boolean lit = ready && c.has(mouseX, mouseY);
        Component text = need == Upgrades.Need.OWNED ? Component.translatable("screen.enhanced.upgrades.owned")
                : Component.translatable("screen.enhanced.upgrades.buy", Upgrades.price(me(), node));
        g.fill(c.x + 2, c.y + 2, c.x + c.w + 2, c.y + c.h + 2, 0x70000000);
        g.fill(c.x, c.y, c.x + c.w, c.y + c.h, INK);
        g.fill(c.x + 1, c.y + 1, c.x + c.w - 1, c.y + c.h - 1, ready ? lit ? 0xFFFF6A4A : 0xFFE8362C : need == Upgrades.Need.OWNED ? 0xFF4FAE3A : 0xFF9A958A);
        words(g, text.copy().withStyle(ChatFormatting.BOLD), c.x + c.w / 2.0F, c.y + 7, c.w - 8, 1.0F, 0xFFFFFFFF, true);
    }

    /** Text in lines of {@code room}, smaller when they are more than {@code most}. Returns where the next one starts. */
    private int paragraph(GuiGraphics g, Component text, int x, int y, int room, int most, int color) {
        float scale = 1.0F;
        List<FormattedCharSequence> lines = font.split(text, room);
        while (lines.size() * scale > most && scale > 0.6F) {
            scale -= 0.1F;
            lines = font.split(text, (int) (room / scale));
        }
        boolean mirrored = font.isBidirectional();
        for (int i = 0; i < lines.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(x, y + i * 9 * scale, 0.0F);
            g.pose().scale(scale, scale, 1.0F);
            // (Hebrew starts at the right)
            g.drawString(font, lines.get(i), mirrored ? (int) (room / scale) - font.width(lines.get(i)) : 0, 0, color, false);
            g.pose().popPose();
        }
        return y + Mth.ceil(lines.size() * 9 * scale) + 1;
    }

    private void missions(GuiGraphics g, @Nullable HeroProgress progress, int mouseX, int mouseY, float partialTick) {
        List<Mission> missions = Upgrades.missions(me());
        words(g, Component.translatable("screen.enhanced.upgrades.missions.hint"), pageLeft() + (right() - pageLeft()) / 2.0F, TOP + 1,
                right() - pageLeft() - 4, 1.0F, 0xFFFFFFFF, true);
        for (int i = 0; i < missions.size(); i++) {
            Mission mission = missions.get(i);
            Cell c = missionCell(i);
            float pop = pop(i * 2, partialTick);
            if (pop <= 0.01F) {
                continue;
            }
            boolean done = progress == null || mission.done(me(), progress);
            boolean give = !done && mission.takes();
            int have = progress == null ? mission.count() : mission.progress(me(), progress);
            land(g, c, pop, i % 2 == 0 ? -0.4F : 0.4F, 1.0F);
            panel(g, c.x, c.y, c.w, c.h, mission.last() ? 0xFFFFD0C0 : 0xFFFFF3C8, mission.last() ? 0xFFF08A78 : 0xFFF2D488,
                    done ? 0xFF9BE27A : PAPER);
            int box = Math.min(c.h - 12, 36);
            int bx = c.x + 7;
            int by = c.y + (c.h - box) / 2;
            g.fill(bx, by, bx + box, by + box, INK);
            g.fill(bx + 1, by + 1, bx + box - 1, by + box - 1, mix(color(), 0xFFFFFF, 0.35F));
            float s = (box - 4) / 16.0F;
            g.pose().pushPose();
            g.pose().translate(bx + 2, by + 2, 0.0F);
            g.pose().scale(s, s, s);
            g.renderFakeItem(mission.iconStack(), 0, 0);
            g.pose().popPose();
            int tx = bx + box + 7;
            int stamp = done ? 46 : give ? handInButton(i).w + 4 : 0;
            int room = c.x + c.w - 8 - stamp - tx;
            Component title = mission.title().copy().withStyle(ChatFormatting.BOLD);
            int ty = c.y + (c.h - 32) / 2 + 1;
            line(g, title, tx, ty, room, 0xFF14121C);
            nodes().stream().filter(n -> n.missions().contains(mission)).findFirst().ifPresent(n ->
                    line(g, Component.translatable(mission.kind() == Mission.Kind.HAVE ? "screen.enhanced.upgrades.missions.opens.keep"
                            : "screen.enhanced.upgrades.missions.opens", Upgrades.shown(me(), n).name()), tx, ty + 11, room, 0xFF8A1B22));
            // How far along it is.
            int barW = Math.min(room, 170);
            int barX = font.isBidirectional() ? tx + room - barW : tx;
            g.fill(barX, ty + 22, barX + barW, ty + 32, INK);
            g.fill(barX + 1, ty + 23, barX + barW - 1, ty + 31, 0xFFFFFFFF);
            g.fillGradient(barX + 2, ty + 24, barX + 2 + (barW - 4) * have / mission.count(), ty + 30, done ? 0xFF8BE05A : 0xFFFFC53A,
                    done ? 0xFF3F9A2A : 0xFFFF7A1A);
            words(g, Component.literal(have + "/" + mission.count()), barX + barW / 2.0F, ty + 23.5F, barW - 4, 0.9F, INK, false);
            if (give) {
                Cell b = handInButton(i);
                boolean ready = have >= mission.count();
                g.fill(b.x, b.y, b.x + b.w, b.y + b.h, INK);
                g.fill(b.x + 1, b.y + 1, b.x + b.w - 1, b.y + b.h - 1, !ready ? 0xFF9A958A : b.has(mouseX, mouseY) ? 0xFFFF6A4A : 0xFFE8362C);
                words(g, Component.translatable("screen.enhanced.upgrades.missions.hand_in").withStyle(ChatFormatting.BOLD), b.x + b.w / 2.0F,
                        b.y + 6, b.w - 6, 1.0F, 0xFFFFFFFF, true);
            }
            if (done) {
                g.pose().pushPose();
                g.pose().translate(c.x + c.w - 30, c.y + c.h / 2.0F, 0.0F);
                g.pose().mulPose(Axis.ZP.rotationDegrees(-14.0F));
                Component word = Component.translatable("screen.enhanced.upgrades.missions.done");
                shout(g, word, Math.min(1.3F, 46.0F / Math.max(1, font.width(word) + 6)), 0xFF5AC83A);
                g.pose().popPose();
            }
            g.pose().popPose();
        }
    }

    /** A line from the side the language starts at. */
    private void line(GuiGraphics g, Component text, int x, int y, int room, int color) {
        int w = font.width(text);
        float s = Math.min(1.0F, room / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(font.isBidirectional() ? x + room - w * s : x, y + (1.0F - s) * 4.0F, 0.0F);
        g.pose().scale(s, s, 1.0F);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private void looks(GuiGraphics g, @Nullable HeroProgress progress, int mouseX, int mouseY, float partialTick) {
        List<Variant> looks = UpgradeTree.looks(hero);
        words(g, Component.translatable(looks.size() > 1 ? "screen.enhanced.upgrades.looks.hint" : "screen.enhanced.upgrades.looks.one"),
                pageLeft() + (right() - pageLeft()) / 2.0F, TOP + 1, right() - pageLeft() - 4, 1.0F, 0xFFFFFFFF, true);
        PowerData data = Powers.get(me());
        for (int i = 0; i < looks.size(); i++) {
            Variant look = looks.get(i);
            Cell c = lookCell(i);
            float pop = pop(i, partialTick);
            if (pop <= 0.01F) {
                continue;
            }
            boolean open = Upgrades.lookOpen(me(), look);
            boolean worn = !data.ownSkin() && Variants.current(data).id().equals(look.id());
            land(g, c, pop, (i % 3 - 1) * 0.9F, open && c.has(mouseX, mouseY) ? 1.06F : 1.0F);
            panel(g, c.x, c.y, c.w, c.h, open ? mix(look.color(), 0xFFFFFF, 0.5F) : 0xFF77747E, open ? mix(look.color(), 0x14141C, 0.35F) : 0xFF2C2A34,
                    worn ? 0xFFFFD21F : PAPER);
            int scale = Math.max(1, Math.min((c.w - 10) / 16, (c.h - 24) / 32));
            if (look.skin() != null) {
                CreatorUi.paperDoll(g, new CreatorUi.Look(look.skin(), look.slim()), c.x + (c.w - 16 * scale) / 2,
                        c.y + 5 + (c.h - 22 - 32 * scale) / 2, scale);
            }
            if (!open) {
                g.fill(c.x + 4, c.y + 4, c.x + c.w - 4, c.y + c.h - 4, 0xA8101018);
                int lock = Math.min(28, c.w / 2);
                picture(g, LOCK, c.x + (c.w - lock) / 2, c.y + (c.h - 14 - lock) / 2, lock, lock, 32, 32);
            }
            g.fill(c.x + 4, c.y + c.h - 16, c.x + c.w - 4, c.y + c.h - 15, INK);
            g.fill(c.x + 4, c.y + c.h - 15, c.x + c.w - 4, c.y + c.h - 4, open ? CAPTION : 0xFFD8D2C0);
            int left = progress == null ? 0 : UpgradeTree.upgradesFor(hero, i) - Upgrades.bought(progress);
            Component text = open ? look.displayName() : Component.translatable("screen.enhanced.upgrades.looks.left", Math.max(1, left));
            words(g, text, c.x + c.w / 2.0F, c.y + c.h - 13, c.w - 12, 1.0F, INK, false);
            // Its number in the row.
            g.fill(c.x + 4, c.y + 4, c.x + 15, c.y + 15, INK);
            g.fill(c.x + 4, c.y + 4, c.x + 14, c.y + 14, 0xFFFFFFFF);
            words(g, Component.literal(String.valueOf(i + 1)).withStyle(ChatFormatting.BOLD), c.x + 9.5F, c.y + 5, 9, 1.0F, INK, false);
            g.pose().popPose();
        }
    }
}
