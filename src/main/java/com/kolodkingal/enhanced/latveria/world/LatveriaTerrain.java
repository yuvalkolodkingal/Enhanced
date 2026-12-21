package com.kolodkingal.enhanced.latveria.world;

import net.minecraft.util.Mth;

/**
 * The land of Latveria (3.29): a flat valley under the walled town, a road out of its gate, and round them snowy
 * mountains with pine forest on their lower slopes. Every height is a function of its place (a few octaves of value
 * noise from a hash), so any chunk is made alone and the heights are known without making one.
 */
public final class LatveriaTerrain {
    /** Above this rise over the valley there is only snow and rock (no grass, no trees). */
    public static final int TREE_LINE = 58;

    private LatveriaTerrain() {
    }

    static long hash(long a, long b, long c) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    /** A number of 0 to range-1 from a seed's bits. */
    static int bits(long seed, int shift, int range) {
        return (int) Math.floorMod(seed >>> shift, (long) range);
    }

    /** 0-1 from a lattice point. */
    private static double lattice(int x, int z, int salt) {
        return (hash(x, z, salt) >>> 11) * 0x1.0p-53;
    }

    /** Smooth value noise, 0-1, of a wavelength. */
    static double noise(double x, double z, double wavelength, int salt) {
        double fx = x / wavelength;
        double fz = z / wavelength;
        int ix = Mth.floor(fx);
        int iz = Mth.floor(fz);
        double tx = fx - ix;
        double tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = lattice(ix, iz, salt);
        double b = lattice(ix + 1, iz, salt);
        double c = lattice(ix, iz + 1, salt);
        double d = lattice(ix + 1, iz + 1, salt);
        return Mth.lerp(tz, Mth.lerp(tx, a, b), Mth.lerp(tx, c, d));
    }

    /** How far a place is outside the valley's floor (the town with a margin, and the road north of the gate); 0 on it. */
    public static int beyond(int x, int z) {
        int town = LatveriaPlan.outside(x, z) - 5;
        if (town <= 0) {
            return 0;
        }
        if (z < 0 && Math.abs(x) < 64) {
            // the road from the gate, some two hundred blocks north through the forest
            int road = Math.max(Math.abs(x) - 5, -z - 330);
            return Math.max(0, Math.min(town, road));
        }
        return town;
    }

    /**
     * (3.29.3) Where, in the plan's z, Earth-828's city ends (Latveria lies in Earth-828 now): north of it there is no
     * Latveria, and from it the land climbs from the city's ground to the valley's in {@link #LIFT} blocks while the
     * mountains grow out of a snowy plain.
     */
    public static final int EDGE = com.kolodkingal.enhanced.latveria.Latveria.EDGE - com.kolodkingal.enhanced.latveria.Latveria.DZ;
    static final int LIFT = 48;
    /** The city's ground in Earth-828 (where the snow begins). */
    static final int CITY_GROUND = 64;

    /** The ground of the valley at a plan's z: the valley's own, or lower near the city's end (rising to it). */
    public static int base(int z) {
        if (z >= EDGE + LIFT) {
            return LatveriaPlan.GROUND;
        }
        double t = Mth.clamp((z - EDGE) / (double) LIFT, 0.0, 1.0);
        return CITY_GROUND + (int) Math.round((LatveriaPlan.GROUND - CITY_GROUND) * t);
    }

    /** How much of the mountains' height stands at a plan's z (none at the city's end, all two hundred blocks on). */
    static double fade(int z) {
        double t = Mth.clamp((z - EDGE - 16) / 200.0, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** How high the land rises over the valley's floor at a place (0 in the town and on the road). */
    public static int rise(int x, int z) {
        double fade = fade(z);
        if (fade <= 0.0) {
            return 0;
        }
        int e = beyond(x, z);
        if (e <= 0) {
            return 0;
        }
        double t = Mth.clamp(e / 230.0, 0.0, 1.0);
        t = t * t * (3 - 2 * t);
        double ridge = 1.0 - Math.abs(2.0 * noise(x, z, 150.0, 11) - 1.0);
        double peaks = 0.4 + 0.6 * ridge * ridge + 0.25 * noise(x, z, 56.0, 12);
        double hills = (noise(x, z, 22.0, 13) - 0.5) * 9.0 * Math.min(1.0, e / 20.0);
        double bank = Math.min(1.0, e / 6.0) * 2.0;
        return Math.max(0, (int) Math.round((t * 112.0 * peaks + hills + bank) * fade));
    }

    /** The top block of the land at a place. */
    public static int top(int x, int z) {
        return base(z) + rise(x, z);
    }

    /**
     * The pine that grows in the forest's cell of a place, or null: its trunk's (x, z), its height and whether it is a
     * wide one. The forest is a grid of six-block cells, each with a tree or none.
     */
    static int[] pine(int cellX, int cellZ) {
        long seed = hash(cellX, cellZ, 290);
        if (bits(seed, 3, 100) >= 62) {
            return null;
        }
        int x = cellX * 6 + bits(seed, 12, 5);
        int z = cellZ * 6 + bits(seed, 18, 5);
        int e = beyond(x, z);
        int rise = rise(x, z);
        if (e < 5 || rise > TREE_LINE || rise > TREE_LINE - 18 && bits(seed, 40, 3) != 0) {
            return null;
        }
        return new int[]{x, z, 7 + bits(seed, 24, 7), bits(seed, 32, 3) == 0 ? 1 : 0};
    }
}
