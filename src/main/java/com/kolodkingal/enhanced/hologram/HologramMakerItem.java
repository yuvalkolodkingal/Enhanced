package com.kolodkingal.enhanced.hologram;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * The Hologram Maker (3.46), found in O.X.E.'s laboratory: each use puts a hologram down ({@link HologramMakerBlock}) and
 * opens its menu. It is never used up, so one is enough for as many holograms as its owner likes.
 */
public class HologramMakerItem extends BlockItem {
    public HologramMakerItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        int count = stack.getCount();
        InteractionResult result = super.place(context);
        if (result.consumesAction()) {
            stack.setCount(count);
            if (context.getPlayer() instanceof ServerPlayer player) {
                HologramMakerBlock.openMenu(player, context.getClickedPos());
            }
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced.hologram_maker.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("item.enhanced.hologram_maker.desc2").withStyle(ChatFormatting.AQUA));
    }
}
