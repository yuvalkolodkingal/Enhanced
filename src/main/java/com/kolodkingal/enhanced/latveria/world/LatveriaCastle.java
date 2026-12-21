package com.kolodkingal.enhanced.latveria.world;

import com.kolodkingal.enhanced.latveria.Latveria;
import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.jetbrains.annotations.Nullable;

import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.GROUND;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.HALL_CEILING;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.HALL_FLOOR;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.KEEP_X;
import static com.kolodkingal.enhanced.latveria.world.LatveriaPlan.KEEP_Z;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.bits;
import static com.kolodkingal.enhanced.latveria.world.LatveriaTerrain.hash;

/**
 * Castle Doom (3.29), in the middle of the town, as the film shows it: a black monolith some 150 blocks tall, split
 * down its face by a narrow slit that glows green from the door to the sky (at the top the slit cuts the tower into two
 * slabs, the eastern one lower and slanting); high in its face a great round green window with Doom's mask in it. It
 * stands on a stepped plaza with four giant statues of Doom round it. On its back a huge round-headed window of green
 * glass lights the throne hall inside: pillars, a runner to the stepped dais, the giant throne of Doom with the window
 * behind it, braziers, the trophies on their pedestals along the walls and the family's tapestry on the west wall over
 * its own steps, between two fire braziers.
 *
 * <p>The tower's shell is a function of place ({@link #shell}); what stands in the hall is drawn after it, through a
 * {@link Pen} cut to the chunk.
 */
final class LatveriaCastle {
    /** The top of the western slab, of the eastern slab at the slit (it slants down outwards), of the slit itself. */
    static final int TOP_WEST = GROUND + 152;
    static final int TOP_EAST = GROUND + 148;
    static final int SLIT_TOP = GROUND + 130;
    /** The great round window of the face: its centre's height and its radius. */
    static final int EMBLEM_Y = GROUND + 112;
    static final double EMBLEM_R = 7.5;
    /** The door in the north face: half width, top. */
    static final int DOOR_HALF = 2;
    static final int DOOR_TOP = HALL_FLOOR + 7;
    /** The great window behind the throne: half width, bottom, the centre of its round head (its radius is the half width). */
    static final int WINDOW_HALF = 8;
    static final int WINDOW_FROM = HALL_FLOOR + 5;
    static final int WINDOW_ARCH = HALL_FLOOR + 26;
    /** The interior's half sizes (the walls are two thick). */
    static final int IN_X = KEEP_X - 2;
    static final int IN_Z = KEEP_Z - 2;

    private static final BlockState BLACKSTONE = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState RAW_BLACKSTONE = Blocks.BLACKSTONE.defaultBlockState();
    private static final BlockState BLACK_BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    private static final BlockState DEEP_TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState DEEP_BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState POLISHED = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState BASALT = Blocks.POLISHED_BASALT.defaultBlockState();
    private static final BlockState SMOOTH_BASALT = Blocks.SMOOTH_BASALT.defaultBlockState();
    private static final BlockState GLOW = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
    private static final BlockState LIME_GLASS = Blocks.LIME_STAINED_GLASS.defaultBlockState();
    private static final BlockState GREEN_GLASS = Blocks.GREEN_STAINED_GLASS.defaultBlockState();
    private static final BlockState BLACK_GLASS = Blocks.BLACK_STAINED_GLASS.defaultBlockState();
    private static final BlockState EMERALD = Blocks.EMERALD_BLOCK.defaultBlockState();
    private static final BlockState METAL = Blocks.NETHERITE_BLOCK.defaultBlockState();

    /**
     * Doom's mask in the great round window, nine wide and ten high ({@code G} glows green, {@code .} is the dark
     * glass round it): the face plate, the eye slits, the ridge of the nose, the grille of the mouth.
     */
    private static final String[] MASK = {
            "..GGGGG..",
            ".GGGGGGG.",
            ".GGGGGGG.",
            ".G..G..G.",
            ".GGGGGGG.",
            ".GGG.GGG.",
            ".GGGGGGG.",
            ".G.G.G.G.",
            "..GGGGG..",
            "...GGG..."};

    private LatveriaCastle() {
    }

    /** The highest block of the castle's shell over a column. */
    static int bound(int x, int z) {
        if (Math.abs(x) <= KEEP_X + 1 && Math.abs(z) <= KEEP_Z + 3) {
            return TOP_WEST + 1;
        }
        return GROUND + 4;
    }

    /** The level of the plaza's steps at a column: 0 on the ground, 3 on top. */
    static int step(int x, int z) {
        int m = Math.max(Math.abs(x), Math.abs(z));
        int level = 0;
        for (int s : LatveriaPlan.STEPS) {
            if (m <= s) {
                level++;
            }
        }
        return level;
    }

    /** The top block of the tower over a column of it: the two slabs and the slit between them. */
    static int top(int x) {
        if (Math.abs(x) <= 1) {
            return SLIT_TOP;
        }
        return x < 0 ? TOP_WEST : TOP_EAST - (x - 2) / 2;
    }

    /**
     * A block of the monolith's skin: smooth black panels (polished blackstone, now and then raw), a seam of polished
     * deepslate every eight blocks up, a line of tiles between the panels every five along, basalt at the corners.
     */
    private static BlockState wall(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (ax >= KEEP_X - 1 && az >= KEEP_Z - 1) {
            return BASALT;
        }
        if (y % 16 == 0) {
            return POLISHED;
        }
        int along = ax >= KEEP_X - 1 ? az : ax;
        if (along == 8 || along == 13) {
            return DEEP_TILES;
        }
        return bits(hash(x, y, z), 9, 14) == 0 ? RAW_BLACKSTONE : BLACKSTONE;
    }

    /** Whether (along the face, y) is inside a pointed arch of a half width, between two heights. */
    private static boolean pointed(int along, int y, int half, int from, int to) {
        int a = Math.abs(along);
        if (a > half || y < from || y > to) {
            return false;
        }
        return y <= to - half || a <= to - y;
    }

    /** Whether (along the face, y) is in the great round-headed window behind the throne (grown by {@code grow}). */
    private static boolean bigWindow(int along, int y, double grow) {
        if (y < WINDOW_FROM - grow || Math.abs(along) > WINDOW_HALF + grow) {
            return false;
        }
        return y <= WINDOW_ARCH || Math.hypot(along, y - WINDOW_ARCH) <= WINDOW_HALF + 0.5 + grow;
    }

    /** The glass of the great window, outer plane: green; inner plane: lime leaded with lines of light. */
    private static BlockState bigWindowGlass(int along, int y, boolean outer) {
        if (outer) {
            return GREEN_GLASS;
        }
        double r = Math.hypot(along, y - WINDOW_ARCH);
        boolean ring = y > WINDOW_ARCH && Math.abs(r - 4.5) < 0.5;
        boolean lead = along % 4 == 0 && y <= WINDOW_ARCH || (y - WINDOW_FROM) % 6 == 5 && y <= WINDOW_ARCH || ring
                || y > WINDOW_ARCH && along == 0;
        return lead ? GLOW : LIME_GLASS;
    }

    /** The great round window of the face at (x, dy from its centre): a ring of light, dark glass, Doom's mask in green. */
    private static BlockState emblem(int x, int dy, double r) {
        if (r >= 6.0) {
            return GLOW;
        }
        if (r >= 5.2) {
            return BLACKSTONE;
        }
        int col = x + 4;
        int row = 4 - dy;
        if (col >= 0 && col < 9 && row >= 0 && row < MASK.length && MASK[row].charAt(col) == 'G') {
            return LIME_GLASS;
        }
        return BLACK_GLASS;
    }

    /**
     * The tower's shell and the plaza's steps at a place above the town's ground: the block, {@link Pen#AIR} for the
     * hollow of the hall (so nothing else fills it), or null where the castle has nothing.
     */
    @Nullable
    static BlockState shell(int x, int y, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        int m = Math.max(ax, az);
        int level = step(x, z);
        boolean inTower = ax <= KEEP_X && az <= KEEP_Z;
        // ---- the plaza: paving, three steps up ----
        if (y <= GROUND + level) {
            if (y == GROUND + level) {
                if (inTower && ax <= IN_X && az <= IN_Z) {
                    // the hall's floor: polished deepslate in squares, lines of black between them
                    return ax % 4 == 0 || az % 4 == 0 ? BLACK_BRICKS : (x + z & 1) == 0 ? POLISHED : DEEP_TILES;
                }
                if (level == 0) {
                    return (x + z & 1) == 0 ? POLISHED : Blocks.POLISHED_ANDESITE.defaultBlockState();
                }
                boolean line = m % 6 == 0 || ax == az;
                return level == 3 ? (line ? BLACKSTONE : (x + z & 1) == 0 ? POLISHED : DEEP_TILES) : line ? BLACK_BRICKS : DEEP_BRICKS;
            }
            return DEEP_BRICKS;
        }
        // the stairs round each step (one climbs anywhere), their corners whole blocks
        for (int i = 0; i < LatveriaPlan.STEPS.length; i++) {
            if (m == LatveriaPlan.STEPS[i] + 1 && y == GROUND + i + 1) {
                if (ax == az) {
                    return DEEP_BRICKS;
                }
                Direction up = ax > az ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                return Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, up);
            }
        }
        if (y <= HALL_FLOOR) {
            return null;
        }
        if (!inTower) {
            return outside(x, y, z, ax, az);
        }
        int top = top(x);
        if (y > top) {
            return null;
        }
        boolean inside = ax <= IN_X && az <= IN_Z;
        if (inside) {
            if (y < HALL_CEILING) {
                return Pen.AIR;
            }
            if (y == HALL_CEILING) {
                // the hall's ceiling: dark beams, panels of tiles, a green light where the beams cross
                boolean bx = ax % 5 == 0;
                boolean bz = az % 5 == 0;
                if (bx && bz) {
                    return GLOW;
                }
                return bx || bz ? Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, bx ? Direction.Axis.Z : Direction.Axis.X)
                        : DEEP_TILES;
            }
            // above the hall the monolith is hollow, closed by its top
            return y == top ? wall(x, y, z) : null;
        }
        boolean north = z <= -(KEEP_Z - 1) && az >= ax - (KEEP_X - KEEP_Z);
        boolean south = z >= KEEP_Z - 1 && az >= ax - (KEEP_X - KEEP_Z);
        boolean outer = az == KEEP_Z || ax == KEEP_X;
        // ---- the face (north): the door, the slit of light, the great round window ----
        if (north) {
            if (pointed(x, y, DOOR_HALF, HALL_FLOOR + 1, DOOR_TOP)) {
                return Pen.AIR;
            }
            if (pointed(x, y, DOOR_HALF + 1, HALL_FLOOR + 1, DOOR_TOP + 1)) {
                return CHISELED;
            }
            int dy = y - EMBLEM_Y;
            double r = Math.hypot(x, dy);
            if (r < EMBLEM_R) {
                return outer ? emblem(x, dy, r) : GLOW;
            }
            if (ax <= 1 && y > DOOR_TOP + 2) {
                // the slit: cut in one block, its back a line of light between two of green glass
                return outer ? null : x == 0 ? GLOW : LIME_GLASS;
            }
            return wall(x, y, z);
        }
        // ---- the back (south): the great window behind the throne, the slit over it ----
        if (south) {
            if (bigWindow(x, y, 0)) {
                return bigWindowGlass(x, y, outer);
            }
            if (bigWindow(x, y, 1.0)) {
                return CHISELED;
            }
            if (ax <= 1 && y > WINDOW_ARCH + WINDOW_HALF + 3) {
                return outer ? null : x == 0 ? GLOW : LIME_GLASS;
            }
            return wall(x, y, z);
        }
        // ---- the sides: tall narrow slits of green light ----
        if (az == 7 && y > HALL_FLOOR + 10 && (y - GROUND) % 11 < 7) {
            return outer ? LIME_GLASS : GLOW;
        }
        return wall(x, y, z);
    }

    /** What stands round the tower's foot: its black plinth, the porch before the door, the frame of the round window. */
    @Nullable
    private static BlockState outside(int x, int y, int z, int ax, int az) {
        int d = Math.max(ax - KEEP_X, az - KEEP_Z);
        // the frame of the great round window, standing out of the face
        if (z == -(KEEP_Z + 1)) {
            double r = Math.hypot(x, y - EMBLEM_Y);
            if (r >= EMBLEM_R - 0.5 && r < EMBLEM_R + 1.3) {
                return r < EMBLEM_R + 0.4 ? CHISELED : BLACKSTONE;
            }
        }
        // the porch before the door: two basalt pillars, a lintel with lights
        if (z < 0 && az <= KEEP_Z + 3 && ax <= DOOR_HALF + 3) {
            if (ax == DOOR_HALF + 3 && y <= DOOR_TOP + 1) {
                return BASALT;
            }
            if (y == DOOR_TOP + 2) {
                return az == KEEP_Z + 3 && ax % 2 == 0 ? GLOW : BLACK_BRICKS;
            }
            if (y == DOOR_TOP + 3) {
                return ax % 2 == 0 ? CHISELED : Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState();
            }
            return null;
        }
        // the plinth the monolith stands on: two courses wider than the tower
        if (d >= 1 && d <= 2 && ax <= KEEP_X + 2 && az <= KEEP_Z + 2 && y <= HALL_FLOOR + 3 - d) {
            return y == HALL_FLOOR + 3 - d ? Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState() : BLACK_BRICKS;
        }
        return null;
    }

    // ---- what stands in the hall and on the steps ----

    static void furnish(Pen pen) {
        if (!pen.touches(-LatveriaPlan.PLAZA, -LatveriaPlan.PLAZA, LatveriaPlan.PLAZA, LatveriaPlan.PLAZA)) {
            return;
        }
        statues(pen);
        braziersOutside(pen);
        if (!pen.touches(-KEEP_X - 3, -KEEP_Z - 4, KEEP_X + 3, KEEP_Z + 3)) {
            return;
        }
        int floor = HALL_FLOOR;
        int y = floor + 1;
        // the runner from the door to the witches' place: green, edged with black
        for (int z = -IN_Z; z <= -3; z++) {
            pen.set(-1, y, z, Blocks.BLACK_CARPET.defaultBlockState());
            pen.set(0, y, z, Blocks.GREEN_CARPET.defaultBlockState());
            pen.set(1, y, z, Blocks.BLACK_CARPET.defaultBlockState());
        }
        // an inlay in the floor round where the witches stand before the throne: rings of green
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double r = Math.hypot(dx, dz);
                if (Math.abs(r - 6.5) < 0.5) {
                    pen.set(dx, floor, dz, Blocks.GREEN_GLAZED_TERRACOTTA.defaultBlockState());
                } else if (Math.abs(r - 3.0) < 0.5) {
                    pen.set(dx, floor, dz, EMERALD);
                } else if (r < 0.5) {
                    pen.set(dx, floor, dz, GLOW);
                }
            }
        }
        pillars(pen);
        dais(pen);
        throne(pen);
        relics(pen);
        gallery(pen);
        // chandeliers: rings of green lanterns on chains from the ceiling
        BlockState hanging = ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true);
        for (int[] c : new int[][]{{0, -8}, {0, 2}, {-8, -6}, {8, -6}, {-8, 6}, {8, 6}}) {
            for (int d = 1; d <= 9; d++) {
                pen.set(c[0], HALL_CEILING - d, c[1], Blocks.CHAIN.defaultBlockState());
            }
            int ly = HALL_CEILING - 10;
            pen.box(c[0] - 1, ly, c[1] - 1, c[0] + 1, ly, c[1] + 1, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
            pen.set(c[0], ly, c[1], GLOW);
            for (int[] o : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                pen.set(c[0] + o[0], ly - 1, c[1] + o[1], hanging);
            }
        }
        // banners of Doom: outside by the door, inside on the walls between the windows
        for (int side = -1; side <= 1; side += 2) {
            pen.set(side * 6, DOOR_TOP, -KEEP_Z - 1, banner(Direction.NORTH));
            pen.set(side * 12, DOOR_TOP + 4, -KEEP_Z - 1, banner(Direction.NORTH));
            pen.set(side * 5, floor + 9, -IN_Z, banner(Direction.SOUTH));
            pen.set(side * 10, floor + 12, -IN_Z, banner(Direction.SOUTH));
            pen.set(side * 11, floor + 14, IN_Z, banner(Direction.NORTH));
            pen.set(side * IN_X, floor + 14, 8, banner(side < 0 ? Direction.EAST : Direction.WEST));
            pen.set(side * 3, DOOR_TOP + 1, -KEEP_Z - 2, hanging);
        }
    }

    private static BlockState banner(Direction facing) {
        return ModBlocks.LATVERIA_BANNER.get().defaultBlockState().setValue(WallBannerBlock.FACING, facing);
    }

    /** A fire brazier: a foot of carved stone, a column, a bowl, a fire. */
    static void brazier(Pen pen, int x, int y, int z, int height) {
        for (int i = 0; i < height; i++) {
            pen.set(x, y + i, z, i == 0 ? CHISELED : Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        }
        pen.set(x, y + height, z, Blocks.CAMPFIRE.defaultBlockState());
    }

    private static void braziersOutside(Pen pen) {
        for (int side = -1; side <= 1; side += 2) {
            // at the foot of the steps each side of the avenue, by the porch, at the other sides' feet
            brazier(pen, side * 7, GROUND + 1, -(LatveriaPlan.STEPS[0] + 4), 3);
            brazier(pen, side * 8, HALL_FLOOR + 1, -(KEEP_Z + 4), 3);
            brazier(pen, side * (LatveriaPlan.STEPS[0] + 4), GROUND + 1, -7, 3);
            brazier(pen, side * (LatveriaPlan.STEPS[0] + 4), GROUND + 1, 7, 3);
            brazier(pen, side * 7, GROUND + 1, LatveriaPlan.STEPS[0] + 4, 3);
        }
    }

    /** The four great statues round the tower (on plinths of their own), each looking out from the castle. */
    private static void statues(Pen pen) {
        for (int i = 0; i < 4; i++) {
            BlockPos at = LatveriaPlan.STATUES[i];
            Direction facing = at.getZ() < 0 ? Direction.NORTH : Direction.SOUTH;
            statue(pen, at, GROUND + step(at.getX(), at.getZ()) + 1, facing, true);
        }
    }

    /** A statue of Doom on a plinth that rises from {@code from} to under {@code at}; lanterns at its corners. */
    static void statue(Pen pen, BlockPos at, int from, Direction facing, boolean grand) {
        if (!pen.touches(at.getX() - 2, at.getZ() - 2, at.getX() + 2, at.getZ() + 2)) {
            return;
        }
        StatueBlock statue = ModBlocks.SOVEREIGN_STATUE.get();
        pen.box(at.getX() - 2, from, at.getZ() - 2, at.getX() + 2, from, at.getZ() + 2, BLACK_BRICKS);
        pen.box(at.getX() - 1, from + 1, at.getZ() - 1, at.getX() + 1, at.getY() - 1, at.getZ() + 1, CHISELED);
        for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            pen.set(at.getX() + c[0], from + 1, at.getZ() + c[1], grand ? GLOW : Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            pen.set(at.getX() + c[0], from + 2, at.getZ() + c[1], ModBlocks.LATVERIA_LANTERN.get().defaultBlockState());
        }
        for (int part = 0; part < StatueBlock.PARTS; part++) {
            pen.set(at.getX(), at.getY() + part, at.getZ(), statue.part(facing, part));
        }
    }

    /** Two rows of pillars down the hall, a green lantern on each. */
    private static void pillars(Pen pen) {
        for (int side = -1; side <= 1; side += 2) {
            for (int z = -10; z <= 2; z += 6) {
                int x = side * 8;
                pen.box(x - 1, HALL_FLOOR + 1, z - 1, x + 1, HALL_FLOOR + 1, z + 1, BLACK_BRICKS);
                pen.box(x, HALL_FLOOR + 2, z, x, HALL_CEILING - 2, z, BASALT);
                pen.box(x - 1, HALL_CEILING - 1, z - 1, x + 1, HALL_CEILING - 1, z + 1, CHISELED);
                for (int band = HALL_FLOOR + 10; band < HALL_CEILING - 4; band += 9) {
                    pen.set(x, band, z, GLOW);
                }
                pen.set(x - side, HALL_FLOOR + 7, z, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
                pen.set(x - side, HALL_FLOOR + 6, z, ModBlocks.LATVERIA_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
    }

    /** The dais at the hall's south end: three wide steps up to the throne, braziers at their sides. */
    private static void dais(Pen pen) {
        int[][] tiers = {{9, 4}, {8, 6}, {7, 8}};
        for (int i = 0; i < tiers.length; i++) {
            int half = tiers[i][0];
            int z0 = tiers[i][1];
            int y = HALL_FLOOR + 1 + i;
            pen.box(-half, y, z0, half, y, IN_Z, i == 2 ? POLISHED : BLACK_BRICKS);
            for (int x = -half; x <= half; x++) {
                pen.set(x, y, z0 - 1, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            }
            pen.box(-half, y, z0, -half, y, IN_Z, CHISELED);
            pen.box(half, y, z0, half, y, IN_Z, CHISELED);
        }
        // green up the middle of the steps
        for (int z = 3; z <= 7; z++) {
            int y = HALL_FLOOR + (z >= 7 ? 3 : z >= 5 ? 2 : z >= 3 ? 1 : 0);
            if (z % 2 == 1) {
                pen.set(0, y + 1, z, Blocks.GREEN_CARPET.defaultBlockState());
            }
        }
        brazier(pen, -11, HALL_FLOOR + 1, 4, 3);
        brazier(pen, 11, HALL_FLOOR + 1, 4, 3);
        brazier(pen, -6, HALL_FLOOR + 4, 8, 2);
        brazier(pen, 6, HALL_FLOOR + 4, 8, 2);
    }

    /**
     * The giant throne of Doom on the dais, its back to the great window: a seat three wide of black stone, arms of
     * dark metal with emeralds, a back of metal and black stone that rises in steps to a point twenty blocks over the
     * floor, Doom's round emblem of light in it and a line of light up its middle, wings at its sides with green fires.
     */
    private static void throne(Pen pen) {
        BlockPos seat = Latveria.PLAN_THRONE_SEAT;
        int x = seat.getX();
        int y = seat.getY();
        int z = seat.getZ();
        // the seat (the block one sits on in the middle) and its skirt
        pen.box(x - 1, y, z, x + 1, y, z + 1, BLACKSTONE);
        pen.set(x, y, z, BLACKSTONE);
        pen.set(x - 1, y, z - 1, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        pen.set(x + 1, y, z - 1, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        pen.set(x, y, z - 1, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
        for (int side = -1; side <= 1; side += 2) {
            int sx = x + side * 2;
            // the arms: metal, a slab to rest on, an emerald at the end
            pen.box(sx, y, z - 1, sx, y + 1, z + 1, METAL);
            pen.set(sx, y + 2, z - 1, EMERALD);
            pen.set(sx, y + 2, z, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
            pen.set(sx, y + 2, z + 1, BLACKSTONE);
            pen.set(sx, y, z - 2, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            // the wings: stepped down outwards, green fire on top
            for (int w = 3; w <= 5; w++) {
                int wx = x + side * w;
                int height = 9 - (w - 3) * 3;
                pen.box(wx, y, z + 1, wx, y + height, z + 3, w == 3 ? DEEP_TILES : BLACK_BRICKS);
                pen.set(wx, y + height + 1, z + 2, w == 3 ? METAL : Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
                pen.set(wx, y + height, z + 1, w == 3 ? GLOW : Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, Half.TOP));
            }
            pen.set(x + side * 3, y + 11, z + 2, Blocks.SOUL_CAMPFIRE.defaultBlockState());
        }
        // the back: two layers, stepped to a point; light up its middle; Doom's ring of light in it
        for (int dx = -3; dx <= 3; dx++) {
            int ad = Math.abs(dx);
            int top = y + 17 - ad * 3;
            for (int yy = y; yy <= top; yy++) {
                double r = Math.hypot(dx, yy - (y + 10));
                BlockState s;
                if (Math.abs(r - 2.2) < 0.6) {
                    s = GLOW;
                } else if (dx == 0 && yy >= y + 3 && yy != y + 10 && (yy < y + 8 || yy > y + 12)) {
                    s = yy % 2 == 0 ? GLOW : EMERALD;
                } else if (ad == 3) {
                    s = METAL;
                } else {
                    s = (yy + dx & 1) == 0 ? BLACKSTONE : SMOOTH_BASALT;
                }
                pen.set(x + dx, yy, z + 2, s);
                pen.set(x + dx, yy, z + 3, ad == 3 ? METAL : DEEP_TILES);
            }
            pen.set(x + dx, top + 1, z + 2, dx == 0 ? EMERALD : Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
        }
        pen.set(x, y + 10, z + 2, BLACK_GLASS);
        pen.set(x, y + 19, z + 2, Blocks.END_ROD.defaultBlockState());
        // a cushion of green behind the sitter's back
        pen.box(x - 1, y + 1, z + 1, x + 1, y + 2, z + 1, Blocks.GREEN_WOOL.defaultBlockState());
        pen.set(x, y + 3, z + 1, Blocks.GREEN_WOOL.defaultBlockState());
    }

    /** The trophies on their pedestals along the walls (Kang's helmet first), and the spoils between them. */
    private static void relics(Pen pen) {
        BlockState[] relics = {ModBlocks.RELIC_CONQUEROR_HELM.get().defaultBlockState(), ModBlocks.RELIC_CAGED_STAR.get().defaultBlockState(),
                ModBlocks.RELIC_BROKEN_ENGINE.get().defaultBlockState(), ModBlocks.RELIC_FALLEN_CROWN.get().defaultBlockState(),
                ModBlocks.RELIC_SHATTERED_BLADE.get().defaultBlockState(), ModBlocks.RELIC_CHAINED_TOME.get().defaultBlockState()};
        for (int i = 0; i < LatveriaPlan.RELICS.length; i++) {
            BlockPos at = LatveriaPlan.RELICS[i];
            Direction facing = at.getX() < 0 ? Direction.EAST : Direction.WEST;
            pedestal(pen, at.getX(), at.getZ());
            pen.set(at.getX(), at.getY(), at.getZ(), relics[i].setValue(RelicBlock.FACING, facing));
        }
        // the spoils of lesser wars: a dragon's head, a wither's skull, a silent bell, a lodestone
        BlockState[] spoils = {Blocks.DRAGON_HEAD.defaultBlockState(), Blocks.WITHER_SKELETON_SKULL.defaultBlockState(),
                Blocks.LODESTONE.defaultBlockState(), Blocks.AMETHYST_CLUSTER.defaultBlockState()};
        int[][] spots = {{13, 6}, {-13, 7}, {13, -12 + 0}, {-13, -13 + 0}};
        for (int i = 0; i < spots.length; i++) {
            pedestal(pen, spots[i][0], spots[i][1]);
            pen.set(spots[i][0], HALL_FLOOR + 2, spots[i][1], spoils[i]);
        }
    }

    private static void pedestal(Pen pen, int x, int z) {
        pen.set(x, HALL_FLOOR + 1, z, CHISELED);
        pen.set(x, HALL_FLOOR, z, GLOW);
        int side = x < 0 ? 1 : -1;
        pen.set(x + side, HALL_FLOOR + 1, z, Blocks.GREEN_CARPET.defaultBlockState());
        // a lantern hung over each trophy from a bracket in the wall
        pen.set(x - side, HALL_FLOOR + 5, z, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        pen.set(x, HALL_FLOOR + 5, z, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
    }

    /**
     * The family's tapestry on the west wall (Doom's mother holding the boy Victor up over the world in the clouds),
     * over a platform with two steps up to it and a fire brazier at each side, as in the film's poster.
     */
    private static void gallery(Pen pen) {
        BlockPos origin = LatveriaPlan.TAPESTRY;
        TapestryBlock tapestry = ModBlocks.LATVERIA_TAPESTRY.get();
        for (int column = 0; column < TapestryBlock.WIDTH; column++) {
            for (int row = 0; row < TapestryBlock.HEIGHT; row++) {
                BlockPos at = TapestryBlock.square(origin, Direction.EAST, column, row);
                pen.set(at.getX(), at.getY(), at.getZ(), tapestry.square(Direction.EAST, column, row));
            }
        }
        int x0 = -IN_X;
        int z0 = origin.getZ() - TapestryBlock.WIDTH - 2;
        int z1 = origin.getZ() + 2;
        // the platform (two up) and its steps down into the hall
        pen.box(x0, HALL_FLOOR + 1, z0, x0 + 2, HALL_FLOOR + 2, z1, BLACK_BRICKS);
        pen.box(x0, HALL_FLOOR + 2, z0, x0 + 2, HALL_FLOOR + 2, z1, POLISHED);
        for (int z = z0; z <= z1; z++) {
            pen.set(x0 + 3, HALL_FLOOR + 2, z, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
            pen.set(x0 + 3, HALL_FLOOR + 1, z, BLACK_BRICKS);
            pen.set(x0 + 4, HALL_FLOOR + 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        }
        // a frame of dark wood and gold round the cloth, the rod it hangs from
        int top = origin.getY() + TapestryBlock.HEIGHT;
        int zl = origin.getZ() + 1;
        int zr = origin.getZ() - TapestryBlock.WIDTH;
        pen.box(x0, origin.getY(), zl, x0, top, zl, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        pen.box(x0, origin.getY(), zr, x0, top, zr, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState());
        pen.box(x0, top, zr, x0, top, zl, Blocks.GOLD_BLOCK.defaultBlockState());
        pen.set(x0, top + 1, origin.getZ() - TapestryBlock.WIDTH / 2, GLOW);
        pen.set(x0, top + 1, origin.getZ() - TapestryBlock.WIDTH / 2 + 1, GLOW);
        brazier(pen, x0 + 1, HALL_FLOOR + 3, zr - 1, 4);
        brazier(pen, x0 + 1, HALL_FLOOR + 3, zl + 1, 4);
    }
}
