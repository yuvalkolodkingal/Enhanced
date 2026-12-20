package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Variant;
import com.kolodkingal.enhanced.power.Variants;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * A player who is one of Doctor Doom's witches (Power.DOOM_WITCH, 3.29), given by his Dark Book. Her looks are the three
 * witches' suits, each with the black eyeless mask on or off: variants {@code purple}, {@code green}, {@code orange}
 * (mask on) and {@code purple_bare}, {@code green_bare}, {@code orange_bare} (mask off).
 *
 * <p>The court lane (the Dark Book: Sneak + use puts the mask on or off) calls {@link #masked} and {@link #setMask}; her
 * keys are {@link DoomWitchAbilities}.
 */
public final class DoomWitch {
    public static final String[] SUITS = {"purple", "green", "orange"};
    static final String BARE = "_bare";

    private DoomWitch() {
    }

    /** Whether she wears the mask now. */
    public static boolean masked(ServerPlayer player) {
        return !Powers.get(player).variant().endsWith(BARE);
    }

    /** Puts her mask on or takes it off (her look changes between her suit's two variants). */
    public static void setMask(ServerPlayer player, boolean on) {
        PowerData data = Powers.get(player);
        if (data.power() != Power.DOOM_WITCH || masked(player) == on) {
            return;
        }
        String suit = SUITS[suitIndex(player)];
        Variant look = Variants.get(Power.DOOM_WITCH, on ? suit : suit + BARE);
        Powers.setOwnSkin(player, false);
        Powers.setVariant(player, look);
        player.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getEyeY(), player.getZ(), 14, 0.2, 0.2, 0.2, 0.02);
        player.serverLevel().sendParticles(new EnergyParticleOptions(look.color(), 1.0F), player.getX(), player.getEyeY(), player.getZ(),
                16, 0.25, 0.25, 0.25, 0.04);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    /** Her suit: 0 purple, 1 green, 2 orange (from her look; purple when she wears her own skin). */
    public static int suitIndex(Player player) {
        String id = Powers.get(player).variant();
        for (int i = 0; i < SUITS.length; i++) {
            if (id.startsWith(SUITS[i])) {
                return i;
            }
        }
        return 0;
    }

    /** The colour of a player's dark magic: a witch's suit colour, or Doom's green for anyone else. */
    public static int tint(Player player) {
        return Powers.get(player).power() == Power.DOOM_WITCH ? DoomMagic.WITCH_TINTS[suitIndex(player)] : DoomMagic.DOOM_GREEN;
    }
}
