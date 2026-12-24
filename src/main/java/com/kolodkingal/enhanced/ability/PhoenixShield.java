package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.config.PhoenixConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.PhoenixShieldPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * (3.19.2) Jean Grey's force field, on Sneak + G: a sphere of the Phoenix's fire round her, for defence. While it is up the
 * projectiles that come at her are thrown back and the hostile creatures that come too close are pushed out. It costs a
 * little hunger while it stands. The clients draw it from {@link Live#PHOENIX_SHIELD}.
 *
 * <p>(3.35.1, Yuval: it could not be beaten) It takes every blow in her place, but only as many as its strength ({@code
 * phoenix.shieldHealth}, 170): then it breaks, what is left of the last blow reaches her, and it cannot be raised again for
 * {@code phoenix.shieldCooldown} (20 seconds). Lowering a worn field starts the same cooldown, so that lowering and raising it
 * does not mend it; one that nothing touched may go down and up freely. As a body does, it takes no second blow within half a
 * second of the last unless that one is harder.
 */
public final class PhoenixShield {
    /** The radius of the field round the middle of her body. */
    public static final double RADIUS = 1.8;
    /** What throwing one projectile back takes of its strength (about a skeleton's arrow or a fireball). */
    public static final float SHOT_COST = 6.0F;
    /** How far out projectiles are caught, and how close a hostile may come. */
    private static final double CATCH = 4.0;
    private static final double PUSH = 2.6;
    private static final float EXHAUSTION_PER_TICK = 0.012F;
    /** Who raised her field (one whose mind is in another body wears hers without raising it). */
    private static final Set<UUID> UP = new HashSet<>();
    /** The fields that stand now. */
    private static final Map<UUID, Field> FIELDS = new HashMap<>();

    /** One field: its strength when raised, what is left of it, the last blow it took, and what her HUD was last told. */
    private static final class Field {
        final float max = PhoenixConfig.SHIELD_HEALTH.get().floatValue();
        float left = max;
        float lastBlow;
        int told = -1;
    }

    private PhoenixShield() {
    }

    public static boolean isUp(Entity e) {
        return e instanceof ServerPlayer && UP.contains(e.getUUID());
    }

    /** (3.19.3) Whether a field takes the blows to her: she raised it, or her mind is in another body (her own is guarded meanwhile). */
    public static boolean guarded(Entity e) {
        return e instanceof ServerPlayer && FIELDS.containsKey(e.getUUID());
    }

    /** What is left of her field's strength; 0 when none stands. */
    public static float left(Player player) {
        Field field = FIELDS.get(player.getUUID());
        return field == null ? 0.0F : field.left;
    }

    /** Sneak + G: the field goes up (unless it still recovers), or down. */
    public static void toggle(ServerPlayer player, PowerData data) {
        boolean on = !UP.contains(player.getUUID());
        long now = player.level().getGameTime();
        if (on && !data.isReady(HeroAbility.PHOENIX_FORCE_FIELD, now)) {
            long wait = data.cooldownUntil(data.slot(HeroAbility.PHOENIX_FORCE_FIELD)) - now;
            player.displayClientMessage(Component.translatable("message.enhanced.phoenix_shield.recharging", (wait + 19) / 20), true);
            return;
        }
        if (on) {
            UP.add(player.getUUID());
            FIELDS.computeIfAbsent(player.getUUID(), id -> new Field());
            data.set(Live.PHOENIX_SHIELD, true);
        } else {
            stop(player, data);
        }
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.phoenix_shield.on" : "message.enhanced.phoenix_shield.off"), true);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    /** Her tick: the field holds (projectiles back, hostiles out) and costs its hunger. */
    public static void tick(ServerPlayer player, PowerData data) {
        boolean linked = MindLink.isLinked(player) && PhoenixBody.is(data);
        if (linked && !guarded(player) && data.isReady(HeroAbility.PHOENIX_FORCE_FIELD, player.level().getGameTime())) {
            FIELDS.put(player.getUUID(), new Field());
        }
        if (guarded(player) && (!linked && !UP.contains(player.getUUID()) || !player.isAlive() || player.isSpectator())) {
            stop(player, data);
        }
        Field field = FIELDS.get(player.getUUID());
        data.set(Live.PHOENIX_SHIELD, field != null);
        if (field == null) {
            return;
        }
        int left = Mth.ceil(field.left);
        if (left != field.told) {
            field.told = left;
            Net.sendToPlayer(player, new PhoenixShieldPayload(left, Mth.ceil(field.max)));
        }
        player.causeFoodExhaustion(EXHAUSTION_PER_TICK);
        ServerLevel level = player.serverLevel();
        Vec3 centre = player.position().add(0, player.getBbHeight() * 0.5, 0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(CATCH),
                p -> p.getOwner() != player && p.isAlive())) {
            Vec3 motion = shot.getDeltaMovement();
            Vec3 toHer = centre.subtract(shot.position());
            if (motion.lengthSqr() < 1.0E-4 || motion.dot(toHer) <= 0.0) {
                continue; // already going away
            }
            shot.setDeltaMovement(motion.scale(-0.6));
            shot.hurtMarked = true;
            level.sendParticles(new EnergyParticleOptions(PhoenixAbilities.TK_GLOW, 1.0F), shot.getX(), shot.getY(), shot.getZ(),
                    4, 0.1, 0.1, 0.1, 0.02);
            if (wear(player, data, field, SHOT_COST) > 0.0F || !guarded(player)) {
                return; // (it broke)
            }
        }
        if (player.tickCount % 4 == 0) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(PUSH),
                    e -> e != player && e.isAlive() && pushes(player, e))) {
                Vec3 away = e.position().subtract(player.position());
                Vec3 flat = new Vec3(away.x, 0, away.z);
                if (flat.lengthSqr() < 1.0E-4) {
                    flat = new Vec3(1, 0, 0);
                }
                flat = flat.normalize();
                e.push(flat.x * 0.6, 0.15, flat.z * 0.6);
                e.hurtMarked = true;
            }
        }
    }

    /** Who the field pushes out: hostile creatures, and creatures after her, never hers, nor a boss. */
    private static boolean pushes(ServerPlayer player, LivingEntity e) {
        if (PhoenixAbilities.isHers(player, e) || e.getType().is(ModTags.BOSSES) || e.getType().is(ModTags.PIN_IMMUNE)) {
            return false;
        }
        if (e instanceof Player) {
            return false; // other players walk up to her freely; their blows are still cut
        }
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == player;
    }

    /** What of a blow gets through the field: nothing while it holds (the whole blow if it is down or the blow cannot be stopped). */
    public static float filter(LivingEntity target, DamageSource source, float amount) {
        if (!(target instanceof ServerPlayer player) || amount <= 0.0F) {
            return amount;
        }
        Field field = FIELDS.get(player.getUUID());
        if (field == null) {
            return amount;
        }
        // (a fall, drowning, hunger, a wall she is stuck in, or what nothing stops: those are not blows from outside)
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.IN_WALL)) {
            if (field.lastBlow > 0.0F) {
                field.lastBlow = 0.0F;
                player.invulnerableTime = 0; // (the half second was the field's, not hers)
            }
            return amount;
        }
        // Half a second after a blow only what is harder than it counts, as on a body: a slime that touches her every tick
        // strikes twice a second, not twenty times.
        boolean again = field.lastBlow > 0.0F && player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN);
        float blow = again ? amount - field.lastBlow : amount;
        if (blow <= 0.0F) {
            return 0.0F;
        }
        field.lastBlow = amount;
        if (!again) {
            player.invulnerableTime = 20;
        }
        player.serverLevel().sendParticles(new EnergyParticleOptions(PhoenixAbilities.TK_GLOW, 1.2F), player.getX(),
                player.getY() + player.getBbHeight() * 0.5, player.getZ(), 8, 0.6, 0.6, 0.6, 0.05);
        float rest = wear(player, Powers.get(player), field, blow);
        if (rest > 0.0F) {
            player.invulnerableTime = 0; // (what is left of the blow lands)
        }
        return rest;
    }

    /** Takes {@code amount} off her field's strength and breaks it when nothing is left. Returns what it could not take. */
    private static float wear(ServerPlayer player, PowerData data, Field field, float amount) {
        field.left -= amount;
        if (field.left > 0.0F) {
            return 0.0F;
        }
        float rest = -field.left;
        field.left = 0.0F;
        stop(player, data);
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + player.getBbHeight() * 0.5, player.getZ(),
                60, RADIUS * 0.5, RADIUS * 0.5, RADIUS * 0.5, 0.15);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.phoenix_shield.broken"), true);
        return rest;
    }

    /** The field ends, whatever ends it. One that was worn at all must recover before the next. */
    public static void stop(ServerPlayer player, PowerData data) {
        UP.remove(player.getUUID());
        Field field = FIELDS.remove(player.getUUID());
        if (field != null && field.left < field.max) {
            data.startCooldown(HeroAbility.PHOENIX_FORCE_FIELD, player.level().getGameTime(), PhoenixConfig.SHIELD_COOLDOWN.get());
        }
        data.set(Live.PHOENIX_SHIELD, false);
    }

    public static void clear() {
        UP.clear();
        FIELDS.clear();
    }
}
