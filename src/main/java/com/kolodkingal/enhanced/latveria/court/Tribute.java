package com.kolodkingal.enhanced.latveria.court;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The daily tribute of Doom's court (3.29): each day he asks his sworn for one of these, so many of it. All of them
 * are things a player gets in an ordinary day (food, ores, what the creatures drop, what a workshop makes), none of them a
 * journey of its own; the counts are a few minutes' work.
 */
public final class Tribute {
    /** What is asked: an item (its registry id) and how many. */
    public record Ask(String item, int count) {
    }

    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();
    private static final List<Ask> ASKS = new ArrayList<>();

    private static void add(Item item, int count) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        ITEMS.put(id, item);
        ASKS.add(new Ask(id, count));
    }

    static {
        // the table
        add(Items.BREAD, 6);
        add(Items.APPLE, 8);
        add(Items.GOLDEN_CARROT, 4);
        add(Items.COOKED_BEEF, 6);
        add(Items.COOKED_SALMON, 4);
        add(Items.PUMPKIN_PIE, 3);
        add(Items.CAKE, 1);
        add(Items.COOKIE, 8);
        add(Items.SWEET_BERRIES, 12);
        add(Items.HONEY_BOTTLE, 2);
        // the mine
        add(Items.COAL, 16);
        add(Items.IRON_INGOT, 8);
        add(Items.COPPER_INGOT, 12);
        add(Items.GOLD_INGOT, 4);
        add(Items.REDSTONE, 12);
        add(Items.LAPIS_LAZULI, 8);
        add(Items.QUARTZ, 8);
        add(Items.AMETHYST_SHARD, 6);
        add(Items.EMERALD, 3);
        add(Items.DIAMOND, 1);
        add(Items.OBSIDIAN, 4);
        add(Items.GLOWSTONE_DUST, 8);
        // the hunt
        add(Items.BONE, 8);
        add(Items.GUNPOWDER, 6);
        add(Items.STRING, 8);
        add(Items.LEATHER, 6);
        add(Items.FEATHER, 6);
        add(Items.ENDER_PEARL, 2);
        add(Items.SLIME_BALL, 3);
        add(Items.BLAZE_POWDER, 2);
        // the workshop
        add(Items.BOOK, 3);
        add(Items.PAPER, 12);
        add(Items.CANDLE, 4);
        add(Items.LANTERN, 2);
        add(Items.ARROW, 16);
        add(Items.GLASS_BOTTLE, 6);
        add(Items.WHITE_WOOL, 8);
        add(Items.SPRUCE_LOG, 16);
        add(Items.SNOWBALL, 16);
    }

    private Tribute() {
    }

    /** Everything he may ask for. */
    public static List<Ask> all() {
        return List.copyOf(ASKS);
    }

    /** A tribute at random, never the one asked the day before ({@code last}, an item id or null). */
    public static Ask pick(RandomSource random, @Nullable String last) {
        Ask ask = ASKS.get(random.nextInt(ASKS.size()));
        if (ask.item().equals(last)) {
            ask = ASKS.get((ASKS.indexOf(ask) + 1 + random.nextInt(ASKS.size() - 1)) % ASKS.size());
        }
        return ask;
    }

    /** The item of an id of the table (bread for an id that is no longer in it). */
    public static Item item(String id) {
        return ITEMS.getOrDefault(id, Items.BREAD);
    }

    /** How many of the tribute's item the player carries. */
    public static int carried(ServerPlayer player, String id) {
        Item item = item(id);
        Inventory inventory = player.getInventory();
        int found = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    /** Takes {@code count} of the item from the player; false (nothing taken) if he carries fewer. */
    public static boolean take(ServerPlayer player, String id, int count) {
        if (carried(player, id) < count) {
            return false;
        }
        Item item = item(id);
        Inventory inventory = player.getInventory();
        int left = count;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                int some = Math.min(left, stack.getCount());
                inventory.removeItem(slot, some);
                left -= some;
            }
        }
        return true;
    }
}
