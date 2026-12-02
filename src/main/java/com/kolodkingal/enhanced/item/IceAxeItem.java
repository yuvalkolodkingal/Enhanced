package com.kolodkingal.enhanced.item;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Iceman's ice axe (3.21.1): a netherite axe made of his ice, and an axe in everything: it hits for a netherite axe's 10 at
 * an axe's speed, chops wood as fast, strips logs and knocks a shield down. A blow with it chills, like his other ice
 * weapons ({@link IceWeaponItem}).
 */
public class IceAxeItem extends AxeItem {
    public IceAxeItem(Properties properties) {
        super(Tiers.NETHERITE, properties);
    }

    /** A netherite axe's 10, as slow. */
    public static ItemAttributeModifiers createAttributes() {
        return AxeItem.createAttributes(Tiers.NETHERITE, 5.0F, -3.0F);
    }
}
