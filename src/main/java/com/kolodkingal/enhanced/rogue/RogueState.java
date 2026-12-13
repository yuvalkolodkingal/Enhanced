package com.kolodkingal.enhanced.rogue;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rogue's absorbed powers (3.23), kept in one saved and synced string of her {@link PowerData}
 * ({@link PowerData#rogue}): {@code active|name=until,name=until}, where {@code active} is the hero whose power is on her
 * keys (empty: her own), and {@code until} the game time (of the overworld) at which a power leaves her, or {@code -1}
 * for one that is hers for ever. Both sides read it; only the server writes it.
 */
public final class RogueState {
    /** "For ever" (ten blows in a row). */
    public static final long PERMANENT = -1L;

    private RogueState() {
    }

    /** The hero whose power is on her keys, or {@link Power#NONE} (her own keys, or not Rogue). */
    public static Power active(PowerData data) {
        if (data.power() != Power.ROGUE) {
            return Power.NONE;
        }
        String s = data.rogue();
        int bar = s.indexOf('|');
        String name = bar < 0 ? s : s.substring(0, bar);
        if (name.isEmpty()) {
            return Power.NONE;
        }
        Power p = Power.byName(name);
        return p == null || !held(data).containsKey(p) ? Power.NONE : p;
    }

    /** The powers she holds, in the order she took them, with when each leaves her ({@link #PERMANENT}: never). */
    public static LinkedHashMap<Power, Long> held(PowerData data) {
        LinkedHashMap<Power, Long> map = new LinkedHashMap<>();
        String s = data.rogue();
        int bar = s.indexOf('|');
        if (bar < 0) {
            return map;
        }
        for (String part : s.substring(bar + 1).split(",")) {
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            Power p = Power.byName(part.substring(0, eq));
            if (p == null || p == Power.NONE) {
                continue;
            }
            try {
                map.put(p, Long.parseLong(part.substring(eq + 1)));
            } catch (NumberFormatException ignored) {
                // (a broken entry is dropped)
            }
        }
        return map;
    }

    /** Writes her state back (marking the data dirty when it changed). */
    public static void write(PowerData data, Power active, Map<Power, Long> held) {
        StringBuilder b = new StringBuilder();
        if (active != Power.NONE && held.containsKey(active)) {
            b.append(active.getSerializedName());
        }
        b.append('|');
        boolean first = true;
        for (Map.Entry<Power, Long> e : held.entrySet()) {
            if (!first) {
                b.append(',');
            }
            first = false;
            b.append(e.getKey().getSerializedName()).append('=').append(e.getValue());
        }
        data.setRogue(held.isEmpty() ? "" : b.toString());
    }
}
