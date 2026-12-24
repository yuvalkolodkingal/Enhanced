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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Statue of the Sovereign (3.29), the great bronze statue that stands round the castle of Latveria and in its
 * square: a crowned ruler in a long robe and a mantle, both hands on a great sword, on a granite plinth. Four blocks
 * tall: a column of four parts of this block, of which the first draws the plinth and the robe and the third the body
 * and the head (each a model two blocks high); the other two only fill the room. Placed as one, broken as one.
 */
public class StatueBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<StatueBlock> CODEC = simpleCodec(StatueBlock::new);
    /** How many blocks tall the statue is, and which of them a block is (0 the lowest). */
    public static final int PARTS = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    private static final VoxelShape PLINTH = Block.box(0, 0, 0, 16, 16, 16);
    private static final VoxelShape BODY = Block.box(1, 0, 2, 15, 16, 14);
    private static final VoxelShape BODY_X = Block.box(2, 0, 1, 14, 16, 15);

    public StatueBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** The part {@code part} of a statue that faces {@code facing} (the generator's and the placing's). */
    public BlockState part(Direction facing, int part) {
        return defaultBlockState().setValue(FACING, facing).setValue(PART, part);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        for (int i = 1; i < PARTS; i++) {
            if (pos.getY() + i >= level.getMaxBuildHeight() || !level.getBlockState(pos.above(i)).canBeReplaced(context)) {
                return null;
            }
        }
        return part(context.getHorizontalDirection().getOpposite(), 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int i = 1; i < PARTS; i++) {
            level.setBlock(pos.above(i), state.setValue(PART, i), 3);
        }
    }

    /**
     * (3.35.1) The statue drops one item, its lowest part's (the loot table), whichever part is broken. In Creative that one goes
     * first and drops nothing, as a door's lower half does.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()) {
            BlockPos base = pos.below(state.getValue(PART));
            if (!base.equals(pos) && level.getBlockState(base).is(this)) {
                level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A part whose neighbour above or below is no longer the statue's next part goes with it. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        int part = state.getValue(PART);
        if (direction == Direction.UP && part < PARTS - 1 || direction == Direction.DOWN && part > 0) {
            int wanted = part + (direction == Direction.UP ? 1 : -1);
            if (!neighborState.is(this) || neighborState.getValue(PART) != wanted) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(PART) == 0) {
            return PLINTH;
        }
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? BODY : BODY_X;
    }
}
