package com.kolodkingal.enhanced.latveria;

import com.kolodkingal.enhanced.Enhanced;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Latveria (3.29): Doctor Doom's kingdom, a world of its own reached through the multiverse. Its snowy Balkan-gothic town
 * round Castle Doom (the black tower with the green window, four statues of Doom round it), and the throne room inside.
 *
 * <p>SKELETON constants shared by the lanes: the world lane builds what is here; the court lane seats the Doom boss and
 * his three witches at the throne.
 */
public final class Latveria {
    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Enhanced.id("latveria"));
    /** The centre of the castle's tower, on the ground of the town square (its hall's floor is three steps up). */
    public static final BlockPos CASTLE = new BlockPos(0, 80, 0);
    /**
     * The block the boss sits on: the seat of the giant throne (a solid block on top of the hall's dais; the sitter is
     * on top of it, the throne's back behind him and the great green window behind that).
     */
    public static final BlockPos THRONE_SEAT = new BlockPos(0, 87, 8);
    /** The way the throne faces (towards the hall's doors). */
    public static final Direction THRONE_FACING = Direction.NORTH;
    /**
     * Where the three witches stand before the throne (left, middle, right as Doom sees them): their feet, on the
     * hall's floor before the dais (the floor is the block below; the hall is clear round them).
     */
    public static final BlockPos[] WITCH_SPOTS = {new BlockPos(-5, 84, 1), new BlockPos(0, 84, -1), new BlockPos(5, 84, 1)};

    private Latveria() {
    }
}
