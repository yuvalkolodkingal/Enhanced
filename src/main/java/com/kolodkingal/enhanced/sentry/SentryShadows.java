package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The world the Void walks through (3.40): every block round it turns to shadow, and stays so until the Sentry is himself again.
 *
 * <p>Nothing in the world is changed. The players are only <i>told</i> that the blocks are shadows (block updates of the
 * game's own kind, a few hundred a tick, the nearest first), and told the truth again when the Void goes. So whatever happens
 * to the server in between, no block of anybody's is lost: it was never touched. The shapes stay the same (stairs are stairs of
 * shadow), so that everybody walks on what the server says is there; what holds something (chests), water and lava, and what is
 * climbed are left as they are.
 */
public final class SentryShadows {
    /** How far round him it reaches. */
    public static final int RADIUS = 13;
    /** How many blocks are looked at in a tick, and how many turned (and turned back). */
    private static final int LOOKED = 1600;
    private static final int TURNED = 260;
    private static final int RESTORED = 2500;
    /** The most blocks one Void keeps in shadow: the first of them come back to themselves when there are more. */
    private static final int MOST = 90000;
    /** How often it is looked for players who have come near a place in shadow (ticks). */
    private static final int NEWCOMERS = 10;
    /** Once in so many rounds, what is in shadow already is told again (a click on a block shows its true face). */
    private static final int AGAIN = 6;

    /** The places round him, the nearest first. */
    private static final List<BlockPos> BALL = ball();

    /** The shadow of one Void in one world: for each chunk, the places and the true block that was there. */
    private static final class Shade {
        final UUID owner;
        final ServerLevel level;
        final Long2ObjectLinkedOpenHashMap<Long2IntOpenHashMap> chunks = new Long2ObjectLinkedOpenHashMap<>();
        /** Which chunks of these each player has been told of. */
        final Map<UUID, LongSet> told = new HashMap<>();
        int count;
        BlockPos center = BlockPos.ZERO;
        int next;
        int round;

        Shade(UUID owner, ServerLevel level) {
            this.owner = owner;
            this.level = level;
        }
    }

    private static final List<Shade> SHADES = new ArrayList<>();
    /** Those whose Void is gone: they are lifting. */
    private static final List<Shade> LIFTING = new ArrayList<>();

    private static List<BlockPos> ball() {
        List<BlockPos> ball = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-RADIUS, -RADIUS, -RADIUS, RADIUS, RADIUS, RADIUS)) {
            if (p.distSqr(BlockPos.ZERO) <= RADIUS * RADIUS) {
                ball.add(p.immutable());
            }
        }
        ball.sort(Comparator.comparingDouble(p -> p.distSqr(BlockPos.ZERO)));
        return List.copyOf(ball);
    }

    // ---- every tick ----

    /** The Void is here: the shadow spreads round it. */
    static void spread(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (Shade shade : SHADES) {
            if (shade.owner.equals(player.getUUID()) && shade.level == level) {
                return;
            }
        }
        SHADES.add(new Shade(player.getUUID(), level));
    }

    static void tick(MinecraftServer server) {
        for (Iterator<Shade> it = SHADES.iterator(); it.hasNext(); ) {
            Shade shade = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(shade.owner);
            if (player == null || player.level() != shade.level || !Powers.get(player).isVoid()) {
                it.remove();
                LIFTING.add(shade);
                continue;
            }
            grow(shade, player);
            if (server.getTickCount() % NEWCOMERS == 0) {
                newcomers(shade);
            }
        }
        LIFTING.removeIf(SentryShadows::lift);
    }

    private static void grow(Shade shade, ServerPlayer player) {
        BlockPos here = player.blockPosition();
        if (here.distSqr(shade.center) > 9.0 || shade.next >= BALL.size()) {
            if (shade.next >= BALL.size()) {
                shade.round++;
            }
            shade.center = here;
            shade.next = 0;
        }
        int turned = 0;
        for (int i = 0; i < LOOKED && turned < TURNED && shade.next < BALL.size(); i++) {
            BlockPos pos = shade.center.offset(BALL.get(shade.next++));
            if (turn(shade, pos)) {
                turned++;
            }
        }
        while (shade.count > MOST && !shade.chunks.isEmpty()) {
            long first = shade.chunks.firstLongKey();
            Long2IntOpenHashMap old = shade.chunks.removeFirst();
            shade.count -= old.size();
            shade.told.values().forEach(t -> t.remove(first));
            restore(shade, first, old);
        }
    }

    /** Turns one place to shadow. @return whether the players had to be told */
    private static boolean turn(Shade shade, BlockPos pos) {
        ServerLevel level = shade.level;
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState real = level.getBlockState(pos);
        long chunk = ChunkPos.asLong(pos);
        Long2IntOpenHashMap places = shade.chunks.get(chunk);
        BlockState dark = shadow(level, pos, real);
        if (dark == null || !seen(level, pos)) {
            if (places != null && dark == null && places.containsKey(pos.asLong())) {
                places.remove(pos.asLong()); // (it is gone: the game itself has said so)
                shade.count--;
            }
            return false;
        }
        int id = Block.getId(real);
        if (places == null) {
            places = new Long2IntOpenHashMap();
            places.defaultReturnValue(-1);
            shade.chunks.put(chunk, places);
        }
        int before = places.put(pos.asLong(), id);
        if (before == -1) {
            shade.count++;
        } else if (before == id && shade.round % AGAIN != AGAIN - 1) {
            return false;
        }
        tell(level, chunk, new ClientboundBlockUpdatePacket(pos, dark));
        return true;
    }

    /** Whether anything of the block there can be seen: some side of it is not covered by a full block. */
    private static boolean seen(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next) || !level.getBlockState(next).isSolidRender(level, next)) {
                return true;
            }
        }
        return false;
    }

    /** Who has come near since is told of the shadow that is there already. */
    private static void newcomers(Shade shade) {
        for (Long2ObjectMap.Entry<Long2IntOpenHashMap> entry : shade.chunks.long2ObjectEntrySet()) {
            long chunk = entry.getLongKey();
            List<ServerPlayer> near = watchers(shade.level, chunk);
            for (Map.Entry<UUID, LongSet> told : shade.told.entrySet()) {
                if (told.getValue().contains(chunk) && near.stream().noneMatch(p -> p.getUUID().equals(told.getKey()))) {
                    told.getValue().remove(chunk); // (when they come back they have the true blocks again)
                }
            }
            for (ServerPlayer player : near) {
                if (shade.told.computeIfAbsent(player.getUUID(), id -> new LongOpenHashSet()).add(chunk)) {
                    for (Long2IntMap.Entry place : entry.getValue().long2IntEntrySet()) {
                        BlockPos pos = BlockPos.of(place.getLongKey());
                        BlockState dark = shadow(shade.level, pos, shade.level.getBlockState(pos));
                        if (dark != null) {
                            player.connection.send(new ClientboundBlockUpdatePacket(pos, dark));
                        }
                    }
                }
            }
        }
    }

    // ---- and away ----

    /** One tick of its lifting. @return whether it is all gone */
    private static boolean lift(Shade shade) {
        int left = RESTORED;
        while (left > 0 && !shade.chunks.isEmpty()) {
            long chunk = shade.chunks.lastLongKey(); // (where he is now first, back along his way)
            Long2IntOpenHashMap places = shade.chunks.removeLast();
            left -= places.size();
            restore(shade, chunk, places);
        }
        return shade.chunks.isEmpty();
    }

    /** Tells the truth about these places again, but for those another Void keeps dark. */
    private static void restore(Shade shade, long chunk, Long2IntOpenHashMap places) {
        List<ServerPlayer> near = watchers(shade.level, chunk);
        if (near.isEmpty()) {
            return; // (nobody has the chunk; who comes gets the true one)
        }
        for (long place : places.keySet()) {
            boolean dark = false;
            for (Shade other : SHADES) {
                Long2IntOpenHashMap its = other != shade && other.level == shade.level ? other.chunks.get(chunk) : null;
                dark |= its != null && its.containsKey(place);
            }
            BlockPos pos = BlockPos.of(place);
            if (!dark && shade.level.isLoaded(pos)) {
                ClientboundBlockUpdatePacket truth = new ClientboundBlockUpdatePacket(pos, shade.level.getBlockState(pos));
                near.forEach(p -> p.connection.send(truth));
            }
        }
    }

    private static List<ServerPlayer> watchers(ServerLevel level, long chunk) {
        return level.getChunkSource().chunkMap.getPlayers(new ChunkPos(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)), false);
    }

    private static void tell(ServerLevel level, long chunk, ClientboundBlockUpdatePacket packet) {
        watchers(level, chunk).forEach(p -> p.connection.send(packet));
    }

    /** Whether the players see a shadow there now. */
    public static boolean isDark(ServerLevel level, BlockPos pos) {
        for (List<Shade> some : List.of(SHADES, LIFTING)) {
            for (Shade shade : some) {
                Long2IntOpenHashMap places = shade.level == level ? shade.chunks.get(ChunkPos.asLong(pos)) : null;
                if (places != null && places.containsKey(pos.asLong())) {
                    return true;
                }
            }
        }
        return false;
    }

    static void clear() {
        SHADES.clear();
        LIFTING.clear();
    }

    // ---- what the shadow of a block is ----

    /** The shadow of this block, of the same shape; null: it stays as it is. */
    @Nullable
    public static BlockState shadow(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.hasBlockEntity()) {
            return null;
        }
        Block block = state.getBlock();
        if (block instanceof StairBlock) {
            return ModBlocks.SHADOW_STAIRS.get().withPropertiesOf(state);
        }
        if (block instanceof SlabBlock) {
            return ModBlocks.SHADOW_SLAB.get().withPropertiesOf(state);
        }
        if (block instanceof WallBlock) {
            return Blocks.BLACKSTONE_WALL.withPropertiesOf(state);
        }
        if (block instanceof FenceBlock) {
            return Blocks.NETHER_BRICK_FENCE.withPropertiesOf(state);
        }
        if (block instanceof FenceGateBlock) {
            return Blocks.DARK_OAK_FENCE_GATE.withPropertiesOf(state);
        }
        if (block instanceof DoorBlock) {
            return Blocks.DARK_OAK_DOOR.withPropertiesOf(state);
        }
        if (block instanceof TrapDoorBlock) {
            return Blocks.DARK_OAK_TRAPDOOR.withPropertiesOf(state);
        }
        if (block instanceof IronBarsBlock) {
            return Blocks.BLACK_STAINED_GLASS_PANE.withPropertiesOf(state);
        }
        if (!state.getFluidState().isEmpty()) {
            return null;
        }
        if (block instanceof CarpetBlock) {
            return Blocks.BLACK_CARPET.defaultBlockState();
        }
        if (block instanceof SnowLayerBlock && state.getValue(SnowLayerBlock.LAYERS) == 1) {
            return Blocks.AIR.defaultBlockState(); // (the ground under it is dark)
        }
        if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND)) {
            return ModBlocks.SHADOW.get().defaultBlockState();
        }
        if (state.isCollisionShapeFullBlock(level, pos)) {
            return state.is(BlockTags.IMPERMEABLE) ? Blocks.BLACK_STAINED_GLASS.defaultBlockState() : ModBlocks.SHADOW.get().defaultBlockState();
        }
        boolean plant = state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
                || state.is(BlockTags.REPLACEABLE_BY_TREES) && !state.is(BlockTags.CLIMBABLE) && !state.is(Blocks.GLOW_LICHEN);
        return plant && state.getCollisionShape(level, pos).isEmpty() ? ModBlocks.SHADOW_PLANT.get().defaultBlockState() : null;
    }

    private SentryShadows() {
    }
}
