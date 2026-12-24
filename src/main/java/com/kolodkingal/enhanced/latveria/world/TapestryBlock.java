package com.kolodkingal.enhanced.latveria.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The great tapestry of the castle of Latveria (3.29), the ruler's family picture: a mother and her son under a tree,
 * woven in gold and brown with a border of flowers, six blocks wide and eight tall. Each block of it is one square of
 * the picture ({@link #COLUMN} from the left as one looks at it, {@link #ROW} from the bottom), flat against the wall
 * behind it. Placed as one (its bottom middle where the item is used), broken as one.
 */
public class TapestryBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TapestryBlock> CODEC = simpleCodec(TapestryBlock::new);
    public static final int WIDTH = 6;
    public static final int HEIGHT = 8;
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, WIDTH - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, HEIGHT - 1);
    private static final VoxelShape NORTH = Block.box(0, 0, 14, 16, 16, 16);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 2);
    private static final VoxelShape WEST = Block.box(14, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = Block.box(0, 0, 0, 2, 16, 16);

    public TapestryBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COLUMN, 0).setValue(ROW, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COLUMN, ROW);
    }

    /** The way the picture's columns run in the world: to the right of one who looks at it. */
    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** Where the square (column, row) of a tapestry is, whose bottom left square (as one looks at it) is at {@code origin}. */
    public static BlockPos square(BlockPos origin, Direction facing, int column, int row) {
        return origin.relative(right(facing), column).above(row);
    }

    public BlockState square(Direction facing, int column, int row) {
        return defaultBlockState().setValue(FACING, facing).setValue(COLUMN, column).setValue(ROW, row);
    }

    /** The bottom left square of the tapestry a block of it belongs to. */
    private static BlockPos origin(BlockPos pos, BlockState state) {
        return pos.relative(right(state.getValue(FACING)), -state.getValue(COLUMN)).below(state.getValue(ROW));
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos().relative(right(facing), -(WIDTH / 2));
        for (int column = 0; column < WIDTH; column++) {
            for (int row = 0; row < HEIGHT; row++) {
                BlockPos at = square(origin, facing, column, row);
                if (at.getY() >= level.getMaxBuildHeight() || !level.getBlockState(at).canBeReplaced(context)) {
                    return null;
                }
            }
        }
        return square(facing, WIDTH / 2, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        BlockPos origin = origin(pos, state);
        for (int column = 0; column < WIDTH; column++) {
            for (int row = 0; row < HEIGHT; row++) {
                BlockPos at = square(origin, facing, column, row);
                if (!at.equals(pos)) {
                    level.setBlock(at, square(facing, column, row), 3);
                }
            }
        }
    }

    /**
     * (3.35.1) The tapestry drops one item, its lowest left square's (the loot table), whichever part is broken. In Creative that one goes
     * first and drops nothing, as a door's lower half does.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()) {
            BlockPos base = origin(pos, state);
            if (!base.equals(pos) && level.getBlockState(base).is(this)) {
                level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A square whose neighbour in the picture is gone goes with it (so the whole cloth comes down). */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        int column = state.getValue(COLUMN);
        int row = state.getValue(ROW);
        int wantedColumn = column;
        int wantedRow = row;
        if (direction == Direction.UP) {
            wantedRow++;
        } else if (direction == Direction.DOWN) {
            wantedRow--;
        } else if (direction == right(facing)) {
            wantedColumn++;
        } else if (direction == right(facing).getOpposite()) {
            wantedColumn--;
        } else {
            return state;
        }
        if (wantedColumn < 0 || wantedColumn >= WIDTH || wantedRow < 0 || wantedRow >= HEIGHT) {
            return state;
        }
        boolean whole = neighborState.is(this) && neighborState.getValue(FACING) == facing
                && neighborState.getValue(COLUMN) == wantedColumn && neighborState.getValue(ROW) == wantedRow;
        return whole ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
