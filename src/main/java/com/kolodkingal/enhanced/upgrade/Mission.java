package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.stones.StoneLedger;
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

import java.util.List;
import java.util.stream.Stream;

/**
 * A mission of a hero (3.39), done once: items or a potion to hand in (3.42, Yuval: with a click, and they are gone), items
 * only to have, enemies to defeat as that hero, or all of his other abilities to unlock.
 *
 * @param target the item, the potion or the kind of creature by its id ({@link #ANY_MONSTER}: any), the boss's id, or the
 *               hero's own name ({@link Kind#ABILITIES})
 * @param icon   the item the menu shows it with
 * @param last   whether it stands before the hero's strongest ability (else before the one that comes before it)
 */
public record Mission(Kind kind, String target, int count, String icon, boolean last) {
    public enum Kind {
        /** Hand in {@link #count} of an item, all at once. */
        GET,
        /** Have {@link #count} of an item at once: nothing is taken. */
        HAVE,
        /** Hand in a potion (a drinkable one; its strong and its long kind count too). */
        BREW,
        /** Defeat {@link #count} of a kind of creature. */
        DEFEAT,
        /** Take part in defeating one of the mod's great bosses ({@code boss.BossKind}). */
        BOSS,
        /** Unlock every ability of the hero but the last. It is counted from what he has now, never saved. */
        ABILITIES
    }

    public static final String ANY_MONSTER = "monsters";

    /** How many it asks for. */
    @Override
    public int count() {
        return kind == Kind.ABILITIES ? (int) others().count() : count;
    }

    /** The abilities of the hero {@link Kind#ABILITIES} asks for. */
    private Stream<UpgradeNode> others() {
        Power hero = Power.byName(target);
        return (hero == null ? List.<UpgradeNode>of() : UpgradeTree.of(hero)).stream().filter(node -> !node.last());
    }

    /** Whether the player hands something in for it, and it is taken from him. */
    public boolean takes() {
        return kind == Kind.GET || kind == Kind.BREW;
    }

    public boolean done(Player player, HeroProgress progress) {
        return progress.missions().contains(id()) || kind == Kind.ABILITIES && progress(player, progress) >= count();
    }

    /** What it is saved by. */
    public String id() {
        return kind.name().toLowerCase(java.util.Locale.ROOT) + "/" + target;
    }

    /** "Collect 50 × Cobweb", "Defeat Thanos". */
    public Component title() {
        return switch (kind) {
            case GET, HAVE -> count == 1 ? Component.translatable("upgrade.enhanced.mission.get_one", targetName())
                    : Component.translatable("upgrade.enhanced.mission.get", count, targetName());
            case BREW -> Component.translatable("upgrade.enhanced.mission.brew", targetName());
            case DEFEAT -> count == 1 ? Component.translatable("upgrade.enhanced.mission.boss", targetName())
                    : Component.translatable("upgrade.enhanced.mission.defeat", count, targetName());
            case BOSS -> Component.translatable("upgrade.enhanced.mission.boss", targetName());
            case ABILITIES -> Component.translatable("upgrade.enhanced.mission.abilities");
        };
    }

    private Component targetName() {
        return switch (kind) {
            case GET, HAVE -> new ItemStack(item(target)).getHoverName();
            case BREW -> iconStack().getHoverName();
            case BOSS -> Component.translatable("entity.enhanced." + target);
            case DEFEAT -> target.equals(ANY_MONSTER) ? Component.translatable("upgrade.enhanced.mission.monsters")
                    : Component.translatable("entity." + target.replace(':', '.'));
            case ABILITIES -> Component.empty();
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
            return count();
        }
        return Math.min(count(), switch (kind) {
            case GET, HAVE, BREW -> held(player);
            case DEFEAT, BOSS -> progress.kills().getOrDefault(id(), 0);
            case ABILITIES -> (int) others().filter(node -> progress.nodes().contains(node.id())).count();
        });
    }

    private int held(Player player) {
        Inventory inventory = player.getInventory();
        int found = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (wants(stack)) {
                found += stack.getCount();
            }
        }
        return found;
    }

    /** Takes what it asks for from the inventory (the player has it all). An Eye of Agamotto's Time Stone returns to its site. */
    void take(Player player) {
        Inventory inventory = player.getInventory();
        int left = count();
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (wants(stack)) {
                ItemStack taken = stack.split(left);
                left -= taken.getCount();
                StoneLedger.destroyed(taken);
            }
        }
        inventory.setChanged();
    }

    private boolean wants(ItemStack stack) {
        return kind == Kind.BREW ? isPotion(stack) : !stack.isEmpty() && stack.is(item(target));
    }

    private boolean isPotion(ItemStack stack) {
        PotionContents contents = stack.is(Items.POTION) ? stack.get(DataComponents.POTION_CONTENTS) : null;
        return contents != null && contents.potion().flatMap(potion -> potion.unwrapKey())
                .filter(key -> key.location().toString().replace(":strong_", ":").replace(":long_", ":").equals(target)).isPresent();
    }
}
