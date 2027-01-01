package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.block.TechCaseBlock;
import com.kolodkingal.enhanced.block.TechCaseBlockEntity;
import com.kolodkingal.enhanced.compat.Signs;
import com.kolodkingal.enhanced.registry.ModBlocks;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * O.X.E.'s research laboratory (3.45), after the pictures Yuval sent: a tall office tower of pale blue glass between thin
 * cream ribs, its front corners round, its upper floors set back a little over a heavy cream band, a dark sloping rim on
 * its roof and a low dark annex beside it. Its front looks north, its middle is the origin and the ground floor's air is
 * {@code y} 0.
 *
 * <p>Inside, eleven floors. The lobby has the great hologram of the Sentry. Every floor over it has a hall with a hologram
 * and Project Sentry's files on lecterns, and a laboratory on either side: benches of glassware round a glass operating
 * room, as in the film, tubes, archives, cells, computers, and the golden light the serum was made with. A stair climbs
 * the core at the back, one flight a floor, turning about. On the top floor, among four holograms, stands the glass case
 * with the one bottle of the serum ({@link SentrySerumItem}).
 */
public class OxeLabPiece extends StructurePiece {
    static final int MIN_X = -30;
    static final int MAX_X = 20;
    static final int MIN_Z = -15;
    static final int MAX_Z = 11;
    /** How deep the footing may go to find the ground, and how high the building is. */
    private static final int DEPTH = 45;
    static final int HEIGHT = 64;

    static final int FLOORS = 11;
    static final int TOP = FLOORS - 1;
    /** From this floor up the tower is a block narrower at its sides and front. */
    private static final int SET_BACK = 7;
    /** Where the serum's case stands, seen from the origin. */
    static final BlockPos CASE = new BlockPos(0, floorY(TOP) + 1, -2);
    /** Where the case of the Hologram Maker stands (3.46), on the floor by the back wall. */
    static final BlockPos MAKER = new BlockPos(0, floorY(TOP), -5);

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState WHITE = Blocks.WHITE_CONCRETE.defaultBlockState();
    private static final BlockState PALE = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    private static final BlockState GRAY = Blocks.GRAY_CONCRETE.defaultBlockState();
    private static final BlockState BLACK = Blocks.BLACK_CONCRETE.defaultBlockState();
    private static final BlockState CREAM = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState BENCH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState DARK_FLOOR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState CLEAR = Blocks.GLASS.defaultBlockState();
    private static final BlockState SKY_GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState PALE_GLASS = Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
    private static final BlockState GOLD_GLASS = Blocks.YELLOW_STAINED_GLASS.defaultBlockState();
    private static final BlockState LAMP = Blocks.SEA_LANTERN.defaultBlockState();
    private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
    private static final BlockState SUN = Blocks.OCHRE_FROGLIGHT.defaultBlockState();

    private final BlockPos o;
    private WorldGenLevel level;
    private BoundingBox box;

    public OxeLabPiece(BlockPos origin) {
        super(ModStructures.OXE_LAB_PIECE.get(), 0, new BoundingBox(origin.getX() + MIN_X, origin.getY() - DEPTH, origin.getZ() + MIN_Z,
                origin.getX() + MAX_X, origin.getY() + HEIGHT, origin.getZ() + MAX_Z));
        this.o = origin;
    }

    public OxeLabPiece(CompoundTag tag) {
        this(BlockPos.of(tag.getLong("O")));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("O", o.asLong());
    }

    /** The lowest air of a floor. */
    static int floorY(int floor) {
        return floor == 0 ? 0 : 7 + 5 * (floor - 1);
    }

    /** How many blocks a floor is from the one over it. */
    private static int rise(int floor) {
        return floor == 0 ? 7 : floor == TOP ? 6 : 5;
    }

    private void set(int x, int y, int z, BlockState state) {
        BlockPos pos = o.offset(x, y, z);
        if (box.isInside(pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                if (inside(x, z)) {
                    for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                        set(x, y, z, state);
                    }
                }
            }
        }
    }

    /** Whether this chunk's part of the building has the column. */
    private boolean inside(int x, int z) {
        return o.getX() + x >= box.minX() && o.getX() + x <= box.maxX() && o.getZ() + z >= box.minZ() && o.getZ() + z <= box.maxZ();
    }

    // ---- the plan ---------------------------------------------------------------------------------------------------

    /** Whether the column is in the tower: round corners in front, small ones behind; {@code back}: the upper floors. */
    private static boolean tower(int x, int z, boolean back) {
        int mx = back ? 15 : 16;
        int front = back ? -7 : -8;
        int ax = Math.abs(x);
        if (ax > mx || z < front || z > 8) {
            return false;
        }
        int r = 5;
        int cx = ax - (mx - r);
        int cz = front + r - z;
        if (cx > 0 && cz > 0) {
            return cx * cx + cz * cz <= r * r + 2;
        }
        return !(ax == mx && z == 8);
    }

    private static boolean wall(int x, int z, boolean back) {
        return tower(x, z, back) && !(tower(x + 1, z, back) && tower(x - 1, z, back) && tower(x, z + 1, back) && tower(x, z - 1, back));
    }

    /** Whether a rib of the front runs up this column of the wall. */
    private static boolean rib(int x, int z, boolean back) {
        boolean side = !tower(x + 1, z, back) || !tower(x - 1, z, back);
        boolean face = !tower(x, z + 1, back) || !tower(x, z - 1, back);
        return Math.floorMod(side && !face ? z : x, 3) == 0;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox box, ChunkPos chunk, BlockPos pivot) {
        this.level = level;
        this.box = box;
        ground();
        shell();
        for (int f = 0; f < FLOORS; f++) {
            storey(f);
        }
        lobby();
        for (int f = 1; f < TOP; f++) {
            hall(f);
            room(f, -1, ROOMS[(f - 1) * 2 % ROOMS.length]);
            room(f, 1, ROOMS[((f - 1) * 2 + 1) % ROOMS.length]);
        }
        stairs();
        roof();
        vault();
        annex();
        plaza();
    }

    // ---- outside ----------------------------------------------------------------------------------------------------

    /** The ground under it all: a footing down to firm land, a paved plaza, and the air over it. */
    private void ground() {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                if (!inside(x, z)) {
                    continue;
                }
                for (int y = 0; y <= HEIGHT; y++) {
                    at.setWithOffset(o, x, y, z);
                    if (!level.getBlockState(at).isAir()) {
                        level.setBlock(at, AIR, Block.UPDATE_CLIENTS);
                    }
                }
                set(x, -1, z, Math.floorMod(x, 4) == 0 || Math.floorMod(z, 4) == 0 ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                        : Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = -2; y >= -DEPTH; y--) {
                    at.setWithOffset(o, x, y, z);
                    BlockState there = level.getBlockState(at);
                    if (y < -3 && !there.canBeReplaced() && there.getFluidState().isEmpty()) {
                        break;
                    }
                    level.setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** The glass, its ribs, and the bands of cream between the floors. */
    private void shell() {
        for (int f = 0; f < FLOORS; f++) {
            boolean back = f >= SET_BACK;
            int y0 = floorY(f);
            int y1 = y0 + rise(f) - 1;
            for (int x = -16; x <= 16; x++) {
                for (int z = -8; z <= 8; z++) {
                    if (!inside(x, z) || !wall(x, z, back)) {
                        continue;
                    }
                    boolean rib = rib(x, z, back);
                    BlockState glass = f == 0 ? Blocks.GRAY_STAINED_GLASS.defaultBlockState()
                            : Math.floorMod(x * 7 + z * 13 + f * 5, 4) == 0 ? PALE_GLASS : SKY_GLASS;
                    for (int y = y0; y < y1; y++) {
                        set(x, y, z, rib ? CREAM : glass);
                    }
                    set(x, y1, z, f % 3 == 0 || rib ? CREAM : PALE);
                }
            }
        }
        // the heavy band where the upper floors are set back
        int y = floorY(SET_BACK) - 1;
        for (int x = -16; x <= 16; x++) {
            for (int z = -8; z <= 8; z++) {
                if (wall(x, z, false)) {
                    set(x, y, z, CREAM);
                    set(x, y + 1, z, wall(x, z, true) ? CREAM : slab(Blocks.SMOOTH_SANDSTONE_SLAB, false));
                }
            }
        }
        // the doorway, and the canopy over it
        for (int x = -1; x <= 1; x++) {
            for (int dy = 0; dy < 3; dy++) {
                set(x, dy, -8, AIR);
            }
        }
        fill(-5, 4, -11, 5, 4, -9, PALE);
        fill(-5, 5, -11, 5, 5, -11, CREAM);
        for (int x : new int[] {-5, 5}) {
            fill(x, 0, -11, x, 3, -11, CREAM);
            set(x - Integer.signum(x), 4, -10, LAMP);
        }
        sign(-2, 2, -9, Direction.NORTH, "sign.enhanced.oxe.door.1", "sign.enhanced.oxe.door.2", "sign.enhanced.oxe.door.3");
        sign(2, 2, -9, Direction.NORTH, "sign.enhanced.oxe.keep_out.1", "sign.enhanced.oxe.keep_out.2");
    }

    private static BlockState slab(Block block, boolean top) {
        return block.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    /** The dark rim of the roof, rising to one side, the machines behind it, and the name on the front. */
    private void roof() {
        int y = floorY(TOP) + rise(TOP);
        for (int x = -15; x <= 15; x++) {
            for (int z = -7; z <= 8; z++) {
                if (tower(x, z, true)) {
                    set(x, y - 1, z, wall(x, z, true) ? CREAM : PALE);
                    if (wall(x, z, true)) {
                        int high = 1 + (x + 15) / 10;
                        for (int i = 0; i < high; i++) {
                            set(x, y + i, z, GRAY);
                        }
                    }
                }
            }
        }
        for (int x : new int[] {-9, 0, 9}) {
            fill(x - 2, y, 2, x + 2, y + 1, 5, Blocks.IRON_BLOCK.defaultBlockState());
            fill(x - 1, y + 2, 3, x + 1, y + 2, 4, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
        }
        // O.X.E. in lights over the front of the top floor
        String[] letters = {"###.....#.#.....###...", "#.#.....#.#.....#.....", "#.#......#......##....", "#.#.....#.#.....#.....", "###..#..#.#..#..###..#"};
        int width = letters[0].length();
        int top = floorY(TOP) + 5;
        fill(-11, top - 5, -8, 11, top, -8, BLACK);
        for (int row = 0; row < letters.length; row++) {
            for (int i = 0; i < width; i++) {
                if (letters[row].charAt(i) == '#') {
                    // (read from the north: the word runs from east to west)
                    set(width / 2 - i, top - row, -8, SUN);
                }
            }
        }
    }

    /** The low dark building beside the tower: the cold store, reached from the lobby. */
    private void annex() {
        fill(-28, -1, -6, -17, -1, 8, DARK_FLOOR);
        fill(-28, 0, -6, -17, 6, 8, GRAY);
        fill(-27, 0, -5, -17, 5, 7, AIR);
        fill(-17, 0, -5, -17, 5, -5, GRAY); // (the tower's round corner leaves a gap here)
        fill(-29, 6, -7, -17, 6, 9, BLACK);
        for (int x = -26; x <= -19; x++) {
            if (Math.floorMod(x, 4) != 0) {
                fill(x, 2, -6, x, 4, -6, Blocks.BLACK_STAINED_GLASS.defaultBlockState());
            }
        }
        for (int z = -3; z <= 5; z += 4) {
            fill(-28, 2, z, -28, 4, z + 1, Blocks.BLACK_STAINED_GLASS.defaultBlockState());
        }
        // the way in from the lobby
        fill(-16, 0, 0, -16, 2, 1, AIR);
        for (int z : new int[] {-3, 5}) {
            for (int x : new int[] {-25, -21}) {
                tube(x, 0, z, SKY_GLASS, Blocks.BLUE_ICE.defaultBlockState());
            }
        }
        for (int x = -25; x <= -19; x += 3) {
            set(x, 6, 1, LAMP);
        }
        lectern(-26, 0, 1, Direction.EAST, 9);
    }

    /** Clipped trees and lamps before the front. */
    private void plaza() {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int x : new int[] {-26, -20, -11, 11, 17}) {
            fill(x - 1, 0, -12, x + 1, 0, -10, Blocks.STONE_BRICKS.defaultBlockState());
            fill(x, 1, -11, x, 3, -11, Blocks.OAK_LOG.defaultBlockState());
            fill(x - 1, 3, -12, x + 1, 5, -10, leaves);
            fill(x, 3, -11, x, 3, -11, Blocks.OAK_LOG.defaultBlockState());
            set(x, 6, -11, leaves);
        }
        for (int x : new int[] {-7, 7}) {
            fill(x, 0, -14, x, 1, -14, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            set(x, 2, -14, LAMP);
        }
    }

    // ---- inside -----------------------------------------------------------------------------------------------------

    /** A floor's ground, its lamps, the core's walls, and the glass walls between the hall and the laboratories. */
    private void storey(int f) {
        boolean back = f >= SET_BACK;
        int y = floorY(f);
        int over = y + rise(f) - 1;
        for (int x = -16; x <= 16; x++) {
            for (int z = -8; z <= 8; z++) {
                if (!inside(x, z) || !tower(x, z, back) || wall(x, z, back)) {
                    continue;
                }
                set(x, y - 1, z, f == 0 ? QUARTZ : Math.abs(x) <= 6 ? WHITE : DARK_FLOOR);
                if (f < TOP) {
                    set(x, over, z, PALE);
                }
            }
        }
        // the core, with its door at the end where the flight to the next floor begins
        fill(-6, y, 2, 6, over - 1, 2, WHITE);
        fill(-6, y, 2, -6, over - 1, 7, WHITE);
        fill(6, y, 2, 6, over - 1, 7, WHITE);
        int door = f % 2 == 0 ? -5 : 4;
        fill(door, y, 2, door + 1, y + 2, 2, AIR);
        if (f > 0 && f < TOP) {
            for (int side : new int[] {-1, 1}) {
                fill(side * 6, y, -7, side * 6, over - 1, 1, CLEAR);
                fill(side * 6, y, -7, side * 6, y, 1, WHITE);
                fill(side * 6, y, -1, side * 6, y + 2, 0, AIR);
                fill(side * 6, y, -2, side * 6, over - 1, -2, WHITE);
                fill(side * 6, y, 1, side * 6, over - 1, 1, WHITE);
                if (inside(side * 6, -8 + 1) && !tower(side * 6, -8, back)) {
                    set(side * 6, y, -7, CREAM);
                }
            }
        }
    }

    /** The lamps go in last: the rooms are laid out round them. */
    private void lamps(int f) {
        int over = floorY(f) + rise(f) - 1;
        for (int x : new int[] {-11, -3, 3, 11}) {
            for (int z : new int[] {-4, 0}) {
                set(x, over, z, LAMP);
            }
        }
        set(-11, over, 5, LAMP);
        set(11, over, 5, LAMP);
        set(-4, over, 5, LAMP);
        set(4, over, 5, LAMP);
    }

    /** The stair: one flight from each floor to the next, going east from the even floors and west from the odd. */
    private void stairs() {
        for (int f = 0; f < TOP; f++) {
            lamps(f);
        }
        for (int f = 0; f < TOP; f++) {
            int y = floorY(f);
            int steps = rise(f);
            int way = f % 2 == 0 ? 1 : -1;
            int first = f == 0 ? -3 : -2;
            BlockState stair = Blocks.QUARTZ_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, way > 0 ? Direction.EAST : Direction.WEST);
            for (int row = 0; row < 2; row++) {
                int z = (f % 2 == 0 ? 3 : 6) + row;
                for (int i = 0; i < steps; i++) {
                    int x = way * (first + i);
                    if (i >= steps - 4) {
                        set(x, y + steps - 1, z, AIR);
                    }
                    set(x, y + i, z, stair);
                }
            }
        }
        for (int f = 0; f <= TOP; f++) {
            int door = f % 2 == 0 ? -3 : 3;
            sign(door, floorY(f) + 1, 1, Direction.NORTH, "sign.enhanced.oxe.stairs", "sign.enhanced.oxe.floor." + f);
        }
    }

    private void lobby() {
        // a dark way in, a circle of light under the great hologram, the desk behind it
        fill(-1, -1, -8, 1, -1, 0, DARK_FLOOR);
        for (int x = -4; x <= 4; x++) {
            for (int z = -6; z <= 1; z++) {
                int d = x * x + (z + 3) * (z + 3);
                if (d <= 11) {
                    set(x, -1, z, d >= 7 ? GOLD : BLACK);
                }
            }
        }
        set(0, 0, -3, hologram(false, true));
        for (int side : new int[] {-1, 1}) {
            // benches to wait on, and the files a visitor may read
            for (int z = -5; z <= -3; z++) {
                set(side * 13, 0, z, Blocks.QUARTZ_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST));
            }
            fill(side * 8, 0, 4, side * 13, 0, 4, BENCH);
            fill(side * 8, 1, 7, side * 14, 4, 7, BLACK);
            for (int x = 9; x <= 13; x += 2) {
                fill(side * x, 2, 7, side * x, 3, 7, SUN);
            }
            lectern(side * 9, 0, -4, Direction.NORTH, side > 0 ? 0 : 1);
            fill(side * 10, 0, 0, side * 10, 5, 0, QUARTZ);
        }
        set(-10, 1, 4, Blocks.POTTED_FERN.defaultBlockState());
        fill(-15, 0, -1, -15, 2, -1, WHITE);
        sign(-14, 2, -1, Direction.EAST, "sign.enhanced.oxe.cold.1", "sign.enhanced.oxe.cold.2");
        // behind the desk the wall says whose house it is
        sign(0, 3, 1, Direction.NORTH, "sign.enhanced.oxe.lobby.1", "sign.enhanced.oxe.lobby.2", "sign.enhanced.oxe.lobby.3");
    }

    /** The hall of a floor: a hologram in a ring of gold, two files, and the names of the laboratories. */
    private void hall(int f) {
        int y = floorY(f);
        for (int x = -1; x <= 1; x++) {
            for (int z = -5; z <= -3; z++) {
                set(x, y - 1, z, x == 0 && z == -4 ? SUN : GOLD);
            }
        }
        set(0, y, -4, hologram(f % 2 == 1, false));
        lectern(-3, y, -5, Direction.SOUTH, f * 2);
        lectern(3, y, -5, Direction.SOUTH, f * 2 + 1);
        for (int side : new int[] {-1, 1}) {
            Room room = ROOMS[((f - 1) * 2 + (side > 0 ? 1 : 0)) % ROOMS.length];
            sign(side * 5, y + 1, -2, side > 0 ? Direction.WEST : Direction.EAST, "sign.enhanced.oxe.lab",
                    "sign.enhanced.oxe.room." + room.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private enum Room { OPERATING, TUBES, ARCHIVE, CELLS, COMPUTERS, SUNLIGHT, SERUM }

    /** The laboratories, west and east of each floor's hall in turn: seven kinds over eighteen rooms. */
    private static final Room[] ROOMS = {Room.OPERATING, Room.ARCHIVE, Room.TUBES, Room.COMPUTERS, Room.SERUM, Room.CELLS, Room.SUNLIGHT};

    /** A laboratory: {@code s} -1 the west side, 1 the east. Its columns are {@code s * 7} (the hall) to {@code s * 14}. */
    private void room(int f, int s, Room room) {
        int y = floorY(f);
        switch (room) {
            case OPERATING -> operating(y, s);
            case TUBES -> {
                for (int z : new int[] {-3, 5}) {
                    tube(s * 9, y, z, SKY_GLASS, Blocks.WATER.defaultBlockState());
                    tube(s * 13, y, z, SKY_GLASS, Blocks.WATER.defaultBlockState());
                }
                counter(y, s, 1, 2);
                lectern(s * 11, y, 5, Direction.NORTH, f + 3);
            }
            case ARCHIVE -> {
                for (int x = 8; x <= 13; x++) {
                    if (x != 10 && x != 11) {
                        for (int z : new int[] {-4, 3, 6}) {
                            for (int i = 0; i < 3; i++) {
                                set(s * x, y + i, z, i == 1 && x % 2 == 0 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                                        : Blocks.BOOKSHELF.defaultBlockState());
                            }
                        }
                    }
                }
                for (int i = 0; i < 3; i++) {
                    lectern(s * (9 + i * 2), y, 1, Direction.NORTH, f + 4 + i * 3);
                }
            }
            case CELLS -> {
                for (int z : new int[] {-3, 1, 5}) {
                    fill(s * 10, y, z + 2, s * 14, y + 3, z + 2, WHITE);
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int i = 0; i < 4; i++) {
                            if (dz != 0 || i >= 2) {
                                set(s * 10, y + i, z + dz, CLEAR);
                            }
                        }
                    }
                    set(s * 13, y, z, slab(Blocks.QUARTZ_SLAB, false));
                    set(s * 12, y, z, slab(Blocks.QUARTZ_SLAB, false));
                }
                lectern(s * 8, y, 5, Direction.NORTH, 6);
            }
            case COMPUTERS -> {
                for (int x = 8; x <= 13; x++) {
                    for (int i = 0; i < 4; i++) {
                        boolean screen = i == 1 || i == 2;
                        set(s * x, y + i, 7, screen && x % 3 != 1 ? Blocks.CYAN_STAINED_GLASS.defaultBlockState() : BLACK);
                    }
                    set(s * x, y, 5, x % 3 == 0 ? Blocks.OBSERVER.defaultBlockState() : BENCH);
                    set(s * x, y, -1, x % 3 == 0 ? AIR : Blocks.IRON_BLOCK.defaultBlockState());
                    set(s * x, y + 1, -1, x % 3 == 0 ? AIR : Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true));
                    set(s * x, y + 2, -1, x % 3 == 0 ? AIR : Blocks.IRON_BLOCK.defaultBlockState());
                    set(s * x, y, -4, x % 2 == 0 ? BENCH : AIR);
                }
                lectern(s * 11, y, 3, Direction.SOUTH, 5);
            }
            case SUNLIGHT -> {
                // the machine that catches the sun: a small sun in a cage of golden glass
                fill(s * 9, y - 1, 0, s * 13, y - 1, 4, GOLD);
                fill(s * 9, y, 0, s * 13, y + 3, 4, GOLD_GLASS);
                fill(s * 10, y, 1, s * 12, y + 3, 3, AIR);
                fill(s * 11, y + 1, 1, s * 11, y + 1, 3, SUN);
                fill(s * 10, y + 1, 2, s * 12, y + 1, 2, SUN);
                set(s * 11, y + 2, 2, SUN);
                set(s * 11, y, 2, SUN);
                for (int x : new int[] {8, 11, 13}) {
                    set(s * x, y, -4, BENCH);
                    set(s * x, y + 1, -4, Blocks.END_ROD.defaultBlockState());
                }
                lectern(s * 11, y, -2, Direction.NORTH, 7);
            }
            case SERUM -> {
                for (int z = -3; z <= 5; z += 2) {
                    boolean blue = z < 0;
                    set(s * 12, y, z, BENCH);
                    set(s * 12, y + 1, z, blue ? Blocks.BLUE_STAINED_GLASS.defaultBlockState() : GOLD_GLASS);
                    set(s * 12, y + 2, z, slab(Blocks.POLISHED_BLACKSTONE_SLAB, false));
                    set(s * 12, y, z + 1, BENCH);
                    set(s * 12, y + 1, z + 1, Blocks.BREWING_STAND.defaultBlockState());
                }
                fill(s * 8, y, 6, s * 13, y, 6, BENCH);
                for (int x = 8; x <= 13; x += 2) {
                    set(s * x, y + 1, 6, Blocks.BREWING_STAND.defaultBlockState());
                }
                lectern(s * 9, y, 3, Direction.NORTH, 2);
            }
        }
    }

    /** As in the film: an aisle between dark benches full of glass, and at its end the operating room in its glass walls. */
    private void operating(int y, int s) {
        for (int z = 1; z <= 6; z++) {
            for (int x : new int[] {8, 13}) {
                set(s * x, y, z, BENCH);
                BlockState glassware = switch (Math.floorMod(z * 3 + x, 4)) {
                    case 0 -> Blocks.BREWING_STAND.defaultBlockState();
                    case 1 -> Blocks.WHITE_CANDLE.defaultBlockState();
                    case 2 -> Blocks.DECORATED_POT.defaultBlockState();
                    default -> AIR;
                };
                set(s * x, y + 1, z, glassware);
                set(s * x, y + 3, z, slab(Blocks.POLISHED_BLACKSTONE_SLAB, true));
            }
        }
        for (int x = 8; x <= 14; x++) {
            boolean doorway = x == 10 || x == 11;
            for (int i = 0; i < 4; i++) {
                set(s * x, y + i, -2, doorway && i < 3 ? AIR : x % 3 == 0 ? PALE : CLEAR);
            }
        }
        // the table, the lamp over it, the trays beside it
        set(s * 10, y, -4, slab(Blocks.QUARTZ_SLAB, false));
        set(s * 11, y, -4, slab(Blocks.QUARTZ_SLAB, false));
        set(s * 10, y + 3, -4, Blocks.CHAIN.defaultBlockState());
        set(s * 10, y + 2, -4, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        set(s * 8, y, -4, Blocks.CAULDRON.defaultBlockState());
        set(s * 12, y, -5, Blocks.IRON_BLOCK.defaultBlockState());
        lectern(s * 11, y, 6, Direction.NORTH, 3);
    }

    /** A tank three blocks across round one thing. */
    private void tube(int x, int y, int z, BlockState glass, BlockState held) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean middle = dx == 0 && dz == 0;
                boolean corner = dx != 0 && dz != 0;
                set(x + dx, y, z + dz, middle ? LAMP : BENCH);
                for (int i = 1; i < 3; i++) {
                    set(x + dx, y + i, z + dz, middle ? held : corner ? BENCH : glass);
                }
                set(x + dx, y + 3, z + dz, BENCH);
            }
        }
    }

    /** A dark bench with glassware along the outer wall. */
    private void counter(int y, int s, int z1, int z2) {
        for (int z = z1; z <= z2; z++) {
            for (int x = 11; x <= 13; x++) {
                set(s * x, y, z, BENCH);
            }
            set(s * 12, y + 1, z, Blocks.BREWING_STAND.defaultBlockState());
        }
    }

    /** The top floor: one great room, and in its middle, on gold, the serum. */
    private void vault() {
        int y = floorY(TOP);
        for (int x = -14; x <= 14; x++) {
            for (int z = -6; z <= 1; z++) {
                if (inside(x, z) && tower(x, z, true) && !wall(x, z, true)) {
                    // the sun's rays, from the case outwards
                    double angle = Math.atan2(z + 2, x);
                    boolean ray = Math.floorMod((int) Math.floor(angle / Math.PI * 12.0), 2) == 0;
                    set(x, y - 1, z, x * x + (z + 2) * (z + 2) <= 5 ? GOLD : ray ? Blocks.YELLOW_CONCRETE.defaultBlockState() : BLACK);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -3; z <= -1; z++) {
                set(x, y, z, x == 0 && z == -2 ? GOLD : slab(Blocks.SMOOTH_QUARTZ_SLAB, false));
            }
        }
        set(CASE.getX(), CASE.getY(), CASE.getZ(), ModBlocks.TECH_CASE.get().defaultBlockState()
                .setValue(TechCaseBlock.FACING, Direction.SOUTH).setValue(TechCaseBlock.GENERATED, true));
        BlockPos at = o.offset(CASE);
        if (box.isInside(at) && level.getBlockEntity(at) instanceof TechCaseBlockEntity shown) {
            shown.setShown(new ItemStack(ModItems.SENTRY_SERUM.get()), TechCaseBlockEntity.Rule.ONCE);
        }
        // (3.46) behind it, the projector itself: a Hologram Maker for everyone who comes
        set(MAKER.getX(), MAKER.getY(), MAKER.getZ(), ModBlocks.TECH_CASE.get().defaultBlockState()
                .setValue(TechCaseBlock.FACING, Direction.SOUTH).setValue(TechCaseBlock.GENERATED, true));
        BlockPos maker = o.offset(MAKER);
        if (box.isInside(maker) && level.getBlockEntity(maker) instanceof TechCaseBlockEntity shown) {
            shown.setShown(new ItemStack(ModItems.HOLOGRAM_MAKER.get()), TechCaseBlockEntity.Rule.ANYONE);
        }
        int n = 0;
        for (int x : new int[] {-10, -5, 5, 10}) {
            set(x, y, -2, hologram(n % 2 == 1, false));
            lectern(x, y, -5, Direction.SOUTH, n + 4);
            n++;
        }
        for (int s : new int[] {-1, 1}) {
            for (int z : new int[] {-6, 1}) {
                fill(s * 3, y, z, s * 3, y + 4, z, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                set(s * 3, y + 2, z, SUN);
            }
            room(TOP, s, Room.SERUM);
            set(s * 12, y, -2, AIR);
        }
        for (int s : new int[] {-1, 1}) {
            // (the benches of the serum's makers stay behind the holograms)
            for (int z = -3; z <= 0; z++) {
                for (int i = 0; i < 3; i++) {
                    set(s * 12, y + i, z, AIR);
                }
            }
        }
        int over = y + rise(TOP) - 1;
        for (int x : new int[] {-11, -4, 0, 4, 11}) {
            for (int z : new int[] {-4, 0, 5}) {
                set(x, over, z, x == 0 ? SUN : LAMP);
            }
        }
        sign(0, y + 2, 1, Direction.NORTH, "sign.enhanced.oxe.vault.1", "sign.enhanced.oxe.vault.2", "sign.enhanced.oxe.vault.3");
    }

    private static BlockState hologram(boolean comics, boolean big) {
        return ModBlocks.SENTRY_HOLOGRAM.get().defaultBlockState().setValue(SentryHologramBlock.COMICS, comics)
                .setValue(SentryHologramBlock.BIG, big);
    }

    /** A file of the project, open on a lectern that is read from {@code facing}. */
    private void lectern(int x, int y, int z, Direction facing, int file) {
        set(x, y, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
        BlockPos pos = o.offset(x, y, z);
        if (box.isInside(pos) && level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
            lectern.setBook(OxeDocuments.file(file));
        }
    }

    private void sign(int x, int y, int z, Direction facing, String... keys) {
        set(x, y, z, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        BlockPos pos = o.offset(x, y, z);
        if (box.isInside(pos) && level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            Component[] lines = new Component[4];
            for (int i = 0; i < 4; i++) {
                lines[i] = i < keys.length ? Component.translatable(keys[i]) : Component.empty();
            }
            Signs.write(sign, lines);
        }
    }
}
