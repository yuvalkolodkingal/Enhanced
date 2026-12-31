package com.kolodkingal.enhanced.oxe;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The enhanced Super Soldier Serum of Project Sentry (3.45), gold where the first one is blue: whoever drinks it becomes
 * the Sentry. There is one bottle in each of O.X.E.'s laboratories, no recipe, and neither Build Magic nor Matter
 * Manipulation makes another ({@code enhanced:build_never_copied}). Used up when it is drunk (not in Creative); the Sentry
 * himself is told he has no use for it, and keeps it.
 */
public class SentrySerumItem extends Item {
    private static final int DRINK_TICKS = 32;

    public SentrySerumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Powers.is(player, Power.SENTRY)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("message.enhanced.sentry_serum.already")
                        .withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player && !Powers.is(player, Power.SENTRY)) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            Powers.awaken(player, Power.SENTRY);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SERUM_CHOOSE.get(), SoundSource.PLAYERS,
                    1.0F, 0.8F);
        }
        return stack;
    }

    /** The golden liquid glows. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.enhanced.sentry_serum.tooltip").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("item.enhanced.sentry_serum.tooltip2").withStyle(ChatFormatting.GRAY));
    }
}
