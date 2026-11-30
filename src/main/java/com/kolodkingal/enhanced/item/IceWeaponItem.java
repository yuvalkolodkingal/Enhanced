package com.kolodkingal.enhanced.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * One of Iceman's ice weapons (3.21): he makes them from his ice with N (the ice weapons screen), as many as he likes. Each
 * is about as strong as netherite (Eilon), and a blow with one chills: {@code IcemanEvents} slows what it hits. The ice bow
 * is a bow ({@code ModItems.ICE_BOW}); its arrows freeze what they hit.
 */
public class IceWeaponItem extends SwordItem {
    public IceWeaponItem(Properties properties) {
        super(Tiers.NETHERITE, properties);
    }

    /** The ice sword: a netherite sword's 8. */
    public static ItemAttributeModifiers sword() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.4F);
    }

    /** The ice spear: 9, a little slower. */
    public static ItemAttributeModifiers spear() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.7F);
    }

    /** The ice axe: a netherite axe's 10, as slow. */
    public static ItemAttributeModifiers axe() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 5, -3.0F);
    }

    /** The ice dagger: 6, quick. */
    public static ItemAttributeModifiers dagger() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 1, -1.6F);
    }

    /** The ice hammer: 12, heavy. */
    public static ItemAttributeModifiers hammer() {
        return SwordItem.createAttributes(Tiers.NETHERITE, 7, -3.3F);
    }
}
