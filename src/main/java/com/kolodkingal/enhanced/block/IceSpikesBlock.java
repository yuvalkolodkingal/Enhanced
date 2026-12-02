package com.kolodkingal.enhanced.block;

import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * Iceman's spiked ice wall (3.21.1): a block of his crystal ice with spikes of ice on one side, for defence. Placed, its
 * spikes face the way he looked (away from him), so the side he built it from, the home side, is a plain wall of ice; and
 * whatever comes against its spiked side is pricked ({@code spikesDamage}), as by a cactus. (The spiked side's collision is
 * a little short of the spikes' points, as a cactus's is, so that what presses on it is inside the block's space.) Iceman
 * himself is never hurt by his own ice. As hard as his crystal ice, and as weak to fire and blasts.
 */
public class IceSpikesBlock extends Block {
    public static final MapCodec<IceSpikesBlock> CODEC = simpleCodec(IceSpikesBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    /** Drawn facing north (the spikes north): the wall of ice in the south half, the spikes reaching out of it. */
    private static final Map<Direction, VoxelShape> SHAPE = LabShapes.turned(new double[]{0, 0, 7, 16, 16, 16},
            new double[]{1, 1, 1, 15, 15, 7});
    /** What stops: the whole block but the last two pixels of the spikes. */
    private static final Map<Direction, VoxelShape> COLLISION = LabShapes.turned(new double[]{0, 0, 2, 16, 16, 16});

    public IceSpikesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** The spikes face away from whoever places it: the way he looks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION.get(state.getValue(FACING));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide() && pricks(state, pos, entity)) {
            entity.hurt(level.damageSources().cactus(), IcemanConfig.SPIKES_DAMAGE.get().floatValue());
        }
    }

    /** Whether the spikes prick this creature: it is on their side, and not Iceman. */
    public static boolean pricks(BlockState state, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof Player player && Powers.get(player).power() == Power.ICEMAN) {
            return false;
        }
        Direction facing = state.getValue(FACING);
        Vec3 off = entity.position().subtract(Vec3.atCenterOf(pos));
        return off.x * facing.getStepX() + off.z * facing.getStepZ() > 0.2;
    }
}
