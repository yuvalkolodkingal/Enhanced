package com.kolodkingal.enhanced.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * How far a player has come with one hero (3.39). Immutable: every change makes a new one.
 *
 * @param full     everything is open and nothing is counted (a hero the player already was before 3.39, or an operator's gift)
 * @param nodes    the ids of the abilities bought ({@link UpgradeNode#id}), the first one included
 * @param looks    the ids of the looks unlocked
 * @param missions the ids of the missions done ({@link Mission#id})
 * @param kills    how many of each "defeat" mission's enemies have fallen so far, by the mission's id
 */
public record HeroProgress(boolean full, Set<String> nodes, Set<String> looks, Set<String> missions, Map<String, Integer> kills) {
    private static final Codec<Set<String>> SET = Codec.STRING.listOf().xmap(TreeSet::new, List::copyOf);

    public static final Codec<HeroProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("full", false).forGetter(HeroProgress::full),
            SET.optionalFieldOf("nodes", Set.of()).forGetter(HeroProgress::nodes),
            SET.optionalFieldOf("looks", Set.of()).forGetter(HeroProgress::looks),
            SET.optionalFieldOf("missions", Set.of()).forGetter(HeroProgress::missions),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("kills", Map.of()).forGetter(HeroProgress::kills)
    ).apply(i, HeroProgress::new));

    public static final HeroProgress NEW = new HeroProgress(false, Set.of(), Set.of(), Set.of(), Map.of());
    public static final HeroProgress FULL = new HeroProgress(true, Set.of(), Set.of(), Set.of(), Map.of());

    private static Set<String> plus(Set<String> set, String id) {
        Set<String> more = new TreeSet<>(set);
        more.add(id);
        return more;
    }

    public HeroProgress withNode(String id) {
        return new HeroProgress(full, plus(nodes, id), looks, missions, kills);
    }

    public HeroProgress withLook(String id) {
        return new HeroProgress(full, nodes, plus(looks, id), missions, kills);
    }

    public HeroProgress withMission(String id) {
        return new HeroProgress(full, nodes, looks, plus(missions, id), kills);
    }

    public HeroProgress withKills(String id, int count) {
        Map<String, Integer> more = new HashMap<>(kills);
        more.put(id, count);
        return new HeroProgress(full, nodes, looks, missions, more);
    }
}
