package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Invisible Woman's force shield (3.26.3, Eilon): N raises a dome of force round where she stands. Whoever was in it
 * then is shielded with her: blows, shots and blasts from outside hit the shield (78 health) and not them. Nobody else
 * gets in: whoever comes to it is thrown back, a shot from outside stops at it. Sneak + N throws the one she looks at out
 * of it; N again lowers it. It breaks at 0 health, or when she leaves it.
 */
public final class SueShield {
    public static final float HEALTH = 78.0F;
    public static final double RADIUS = 5.0;
    /** The rest after it breaks (ticks); lowering it costs a short one. */
    static final int BREAK_COOLDOWN = 200;
    static final int LOWER_COOLDOWN = 20;
    /** What a stopped shot takes from it. */
    static final float SHOT_COST = 4.0F;

    static final class Shield {
        final UUID owner;
        final ResourceKey<Level> level;
        final Vec3 center;
        final Set<UUID> inside = new HashSet<>();
        float health = HEALTH;

        Shield(UUID owner, ResourceKey<Level> level, Vec3 center) {
            this.owner = owner;
            this.level = level;
            this.center = center;
        }

        boolean holds(Entity e) {
            return e.level().dimension() == level && e.position().add(0, e.getBbHeight() * 0.5, 0).distanceToSqr(center) <= RADIUS * RADIUS;
        }

        boolean holds(Vec3 at) {
            return at.distanceToSqr(center) <= RADIUS * RADIUS;
        }
    }

    private static final Map<UUID, Shield> SHIELDS = new HashMap<>();

    private SueShield() {
    }

    // ---- N and Sneak + N ----

    /** N: raises her shield, or lowers it. Returns whether it is up now. */
    public static boolean toggle(ServerPlayer player, PowerData data, long now) {
        if (SHIELDS.containsKey(player.getUUID())) {
            lower(player, data, LOWER_COOLDOWN, "message.enhanced.sue.shield.off");
            return false;
        }
        if (!data.has(HeroAbility.SUE_SHIELD) || !data.isReady(HeroAbility.SUE_SHIELD, now)) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Shield shield = new Shield(player.getUUID(), level.dimension(), player.position().add(0, 1.0, 0));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(shield.center, shield.center).inflate(RADIUS + 1),
                e -> e.isAlive() && !e.isSpectator() && shield.holds(e))) {
            shield.inside.add(e.getUUID());
        }
        shield.inside.add(player.getUUID());
        SHIELDS.put(player.getUUID(), shield);
        data.set(Live.SUE_SHIELD, true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.3F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.8F);
        send(player, shield, true);
        player.displayClientMessage(Component.translatable("message.enhanced.sue.shield.on", (int) HEALTH)
                .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** Sneak + N: throws the one she looks at, inside her shield, out of it. Returns whether someone was thrown. */
    public static boolean eject(ServerPlayer player) {
        Shield shield = SHIELDS.get(player.getUUID());
        if (shield == null) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestDot = 0.6;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(shield.center, shield.center).inflate(RADIUS + 1),
                e -> e != player && e.isAlive() && shield.holds(e))) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double dot = to.normalize().dot(look);
            if (dot > bestDot) {
                bestDot = dot;
                best = e;
            }
        }
        if (best == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.sue.shield.nobody").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        shield.inside.remove(best.getUUID());
        throwOut(shield, best, 1.6);
        level.playSound(null, best.getX(), best.getY(), best.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.9F);
        if (best instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.enhanced.sue.shield.out").withStyle(ChatFormatting.AQUA), true);
        }
        return true;
    }

    /** Whether {@code entity} is in Sue's shield (one shielded inside it), for the tests. */
    public static boolean shielded(Entity entity) {
        for (Shield s : SHIELDS.values()) {
            if (s.inside.contains(entity.getUUID()) && s.holds(entity)) {
                return true;
            }
        }
        return false;
    }

    /** The shield's health left, or -1 with none (the tests'). */
    public static float health(ServerPlayer sue) {
        Shield s = SHIELDS.get(sue.getUUID());
        return s == null ? -1 : s.health;
    }

    // ---- what it stops ----

    /**
     * A blow at {@code target}: when it is shielded and the blow comes from outside the dome (its attacker, its shot or
     * its blast), the shield takes it instead. Returns whether it did.
     */
    public static boolean absorbs(LivingEntity target, DamageSource source, float amount) {
        if (SHIELDS.isEmpty() || !(target.level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Vec3 from = source.getSourcePosition();
        if (from == null && source.getEntity() != null) {
            from = source.getEntity().position();
        }
        if (from == null) {
            return false;
        }
        for (Shield s : SHIELDS.values()) {
            if (s.level == level.dimension() && s.inside.contains(target.getUUID()) && s.holds(target) && !s.holds(from)) {
                hit(level, s, amount, from);
                return true;
            }
        }
        return false;
    }

    private static void hit(ServerLevel level, Shield s, float amount, Vec3 from) {
        s.health -= amount;
        Vec3 at = s.center.add(from.subtract(s.center).normalize().scale(RADIUS));
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, 1.4F);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner);
        if (owner == null) {
            return;
        }
        if (s.health <= 0) {
            lower(owner, Powers.get(owner), BREAK_COOLDOWN, "message.enhanced.sue.shield.broken");
            level.playSound(null, s.center.x, s.center.y, s.center.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
            level.sendParticles(ParticleTypes.END_ROD, s.center.x, s.center.y, s.center.z, 80, RADIUS * 0.5, RADIUS * 0.5, RADIUS * 0.5, 0.1);
        } else {
            send(owner, s, true);
            owner.displayClientMessage(Component.translatable("message.enhanced.sue.shield.hp", (int) Math.ceil(s.health), (int) HEALTH)
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }

    // ---- every tick ----

    public static void serverTick(MinecraftServer server) {
        if (SHIELDS.isEmpty()) {
            return;
        }
        Iterator<Shield> it = SHIELDS.values().iterator();
        while (it.hasNext()) {
            Shield s = it.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
            ServerLevel level = server.getLevel(s.level);
            if (owner == null || level == null || !owner.isAlive() || owner.level() != level || !s.holds(owner)
                    || !Powers.get(owner).has(HeroAbility.SUE_SHIELD)) {
                it.remove();
                if (owner != null) {
                    Powers.get(owner).set(Live.SUE_SHIELD, false);
                    send(owner, s, false);
                    Powers.get(owner).startCooldown(HeroAbility.SUE_SHIELD, owner.level().getGameTime(), LOWER_COOLDOWN);
                }
                continue;
            }
            AABB box = new AABB(s.center, s.center).inflate(RADIUS + 1);
            // whoever left it is no longer in it; whoever comes to it from outside is thrown back
            s.inside.removeIf(id -> {
                Entity e = level.getEntity(id);
                return e == null || !e.isAlive() || !s.holds(e);
            });
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.isSpectator() && !s.inside.contains(e.getUUID()) && s.holds(e))) {
                throwOut(s, e, 0.9);
            }
            // shots from outside stop at it
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box, p -> s.holds(p.position()))) {
                Entity by = shot.getOwner();
                if (by != null && s.inside.contains(by.getUUID())) {
                    continue;
                }
                Vec3 was = shot.position().subtract(shot.getDeltaMovement());
                if (s.holds(was)) {
                    continue; // (it was already in it)
                }
                shot.discard();
                hit(level, s, SHOT_COST, was);
                if (!SHIELDS.containsValue(s)) {
                    break;
                }
            }
            if (SHIELDS.containsValue(s) && owner.tickCount % 20 == 0) {
                send(owner, s, true);
            }
        }
    }

    /** Puts {@code e} just outside the dome and sends it off. */
    private static void throwOut(Shield s, LivingEntity e, double strength) {
        Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
        Vec3 out = mid.subtract(s.center);
        Vec3 flat = new Vec3(out.x, 0, out.z);
        Vec3 dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 edge = s.center.add(dir.scale(RADIUS + e.getBbWidth() * 0.5 + 0.4));
        e.teleportTo(edge.x, Math.max(e.getY(), s.center.y - 1.0), edge.z);
        e.setDeltaMovement(dir.scale(strength).add(0, 0.35, 0));
        e.hurtMarked = true;
    }

    private static void lower(ServerPlayer player, PowerData data, int cooldown, String message) {
        Shield s = SHIELDS.remove(player.getUUID());
        data.set(Live.SUE_SHIELD, false);
        if (s != null) {
            send(player, s, false);
        }
        data.startCooldown(HeroAbility.SUE_SHIELD, player.level().getGameTime(), cooldown);
        player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.AQUA), true);
    }

    private static void send(ServerPlayer owner, Shield s, boolean on) {
        FantasticFour.fx(owner, FantasticFxPayload.SHIELD, s.center, Vec3.ZERO, (int) Math.round(RADIUS * 10),
                on ? Math.max(1, (int) Math.ceil(s.health)) : 0);
    }

    static void end(ServerPlayer player) {
        Shield s = SHIELDS.remove(player.getUUID());
        if (s != null) {
            Powers.get(player).set(Live.SUE_SHIELD, false);
            send(player, s, false);
        }
    }

    static void clear() {
        SHIELDS.clear();
    }

    @Nullable
    static Shield of(ServerPlayer player) {
        return SHIELDS.get(player.getUUID());
    }
}
