package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.fantastic.FantasticFour;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.network.FantasticScreenPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The storm of cosmic rays in space (3.26): it strikes the rocket ({@link RocketEntity}), and each one in it chooses who
 * he becomes, as on Eilon's list: the Thing, the Human Torch, Mister Fantastic or the Invisible Woman. Then he is
 * brought home to the plaza of the Baxter Building, floating down slowly.
 */
public final class CosmicRays {
    /** The heroes of the choice, in the order of its cards. */
    public static final Power[] CHOICES = {Power.THING, Power.HUMAN_TORCH, Power.MISTER_FANTASTIC, Power.INVISIBLE_WOMAN};

    private static final Map<UUID, Long> PENDING = new HashMap<>();

    private CosmicRays() {
    }

    /** The rays strike the rocket: the light, the sound, and each rider's choice. */
    public static void storm(ServerLevel level, RocketEntity rocket) {
        Vec3 at = rocket.position().add(0, RocketEntity.CABIN, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 200, 12, 8, 12, 0.3);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 120, 4, 6, 4, 0.5);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 4.0F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, 3.0F, 1.4F);
        FantasticFour.fx(level, rocket.getId(), FantasticFxPayload.COSMIC, at, Vec3.ZERO, 30, 0);
        for (Entity rider : rocket.getPassengers()) {
            if (rider instanceof ServerPlayer player) {
                strike(player);
            }
        }
    }

    /** One rider is struck: his choice opens. */
    public static void strike(ServerPlayer player) {
        PENDING.put(player.getUUID(), player.level().getGameTime());
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100, 0, false, false, false));
        player.displayClientMessage(Component.translatable("message.enhanced.rocket.rays").withStyle(ChatFormatting.LIGHT_PURPLE,
                ChatFormatting.BOLD), true);
        Net.sendToPlayer(player, new FantasticScreenPayload(FantasticScreenPayload.COSMIC, 0));
    }

    /** Whether he has a choice open. */
    public static boolean pending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    /** His answer. Returns whether he became the hero. */
    public static boolean choose(ServerPlayer player, int index) {
        if (PENDING.remove(player.getUUID()) == null || index < 0 || index >= CHOICES.length || !player.isAlive()) {
            return false;
        }
        Power power = CHOICES[index];
        if (Powers.power(player) != power) {
            Powers.awaken(player, power, "first_steps");
        }
        home(player, true);
        return true;
    }

    /** He is brought home to the plaza (from space), floating down. */
    public static void home(ServerPlayer player, boolean changed) {
        PENDING.remove(player.getUUID());
        if (player.isPassenger()) {
            player.stopRiding();
        }
        Vec3 to = Vec3.atBottomCenterOf(Baxter.ARRIVAL).add(0, 30, 0);
        player.teleportTo(to.x, to.y, to.z);
        player.setYRot(0.0F);
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 20, 0, false, false, true));
        player.fallDistance = 0.0F;
        if (!changed) {
            player.displayClientMessage(Component.translatable("message.enhanced.rocket.home").withStyle(ChatFormatting.AQUA), true);
        }
    }

    public static void forget(ServerPlayer player) {
        PENDING.remove(player.getUUID());
    }

    public static void clear() {
        PENDING.clear();
    }
}
