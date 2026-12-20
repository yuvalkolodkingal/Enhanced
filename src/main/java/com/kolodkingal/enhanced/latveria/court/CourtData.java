package com.kolodkingal.enhanced.latveria.court;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the throne's court remembers (3.29), saved with the world ({@code data/enhanced_doom_court.dat} of the Overworld,
 * so it is one for the whole server whatever dimension a player is in): each player's deal with Doom ({@link Deal}:
 * the suit he wears, the tribute asked of him and whether it is paid), who broke a deal, who defeated Doom, and the
 * day Doom last fell (he is back on his throne the day after).
 */
public final class CourtData extends SavedData {
    public static final String NAME = "enhanced_doom_court";

    /**
     * One player's deal.
     *
     * @param suit   the suit he chose (0 purple, 1 green, 2 orange: {@code DoomWitch.SUITS})
     * @param day    the day the tribute now asked was asked ({@link Court#day})
     * @param item   the item asked for (its registry id)
     * @param count  how many of it
     * @param paid   whether he brought it
     * @param warned whether he was told that this is the tribute's last day
     */
    public record Deal(int suit, long day, String item, int count, boolean paid, boolean warned) {
        public Deal asked(long newDay, Tribute.Ask ask) {
            return new Deal(suit, newDay, ask.item(), ask.count(), false, false);
        }

        public Deal paidNow() {
            return new Deal(suit, day, item, count, true, warned);
        }

        public Deal warnedNow() {
            return new Deal(suit, day, item, count, paid, true);
        }

        CompoundTag write(UUID player) {
            CompoundTag tag = new CompoundTag();
            tag.putString("player", player.toString());
            tag.putInt("suit", suit);
            tag.putLong("day", day);
            tag.putString("item", item);
            tag.putInt("count", count);
            tag.putBoolean("paid", paid);
            tag.putBoolean("warned", warned);
            return tag;
        }

        static Deal read(CompoundTag tag) {
            return new Deal(tag.getInt("suit"), tag.getLong("day"), tag.getString("item"), Math.max(1, tag.getInt("count")),
                    tag.getBoolean("paid"), tag.getBoolean("warned"));
        }
    }

    private final Map<UUID, Deal> deals = new LinkedHashMap<>();
    private final Set<UUID> broken = new HashSet<>();
    private final Set<UUID> victors = new HashSet<>();
    private long fellDay = -1L;

    public static SavedData.Factory<CourtData> factory() {
        return new SavedData.Factory<>(CourtData::new, CourtData::load, null);
    }

    /** The court's memory (the Overworld keeps it). */
    public static CourtData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(factory(), NAME);
    }

    private static UUID uuid(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static CourtData load(CompoundTag tag, HolderLookup.Provider registries) {
        CourtData data = new CourtData();
        for (Tag t : tag.getList("deals", Tag.TAG_COMPOUND)) {
            CompoundTag deal = (CompoundTag) t;
            UUID player = uuid(deal.getString("player"));
            if (player != null) {
                data.deals.put(player, Deal.read(deal));
            }
        }
        for (String id : tag.getString("broken").split(",")) {
            UUID player = uuid(id);
            if (player != null) {
                data.broken.add(player);
            }
        }
        for (String id : tag.getString("victors").split(",")) {
            UUID player = uuid(id);
            if (player != null) {
                data.victors.add(player);
            }
        }
        data.fellDay = tag.contains("fell_day") ? tag.getLong("fell_day") : -1L;
        return data;
    }

    /** The court's memory read from what {@link #save} wrote (the world's load; the tests' round trip). */
    public static CourtData fromTag(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag, registries);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        deals.forEach((player, deal) -> list.add(deal.write(player)));
        tag.put("deals", list);
        tag.putString("broken", join(broken));
        tag.putString("victors", join(victors));
        tag.putLong("fell_day", fellDay);
        return tag;
    }

    private static String join(Set<UUID> ids) {
        StringBuilder text = new StringBuilder();
        for (UUID id : ids) {
            if (text.length() > 0) {
                text.append(',');
            }
            text.append(id);
        }
        return text.toString();
    }

    /** The player's deal, or null (he has none). */
    @Nullable
    public Deal deal(UUID player) {
        return deals.get(player);
    }

    public void setDeal(UUID player, @Nullable Deal deal) {
        if (deal == null) {
            deals.remove(player);
        } else {
            deals.put(player, deal);
        }
        setDirty();
    }

    /** Whether the player once failed a deal (Doom remembers). */
    public boolean broke(UUID player) {
        return broken.contains(player);
    }

    public void setBroke(UUID player, boolean value) {
        if (value ? broken.add(player) : broken.remove(player)) {
            setDirty();
        }
    }

    /** Whether the player once defeated Doom. */
    public boolean victor(UUID player) {
        return victors.contains(player);
    }

    public void setVictor(UUID player) {
        if (victors.add(player)) {
            setDirty();
        }
    }

    /** The day Doom last fell, or -1. */
    public long fellDay() {
        return fellDay;
    }

    public void setFellDay(long day) {
        fellDay = day;
        setDirty();
    }
}
