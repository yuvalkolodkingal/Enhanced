package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.deadpool.Katanas;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Gambit's steel staff (3.31): G calls it to his hand and puts it away, B wraps it in his energy for a while. */
public final class GambitStaff {
    /** How long the staff holds his energy, and the rest after it before it may be charged again. */
    public static final int CHARGE_TICKS = 400;
    public static final int CHARGE_REST = 200;
    /** What a charged blow adds, and what a guarded blow keeps of its damage (a charged guard stops it all). */
    public static final float CHARGED_BLOW = 7.0F;
    public static final float GUARD_KEEPS = 0.3F;

    public static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof GambitStaffItem;
    }

    public static boolean isCharged(ItemStack stack) {
        return stack.getItem() instanceof GambitStaffItem staff && staff.charged;
    }

    /** G: the staff comes to his hand, or goes. */
    public static boolean toggle(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.GAMBIT_STAFF)) {
            return false;
        }
        if (remove(player)) {
            GambitAbilities.state(player.getUUID()).staffUntil = 0;
            flash(player, 10);
            GambitAbilities.sound(player, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8F, 1.4F);
            return true;
        }
        return summon(player, new ItemStack(ModItems.GAMBIT_STAFF.get()));
    }

    private static boolean summon(ServerPlayer player, ItemStack staff) {
        ItemStack held = player.getMainHandItem();
        if (!held.isEmpty()) {
            int free = player.getInventory().getFreeSlot();
            if (free < 0) {
                player.displayClientMessage(Component.translatable("message.enhanced.gambit.no_room").withStyle(ChatFormatting.GRAY), true);
                return false;
            }
            player.getInventory().setItem(free, held);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        flash(player, 16);
        GambitAbilities.sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.0F, 1.5F);
        return true;
    }

    /** B: his energy runs along the staff (called first if he does not hold it). */
    public static boolean charge(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.GAMBIT_STAFF_CHARGE) || !data.isReady(HeroAbility.GAMBIT_STAFF_CHARGE, now)) {
            return false;
        }
        ItemStack charged = new ItemStack(ModItems.GAMBIT_STAFF_CHARGED.get());
        if (isStaff(player.getMainHandItem())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, charged);
        } else {
            remove(player);
            if (!summon(player, charged)) {
                return false;
            }
        }
        GambitAbilities.state(player.getUUID()).staffUntil = now + CHARGE_TICKS;
        data.startCooldown(HeroAbility.GAMBIT_STAFF_CHARGE, now, CHARGE_TICKS + CHARGE_REST);
        flash(player, 30);
        GambitAbilities.sound(player, SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.7F);
        return true;
    }

    /** Whether he guards with the staff now against what comes from {@code from}. */
    public static boolean guards(ServerPlayer player, Vec3 from) {
        return player.isUsingItem() && isStaff(player.getUseItem()) && Katanas.inFront(player, from);
    }

    /** The staff's own time: the charge runs out, with sparks along it while it lasts. */
    static void tick(ServerPlayer player, GambitAbilities.State state, long now) {
        if (state.staffUntil == 0) {
            return;
        }
        if (now >= state.staffUntil) {
            state.staffUntil = 0;
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (isCharged(inventory.getItem(i))) {
                    inventory.setItem(i, new ItemStack(ModItems.GAMBIT_STAFF.get()));
                }
            }
            GambitAbilities.sound(player, SoundEvents.BEACON_DEACTIVATE, 0.5F, 1.8F);
        } else if (now % 3 == 0 && (isCharged(player.getMainHandItem()) || isCharged(player.getOffhandItem()))) {
            flash(player, 2);
        }
    }

    /** The staff is his alone: one another player holds is gone, and one charged past its time is plain steel again. */
    static void everyPlayerTick(ServerPlayer player, PowerData data) {
        if (player.tickCount % 20 != 0) {
            return;
        }
        if (!data.has(HeroAbility.GAMBIT_STAFF) && !data.has(HeroAbility.GAMBIT_STAFF_CHARGE)) {
            remove(player);
            return;
        }
        GambitAbilities.State state = GambitAbilities.state(player.getUUID());
        if (state.staffUntil == 0) {
            state.staffUntil = hasCharged(player) ? 1 : 0; // (the next tick turns it back)
        }
    }

    private static boolean hasCharged(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isCharged(inventory.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    /** Takes every staff the player has. Returns whether there was one. */
    static boolean remove(ServerPlayer player) {
        boolean any = false;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isStaff(inventory.getItem(i))) {
                inventory.setItem(i, ItemStack.EMPTY);
                any = true;
            }
        }
        return any;
    }

    private static void flash(ServerPlayer player, int motes) {
        Vec3 hand = GambitAbilities.hand(player);
        player.serverLevel().sendParticles(new EnergyParticleOptions(GambitBlast.PINK, 0.7F), hand.x, hand.y + 0.2, hand.z, motes, 0.12, 0.5, 0.12, 0.02);
        player.serverLevel().sendParticles(new EnergyParticleOptions(GambitBlast.VIOLET, 0.6F), hand.x, hand.y + 0.2, hand.z, motes / 2, 0.12, 0.5, 0.12, 0.02);
    }

    private GambitStaff() {
    }
}
