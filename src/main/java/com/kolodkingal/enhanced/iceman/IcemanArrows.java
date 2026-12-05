package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.mixin.AbstractArrowAccessor;
import com.kolodkingal.enhanced.network.IcemanFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Iceman's ice arrows (3.21.1). Every arrow he shoots from his ice bow is made of ice (Yuval): a shard of clear ice in flight
 * with snow behind it, it hits {@code arrowDamage} times as hard as the arrow would and freezes what it hits ({@code
 * IcemanEvents.onIceWeaponHit}), and it can't be picked up: once it sticks it melts away. His ice arrows he makes on his
 * ice weapons screen, 64 at a time; anyone else shooting the ice bow needs arrows of his own, and they stay arrows.
 */
public final class IcemanArrows {
    /** The tag an ice arrow carries (it is kept with the arrow when the world is saved). */
    public static final String TAG = "enhanced_ice_arrow";
    /** How long a stuck ice arrow stays before it melts (ticks). */
    public static final int MELT_TICKS = 30;
    /** How long an ice arrow lasts at most (ticks). */
    public static final int LIFE_TICKS = 400;

    private static final class Shot {
        final AbstractArrow arrow;
        boolean told;
        int stuck;

        Shot(AbstractArrow arrow) {
            this.arrow = arrow;
        }
    }

    private static final Map<UUID, List<Shot>> SHOTS = new HashMap<>();

    private IcemanArrows() {
    }

    /** Whether this arrow is one of Iceman's ice arrows. */
    public static boolean isIce(AbstractArrow arrow) {
        return arrow.getTags().contains(TAG);
    }

    /** An arrow has just been shot by this player: if he is Iceman with his ice bow, it is ice. */
    static void onShot(ServerPlayer owner, AbstractArrow arrow) {
        if (Powers.get(owner).power() != Power.ICEMAN || arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident
                || !(owner.getMainHandItem().is(ModItems.ICE_BOW.get()) || owner.getOffhandItem().is(ModItems.ICE_BOW.get()))) {
            return;
        }
        arrow.addTag(TAG);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.clearFire();
        SHOTS.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>()).add(new Shot(arrow));
        owner.serverLevel().playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                1.0F, 1.6F);
    }

    /** His ice arrows: shown as ice to everyone near (from their first tick, once the clients have them), and melted. */
    static void tick(ServerPlayer owner) {
        List<Shot> shots = SHOTS.get(owner.getUUID());
        if (shots == null) {
            return;
        }
        for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            AbstractArrow arrow = s.arrow;
            if (arrow.isRemoved() || !(arrow.level() instanceof ServerLevel level)) {
                it.remove();
                continue;
            }
            if (!s.told && arrow.tickCount >= 1) {
                s.told = true;
                Net.sendToPlayersNear(level, null, arrow.getX(), arrow.getY(), arrow.getZ(), 128,
                        new IcemanFxPayload(IcemanFxPayload.ARROW, arrow.getId(), arrow.position(), arrow.position(), LIFE_TICKS, 0));
            }
            if (((AbstractArrowAccessor) arrow).enhanced$isInGround()) {
                s.stuck++;
            }
            if (s.stuck >= MELT_TICKS || arrow.tickCount >= LIFE_TICKS) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), arrow.getX(), arrow.getY(),
                        arrow.getZ(), 6, 0.1, 0.1, 0.1, 0.0);
                arrow.discard();
                it.remove();
            }
        }
        if (shots.isEmpty()) {
            SHOTS.remove(owner.getUUID());
        }
    }

    static void forget(UUID owner) {
        SHOTS.remove(owner);
    }

    static void clear() {
        SHOTS.clear();
    }
}
