package com.kolodkingal.enhanced.sentry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;

/**
 * How the Void finds its way (3.40): a search through the air, block by block, for a way round what stands between it and where
 * it wants to be. It is short on purpose (so many blocks looked at, no more): it is asked again every half second.
 */
final class VoidPath {
    /** The most cells one search opens. */
    private static final int MOST = 900;

    private record Cell(BlockPos pos, double cost) {
    }

    /** The way to within two blocks of {@code goal}, or as near to it as the search got; empty: there is none that helps. */
    static List<Vec3> to(ServerLevel level, BlockPos start, BlockPos goal) {
        Map<BlockPos, BlockPos> from = new HashMap<>();
        Map<BlockPos, Integer> steps = new HashMap<>();
        Set<BlockPos> done = new HashSet<>();
        PriorityQueue<Cell> open = new PriorityQueue<>((a, b) -> Double.compare(a.cost, b.cost));
        open.add(new Cell(start, distance(start, goal)));
        steps.put(start, 0);
        BlockPos best = start;
        double nearest = distance(start, goal);
        while (!open.isEmpty() && done.size() < MOST) {
            BlockPos at = open.poll().pos;
            if (!done.add(at)) {
                continue;
            }
            double left = distance(at, goal);
            if (left < nearest) {
                nearest = left;
                best = at;
                if (left <= 2.0) {
                    break;
                }
            }
            int step = steps.get(at) + 1;
            for (Direction way : Direction.values()) {
                BlockPos next = at.relative(way);
                if (done.contains(next) || steps.getOrDefault(next, Integer.MAX_VALUE) <= step || !free(level, next)) {
                    continue;
                }
                steps.put(next, step);
                from.put(next, at);
                open.add(new Cell(next, step + 1.2 * distance(next, goal)));
            }
        }
        return best == start ? List.of() : way(from, start, best);
    }

    /** The shortest way to a cell that {@code wanted} takes (a breath of air), or none. */
    static List<Vec3> toNearest(ServerLevel level, BlockPos start, Predicate<BlockPos> wanted) {
        Map<BlockPos, BlockPos> from = new HashMap<>();
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty() && seen.size() < MOST * 3) {
            BlockPos at = open.poll();
            if (at != start && wanted.test(at)) {
                return way(from, start, at);
            }
            for (Direction way : Direction.values()) {
                BlockPos next = at.relative(way);
                if (!seen.contains(next) && free(level, next)) {
                    seen.add(next);
                    from.put(next, at);
                    open.add(next);
                }
            }
        }
        return List.of();
    }

    /** Whether his body fits there, and does not burn. */
    static boolean free(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && empty(level, pos) && empty(level, pos.above());
    }

    private static boolean empty(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && !level.getFluidState(pos).is(FluidTags.LAVA);
    }

    /** Whether nothing stands in the way of his body from where it is to there (his feet). */
    static boolean clear(ServerPlayer player, Vec3 to) {
        Vec3 way = to.subtract(player.position());
        int steps = (int) Math.ceil(way.length() / 0.45);
        for (int i = 1; i <= steps; i++) {
            if (!player.level().noCollision(player, player.getBoundingBox().move(way.scale((double) i / steps)).deflate(0.02))) {
                return false;
            }
        }
        return true;
    }

    private static double distance(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b));
    }

    private static List<Vec3> way(Map<BlockPos, BlockPos> from, BlockPos start, BlockPos end) {
        List<Vec3> way = new LinkedList<>();
        for (BlockPos at = end; at != null && !at.equals(start); at = from.get(at)) {
            way.add(Vec3.atBottomCenterOf(at).add(0.0, 0.05, 0.0));
        }
        Collections.reverse(way);
        return way;
    }

    private VoidPath() {
    }
}
