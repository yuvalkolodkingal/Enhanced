package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ProjectileImpactEvent;
import com.kolodkingal.enhanced.platform.event.ServerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;

/**
 * The Fantastic Four's game-bus events (3.26): Mister Fantastic's rubber body and his ball (the blows and shots that go
 * back), and the server's tick of what lives outside a player (the Torch's walls of fire, Sue's grabs and hurled fields,
 * the rocket and the city of Earth-828).
 */
@Subscriber
public final class FantasticEvents {
    private FantasticEvents() {
    }

    /** Reed's rubber and his ball. */
    @Subscribe(priority = Priority.LOW)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // 3.26.3: Sue's force shield takes the blows from outside meant for those inside it
        if (SueShield.absorbs(event.getEntity(), event.getSource(), event.getAmount())) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PowerData data = Powers.get(player);
        if (!data.has(HeroAbility.REED_RUBBER) && !data.is(Live.REED_BALL)) {
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || event.getSource().getEntity() == player) {
            return;
        }
        if (data.is(Live.REED_BALL) && ReedAbilities.physical(event.getSource()) && ReedAbilities.bounce(player, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
            return;
        }
        if (data.has(HeroAbility.REED_RUBBER)) {
            float left = ReedAbilities.rubber(event.getSource(), event.getAmount());
            if (left <= 0.0F) {
                event.setCanceled(true);
            } else {
                event.setAmount(left);
            }
        }
    }

    /** A shot that strikes Reed in his ball flies back to whoever sent it. */
    @Subscribe
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() == player || !ReedAbilities.balled(player) || !ReedAbilities.physicalShot(projectile)) {
            return;
        }
        ReedAbilities.reflect(player, projectile);
        event.setCanceled(true);
    }

    @Subscribe
    public static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        TorchAbilities.serverTick(now);
        ReedAbilities.serverTick();
        SueAbilities.serverTick(event.getServer());
        com.kolodkingal.enhanced.fantastic.world.FantasticWorld.serverTick(event.getServer());
        // (3.29) Latveria's people live by the same tick (no listener of its own).
        com.kolodkingal.enhanced.latveria.LatveriaWorld.serverTick(event.getServer());
    }

    /** 3.26.1 (Yuval): no monsters in Earth-828's city (they came out in the dark of the towers). 3.29: nor in Latveria. */
    @Subscribe
    public static void onSpawnPlacement(com.kolodkingal.enhanced.platform.event.MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && (level.dimension() == com.kolodkingal.enhanced.multiverse.Multiverse.FANTASTIC_KEY
                || level.dimension() == com.kolodkingal.enhanced.latveria.Latveria.KEY)
                && event.getEntityType().getCategory() == net.minecraft.world.entity.MobCategory.MONSTER) {
            event.setResult(com.kolodkingal.enhanced.platform.event.MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    /** 3.26.2 (Yuval): a right-click gets into one of the plaza's cars to fly (the first one in drives). */
    @Subscribe
    public static void onInteractEntity(com.kolodkingal.enhanced.platform.event.PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity car) || !car.parked()
                || event.getEntity().isShiftKeyDown() || event.getEntity().isPassenger()
                || car.getPassengers().size() >= com.kolodkingal.enhanced.fantastic.world.FlyingCarEntity.SEATS) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            player.startRiding(car);
        }
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }
}
