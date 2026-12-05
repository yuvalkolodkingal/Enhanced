package com.kolodkingal.enhanced.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.HalfTransparentBlock;

/**
 * Iceman's crystal ice (3.21.1): blocks of the clear, blue, glowing ice of his Ice Eruption, for building. He makes them
 * from the ice weapons screen, 64 at a time. As hard to break as obsidian, but it melts before fire and blasts: an
 * explosion breaks it easily (its blast resistance is low), and a fireball that strikes it shatters it ({@code
 * IcemanEvents.onFireballImpact}). Like ice and glass, the faces between two of its blocks are not drawn.
 */
public class IceCrystalBlock extends HalfTransparentBlock {
    public static final MapCodec<IceCrystalBlock> CODEC = simpleCodec(IceCrystalBlock::new);

    public IceCrystalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HalfTransparentBlock> codec() {
        return CODEC;
    }
}
