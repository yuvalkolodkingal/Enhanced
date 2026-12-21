package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.platform.event.LivingIncomingDamageEvent;
import com.kolodkingal.enhanced.platform.event.MobEffectEvent;
import com.kolodkingal.enhanced.platform.event.Priority;
import com.kolodkingal.enhanced.platform.event.Subscribe;
import com.kolodkingal.enhanced.platform.event.Subscriber;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Doctor Doom's game-bus events (3.29): his court spares its own, his dome and his one-way shield stop what comes at
 * them, every power used on him is remembered for his Power Absorption, and his blade's blows are its slashes.
 */
@Subscriber
public final class DoomEvents {
    private DoomEvents() {
    }

    /** The guards: his court, his dome, his shield; and the powers used on him. */
    @Subscribe(priority = Priority.HIGH)
    public static void onIncomingGuard(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity by = source.getEntity();
        // A witch is never hurt by her master nor by her sisters, and hurts neither.
        if (by instanceof LivingEntity attacker && attacker != victim && DoomMagic.sameCourt(attacker, victim)) {
            event.setCanceled(true);
            return;
        }
        ServerPlayer doom = DoomAbilities.doom(victim);
        if (doom != null && by instanceof ServerPlayer attacker) {
            DoomAbilities.seen(doom, attacker);
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || by == null && source.getDirectEntity() == null) {
            return;
        }
        Vec3 from = from(source);
        if (from == null) {
            return;
        }
        // The dome: nothing from outside it reaches anyone inside it.
        Vec3 middle = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        for (DoomSpellEntity dome : DoomSpellEntity.domes(level)) {
            if (dome.inside(middle) && !dome.inside(from)) {
                Vec3 at = dome.position().add(from.subtract(dome.position()).normalize().scale(dome.radius()));
                DoomMagic.fx(level, dome.casterId(), DoomFxPayload.SHIELD_HIT, at, dome.position(), 0, dome.tint());
                if (source.getDirectEntity() instanceof Projectile projectile) {
                    projectile.discard();
                }
                event.setCanceled(true);
                dome.hurtDome(event.getAmount()); // (3.29.3) the dome takes the blow (100 health)
                return;
            }
        }
        // The one-way shield: what comes at him from where he looks.
        if (doom != null && DoomAbilities.shieldUp(doom) && DoomAbilities.facing(doom, from)) {
            PowerData data = Powers.get(doom);
            Vec3 look = doom.getLookAngle();
            DoomAbilities.shieldTakes(doom, data, event.getAmount(), doom.getEyePosition().add(look.scale(1.4)));
            if (source.getDirectEntity() instanceof Projectile projectile) {
                projectile.discard();
            }
            event.setCanceled(true);
        }
    }

    /** His blade: his blow is a slash of the magic blade, which sweeps whatever else stands in its arc. */
    @Subscribe(priority = Priority.LOW)
    public static void onBladeBlow(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || source.getDirectEntity() != player
                || !source.is(DamageTypes.PLAYER_ATTACK) || !DoomAbilities.bladeOn(player)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        ServerLevel level = player.serverLevel();
        float boost = DoomAbilities.boost(player);
        event.setAmount(event.getAmount() + DoomAbilities.BLADE_BONUS * boost);
        Vec3 look = player.getLookAngle();
        DoomMagic.slashFx(level, player, look);
        float sweep = (event.getAmount()) * DoomAbilities.BLADE_SWEEP;
        Vec3 eye = player.getEyePosition();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(DoomMagic.SLASH_REACH),
                e -> e != player && e != victim && e.isAlive())) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            if (to.length() <= DoomMagic.SLASH_REACH + e.getBbWidth() * 0.5 && to.normalize().dot(look) >= DoomMagic.SLASH_ARC
                    && DoomMagic.mayHurt(player, e, false)) {
                StonePowers.hurt(level, player, e, ModDamageTypes.HERO_MAGIC, sweep, player);
            }
        }
    }

    /** A power that lays an effect on him (Professor X's freeze, a spell) is a power used on him. */
    @Subscribe
    public static void onEffectAdded(MobEffectEvent.Added event) {
        ServerPlayer doom = DoomAbilities.doom(event.getEntity());
        if (doom != null && event.getEffectSource() instanceof ServerPlayer attacker && attacker != doom) {
            DoomAbilities.seen(doom, attacker);
        }
    }

    /** Where a blow comes from: its shot, or whoever struck. */
    @Nullable
    private static Vec3 from(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct != null) {
            return direct.position().add(0, direct.getBbHeight() * 0.5, 0);
        }
        Entity by = source.getEntity();
        if (by != null) {
            return by.position().add(0, by.getBbHeight() * 0.5, 0);
        }
        return source.getSourcePosition();
    }
}
