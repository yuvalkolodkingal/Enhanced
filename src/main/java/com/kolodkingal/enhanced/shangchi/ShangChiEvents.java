package com.kolodkingal.enhanced.shangchi;

import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ProjectileImpactEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Ten Rings in a fight (3.36): the spinning shield turns what flies at Shang-Chi from the front back where he looks and
 * lets no blow through from that side; and a blow of his bare fist with rings on the arm hits harder and throws far.
 */
@Subscriber
public final class ShangChiEvents {

    @Subscribe
    public static void onProjectile(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() == player
                || !ShangChiAbilities.guards(player, projectile.position().subtract(projectile.getDeltaMovement()))) {
            return;
        }
        event.setCanceled(true);
        Vec3 look = player.getLookAngle();
        double speed = Math.max(1.4, projectile.getDeltaMovement().length());
        projectile.setPos(player.getEyePosition().add(look.scale(1.8)).subtract(0.0, projectile.getBbHeight() * 0.5, 0.0));
        projectile.setDeltaMovement(look.scale(speed));
        if (projectile instanceof AbstractHurtingProjectile hurting) {
            hurting.accelerationPower = Math.max(hurting.accelerationPower, 0.1);
        }
        projectile.setOwner(player);
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        stopped(player);
    }

    @Subscribe
    public static void onGuarded(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Entity direct = source.getDirectEntity();
        Vec3 from = direct != null && direct != player ? direct.position().add(0.0, direct.getBbHeight() * 0.5, 0.0) : source.getSourcePosition();
        if (direct != player && ShangChiAbilities.guards(player, from)) {
            event.setCanceled(true);
            stopped(player);
        }
    }

    /** The ringed fist's blow. (LOW: after what others make of the damage.) */
    @Subscribe(priority = Priority.LOW)
    public static void onBlow(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
                || !source.is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }
        float more = ShangChiAbilities.punch(player, Powers.get(player));
        if (more <= 0.0F) {
            return;
        }
        float swing = player.getAttackStrengthScale(0.5F);
        event.setAmount(event.getAmount() + more * swing);
        if (swing > 0.8F) {
            ShangChiAbilities.punched(player, event.getEntity());
        }
    }

    private static void stopped(ServerPlayer player) {
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(1.3)).subtract(0.0, 0.3, 0.0);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.25);
        player.level().playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3F, 1.9F);
    }

    private ShangChiEvents() {
    }
}
