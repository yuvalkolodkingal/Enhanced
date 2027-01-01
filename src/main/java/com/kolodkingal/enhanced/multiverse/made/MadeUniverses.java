package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.network.MadeUniversesPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The universes Wanda and Billy made (3.38), saved with the Overworld. Each has a number of its own past every other
 * universe's ({@link #BASE} + its id) and a cell of {@link Multiverse#CELL} blocks, given out along a spiral, in one of
 * four dimensions, one for each style of land ({@link #KEYS}). The cell the spiral starts from is never given out.
 *
 * <p>The land's generator (on its worker threads) and the client's sky ask for a universe's rules at any moment, so they
 * are kept in two concurrent maps besides the saved data: the server's, and the client's copy of it, sent as a player joins
 * and as a universe is made. (Two, because a single player's client leaves while his server still saves its land.)
 */
public final class MadeUniverses extends SavedData {
    public static final String NAME = "enhanced_made_universes";
    /** The number of the first made universe is this plus one (no What If cell and no named universe is that far). */
    public static final int BASE = 9_000_000;
    /** The most universes made in one world: each needs a whole cell inside the world's border. */
    public static final int MAX_ID = 300_000;
    /** The most one player may make. */
    public static final int EACH = 50;
    /** How many are told to a client in one packet. */
    private static final int PART = 50;

    public static final ResourceKey<Level> NORMAL_KEY = key("made_normal");
    public static final ResourceKey<Level> NETHER_KEY = key("made_nether");
    public static final ResourceKey<Level> END_KEY = key("made_end");
    public static final ResourceKey<Level> ASGARD_KEY = key("made_asgard");
    /** The dimension of each style, in the order of {@link UniverseRules#style()}. */
    public static final List<ResourceKey<Level>> KEYS = List.of(NORMAL_KEY, NETHER_KEY, END_KEY, ASGARD_KEY);

    /** A universe someone made: its id, its maker and its rules. */
    public record Made(int id, UUID owner, String ownerName, UniverseRules rules) {
        public static final StreamCodec<ByteBuf, Made> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Made::id,
                UUIDUtil.STREAM_CODEC, Made::owner,
                ByteBufCodecs.stringUtf8(64), Made::ownerName,
                UniverseRules.STREAM_CODEC, Made::rules,
                Made::new);

        public int universe() {
            return BASE + id;
        }
    }

    private static final Map<Integer, Made> SERVER = new ConcurrentHashMap<>();
    private static final Map<Integer, Made> CLIENT = new ConcurrentHashMap<>();

    private final Map<Integer, Made> all = new ConcurrentHashMap<>();
    private int next = 1;

    private static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, Enhanced.id(path));
    }

    // ---- saved ----

    public static SavedData.Factory<MadeUniverses> factory() {
        return new SavedData.Factory<>(MadeUniverses::new, MadeUniverses::load, null);
    }

    public static MadeUniverses get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(factory(), NAME);
    }

    private static MadeUniverses load(CompoundTag tag, HolderLookup.Provider registries) {
        MadeUniverses data = new MadeUniverses();
        CompoundTag universes = tag.getCompound("universes");
        for (String line : universes.getAllKeys()) {
            CompoundTag saved = universes.getCompound(line);
            try {
                int id = Integer.parseInt(line);
                data.all.put(id, new Made(id, UUID.fromString(saved.getString("owner")), saved.getString("owner_name"),
                        UniverseRules.load(saved.getCompound("rules"))));
                data.next = Math.max(data.next, id + 1);
            } catch (IllegalArgumentException broken) {
                Enhanced.LOGGER.warn("A made universe could not be read: {}", line);
            }
        }
        data.next = Math.max(data.next, tag.getInt("next"));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag universes = new CompoundTag();
        all.forEach((id, made) -> {
            CompoundTag saved = new CompoundTag();
            saved.putString("owner", made.owner().toString());
            saved.putString("owner_name", made.ownerName());
            saved.put("rules", made.rules().save());
            universes.put(String.valueOf(id), saved);
        });
        tag.put("universes", universes);
        tag.putInt("next", next);
        return tag;
    }

    /**
     * A new universe of {@code owner} by these rules (already {@link UniverseRules#sane}), told to every client. Null if he
     * has made too many. One without a name gets a number for a name, and a name he already gave gets one after it.
     */
    @Nullable
    public static Made add(ServerPlayer owner, UniverseRules rules) {
        MadeUniverses data = get(owner.server);
        List<Made> his = of(owner.getUUID(), false);
        if (his.size() >= EACH || data.next > MAX_ID) {
            return null;
        }
        while (noIslands(BASE + data.next)) {
            data.next++;
        }
        Made made = new Made(data.next++, owner.getUUID(), owner.getGameProfile().getName(),
                rules.withName(free(his, rules.name(), owner.getGameProfile().getName())));
        data.put(owner.server, made);
        return made;
    }

    /**
     * (3.47) A player's own universe by other rules (already {@link UniverseRules#sane}), told to every client: the same
     * number, cell and maker. Another style is land in another dimension: what was built in the old one stays there, and is
     * there again when that style is chosen again. Null if the universe is not his. An empty name leaves the one it had.
     */
    @Nullable
    public static Made edit(ServerPlayer owner, int universe, UniverseRules rules) {
        Made old = of(universe, false);
        if (old == null || !old.owner().equals(owner.getUUID())) {
            return null;
        }
        List<Made> others = of(owner.getUUID(), false);
        others.remove(old);
        String name = rules.name().isEmpty() ? old.rules().name() : free(others, rules.name(), "");
        Made made = new Made(old.id(), old.owner(), owner.getGameProfile().getName(), rules.withName(name));
        get(owner.server).put(owner.server, made);
        return made;
    }

    /** Saved, live, and told to every client. */
    private void put(MinecraftServer server, Made made) {
        all.put(made.id(), made);
        setDirty();
        SERVER.put(made.universe(), made);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Net.sendToPlayer(player, new MadeUniversesPayload(false, List.of(made)));
        }
    }

    /** The name, with a number after it if one of these universes has it already; without a name the maker's and a number. */
    private static String free(List<Made> others, String name, String maker) {
        String wanted = name.isEmpty() ? maker : name;
        String free = wanted;
        for (int n = name.isEmpty() ? 1 : 2; name.isEmpty() && n == 1 || taken(others, free); n++) {
            String end = " " + n;
            free = wanted.substring(0, Math.min(wanted.length(), UniverseRules.MAX_NAME - end.length())) + end;
        }
        return free;
    }

    private static boolean taken(List<Made> his, String name) {
        return his.stream().anyMatch(made -> made.rules().name().equalsIgnoreCase(name));
    }

    // ---- live ----

    /** The world's made universes are read as its server starts. */
    static void open(MinecraftServer server) {
        SERVER.clear();
        get(server).all.values().forEach(made -> SERVER.put(made.universe(), made));
    }

    static void close() {
        SERVER.clear();
    }

    /** The client is told of universes: all there are ({@code everything}), or a new one. */
    public static void told(boolean everything, List<Made> universes) {
        if (everything) {
            CLIENT.clear();
        }
        universes.forEach(made -> CLIENT.put(made.universe(), made));
    }

    /** Everything, for a player who joins: a few at a time, for a packet has its limit and a universe may keep out many kinds. */
    public static List<MadeUniversesPayload> everything() {
        List<Made> universes = List.copyOf(SERVER.values());
        List<MadeUniversesPayload> parts = new ArrayList<>();
        for (int from = 0; from == 0 || from < universes.size(); from += PART) {
            parts.add(new MadeUniversesPayload(from == 0, universes.subList(from, Math.min(universes.size(), from + PART))));
        }
        return parts;
    }

    /** The universe of that number, or null if nobody made it. */
    @Nullable
    public static Made of(int universe, boolean client) {
        return (client ? CLIENT : SERVER).get(universe);
    }

    /** The rules of that number's universe ({@link UniverseRules#DEFAULT} if nobody made it). */
    public static UniverseRules rules(int universe, boolean client) {
        Made made = of(universe, client);
        return made == null ? UniverseRules.DEFAULT : made.rules();
    }

    /** The rules of the made universe the entity is in, or null outside the made universes. */
    @Nullable
    public static UniverseRules rulesAt(Entity entity) {
        return isDimension(entity.level().dimension())
                ? rules(Multiverse.universeAt(entity.level(), entity.blockPosition()), entity.level().isClientSide()) : null;
    }

    /** Its name, for players: the one its maker gave it. */
    public static Component name(int universe) {
        Made made = SERVER.getOrDefault(universe, CLIENT.get(universe));
        return made == null ? Component.translatable("universe.enhanced.unmade") : Component.literal(made.rules().name());
    }

    /** The universes a player made, the newest first. */
    public static List<Made> of(UUID owner, boolean client) {
        List<Made> his = new ArrayList<>();
        for (Made made : (client ? CLIENT : SERVER).values()) {
            if (made.owner().equals(owner)) {
                his.add(made);
            }
        }
        his.sort(Comparator.comparingInt(Made::id).reversed());
        return his;
    }

    /** The made universe someone typed the name of: his own first, then anyone's; null if there is none. */
    @Nullable
    public static Made named(String words, UUID player) {
        String name = words.strip().toLowerCase(Locale.ROOT);
        Made found = null;
        for (Made made : SERVER.values()) {
            if (made.rules().name().toLowerCase(Locale.ROOT).equals(name)) {
                boolean mine = made.owner().equals(player);
                boolean better = found == null || mine && !found.owner().equals(player)
                        || mine == found.owner().equals(player) && made.id() < found.id();
                found = better ? made : found;
            }
        }
        return found;
    }

    /** Whether the player stands in a universe he made himself (on both sides): there his powers have no limit. */
    public static boolean inOwn(Player player) {
        if (!isDimension(player.level().dimension())) {
            return false;
        }
        Made made = of(Multiverse.universeAt(player.level(), player.blockPosition()), player.level().isClientSide());
        return made != null && made.owner().equals(player.getUUID());
    }

    // ---- numbers and cells ----

    public static boolean isDimension(ResourceKey<Level> dimension) {
        return KEYS.contains(dimension);
    }

    /** Whether the number is of a made universe (or of a cell for one). */
    public static boolean isNumber(int universe) {
        return universe >= BASE;
    }

    /** The cell {x, z} of a made universe: the spiral's {@code id}th, ring after ring round (0, 0). */
    public static int[] cell(int universe) {
        int id = universe - BASE;
        if (id <= 0) {
            return new int[]{0, 0};
        }
        int ring = (int) Math.ceil((Math.sqrt(id + 1.0) - 1.0) / 2.0);
        int along = id - (2 * ring - 1) * (2 * ring - 1);
        int step = along % (2 * ring);
        return switch (along / (2 * ring)) {
            case 0 -> new int[]{ring, step - ring};
            case 1 -> new int[]{ring - step, ring};
            case 2 -> new int[]{-ring, ring - step};
            default -> new int[]{step - ring, -ring};
        };
    }

    /**
     * (3.47) Whether the End has no islands round the middle of that universe's cell. The game squares distances in whole
     * numbers there (of 8 blocks each, {@code DensityFunctions.EndIslandDensityFunction}): from 370,728 blocks out
     * they overflow, and in every other ring nothing but void is made. Such cells are not given out.
     */
    public static boolean noIslands(int universe) {
        BlockPos centre = centre(universe);
        int x = centre.getX() / 8;
        int z = centre.getZ() / 8;
        for (int dx = -64; dx <= 64; dx += 64) {
            for (int dz = -64; dz <= 64; dz += 64) {
                if ((x + dx) * (x + dx) + (z + dz) * (z + dz) < 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The number of the universe whose cell it is. */
    public static int numberOfCell(int x, int z) {
        int ring = Math.max(Math.abs(x), Math.abs(z));
        if (ring == 0) {
            return BASE;
        }
        int along = x == ring && z < ring ? z + ring
                : z == ring && x > -ring ? 2 * ring + ring - x
                : x == -ring && z > -ring ? 4 * ring + ring - z
                : 6 * ring + x + ring;
        return BASE + (2 * ring - 1) * (2 * ring - 1) + along;
    }

    /** Where one arrives in a made universe of Asgard's style: before the city. */
    public static net.minecraft.world.phys.Vec3 city(int universe) {
        return MadeAsgardGenerator.arrival(universe);
    }

    /** The middle of a made universe (a multiple of 16 each way, so a chunk's corner). */
    public static BlockPos centre(int universe) {
        int[] cell = cell(universe);
        return new BlockPos(cell[0] * Multiverse.CELL, 64, cell[1] * Multiverse.CELL);
    }
}
