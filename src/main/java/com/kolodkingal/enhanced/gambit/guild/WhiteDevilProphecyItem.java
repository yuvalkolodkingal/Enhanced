package com.kolodkingal.enhanced.gambit.guild;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The prophecy of the White Devil (3.34): a book to open and read, and the heart of the Amulet of Union. */
public class WhiteDevilProphecyItem extends Item {
    /** Opens its pages; put here by the client's setup (nothing on a server). */
    public static Runnable reader = () -> {
    };

    public WhiteDevilProphecyItem(Properties properties) {
        super(properties);
    }

    /** Whether the player holds the prophecy in either hand. */
    public static boolean holds(Player player) {
        return player.getMainHandItem().getItem() instanceof WhiteDevilProphecyItem
                || player.getOffhandItem().getItem() instanceof WhiteDevilProphecyItem;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            reader.run();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced.white_devil_prophecy.desc").withStyle(ChatFormatting.DARK_RED));
        tooltip.add(Component.translatable("item.enhanced.white_devil_prophecy.use").withStyle(ChatFormatting.GRAY));
    }
}
