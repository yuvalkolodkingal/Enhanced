package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.config.IcemanConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.item.IceAxeItem;
import com.kolodkingal.enhanced.item.IceWeaponItem;
import com.kolodkingal.enhanced.platform.event.EntityJoinLevelEvent;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.ProjectileImpactEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModItems;
import com.kolodkingal.enhanced.custom.Shots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/**
 * Iceman's own game-bus events (3.21): the cold cannot hurt him and fire and blasts barely do (his cold row), the giant does
 * not choke in the walls he grows into, his shield and dome stop what comes at him, and his ice weapons chill: a blow of
 * one slows what it hits; his arrows from the ice bow are ice ({@link IcemanArrows}), hit harder and freeze; and fire melts
 * his crystal ice.
 */
@Subscriber
public final class IcemanEvents {

    /** His body, his giant and his shields (before the other defences). */
    @Subscribe(priority = Priority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        // (3.21.2) a hand frozen in his ice strikes nothing: no blow, no weapon
        if (event.getSource().getDirectEntity() instanceof LivingEntity striker && striker != event.getEntity()
                && striker.hasEffect(com.kolodkingal.enhanced.registry.ModEffects.FROZEN)) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PowerData data = Powers.get(player);
        DamageSource source = event.getSource();
        if (data.has(HeroAbility.ICEMAN_COLD)) {
            if (source.is(DamageTypeTags.IS_FREEZING)) {
                event.setCanceled(true);
                return;
            }
            if (source.is(DamageTypeTags.IS_FIRE)) {
                event.setAmount(event.getAmount() * IcemanConfig.HEAT_FACTOR.get().floatValue());
                if (player.getRemainingFireTicks() > 20) {
                    player.setRemainingFireTicks(20); // (he soaks the heat up)
                }
            }
            if (source.is(DamageTypeTags.IS_EXPLOSION)) {
                event.setAmount(event.getAmount() * IcemanConfig.BLAST_FACTOR.get().floatValue());
            }
        }
        if (IcemanAbilities.growth(player) > 0.0F && source.is(DamageTypes.IN_WALL)) {
            event.setCanceled(true);
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == player) {
            return;
        }
        boolean physical = source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
        Vec3 from = source.getSourcePosition();
        if (IcemanAbilities.shieldTakes(player, data, from, event.getAmount(), physical)) {
            if (source.getDirectEntity() instanceof LivingEntity attacker && attacker != player) {
                Shots.push(attacker, player.position(), 0.8, 0.2);
            }
            event.setCanceled(true);
        }
    }

    /** A blow of an ice weapon chills; an arrow of the ice bow freezes. (Late: what a defence stopped chills nothing.) */
    @Subscribe(priority = Priority.LOW)
    public static void onIceWeaponHit(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer attacker) || victim == attacker) {
            return;
        }
        if (source.getDirectEntity() == attacker && (attacker.getMainHandItem().getItem() instanceof IceWeaponItem
                || attacker.getMainHandItem().getItem() instanceof IceAxeItem)) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), attacker);
            victim.clearFire();
        } else if (source.getDirectEntity() instanceof AbstractArrow arrow && IcemanArrows.isIce(arrow)) {
            event.setAmount(event.getAmount() * IcemanConfig.ARROW_DAMAGE.get().floatValue());
            int freeze = IcemanConfig.ARROW_FREEZE_TICKS.get();
            if (freeze > 0) {
                IcemanAbilities.freeze(attacker, victim, freeze);
            }
        } else if (source.getDirectEntity() instanceof AbstractArrow
                && (attacker.getMainHandItem().is(ModItems.ICE_BOW.get()) || attacker.getOffhandItem().is(ModItems.ICE_BOW.get()))) {
            // (anyone else's arrow from an ice bow still chills)
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), attacker);
        }
    }

    /** An arrow Iceman shoots from his ice bow (or an ice arrow he shoots from any bow) is made of ice. */
    @Subscribe
    public static void onArrowJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && !event.loadedFromDisk() && event.getEntity() instanceof AbstractArrow arrow
                && arrow.getOwner() instanceof ServerPlayer owner) {
            IcemanArrows.onShot(owner, arrow);
        }
    }

    /** Fire melts his crystal ice: a fireball that strikes it shatters it (a ghast's, round where it strikes). */
    @Subscribe
    public static void onFireballImpact(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof net.minecraft.world.entity.projectile.Fireball fireball
                && fireball.level() instanceof net.minecraft.server.level.ServerLevel level
                && event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult hit) {
            int r = fireball instanceof net.minecraft.world.entity.projectile.LargeFireball ? 1 : 0;
            IceWorks.meltCrystal(level, hit.getBlockPos(), r);
        }
    }

    private IcemanEvents() {
    }
}
