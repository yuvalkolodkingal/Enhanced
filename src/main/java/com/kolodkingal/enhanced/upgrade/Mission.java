package com.kolodkingal.enhanced.upgrade;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * A mission of a hero (3.39), done once: items to have in the inventory at one time (nothing is taken), a potion to have, or
 * enemies to defeat as that hero.
 *
 * @param target the item, the potion or the kind of creature by its id ({@link #ANY_MONSTER}: any), or the boss's id
 * @param icon   the item the menu shows it with
 * @param last   whether it stands before the hero's strongest ability (else before the one that comes before it)
 */
public record Mission(Kind kind, String target, int count, String icon, boolean last) {
    public enum Kind {
        /** Have {@link #count} of an item at once. */
        GET,
        /** Have a potion (a drinkable one; its strong and its long kind count too). */
        BREW,
        /** Defeat {@link #count} of a kind of creature. */
        DEFEAT,
        /** Take part in defeating one of the mod's great bosses ({@code boss.BossKind}). */
        BOSS
    }

    public static final String ANY_MONSTER = "monsters";

    /** What it is saved by. */
    public String id() {
        return kind.name().toLowerCase(java.util.Locale.ROOT) + "/" + target;
    }

    /** "Collect 50 × Cobweb", "Defeat Thanos". */
    public Component title() {
        return switch (kind) {
            case GET -> count == 1 ? Component.translatable("upgrade.enhanced.mission.get_one", targetName())
                    : Component.translatable("upgrade.enhanced.mission.get", count, targetName());
            case BREW -> Component.translatable("upgrade.enhanced.mission.brew", targetName());
            case DEFEAT -> count == 1 ? Component.translatable("upgrade.enhanced.mission.boss", targetName())
                    : Component.translatable("upgrade.enhanced.mission.defeat", count, targetName());
            case BOSS -> Component.translatable("upgrade.enhanced.mission.boss", targetName());
        };
    }

    private Component targetName() {
        return switch (kind) {
            case GET -> new ItemStack(item(target)).getHoverName();
            case BREW -> iconStack().getHoverName();
            case BOSS -> Component.translatable("entity.enhanced." + target);
            case DEFEAT -> target.equals(ANY_MONSTER) ? Component.translatable("upgrade.enhanced.mission.monsters")
                    : Component.translatable("entity." + target.replace(':', '.'));
        };
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.BARRIER);
    }

    public ItemStack iconStack() {
        if (kind == Kind.BREW) {
            return BuiltInRegistries.POTION.getOptional(ResourceLocation.parse(target)).map(BuiltInRegistries.POTION::wrapAsHolder)
                    .map(potion -> PotionContents.createItemStack(Items.POTION, potion)).orElse(new ItemStack(Items.POTION));
        }
        return new ItemStack(item(icon));
    }

    /** How far along it is, at most {@link #count} (both sides: the inventory is counted as it is now). */
    public int progress(Player player, HeroProgress progress) {
        if (progress.missions().contains(id())) {
            return count;
        }
        return Math.min(count, switch (kind) {
            case GET, BREW -> held(player);
            case DEFEAT, BOSS -> progress.kills().getOrDefault(id(), 0);
        });
    }

    private int held(Player player) {
        Inventory inventory = player.getInventory();
        Item wanted = kind == Kind.GET ? item(target) : null;
        int found = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (wanted != null ? stack.is(wanted) : isPotion(stack)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    private boolean isPotion(ItemStack stack) {
        PotionContents contents = stack.is(Items.POTION) ? stack.get(DataComponents.POTION_CONTENTS) : null;
        return contents != null && contents.potion().flatMap(potion -> potion.unwrapKey())
                .filter(key -> key.location().toString().replace(":strong_", ":").replace(":long_", ":").equals(target)).isPresent();
    }
}
