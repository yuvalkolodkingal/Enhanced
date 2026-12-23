package com.kolodkingal.enhanced.gambit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Gambit's steel bo staff (3.31), plain or wrapped in his energy ({@link #charged}): it strikes, and held up (right click)
 * it guards what is before him ({@link GambitEvents}). It is his alone: he calls it and puts it away with G, and it is
 * gone when dropped ({@link GambitStaff}).
 */
public class GambitStaffItem extends SwordItem {
    public final boolean charged;

    public GambitStaffItem(boolean charged, Properties properties) {
        super(Tiers.NETHERITE, properties);
        this.charged = charged;
    }

    /** 8, as a netherite sword, a little quicker. (The charge's blow is added by {@link GambitEvents}.) */
    public static ItemAttributeModifiers attributes() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.2F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return charged || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(charged ? "item.enhanced.gambit_staff_charged.desc" : "item.enhanced.gambit_staff.desc")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
