package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.doom.DoomWitchEntity;
import com.kolodkingal.enhanced.latveria.Latveria;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The court's witches on the hero lane's entity (3.29): the ONE class of the court that touches {@code DoomWitchEntity}.
 * Rename this file to {@code CourtWitchesLive.java} once the entity is in the tree; {@link CourtWitches#get} finds it by
 * name. It uses exactly the entity's shared API: {@code setSuit}, {@code setOwner}, {@code setHostileTo},
 * {@code clearHostility} and (not needed here, they are placed one by one) {@code spawnTrio}.
 */
public final class CourtWitchesLive implements CourtWitches {
    /** The tag of a witch of the throne's court (and of no summoned one). */
    public static final String TAG = "enhanced_court_witch";

    private static List<DoomWitchEntity> all(ServerLevel level, LivingEntity doom) {
        return level.getEntitiesOfClass(DoomWitchEntity.class, new AABB(doom.blockPosition()).inflate(64.0),
                witch -> witch.isAlive() && witch.getTags().contains(TAG));
    }

    /** Where the witch of {@code suit} stands: the world's spots when Doom sits on the world's throne, else before him. */
    private static BlockPos spot(LivingEntity doom, int suit) {
        if (doom instanceof DoomBossEntity k && !k.seat().equals(Latveria.THRONE_SEAT)) {
            return k.seat().relative(k.facing(), 4).relative(k.facing().getClockWise(), (suit - 1) * 3);
        }
        return Latveria.WITCH_SPOTS[suit];
    }

    @Override
    public void ensure(ServerLevel level, LivingEntity doom) {
        List<DoomWitchEntity> have = all(level, doom);
        boolean[] suits = new boolean[3];
        for (DoomWitchEntity witch : have) {
            for (String tag : witch.getTags()) {
                if (tag.startsWith(TAG + "_")) {
                    suits[Math.floorMod(tag.charAt(tag.length() - 1) - '0', 3)] = true;
                }
            }
        }
        for (int suit = 0; suit < 3; suit++) {
            if (suits[suit]) {
                continue;
            }
            BlockPos at = spot(doom, suit);
            DoomWitchEntity witch = com.kolodkingal.enhanced.registry.ModEntities.DOOM_WITCH.get().create(level);
            if (witch == null) {
                continue;
            }
            float yaw = doom.getYRot();
            witch.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
            witch.setYHeadRot(yaw);
            witch.setYBodyRot(yaw);
            witch.setSuit(suit);
            witch.setOwner(doom);
            witch.addTag(TAG);
            witch.addTag(TAG + "_" + suit);
            witch.setPersistenceRequired();
            level.addFreshEntity(witch);
        }
    }

    @Override
    public void rouse(ServerLevel level, LivingEntity doom, @Nullable LivingEntity foe) {
        for (DoomWitchEntity witch : all(level, doom)) {
            if (foe == null) {
                witch.clearHostility();
            } else {
                witch.setHostileTo(foe.getUUID());
            }
        }
    }

    @Override
    public void calm(ServerLevel level, LivingEntity doom) {
        for (DoomWitchEntity witch : all(level, doom)) {
            witch.clearHostility();
            witch.setHealth(witch.getMaxHealth());
            for (int suit = 0; suit < 3; suit++) {
                if (witch.getTags().contains(TAG + "_" + suit)) {
                    BlockPos at = spot(doom, suit);
                    witch.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, doom.getYRot(), 0.0F);
                }
            }
        }
        ensure(level, doom);
    }

    @Override
    public void dismiss(ServerLevel level, LivingEntity doom) {
        for (DoomWitchEntity witch : all(level, doom)) {
            Court.smoke(level, witch.position().add(0.0, 1.0, 0.0), 30);
            witch.discard();
        }
    }

    @Override
    public boolean ofCourt(Entity entity) {
        return entity instanceof DoomWitchEntity && entity.getTags().contains(TAG);
    }

    @Override
    public int count(ServerLevel level, LivingEntity doom) {
        return all(level, doom).size();
    }
}
