package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.platform.event.EntityJoinLevelEvent;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ProjectileImpactEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The staff's side of Gambit's fights (3.31): held up it turns what flies at him from the front and cuts a blow to
 * {@link GambitStaff#GUARD_KEEPS} of it (charged: stops it, and its energy throws the attacker back); a charged blow is
 * stronger and hurls. And the staff never lies in the world: dropped, it is gone.
 */
@Subscriber
public final class GambitEvents {

    @Subscribe
    public static void onProjectile(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() == player || !GambitStaff.guards(player, projectile.position().subtract(projectile.getDeltaMovement()))) {
            return;
        }
        event.setCanceled(true);
        Vec3 look = player.getLookAngle();
        double speed = Math.max(1.0, projectile.getDeltaMovement().length());
        projectile.setPos(player.getEyePosition().add(look.scale(1.3)).subtract(0.0, projectile.getBbHeight() * 0.5, 0.0));
        projectile.setDeltaMovement(look.scale(speed));
        if (projectile instanceof AbstractHurtingProjectile hurting) {
            hurting.accelerationPower = Math.max(hurting.accelerationPower, 0.1);
        }
        projectile.setOwner(player);
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        parried(player);
    }

    @Subscribe
    public static void onGuarded(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity direct = source.getDirectEntity();
        if (direct == null || source.is(DamageTypeTags.BYPASSES_ARMOR)
                || !GambitStaff.guards(player, direct.position().add(0.0, direct.getBbHeight() * 0.5, 0.0))) {
            return;
        }
        parried(player);
        if (!GambitStaff.isCharged(player.getUseItem())) {
            event.setAmount(event.getAmount() * GambitStaff.GUARD_KEEPS);
            return;
        }
        event.setCanceled(true);
        if (direct instanceof LivingEntity attacker && attacker.distanceTo(player) < 6.0F) {
            StonePowers.shove(attacker, player.position(), 1.1, 0.35, player);
            burst(player.serverLevel(), attacker.getBoundingBox().getCenter(), 14);
        }
    }

    /** The charged staff's blow. (LOW: after what others make of the damage.) */
    @Subscribe(priority = Priority.LOW)
    public static void onBlow(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
                || !source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || !GambitStaff.isCharged(player.getMainHandItem())) {
            return;
        }
        LivingEntity target = event.getEntity();
        float swing = player.getAttackStrengthScale(0.5F);
        event.setAmount(event.getAmount() + GambitStaff.CHARGED_BLOW * swing);
        if (swing > 0.8F) {
            StonePowers.shove(target, player.position(), 0.9, 0.3, player);
            Vec3 at = target.getBoundingBox().getCenter();
            burst(player.serverLevel(), at, 22);
            player.level().playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.8F);
        }
    }

    @Subscribe
    public static void onDropped(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity item && GambitStaff.isStaff(item.getItem())) {
            event.setCanceled(true);
        }
    }

    private static void parried(ServerPlayer player) {
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.9));
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.2);
        if (GambitStaff.isCharged(player.getUseItem())) {
            burst(level, at, 10);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.8F);
    }

    private static void burst(ServerLevel level, Vec3 at, int motes) {
        level.sendParticles(new EnergyParticleOptions(GambitBlast.PINK, 1.0F), at.x, at.y, at.z, motes, 0.25, 0.3, 0.25, 0.12);
        level.sendParticles(new EnergyParticleOptions(GambitBlast.WHITE, 0.8F), at.x, at.y, at.z, motes / 3, 0.15, 0.2, 0.15, 0.08);
    }

    private GambitEvents() {
    }
}
