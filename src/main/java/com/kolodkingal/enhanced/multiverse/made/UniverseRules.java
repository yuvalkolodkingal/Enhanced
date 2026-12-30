package com.kolodkingal.enhanced.multiverse.made;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The rules of a universe Wanda or Billy makes (3.38), as chosen on the maker's screen. Immutable; {@link #sane} is what
 * the server keeps of rules a client sent.
 *
 * @param name      its name, as its maker typed it (may be empty until {@link MadeUniverses#add} names it)
 * @param style     how its land looks: {@link #NORMAL}, {@link #NETHER}, {@link #END} or {@link #ASGARD}
 * @param monsters  whether monsters live in it
 * @param gravity   whether things fall in it; without it what is thrown floats, a jump goes sky high and one sinks slowly
 * @param resources how rich it is, 1 to 10 ({@link #USUAL}: as the game's own world)
 * @param stones    whether its chests may hold its Infinity Stones
 * @param sky       the colour of its sky by day (RGB)
 * @param sun       the colour of its sun
 * @param moon      the colour of its moon
 * @param banned    the kinds of creatures (entity type ids) that are not in it
 */
public record UniverseRules(String name, int style, boolean monsters, boolean gravity, int resources, boolean stones,
                            int sky, int sun, int moon, Set<String> banned) {
    public static final int NORMAL = 0;
    public static final int NETHER = 1;
    public static final int END = 2;
    public static final int ASGARD = 3;
    public static final int STYLES = 4;

    public static final int POOREST = 1;
    public static final int USUAL = 5;
    public static final int RICHEST = 10;

    public static final int MAX_NAME = 32;
    /** The most kinds that can be kept out (a packet to the server must stay under 32 KB). */
    public static final int MAX_BANNED = 400;
    private static final int MAX_ID = 70;

    public static final int SKY = 0x78A7FF;
    public static final int SUN = 0xFFF4C8;
    public static final int MOON = 0xDDE6F5;

    /** The game's own world: what the maker's screen starts from, and a universe nobody made. */
    public static final UniverseRules DEFAULT = new UniverseRules("", NORMAL, true, true, USUAL, true, SKY, SUN, MOON, Set.of());

    public UniverseRules {
        banned = Set.copyOf(banned);
    }

    public static final StreamCodec<ByteBuf, UniverseRules> STREAM_CODEC = StreamCodec.of(UniverseRules::write, UniverseRules::read);

    private static final StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(MAX_NAME);
    private static final StreamCodec<ByteBuf, String> ID = ByteBufCodecs.stringUtf8(MAX_ID);

    private static void write(ByteBuf buf, UniverseRules rules) {
        NAME.encode(buf, rules.name);
        buf.writeByte(rules.style);
        buf.writeBoolean(rules.monsters);
        buf.writeBoolean(rules.gravity);
        buf.writeByte(rules.resources);
        buf.writeBoolean(rules.stones);
        buf.writeInt(rules.sky);
        buf.writeInt(rules.sun);
        buf.writeInt(rules.moon);
        List<String> ids = limited(rules.banned);
        buf.writeShort(ids.size());
        ids.forEach(id -> ID.encode(buf, id));
    }

    private static UniverseRules read(ByteBuf buf) {
        String name = NAME.decode(buf);
        int style = buf.readByte();
        boolean monsters = buf.readBoolean();
        boolean gravity = buf.readBoolean();
        int resources = buf.readByte();
        boolean stones = buf.readBoolean();
        int sky = buf.readInt();
        int sun = buf.readInt();
        int moon = buf.readInt();
        int count = buf.readUnsignedShort();
        if (count > MAX_BANNED) {
            throw new io.netty.handler.codec.DecoderException("Too many kinds of creatures kept out: " + count);
        }
        Set<String> banned = new TreeSet<>();
        for (int i = 0; i < count; i++) {
            banned.add(ID.decode(buf));
        }
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    /** The kinds that fit a packet, in a steady order. */
    private static List<String> limited(Collection<String> banned) {
        return new TreeSet<>(banned).stream().filter(id -> id.length() <= MAX_ID).limit(MAX_BANNED).toList();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", name);
        tag.putInt("style", style);
        tag.putBoolean("monsters", monsters);
        tag.putBoolean("gravity", gravity);
        tag.putInt("resources", resources);
        tag.putBoolean("stones", stones);
        tag.putInt("sky", sky);
        tag.putInt("sun", sun);
        tag.putInt("moon", moon);
        tag.putString("banned", String.join(",", limited(banned)));
        return tag;
    }

    public static UniverseRules load(CompoundTag tag) {
        Set<String> banned = new TreeSet<>();
        for (String id : tag.getString("banned").split(",")) {
            if (!id.isEmpty()) {
                banned.add(id);
            }
        }
        return new UniverseRules(tag.getString("name"), tag.getInt("style"), tag.getBoolean("monsters"), tag.getBoolean("gravity"),
                tag.getInt("resources"), tag.getBoolean("stones"), tag.getInt("sky"), tag.getInt("sun"), tag.getInt("moon"), banned).sane();
    }

    /** These rules with every number in its range, a clean name and only kinds of creatures that exist. */
    public UniverseRules sane() {
        StringBuilder clean = new StringBuilder();
        name.strip().codePoints().filter(c -> !Character.isISOControl(c) && c != '\u00a7').forEach(clean::appendCodePoint);
        String words = clean.toString().strip();
        if (words.length() > MAX_NAME) {
            words = words.substring(0, MAX_NAME).strip();
        }
        Set<String> known = new TreeSet<>();
        for (String id : limited(banned)) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            if (key != null && BuiltInRegistries.ENTITY_TYPE.containsKey(key)) {
                known.add(key.toString());
            }
        }
        return new UniverseRules(words, Mth.clamp(style, 0, STYLES - 1), monsters, gravity, Mth.clamp(resources, POOREST, RICHEST),
                stones, sky & 0xFFFFFF, sun & 0xFFFFFF, moon & 0xFFFFFF, known);
    }

    /** Whether creatures of the kind are kept out by name. */
    public boolean bans(EntityType<?> type) {
        return !banned.isEmpty() && banned.contains(EntityType.getKey(type).toString());
    }

    public UniverseRules withName(String name) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withStyle(int style) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withMonsters(boolean monsters) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withGravity(boolean gravity) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withResources(int resources) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withStones(boolean stones) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withColours(int sky, int sun, int moon) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    public UniverseRules withBanned(Set<String> banned) {
        return new UniverseRules(name, style, monsters, gravity, resources, stones, sky, sun, moon, banned);
    }

    /** With the kind let in, if it is kept out, or kept out if it is let in. */
    public UniverseRules toggled(String kind) {
        Set<String> kinds = new TreeSet<>(banned);
        if (!kinds.remove(kind) && kinds.size() < MAX_BANNED) {
            kinds.add(kind);
        }
        return withBanned(kinds);
    }
}
