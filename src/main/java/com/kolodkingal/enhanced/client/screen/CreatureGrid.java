package com.kolodkingal.enhanced.client.screen;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.client.custom.CreatorUi;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntPredicate;

/**
 * A page of creatures on a screen (3.38), each a live model turning slowly in its box with its name under it: the kinds to
 * let into a universe ({@link UniverseMakerScreen}) and the people to summon ({@link SummonScreen}). The models are made as
 * their page is first shown and are in no world; one that cannot be drawn leaves its box with its name alone.
 */
final class CreatureGrid {
    /** Someone in the grid: his name, his model's size (1: by its box; one drawn bigger than his box has less) and its maker. */
    record Entry(Component name, float scale, Function<Level, ? extends net.minecraft.world.entity.Entity> maker) {
    }

    private static final int GAP = 4;
    private static final int NAME = 11;
    private static final int BOX = 46;

    private final List<Entry> entries;
    private final Map<Integer, LivingEntity> models = new HashMap<>();
    private final Set<Integer> broken = new HashSet<>();
    private int x;
    private int y;
    private int columns = 1;
    private int rows = 1;
    private int cellWidth = BOX;
    private int cellHeight = BOX;
    private int page;
    private int ticks;

    CreatureGrid(List<Entry> entries) {
        this.entries = entries;
    }

    /** Where the grid is on the screen: as many boxes as fit. */
    void layout(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        columns = Math.max(1, (width + GAP) / (BOX + 8 + GAP));
        rows = Math.max(1, (height + GAP) / (BOX + NAME + GAP));
        cellWidth = (width - (columns - 1) * GAP) / columns;
        cellHeight = (height - (rows - 1) * GAP) / rows;
        page = Mth.clamp(page, 0, pages() - 1);
    }

    int pages() {
        return Math.max(1, (entries.size() + columns * rows - 1) / (columns * rows));
    }

    int page() {
        return page;
    }

    void turn(int by) {
        page = Mth.clamp(page + by, 0, pages() - 1);
    }

    /** The entry under the mouse, or -1. */
    int at(double mouseX, double mouseY) {
        for (int slot = 0; slot < columns * rows; slot++) {
            int index = page * columns * rows + slot;
            int left = x + slot % columns * (cellWidth + GAP);
            int top = y + slot / columns * (cellHeight + GAP);
            if (index < entries.size() && mouseX >= left && mouseX < left + cellWidth && mouseY >= top && mouseY < top + cellHeight) {
                return index;
            }
        }
        return -1;
    }

    void tick() {
        ticks++;
        models.values().forEach(model -> model.tickCount++);
    }

    /** Draws the page; an entry {@code out} is crossed out. */
    void render(GuiGraphics g, Font font, int mouseX, int mouseY, float partialTick, int color, IntPredicate out) {
        int hovered = at(mouseX, mouseY);
        for (int slot = 0; slot < columns * rows; slot++) {
            int index = page * columns * rows + slot;
            if (index >= entries.size()) {
                return;
            }
            Entry entry = entries.get(index);
            boolean gone = out.test(index);
            int left = x + slot % columns * (cellWidth + GAP);
            int top = y + slot / columns * (cellHeight + GAP);
            int frame = gone ? 0xE04848 : color;
            g.fill(left, top, left + cellWidth, top + cellHeight, gone ? 0xC0301014 : index == hovered ? 0xE0203048 : 0xB0101824);
            g.renderOutline(left, top, cellWidth, cellHeight, 0xFF000000 | (index == hovered ? frame : CreatorUi.darken(frame)));
            int room = cellHeight - NAME - 6;
            LivingEntity model = model(index);
            if (model != null) {
                // (a model is a little taller than its box, and an animal twice as long, with its head before it)
                boolean person = model.getBbHeight() > model.getBbWidth() * 2.0F;
                float tall = model.getBbHeight() * (person ? 1.18F : 1.3F);
                float wide = model.getBbWidth() * (person ? 1.6F : 2.1F);
                float size = Math.min(Math.min(room / tall, (cellWidth - 4) / wide), room * 1.1F) * entry.scale();
                g.enableScissor(left + 1, top + 1, left + cellWidth - 1, top + cellHeight - NAME);
                if (!draw(g, model, left + cellWidth / 2, top + cellHeight - NAME - 3, size, (ticks + partialTick) * 1.6F + slot * 25.0F,
                        partialTick)) {
                    broken.add(index);
                    models.remove(index);
                }
                g.disableScissor();
            }
            int width = Math.min(font.width(entry.name()), cellWidth - 4);
            CreatorUi.drawFitted(g, font, entry.name(), left + (cellWidth - width) / 2, top + cellHeight - NAME, cellWidth - 4,
                    gone ? 0xFF9090 : 0xFFFFFF);
        }
    }

    /** The marks over the models (drawn after everything else, or a model would hide them): a red X on each {@code out}. */
    void renderMarks(GuiGraphics g, IntPredicate out) {
        for (int slot = 0; slot < columns * rows; slot++) {
            int index = page * columns * rows + slot;
            if (index >= entries.size() || !out.test(index)) {
                continue;
            }
            int left = x + slot % columns * (cellWidth + GAP);
            int top = y + slot / columns * (cellHeight + GAP);
            int middle = left + cellWidth / 2;
            int centre = top + (cellHeight - NAME) / 2;
            int arm = Math.min(cellWidth, cellHeight - NAME) / 3;
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 400.0F);
            for (int d = -arm; d <= arm; d++) {
                g.fill(middle + d - 1, centre + d, middle + d + 2, centre + d + 1, 0xD0FF3030);
                g.fill(middle - d - 1, centre + d, middle - d + 2, centre + d + 1, 0xD0FF3030);
            }
            g.pose().popPose();
        }
    }

    @Nullable
    private LivingEntity model(int index) {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity model = models.get(index);
        if (model != null || broken.contains(index) || mc.level == null || mc.player == null) {
            return model;
        }
        try {
            if (entries.get(index).maker().apply(mc.level) instanceof LivingEntity made) {
                // (high over the camera: no name over its head, no light and no sound of the world's)
                made.setPos(mc.player.getX(), mc.player.getY() + 300.0, mc.player.getZ());
                made.xo = made.xOld = made.getX();
                made.yo = made.yOld = made.getY();
                made.zo = made.zOld = made.getZ();
                models.put(index, made);
                return made;
            }
        } catch (RuntimeException e) {
            Enhanced.LOGGER.warn("No picture of {}", entries.get(index).name().getString(), e);
        }
        broken.add(index);
        return null;
    }

    /** Draws the model with its feet at the point, {@code size} pixels a block, turned {@code yaw} degrees. */
    private static boolean draw(GuiGraphics g, LivingEntity model, int x, int y, float size, float yaw, float partialTick) {
        boolean pushed = false;
        try {
            model.yBodyRot = model.yBodyRotO = 180.0F + yaw;
            model.yHeadRot = model.yHeadRotO = 180.0F + yaw;
            model.setYRot(180.0F + yaw);
            model.yRotO = model.getYRot();
            model.setXRot(0.0F);
            model.xRotO = 0.0F;
            //#if >=1.21.11
            //$$ // (1.21.6: an entity in a screen is a picture in the picture, compat.GuiEntity)
            //$$ com.kolodkingal.enhanced.compat.GuiEntity.draw(g, model, x, y, size, Axis.ZP.rotationDegrees(180.0F), null, partialTick);
            //#else
            g.pose().pushPose();
            pushed = true;
            g.pose().translate(x, y, 100.0F);
            g.pose().scale(size, size, -size);
            g.pose().mulPose(Axis.ZP.rotationDegrees(180.0F));
            Lighting.setupForEntityInInventory();
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            dispatcher.setRenderShadow(false);
            RenderSystem.runAsFancy(() -> dispatcher.render(model, 0.0, 0.0, 0.0, 0.0F, partialTick, g.pose(), g.bufferSource(), 0xF000F0));
            g.flush();
            dispatcher.setRenderShadow(true);
            g.pose().popPose();
            pushed = false;
            Lighting.setupFor3DItems();
            //#endif
            return true;
        } catch (RuntimeException e) {
            Enhanced.LOGGER.warn("The picture of {} failed", model.getType(), e);
            //#if <1.21.11
            if (pushed) {
                g.pose().popPose();
            }
            Lighting.setupFor3DItems();
            //#endif
            return false;
        }
    }
}
