package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.multiverse.Multiverse;
import com.kolodkingal.enhanced.multiverse.WhatIfPeople;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Earth-828's life on the server (3.26): the Fantastic Four kept at their places in the Baxter Building, the rocket kept
 * on its pad, the city's people walking its streets near the players and the flying cars over them. Everything is made
 * near a player, and gone when nobody is near.
 */
public final class FantasticWorld {
    /** The tag of the four in the Baxter Building. */
    public static final String FOUR = "enhanced_fantastic_four";
    /** How far a player may be for the building's life to be kept. */
    static final int RANGE = 160;
    static final int CITIZENS = 7;
    static final int CARS = 12;
    static final int ROCKET_DELAY = 400;

    // (3.26.2) Not Long.MIN_VALUE: now - MIN_VALUE overflowed below ROCKET_DELAY, so no rocket was ever made.
    private static long rocketGoneAt = -ROCKET_DELAY;

    private FantasticWorld() {
    }

    public static void serverTick(MinecraftServer server) {
        HerbieKitchen.tick(server);
        ServerLevel level = server.getLevel(Multiverse.FANTASTIC_KEY);
        if (level == null || level.players().isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now % 20 == 0) {
            boolean nearBuilding = false;
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator() && player.distanceToSqr(Baxter.CX, player.getY(), Baxter.CZ) < (double) RANGE * RANGE) {
                    nearBuilding = true;
                }
            }
            if (nearBuilding) {
                rocket(level, now);
                if (now % 200 == 0) {
                    parkedCars(level);
                }
                if (now % 100 == 0) {
                    four(level);
                }
            }
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    cars(level, player);
                    if (now % 100 == 0) {
                        citizens(level, player);
                    }
                }
            }
        }
        if (now % 200 == 0) {
            List<Entity> gone = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if ((e instanceof FlyingCarEntity car && !car.parked() || e instanceof AsgardianEntity npc && npc.role() == Role.FUTURE_CITIZEN)
                        && level.getNearestPlayer(e, RANGE) == null) {
                    gone.add(e);
                }
            }
            gone.forEach(Entity::discard);
        }
    }

    // ---- the rocket ----

    static Vec3 pad() {
        return new Vec3(Baxter.PAD_X + 0.5, Baxter.GROUND + 1, Baxter.PAD_Z + 0.5);
    }

    /** Whether the pad still waits for a new rocket at game time {@code now} (a while after the last one flew). */
    public static boolean rocketWaits(long now) {
        return now - rocketGoneAt < ROCKET_DELAY;
    }

    /** The rocket on its pad (a new one a while after the last flew). */
    static void rocket(ServerLevel level, long now) {
        Vec3 pad = pad();
        if (!level.isLoaded(BlockPos.containing(pad))) {
            return;
        }
        List<RocketEntity> rockets = level.getEntitiesOfClass(RocketEntity.class, new AABB(pad, pad).inflate(8, 400, 8));
        if (!rockets.isEmpty()) {
            if (rockets.stream().anyMatch(RocketEntity::launched)) {
                rocketGoneAt = now;
            }
            return;
        }
        if (rocketWaits(now)) {
            return;
        }
        RocketEntity rocket = new RocketEntity(ModEntities.FANTASTIC_ROCKET.get(), level);
        rocket.moveTo(pad.x, pad.y, pad.z, 0.0F, 0.0F);
        level.addFreshEntity(rocket);
    }

    // ---- the cars to fly (3.26.2) ----

    /** Where the plaza's cars to fly stand, round the fountain (x, z, yaw). */
    static final double[][] PARKING = {{48.5, 22.5, 0.0}, {26.5, 22.5, 0.0}, {37.5, 10.5, 90.0}};

    /** A car to fly on each empty spot of the plaza (one that flew away is replaced). */
    static void parkedCars(ServerLevel level) {
        for (int i = 0; i < PARKING.length; i++) {
            double[] spot = PARKING[i];
            Vec3 at = new Vec3(spot[0], Baxter.GROUND + 1, spot[1]);
            if (!level.isLoaded(BlockPos.containing(at))
                    || !level.getEntitiesOfClass(FlyingCarEntity.class, new AABB(at, at).inflate(3, 4, 3), FlyingCarEntity::parked).isEmpty()) {
                continue;
            }
            FlyingCarEntity car = new FlyingCarEntity(ModEntities.FLYING_CAR.get(), level);
            car.moveTo(at.x, at.y, at.z, (float) spot[2], 0.0F);
            car.park(i * 2 % FlyingCarEntity.COLORS, (float) spot[2]);
            level.addFreshEntity(car);
        }
    }

    /** The plaza's cars, the tests' look. */
    public static void placeParkedCars(ServerLevel level) {
        parkedCars(level);
    }

    // ---- the four at home ----

    static void four(ServerLevel level) {
        place(level, Role.REED, Baxter.reedSpot(), 90.0F);
        place(level, Role.SUE, Baxter.sueSpot(), 180.0F);
        place(level, Role.JOHNNY, Baxter.johnnySpot(), 180.0F);
        place(level, Role.BEN, Baxter.benSpot(), 0.0F);
        place(level, Role.HERBIE, Baxter.herbieSpot(), 180.0F);
    }

    /** One of the four at his place: made if he is not there, brought back if he wandered. */
    static AsgardianEntity place(ServerLevel level, Role role, Vec3 at, float yaw) {
        if (!level.isLoaded(BlockPos.containing(at))) {
            return null;
        }
        List<AsgardianEntity> found = level.getEntitiesOfClass(AsgardianEntity.class, new AABB(Baxter.CX - 40, Baxter.GROUND - 5,
                Baxter.CZ - 40, Baxter.CX + 40, Baxter.GROUND + Baxter.HEIGHT + 40, Baxter.CZ + 40), n -> n.role() == role);
        if (!found.isEmpty()) {
            AsgardianEntity npc = found.get(0);
            for (int i = 1; i < found.size(); i++) {
                found.get(i).discard();
            }
            if (npc.position().distanceToSqr(at) > 9.0) {
                npc.moveTo(at.x, at.y, at.z, yaw, 0.0F);
                npc.getNavigation().stop();
            }
            return npc;
        }
        AsgardianEntity npc = ModEntities.ASGARDIAN.get().create(level);
        npc.setRole(role, 0);
        npc.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.NATURAL, null);
        npc.addTag(FOUR);
        npc.setPersistenceRequired();
        level.addFreshEntity(npc);
        return npc;
    }

    // ---- the city's people ----

    static void citizens(ServerLevel level, ServerPlayer player) {
        int near = level.getEntitiesOfClass(AsgardianEntity.class, player.getBoundingBox().inflate(48),
                n -> n.role() == Role.FUTURE_CITIZEN).size();
        if (near >= CITIZENS) {
            return;
        }
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = player.getRandom().nextDouble() * Mth.TWO_PI;
            double distance = 16 + player.getRandom().nextDouble() * 24;
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.isLoaded(new BlockPos(x, 0, z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y != Baxter.GROUND + 1) {
                continue;
            }
            level.addFreshEntity(WhatIfPeople.person(level, Role.FUTURE_CITIZEN, x + 0.5, y, z + 0.5, null));
            return;
        }
    }

    // ---- the flying cars ----

    static void cars(ServerLevel level, ServerPlayer player) {
        int near = level.getEntitiesOfClass(FlyingCarEntity.class, player.getBoundingBox().inflate(128, 96, 128), c -> !c.parked()).size();
        if (near >= CARS) {
            return;
        }
        var random = player.getRandom();
        boolean alongX = random.nextBoolean();
        int lane = random.nextInt(5) - 2;
        double height = 86 + random.nextInt(5) * 8 + (alongX ? 0 : 4);
        double speed = (0.5 + random.nextDouble() * 0.4) * (random.nextBoolean() ? 1 : -1);
        double sideOffset = speed > 0 ? 3.5 : 6.5;
        double x;
        double z;
        Vec3 v;
        if (alongX) {
            z = (Math.floorDiv(Mth.floor(player.getZ()), FutureCityGenerator.BLOCK) + lane) * FutureCityGenerator.BLOCK + sideOffset;
            x = player.getX() - Math.signum(speed) * (100 + random.nextInt(40));
            v = new Vec3(speed, 0, 0);
        } else {
            x = (Math.floorDiv(Mth.floor(player.getX()), FutureCityGenerator.BLOCK) + lane) * FutureCityGenerator.BLOCK + sideOffset;
            z = player.getZ() - Math.signum(speed) * (100 + random.nextInt(40));
            v = new Vec3(0, 0, speed);
        }
        if (!level.isLoaded(BlockPos.containing(x, height, z))) {
            return;
        }
        FlyingCarEntity car = new FlyingCarEntity(ModEntities.FLYING_CAR.get(), level);
        car.moveTo(x, height, z, 0.0F, 0.0F);
        car.launch(v, random.nextInt(FlyingCarEntity.COLORS));
        level.addFreshEntity(car);
    }

    /** The building's four, the tests' look. */
    public static void placeFour(ServerLevel level) {
        four(level);
    }
}
