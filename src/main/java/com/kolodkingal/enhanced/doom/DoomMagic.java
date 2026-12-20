package com.kolodkingal.enhanced.doom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Doctor Doom's dark magic (3.29) for ANY caster: the player who is Doctor Doom or one of his witches, and the Doom boss and
 * the witches of his throne room (LivingEntity casters). The hero's keys call these, and so does the boss's AI: one code,
 * one look. {@code tint} is the colour of the caster's magic: {@link #DOOM_GREEN} for Doom, a witch's suit colour for a
 * witch (her magic is still green and black, edged in her colour).
 *
 * <p>SKELETON: the Doom-hero lane fills these in; the court lane (boss, witches) only calls them.
 */
public final class DoomMagic {
    /** Doom's emerald, its pale core and the black heart of his magic. */
    public static final int DOOM_GREEN = 0x2BD957;
    public static final int DOOM_CORE = 0xD8FFE0;
    public static final int DOOM_BLACK = 0x050A06;
    /** The three witches' suits. */
    public static final int WITCH_PURPLE = 0x7A2FD0;
    public static final int WITCH_GREEN = 0x2F9E4A;
    public static final int WITCH_ORANGE = 0xE0761F;

    private DoomMagic() {
    }

    /** The volley of dark-magic orbs ({@code count}: 10 for Doom) at {@code target}, or where the caster looks when null. */
    public static void orbs(LivingEntity caster, @Nullable LivingEntity target, int count, float damage, int tint) {
    }

    /** The Mystic Energy Barrage: a great blast of green-black magic; whatever it strikes rots (decay). */
    public static void barrage(LivingEntity caster, @Nullable LivingEntity target, float damage, int tint) {
    }

    /** The Dark Rune Trap: a great circle of green light with black runes that binds and burns, round {@code center}. */
    public static void runeTrap(LivingEntity caster, Vec3 center, double radius, int ticks) {
    }

    /** The giant green-black shield round the caster, for {@code ticks}. */
    public static void dome(LivingEntity caster, int ticks) {
    }

    /** Magic Throw: the caster lifts {@code target} in green-black magic and hurls it. */
    public static void magicThrow(LivingEntity caster, LivingEntity target) {
    }

    /** A slash of the magic blade round the caster's hand at whatever is in front of him. */
    public static void bladeSlash(LivingEntity caster, @Nullable LivingEntity target) {
    }

    /** The green flash and portal of a caster stepping from {@code from} to {@code to} (the move itself is the caller's). */
    public static void teleportFx(ServerLevel level, LivingEntity caster, Vec3 from, Vec3 to) {
    }
}
