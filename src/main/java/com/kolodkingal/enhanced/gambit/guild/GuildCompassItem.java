package com.kolodkingal.enhanced.gambit.guild;

import com.kolodkingal.enhanced.finders.LocatorState;
import com.kolodkingal.enhanced.finders.SiteSearch;
import com.kolodkingal.enhanced.platform.ext.ItemExt;
import com.kolodkingal.enhanced.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * The compass to a guild's house (3.34). In a hand it looks for the nearest one ({@link SiteSearch}, as the Stone
 * Locator does) and then keeps to that house for good; use it to hear how far it is. The guilds stand only in the
 * X-Men's universe: anywhere else the needle spins.
 */
public class GuildCompassItem extends Item implements ItemExt.ReequipAnimation {
    /** How often a held compass reads. */
    private static final int READ_TICKS = 20;

    private final Guild guild;

    public GuildCompassItem(Properties properties, Guild guild) {
        super(properties);
        this.guild = guild;
    }

    public Guild guild() {
        return guild;
    }

    private static LocatorState state(ItemStack stack) {
        LocatorState state = stack.get(ModDataComponents.LOCATOR.get());
        return state == null ? LocatorState.EMPTY : state;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (entity instanceof ServerPlayer player && (selected || player.getOffhandItem() == stack) && player.tickCount % READ_TICKS == 0) {
            read(player, stack);
        }
    }

    /** Looks for its house, until it has found one. */
    public void read(ServerPlayer player, ItemStack stack) {
        LocatorState before = state(stack);
        if (before.target().isPresent()) {
            return;
        }
        LocatorState after;
        if (SiteSearch.probes(player.serverLevel(), guild.house()).isEmpty()) {
            after = before.withReading(Optional.empty(), LocatorState.OTHER_REALM, 0, Optional.empty());
        } else {
            SiteSearch.Answer answer = SiteSearch.ask(player, guild.house(), null, SiteSearch.radius(player.level().dimension()));
            after = before.withReading(answer.pos().map(pos -> GlobalPos.of(player.level().dimension(), pos)), answer.status(), 0, Optional.empty());
        }
        if (!after.equals(before)) {
            stack.set(ModDataComponents.LOCATOR.get(), after);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            read(server, stack);
            server.displayClientMessage(says(server, state(stack)).withStyle(s -> s.withColor(guild.color())), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private net.minecraft.network.chat.MutableComponent says(ServerPlayer player, LocatorState state) {
        String key = "message.enhanced.guild_compass.";
        GlobalPos target = state.target().orElse(null);
        if (target != null && target.dimension() == player.level().dimension()) {
            BlockPos at = target.pos();
            int blocks = (int) Math.round(Math.hypot(at.getX() - player.getX(), at.getZ() - player.getZ()));
            return blocks < 24 ? Component.translatable(key + "here") : Component.translatable(key + "distance", blocks);
        }
        if (target != null || state.status() == LocatorState.OTHER_REALM) {
            return Component.translatable(key + "other_universe");
        }
        return Component.translatable(key + (state.status() == LocatorState.TOO_FAR ? "too_far" : "searching"));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced." + guild.id() + "_guild_compass.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.enhanced.guild_compass.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
