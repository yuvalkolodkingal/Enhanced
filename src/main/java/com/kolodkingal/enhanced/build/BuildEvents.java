package com.kolodkingal.enhanced.build;

import com.kolodkingal.enhanced.config.BuildConfig;
import com.kolodkingal.enhanced.platform.event.LevelEvent;
import com.kolodkingal.enhanced.platform.event.LevelTickEvent;
import com.kolodkingal.enhanced.platform.event.LivingDeathEvent;
import com.kolodkingal.enhanced.platform.event.PlayerEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ServerStartingEvent;
import com.kolodkingal.enhanced.platform.event.ServerStoppedEvent;
import com.kolodkingal.enhanced.platform.event.ServerStoppingEvent;
import com.kolodkingal.enhanced.platform.event.ServerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.registry.ModAttachments;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;

import java.util.Optional;

/**
 * The game-bus events of Build Magic (spec 5.6; R16: {@code CommonEvents} is not edited for it), at NORMAL priority
 * unless said:
 *
 * <ul>
 *     <li><b>The disk</b> (D-B 12.4): the history is written under {@code <world>/data/enhanced/build} from the server's
 *     start ({@link UndoFiles}; not on a GameTest server, where a test opens a folder of its own); each world save
 *     rewrites the indexes and forces the records' files, a login reads the player's history and pocket, a logout and
 *     the stop write the indexes.</li>
 *     <li><b>The ticks</b>: {@code ServerTickEvent.Pre} sets the budget all spells share this tick; each level's
 *     {@code LevelTickEvent.Post} runs its jobs, inside the level tick (D-B 11.7); {@code ServerTickEvent.Post} seals
 *     the Paint strokes whose last dab was 40 ticks ago and sends each builder's pocket on to her client.</li>
 *     <li><b>Logout, death, respawn</b>: build mode goes off; the spells go on (with a fake player of the caster's
 *     profile while he is away, D-B 11.9); at the next login, what finished or stopped while he was away is said, and
 *     what Billy's spells owe his meter (or it them) is settled.</li>
 *     <li><b>A change of dimension</b>: build mode stays on, the box is forgotten; the spells go on in their own
 *     dimension (their tickets hold it); the pocket travels.</li>
 *     <li><b>Into Adventure or Spectator</b>: build mode goes off; the working spell stops at its next slice (its own
 *     check, D-B 11.7).</li>
 *     <li><b>The server's stop</b>: at LOW (R20), after the boss framework put every arena back (HIGHEST) and the Sokovia
 *     recovery cleared its islands (NORMAL), the spells left are finished while their cells add up to
 *     {@code finishOnStopBlocks}, the largest stopped first (R55); once stopped, everything is forgotten.</li>
 * </ul>
 */
@Subscriber
public final class BuildEvents {

    /** The history goes to the world's folder (unless a test server's: its tests open a folder of their own). */
    @Subscribe
    public static void onServerStarting(ServerStartingEvent event) {
        if (!(event.getServer() instanceof GameTestServer) && BuildConfig.UNDO_SURVIVES_RESTART.get()) {
            UndoFiles.open(event.getServer().getWorldPath(LevelResource.ROOT).resolve("data").resolve("enhanced").resolve("build"));
        }
    }

    /** A world save: the indexes are written and the records forced to disk before it completes (C13). */
    @Subscribe
    public static void onLevelSave(LevelEvent.Save event) {
        UndoFiles.onSave();
    }

    @Subscribe
    public static void onServerTick(ServerTickEvent.Pre event) {
        BuildScheduler.startTick(event.getServer());
    }

    /** After the levels' ticks: strokes whose last dab was long ago are sealed, and pockets go on to their clients. */
    @Subscribe
    public static void onServerTickDone(ServerTickEvent.Post event) {
        BuildMagic.tick(event.getServer());
    }

    @Subscribe
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            BuildScheduler.tickLevel(level);
        }
    }

    @Subscribe
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BuildSession session = BuildSession.of(player.getUUID());
            session.loggedIn();
            UndoFiles.onLogin(player.server, player.getUUID());
            for (Component line : session.takeLoginLines()) {
                player.displayClientMessage(line, false);
            }
            UndoHistory history = UndoHistory.existing(player.getUUID());
            if (history != null) {
                history.left(-1);
                history.told(); // (the lines above said what the session knew; those read from the disk say theirs when they come)
            }
            BuildMagic.keepMatter(player); // (3.40: a Sentry saved before he had Matter Manipulation)
            BuildMagic.settleOwed(player);
            BuildMagic.sync(player.server, player.getUUID());
        }
    }

    @Subscribe
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BuildMagic.leaveMode(player, false);
            UndoHistory history = UndoHistory.existing(player.getUUID());
            if (history != null) {
                history.left(player.server.getTickCount());
            }
            UndoFiles.onLogout(player.getUUID());
        }
    }

    @Subscribe
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BuildMagic.leaveMode(player, false);
        }
    }

    @Subscribe
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BuildMagic.leaveMode(player, false);
        }
    }

    @Subscribe
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BuildView view = ModAttachments.BUILD_VIEW.getExisting(player).orElse(null);
            if (view != null && view.box().isPresent()) {
                ModAttachments.BUILD_VIEW.set(player, view.withSpell(view.spell(), Optional.empty()));
            }
        }
    }

    @Subscribe
    public static void onChangeGameMode(PlayerEvent.PlayerChangeGameModeEvent event) {
        GameType next = event.getNewGameMode();
        if (event.getEntity() instanceof ServerPlayer player && (next == GameType.ADVENTURE || next == GameType.SPECTATOR)) {
            BuildMagic.leaveMode(player, true);
        }
    }

    /** At LOW: after every arena is put back and every island cleared (R20). */
    @Subscribe(priority = Priority.LOW)
    public static void onServerStopping(ServerStoppingEvent event) {
        BuildScheduler.onServerStopping(BuildConfig.FINISH_ON_STOP_BLOCKS.get());
        UndoFiles.shutdown(); // (the steps just sealed, and every index, are on disk before the world's last save)
    }

    @Subscribe
    public static void onServerStopped(ServerStoppedEvent event) {
        BuildScheduler.clear();
        BuildMagic.clear();
    }

    private BuildEvents() {
    }
}
