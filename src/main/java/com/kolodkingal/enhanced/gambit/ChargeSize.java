package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;

/**
 * How big a thing Gambit charges (3.31, Eilon: "the bigger the object, the bigger the throw and the explosion, but the
 * longer the charge; a block two seconds, a sword or an axe about one"; a playing card under half a second).
 */
public enum ChargeSize {
    /** A playing card: his best, thrown in under half a second. */
    CARD(8, 1.6, 7.0F, 0.0, 2.6, 0.45F),
    /** Anything small that stacks (food, ingots, torches). */
    SMALL(14, 2.0, 8.0F, 0.0, 2.0, 0.5F),
    /** A tool, a weapon, a piece of armour: whatever does not stack. */
    TOOL(20, 2.7, 12.0F, 0.0, 1.8, 0.85F),
    /** A block: it takes the ground with it. */
    BLOCK(40, 3.8, 18.0F, 1.8, 1.5, 0.7F);

    /** How long the charge takes. */
    public final int ticks;
    /** How far the blast hurts, its damage at the heart, and how far it breaks blocks (0: none). */
    public final double radius;
    public final float damage;
    public final double breaks;
    /** Blocks a tick. */
    public final double speed;
    /** How big it is drawn in flight. */
    public final float scale;

    ChargeSize(int ticks, double radius, float damage, double breaks, double speed, float scale) {
        this.ticks = ticks;
        this.radius = radius;
        this.damage = damage;
        this.breaks = breaks;
        this.speed = speed;
        this.scale = scale;
    }

    public static ChargeSize of(ItemStack stack) {
        if (stack.is(ModItems.PLAYING_CARD.get())) {
            return CARD;
        }
        if (stack.getItem() instanceof BlockItem block && !block.getBlock().defaultBlockState()
                .getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
            return BLOCK;
        }
        return stack.getMaxStackSize() == 1 ? TOOL : SMALL;
    }
}
