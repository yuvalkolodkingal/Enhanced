package com.kolodkingal.enhanced.gametest;

import com.kolodkingal.enhanced.latveria.world.LatveriaPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Pictures of Latveria for its builders (3.29), drawn from the generated blocks by their map colours: the town from
 * above, the castle's face from the north, the throne hall cut down its middle and seen from above. Only when the
 * tests are asked (LATVERIA_PICTURES); written to the run folder.
 */
final class LatveriaPictures {
    private LatveriaPictures() {
    }

    static void draw(ServerLevel level) {
        try {
            int r = 150;
            for (int cx = -r >> 4; cx <= r >> 4; cx++) {
                for (int cz = -r >> 4; cz <= r >> 4; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            map(level, r);
            elevation(level, r, 1, "latveria_face.png", -LatveriaPlan.WALL + 2, 60);
            elevation(level, 40, 3, "latveria_castle.png", -60, 60);
            hall(level);
        } catch (Exception e) {
            com.kolodkingal.enhanced.Enhanced.LOGGER.warn("Latveria pictures", e);
        }
    }

    private static int colour(ServerLevel level, BlockPos pos, BlockState state) {
        MapColor c = state.getMapColor(level, pos);
        return c == MapColor.NONE ? 0x8A97A8 : c.col;
    }

    private static int shade(int rgb, double k) {
        int red = Math.min(255, (int) (((rgb >> 16) & 255) * k));
        int green = Math.min(255, (int) (((rgb >> 8) & 255) * k));
        int blue = Math.min(255, (int) ((rgb & 255) * k));
        return red << 16 | green << 8 | blue;
    }

    private static void map(ServerLevel level, int r) throws Exception {
        int s = 3;
        BufferedImage im = new BufferedImage((2 * r + 1) * s, (2 * r + 1) * s, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                at.set(x, y, z);
                BlockState state = level.getBlockState(at);
                int west = level.getHeight(Heightmap.Types.WORLD_SURFACE, x - 1, z - 1) - 1;
                double k = 0.85 + Math.max(-0.25, Math.min(0.25, (y - west) * 0.08));
                int c = shade(colour(level, at, state), k);
                for (int i = 0; i < s; i++) {
                    for (int j = 0; j < s; j++) {
                        im.setRGB((x + r) * s + i, (z + r) * s + j, c);
                    }
                }
            }
        }
        ImageIO.write(im, "png", new File("latveria_map.png"));
    }

    /** The view south from z0 (the first block met along each line), from x -r to r, heights 70 to 245. */
    private static void elevation(ServerLevel level, int r, int s, String name, int z0, int z1) throws Exception {
        int y0 = 70;
        int y1 = 245;
        BufferedImage im = new BufferedImage((2 * r + 1) * s, (y1 - y0 + 1) * s, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) {
            for (int y = y0; y <= y1; y++) {
                int c = 0xB4BEC8 - (y - y0) / 4 * 0x010101;
                for (int z = z0; z <= z1; z++) {
                    at.set(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir()) {
                        c = shade(colour(level, at, state), 1.0 - (z - z0) / (double) (z1 - z0 + 40));
                        break;
                    }
                }
                for (int i = 0; i < s; i++) {
                    for (int j = 0; j < s; j++) {
                        im.setRGB((x + r) * s + i, (y1 - y) * s + j, c);
                    }
                }
            }
        }
        ImageIO.write(im, "png", new File(name));
    }

    /** The hall: a cut down its middle seen from the west (x = 0 eastwards), and its floor from above. */
    private static void hall(ServerLevel level) throws Exception {
        int s = 6;
        int zr = 20;
        int ya = LatveriaPlan.HALL_FLOOR - 2;
        int yb = LatveriaPlan.HALL_CEILING + 2;
        BufferedImage cut = new BufferedImage((2 * zr + 1) * s, (yb - ya + 1) * s, BufferedImage.TYPE_INT_RGB);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int z = -zr; z <= zr; z++) {
            for (int y = ya; y <= yb; y++) {
                int c = 0x202020;
                for (int x = -1; x <= 16; x++) {
                    at.set(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir()) {
                        c = shade(colour(level, at, state), 1.0 - (x + 1) / 30.0);
                        break;
                    }
                }
                for (int i = 0; i < s; i++) {
                    for (int j = 0; j < s; j++) {
                        cut.setRGB((z + zr) * s + i, (yb - y) * s + j, c);
                    }
                }
            }
        }
        ImageIO.write(cut, "png", new File("latveria_hall_cut.png"));
        BufferedImage plan = new BufferedImage((2 * zr + 1) * s, (2 * zr + 1) * s, BufferedImage.TYPE_INT_RGB);
        for (int x = -zr; x <= zr; x++) {
            for (int z = -zr; z <= zr; z++) {
                int c = 0x202020;
                for (int y = LatveriaPlan.HALL_FLOOR + 12; y >= LatveriaPlan.HALL_FLOOR; y--) {
                    at.set(x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir()) {
                        c = shade(colour(level, at, state), 0.6 + (y - LatveriaPlan.HALL_FLOOR) * 0.05);
                        break;
                    }
                }
                for (int i = 0; i < s; i++) {
                    for (int j = 0; j < s; j++) {
                        plan.setRGB((x + zr) * s + i, (z + zr) * s + j, c);
                    }
                }
            }
        }
        ImageIO.write(plan, "png", new File("latveria_hall_plan.png"));
    }
}
