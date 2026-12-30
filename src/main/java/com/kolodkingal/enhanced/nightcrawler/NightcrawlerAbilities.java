package com.kolodkingal.enhanced.nightcrawler;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.NightcrawlerFxPayload;
import com.kolodkingal.enhanced.network.NightcrawlerPlacesPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.power.Toggle;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Nightcrawler (3.24): Kurt Wagner of the X-Men, Eilon's ask, in his order of the abilities:
 * <ol>
 * <li>the body ({@link HeroAbility#NIGHTCRAWLER_SHADOWS}): he sees in the dark, and in the dark (light {@value
 * #DARK_LIGHT} or less where he stands) he is all but invisible: only his yellow eyes glow;</li>
 * <li>R, the Bamf: he teleports to where he looks (up to {@value #BAMF_RANGE} blocks), gone in a flash of dark blue
 * smoke and out of another where he lands;</li>
 * <li>G, the Wall Climb (on unless he turns it off, {@link Toggle#NIGHTCRAWLER_CLIMB_OFF}): Beast's climb
 * ({@code BeastAbilities.climb}), drawn as a crawl on all fours with the tail curled up;</li>
 * <li>V, the Tail Whip: a lash of the tail at what is before him, over the shoulder and from the side in turn;
 * Sneak + V gives the tail the weapon in his hand (its damage is added to the lash, and it is drawn on the tail's tip),
 * or takes it back;</li>
 * <li>B, the Marked Places: the screen of the places he marked (Sneak + B marks where he stands, at most {@value
 * #MAX_MARKS}) and of the players he has met; a click takes him there, within {@value #RANGE} blocks in his world;</li>
 * <li>N, Teleport People: he takes the people near him (within {@value #CARRY_RADIUS} blocks, at most {@value
 * #CARRY_MAX}) along to where he looks; Sneak + N opens the screen to take them to a marked place or a player he has
 * met. Taking others leaves him dizzy a while ({@value #DIZZY_TICKS} ticks of nausea);</li>
 * <li>Sneak + R, the Teleport Kick: he teleports before the foe he looks at and kicks it away, teleports behind it as
 * it flies and kicks it again.</li>
 * </ol>
 * Every move is told to the clients by a {@link NightcrawlerFxPayload} (the smoke, his gestures, the tail's swing).
 * Numbers are constants (no config section).
 */
public final class NightcrawlerAbilities {
    // ---- the shadows ----
    /** At this much light or less where he stands he is in the dark. */
    public static final int DARK_LIGHT = 7;
    /** How long each refresh of his hidden invisibility lasts (it lapses at once in the light). */
    static final int SHADOW_TICKS = 40;

    // ---- R: the bamf ----
    public static final double BAMF_RANGE = 48.0;
    public static final int BAMF_COOLDOWN = 10;

    // ---- Sneak + R: the teleport kick ----
    public static final double KICK_RANGE = 24.0;
    public static final float KICK_DAMAGE = 6.0F;
    public static final float KICK_BACK_DAMAGE = 8.0F;
    public static final double KICK_STRENGTH = 1.7;
    /** From the bamf to the kick (the wind-up), and from the first kick to the bamf behind the foe. */
    static final int KICK_WINDUP = 3;
    /** From the bamf behind the foe to the spinning heel's blow. */
    static final int KICK_SPIN_WINDUP = 5;
    static final int KICK_GAP = 8;
    public static final int KICK_COOLDOWN = 60;

    // ---- V: the tail ----
    public static final float WHIP_DAMAGE = 5.0F;
    public static final double WHIP_REACH = 4.0;
    /** The lash lands this many ticks after the key, as the tail strikes in the animation. */
    static final int WHIP_HIT_DELAY = 4;
    public static final int WHIP_COOLDOWN = 12;

    // ---- B and N: the places, the people ----
    public static final int RANGE = 3000;
    public static final int MAX_MARKS = 12;
    public static final int MAX_MET = 32;
    /** Players this near, in sight, are met. */
    static final double MET_RADIUS = 32.0;
    public static final double CARRY_RADIUS = 3.5;
    public static final int CARRY_MAX = 6;
    /** From the grab to the bamf, so the reach for them shows. */
    static final int CARRY_DELAY = 5;
    public static final int DIZZY_TICKS = 160;
    public static final int PLACES_COOLDOWN = 40;

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** What each Nightcrawler carries from tick to tick. */
    static final class State {
        long lastTick = Long.MIN_VALUE;
        /** The teleport kick: its foe, its step (1: the first kick due, 2: the bamf behind, 3: the second kick), when. */
        @Nullable
        UUID kickTarget;
        int kickStep;
        long kickAt;
        Vec3 kickDir = Vec3.ZERO;
        /** The lash on its way: when it lands (0: none) and how (0 over the shoulder, 1 from the side). */
        long whipAt;
        int whipStyle;
        int lastWhipStyle = 1;
        /** A bamf with people on its way: where to, whom, when. */
        @Nullable
        Vec3 carryTo;
        List<UUID> carried = List.of();
        long carryAt;
        /** Whether he is in the dark now (the invisibility is his). */
        boolean shadow;
        /** Whether his hidden night vision (and shadow) are on him, so only he loses them (Heimdall's look the same). */
        boolean sighted;
        /** For the tests: the last place he came out at, and the last foe of a kick. */
        @Nullable
        Vec3 lastArrival;
        int kicksLanded;
        int lashesLanded;
        /** (3.24.1) Where he was the tick before, and how fast he went in each of the last ticks (blocks a tick, along it). */
        @Nullable
        Vec3 lastPos;
        Vec3[] moves = new Vec3[SPEED_TICKS];
        int moveIndex;
        /** (3.24.1) How far he had fallen when he lashed (the mace). */
        float whipFall;
        /** (3.38.3) V held with a spear on the tail: when it was pressed (0: not), and who may be run through again when. */
        long lanceAt;
        final Map<UUID, Long> lanced = new HashMap<>();
        int lancesLanded;
        /** (3.24.1) For the tests: the last lash's bonus damage from the spear's speed or the mace's fall. */
        float lastBonus;
    }

    static State state(UUID id) {
        return STATES.computeIfAbsent(id, k -> new State());
    }

    // ---- input ----

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down && ability == 3) {
            lower(player); // (3.38.3: V let go, the tail's spear comes down)
        }
        if (!down || player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (ability) {
            case 1 -> {
                if (alt) {
                    teleportKick(player, data);
                } else {
                    bamf(player, data);
                }
            }
            case 2 -> toggleClimb(player, data);
            case 3 -> {
                if (alt) {
                    armTail(player, data);
                } else {
                    whip(player, data);
                    level(player, data);
                }
            }
            case 4 -> {
                if (alt) {
                    mark(player, data);
                } else {
                    openPlaces(player, data, false);
                }
            }
            case 5 -> {
                if (alt) {
                    openPlaces(player, data, true);
                } else {
                    carry(player, data);
                }
            }
            default -> {
            }
        }
    }

    // ---- R: the Bamf ----

    /** R: teleports to where he looks. Returns whether he went. */
    public static boolean bamf(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.NIGHTCRAWLER_BAMF) || !data.isReady(HeroAbility.NIGHTCRAWLER_BAMF, now)) {
            return false;
        }
        Vec3 to = lookSpot(player, BAMF_RANGE);
        if (to == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.no_room")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        data.startCooldown(HeroAbility.NIGHTCRAWLER_BAMF, now, BAMF_COOLDOWN);
        teleport(player, to, player.getYRot(), List.of());
        return true;
    }

    /**
     * Where he would come out if he teleported to where he looks: on the block he looks at, beside a wall he looks at,
     * under a ceiling, or in the air at the end of his reach; stepping back toward him until his body fits. Null if
     * nowhere fits.
     */
    @Nullable
    public static Vec3 lookSpot(ServerPlayer player, double range) {
        BlockHitResult hit = Raycasts.block(player, range, 1.0F);
        Vec3 eye = player.getEyePosition();
        Vec3 aim = hit.getLocation();
        Vec3 feet;
        if (hit.getType() == HitResult.Type.MISS) {
            feet = aim.subtract(0, player.getEyeHeight(), 0);
        } else {
            switch (hit.getDirection()) {
                case UP -> feet = aim;
                case DOWN -> feet = aim.subtract(0, player.getBbHeight() + 0.05, 0);
                default -> feet = aim.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(player.getBbWidth() * 0.5 + 0.05))
                        .subtract(0, 0.9, 0);
            }
        }
        Vec3 back = eye.subtract(aim);
        double length = back.length();
        Vec3 step = length < 1.0E-4 ? Vec3.ZERO : back.scale(0.5 / length);
        for (int i = 0; i <= (int) (length * 2); i++) {
            Vec3 at = feet.add(step.scale(i));
            for (double up : new double[]{0.0, 1.0, -1.0}) {
                Vec3 c = at.add(0, up, 0);
                if (fits(player, c)) {
                    return c;
                }
            }
        }
        return null;
    }

    /** Whether his body fits with the feet at {@code feet} (nothing solid in the way, in the world's height). */
    public static boolean fits(Entity entity, Vec3 feet) {
        ServerLevel level = (ServerLevel) entity.level();
        if (feet.y < level.getMinBuildHeight() || feet.y + entity.getBbHeight() > level.getMaxBuildHeight()) {
            return false;
        }
        AABB box = entity.getBoundingBox().move(feet.subtract(entity.position()));
        return level.noCollision(entity, box);
    }

    /**
     * The teleport itself: the smoke where he leaves and where he comes out, the sound, the people he takes along set down
     * round him, and the dizziness if he took anyone.
     */
    static void teleport(ServerPlayer player, Vec3 to, float yaw, List<Entity> along) {
        ServerLevel level = player.serverLevel();
        Vec3 from = player.position();
        NightcrawlerFxPayload fx = new NightcrawlerFxPayload(NightcrawlerFxPayload.BAMF, player.getId(), from, to, along.size());
        Net.sendToPlayersNear(level, null, from.x, from.y, from.z, 96, fx);
        if (from.distanceToSqr(to) > 96 * 96) {
            Net.sendToPlayersNear(level, null, to.x, to.y, to.z, 96, fx);
        }
        bamfSound(level, from);
        player.teleportTo(level, to.x, to.y, to.z, yaw, player.getXRot());
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        bamfSound(level, to);
        int i = 0;
        for (Entity e : along) {
            double a = (Math.PI * 2.0 * i++) / Math.max(1, along.size()) + Math.toRadians(yaw);
            Vec3 at = to.add(Math.cos(a) * 1.3, 0, Math.sin(a) * 1.3);
            if (!fits(e, at)) {
                at = to;
            }
            if (e instanceof ServerPlayer p) {
                p.teleportTo(level, at.x, at.y, at.z, p.getYRot(), p.getXRot());
            } else {
                e.teleportTo(at.x, at.y, at.z);
            }
            e.resetFallDistance();
            e.setDeltaMovement(Vec3.ZERO);
            e.hurtMarked = true;
        }
        if (!along.isEmpty()) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, DIZZY_TICKS, 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, true));
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.dizzy", along.size())
                    .withStyle(ChatFormatting.DARK_AQUA), true);
        }
        state(player.getUUID()).lastArrival = to;
        state(player.getUUID()).lastPos = null; // (3.24.1: a bamf is no charge for the spear)
    }

    /** The "bamf": the sharp pop of air rushing into the place he left, a hiss of smoke, a low rush. */
    static void bamfSound(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.ENDERMAN_TELEPORT, 0.7F, 0.55F + level.random.nextFloat() * 0.1F);
        sound(level, at, SoundEvents.FIRE_EXTINGUISH, 0.55F, 1.5F + level.random.nextFloat() * 0.2F);
        sound(level, at, SoundEvents.FIRECHARGE_USE, 0.35F, 0.6F);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 1.0, at.z, 6, 0.3, 0.5, 0.3, 0.01);
    }

    // ---- Sneak + R: the Teleport Kick ----

    /** Sneak + R: before the foe he looks at, a kick that hurls it back, then behind it and a second kick. */
    public static boolean teleportKick(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player.getUUID());
        if (!data.has(HeroAbility.NIGHTCRAWLER_KICK) || !data.isReady(HeroAbility.NIGHTCRAWLER_KICK, now)
                || state.kickTarget != null) {
            return false;
        }
        EntityHitResult hit = Raycasts.entity(player, KICK_RANGE, 0.6, e -> e instanceof LivingEntity l && mayHurt(player, l), 1.0F);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target) || !player.hasLineOfSight(target)) {
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.no_target")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        Vec3 dir = flat(target.position().subtract(player.position()), player.getLookAngle());
        Vec3 before = target.position().subtract(dir.scale(target.getBbWidth() * 0.5 + 0.9));
        data.startCooldown(HeroAbility.NIGHTCRAWLER_KICK, now, KICK_COOLDOWN);
        if (player.distanceToSqr(before) > 2.0 * 2.0) {
            if (!fits(player, before)) {
                before = player.position();
            }
            teleport(player, before, yawOf(dir), List.of());
        }
        state.kickTarget = target.getUUID();
        state.kickStep = 1;
        state.kickAt = now + KICK_WINDUP;
        state.kickDir = dir;
        kickFx(player, target, 1);
        return true;
    }

    private static void kickTick(ServerPlayer player, State state, long now) {
        if (state.kickTarget == null || now < state.kickAt) {
            return;
        }
        LivingEntity target = player.serverLevel().getEntity(state.kickTarget) instanceof LivingEntity l ? l : null;
        if (target == null || !target.isAlive() || target.level() != player.level() || target.distanceTo(player) > KICK_RANGE * 2) {
            endKick(state);
            return;
        }
        switch (state.kickStep) {
            case 1 -> {
                kick(player, target, state.kickDir, KICK_DAMAGE, 1);
                state.kickStep = 2;
                state.kickAt = now + KICK_GAP;
            }
            case 2 -> {
                // (behind it, as it flies: he comes out on its far side, facing back at it)
                Vec3 dir = flat(target.position().subtract(player.position()), state.kickDir);
                Vec3 behind = target.position().add(dir.scale(target.getBbWidth() * 0.5 + 0.9));
                if (!fits(player, behind)) {
                    behind = target.position().add(dir.scale(target.getBbWidth() * 0.5 + 0.9)).add(0, 1, 0);
                }
                if (fits(player, behind)) {
                    teleport(player, behind, yawOf(dir.scale(-1)), List.of());
                }
                state.kickDir = dir.scale(-1);
                state.kickStep = 3;
                state.kickAt = now + KICK_SPIN_WINDUP;
                kickFx(player, target, 2);
            }
            default -> {
                kick(player, target, state.kickDir, KICK_BACK_DAMAGE, 2);
                endKick(state);
            }
        }
    }

    private static void kick(ServerPlayer player, LivingEntity target, Vec3 dir, float damage, int which) {
        ServerLevel level = player.serverLevel();
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
        hurt(player, target, damage);
        if (!isBoss(target) && !(target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            double k = KICK_STRENGTH * Math.max(0.2, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            target.setDeltaMovement(dir.x * k, 0.42, dir.z * k);
            target.hurtMarked = true;
            target.hasImpulse = true;
        }
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.3);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.05);
        sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1F, which == 1 ? 0.9F : 0.75F);
        sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, 0.8F);
        state(player.getUUID()).kicksLanded++;
        com.kolodkingal.enhanced.vormir.VormirTracker.credit(target, player);
    }

    /** The kick's gesture starts as he winds up (its blow lands with the damage). */
    private static void kickFx(ServerPlayer player, LivingEntity target, int which) {
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
        Net.sendToPlayersNear(player.serverLevel(), null, at.x, at.y, at.z, 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.KICK, player.getId(), at, at, which));
    }

    private static void endKick(State state) {
        state.kickTarget = null;
        state.kickStep = 0;
        state.kickAt = 0;
    }

    // ---- G: the Wall Climb ----

    public static boolean toggleClimb(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.NIGHTCRAWLER_CLIMB)) {
            return false;
        }
        boolean off = !data.toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF);
        data.setToggle(Toggle.NIGHTCRAWLER_CLIMB_OFF, off);
        data.set(Live.NIGHTCRAWLER_CLIMB, !off);
        player.displayClientMessage(Component.translatable(off ? "message.enhanced.nightcrawler.climb.off"
                : "message.enhanced.nightcrawler.climb.on").withStyle(ChatFormatting.DARK_AQUA), true);
        return true;
    }

    // ---- V: the Tail Whip; Sneak + V: the tail's weapon ----

    /** V: the lash (it lands {@value #WHIP_HIT_DELAY} ticks later, as the tail strikes). */
    public static boolean whip(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        State state = state(player.getUUID());
        if (!data.has(HeroAbility.NIGHTCRAWLER_TAIL) || !data.isReady(HeroAbility.NIGHTCRAWLER_TAIL, now) || state.whipAt != 0) {
            return false;
        }
        data.startCooldown(HeroAbility.NIGHTCRAWLER_TAIL, now, WHIP_COOLDOWN);
        state.whipStyle = 1 - state.lastWhipStyle;
        state.lastWhipStyle = state.whipStyle;
        state.whipAt = now + WHIP_HIT_DELAY;
        state.whipFall = player.onGround() ? 0.0F : (float) player.fallDistance;
        boolean armed = !tailWeapon(player).isEmpty();
        Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.WHIP, player.getId(), player.position(), player.position(),
                        state.whipStyle + (armed ? 2 : 0)));
        sound(player.serverLevel(), player.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8F, 0.6F);
        return true;
    }

    /** How much the lash hurts: its own and the tail weapon's damage. */
    public static float whipDamage(ServerPlayer player) {
        return WHIP_DAMAGE + weaponDamage(tailWeapon(player));
    }

    private static void whipTick(ServerPlayer player, State state, long now) {
        if (state.whipAt == 0 || now < state.whipAt) {
            return;
        }
        state.whipAt = 0;
        ServerLevel level = player.serverLevel();
        ItemStack weapon = tailWeapon(player);
        double reach = WHIP_REACH + (weapon.isEmpty() ? 0.0 : 0.6);
        // (over the shoulder: a narrow cut straight ahead; from the side: a wide sweep)
        double cos = Math.cos(Math.toRadians(state.whipStyle == 0 ? 45 : 95));
        Vec3 look = flat(player.getLookAngle(), player.getLookAngle());
        Vec3 center = player.position().add(0, player.getBbHeight() * 0.5, 0);
        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach, 1.5, reach),
                e -> mayHurt(player, e));
        // (3.24.1) the weapon fights as it would in his hand: a spear (or trident) hurts more the faster he goes at the
        // foe, a mace more the further he has fallen (and then he takes no fall)
        WeaponKind kind = weaponKind(weapon);
        float fall = Math.max(state.whipFall, player.onGround() ? 0.0F : (float) player.fallDistance);
        float bonus = switch (kind) {
            case SPEAR -> spearBonus(weaponDamage(weapon), chargeSpeed(state, look));
            case MACE -> player.isFallFlying() ? 0.0F : maceBonus(fall);
            case NONE -> 0.0F;
        };
        state.lastBonus = bonus;
        state.whipFall = 0.0F;
        float damage = whipDamage(player) + bonus;
        boolean smash = kind == WeaponKind.MACE && bonus > 0.0F;
        for (LivingEntity e : hit) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(center);
            double d = Math.sqrt(to.x * to.x + to.z * to.z) - e.getBbWidth() * 0.5;
            if (d > reach || Math.abs(to.y) > 2.5) {
                continue;
            }
            Vec3 f = flat(to, look);
            if (d > 0.6 && f.dot(look) < cos) {
                continue;
            }
            if (!player.hasLineOfSight(e)) {
                continue;
            }
            hurt(player, e, damage);
            if (!isBoss(e)) {
                Vec3 push = state.whipStyle == 0 ? f : f.add(look.yRot((float) Math.toRadians(90))).normalize();
                e.knockback(0.45 + (weapon.isEmpty() ? 0.0 : 0.15), -push.x, -push.z);
            }
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.6, 0);
            level.sendParticles(weapon.isEmpty() ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z,
                    weapon.isEmpty() ? 8 : 1, 0.2, 0.2, 0.2, 0.2);
            state.lashesLanded++;
            com.kolodkingal.enhanced.vormir.VormirTracker.credit(e, player);
        }
        Vec3 crack = center.add(look.scale(reach * 0.8));
        sound(level, crack, weapon.isEmpty() ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F,
                weapon.isEmpty() ? 1.35F : 1.0F);
        if (smash && state.lashesLanded > 0 && !hit.isEmpty()) {
            maceSmash(player, level, hit, fall);
        } else if (kind == WeaponKind.SPEAR && bonus > 2.0F && !hit.isEmpty()) {
            sound(level, crack, SoundEvents.TRIDENT_HIT, 1.0F, 0.9F);
            level.sendParticles(ParticleTypes.CRIT, crack.x, crack.y, crack.z, 12, 0.3, 0.3, 0.3, 0.4);
        }
    }

    // ---- V held: the tail's spear, levelled ----

    /** From the press until the spear is levelled: the lash of the press comes first. */
    public static final int LANCE_DELAY = 8;
    /** How long he can keep it levelled. */
    public static final int LANCE_TICKS = 200;
    /** How far before him its point reaches, and how soon it runs the same foe through again. */
    static final double LANCE_REACH = 4.2;
    static final int LANCE_AGAIN = 10;
    /** He and his foe must close in at least this fast (blocks a second), a sprint but not a walk: the game's own spear's rule. */
    public static final double LANCE_SPEED = 4.6;

    /**
     * (3.38.3, Yuval) V held with a spear on the tail: as a spear held levelled in the hand. The tail comes over his shoulder,
     * the point ahead, and whoever he runs, rides, flies or falls into (or who runs into it) is hurt, the harder the faster.
     */
    static void level(ServerPlayer player, PowerData data) {
        if (data.has(HeroAbility.NIGHTCRAWLER_TAIL) && weaponKind(tailWeapon(player)) == WeaponKind.SPEAR) {
            State state = state(player.getUUID());
            state.lanceAt = player.level().getGameTime();
            state.lanced.clear();
        }
    }

    /** The spear comes down. */
    static void lower(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.lanceAt == 0) {
            return;
        }
        boolean shown = player.level().getGameTime() - state.lanceAt >= LANCE_DELAY;
        state.lanceAt = 0;
        state.lanced.clear();
        if (shown) {
            lanceFx(player, 0);
        }
    }

    /** Whether the tail's spear is levelled now. */
    public static boolean lancing(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.lanceAt != 0 && player.level().getGameTime() - state.lanceAt >= LANCE_DELAY;
    }

    private static void lanceFx(ServerPlayer player, int on) {
        Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.LANCE, player.getId(), player.position(), player.position(), on));
    }

    private static void lanceTick(ServerPlayer player, PowerData data, State state, long now) {
        if (state.lanceAt == 0) {
            return;
        }
        long held = now - state.lanceAt;
        ItemStack weapon = tailWeapon(player);
        if (held > LANCE_TICKS || !player.isAlive() || player.isSpectator() || !data.has(HeroAbility.NIGHTCRAWLER_TAIL)
                || weaponKind(weapon) != WeaponKind.SPEAR) {
            lower(player);
            return;
        }
        if (held < LANCE_DELAY) {
            return;
        }
        if ((held - LANCE_DELAY) % 20 == 0) {
            lanceFx(player, 1); // (told again each second, for who comes into sight)
            if (held == LANCE_DELAY) {
                sound(player.serverLevel(), player.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.35F, 1.7F);
            }
        }
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        double speed = chargeSpeed(state, look);
        Vec3 from = player.getEyePosition().subtract(0, 0.3, 0);
        Vec3 to = from.add(look.scale(LANCE_REACH));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0), e -> mayHurt(player, e))) {
            if (now < state.lanced.getOrDefault(e.getUUID(), 0L) || e.isPassengerOfSameVehicle(player)
                    || !(e.getBoundingBox().inflate(0.5).contains(from) || e.getBoundingBox().inflate(0.5).clip(from, to).isPresent())
                    || !player.hasLineOfSight(e)) {
                continue;
            }
            double closing = speed - new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo).dot(look);
            if (closing * 20.0 < LANCE_SPEED) {
                continue;
            }
            float bonus = spearBonus(weaponDamage(weapon), closing);
            state.lastBonus = bonus;
            state.lanced.put(e.getUUID(), now + LANCE_AGAIN);
            state.lancesLanded++;
            hurt(player, e, whipDamage(player) + bonus);
            if (!isBoss(e)) {
                e.knockback(0.4 + Math.min(0.8, closing * 0.6), -look.x, -look.z);
            }
            com.kolodkingal.enhanced.vormir.VormirTracker.credit(e, player);
            Vec3 at = e.position().add(0, e.getBbHeight() * 0.6, 0);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.4);
            sound(level, at, SoundEvents.TRIDENT_HIT, 1.0F, 0.9F);
        }
    }

    /** (3.24.1) What kind of weapon the tail holds: one that fights by its own rules, or any other. */
    public enum WeaponKind { NONE, SPEAR, MACE }

    /** Ticks of his speed kept for the spear (the fastest of them counts: the charge before the lash). */
    static final int SPEED_TICKS = 6;

    public static WeaponKind weaponKind(ItemStack stack) {
        if (stack.isEmpty()) {
            return WeaponKind.NONE;
        }
        if (stack.getItem() instanceof net.minecraft.world.item.MaceItem) {
            return WeaponKind.MACE;
        }
        if (stack.getItem() instanceof net.minecraft.world.item.TridentItem) {
            return WeaponKind.SPEAR;
        }
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.contains("mace")) {
            return WeaponKind.MACE;
        }
        if (path.contains("spear") || path.contains("trident") || path.contains("lance") || path.contains("pike") || path.equals("gungnir")
                || path.contains("javelin") || path.contains("halberd") || path.contains("glaive")) {
            return WeaponKind.SPEAR;
        }
        return WeaponKind.NONE;
    }

    /**
     * The spear's bonus for charging at {@code speed} blocks a tick (along where he looks): nothing at a walk, then more
     * the faster he goes (a sprint about +2, a sprinting leap about +5, a dive or a glide far more), at most 3 times its
     * own damage and 30. As a spear does in the hand (1.21.11): the faster the charge, the harder the blow.
     */
    public static float spearBonus(float weaponDamage, double speed) {
        double perSecond = speed * 20.0;
        double over = Math.max(0.0, perSecond - 4.5);
        return (float) Math.min(Math.min(30.0, Math.max(6.0, weaponDamage * 3.0)), over * 1.6);
    }

    /**
     * The mace's bonus for a fall of {@code fall} blocks, the game's own smash attack: none up to 1.5 blocks, then 4 a
     * block for the first 3 blocks, 2 a block for the next 5, then 1 a block.
     */
    public static float maceBonus(float fall) {
        if (fall <= 1.5F) {
            return 0.0F;
        }
        if (fall <= 3.0F) {
            return 4.0F * fall;
        }
        if (fall <= 8.0F) {
            return 12.0F + 2.0F * (fall - 3.0F);
        }
        return 22.0F + fall - 8.0F;
    }

    /** How fast he charges: the fastest of his last moves, along where he looks (blocks a tick). */
    static double chargeSpeed(State state, Vec3 look) {
        double best = 0.0;
        for (Vec3 m : state.moves) {
            if (m != null) {
                best = Math.max(best, m.dot(look.normalize()));
            }
        }
        return best;
    }

    /** As the mace's smash: he takes no fall, bounces a little, and all round the blow are thrown back. */
    private static void maceSmash(ServerPlayer player, ServerLevel level, List<LivingEntity> hit, float fall) {
        player.fallDistance = 0;
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, 0.01, v.z);
        player.hurtMarked = true;
        LivingEntity first = hit.get(0);
        Vec3 at = first.position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(3.5), e -> e != player
                && e != first && mayHurt(player, e) && !isBoss(e))) {
            Vec3 away = e.position().subtract(at);
            double d = away.length();
            double power = (3.5 - d) * 0.7 * (fall > 5.0F ? 2.0 : 1.0);
            if (power > 0.0 && d > 1.0E-3) {
                away = away.scale(1.0 / d);
                e.push(away.x * power, 0.7 * Math.min(1.0, power), away.z * power);
                e.hurtMarked = true;
            }
        }
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                        level.getBlockState(first.blockPosition().below())), at.x, at.y, at.z, 30, 1.2, 0.1, 1.2, 0.2);
        sound(level, at, fall > 5.0F ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, 1.0F, 1.0F);
    }

    /** Sneak + V: gives the tail the weapon in his hand, or (holding one already) gives it back to his hand. */
    public static boolean armTail(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.NIGHTCRAWLER_TAIL_ARM)) {
            return false;
        }
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        ServerLevel level = player.serverLevel();
        if (!s.tailWeapon().isEmpty()) {
            ItemStack back = s.tailWeapon().copy();
            ModAttachments.NIGHTCRAWLER.set(player, s.withTailWeapon(ItemStack.EMPTY));
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, back);
            } else if (!player.getInventory().add(back)) {
                drop(player, back);
            }
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.tail.back", back.getHoverName())
                    .withStyle(ChatFormatting.DARK_AQUA), true);
            Net.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(), 96,
                    new NightcrawlerFxPayload(NightcrawlerFxPayload.TAIL_ARM, player.getId(), player.position(), player.position(), 0));
            sound(level, player.position(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, 0.9F);
            return true;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || weaponDamage(held) <= 0.0F) {
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.tail.no_weapon")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        ModAttachments.NIGHTCRAWLER.set(player, s.withTailWeapon(held.copy()));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        net.minecraft.network.chat.MutableComponent armed = Component.translatable("message.enhanced.nightcrawler.tail.armed",
                ModAttachments.NIGHTCRAWLER.get(player).tailWeapon().getHoverName(),
                String.format(java.util.Locale.ROOT, "%.1f", whipDamage(player))).withStyle(ChatFormatting.DARK_AQUA);
        WeaponKind kind = weaponKind(held);
        if (kind != WeaponKind.NONE) {
            // (3.24.1) and how it fights: a spear by his speed, a mace by his fall
            armed = armed.append(" ").append(Component.translatable(kind == WeaponKind.SPEAR ? "message.enhanced.nightcrawler.tail.spear"
                    : "message.enhanced.nightcrawler.tail.mace").withStyle(ChatFormatting.AQUA));
        }
        player.displayClientMessage(armed, true);
        Net.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(), 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.TAIL_ARM, player.getId(), player.position(), player.position(), 1));
        sound(level, player.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.1F);
        return true;
    }

    /** The weapon his tail holds (empty: none). */
    public static ItemStack tailWeapon(Player player) {
        return ModAttachments.NIGHTCRAWLER.getExisting(player).map(NightcrawlerState::tailWeapon).orElse(ItemStack.EMPTY);
    }

    /** The damage a weapon adds to a blow in the hand (a diamond sword's 6, an iron axe's 8): its attack damage modifiers. */
    public static float weaponDamage(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0F;
        }
        float[] sum = {0.0F};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() == Attributes.ATTACK_DAMAGE.value()
                    && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                sum[0] += (float) modifier.amount();
            }
        });
        return Math.max(0.0F, sum[0]);
    }

    // ---- B: the Marked Places; Sneak + B: mark this place ----

    /** Sneak + B: marks where he stands (the oldest mark goes past {@value #MAX_MARKS}). */
    public static boolean mark(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.NIGHTCRAWLER_MARK)) {
            return false;
        }
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        BlockPos at = player.blockPosition();
        String name = at.getX() + ", " + at.getY() + ", " + at.getZ();
        ModAttachments.NIGHTCRAWLER.set(player, s.plusMark(new NightcrawlerState.Mark(name,
                player.level().dimension().location().toString(), player.getX(), player.getY(), player.getZ()), MAX_MARKS));
        player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.marked", name,
                ModAttachments.NIGHTCRAWLER.get(player).marks().size(), MAX_MARKS).withStyle(ChatFormatting.DARK_AQUA), true);
        ServerLevel level = player.serverLevel();
        Net.sendToPlayersNear(level, null, player.getX(), player.getY(), player.getZ(), 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.MARK, player.getId(), player.position(), player.position(), 0));
        sound(level, player.position(), SoundEvents.LODESTONE_COMPASS_LOCK, 0.9F, 0.8F);
        return true;
    }

    /** B (alone) or Sneak + N (with the people near him): the screen of where he can go. */
    public static boolean openPlaces(ServerPlayer player, PowerData data, boolean carry) {
        if (!data.has(carry ? HeroAbility.NIGHTCRAWLER_CARRY_TO : HeroAbility.NIGHTCRAWLER_PLACES)) {
            return false;
        }
        Net.sendToPlayer(player, new NightcrawlerPlacesPayload(carry, entries(player)));
        return true;
    }

    /** The screen's list: his marks, then the players he has met, each with how far it is and whether he can go. */
    public static List<NightcrawlerPlacesPayload.Entry> entries(ServerPlayer player) {
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        List<NightcrawlerPlacesPayload.Entry> list = new ArrayList<>();
        String here = player.level().dimension().location().toString();
        for (int i = 0; i < s.marks().size(); i++) {
            NightcrawlerState.Mark m = s.marks().get(i);
            int d = m.dimension().equals(here) ? (int) Math.round(player.position().distanceTo(new Vec3(m.x(), m.y(), m.z()))) : -1;
            list.add(new NightcrawlerPlacesPayload.Entry("m" + i, m.name(), d, d >= 0 && d <= RANGE));
        }
        for (NightcrawlerState.Met met : s.met()) {
            ServerPlayer other = other(player, met.id());
            int d = other != null && other.level() == player.level() ? (int) Math.round(other.distanceTo(player)) : -1;
            String name = other != null ? other.getGameProfile().getName() : met.name();
            list.add(new NightcrawlerPlacesPayload.Entry("p" + met.id(), name, d, d >= 0 && d <= RANGE));
            if (list.size() >= NightcrawlerPlacesPayload.MAX) {
                break;
            }
        }
        return list;
    }

    /** The screen's choice: go somewhere (alone or with the people near him), mark this place, or forget a mark. */
    public static void choose(ServerPlayer player, int action, String key, boolean carry) {
        PowerData data = Powers.get(player);
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        switch (action) {
            case com.kolodkingal.enhanced.network.NightcrawlerChoicePayload.MARK -> {
                if (mark(player, data)) {
                    openPlaces(player, data, carry);
                }
            }
            case com.kolodkingal.enhanced.network.NightcrawlerChoicePayload.FORGET -> {
                if (!data.has(HeroAbility.NIGHTCRAWLER_PLACES) || !key.startsWith("m")) {
                    return;
                }
                NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
                int i = index(key);
                if (i >= 0 && i < s.marks().size()) {
                    List<NightcrawlerState.Mark> marks = new ArrayList<>(s.marks());
                    marks.remove(i);
                    ModAttachments.NIGHTCRAWLER.set(player, s.withMarks(marks));
                    openPlaces(player, data, carry);
                }
            }
            default -> go(player, data, key, carry);
        }
    }

    /** Teleports him (and with {@code carry} the people near him) to an entry of the screen. Returns whether he went. */
    public static boolean go(ServerPlayer player, PowerData data, String key, boolean carry) {
        long now = player.level().getGameTime();
        HeroAbility row = carry ? HeroAbility.NIGHTCRAWLER_CARRY_TO : HeroAbility.NIGHTCRAWLER_PLACES;
        if (!data.has(row) || !data.isReady(row, now) || state(player.getUUID()).carryTo != null) {
            return false;
        }
        Vec3 to = destination(player, key);
        if (to == null) {
            return false;
        }
        data.startCooldown(row, now, PLACES_COOLDOWN);
        if (carry) {
            startCarry(player, to, now);
        } else {
            teleport(player, to, player.getYRot(), List.of());
        }
        return true;
    }

    /** Where an entry takes him, within {@value #RANGE} blocks in his world (null, with a message, if it cannot). */
    @Nullable
    static Vec3 destination(ServerPlayer player, String key) {
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        Vec3 target;
        if (key.startsWith("m")) {
            int i = index(key);
            if (i < 0 || i >= s.marks().size()) {
                return null;
            }
            NightcrawlerState.Mark m = s.marks().get(i);
            if (!m.dimension().equals(player.level().dimension().location().toString())) {
                player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.other_world")
                        .withStyle(ChatFormatting.RED), true);
                return null;
            }
            target = new Vec3(m.x(), m.y(), m.z());
        } else if (key.startsWith("p")) {
            ServerPlayer other = other(player, key.substring(1));
            if (other == null || other.level() != player.level() || other.isSpectator()) {
                player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.not_here")
                        .withStyle(ChatFormatting.RED), true);
                return null;
            }
            // (beside him, a step behind, so he sees Nightcrawler come out of the smoke before him)
            Vec3 behind = other.position().subtract(flat(other.getLookAngle(), new Vec3(0, 0, 1)).scale(1.4));
            target = fits(player, behind) ? behind : other.position();
        } else {
            return null;
        }
        double d = player.position().distanceTo(target);
        if (d > RANGE) {
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.too_far", (int) d, RANGE)
                    .withStyle(ChatFormatting.RED), true);
            return null;
        }
        if (!fits(player, target)) {
            Vec3 up = target.add(0, 1, 0);
            if (!fits(player, up)) {
                player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.no_room")
                        .withStyle(ChatFormatting.GRAY), true);
                return null;
            }
            target = up;
        }
        return target;
    }

    // ---- N: Teleport People ----

    /** N: takes the people near him along to where he looks. */
    public static boolean carry(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        if (!data.has(HeroAbility.NIGHTCRAWLER_CARRY) || !data.isReady(HeroAbility.NIGHTCRAWLER_CARRY, now)
                || state(player.getUUID()).carryTo != null) {
            return false;
        }
        Vec3 to = lookSpot(player, BAMF_RANGE);
        if (to == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.nightcrawler.no_room")
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        data.startCooldown(HeroAbility.NIGHTCRAWLER_CARRY, now, PLACES_COOLDOWN);
        startCarry(player, to, now);
        return true;
    }

    /** The people he takes along: the creatures and players within {@value #CARRY_RADIUS} blocks, nearest first. */
    public static List<Entity> near(ServerPlayer player) {
        List<Entity> list = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(CARRY_RADIUS), e -> e != player && e.isAlive() && !e.isSpectator()
                        && !isBoss(e) && !e.isPassenger() && !e.getType().is(ModTags.BOSS_MINIONS)
                        && e.distanceTo(player) <= CARRY_RADIUS));
        list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        return list.size() > CARRY_MAX ? list.subList(0, CARRY_MAX) : list;
    }

    static void startCarry(ServerPlayer player, Vec3 to, long now) {
        State state = state(player.getUUID());
        List<UUID> ids = new ArrayList<>();
        for (Entity e : near(player)) {
            ids.add(e.getUUID());
        }
        state.carryTo = to;
        state.carried = ids;
        state.carryAt = now + CARRY_DELAY;
        Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 96,
                new NightcrawlerFxPayload(NightcrawlerFxPayload.GRAB, player.getId(), player.position(), to, ids.size()));
    }

    private static void carryTick(ServerPlayer player, State state, long now) {
        if (state.carryTo == null || now < state.carryAt) {
            return;
        }
        Vec3 to = state.carryTo;
        List<Entity> along = new ArrayList<>();
        for (UUID id : state.carried) {
            Entity e = player.serverLevel().getEntity(id);
            if (e != null && e.isAlive() && e.level() == player.level() && e.distanceTo(player) <= CARRY_RADIUS + 2.0) {
                along.add(e);
            }
        }
        state.carryTo = null;
        state.carried = List.of();
        teleport(player, to, player.getYRot(), along);
    }

    // ---- the shadows, and the players he meets ----

    /** Whether the light where he stands is the dark he hides in. */
    public static boolean inTheDark(ServerPlayer player) {
        BlockPos at = BlockPos.containing(player.getEyePosition());
        return player.level().getMaxLocalRawBrightness(at) <= DARK_LIGHT && !player.isOnFire()
                && !player.hasEffect(MobEffects.GLOWING);
    }

    private static void shadowTick(ServerPlayer player, PowerData data, State state, long now) {
        boolean has = data.has(HeroAbility.NIGHTCRAWLER_SHADOWS);
        if (has) {
            MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
            if (vision == null || vision.isAmbient() && !vision.isVisible() && vision.getDuration() < 300) {
                // (hidden, and long enough that it never flickers as night vision does in its last ten seconds)
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false));
            }
            state.sighted = true;
        }
        boolean dark = has && inTheDark(player);
        if (dark) {
            MobEffectInstance invisible = player.getEffect(MobEffects.INVISIBILITY);
            if (invisible == null || ours(invisible) && invisible.getDuration() < SHADOW_TICKS / 2) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, SHADOW_TICKS, 0, true, false, false));
            }
        } else if (state.shadow) {
            MobEffectInstance invisible = player.getEffect(MobEffects.INVISIBILITY);
            if (invisible != null && ours(invisible)) {
                player.removeEffect(MobEffects.INVISIBILITY);
            }
        }
        if (dark != state.shadow) {
            state.shadow = dark;
            data.set(Live.NIGHTCRAWLER_SHADOW, dark);
            Net.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 64,
                    new NightcrawlerFxPayload(NightcrawlerFxPayload.SHADOW, player.getId(), player.position(), player.position(),
                            dark ? 1 : 0));
        }
    }

    private static boolean ours(MobEffectInstance e) {
        return e.isAmbient() && !e.isVisible() && e.getDuration() <= SHADOW_TICKS;
    }

    private static void dropShadows(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || !state.sighted) {
            return;
        }
        state.sighted = false;
        MobEffectInstance invisible = player.getEffect(MobEffects.INVISIBILITY);
        if (invisible != null && ours(invisible)) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
        MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
        if (vision != null && vision.isAmbient() && !vision.isVisible()) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** Every second: the players near him, in sight, are met (the most recent first). */
    private static void meetTick(ServerPlayer player, long now) {
        if (now % 20 != 0) {
            return;
        }
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        List<NightcrawlerState.Met> met = new ArrayList<>(s.met());
        boolean changed = false;
        for (Player other : player.level().players()) {
            if (other == player || other.isSpectator() || other.distanceTo(player) > MET_RADIUS || !player.hasLineOfSight(other)) {
                continue;
            }
            String id = other.getUUID().toString();
            String name = other.getGameProfile().getName();
            int at = -1;
            for (int i = 0; i < met.size(); i++) {
                if (met.get(i).id().equals(id)) {
                    at = i;
                    break;
                }
            }
            if (at == 0 && met.get(0).name().equals(name)) {
                continue;
            }
            if (at >= 0) {
                met.remove(at);
            }
            met.add(0, new NightcrawlerState.Met(id, name));
            changed = true;
        }
        if (changed) {
            while (met.size() > MAX_MET) {
                met.remove(met.size() - 1);
            }
            ModAttachments.NIGHTCRAWLER.set(player, s.withMet(met));
        }
    }

    /** (For the tests and commands) he has met {@code other}. */
    public static void meet(ServerPlayer player, Player other) {
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.get(player);
        List<NightcrawlerState.Met> met = new ArrayList<>(s.met());
        met.removeIf(m -> m.id().equals(other.getUUID().toString()));
        met.add(0, new NightcrawlerState.Met(other.getUUID().toString(), other.getGameProfile().getName()));
        ModAttachments.NIGHTCRAWLER.set(player, s.withMet(met));
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        State state = state(player.getUUID());
        long now = player.level().getGameTime();
        if (state.lastTick == now) {
            return;
        }
        state.lastTick = now;
        // (3.24.1) how fast he goes, for the spear on his tail (a bamf is no charge)
        Vec3 pos = player.position();
        Vec3 move = state.lastPos == null ? Vec3.ZERO : pos.subtract(state.lastPos);
        state.moves[state.moveIndex] = move.lengthSqr() > 16.0 ? Vec3.ZERO : move;
        state.moveIndex = (state.moveIndex + 1) % SPEED_TICKS;
        state.lastPos = pos;
        if (data.has(HeroAbility.NIGHTCRAWLER_CLIMB)) {
            boolean on = !data.toggle(Toggle.NIGHTCRAWLER_CLIMB_OFF);
            if (data.is(Live.NIGHTCRAWLER_CLIMB) != on) {
                data.set(Live.NIGHTCRAWLER_CLIMB, on);
            }
            com.kolodkingal.enhanced.beast.BeastAbilities.climbSounds(player, data);
        }
        shadowTick(player, data, state, now);
        if (data.has(HeroAbility.NIGHTCRAWLER_CARRY_TO) || data.has(HeroAbility.NIGHTCRAWLER_PLACES)) {
            meetTick(player, now);
        }
        kickTick(player, state, now);
        whipTick(player, state, now);
        lanceTick(player, data, state, now);
        carryTick(player, state, now);
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.NIGHTCRAWLER_SHADOWS)) {
            dropShadows(player);
        }
    }

    // ---- helpers ----

    static boolean mayHurt(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && AreaTargets.mayHurt(player, target, true);
    }

    static boolean isBoss(LivingEntity target) {
        return target.getType().is(ModTags.BOSSES);
    }

    static boolean hurt(ServerPlayer player, LivingEntity target, float amount) {
        return com.kolodkingal.enhanced.thanos.StonePowers.hurt(player.serverLevel(), player, target, DamageTypes.PLAYER_ATTACK, amount, player);
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** The horizontal direction of {@code v} (or of {@code fallback} when {@code v} is straight up or down), length 1. */
    static Vec3 flat(Vec3 v, Vec3 fallback) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        if (f.lengthSqr() < 1.0E-6) {
            f = new Vec3(fallback.x, 0, fallback.z);
        }
        return f.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : f.normalize();
    }

    static float yawOf(Vec3 dir) {
        return (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private static int index(String key) {
        try {
            return Integer.parseInt(key.substring(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Nullable
    private static ServerPlayer other(ServerPlayer player, String id) {
        try {
            return player.server.getPlayerList().getPlayer(UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void drop(ServerPlayer player, ItemStack stack) {
        ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack);
        item.setDefaultPickUpDelay();
        player.level().addFreshEntity(item);
    }

    // ---- for the tests ----

    @Nullable
    public static Vec3 lastArrival(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.lastArrival;
    }

    public static int kicksLanded(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : state.kicksLanded;
    }

    /** (3.24.1) For the tests: the last lash's bonus from the tail's spear (speed) or mace (fall). */
    public static float lastBonus(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0.0F : state.lastBonus;
    }

    public static int lashesLanded(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : state.lashesLanded;
    }

    public static int lancesLanded(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : state.lancesLanded;
    }

    public static boolean kicking(Player player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.kickTarget != null;
    }

    // ---- the end ----

    static void endAll(ServerPlayer player, PowerData data) {
        State state = STATES.get(player.getUUID());
        if (state != null) {
            endKick(state);
            state.whipAt = 0;
            lower(player);
            state.carryTo = null;
            state.carried = List.of();
            state.shadow = false;
        }
        dropShadows(player);
        data.set(Live.NIGHTCRAWLER_CLIMB, false);
        data.set(Live.NIGHTCRAWLER_SHADOW, false);
    }

    /** He died: the weapon on his tail falls where he lies (unless the world keeps inventories). */
    static void onDeath(ServerPlayer player) {
        forget(player.getUUID());
        NightcrawlerState s = ModAttachments.NIGHTCRAWLER.getExisting(player).orElse(null);
        if (s == null || s.tailWeapon().isEmpty()
                || player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        ItemStack weapon = s.tailWeapon().copy();
        ModAttachments.NIGHTCRAWLER.set(player, s.withTailWeapon(ItemStack.EMPTY));
        drop(player, weapon);
    }

    static void forget(UUID id) {
        STATES.remove(id);
    }

    static void clear() {
        STATES.clear();
    }

    private NightcrawlerAbilities() {
    }
}
