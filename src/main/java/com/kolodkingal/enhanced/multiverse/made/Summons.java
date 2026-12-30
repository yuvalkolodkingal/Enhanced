package com.kolodkingal.enhanced.multiverse.made;

import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.asgard.npc.Role;
import com.kolodkingal.enhanced.hydra.HydraSoldierEntity;
import com.kolodkingal.enhanced.hydra.Rank;
import com.kolodkingal.enhanced.multiverse.MultiverseEvents;
import com.kolodkingal.enhanced.multiverse.UniverseTravel;
import com.kolodkingal.enhanced.multiverse.WhatIfPeople;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModSounds;
import com.kolodkingal.enhanced.stones.SpaceRealms;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * Whom Wanda and Billy can call into a universe of their own (3.38): people of the other universes and realms, to live in
 * it. Each comes where its maker looks, stays for good (the universe's rules never keep it out) and can be sent away again.
 */
public final class Summons {
    /** The tag of everyone who was called. */
    public static final String SUMMONED = "enhanced_called_here";
    /** How far one calls to, how many can be near the maker at once, and how far he sends them away from. */
    static final double REACH = 32.0;
    static final int MOST = 60;
    static final double RANGE = 96.0;
    /** How many come at once when he calls a crowd. */
    public static final int CROWD = 4;
    /** The index that sends everyone away. */
    public static final int AWAY = -1;

    /**
     * Someone who can be called.
     *
     * @param id    his name's lang key is {@code summon.enhanced.<id>}
     * @param skins how many different ones of him there are
     * @param maker makes one in a level (on a client, for his picture on the screen)
     */
    public record Kind(String id, int skins, BiFunction<Level, Integer, Mob> maker) {
        public Component name() {
            return Component.translatable("summon.enhanced." + id);
        }
    }

    public static final List<Kind> KINDS = List.of(
            role("professor_x", Role.XAVIER, 0, 1),
            role("heimdall", Role.HEIMDALL, 0, 1),
            role("odin", Role.ODIN, 0, 1),
            role("frigga", Role.FRIGGA, 0, 1),
            role("sif", Role.SIF, 0, 1),
            role("valkyrie", Role.VALKYRIE, 0, 1),
            role("volstagg", Role.VOLSTAGG, 0, 1),
            role("fandral", Role.FANDRAL, 0, 1),
            role("hogun", Role.HOGUN, 0, 1),
            role("einherjar", Role.EINHERJAR, 0, 4),
            role("asgard_citizen", Role.CITIZEN, 0, 8),
            role("hydra_citizen", Role.HYDRA_CITIZEN, 0, 8),
            new Kind("hydra_soldier", 1, (level, skin) -> hydra(ModEntities.HYDRA_SOLDIER.get().create(level))),
            role("zombie_survivor", Role.SURVIVOR, WhatIfPeople.ZOMBIE_SURVIVORS, 8),
            new Kind("zombie", 1, (level, skin) -> {
                Zombie zombie = EntityType.ZOMBIE.create(level);
                if (zombie != null) {
                    MultiverseEvents.helmet(zombie);
                }
                return zombie;
            }),
            role("gamma_survivor", Role.SURVIVOR, WhatIfPeople.GAMMA_SURVIVORS, 8),
            role("ultron_survivor", Role.SURVIVOR, WhatIfPeople.ULTRON_SURVIVORS, 4),
            role("agatha", Role.AGATHA, 0, 1),
            role("nicky", Role.NICKY, 0, 1),
            role("rio", Role.RIO, 0, 1),
            role("reed", Role.REED, 0, 1),
            role("sue", Role.SUE, 0, 1),
            role("johnny", Role.JOHNNY, 0, 1),
            role("ben", Role.BEN, 0, 1),
            role("herbie", Role.HERBIE, 0, 1),
            role("future_citizen", Role.FUTURE_CITIZEN, 0, 8),
            role("latverian", Role.LATVERIAN, 0, 10),
            role("latverian_vendor", Role.LATVERIAN_VENDOR, 0, 4),
            role("doombot", Role.DOOMBOT, 0, 1),
            new Kind("villager", 1, (level, skin) -> EntityType.VILLAGER.create(level)));

    private Summons() {
    }

    private static Kind role(String id, Role role, int first, int count) {
        return new Kind(id, count, (level, skin) -> {
            boolean cottage = role == Role.AGATHA || role == Role.NICKY || role == Role.RIO;
            AsgardianEntity npc = (cottage ? ModEntities.COTTAGE_RESIDENT : ModEntities.ASGARDIAN).get().create(level);
            if (npc != null) {
                npc.setRole(role, first + skin);
                if (role.whatIf()) {
                    npc.setCustomName(Component.translatable(role.personaKey(npc.variant())));
                    npc.setCustomNameVisible(false);
                }
            }
            return npc;
        });
    }

    @Nullable
    private static Mob hydra(@Nullable HydraSoldierEntity soldier) {
        if (soldier != null) {
            soldier.setRank(Rank.RIFLEMAN, 0);
        }
        return soldier;
    }

    /** Whether the player can call anyone here: Wanda or Billy, in a universe of his own. */
    public static boolean can(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && UniverseTravel.makesUniverses(player) && MadeUniverses.inOwn(player);
    }

    /** The maker chose someone on the screen ({@link #AWAY}: everyone goes). Returns how many came or went. */
    public static int choose(ServerPlayer player, int index, boolean crowd) {
        if (!can(player)) {
            player.displayClientMessage(Component.translatable("message.enhanced.made_universe.summon_own"), true);
            return 0;
        }
        if (index == AWAY) {
            return sendAway(player);
        }
        return index < 0 || index >= KINDS.size() ? 0 : call(player, KINDS.get(index), crowd ? CROWD : 1);
    }

    private static List<Mob> near(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE),
                mob -> mob.isAlive() && mob.getTags().contains(SUMMONED));
    }

    static int call(ServerPlayer player, Kind kind, int count) {
        ServerLevel level = player.serverLevel();
        int room = MOST - near(player).size();
        if (room <= 0) {
            player.displayClientMessage(Component.translatable("message.enhanced.made_universe.summon_full", MOST), true);
            return 0;
        }
        BlockPos where = where(player);
        List<Mob> came = new ArrayList<>();
        int first = player.getRandom().nextInt(kind.skins());
        for (int i = 0; i < Math.min(count, room); i++) {
            Mob mob = kind.maker().apply(level, (first + i) % kind.skins());
            Vec3 at = mob == null ? null : standing(level, mob, i == 0 ? where
                    : where.offset(player.getRandom().nextInt(7) - 3, 0, player.getRandom().nextInt(7) - 3));
            if (at == null) {
                continue;
            }
            float yaw = (float) (Mth.atan2(player.getZ() - at.z, player.getX() - at.x) * Mth.RAD_TO_DEG) - 90.0F;
            mob.moveTo(at.x, at.y, at.z, yaw, 0.0F);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null);
            mob.addTag(SUMMONED);
            mob.setPersistenceRequired();
            if (mob instanceof AsgardianEntity npc && npc.role() != Role.XAVIER) {
                npc.setHome("", BlockPos.containing(at), 24);
            }
            if (level.addFreshEntity(mob)) {
                came.add(mob);
                level.sendParticles(new EnergyParticleOptions(UniverseTravel.chaosColor(player), 1.4F), at.x, at.y + 1.0, at.z,
                        24, 0.35, 0.7, 0.35, 0.05);
            }
        }
        if (came.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.enhanced.multiverse.no_room"), true);
            return 0;
        }
        Vec3 at = came.get(0).position();
        level.playSound(null, at.x, at.y, at.z, ModSounds.SPACE_STONE.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
        player.displayClientMessage(Component.translatable("message.enhanced.made_universe.summoned", kind.name(), came.size())
                .withStyle(ChatFormatting.AQUA), true);
        return came.size();
    }

    /** The block over the ground the maker looks at, or else a few steps before him. */
    private static BlockPos where(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getDirection() == Direction.DOWN ? hit.getBlockPos().below(2) : hit.getBlockPos().relative(hit.getDirection());
        }
        return BlockPos.containing(player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(3.0)));
    }

    /** Safe ground at the place or close by: up to three blocks up and eight down, then the columns round it. Null: none. */
    @Nullable
    private static Vec3 standing(ServerLevel level, Mob mob, BlockPos at) {
        for (int ring = 0; ring <= 3; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    for (int dy = 3; dy >= -8; dy--) {
                        BlockPos feet = at.offset(dx, dy, dz);
                        Vec3 spot = Vec3.atBottomCenterOf(feet);
                        if (SpaceRealms.safe(level, feet) && level.noCollision(mob.getType().getDimensions().makeBoundingBox(spot))) {
                            return spot;
                        }
                    }
                }
            }
        }
        return null;
    }

    static int sendAway(ServerPlayer player) {
        List<Mob> gone = near(player);
        for (Mob mob : gone) {
            player.serverLevel().sendParticles(new EnergyParticleOptions(UniverseTravel.chaosColor(player), 1.2F), mob.getX(),
                    mob.getY() + 1.0, mob.getZ(), 12, 0.3, 0.6, 0.3, 0.05);
            mob.discard();
        }
        player.displayClientMessage(Component.translatable("message.enhanced.made_universe.sent_away", gone.size())
                .withStyle(ChatFormatting.AQUA), true);
        return gone.size();
    }
}
