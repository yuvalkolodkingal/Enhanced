package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModSounds;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Doctor Doom's dark magic (3.29) for ANY caster: the player who is Doctor Doom or one of his witches, and the Doom boss and
 * the witches of his throne room (LivingEntity casters). The hero's keys call these, and so does the boss's AI: one code,
 * one look. {@code tint} is the colour of the caster's magic: {@link #DOOM_GREEN} for Doom, a witch's suit colour for a
 * witch (her magic is still green and black, edged in her colour).
 *
 * <p>What flies and what stands is an entity of its own, which flies or stands by itself and is drawn by every client
 * where it really is: the orbs and the barrage's bolts are {@link DoomBoltEntity}, the rune circle, the dome and the
 * grip of the Magic Throw {@link DoomSpellEntity}. The moments between (the shock ring, the rot, a slash, a portal's flash)
 * go to the clients as {@link DoomFxPayload}. A mob caster needs nothing else: no hunger is paid here (the player's keys
 * pay it, {@code DoomAbilities}), and every target a mob caster may hurt is decided by {@link AreaTargets#mayHurt}, as it
 * is for a player.
 */
public final class DoomMagic {
    /** Doom's emerald, its pale core and the black heart of his magic. */
    public static final int DOOM_GREEN = 0x2BD957;
    public static final int DOOM_CORE = 0xD8FFE0;
    public static final int DOOM_BLACK = 0x050A06;
    /** The three witches' suits. */
    public static final int WITCH_PURPLE = 0x7A2FD0;
    public static final int WITCH_GREEN = 0x2F9E4A;
    public static final int WITCH_ORANGE = 0xE0761F;
    /** The witches' suits by their index (0 purple, 1 green, 2 orange: {@code DoomWitchEntity#suit}). */
    public static final int[] WITCH_TINTS = {WITCH_PURPLE, WITCH_GREEN, WITCH_ORANGE};

    /** How far an orb or the barrage reaches (blocks) and how fast they fly (blocks a tick). */
    public static final double REACH = 48.0;
    public static final double ORB_SPEED = 1.5;
    public static final double BARRAGE_SPEED = 2.1;
    /** Ticks between two orbs of a volley: a rapid stream from the raised hand. */
    public static final int ORB_GAP = 1;
    /** The barrage: this many great bolts, one every {@link #BARRAGE_GAP} ticks: a torrent. */
    public static final int BARRAGE_BOLTS = 8;
    public static final int BARRAGE_GAP = 2;
    /** Ticks the barrage pours (the caster's two hands held out). */
    public static final int BARRAGE_TICKS = BARRAGE_BOLTS * BARRAGE_GAP + 6;
    /** The barrage's burst: how wide, and how long the rot lasts (wither II, longer than a wither skull's). */
    public static final double BARRAGE_RADIUS = 2.8;
    public static final int ROT_TICKS = 200;
    /** The blade's slash: its reach, the cosine of half its arc, its blow. */
    public static final double SLASH_REACH = 4.2;
    static final double SLASH_ARC = Math.cos(Math.toRadians(65));
    public static final float SLASH_DAMAGE = 14.0F;
    /** How long a mob caster's Magic Throw holds before it hurls, how hard, and the blow on release. */
    public static final int THROW_HOLD = 24;
    public static final double THROW_SPEED = 2.2;
    public static final float THROW_DAMAGE = 6.0F;

    private DoomMagic() {
    }

    // ------------------------------------------------------------------------------------------------------------
    // R: the orbs

    /** The volley of dark-magic orbs ({@code count}: 10 for Doom) at {@code target}, or where the caster looks when null. */
    public static void orbs(LivingEntity caster, @Nullable LivingEntity target, int count, float damage, int tint) {
        if (!(caster.level() instanceof ServerLevel level) || count <= 0) {
            return;
        }
        float boosted = damage * DoomAbilities.boost(caster);
        for (int i = 0; i < count; i++) {
            DoomBoltEntity orb = DoomBoltEntity.create(level, caster, DoomBoltEntity.ORB, tint);
            // A fan: each orb leaves a little off the line, by turns left and right and up, so the stream spreads and
            // closes on the target as it homes.
            double spread = count <= 1 ? 0.0 : (i - (count - 1) * 0.5) / ((count - 1) * 0.5);
            orb.arm(target, boosted, i * ORB_GAP, ORB_SPEED, spread * 0.22, ((i % 3) - 1) * 0.07);
            level.addFreshEntity(orb);
        }
        cast(caster, count * ORB_GAP + 6);
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE,
                1.0F, 0.7F);
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), ModSounds.AGATHA_DRAIN.get(), SoundSource.HOSTILE,
                0.6F, 1.5F);
    }

    // ------------------------------------------------------------------------------------------------------------
    // Sneak + R: the Mystic Energy Barrage

    /** The Mystic Energy Barrage: a great blast of green-black magic; whatever it strikes rots (decay). */
    public static void barrage(LivingEntity caster, @Nullable LivingEntity target, float damage, int tint) {
        barrage(caster, target, damage, tint, BARRAGE_BOLTS);
    }

    /** The barrage with {@code bolts} great bolts in its torrent (a witch's is shorter). */
    public static void barrage(LivingEntity caster, @Nullable LivingEntity target, float damage, int tint, int bolts) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        float boosted = damage * DoomAbilities.boost(caster);
        for (int i = 0; i < bolts; i++) {
            DoomBoltEntity bolt = DoomBoltEntity.create(level, caster, DoomBoltEntity.BARRAGE, tint);
            bolt.arm(target, boosted, 3 + i * BARRAGE_GAP, BARRAGE_SPEED, ((i % 3) - 1) * 0.03, ((i % 2) * 2 - 1) * 0.02);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.4F, 0.55F);
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.2F, 0.5F);
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.5F, 1.6F);
    }

    /** One barrage bolt bursts at {@code at}: the shock ring, a blow to all round it, and the rot. */
    static void burst(ServerLevel level, LivingEntity caster, Entity bolt, Vec3 at, float damage, int tint) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BARRAGE_RADIUS),
                e -> e.isAlive() && e != caster && e.position().add(0, e.getBbHeight() * 0.5, 0).distanceTo(at) <= BARRAGE_RADIUS + e.getBbWidth())) {
            if (!DoomMagic.mayHurt(caster, e, false)) {
                continue;
            }
            if (StonePowers.hurt(level, caster, e, ModDamageTypes.HERO_MAGIC, damage, bolt)) {
                rot(level, caster, e, ROT_TICKS);
            }
            StonePowers.shove(e, at, 0.6, 0.25, caster);
        }
        fx(level, caster.getId(), DoomFxPayload.RING, at, Vec3.ZERO, (int) Math.round(BARRAGE_RADIUS * 2.0 * 10), tint);
        level.sendParticles(new EnergyParticleOptions(tint, 1.8F), at.x, at.y, at.z, 26, 0.6, 0.6, 0.6, 0.18);
        level.sendParticles(new EnergyParticleOptions(DOOM_CORE, 1.1F), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 14, 0.5, 0.5, 0.5, 0.06);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.08);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.7F, 1.4F);
    }

    /** The rot: wither II for {@code ticks}, and every client sees the decay rise off the one it eats. */
    public static void rot(ServerLevel level, @Nullable LivingEntity caster, LivingEntity victim, int ticks) {
        MobEffectInstance current = victim.getEffect(MobEffects.WITHER);
        if (current == null || current.getDuration() < ticks - 20) {
            victim.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, 1, false, true, true), caster);
            fx(level, victim.getId(), DoomFxPayload.ROT, victim.position(), Vec3.ZERO, ticks, 0);
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Sneak + N: the Dark Rune Trap; Sneak + B: the dome

    /** The Dark Rune Trap: a great circle of green light with black runes that binds and burns, round {@code center}. */
    public static void runeTrap(LivingEntity caster, Vec3 center, double radius, int ticks) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        DoomSpellEntity.endOf(level, caster, DoomSpellEntity.RUNES);
        DoomSpellEntity runes = DoomSpellEntity.create(level, caster, DoomSpellEntity.RUNES, center, (float) radius, ticks, tintOf(caster));
        level.addFreshEntity(runes);
        cast(caster, 16);
        level.playSound(null, center.x, center.y, center.z, ModSounds.AGATHA_RUNES.get(), SoundSource.HOSTILE, 1.5F, 0.6F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.6F, 0.6F);
    }

    /** The giant green-black shield round the caster, for {@code ticks}. */
    public static void dome(LivingEntity caster, int ticks) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        DoomSpellEntity.endOf(level, caster, DoomSpellEntity.DOME);
        DoomSpellEntity dome = DoomSpellEntity.create(level, caster, DoomSpellEntity.DOME, caster.position().add(0, DoomSpellEntity.DOME_LIFT, 0),
                (float) DoomSpellEntity.DOME_RADIUS, ticks, tintOf(caster));
        level.addFreshEntity(dome);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), ModSounds.AGATHA_SHIELD_UP.get(), SoundSource.HOSTILE, 1.5F, 0.5F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.2F, 0.6F);
    }

    /** Whether the caster's dome stands now. */
    public static boolean domeUp(LivingEntity caster) {
        return DoomSpellEntity.of(caster, DoomSpellEntity.DOME) != null;
    }

    /** Takes the caster's dome down (early). */
    public static void endDome(LivingEntity caster) {
        if (caster.level() instanceof ServerLevel level) {
            DoomSpellEntity.endOf(level, caster, DoomSpellEntity.DOME);
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // The Magic Throw (a mob caster's; the player's key lifts through the shared telekinesis, Telekinesis.Mode.DOOM)

    /** Magic Throw: the caster lifts {@code target} in green-black magic and hurls it. */
    public static void magicThrow(LivingEntity caster, LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel level) || !target.isAlive() || !DoomMagic.mayHurt(caster, target, true)) {
            return;
        }
        DoomSpellEntity grip = DoomSpellEntity.create(level, caster, DoomSpellEntity.THROW, target.position(), target.getBbWidth(),
                THROW_HOLD, tintOf(caster));
        grip.hold(target);
        level.addFreshEntity(grip);
        cast(caster, THROW_HOLD);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    /** The grip of a mob's Magic Throw lets go: the creature is hurled away from the caster, and hurt. */
    static void hurl(ServerLevel level, LivingEntity caster, LivingEntity target) {
        Vec3 away = target.position().subtract(caster.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? caster.getLookAngle() : away.normalize();
        target.setDeltaMovement(away.x * THROW_SPEED, 0.55, away.z * THROW_SPEED);
        target.hurtMarked = true;
        StonePowers.hurt(level, caster, target, ModDamageTypes.HERO_MAGIC, THROW_DAMAGE * DoomAbilities.boost(caster), caster);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.8F, 1.3F);
    }

    // ------------------------------------------------------------------------------------------------------------
    // The blade

    /** A slash of the magic blade round the caster's hand at whatever is in front of him. */
    public static void bladeSlash(LivingEntity caster, @Nullable LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 eye = caster.getEyePosition();
        Vec3 look = target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(eye).normalize()
                : caster.getLookAngle();
        float damage = SLASH_DAMAGE * DoomAbilities.boost(caster);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SLASH_REACH),
                e -> e != caster && e.isAlive())) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            boolean inArc = to.length() <= SLASH_REACH + e.getBbWidth() * 0.5 && to.normalize().dot(look) >= SLASH_ARC;
            if ((e == target || inArc) && DoomMagic.mayHurt(caster, e, e == target)) {
                StonePowers.hurt(level, caster, e, ModDamageTypes.HERO_MAGIC, damage, caster);
            }
        }
        slashFx(level, caster, look);
    }

    /** The arc of a slash, seen by everyone near, with its hiss. */
    public static void slashFx(ServerLevel level, LivingEntity caster, Vec3 look) {
        Vec3 at = caster.getEyePosition().add(look.scale(1.6)).add(0, -0.35, 0);
        fx(level, caster.getId(), DoomFxPayload.SLASH, at, look, tintOf(caster), 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 0.5F, 1.8F);
    }

    // ------------------------------------------------------------------------------------------------------------
    // Portals

    /** The green flash and portal of a caster stepping from {@code from} to {@code to} (the move itself is the caller's). */
    public static void teleportFx(ServerLevel level, LivingEntity caster, Vec3 from, Vec3 to) {
        fx(level, caster.getId(), DoomFxPayload.PORTAL, from, to, tintOf(caster), 0);
        if (to.distanceToSqr(from) > 96 * 96) {
            fx(level, caster.getId(), DoomFxPayload.PORTAL, to, from, tintOf(caster), 0);
        }
        for (Vec3 at : new Vec3[]{from, to}) {
            level.sendParticles(new EnergyParticleOptions(DOOM_GREEN, 1.5F), at.x, at.y + 1.0, at.z, 40, 0.4, 0.9, 0.4, 0.12);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 12, 0.4, 0.8, 0.4, 0.03);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.5F);
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Shared

    /**
     * Whether {@code caster}'s magic may hurt {@code target}: {@link AreaTargets#mayHurt}, but never one of his own court
     * (Doom and the witches he summoned: a witch spares her master and her sisters, he spares his witches).
     */
    public static boolean mayHurt(LivingEntity caster, LivingEntity target, boolean hurtsPassives) {
        return !sameCourt(caster, target) && AreaTargets.mayHurt(caster, target, hurtsPassives);
    }

    /** Whether {@code a} and {@code b} serve the same master: a witch and her master, or two witches of one master. */
    public static boolean sameCourt(LivingEntity a, LivingEntity b) {
        java.util.UUID ma = a instanceof DoomWitchEntity wa ? wa.ownerId() : a.getUUID();
        java.util.UUID mb = b instanceof DoomWitchEntity wb ? wb.ownerId() : b.getUUID();
        return ma != null && ma.equals(mb) && (a instanceof DoomWitchEntity || b instanceof DoomWitchEntity);
    }

    /** The tint of a caster's magic: Doom's green, a witch's suit colour (a witch hero's look, a witch mob's suit). */
    public static int tintOf(LivingEntity caster) {
        if (caster instanceof DoomWitchEntity witch) {
            return WITCH_TINTS[witch.suit()];
        }
        if (caster instanceof Player player) {
            return DoomWitch.tint(player);
        }
        return DOOM_GREEN;
    }

    /** What the caster aims at: the creature in his look (a player's crosshair), his target (a mob's), or nothing. */
    @Nullable
    public static LivingEntity aimed(LivingEntity caster, double range) {
        if (caster instanceof Mob mob && mob.getTarget() != null) {
            return mob.getTarget();
        }
        Vec3 eye = caster.getEyePosition();
        Vec3 end = eye.add(caster.getLookAngle().scale(range));
        BlockHitResult wall = caster.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        if (wall.getType() != HitResult.Type.MISS) {
            end = wall.getLocation();
        }
        EntityHitResult hit = Raycasts.entityBetween(caster.level(), caster, eye, end, 0.6,
                e -> e instanceof LivingEntity living && living.isAlive() && !e.isSpectator() && e != caster);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    /** Where the caster looks: the first block in his look within {@code range}, or the end of it. */
    public static Vec3 lookPoint(LivingEntity caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 end = eye.add(caster.getLookAngle().scale(range));
        BlockHitResult wall = caster.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return wall.getType() == HitResult.Type.MISS ? end : wall.getLocation();
    }

    /** Where the caster's magic leaves: his raised right hand, in front of his shoulder at the height of his eyes. */
    public static Vec3 hand(LivingEntity caster) {
        Vec3 look = caster.getLookAngle();
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        return caster.getEyePosition().add(look.scale(0.7)).add(right.scale(0.38)).add(0, -0.15, 0);
    }

    /** A mob caster's hand crackles while it casts (a player's crackle is told by his Live state). */
    static void cast(LivingEntity caster, int ticks) {
        if (!(caster instanceof Player) && caster.level() instanceof ServerLevel level) {
            fx(level, caster.getId(), DoomFxPayload.CAST, caster.position(), Vec3.ZERO, ticks, 0);
        }
    }

    /** Sends a moment to everyone within 96 blocks of {@code a}. */
    public static void fx(ServerLevel level, int entityId, int kind, Vec3 a, Vec3 b, int arg, int arg2) {
        Net.sendToPlayersNear(level, null, a.x, a.y, a.z, 96, new DoomFxPayload(kind, entityId, a, b, arg, arg2));
    }

    /** The living creatures a mob caster's area spell may strike round {@code at}. */
    static List<LivingEntity> victims(ServerLevel level, LivingEntity caster, Vec3 at, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                e -> e.isAlive() && e != caster && !e.isSpectator())) {
            if (DoomMagic.mayHurt(caster, e, false)) {
                out.add(e);
            }
        }
        return out;
    }
}
