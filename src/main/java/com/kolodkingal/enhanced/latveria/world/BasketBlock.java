package com.kolodkingal.enhanced.latveria.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wicker basket of a Latveria market stall (3.29), heaped with what the stall sells: red apples, green pears, loaves
 * of bread, cabbages, wheels of cheese. Only to look at (the stall's keeper sells the real thing); a use with an empty
 * hand turns to the next goods, so a builder can heap it as he likes.
 */
public class BasketBlock extends Block {
    public static final MapCodec<BasketBlock> CODEC = simpleCodec(BasketBlock::new);
    public static final int APPLES = 0;
    public static final int PEARS = 1;
    public static final int BREAD = 2;
    public static final int CABBAGES = 3;
    public static final int CHEESE = 4;
    public static final IntegerProperty GOODS = IntegerProperty.create("goods", 0, 4);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);

    public BasketBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GOODS, APPLES));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GOODS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
