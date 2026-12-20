package com.kolodkingal.enhanced.latveria.world;

import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.AVENUE;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.CELL;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.GROUND;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.LOT;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.WALL;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.WALL_HEIGHT;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.WALL_THICK;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.bits;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.hash;

/**
 * The town of Latveria round the castle (3.29), as in the film's picture through the gate: the city wall with its
 * towers and the great arched gate one arrives under, cobbled avenues with green lanterns on posts and Doom's banners,
 * the lots of houses ({@link LatveriaHouses}), and the market square before the castle: the food stalls under their
 * awnings, the fountain, two statues of Doom on plinths, the clock tower with its green dome.
 */
final class LatveriaTown {
    private static final BlockState BRICKS = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState[] WALL_STONES = {Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
            Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.ANDESITE.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.TUFF_BRICKS.defaultBlockState()};
    private static final BlockState LANTERN = ModBlocks.LATVERIA_LANTERN.get().defaultBlockState();
    private static final BlockState LANTERN_DOWN = LANTERN.setValue(LanternBlock.HANGING, true);
    private static final BlockState POST = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
    /** The gatehouse: its half width, its front and back (z), the top of its walls; the arch's half width and spring. */
    static final int GATE_HALF = 10;
    static final int GATE_NORTH = -WALL - 6;
    static final int GATE_SOUTH = -WALL + 4;
    static final int GATE_TOP = GROUND + 18;
    static final int ARCH_HALF = 5;
    static final int ARCH_SPRING = GROUND + 7;

    private LatveriaTown() {
    }

    static void draw(Pen pen) {
        if (!pen.touches(-WALL - 8, -WALL - 8, WALL + 8, WALL + 8)) {
            return;
        }
        wall(pen);
        gate(pen);
        lots(pen);
        market(pen);
        lamps(pen);
    }

    private static BlockState stone(int x, int y, int z) {
        return WALL_STONES[bits(hash(x, y, z), 13, WALL_STONES.length)];
    }

    // ---- the wall ----

    /** The city wall: three thick, battlements and a walk on top, a square tower every 32 blocks and at the corners. */
    private static void wall(Pen pen) {
        for (int x = pen.minX; x <= pen.maxX; x++) {
            for (int z = pen.minZ; z <= pen.maxZ; z++) {
                int out = LatveriaPlan.outside(x, z);
                if (out > 0 || out <= -WALL_THICK) {
                    continue;
                }
                if (inGate(x, z)) {
                    continue;
                }
                for (int y = GROUND + 1; y <= GROUND + WALL_HEIGHT; y++) {
                    pen.set(x, y, z, stone(x, y, z));
                }
                boolean outer = out == 0;
                boolean inner = out == -(WALL_THICK - 1);
                if (outer || inner) {
                    int along = Math.abs(x) >= Math.abs(z) ? z : x;
                    if ((along & 1) == 0) {
                        pen.set(x, GROUND + WALL_HEIGHT + 1, z, outer ? BRICKS : Blocks.STONE_BRICK_WALL.defaultBlockState());
                    }
                }
            }
        }
        // the towers
        for (int t = -4; t <= 4; t++) {
            int a = t * 32;
            int[][] centres = {{a, -WALL + 1}, {a, WALL - 1}, {-WALL + 1, a}, {WALL - 1, a}};
            for (int[] c : centres) {
                if (Math.abs(c[0]) <= GATE_HALF + 4 && c[1] < 0 && Math.abs(c[1]) > WALL - 4) {
                    continue;
                }
                tower(pen, c[0], c[1], 3, GROUND + WALL_HEIGHT + 6, hash(c[0], c[1], 31));
            }
        }
    }

    /** A square tower of the wall: stone, slit windows, battlements, a steep pyramid roof of dark tiles, a green flag. */
    static void tower(Pen pen, int cx, int cz, int half, int top, long seed) {
        if (!pen.touches(cx - half - 1, cz - half - 1, cx + half + 1, cz + half + 1)) {
            return;
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                boolean edge = Math.abs(dx) == half || Math.abs(dz) == half;
                for (int y = GROUND + 1; y <= top; y++) {
                    BlockState s = edge ? stone(cx + dx, y, cz + dz) : Pen.AIR;
                    if (edge && (dx == 0 || dz == 0) && y % 5 == 0 && y < top - 1) {
                        s = Blocks.IRON_BARS.defaultBlockState();
                    }
                    if (y == top) {
                        s = Blocks.SPRUCE_PLANKS.defaultBlockState();
                    }
                    pen.set(cx + dx, y, cz + dz, s);
                }
            }
        }
        // the roof: a steep pyramid, a ring of eaves
        BlockState tile = bits(seed, 3, 2) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.BRICKS.defaultBlockState();
        for (int s = 0; s <= half + 1; s++) {
            int r = half + 1 - s;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == r) {
                        pen.set(cx + dx, top + 1 + s * 2, cz + dz, tile);
                        pen.set(cx + dx, top + 2 + s * 2, cz + dz, tile);
                    }
                }
            }
        }
        int tip = top + 3 + (half + 1) * 2;
        pen.set(cx, tip, cz, Blocks.SPRUCE_FENCE.defaultBlockState());
        pen.set(cx, tip + 1, cz, Blocks.SPRUCE_FENCE.defaultBlockState());
        pen.set(cx, tip + 2, cz, Blocks.GREEN_WOOL.defaultBlockState());
        pen.set(cx + 1, tip + 2, cz, Blocks.GREEN_WOOL.defaultBlockState());
        pen.set(cx, top - 1, cz, LANTERN_DOWN);
    }

    // ---- the gate ----

    static boolean inGate(int x, int z) {
        return Math.abs(x) <= GATE_HALF && z >= GATE_NORTH && z <= GATE_SOUTH;
    }

    /** Whether (x, y) is under the gate's arch (a round arch {@link #ARCH_HALF} wide springing at {@link #ARCH_SPRING}). */
    static boolean underArch(int x, int y, double grow) {
        if (y <= GROUND) {
            return false;
        }
        return Math.abs(x) <= ARCH_HALF + grow && (y <= ARCH_SPRING || Math.hypot(x, y - ARCH_SPRING) <= ARCH_HALF + 0.5 + grow);
    }

    /**
     * The city gate: a deep gatehouse of old stone, a round arch through it (one arrives under it, looking down the
     * avenue at the castle), a vault of brick over the passage, green lanterns on iron brackets at its sides, Doom's
     * banners on its inner face, two turrets on top.
     */
    private static void gate(Pen pen) {
        if (!pen.touches(-GATE_HALF - 4, GATE_NORTH - 2, GATE_HALF + 4, GATE_SOUTH + 2)) {
            return;
        }
        for (int x = -GATE_HALF; x <= GATE_HALF; x++) {
            for (int z = GATE_NORTH; z <= GATE_SOUTH; z++) {
                if (!pen.has(x, z)) {
                    continue;
                }
                boolean face = z == GATE_NORTH || z == GATE_SOUTH;
                pen.set(x, GROUND, z, LatveriaGenerator.cobble(hash(x, z, 4111)));
                for (int y = GROUND + 1; y <= GATE_TOP; y++) {
                    BlockState s;
                    if (underArch(x, y, 0)) {
                        s = Pen.AIR;
                    } else if (face && underArch(x, y, 1.2)) {
                        // the arch's voussoirs: dressed stone round the opening
                        s = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                    } else if (!face && underArch(x, y, 1.0)) {
                        s = Blocks.BRICKS.defaultBlockState();
                    } else {
                        s = stone(x, y, z);
                    }
                    pen.set(x, y, z, s);
                }
                // battlements
                boolean rim = Math.abs(x) == GATE_HALF || face;
                if (rim && ((x + z) & 1) == 0) {
                    pen.set(x, GATE_TOP + 1, z, BRICKS);
                }
            }
        }
        // a string course and machicolations over the arch, outside and in
        for (int x = -GATE_HALF; x <= GATE_HALF; x++) {
            pen.set(x, ARCH_SPRING + ARCH_HALF + 3, GATE_NORTH - 1, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            pen.set(x, ARCH_SPRING + ARCH_HALF + 3, GATE_SOUTH + 1, Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.TOP));
        }
        for (int side = -1; side <= 1; side += 2) {
            // lanterns on brackets at the sides of the arch, both faces, and inside the passage
            for (int z : new int[]{GATE_NORTH - 1, GATE_SOUTH + 1}) {
                int dz = z < GATE_NORTH ? 1 : -1;
                pen.set(side * (ARCH_HALF + 2), GROUND + 5, z, Blocks.IRON_BARS.defaultBlockState());
                pen.set(side * (ARCH_HALF + 2), GROUND + 4, z, LANTERN_DOWN);
                pen.set(side * (ARCH_HALF + 2), GROUND + 5, z + dz, BRICKS);
            }
            for (int z = GATE_NORTH + 2; z <= GATE_SOUTH - 2; z += 4) {
                pen.set(side * ARCH_HALF, GROUND + 5, z, LANTERN_DOWN);
                pen.set(side * ARCH_HALF, GROUND + 6, z, Blocks.IRON_BARS.defaultBlockState());
            }
            // banners on the inner face, over the town
            pen.set(side * (ARCH_HALF + 3), GROUND + 12, GATE_SOUTH + 1, ModBlocks.LATVERIA_BANNER.get().defaultBlockState()
                    .setValue(WallBannerBlock.FACING, Direction.SOUTH));
            pen.set(side * (ARCH_HALF + 3), GROUND + 12, GATE_NORTH - 1, ModBlocks.LATVERIA_BANNER.get().defaultBlockState()
                    .setValue(WallBannerBlock.FACING, Direction.NORTH));
            // the turrets on top
            tower(pen, side * (GATE_HALF - 2), GATE_NORTH + 2, 2, GATE_TOP + 5, hash(side, 7, 77));
        }
        // the road's snow is swept from the passage; benches for the guards inside
        pen.set(-ARCH_HALF, GROUND + 1, GATE_SOUTH - 1, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        pen.set(ARCH_HALF, GROUND + 1, GATE_SOUTH - 1, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
    }

    // ---- the lots ----

    /** Every lot of houses that reaches into this chunk. */
    private static void lots(Pen pen) {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int i = 0; i < 5; i++) {
                    for (int k = 0; k < 5; k++) {
                        if (!LatveriaPlan.built(i, k, sx, sz)) {
                            continue;
                        }
                        int ox = sx * (AVENUE + 1 + i * CELL);
                        int oz = sz * (AVENUE + 1 + k * CELL);
                        Pen.Frame frame = new Pen.Frame(ox, oz, sx > 0 ? Direction.EAST : Direction.WEST, sz > 0 ? Direction.SOUTH : Direction.NORTH);
                        if (!pen.touches(frame, -3, -3, LOT + 2, LOT + 2)) {
                            continue;
                        }
                        LatveriaHouses.lot(pen, frame, hash(i * sx, k * sz, 2903));
                    }
                }
            }
        }
    }

    // ---- the market square ----

    private static void market(Pen pen) {
        if (!pen.touches(-LatveriaPlan.PLAZA, LatveriaPlan.MARKET_NORTH, LatveriaPlan.PLAZA, LatveriaPlan.MARKET_SOUTH)) {
            return;
        }
        // the square's paving: dressed stone in rings round the fountain
        for (int x = pen.minX; x <= pen.maxX; x++) {
            for (int z = pen.minZ; z <= pen.maxZ; z++) {
                if (!LatveriaPlan.inMarket(x, z)) {
                    continue;
                }
                double r = Math.hypot(x - LatveriaPlan.FOUNTAIN.getX(), z - LatveriaPlan.FOUNTAIN.getZ());
                if (r < 14 && ((int) r) % 4 == 3) {
                    pen.set(x, GROUND, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
                } else if (r < 14) {
                    pen.set(x, GROUND, z, (x + z & 1) == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }
        fountain(pen);
        for (int i = 4; i < 6; i++) {
            BlockPos at = LatveriaPlan.STATUES[i];
            LatveriaCastle.statue(pen, at, GROUND + 1, Direction.NORTH, false);
        }
        for (LatveriaPlan.Stall stall : LatveriaPlan.STALLS) {
            stall(pen, stall);
        }
        clockTower(pen);
    }

    /** The fountain in the middle of the square: a round basin, water, a column with a green lantern. */
    private static void fountain(Pen pen) {
        BlockPos c = LatveriaPlan.FOUNTAIN;
        if (!pen.touches(c.getX() - 6, c.getZ() - 6, c.getX() + 6, c.getZ() + 6)) {
            return;
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.hypot(dx, dz);
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                if (r <= 5.4 && r > 4.4) {
                    pen.set(x, GROUND + 1, z, Blocks.STONE_BRICKS.defaultBlockState());
                    pen.set(x, GROUND + 2, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                } else if (r <= 4.4) {
                    pen.set(x, GROUND, z, Blocks.STONE_BRICKS.defaultBlockState());
                    pen.set(x, GROUND + 1, z, Blocks.WATER.defaultBlockState());
                }
            }
        }
        for (int y = GROUND + 1; y <= GROUND + 4; y++) {
            pen.set(c.getX(), y, c.getZ(), y == GROUND + 4 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICK_WALL.defaultBlockState());
        }
        pen.box(c.getX() - 1, GROUND + 3, c.getZ() - 1, c.getX() + 1, GROUND + 3, c.getZ() + 1, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        pen.set(c.getX(), GROUND + 3, c.getZ(), Blocks.STONE_BRICKS.defaultBlockState());
        pen.set(c.getX(), GROUND + 5, c.getZ(), LANTERN);
    }

    /**
     * A food stall: a counter of planks with the goods on it, four posts, a striped awning; crates and barrels behind
     * where its keeper stands.
     */
    private static void stall(Pen pen, LatveriaPlan.Stall stall) {
        BlockPos c = stall.counter();
        if (!pen.touches(c.getX() - 4, c.getZ() - 4, c.getX() + 4, c.getZ() + 4)) {
            return;
        }
        Direction front = stall.facing();
        Direction back = front.getOpposite();
        Direction side = front.getClockWise();
        long seed = hash(c.getX(), c.getZ(), 55);
        BlockState stripeA = bits(seed, 3, 3) == 0 ? Blocks.RED_WOOL.defaultBlockState() : bits(seed, 3, 3) == 1
                ? Blocks.GREEN_WOOL.defaultBlockState() : Blocks.BROWN_WOOL.defaultBlockState();
        BlockState stripeB = Blocks.WHITE_WOOL.defaultBlockState();
        int y = GROUND + 1;
        for (int s = -2; s <= 2; s++) {
            BlockPos counter = c.relative(side, s);
            // the counter, the goods on it
            if (Math.abs(s) <= 1) {
                pen.set(counter.getX(), y, counter.getZ(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                pen.set(counter.getX(), y + 1, counter.getZ(), goods(stall.goods(), s));
            } else {
                pen.set(counter.getX(), y, counter.getZ(), Blocks.BARREL.defaultBlockState());
            }
            BlockPos rear = counter.relative(back, 2);
            if (Math.abs(s) == 2) {
                // the posts: on the counter's barrels in front, from the ground behind
                for (int h = 1; h <= 2; h++) {
                    pen.set(counter.getX(), y + h, counter.getZ(), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
                for (int h = 0; h <= 3; h++) {
                    pen.set(rear.getX(), y + h, rear.getZ(), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            } else if (s != 0) {
                pen.set(rear.getX(), y, rear.getZ(), (s & 1) == 0 ? Blocks.HAY_BLOCK.defaultBlockState() : Blocks.BARREL.defaultBlockState());
            }
            // the awning: stripes running front to back, sloping down over the buyers
            BlockState stripe = (s & 1) == 0 ? stripeA : stripeB;
            for (int d = -1; d <= 2; d++) {
                BlockPos a = counter.relative(back, d);
                pen.set(a.getX(), d <= 0 ? y + 3 : y + 4, a.getZ(), stripe);
            }
        }
        // a lantern under the awning
        BlockPos lamp = c.relative(back, 1);
        pen.set(lamp.getX(), y + 2, lamp.getZ(), LANTERN_DOWN);
    }

    /** What lies on a stall's counter: apples, bread, cabbages and pumpkins, honey and cakes. */
    private static BlockState goods(int kind, int s) {
        BlockState basket = ModBlocks.LATVERIA_BASKET.get().defaultBlockState();
        return switch (kind) {
            case 0 -> basket.setValue(BasketBlock.GOODS, s == 0 ? BasketBlock.APPLES : BasketBlock.PEARS);
            case 1 -> s == 0 ? Blocks.HAY_BLOCK.defaultBlockState() : basket.setValue(BasketBlock.GOODS, BasketBlock.BREAD);
            case 2 -> s == 0 ? Blocks.PUMPKIN.defaultBlockState() : basket.setValue(BasketBlock.GOODS, BasketBlock.CABBAGES);
            default -> s == 0 ? Blocks.CAKE.defaultBlockState() : basket.setValue(BasketBlock.GOODS, BasketBlock.CHEESE);
        };
    }

    /**
     * The clock tower on the east side of the square: a tall square tower of pale stone, a clock on each face (white
     * dial, black hands), a gallery, a green dome and a spire.
     */
    private static void clockTower(Pen pen) {
        BlockPos c = LatveriaPlan.CLOCK;
        int half = 4;
        if (!pen.touches(c.getX() - half - 2, c.getZ() - half - 2, c.getX() + half + 2, c.getZ() + half + 2)) {
            return;
        }
        int top = GROUND + 30;
        int dial = GROUND + 24;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                boolean edge = ax == half || az == half;
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                for (int y = GROUND + 1; y <= top; y++) {
                    BlockState s;
                    if (!edge) {
                        s = y == top ? Blocks.STONE_BRICKS.defaultBlockState() : Pen.AIR;
                    } else if (ax == half && az == half) {
                        s = Blocks.POLISHED_DIORITE.defaultBlockState();
                    } else if (y % 7 == 0) {
                        s = Blocks.SMOOTH_STONE.defaultBlockState();
                    } else {
                        int along = ax == half ? dz : dx;
                        double r = Math.hypot(along, y - dial);
                        if (r <= 3.2) {
                            boolean hand = along == 0 && y >= dial && y <= dial + 2 || y == dial && along >= 0 && along <= 2;
                            boolean tick = r > 2.4 && (along == 0 || y == dial);
                            s = hand || tick ? Blocks.BLACK_CONCRETE.defaultBlockState() : r > 2.6 ? Blocks.GOLD_BLOCK.defaultBlockState()
                                    : Blocks.WHITE_CONCRETE.defaultBlockState();
                        } else if (Math.abs(along) <= 1 && y > GROUND + 4 && y < dial - 6 && y % 7 >= 2 && y % 7 <= 5) {
                            s = Blocks.GLASS_PANE.defaultBlockState();
                        } else if (Math.abs(along) <= 1 && y <= GROUND + 3 && ax == half && dx < 0) {
                            s = Pen.AIR;
                        } else {
                            s = Blocks.CALCITE.defaultBlockState();
                        }
                    }
                    pen.set(x, y, z, s);
                }
            }
        }
        // the gallery round the top and the dome
        for (int dx = -half - 1; dx <= half + 1; dx++) {
            for (int dz = -half - 1; dz <= half + 1; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == half + 1) {
                    pen.set(c.getX() + dx, top, c.getZ() + dz, Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                    pen.set(c.getX() + dx, top + 1, c.getZ() + dz, Blocks.IRON_BARS.defaultBlockState());
                }
            }
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) == half && Math.abs(dz) == half) {
                    for (int y = top + 1; y <= top + 4; y++) {
                        pen.set(c.getX() + dx, y, c.getZ() + dz, Blocks.POLISHED_DIORITE.defaultBlockState());
                    }
                }
                double r = Math.hypot(dx, dz);
                for (int up = 0; up <= half + 1; up++) {
                    double rr = Math.sqrt(Math.max(0, (half + 0.5) * (half + 0.5) - up * up * 1.0));
                    if (r <= rr && r > rr - 1.3) {
                        pen.set(c.getX() + dx, top + 5 + up, c.getZ() + dz, Blocks.DARK_PRISMARINE.defaultBlockState());
                    }
                }
            }
        }
        for (int y = top + 5 + half + 1; y <= top + 5 + half + 5; y++) {
            pen.set(c.getX(), y, c.getZ(), y < top + 5 + half + 4 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : Blocks.LIGHTNING_ROD.defaultBlockState());
        }
        pen.set(c.getX(), top + 4, c.getZ(), Blocks.BELL.defaultBlockState());
    }

    // ---- the lamps of the avenues ----

    /** Green lanterns on black posts along both avenues, Doom's banner on every other post. */
    private static void lamps(Pen pen) {
        for (int along = -(WALL - 6); along <= WALL - 6; along += 12) {
            for (int side = -1; side <= 1; side += 2) {
                // the avenue north-south (x = side * AVENUE) and the one east-west (z = side * AVENUE)
                lamp(pen, side * AVENUE, along, side < 0 ? Direction.EAST : Direction.WEST, along % 24 == 0);
                lamp(pen, along, side * AVENUE, side < 0 ? Direction.SOUTH : Direction.NORTH, along % 24 == 0);
            }
        }
    }

    private static void lamp(Pen pen, int x, int z, Direction toStreet, boolean banner) {
        if (!pen.has(x, z) || LatveriaPlan.inPlaza(x, z) || LatveriaPlan.inMarket(x, z) || inGate(x, z)
                || LatveriaPlan.outside(x, z) > -WALL_THICK - 1) {
            return;
        }
        for (int y = GROUND + 1; y <= GROUND + 4; y++) {
            pen.set(x, y, z, POST);
        }
        pen.set(x, GROUND + 5, z, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        int lx = x + toStreet.getStepX();
        int lz = z + toStreet.getStepZ();
        if (pen.has(lx, lz)) {
            pen.set(lx, GROUND + 5, lz, Blocks.IRON_BARS.defaultBlockState());
            pen.set(lx, GROUND + 4, lz, LANTERN_DOWN);
        }
        if (banner) {
            int bx = x - toStreet.getStepX();
            int bz = z - toStreet.getStepZ();
            if (pen.has(bx, bz) && pen.get(bx, GROUND + 4, bz).isAir()) {
                pen.set(bx, GROUND + 4, bz, ModBlocks.LATVERIA_BANNER.get().defaultBlockState().setValue(WallBannerBlock.FACING, toStreet.getOpposite()));
            }
        }
    }
}
