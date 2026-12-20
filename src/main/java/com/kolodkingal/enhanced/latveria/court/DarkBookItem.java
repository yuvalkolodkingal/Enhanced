package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.doom.DoomWitch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Book of Doom (3.29): the dark book Doom gives whoever joins his court (black leather, iron clasps, the green sigil of
 * his mask). It is the sign of the deal: while the deal holds it cannot be lost (it is back in its owner's hands), and when
 * the deal ends it crumbles to ash in green-black smoke. Its tooltip shows the tribute Doom demands today; using it tells
 * the same; Sneak + use puts the witch's eyeless mask on its owner, or takes it off ({@link DoomWitch#setMask}).
 */
public class DarkBookItem extends Item {
    public DarkBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            if (!CourtDeal.sworn(server)) {
                server.displayClientMessage(Component.translatable("message.enhanced.dark_book.silent").withStyle(ChatFormatting.GRAY), true);
            } else if (player.isShiftKeyDown()) {
                toggleMask(server);
            } else {
                tell(server);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    /** Puts the mask on if it is off, and off if it is on; returns whether it is on now (what was asked of the mask). */
    public static boolean toggleMask(ServerPlayer player) {
        boolean on = !DoomWitch.masked(player);
        DoomWitch.setMask(player, on);
        ServerLevel level = player.serverLevel();
        Court.smoke(level, player.getEyePosition(), 10);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, on ? 0.7F : 1.1F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.dark_book.mask_on" : "message.enhanced.dark_book.mask_off")
                .withStyle(ChatFormatting.DARK_GREEN), true);
        return on;
    }

    /** Tells the Book's owner what is asked of him today. */
    private static void tell(ServerPlayer player) {
        CourtData.Deal deal = CourtDeal.deal(player);
        if (deal == null) {
            return;
        }
        Component item = new ItemStack(Tribute.item(deal.item())).getHoverName();
        player.displayClientMessage(deal.paid()
                ? Component.translatable("message.enhanced.dark_book.paid").withStyle(ChatFormatting.GREEN)
                : Component.translatable("message.enhanced.dark_book.owed", deal.count(), item).withStyle(ChatFormatting.DARK_GREEN), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced.dark_book.desc").withStyle(ChatFormatting.DARK_GREEN));
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.contains(CourtDeal.TAG_ITEM)) {
            CompoundTag tag = data.copyTag();
            Component item = new ItemStack(Tribute.item(tag.getString(CourtDeal.TAG_ITEM))).getHoverName();
            String key = CourtDeal.TAG_COUNT;
            int count = tag.getInt(key);
            tooltip.add(tag.getBoolean(CourtDeal.TAG_PAID)
                    ? Component.translatable("item.enhanced.dark_book.paid").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("item.enhanced.dark_book.tribute", count, item).withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("item.enhanced.dark_book.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.enhanced.dark_book.desc3").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }
}
