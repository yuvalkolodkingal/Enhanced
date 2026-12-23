package com.kolodkingal.enhanced.gambit.guild;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The vault of a guild (3.34): nothing breaks it, but whoever uses it and stays by it cracks it ({@link VaultCracking})
 * and takes the guild's emblem. It stands open a moment, then locks itself again, so every player can win an emblem.
 */
public class GuildVaultBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<GuildVaultBlock> CODEC = simpleCodec(GuildVaultBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** How long it stands open (ticks). */
    public static final int OPEN_TICKS = 80;

    private final Guild guild;

    /** (For the codec, which nothing of the mod's reads: a vault of the thieves.) */
    private GuildVaultBlock(Properties properties) {
        this(properties, Guild.THIEVES);
    }

    public GuildVaultBlock(Properties properties, Guild guild) {
        super(properties);
        this.guild = guild;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    public Guild guild() {
        return guild;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && !state.getValue(OPEN)) {
            VaultCracking.start(server, pos, this);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Opens it, and has it lock itself again. */
    void open(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(OPEN, true), 3);
        level.scheduleTick(pos, this, OPEN_TICKS);
        level.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.2F, 0.6F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) {
            level.setBlock(pos, state.setValue(OPEN, false), 3);
            level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.2F, 0.6F);
        }
    }
}
