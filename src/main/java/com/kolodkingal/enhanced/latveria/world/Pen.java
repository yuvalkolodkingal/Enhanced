package com.kolodkingal.enhanced.latveria.world;

import com.kolodkingal.enhanced.asgard.build.CityCanvas;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * What Latveria's builders draw with (3.29): one chunk, never outside it (so every chunk is built alone and a house
 * that lies over four chunks is drawn in each, cut to it). Boxes are cut to the chunk before they are walked, so a
 * great box costs only its part here.
 */
final class Pen {
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    final CityCanvas canvas;
    final int minX;
    final int minZ;
    final int maxX;
    final int maxZ;
    /** (3.29.3) How far south of its own plan Latveria lies in the world it is drawn into (0: its plan's own place). */
    final int dz;

    Pen(ChunkAccess chunk) {
        this(chunk, 0);
    }

    /** A pen drawing Latveria's plan {@code dz} blocks south of its own coordinates (the plan's z is the world's z - dz). */
    Pen(ChunkAccess chunk, int dz) {
        this.canvas = new CityCanvas(chunk);
        this.dz = dz;
        this.minX = canvas.minX();
        this.minZ = canvas.minZ() - dz;
        this.maxX = minX + 15;
        this.maxZ = minZ + 15;
    }

    /** Whether a rectangle of the ground touches this chunk. */
    boolean touches(int x0, int z0, int x1, int z1) {
        return Math.max(x0, x1) >= minX && Math.min(x0, x1) <= maxX && Math.max(z0, z1) >= minZ && Math.min(z0, z1) <= maxZ;
    }

    boolean has(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    void set(int x, int y, int z, BlockState state) {
        if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) {
            canvas.set(x, y, z + dz, state);
        }
    }

    BlockState get(int x, int y, int z) {
        return canvas.get(x, y, z + dz);
    }

    /** A full box of one block (corners in any order). */
    void box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        int ax = Math.max(Math.min(x0, x1), minX);
        int bx = Math.min(Math.max(x0, x1), maxX);
        int az = Math.max(Math.min(z0, z1), minZ);
        int bz = Math.min(Math.max(z0, z1), maxZ);
        int ay = Math.min(y0, y1);
        int by = Math.max(y0, y1);
        for (int x = ax; x <= bx; x++) {
            for (int z = az; z <= bz; z++) {
                for (int y = ay; y <= by; y++) {
                    canvas.set(x, y, z + dz, state);
                }
            }
        }
    }

    /**
     * A frame of local axes for a building: u runs along its front, v from its front to its back. Buildings are drawn
     * once in (u, v) and stand any way round.
     */
    record Frame(int ox, int oz, Direction right, Direction back) {
        int x(int u, int v) {
            return ox + u * right.getStepX() + v * back.getStepX();
        }

        int z(int u, int v) {
            return oz + u * right.getStepZ() + v * back.getStepZ();
        }

        Direction front() {
            return back.getOpposite();
        }

        Direction left() {
            return right.getOpposite();
        }

        /** The same ground with u and v exchanged (for a roof whose ridge runs the other way). */
        Frame swapped() {
            return new Frame(ox, oz, back, right);
        }
    }

    void set(Frame f, int u, int y, int v, BlockState state) {
        set(f.x(u, v), y, f.z(u, v), state);
    }

    void box(Frame f, int u0, int y0, int v0, int u1, int y1, int v1, BlockState state) {
        box(f.x(u0, v0), y0, f.z(u0, v0), f.x(u1, v1), y1, f.z(u1, v1), state);
    }

    /** Whether a frame's rectangle touches this chunk. */
    boolean touches(Frame f, int u0, int v0, int u1, int v1) {
        return touches(f.x(u0, v0), f.z(u0, v0), f.x(u1, v1), f.z(u1, v1));
    }
}
