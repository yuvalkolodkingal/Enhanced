package com.kolodkingal.enhanced.hologram;

import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.config.HologramConfig;
import com.kolodkingal.enhanced.network.HologramPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A hologram of any hero, symbol or picture (3.46): the plate a {@link HologramMakerItem} puts down, with what it shows
 * turning over it ({@code client/hologram/HologramMakerRenderer}). Any player who right-clicks it gets the menu that says
 * what it shows and how big ({@code client/hologram/HologramScreen}). Broken, it leaves nothing: the maker is not used up.
 */
public class HologramMakerBlock extends BaseEntityBlock {
    public static final MapCodec<HologramMakerBlock> CODEC = simpleCodec(HologramMakerBlock::new);
    /** From how far (blocks) the menu works. */
    public static final double REACH = 10.0;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0);

    public HologramMakerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            openMenu(server, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static void openMenu(ServerPlayer player, BlockPos pos) {
        if (player.level().getBlockEntity(pos) instanceof HologramMakerBlockEntity maker) {
            Net.sendToPlayer(player, new HologramPayload.Menu(pos, maker.show()));
            player.level().playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5F, 1.8F);
        }
    }

    /** What {@code player} chose in the menu: any player may, who is near it. */
    public static void choose(ServerPlayer player, BlockPos pos, HologramShow show) {
        HologramShow checked = show.checked();
        if (checked == null || player.isSpectator() || !player.isAlive() || !player.level().isLoaded(pos)
                || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > REACH * REACH) {
            return;
        }
        if (checked.isPicture() && EnhancedConfig.SPEC.isLoaded() && !HologramConfig.OWN_PICTURES.get()) {
            player.displayClientMessage(Component.translatable("message.enhanced.hologram.no_pictures"), true);
            return;
        }
        if (player.level().getBlockEntity(pos) instanceof HologramMakerBlockEntity maker && !maker.show().equals(checked)) {
            maker.setShow(checked);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HologramMakerBlockEntity(pos, state);
    }
}
