package com.kolodkingal.enhanced.build;

import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/**
 * (3.38.3) The things of which Build Magic never makes a second one ({@code enhanced:build_never_copied}: the Phoenix Ember,
 * The One Above All, Gungnir, the Book of the Vishanti and the Darkhold). A copy of a chest that holds one comes out without
 * it, however deep it lies (in a shulker box, in a bundle); the rest of the chest is copied as ever. A Move makes nothing
 * twice, so it carries them.
 */
public final class OneOfAKind {
    /** Takes them out of a block entity's saved data, in place, and returns it. */
    public static CompoundTag strip(CompoundTag data) {
        for (String key : new ArrayList<>(data.getAllKeys())) {
            Tag child = data.get(key);
            if (isOne(child)) {
                data.remove(key);
            } else {
                descend(child);
            }
        }
        return data;
    }

    private static void descend(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            strip(compound);
        } else if (tag instanceof ListTag list) {
            for (int i = list.size() - 1; i >= 0; i--) {
                Tag child = list.get(i);
                // (a shulker box's items are {slot, item}: the slot goes with its item, or the whole box would not load)
                if (isOne(child) || child instanceof CompoundTag slot && isOne(slot.get("item"))) {
                    list.remove(i);
                } else {
                    descend(child);
                }
            }
        }
    }

    /** Whether the tag is a saved item stack of one of them. */
    private static boolean isOne(Tag tag) {
        if (!(tag instanceof CompoundTag stack) || !(stack.get("id") instanceof net.minecraft.nbt.StringTag)) {
            return false;
        }
        String name = stack.getString("id");
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id != null && BuiltInRegistries.ITEM.containsKey(id)
                && new ItemStack(BuiltInRegistries.ITEM.get(id)).is(ModTags.BUILD_NEVER_COPIED);
    }

    private OneOfAKind() {
    }
}
