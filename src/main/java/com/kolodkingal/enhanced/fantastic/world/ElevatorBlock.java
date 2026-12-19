package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.network.FantasticScreenPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The panel of the Baxter Building's elevator (3.26): used, it opens the elevator's screen (the lobby, the family's
 * home, Reed's laboratory, the roof); the server takes the rider to the floor chosen ({@link Elevator}).
 */
public class ElevatorBlock extends Block {
    public static final MapCodec<ElevatorBlock> CODEC = simpleCodec(ElevatorBlock::new);

    public ElevatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            Net.sendToPlayer(server, new FantasticScreenPayload(FantasticScreenPayload.ELEVATOR, Baxter.floorAt(pos.getY() - 1)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
