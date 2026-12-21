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
    /** (3.29.0) Latveria's own world. Since 3.29.3 nobody is sent there: Latveria lies in Earth-828 ({@link #HOME}). */
    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Enhanced.id("latveria"));
    /**
     * (3.29.3, Yuval) Latveria is in the Fantastic Four's world, Earth-828: go south from the city some 3,000 blocks and the
     * city ends in snow ({@link #EDGE}), and a hundred blocks on, past the road through the forest, is Latveria's gate.
     * There is only one.
     */
    public static final ResourceKey<Level> HOME = com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY;
    /** How far south of its plan's own coordinates Latveria lies in Earth-828 (a whole number of chunks). */
    public static final int DZ = 3184;
    /** Where Earth-828's city ends and the snow of Latveria's lands begins (world z; south of it is all Latveria's land). */
    public static final int EDGE = 2944;

    /** The plan's own coordinates (as {@link com.kolodkingal.enhanced.latveria.world.LatveriaPlan} has them): the throne's seat. */
    public static final BlockPos PLAN_THRONE_SEAT = new BlockPos(0, 87, 8);

    /** The centre of the castle's tower, on the ground of the town square (its hall's floor is three steps up). */
    public static final BlockPos CASTLE = world(new BlockPos(0, 80, 0));
    /**
     * The block the boss sits on: the seat of the giant throne (a solid block on top of the hall's dais; the sitter is
     * on top of it, the throne's back behind him and the great green window behind that). In Earth-828.
     */
    public static final BlockPos THRONE_SEAT = world(PLAN_THRONE_SEAT);
    /** The way the throne faces (towards the hall's doors). */
    public static final Direction THRONE_FACING = Direction.NORTH;
    /** Where the three witches stand before the throne (left, middle, right as Doom sees them), in Earth-828. */
    public static final BlockPos[] WITCH_SPOTS = {world(new BlockPos(-5, 84, 1)), world(new BlockPos(0, 84, -1)), world(new BlockPos(5, 84, 1))};

    /** A place of the plan, where it is in Earth-828. */
    public static BlockPos world(BlockPos plan) {
        return plan.offset(0, 0, DZ);
    }

    /** A point of the plan, where it is in Earth-828. */
    public static net.minecraft.world.phys.Vec3 world(net.minecraft.world.phys.Vec3 plan) {
        return plan.add(0, 0, DZ);
    }

    /** A world z of Earth-828 in the plan's coordinates. */
    public static int planZ(int worldZ) {
        return worldZ - DZ;
    }

    /** Whether a level is the one Latveria lies in. */
    public static boolean isHome(Level level) {
        return level.dimension() == HOME;
    }

    /** Whether a place of Earth-828 is in Latveria's lands (south of the city's end). */
    public static boolean inLands(Level level, BlockPos pos) {
        return isHome(level) && pos.getZ() >= EDGE;
    }

    private Latveria() {
    }
}
