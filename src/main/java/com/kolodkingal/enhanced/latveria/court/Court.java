package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.doom.DoomMagic;
import com.kolodkingal.enhanced.latveria.Latveria;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Doctor Doom's court (3.29): Doom himself on the giant throne of Castle Doom ({@link Latveria#THRONE_SEAT}), his three
 * masked witches before him, and the deal he offers whoever comes before the throne: join him (the Book of Doom makes the
 * player a witch of his court, for a daily tribute), or face loss (the fight; beaten, he leaves his mask, which makes its
 * wearer Doom).
 *
 * <p>This class is the court's keeper and its shared numbers. A player's tick in Latveria ({@link #tick}) seats Doom on
 * his throne if he is not there (one Doom only; not on the day he fell: he is back the day after) and stands his witches
 * before him. The boss is never saved: a hall nobody is in has no Doom, and whoever comes finds him seated again, whole.
 */
public final class Court {
    /** Doom's role on the talk screen. */
    public static final Role ROLE = Role.DOCTOR_DOOM;
    /** The hero the Book of Doom makes of a player, and the hero Doom's Mask makes of whoever beat him. */
    public static final Power SWORN_POWER = Power.DOOM_WITCH;
    public static final Power MASK_POWER = Power.DOCTOR_DOOM;
    /**
     * The colours of Doom's magic: his emerald, its pale heart, and the black in it (a little lighter than
     * {@link DoomMagic#DOOM_BLACK}, so that the black smoke reads as smoke against a dark hall).
     */
    public static final int GREEN = DoomMagic.DOOM_GREEN;
    public static final int CORE = DoomMagic.DOOM_CORE;
    public static final int BLACK = 0x0C140E;
    /** How far from the middle of the hall Doom fights (flat), and how far from the throne a player wakes the keeper. */
    public static final double HALL_RADIUS = 30.0;
    public static final double KEEPER_RANGE = 80.0;
    /** How often a player's tick looks after the court (ticks). */
    static final int PERIOD = 20;

    private Court() {
    }

    /** The day it is (the Overworld's days: the tribute's and Doom's return are counted in them). */
    public static long day(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDayTime() / 24000L;
    }

    /** Doom's lines in chat: his name in his colour, then the line. */
    public static void say(ServerPlayer player, String lineKey, List<String> args) {
        player.sendSystemMessage(AsgardTalk.said(ROLE, lineKey, args));
    }

    /** The same to everyone within {@code range} of {@code at}. */
    public static void announce(ServerLevel level, Vec3 at, double range, String lineKey) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(at) <= range * range) {
                say(player, lineKey, List.of());
            }
        }
    }

    /** A puff of green-lit black smoke (a book crumbling to ash, a witch leaving, Doom's steps through the air). */
    public static void smoke(ServerLevel level, Vec3 at, int amount) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, amount, 0.35, 0.5, 0.35, 0.02);
        level.sendParticles(new EnergyParticleOptions(BLACK, 1.5F), at.x, at.y, at.z, amount, 0.35, 0.5, 0.35, 0.03);
        level.sendParticles(new EnergyParticleOptions(GREEN, 0.8F), at.x, at.y, at.z, amount / 2, 0.3, 0.5, 0.3, 0.06);
        level.sendParticles(ParticleTypes.ASH, at.x, at.y, at.z, amount * 2, 0.5, 0.6, 0.5, 0.0);
    }

    /** A burst of green light, with the runes of his sorcery thrown off it (his castings, a tribute taken, the mask put on). */
    public static void flare(ServerLevel level, Vec3 at, int amount, double spread) {
        level.sendParticles(new EnergyParticleOptions(GREEN, 1.3F), at.x, at.y, at.z, amount, spread, spread, spread, 0.12);
        level.sendParticles(new EnergyParticleOptions(CORE, 0.7F), at.x, at.y, at.z, amount / 2, spread * 0.6, spread * 0.6, spread * 0.6, 0.08);
        level.sendParticles(new EnergyParticleOptions(BLACK, 1.2F), at.x, at.y, at.z, amount / 3, spread * 0.8, spread * 0.8, spread * 0.8, 0.05);
        level.sendParticles(ParticleTypes.ENCHANT, at.x, at.y, at.z, amount / 2, spread * 0.7, spread * 0.7, spread * 0.7, 0.6);
    }

    /** The Dooms of the throne whose seat block is {@code seat} (alive, wherever in its hall they are). */
    public static List<DoomBossEntity> dooms(ServerLevel level, BlockPos seat) {
        return level.getEntitiesOfClass(DoomBossEntity.class, new AABB(seat).inflate(96.0),
                doom -> doom.isAlive() && doom.seat().equals(seat));
    }

    /** Doom of the throne at {@code seat}, or null if he is not there. */
    @Nullable
    public static DoomBossEntity doom(ServerLevel level, BlockPos seat) {
        List<DoomBossEntity> dooms = dooms(level, seat);
        return dooms.isEmpty() ? null : dooms.get(0);
    }

    /**
     * Seats Doom on the throne whose seat block is {@code seat}, facing {@code facing}, with his witches before him; the
     * Doom of that throne already there is returned as he is, and any second one is sent away (there is only one Doom).
     */
    public static DoomBossEntity seatDoom(ServerLevel level, BlockPos seat, Direction facing) {
        List<DoomBossEntity> dooms = dooms(level, seat);
        for (int i = 1; i < dooms.size(); i++) {
            dooms.get(i).discard();
        }
        DoomBossEntity doom = dooms.isEmpty() ? null : dooms.get(0);
        if (doom == null) {
            doom = ModEntities.DOCTOR_DOOM_BOSS.get().create(level);
            doom.enthrone(seat, facing);
            level.addFreshEntity(doom);
        }
        CourtWitches.get().ensure(level, doom);
        return doom;
    }

    /** Whether Doom is away today (he fell this day; he is back on his throne the day after). */
    public static boolean doomAway(MinecraftServer server) {
        CourtData data = CourtData.get(server);
        return data.fellDay() >= 0L && day(server) <= data.fellDay();
    }

    /** Every {@link #PERIOD} ticks of a player in Latveria: Doom is on his throne when the player is near. */
    public static void tick(ServerPlayer player) {
        if ((player.tickCount + player.getId()) % PERIOD != 0 || player.level().dimension() != Latveria.KEY) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos seat = Latveria.THRONE_SEAT;
        double dx = seat.getX() + 0.5 - player.getX();
        double dz = seat.getZ() + 0.5 - player.getZ();
        if (dx * dx + dz * dz > KEEPER_RANGE * KEEPER_RANGE || !level.isLoaded(seat)
                || !level.getChunkSource().hasChunk(seat.getX() >> 4, seat.getZ() >> 4)) {
            return;
        }
        // Only a throne that stands (its seat block): not a world whose castle is not built yet.
        if (level.getBlockState(seat).isAir() || doomAway(level.getServer())) {
            return;
        }
        seatDoom(level, seat, Latveria.THRONE_FACING);
    }
}
