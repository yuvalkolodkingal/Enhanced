package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.platform.Platform;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * (3.32.1, Yuval) What stops the fire of the Human Torches (Johnny Storm's and Jim Hammond's): a shield does, whoever holds
 * it. A shield held up towards the fire ends the stream and keeps its holder from burning; every dome and wall of {@link
 * Shelters} keeps it from whoever is behind it; and a blow any other defence stopped sets nobody alight.
 */
public final class FireStops {
    /** How far round a raised shield's holder the middle of the stream is caught. */
    private static final double SHIELD_REACH = 0.3;

    private FireStops() {
    }

    /** Whether {@code target} holds a shield up towards {@code from} (what vanilla's shield covers: the half before him). */
    public static boolean heldUp(Entity target, Vec3 from) {
        if (!(target instanceof LivingEntity living) || !living.isBlocking() && !seenBlocking(living)) {
            return false;
        }
        float yaw = living.getYHeadRot() * net.minecraft.util.Mth.DEG_TO_RAD;
        Vec3 to = from.subtract(living.position());
        return to.x * -net.minecraft.util.Mth.sin(yaw) + to.z * net.minecraft.util.Mth.cos(yaw) > 1.0E-6;
    }

    /**
     * Client: whether he is seen with a shield up. One who had it up before he came into view is told of late: this client
     * does not know what he uses, only that he uses what is in that hand.
     */
    private static boolean seenBlocking(LivingEntity living) {
        return living.level().isClientSide() && living.isUsingItem() && living.getUseItem().isEmpty()
                && Platform.get().hooks().isShield(living.getItemInHand(living.getUsedItemHand()));
    }

    /** Where a stream of fire from {@code from} to {@code to} meets the first shield held up against it, or {@code to}. Both sides. */
    public static Vec3 heldEnd(Player torch, Vec3 from, Vec3 to) {
        Vec3 end = to;
        double best = from.distanceToSqr(to);
        for (LivingEntity e : torch.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0),
                e -> e != torch && e.isAlive() && !e.isSpectator() && heldUp(e, from))) {
            Optional<Vec3> hit = e.getBoundingBox().inflate(SHIELD_REACH).clip(from, to);
            if (hit.isPresent() && hit.get().distanceToSqr(from) < best) {
                best = hit.get().distanceToSqr(from);
                end = hit.get();
            }
        }
        return end;
    }

    /** Where the held stream of fire is seen to end: at a block, a wall or a dome, or a shield held up (the client's). */
    public static Vec3 streamEnd(Player torch, double range, float partialTick) {
        return heldEnd(torch, torch.getEyePosition(partialTick), wallEnd(torch, range, partialTick));
    }

    /** Where one great shot (a charged beam) is seen to end: at a block, a wall or a dome. It goes on past a shield held up. */
    public static Vec3 wallEnd(Player player, double range, float partialTick) {
        Vec3 end = Raycasts.block(player, range, partialTick).getLocation();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(player.level(), player, player.getEyePosition(partialTick), end, partialTick);
        return wall != null ? wall.point() : end;
    }

    /**
     * Whether a dome or a wall stands between {@code from} and {@code target}. It pays {@code amount} for what it stops, once
     * for each wall in {@code paid} (one blast is one blow, however many it shelters).
     */
    public static boolean walled(ServerPlayer torch, Vec3 from, Entity target, float amount, Set<UUID> paid) {
        ServerLevel level = torch.serverLevel();
        WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, torch, from, Shelters.middle(target), 1.0F);
        if (wall == null) {
            return false;
        }
        if (paid.add(wall.id())) {
            WandaAbilities.pay(wall, torch, amount);
        }
        return true;
    }

    /** The fire strikes {@code target}: it is hurt, and burns only if the blow landed (no shield took it). Returns whether it did. */
    static boolean strike(ServerPlayer torch, Entity target, float damage, int burnSeconds) {
        boolean landed = target.hurt(ModDamageTypes.source(torch.serverLevel(), ModDamageTypes.SOLAR_BEAM, torch, torch), damage);
        burn(target, landed, burnSeconds);
        return landed;
    }

    /** Sets {@code target} alight if the blow landed (a thing that is not alive: always), but not through the Phoenix's force field. */
    public static void burn(Entity target, boolean landed, int seconds) {
        if ((landed || !(target instanceof LivingEntity)) && !PhoenixShield.guarded(target)) {
            BeamFire.ignite(target, seconds);
        }
    }

    /** Whether {@code target} stands behind a shield of its own, held or raised round it, against fire that lies at {@code from}. */
    public static boolean guarded(Entity target, Vec3 from) {
        return heldUp(target, from) || PhoenixShield.guarded(target)
                || target instanceof Player player && (WandaAbilities.hasShieldUp(player) || AgathaShield.isUp(player));
    }
}
