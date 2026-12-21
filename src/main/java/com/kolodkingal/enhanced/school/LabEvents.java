package com.kolodkingal.enhanced.school;

import com.kolodkingal.enhanced.block.LabDoors;
import com.kolodkingal.enhanced.network.LabFxPayload;
import com.kolodkingal.enhanced.platform.event.LevelTickEvent;
import com.kolodkingal.enhanced.platform.event.PlayerEvent;
import com.kolodkingal.enhanced.platform.event.PlayerTickEvent;
import com.kolodkingal.enhanced.platform.event.ServerStoppedEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.platform.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The game's side of the X-Men lower lab (3.7, lane L4): each player's tick finds the schools near him ({@link
 * LabBuilder#tick}), rides the lift ({@link Lift#tick}) and opens the lab's doors near him ({@link LabDoors#nearby});
 * the Overworld's tick takes the labs being built on ({@link LabBuilder#tickLevel}); and a player inside a built lab is
 * told so every {@link #AMBIENCE_EVERY} ticks (its soft machinery loop, {@link LabFxPayload#AMBIENCE}).
 */
@Subscriber
public final class LabEvents {
    /** How often a player is told whether he is inside a lab (the client stops the loop after 3 silent times). */
    public static final int AMBIENCE_EVERY = 40;

    private static final Set<UUID> INSIDE = new HashSet<>();

    @Subscribe
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LabBuilder.tick(player);
        Lift.tick(player);
        LabDoors.nearby(player);
        XavierQuest.tick(player); // (3.25.0: the old Professor in the study's wheelchair)
        if (player.tickCount % AMBIENCE_EVERY == 0) {
            ambience(player);
        }
    }

    @Subscribe
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && SchoolLabs.schoolLevel(level.dimension())) {
            LabBuilder.tickLevel(level);
        }
    }

    /** Tells {@code player} whether he is inside a built lab (only when that changes, and while it lasts). */
    static void ambience(ServerPlayer player) {
        boolean inside = !player.isSpectator() && insideLab(player.serverLevel(), player.blockPosition());
        boolean was = INSIDE.contains(player.getUUID());
        if (inside) {
            INSIDE.add(player.getUUID());
        } else {
            INSIDE.remove(player.getUUID());
        }
        if (inside || was) {
            Net.sendToPlayer(player, new LabFxPayload(LabFxPayload.AMBIENCE,
                    inside ? new BlockPos(0, 1, 0) : BlockPos.ZERO));
        }
    }

    /** Whether {@code pos} is inside the box of a built lab. */
    public static boolean insideLab(ServerLevel level, BlockPos pos) {
        if (!SchoolLabs.schoolLevel(level.dimension())) {
            return false;
        }
        for (SchoolLabs.Lab lab : SchoolLabs.get(level).all()) {
            if (lab.state() == SchoolLabs.State.DONE && lab.site().contains(pos)) {
                return true;
            }
        }
        return false;
    }

    @Subscribe
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Lift.forget(player);
            INSIDE.remove(player.getUUID());
        }
    }

    @Subscribe
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        INSIDE.remove(event.getEntity().getUUID());
    }

    @Subscribe
    public static void onStop(ServerStoppedEvent event) {
        LabBuilder.clear();
        Lift.clear();
        INSIDE.clear();
    }

    private LabEvents() {
    }
}
