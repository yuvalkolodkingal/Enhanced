package com.kolodkingal.enhanced.latveria.world;

import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.GROUND;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.bits;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.hash;

/**
 * The houses of Latveria's town (3.29), in the way of the old towns of the Balkans' mountains: a ground floor of
 * stone, upper floors of dark timber frames filled with pale plaster (often a step out over the street), a steep roof
 * of dark red or brown tiles with snow lying on it, a chimney that smokes, a green lantern by the door and here and
 * there the kingdom's banner or a balcony. No two alike: every number of a house comes from its lot's seed (its
 * width, its floors, which way its ridge runs, its stone, its plaster, its tiles, its timbers' pattern).
 */
final class LatveriaHouses {
    private static final BlockState[] STONES = {Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
            Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF_BRICKS.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState()};
    private static final BlockState[] STONES_2 = {Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(),
            Blocks.COBBLESTONE.defaultBlockState(), Blocks.TUFF.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState()};
    private static final BlockState[] PLASTERS = {Blocks.WHITE_TERRACOTTA.defaultBlockState(), Blocks.CALCITE.defaultBlockState(),
            Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.MUSHROOM_STEM.defaultBlockState(), Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState(),
            Blocks.WHITE_TERRACOTTA.defaultBlockState()};
    private static final Block[] BEAMS = {Blocks.DARK_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG};
    private static final Block[] ROOF_STAIRS = {Blocks.BRICK_STAIRS, Blocks.NETHER_BRICK_STAIRS, Blocks.GRANITE_STAIRS,
            Blocks.MUD_BRICK_STAIRS, Blocks.DARK_OAK_STAIRS, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.BRICK_STAIRS};
    private static final BlockState[] ROOF_BLOCKS = {Blocks.BRICKS.defaultBlockState(), Blocks.NETHER_BRICKS.defaultBlockState(),
            Blocks.GRANITE.defaultBlockState(), Blocks.MUD_BRICKS.defaultBlockState(), Blocks.DARK_OAK_PLANKS.defaultBlockState(),
            Blocks.RED_NETHER_BRICKS.defaultBlockState(), Blocks.BRICKS.defaultBlockState()};
    private static final Block[] ROOF_SLABS = {Blocks.BRICK_SLAB, Blocks.NETHER_BRICK_SLAB, Blocks.GRANITE_SLAB, Blocks.MUD_BRICK_SLAB,
            Blocks.DARK_OAK_SLAB, Blocks.RED_NETHER_BRICK_SLAB, Blocks.BRICK_SLAB};
    private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
    private static final BlockState PANE = Blocks.GLASS_PANE.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW.defaultBlockState();
    private static final BlockState SNOW_STAIRS_BASE = Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState();

    private LatveriaHouses() {
    }

    /** What is on a lot (the lot's 20 by 20 in a frame whose origin is its corner nearest the avenues). */
    static void lot(Pen pen, Pen.Frame lot, long seed) {
        if (!pen.touches(lot, -1, -1, LatveriaPlan.LOT, LatveriaPlan.LOT)) {
            return;
        }
        // The yard's ground: earth under snow, a path of gravel between the rows.
        for (int u = 0; u < LatveriaPlan.LOT; u++) {
            for (int v = 0; v < LatveriaPlan.LOT; v++) {
                int x = lot.x(u, v);
                int z = lot.z(u, v);
                if (!pen.has(x, z)) {
                    continue;
                }
                long h = hash(x, z, 77);
                pen.set(x, GROUND, z, bits(h, 5, 4) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState());
                if (bits(h, 9, 3) != 0) {
                    pen.set(x, GROUND + 1, z, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + bits(h, 12, 2)));
                }
            }
        }
        int kind = bits(seed, 4, 20);
        if (kind < 3) {
            garden(pen, lot, seed);
            return;
        }
        if (kind < 7) {
            // one great house (an inn, a guild's hall) that fills the lot
            int w = 15 + bits(seed, 10, 4);
            house(pen, lot, (LatveriaPlan.LOT - w) / 2, 2, w, 13, false, seed ^ 0x51, true);
            return;
        }
        // two rows of houses, back to back: one row faces the lane before the lot, the other the lane behind it
        row(pen, lot, 1, false, seed ^ 0x1111);
        row(pen, lot, LatveriaPlan.LOT - 1 - 8, true, seed ^ 0x2222);
    }

    /** A row across the lot: one wide house or two narrow ones side by side. */
    private static void row(Pen pen, Pen.Frame lot, int v0, boolean facesBack, long seed) {
        if (bits(seed, 6, 5) < 2) {
            int w = 13 + bits(seed, 12, 6);
            house(pen, lot, (LatveriaPlan.LOT - w) / 2, v0, w, 8, facesBack, seed, false);
        } else {
            int w1 = 8 + bits(seed, 12, 3);
            int w2 = LatveriaPlan.LOT - 1 - w1 - (bits(seed, 20, 2));
            house(pen, lot, 0, v0, w1, 8, facesBack, seed ^ 0xA5, false);
            house(pen, lot, LatveriaPlan.LOT - w2, v0, w2, 8, facesBack, seed ^ 0x5A, false);
        }
    }

    /** A little garden instead of houses: a well, a pine, a woodpile and benches under snow. */
    private static void garden(Pen pen, Pen.Frame lot, long seed) {
        int y = GROUND + 1;
        BlockState wall = Blocks.COBBLESTONE_WALL.defaultBlockState();
        // the well
        for (int du = -1; du <= 1; du++) {
            for (int dv = -1; dv <= 1; dv++) {
                boolean middle = du == 0 && dv == 0;
                pen.set(lot, 10 + du, y, 10 + dv, middle ? Blocks.WATER.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                pen.set(lot, 10 + du, GROUND, 10 + dv, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            pen.set(lot, 10 + c[0], y + 1, 10 + c[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            pen.set(lot, 10 + c[0], y + 2, 10 + c[1], Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        pen.box(lot, 9, y + 3, 9, 11, y + 3, 11, Blocks.SPRUCE_SLAB.defaultBlockState());
        pen.set(lot, 10, y + 4, 10, SNOW);
        pen.set(lot, 10, y + 2, 10, ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        // a pine and a snowy hedge
        LatveriaGenerator.pine(pen, lot.x(4, 4), y, lot.z(4, 4), 8 + bits(seed, 30, 4), false);
        LatveriaGenerator.pine(pen, lot.x(15, 15), y, lot.z(15, 15), 7 + bits(seed, 34, 3), false);
        // a woodpile, benches
        for (int i = 0; i < 4; i++) {
            pen.set(lot, 14 + i % 2, y + i / 2, 4, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, lot.back().getAxis()));
        }
        pen.set(lot, 6, y, 15, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, lot.back()));
        pen.set(lot, 7, y, 15, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, lot.back()));
        // a low wall round it, open at the middle of each side
        for (int i = 0; i < LatveriaPlan.LOT; i++) {
            if (Math.abs(i - 10) <= 1) {
                continue;
            }
            pen.set(lot, i, y, 0, wall);
            pen.set(lot, i, y, LatveriaPlan.LOT - 1, wall);
            pen.set(lot, 0, y, i, wall);
            pen.set(lot, LatveriaPlan.LOT - 1, y, i, wall);
        }
    }

    /**
     * A house: its footprint is u0..u0+w-1 by v0..v0+d-1 of the lot; its front is the low v side, or the high one if
     * {@code facesBack}.
     */
    private static void house(Pen pen, Pen.Frame lot, int u0, int v0, int w, int d, boolean facesBack, long seed, boolean grand) {
        // The house's own frame: (0, 0) its front left corner, v into the house.
        Pen.Frame f = facesBack
                ? new Pen.Frame(lot.x(u0 + w - 1, v0 + d - 1), lot.z(u0 + w - 1, v0 + d - 1), lot.left(), lot.front())
                : new Pen.Frame(lot.x(u0, v0), lot.z(u0, v0), lot.right(), lot.back());
        if (!pen.touches(f, -2, -2, w + 1, d + 1)) {
            return;
        }
        int stone = bits(seed, 8, STONES.length);
        BlockState plaster = PLASTERS[bits(seed, 13, PLASTERS.length)];
        Block beam = BEAMS[bits(seed, 17, BEAMS.length)];
        int tiles = bits(seed, 21, ROOF_STAIRS.length);
        int floors = grand ? 3 : bits(seed, 26, 10) < 3 ? 3 : 2;
        boolean jetty = !grand && bits(seed, 30, 3) != 0;
        boolean ridgeAcross = !grand && w <= 10 && bits(seed, 33, 2) == 0;
        int base = GROUND + 1;
        BlockState post = beam.defaultBlockState();
        BlockState beamU = beam.defaultBlockState().setValue(RotatedPillarBlock.AXIS, f.right().getAxis());
        BlockState beamV = beam.defaultBlockState().setValue(RotatedPillarBlock.AXIS, f.back().getAxis());

        // ---- the ground floor: stone walls, a floor of planks, the door, windows ----
        pen.box(f, 0, GROUND, 0, w - 1, GROUND, d - 1, PLANKS);
        pen.box(f, 0, base, 0, w - 1, base + 3, d - 1, Pen.AIR);
        int door = grand ? w / 2 : 2 + bits(seed, 36, Math.max(1, w - 5));
        for (int h = 0; h < 3; h++) {
            for (int u = 0; u < w; u++) {
                for (int v = 0; v < d; v++) {
                    boolean edgeU = u == 0 || u == w - 1;
                    boolean edgeV = v == 0 || v == d - 1;
                    if (!edgeU && !edgeV) {
                        continue;
                    }
                    BlockState s;
                    if (edgeU && edgeV) {
                        s = Blocks.STONE_BRICKS.defaultBlockState();
                    } else {
                        long hb = hash(f.x(u, v), base + h, f.z(u, v));
                        s = bits(hb, 7, 10) < 7 ? STONES[stone] : STONES_2[stone];
                        boolean window = h == 1 && (edgeV ? u % 3 == 2 && u < w - 2 && Math.abs(u - door) > 1 : v % 3 == 2 && v < d - 2);
                        if (window) {
                            s = PANE;
                        }
                    }
                    pen.set(f, u, base + h, v, s);
                }
            }
        }
        BlockState doorState = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, f.back())
                .setValue(DoorBlock.HINGE, bits(seed, 44, 2) == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
        pen.set(f, door, base, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        pen.set(f, door, base + 1, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        pen.set(f, door, base + 2, 0, Blocks.STONE_BRICKS.defaultBlockState());
        pen.set(f, door, GROUND, -1, Blocks.STONE_BRICKS.defaultBlockState());
        pen.set(f, door, GROUND + 1, -1, Pen.AIR);
        if (grand) {
            // a great house has a double door under a little porch roof
            pen.set(f, door + 1, base, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
            pen.set(f, door + 1, base + 1, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.RIGHT));
            pen.set(f, door, base, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
            pen.set(f, door, base + 1, 0, doorState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT));
            pen.set(f, door + 1, base + 2, 0, Blocks.STONE_BRICKS.defaultBlockState());
            pen.set(f, door + 1, GROUND, -1, Blocks.STONE_BRICKS.defaultBlockState());
            pen.set(f, door + 1, GROUND + 1, -1, Pen.AIR);
        }
        // a few things inside
        pen.set(f, 1, base, d - 2, Blocks.BARREL.defaultBlockState());
        pen.set(f, w - 2, base, d - 2, bits(seed, 48, 2) == 0 ? Blocks.CRAFTING_TABLE.defaultBlockState() : Blocks.SMOKER.defaultBlockState());
        pen.set(f, w / 2, base + 2, d / 2, ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));

        // ---- the upper floors: timber frames and plaster, a step out over the street ----
        int v00 = jetty ? -1 : 0;
        int y = base + 3;
        for (int floor = 1; floor < floors; floor++) {
            // the floor's beams all round, the floor itself
            pen.box(f, 0, y, v00, w - 1, y, d - 1, PLANKS);
            pen.box(f, 0, y, v00, w - 1, y, v00, beamU);
            pen.box(f, 0, y, d - 1, w - 1, y, d - 1, beamU);
            pen.box(f, 0, y, v00, 0, y, d - 1, beamV);
            pen.box(f, w - 1, y, v00, w - 1, y, d - 1, beamV);
            if (jetty && floor == 1) {
                // brackets under the step
                for (int u = 0; u < w; u += 3) {
                    pen.set(f, u, y - 1, -1, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, f.back())
                            .setValue(StairBlock.HALF, Half.TOP));
                }
                pen.set(f, w - 1, y - 1, -1, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, f.back())
                        .setValue(StairBlock.HALF, Half.TOP));
            }
            pen.box(f, 1, y + 1, v00 + 1, w - 2, y + 3, d - 2, Pen.AIR);
            for (int h = 1; h <= 3; h++) {
                for (int u = 0; u < w; u++) {
                    wallCell(pen, f, u, y + h, v00, u, w, h, seed + floor * 31L, 0, plaster, post, beamU);
                    wallCell(pen, f, u, y + h, d - 1, u, w, h, seed + floor * 31L, 1, plaster, post, beamU);
                }
                for (int v = v00 + 1; v < d - 1; v++) {
                    wallCell(pen, f, 0, y + h, v, v - v00, d - v00, h, seed + floor * 31L, 2, plaster, post, beamV);
                    wallCell(pen, f, w - 1, y + h, v, v - v00, d - v00, h, seed + floor * 31L, 3, plaster, post, beamV);
                }
            }
            y += 4;
        }
        // the plate under the roof
        pen.box(f, 0, y, v00, w - 1, y, d - 1, PLANKS);
        pen.box(f, 0, y, v00, w - 1, y, v00, beamU);
        pen.box(f, 0, y, d - 1, w - 1, y, d - 1, beamU);
        pen.box(f, 0, y, v00, 0, y, d - 1, beamV);
        pen.box(f, w - 1, y, v00, w - 1, y, d - 1, beamV);

        // ---- the roof ----
        boolean steep = !grand && bits(seed, 50, 3) != 0;
        if (ridgeAcross) {
            // the gable faces the street: the frame turned, the ridge running front to back
            Pen.Frame turned = new Pen.Frame(f.x(0, v00), f.z(0, v00), f.back(), f.right());
            roof(pen, turned, d - v00, w, y + 1, tiles, steep, plaster, post, seed);
        } else {
            Pen.Frame own = new Pen.Frame(f.x(0, v00), f.z(0, v00), f.right(), f.back());
            roof(pen, own, w, d - v00, y + 1, tiles, steep, plaster, post, seed);
        }

        // ---- the front's trimmings ----
        int lampU = door > 1 ? door - 1 : door + 2;
        if (jetty) {
            pen.set(f, lampU, base + 2, -1, ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        } else {
            pen.set(f, lampU, base + 3, -1, Blocks.DARK_OAK_FENCE.defaultBlockState());
            pen.set(f, lampU, base + 2, -1, ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        int trim = bits(seed, 54, 8);
        int upper = base + 3 + 3;
        if (trim < 3 || grand) {
            // the kingdom's banner on the upper wall
            int bu = grand ? 2 : Math.min(w - 2, Math.max(1, door + (door < w / 2 ? 3 : -3)));
            pen.set(f, bu, upper, v00 - 1, ModBlocks.LATVERIA_BANNER.get().defaultBlockState().setValue(WallBannerBlock.FACING, f.front()));
            if (grand) {
                pen.set(f, w - 3, upper, v00 - 1, ModBlocks.LATVERIA_BANNER.get().defaultBlockState().setValue(WallBannerBlock.FACING, f.front()));
            }
        }
        if ((trim >= 5 || grand) && w >= 9) {
            // a balcony before the upper floor's middle: a platform on brackets, a rail, a door to it
            int mid = w / 2;
            int by = base + 3;
            pen.box(f, mid - 1, by, v00 - 1, mid + 1, by, v00 - 1, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            pen.box(f, mid - 1, by + 1, v00 - 1, mid + 1, by + 1, v00 - 1, Blocks.IRON_BARS.defaultBlockState());
            pen.set(f, mid, by + 1, v00, Pen.AIR);
            pen.set(f, mid, by + 2, v00, Pen.AIR);
            pen.set(f, mid, by + 3, v00, beamU);
        }
    }

    /** One block of an upper wall: a post, a brace, a window or plaster, by where it is along its wall. */
    private static void wallCell(Pen pen, Pen.Frame f, int u, int y, int v, int along, int length, int h, long seed, int side,
                                 BlockState plaster, BlockState post, BlockState beam) {
        BlockState s;
        if (along == 0 || along == length - 1 || along % 3 == 0 && along < length - 2) {
            s = post;
        } else {
            int bay = along / 3;
            int cell = along % 3 - 1;
            int pattern = bits(hash(seed, bay, side), 9, 6);
            boolean last = along >= length - 2 && along % 3 == 0;
            if (last) {
                s = plaster;
            } else if (pattern <= 1) {
                // a window of two panes
                s = h == 2 ? PANE : plaster;
            } else if (pattern == 2) {
                s = (cell == 0 ? h == 1 : h == 2) ? beam.getBlock().defaultBlockState() : plaster;
            } else if (pattern == 3) {
                s = (cell == 0 ? h == 2 : h == 1) ? beam.getBlock().defaultBlockState() : plaster;
            } else if (pattern == 4) {
                s = h == 2 ? beam : plaster;
            } else {
                s = plaster;
            }
        }
        pen.set(f, u, y, v, s);
    }

    /**
     * A gabled roof over the rectangle (0..length-1 along the ridge, 0..span-1 across) of a frame, from height y: tiles
     * rising from both eaves (one step out over the walls) to the ridge, steeply or at 45 degrees; the gables under it
     * closed with timber and plaster; snow in patches and along the ridge; a chimney.
     */
    private static void roof(Pen pen, Pen.Frame f, int length, int span, int y, int tiles, boolean steep, BlockState plaster,
                             BlockState post, long seed) {
        BlockState stairs = ROOF_STAIRS[tiles].defaultBlockState();
        BlockState block = ROOF_BLOCKS[tiles];
        int rise = steep ? 2 : 1;
        int rows = span + 2;
        int half = rows / 2;
        // The tiles of step s (0 the eave, a step out past the wall and level with its plate) are at y - 1 + s * rise.
        for (int s = 0; s < half; s++) {
            int near = -1 + s;
            int far = span - s;
            int top = y - 1 + s * rise;
            for (int a = -1; a <= length; a++) {
                long hs = hash(f.x(a, near) >> 1, f.z(a, near) >> 1, 808);
                boolean snowy = bits(hs, 6, 10) < 3 + (s >= half - 2 ? 3 : 0);
                BlockState tile = snowy ? SNOW_STAIRS_BASE : stairs;
                pen.set(f, a, top, near, tile.setValue(StairBlock.FACING, f.back()));
                pen.set(f, a, top, far, tile.setValue(StairBlock.FACING, f.front()));
                if (steep && s > 0) {
                    pen.set(f, a, top - 1, near, block);
                    pen.set(f, a, top - 1, far, block);
                }
            }
            // the gables: closed up to the tiles, timber under the slope
            for (int end = 0; end < 2 && s >= 1; end++) {
                int a = end == 0 ? 0 : length - 1;
                int under = top - rise;
                for (int yy = y; yy <= under; yy++) {
                    BlockState fill = yy == under || near % 3 == 0 ? post : plaster;
                    pen.set(f, a, yy, near, fill);
                    pen.set(f, a, yy, far, fill);
                }
            }
        }
        int ridgeY = y - 1 + (half - 1) * rise;
        if (rows % 2 == 1) {
            // the ridge: a row of tiles level with the last steps, snow lying along it
            int mid = half - 1;
            for (int a = -1; a <= length; a++) {
                pen.set(f, a, ridgeY, mid, block);
                if (steep) {
                    pen.set(f, a, ridgeY - 1, mid, block);
                }
                pen.set(f, a, ridgeY + 1, mid, SNOW.setValue(SnowLayerBlock.LAYERS, 1 + bits(hash(a, mid, seed), 4, 2)));
            }
            for (int end = 0; end < 2; end++) {
                int a = end == 0 ? 0 : length - 1;
                for (int yy = y; yy < ridgeY - (steep ? 1 : 0); yy++) {
                    pen.set(f, a, yy, mid, post);
                }
                // a little window high in the gable
                if (ridgeY - y >= 4) {
                    pen.set(f, a, y + 1, mid, PANE);
                }
            }
        }
        // the chimney: bricks up through the slope near one end, a fire's smoke on top
        int ca = 2 + bits(seed, 58, Math.max(1, length - 4));
        int cs = Math.max(1, half - 2);
        int cTop = ridgeY + 2;
        if (ca == length / 2) {
            ca++;
        }
        for (int yy = y; yy <= cTop; yy++) {
            pen.set(f, ca, yy, -1 + cs, Blocks.BRICKS.defaultBlockState());
        }
        if (bits(seed, 60, 2) == 0) {
            pen.set(f, ca, cTop + 1, -1 + cs, Blocks.CAMPFIRE.defaultBlockState());
        } else {
            pen.set(f, ca, cTop + 1, -1 + cs, Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
    }
}
