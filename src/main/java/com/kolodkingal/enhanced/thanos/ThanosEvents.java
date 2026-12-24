package com.kolodkingal.enhanced.thanos;

import com.kolodkingal.enhanced.ability.ThanosAbilities;
import com.kolodkingal.enhanced.config.ThanosConfig;
import com.kolodkingal.enhanced.platform.event.AttackEntityEvent;
import com.kolodkingal.enhanced.platform.event.FMLCommonSetupEvent;
import com.kolodkingal.enhanced.platform.event.LivingDamageEvent;
import com.kolodkingal.enhanced.platform.event.LivingEntityUseItemEvent;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.MobEffectEvent;
import com.kolodkingal.enhanced.platform.event.PlayerInteractEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ProjectileImpactEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

/**
 * The Thanos lane's own events: it registers the fight and the summoning when the mod loads, and gives the three
 * effects of the stones their rules. A petrified creature takes only part of the damage and can neither attack nor use
 * anything; a creature in the Soul World is hurt by nothing; and the three effects do not take on the creatures that
 * are immune to being held ({@code enhanced:spellbound_immune}: the bosses). For the hero it listens to the two things
 * his tick cannot see: the damage he takes (the Titan healing factor waits, a hard blow tears the Soul Drain's chain)
 * and the projectile that is too fast for the Reality Veil's tick.
 */
@Subscriber
public final class ThanosEvents {

    @Subscribe
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ThanosSummon::register);
    }

    /**
     * The damage a creature of the stones takes: nothing at all in the Soul World (unless it cannot be stopped), and in
     * stone only {@code petrifyDamageFactor} of it. Late, so that every defence has already had its say.
     */
    @Subscribe(priority = Priority.LOW)
    public static void onStoneDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if (victim.hasEffect(ModEffects.SOULWORLD)) {
            event.setCanceled(true);
        } else if (victim.hasEffect(ModEffects.PETRIFIED)) {
            event.setAmount(event.getAmount() * ThanosConfig.PETRIFY_DAMAGE_FACTOR.get().floatValue());
        }
    }

    /** Thanos the hero was hurt: his healing factor waits a while, and a hard enough blow tears a chain. */
    @Subscribe
    public static void onHeroHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Powers.get(player).acts(Power.THANOS)) {
            ThanosAbilities.hurt(player, event.getNewDamage());
        }
    }

    /** A projectile about to hit Thanos while the Reality Veil is drawn is a bubble that pops instead. */
    @Subscribe(priority = Priority.HIGH)
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!event.getProjectile().level().isClientSide() && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof ServerPlayer player && ThanosAbilities.veilTakes(player, event.getProjectile())) {
            event.setCanceled(true);
        }
    }

    /** Stone and time do not take on what cannot be held. */
    @Subscribe(priority = Priority.HIGH)
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        if (!entity.getType().is(ModTags.SPELLBOUND_IMMUNE)) {
            return;
        }
        if (event.getEffectInstance().is(ModEffects.PETRIFIED) || event.getEffectInstance().is(ModEffects.TIME_LOCKED)
                || event.getEffectInstance().is(ModEffects.SOULWORLD)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Whether the stones hold the creature still: it cannot strike or use anything. */
    private static boolean held(LivingEntity entity) {
        return entity.hasEffect(ModEffects.PETRIFIED) || entity.hasEffect(ModEffects.SOULWORLD)
                || entity.hasEffect(ModEffects.FROZEN) // (3.21: and Iceman's ice)
                || entity.hasEffect(ModEffects.RING_BOUND); // (3.36: and Shang-Chi's Ten Rings)
    }

    @Subscribe
    public static void onAttack(AttackEntityEvent event) {
        if (held(event.getEntity())) {
            event.setCanceled(true);
            // (3.21.2) a hero with superpowers frozen in Iceman's ice strikes at the ice instead
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player && player.hasEffect(ModEffects.FROZEN)
                    && com.kolodkingal.enhanced.iceman.FrozenHold.powered(player)) {
                com.kolodkingal.enhanced.iceman.FrozenHold.strike(player, com.kolodkingal.enhanced.config.IcemanConfig.FREEZE_BREAK_HIT.get().floatValue());
            }
        }
    }

    @Subscribe
    public static void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (held(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @Subscribe
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (held(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @Subscribe
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (held(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @Subscribe
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (held(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @Subscribe
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (held(event.getEntity())) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    private ThanosEvents() {
    }
}
