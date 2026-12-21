package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.entity.ScrapBallEntity;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * (3.27, Eilon) Magneto's Scrap Storm (Sneak + V): he tears scrap metal together into {@link #BALLS} giant balls and hurls
 * them one after another, about a second apart, each at what he looks at the moment it flies ({@link ScrapBallEntity}).
 */
public final class ScrapStorm {
    public static final int BALLS = 7;
    /** Ticks between two balls. */
    public static final int INTERVAL = 20;
    /** The cooldown after the storm begins (covers the storm itself). */
    public static final int COOLDOWN = BALLS * INTERVAL + 200;

    private record Storm(int thrown, long next) {
    }

    private static final Map<UUID, Storm> STORMS = new ConcurrentHashMap<>();

    private ScrapStorm() {
    }

    /** Sneak + V: the storm begins (if it is ready and none is running). */
    public static boolean start(ServerPlayer player, PowerData data) {
        long now = player.serverLevel().getGameTime();
        if (player.isSpectator() || STORMS.containsKey(player.getUUID()) || !data.isReady(HeroAbility.MAGNETO_SCRAP_STORM, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.MAGNETO_SCRAP_STORM, now, COOLDOWN);
        STORMS.put(player.getUUID(), new Storm(0, now));
        data.set(Live.MAGNETO_SCRAP_STORM, true);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.magneto.scrap_storm"), true);
        return true;
    }

    /** Every tick of Magneto: the next ball, when its time comes. */
    public static void tick(ServerPlayer player, PowerData data) {
        Storm storm = STORMS.get(player.getUUID());
        if (storm == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (player.isSpectator() || !player.isAlive()) {
            stop(player, data);
            return;
        }
        if (now < storm.next()) {
            return;
        }
        ScrapBallEntity ball = new ScrapBallEntity(ModEntities.SCRAP_BALL.get(), level);
        ball.setOwner(player);
        int side = storm.thrown() % 2 == 0 ? 1 : -1;
        ball.setSide(side);
        Vec3 at = ScrapBallEntity.gatherPoint(player, side);
        ball.moveTo(at.x, at.y - ball.getBbHeight() / 2.0, at.z, player.getYRot(), 0.0F);
        level.addFreshEntity(ball);
        player.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 1.2F, 0.5F);
        int thrown = storm.thrown() + 1;
        if (thrown >= BALLS) {
            stop(player, data);
        } else {
            STORMS.put(player.getUUID(), new Storm(thrown, now + INTERVAL));
        }
    }

    public static void stop(ServerPlayer player, PowerData data) {
        STORMS.remove(player.getUUID());
        data.set(Live.MAGNETO_SCRAP_STORM, false);
    }

    /** Whether a storm of his is running. */
    public static boolean running(ServerPlayer player) {
        return STORMS.containsKey(player.getUUID());
    }

    public static void clear() {
        STORMS.clear();
    }
}
