package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.event.ExplosionKnockbackEvent;
import com.kolodkingal.enhanced.platform.event.LivingDamageEvent;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.MobEffectEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.ServerTickEvent;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The Sentry's body in a fight (3.37): guns and bombs do nothing to him, a weapon that strikes him wears out seven times as
 * fast, his own blows land even on who has phased out of reach, and the powers of a mind hurt him three times as much.
 */
@Subscriber
public final class SentryEvents {
    /** How many times harder a mind's power hits him, and how many times longer a telepath holds him. */
    public static final int MIND_WEAKNESS = 3;
    /** How many times faster a weapon wears out on him. */
    public static final int WEAPON_WEAR = 7;
    /** Those a telepath's hold has just brought back from the Void: let go at the end of the tick. */
    private static final List<ServerPlayer> CALMED = new ArrayList<>();

    @Subscribe(priority = Priority.HIGH)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        PowerData data = Powers.get(player);
        if (source.is(ModDamageTypes.MIND_BLAST) && SentryVoid.calm(source.getEntity(), player)) {
            event.setCanceled(true); // (3.40: a telepath's blast finds him in there, and wakes him)
            return;
        }
        if (data.isVoid() && SentryVoid.coming(data)) {
            event.setCanceled(true); // (3.40: while it comes over him nothing hurts him)
            return;
        }
        if (data.fullPotential() && source.is(DamageTypeTags.IS_FIRE)) {
            event.setCanceled(true); // (3.44: no fire, no lava)
            return;
        }
        if (ofTheMind(source)) {
            if (data.has(HeroAbility.SENTRY_VOID)) {
                event.setAmount(event.getAmount() * MIND_WEAKNESS);
            }
            return;
        }
        if (data.has(HeroAbility.SENTRY_BULLETPROOF) && (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(ModTags.BULLETS))) {
            event.setCanceled(true);
            bounced(player);
            return;
        }
        if (source.is(DamageTypeTags.IS_FALL) && SentryAbilities.landsSoftly(player) || SentryAbilities.swings(player, source.getEntity())
                || data.isVoid() && SentryVoid.slips(player, source)) {
            event.setCanceled(true);
        } else if (data.fullPotential()) {
            event.setAmount(event.getAmount() * SentryPotential.TAKES); // (3.44)
        }
    }

    /** (3.40) A blow that would leave him with less than a heart and a half leaves him that, and the Void takes him. */
    @Subscribe(priority = Priority.LOW)
    public static void onHarm(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            float shield = player.getAbsorptionAmount();
            float loss = event.getNewDamage() - shield;
            float spared = loss <= 0.0F ? loss : SentryVoid.spared(player, Powers.get(player), loss);
            if (spared != loss) {
                event.setNewDamage(shield + spared);
            }
        }
    }

    /** (3.40) A telepath who holds the Void still reaches the Sentry in it. */
    @Subscribe
    public static void onHeld(MobEffectEvent.Added event) {
        if (event.getEffectInstance().is(ModEffects.SPELLBOUND) && event.getEffectSource() != null
                && SentryVoid.calm(event.getEffectSource(), event.getEntity())) {
            CALMED.add((ServerPlayer) event.getEntity());
        }
    }

    /** (3.40) The shadows round the Void spread, and lift; and who was brought back is held no longer. */
    @Subscribe
    public static void onServerTick(ServerTickEvent.Post event) {
        SentryShadows.tick(event.getServer());
        CALMED.forEach(p -> p.removeEffect(ModEffects.SPELLBOUND));
        CALMED.clear();
    }

    /** A bomb does not throw him either. */
    @Subscribe
    public static void onBlast(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof Player player && Powers.get(player).has(HeroAbility.SENTRY_BULLETPROOF)) {
            event.setKnockbackVelocity(Vec3.ZERO);
        }
    }

    /** A weapon struck him: it takes the wear of seven blows (the game itself takes the first off a player's). */
    @Subscribe
    public static void onStruck(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || attacker == player || event.getSource().getDirectEntity() != attacker || !event.getSource().is(ModTags.MELEE_BLOWS)
                || !Powers.get(player).has(HeroAbility.SENTRY_BREAKER)) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty() || !weapon.isDamageableItem()) {
            return;
        }
        weapon.hurtAndBreak(wearOf(weapon) * (attacker instanceof Player ? WEAPON_WEAR - 1 : WEAPON_WEAR), attacker, EquipmentSlot.MAINHAND);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.1, player.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.7F);
    }

    /** What the game takes off this weapon for one blow: a tool that is no weapon wears twice as fast as one that is. */
    static int wearOf(ItemStack weapon) {
        return weapon.is(ItemTags.AXES) || weapon.is(ItemTags.PICKAXES) || weapon.is(ItemTags.SHOVELS) || weapon.is(ItemTags.HOES) ? 2 : 1;
    }

    /** Whether the hit is the power of a mind: telepathy, telekinesis, the Scarlet Witch's and the Phoenix's. */
    public static boolean ofTheMind(DamageSource source) {
        return source.is(ModTags.MIND_POWER) || source.is(ModDamageTypes.MIND_BLAST);
    }

    /** Whether the blow lands even on a phased Vision: it is the Sentry's. */
    public static boolean reachesPhased(DamageSource source) {
        return source.getEntity() instanceof Player player && Powers.get(player).has(HeroAbility.SENTRY_REACH);
    }

    private static void bounced(ServerPlayer player) {
        player.serverLevel().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.1, player.getZ(), 6, 0.3, 0.4, 0.3, 0.25);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.25F, 1.9F);
    }

    private SentryEvents() {
    }
}
