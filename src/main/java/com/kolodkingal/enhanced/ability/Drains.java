package com.kolodkingal.enhanced.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * (3.29.6) Who drained a player's power ({@code ModEffects.DRAINED}): Agatha, Ultimate Wanda, Doctor Doom (the hero or
 * the boss), or no one known (a command). The "your power is drained" message names them; before, it always said Agatha.
 */
public final class Drains {
    private static final Map<UUID, Component> BY = new ConcurrentHashMap<>();

    /** Remembers {@code source} as the one who drained {@code victim} (or forgets, when nobody did it). */
    public static void record(ServerPlayer victim, @Nullable Entity source) {
        if (source == null || source == victim) {
            BY.remove(victim.getUUID());
        } else {
            BY.put(victim.getUUID(), source.getDisplayName().copy());
        }
    }

    /** Who drained {@code victim}, if known. */
    @Nullable
    public static Component drainer(ServerPlayer victim) {
        return BY.get(victim.getUUID());
    }

    /** The line shown when a drained player presses a power key. */
    public static Component message(ServerPlayer victim) {
        Component by = drainer(victim);
        return by == null ? Component.translatable("message.enhanced.drained.you")
                : Component.translatable("message.enhanced.drained.by", by);
    }

    private Drains() {
    }
}
