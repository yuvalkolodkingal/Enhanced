package com.kolodkingal.enhanced.upgrade;

import com.kolodkingal.enhanced.power.Power;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A player's progress with every hero he has been (3.39): the attachment {@code ModAttachments.UPGRADES}, saved, kept on death
 * and synced to him alone. A hero with no entry is one he became before the upgrades: it has everything.
 */
public record HeroUpgrades(Map<String, HeroProgress> heroes) {
    public static final HeroUpgrades EMPTY = new HeroUpgrades(Map.of());

    public static final Codec<HeroUpgrades> CODEC =
            Codec.unboundedMap(Codec.STRING, HeroProgress.CODEC).xmap(HeroUpgrades::new, HeroUpgrades::heroes);
    public static final StreamCodec<ByteBuf, HeroUpgrades> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    @Nullable
    public HeroProgress of(Power hero) {
        return heroes.get(hero.getSerializedName());
    }

    public HeroUpgrades with(Power hero, HeroProgress progress) {
        return with(hero.getSerializedName(), progress);
    }

    /** The same by the entry's own name (a witch's path has one too: {@link WitchUpgrades#key}). */
    public HeroUpgrades with(String entry, HeroProgress progress) {
        Map<String, HeroProgress> more = new HashMap<>(heroes);
        more.put(entry, progress);
        return new HeroUpgrades(more);
    }

    public HeroUpgrades without(String entry) {
        Map<String, HeroProgress> fewer = new HashMap<>(heroes);
        fewer.remove(entry);
        return new HeroUpgrades(fewer);
    }
}
