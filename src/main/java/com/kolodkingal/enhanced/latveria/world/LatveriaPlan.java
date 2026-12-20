package com.kolodkingal.enhanced.latveria.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The plan of Latveria (3.29): where everything of the walled town and its castle stands. The town is a square round the
 * castle at the origin; the city gate is in the middle of its north wall, the avenue runs from the gate south through
 * the market square to the castle's steps, and the houses stand in lots of a grid of lanes. {@link LatveriaGenerator}
 * builds to these numbers, {@code LatveriaWorld} stands its people at them.
 */
public final class LatveriaPlan {
    /** The top block of the town's ground (one stands on it at {@code GROUND + 1}). */
    public static final int GROUND = 80;
    /** The outer face of the town's wall (the town is the square of this half size), and the wall's thickness and height. */
    public static final int WALL = 128;
    public static final int WALL_THICK = 3;
    public static final int WALL_HEIGHT = 9;
    /** The grid: a lot and the lane after it; the avenues' half width. */
    public static final int LOT = 20;
    public static final int LANE = 4;
    public static final int CELL = LOT + LANE;
    public static final int AVENUE = 4;
    /** The castle's plaza (a square of this half size), its three steps (half sizes) and the tower's half sizes on top. */
    public static final int PLAZA = 52;
    public static final int[] STEPS = {40, 34, 28};
    public static final int KEEP_X = 16;
    public static final int KEEP_Z = 14;
    /** The floor of the tower's hall (its top block, level with the plaza's top), and its ceiling. */
    public static final int HALL_FLOOR = GROUND + 3;
    public static final int HALL_CEILING = GROUND + 40;
    /** The market square, north of the castle: from the plaza's edge to this z, as wide as the plaza. */
    public static final int MARKET_NORTH = -100;
    public static final int MARKET_SOUTH = -(PLAZA + 1);
    /** The fountain in the middle of the market square. */
    public static final BlockPos FOUNTAIN = new BlockPos(0, GROUND, -76);
    /** The city gate: the middle of its passage. One arrives under its arch, looking south down the avenue at the castle. */
    public static final BlockPos ARRIVAL = new BlockPos(0, GROUND + 1, -(WALL - 1));
    public static final float ARRIVAL_YAW = 0.0F;
    /** The clock tower on the east side of the market square (its centre). */
    public static final BlockPos CLOCK = new BlockPos(44, GROUND, -76);

    /** A market stall: the middle of its counter, the way its keeper faces (towards the buyers), what it sells (0-3). */
    public record Stall(BlockPos counter, Direction facing, int goods) {
        /** Where its keeper stands, behind the counter. */
        public BlockPos keeper() {
            return counter.relative(facing.getOpposite()).above();
        }
    }

    /** The market's stalls: a row on the north side and a row on the south side of the square, facing its middle. */
    public static final Stall[] STALLS = {
            new Stall(new BlockPos(-40, GROUND, -94), Direction.SOUTH, 0), new Stall(new BlockPos(-26, GROUND, -94), Direction.SOUTH, 1),
            new Stall(new BlockPos(-12, GROUND, -94), Direction.SOUTH, 2), new Stall(new BlockPos(12, GROUND, -94), Direction.SOUTH, 3),
            new Stall(new BlockPos(26, GROUND, -94), Direction.SOUTH, 0), new Stall(new BlockPos(-40, GROUND, -59), Direction.NORTH, 1),
            new Stall(new BlockPos(-26, GROUND, -59), Direction.NORTH, 3), new Stall(new BlockPos(26, GROUND, -59), Direction.NORTH, 2)};

    /** A guard's post: where he stands and the way he looks (degrees). */
    public record Post(BlockPos at, float yaw) {
    }

    /** The posts of the castle's iron guards: the gate (inside and outside), the avenue, the square, the tower's door, the hall. */
    public static final Post[] POSTS = {
            new Post(new BlockPos(-6, GROUND + 1, -121), 0.0F), new Post(new BlockPos(6, GROUND + 1, -121), 0.0F),
            new Post(new BlockPos(-6, GROUND + 1, -136), 180.0F), new Post(new BlockPos(6, GROUND + 1, -136), 180.0F),
            new Post(new BlockPos(-7, GROUND + 1, -103), 0.0F), new Post(new BlockPos(7, GROUND + 1, -103), 0.0F),
            new Post(new BlockPos(-9, GROUND + 1, -70), 90.0F), new Post(new BlockPos(9, GROUND + 1, -70), -90.0F),
            new Post(new BlockPos(-5, HALL_FLOOR + 1, -(KEEP_Z + 3)), 180.0F), new Post(new BlockPos(5, HALL_FLOOR + 1, -(KEEP_Z + 3)), 180.0F),
            new Post(new BlockPos(-4, HALL_FLOOR + 1, -10), 180.0F), new Post(new BlockPos(4, HALL_FLOOR + 1, -10), 180.0F)};

    /** Where the trophies stand in the hall (on their pedestals, one up from the floor), along its east and west walls. */
    public static final BlockPos[] RELICS = {
            new BlockPos(13, HALL_FLOOR + 2, -10), new BlockPos(13, HALL_FLOOR + 2, -6), new BlockPos(13, HALL_FLOOR + 2, -2),
            new BlockPos(13, HALL_FLOOR + 2, 2), new BlockPos(-13, HALL_FLOOR + 2, -11), new BlockPos(-13, HALL_FLOOR + 2, 3)};
    /** The tapestry on the hall's west wall: its bottom left square as one looks at it (it faces east, over its platform). */
    public static final BlockPos TAPESTRY = new BlockPos(-14, HALL_FLOOR + 3, -2);
    /** The four great statues round the tower on the plaza's steps, and the two in the market square (their lowest block). */
    public static final BlockPos[] STATUES = {
            new BlockPos(-25, GROUND + 6, -24), new BlockPos(25, GROUND + 6, -24), new BlockPos(-25, GROUND + 6, 24),
            new BlockPos(25, GROUND + 6, 24), new BlockPos(-16, GROUND + 3, -76), new BlockPos(16, GROUND + 3, -76)};

    private LatveriaPlan() {
    }

    /** How far a place is outside the town's square (negative inside). */
    public static int outside(int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z)) - WALL;
    }

    public static boolean inPlaza(int x, int z) {
        return Math.abs(x) <= PLAZA && Math.abs(z) <= PLAZA;
    }

    public static boolean inMarket(int x, int z) {
        return Math.abs(x) <= PLAZA && z >= MARKET_NORTH && z <= MARKET_SOUTH;
    }

    /** The cell of the lanes' grid along one axis (0-4 from the avenue outwards), or -1 on the avenue and past the grid. */
    public static int cell(int coordinate) {
        int a = Math.abs(coordinate) - (AVENUE + 1);
        return a < 0 || a >= 5 * CELL ? -1 : a / CELL;
    }

    /** Where in its cell a coordinate is: 0 to {@link #LOT}-1 on the lot, then the lane. */
    public static int inCell(int coordinate) {
        return Math.floorMod(Math.abs(coordinate) - (AVENUE + 1), CELL);
    }

    /** Whether the lot (cells i, k, in the quadrant of signs sx, sz) holds houses (not the castle's plaza or the market). */
    public static boolean built(int i, int k, int sx, int sz) {
        if (i < 0 || k < 0) {
            return false;
        }
        if (i <= 1 && k <= 1) {
            return false;
        }
        return !(sz < 0 && i <= 1 && (k == 2 || k == 3));
    }

    /** Whether a place of the town is open ground one can walk (a street, a lane, the square), not a lot. */
    public static boolean street(int x, int z) {
        if (outside(x, z) > -WALL_THICK || inPlaza(x, z)) {
            return false;
        }
        if (inMarket(x, z)) {
            return true;
        }
        int i = cell(x);
        int k = cell(z);
        return i < 0 || k < 0 || inCell(x) >= LOT || inCell(z) >= LOT;
    }
}
