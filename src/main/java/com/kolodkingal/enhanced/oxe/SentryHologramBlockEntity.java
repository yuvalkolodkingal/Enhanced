package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A {@link SentryHologramBlock}'s, only so that its hologram is drawn: all it shows is in the block's state. */
public class SentryHologramBlockEntity extends BlockEntity {
    public SentryHologramBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SENTRY_HOLOGRAM.get(), pos, state);
    }
}
