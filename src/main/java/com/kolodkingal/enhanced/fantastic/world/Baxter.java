package com.kolodkingal.enhanced.fantastic.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The Baxter Building of Earth-828 (3.26), in the city block at the origin: where it stands, its floors, where the
 * elevator stops, where the four wait and where the rocket stands. {@link FutureCityGenerator} builds it and every other
 * part of the Fantastic Four's world finds its places here.
 */
public final class Baxter {
    /** The ground's top block. */
    public static final int GROUND = 64;
    /** The tower: a rounded box round its centre (block-centre coordinates), its half sizes and its corners' radius. */
    public static final double CX = 37.5;
    public static final double CZ = 43.5;
    public static final double HALF_X = 12.5;
    public static final double HALF_Z = 9.5;
    public static final double CORNER = 6.0;
    /** Its height above the ground (its roof), the lobby's height, the floors' spacing above the lobby. */
    public static final int HEIGHT = 150;
    public static final int LOBBY = 12;
    public static final int STOREY = 6;
    /** The front face (the plaza's side): its z, and the emblem of the 4 on it (centre height above the ground, radius). */
    public static final int FRONT_Z = 34;
    public static final int EMBLEM_Y = 132;
    public static final double EMBLEM_R = 6.0;

    /** The floors the elevator stops at, by height above the ground of their floor slab. */
    public static final int[] FLOORS = {0, 120, 132, HEIGHT};
    public static final String[] FLOOR_IDS = {"lobby", "home", "lab", "roof"};
    public static final int HOME = 1;
    public static final int LAB = 2;

    /** The elevator: where one stands in front of its doors (x, z), and the panel on the back wall. */
    public static final int ELEVATOR_X = 37;
    public static final int ELEVATOR_Z = 50;
    public static final int PANEL_X = 39;
    public static final int PANEL_Z = 51;

    /** The rocket's pad, west of the tower: its centre. */
    public static final int PAD_X = 16;
    public static final int PAD_Z = 44;
    public static final double PAD_R = 4.5;

    /** The plaza's fountain, and where a traveller arrives (on the plaza, facing the building). */
    public static final int FOUNTAIN_X = 37;
    public static final int FOUNTAIN_Z = 22;
    public static final BlockPos ARRIVAL = new BlockPos(37, GROUND + 1, 14);

    private Baxter() {
    }

    /** The y a player stands at on a floor of the elevator. */
    public static int standY(int floor) {
        return GROUND + FLOORS[floor] + 1;
    }

    /** Where one stands at the elevator of a floor. */
    public static Vec3 elevatorSpot(int floor) {
        return new Vec3(ELEVATOR_X + 0.5, standY(floor), ELEVATOR_Z + 0.5);
    }

    /** The elevator's panel on a floor. */
    public static BlockPos panel(int floor) {
        return new BlockPos(PANEL_X, standY(floor) + 1, PANEL_Z);
    }

    /** The floor a panel or a height belongs to, or -1. */
    public static int floorAt(int y) {
        for (int i = 0; i < FLOORS.length; i++) {
            int stand = standY(i);
            if (y >= stand && y <= stand + 3) {
                return i;
            }
        }
        return -1;
    }

    /** The rounded box's signed distance (negative inside) at a block's centre. */
    public static double tower(double x, double z) {
        return roundedBox(x - CX, z - CZ, HALF_X, HALF_Z, CORNER);
    }

    /** A rounded rectangle's signed distance: half sizes {@code hx}, {@code hz}, corner radius {@code r}. */
    public static double roundedBox(double px, double pz, double hx, double hz, double r) {
        double qx = Math.abs(px) - (hx - r);
        double qz = Math.abs(pz) - (hz - r);
        double ox = Math.max(qx, 0);
        double oz = Math.max(qz, 0);
        return Math.sqrt(ox * ox + oz * oz) + Math.min(Math.max(qx, qz), 0) - r;
    }

    /** Whether a block is in the Baxter Building's city block. */
    public static boolean inBlock(int x, int z) {
        return x >= 0 && z >= 0 && x < FutureCityGenerator.BLOCK && z < FutureCityGenerator.BLOCK;
    }

    /** The spots of the four (their feet). */
    public static Vec3 reedSpot() {
        return new Vec3(40.5, standY(LAB), 46.5);
    }

    public static Vec3 sueSpot() {
        return new Vec3(33.5, standY(HOME), 44.5);
    }

    public static Vec3 johnnySpot() {
        return new Vec3(42.5, standY(HOME), 43.5);
    }

    public static Vec3 benSpot() {
        return new Vec3(30.5, standY(HOME), 41.5);
    }

    /** (3.26.3) H.E.R.B.I.E., the family's robot, in their home. */
    public static Vec3 herbieSpot() {
        return new Vec3(37.5, standY(HOME), 47.5);
    }
}
