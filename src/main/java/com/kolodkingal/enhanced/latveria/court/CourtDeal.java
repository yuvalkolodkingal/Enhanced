package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.doom.DoomWitch;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A player's deal with Doom (3.29). Who joins him is given the Book of Doom and becomes a witch of his court in the
 * suit he chose ({@link #join}). From then on Doom asks a tribute of him each day ({@link Tribute}): the day it is
 * asked and the whole day after are his to bring it ({@link #pay}, before the throne); the dawn after it is paid, the
 * next is asked. A tribute still owed when its second day ends costs him everything ({@link #revoke}): the powers are
 * taken back and the Book crumbles to ash.
 *
 * <p>The deal is kept in {@link CourtData} (with the world, for the whole server), not on the player: it holds through
 * logging out, dying and every dimension, and each player has his own. {@link #tick} looks at it every two seconds of
 * the player's own ticks, wherever he is; the days are the Overworld's.
 */
public final class CourtDeal {
    /** How often a player's deal is looked at (ticks). */
    static final int PERIOD = 40;
    /** What the Book carries of the deal, for its tooltip (the client has no other way to know). */
    public static final String TAG_ITEM = "court_item";
    public static final String TAG_COUNT = "court_count";
    public static final String TAG_PAID = "court_paid";

    private CourtDeal() {
    }

    @Nullable
    public static CourtData.Deal deal(ServerPlayer player) {
        return CourtData.get(player.server).deal(player.getUUID());
    }

    /** Whether the player is sworn to Doom now (a deal, and the court's powers). */
    public static boolean sworn(ServerPlayer player) {
        return deal(player) != null && Powers.is(player, Court.SWORN_POWER);
    }

    /** The tribute's two arguments for a line: how many, and the item's name (translated by the client). */
    public static List<String> args(CourtData.Deal deal) {
        return List.of(String.valueOf(deal.count()), "@" + Tribute.item(deal.item()).getDescriptionId());
    }

    /**
     * The player joins Doom: he is a witch of his court in the suit {@code choice} (0 purple, 1 green, 2 orange), the
     * Book of Doom is his, and the first tribute is asked.
     */
    public static CourtData.Deal join(ServerPlayer player, int choice) {
        CourtData data = CourtData.get(player.server);
        int suit = Math.floorMod(choice, DoomWitch.SUITS.length);
        Tribute.Ask ask = Tribute.pick(player.getRandom(), null);
        CourtData.Deal deal = new CourtData.Deal(suit, Court.day(player.server), ask.item(), ask.count(), false, false);
        data.setDeal(player.getUUID(), deal);
        Powers.awaken(player, Court.SWORN_POWER, DoomWitch.SUITS[suit]);
        if (!hasBook(player)) {
            ItemStack book = new ItemStack(ModItems.DARK_BOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
        stamp(player, deal);
        ServerLevel level = player.serverLevel();
        Court.flare(level, player.position().add(0.0, 1.0, 0.0), 80, 0.7);
        Court.smoke(level, player.position().add(0.0, 1.0, 0.0), 20);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.2F, 0.6F);
        return deal;
    }

    /** He brings what was asked: taken from him, and the day is paid. False (nothing taken) if he lacks it or owes nothing. */
    public static boolean pay(ServerPlayer player) {
        CourtData data = CourtData.get(player.server);
        CourtData.Deal deal = data.deal(player.getUUID());
        if (deal == null || deal.paid() || !Tribute.take(player, deal.item(), deal.count())) {
            return false;
        }
        deal = deal.paidNow();
        data.setDeal(player.getUUID(), deal);
        stamp(player, deal);
        ServerLevel level = player.serverLevel();
        Court.flare(level, player.position().add(0.0, 1.0, 0.0), 40, 0.5);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 0.6F);
        return true;
    }

    /** Doom takes back what he gave: the powers are gone, the Book is ash, and he remembers. */
    public static void revoke(ServerPlayer player, String lineKey) {
        CourtData data = CourtData.get(player.server);
        data.setDeal(player.getUUID(), null);
        data.setBroke(player.getUUID(), true);
        if (Powers.is(player, Court.SWORN_POWER)) {
            Powers.setPower(player, Power.NONE);
        }
        crumble(player);
        ServerLevel level = player.serverLevel();
        Court.smoke(level, player.position().add(0.0, 1.0, 0.0), 60);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 1.0F, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.7F);
        Court.say(player, lineKey, List.of());
    }

    /** Every {@link #PERIOD} ticks of a player, wherever he is: his deal's day. */
    public static void tick(ServerPlayer player) {
        if ((player.tickCount + player.getId()) % PERIOD != 0 || !player.isAlive()) {
            return;
        }
        check(player);
    }

    /** Looks at the player's deal now (the tick's work; the tests call it). */
    public static void check(ServerPlayer player) {
        CourtData data = CourtData.get(player.server);
        CourtData.Deal deal = data.deal(player.getUUID());
        if (deal == null) {
            // A Book with no deal behind it is only ash waiting to fall (a Book handed over, kept from a broken deal).
            if (hasBook(player) && crumble(player) > 0) {
                Court.smoke(player.serverLevel(), player.position().add(0.0, 1.0, 0.0), 20);
                Court.say(player, "npc.enhanced.doctor_doom.book_ash", List.of());
            }
            return;
        }
        if (!Powers.is(player, Court.SWORN_POWER)) {
            // He became someone else: the deal is over, with no grudge (he broke no word).
            data.setDeal(player.getUUID(), null);
            crumble(player);
            Court.smoke(player.serverLevel(), player.position().add(0.0, 1.0, 0.0), 20);
            Court.say(player, "npc.enhanced.doctor_doom.released", List.of());
            return;
        }
        long today = Court.day(player.server);
        if (today < deal.day()) {
            // (The world's clock was turned back: the tribute asked is today's.)
            deal = new CourtData.Deal(deal.suit(), today, deal.item(), deal.count(), deal.paid(), false);
            data.setDeal(player.getUUID(), deal);
        } else if (today > deal.day()) {
            if (deal.paid()) {
                deal = deal.asked(today, Tribute.pick(player.getRandom(), deal.item()));
                data.setDeal(player.getUUID(), deal);
                stamp(player, deal);
                Court.say(player, "npc.enhanced.doctor_doom.demand", args(deal));
                player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F);
            } else if (today > deal.day() + 1) {
                revoke(player, "npc.enhanced.doctor_doom.revoked");
                return;
            } else if (!deal.warned()) {
                deal = deal.warnedNow();
                data.setDeal(player.getUUID(), deal);
                Court.say(player, "npc.enhanced.doctor_doom.last_day", args(deal));
            }
        }
        if (!hasBook(player)) {
            // (The Book is the deal's: lost, thrown or burnt, it is in his hands again.)
            ItemStack book = new ItemStack(ModItems.DARK_BOOK.get());
            if (player.getInventory().add(book)) {
                stamp(player, deal);
            }
        }
    }

    public static boolean hasBook(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(ModItems.DARK_BOOK.get())) {
                return true;
            }
        }
        return false;
    }

    /** Writes the deal's tribute on every Book the player carries (its tooltip reads it). */
    static void stamp(ServerPlayer player, CourtData.Deal deal) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.DARK_BOOK.get())) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                    tag.putString(TAG_ITEM, deal.item());
                    tag.putInt(TAG_COUNT, deal.count());
                    tag.putBoolean(TAG_PAID, deal.paid());
                });
            }
        }
    }

    /** Every Book the player carries falls to ash; how many did. */
    static int crumble(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int gone = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(ModItems.DARK_BOOK.get())) {
                inventory.setItem(slot, ItemStack.EMPTY);
                gone++;
            }
        }
        return gone;
    }
}
