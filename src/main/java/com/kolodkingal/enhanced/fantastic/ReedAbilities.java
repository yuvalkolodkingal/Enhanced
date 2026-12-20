package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.SwingAssist;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mister Fantastic, Reed Richards (3.26), as Eilon wrote him:
 * <ul>
 *   <li>R: the <b>stretching punch</b>: his arm stretches out to what he looks at, up to {@link #PUNCH_RANGE} blocks,
 *   and punches it;</li>
 *   <li>his <b>rubber body</b>: punches hurt him less (the rubber takes them), and blasts too ("he can take bombs");
 *   falls never hurt him;</li>
 *   <li>G: the <b>ball</b> (3.27.7: blows knock it away, harmless, instead of going back): he rolls himself into a ball; every blow, shot and arrow that strikes him goes back to
 *   whoever sent it;</li>
 *   <li>V: the <b>stretching neck</b>: his head goes out to where he looks, up to {@link #HEAD_RANGE} blocks, and he
 *   looks from there (the client puts his eyes there) while his body stays still; V again brings it back.</li>
 * </ul>
 */
public final class ReedAbilities {
    public static final double PUNCH_RANGE = 24.0;
    static final float PUNCH_DAMAGE = 10.0F;
    static final int PUNCH_COOLDOWN = 16;
    /** How long the arm is out (ticks): out and back. */
    public static final int PUNCH_TICKS = 8;
    public static final double HEAD_RANGE = 32.0;
    /** How far the head first goes out (then he steers it, 3.26.1, up to {@link #HEAD_RANGE}). */
    public static final double HEAD_START = 16.0;
    /** The most a steered head moves in one step. */
    public static final double HEAD_STEP = 1.5;
    /** What his rubber leaves of a blow, of a blast. */
    public static final float RUBBER_BLOW = 0.4F;
    public static final float RUBBER_BLAST = 0.3F;

    private static final ResourceLocation BODY_HEALTH = Enhanced.id("reed_health");
    private static final ResourceLocation BALL_SPEED = Enhanced.id("reed_ball_speed");
    private static final ResourceLocation HEAD_HOLD = Enhanced.id("reed_head_hold");
    private static final ResourceLocation HEAD_JUMP = Enhanced.id("reed_head_jump");

    /** Where his head is while the neck is out, and since when; when the arm goes back. */
    record Head(Vec3 at, long since) {
    }

    private static final Map<UUID, Head> HEADS = new HashMap<>();
    private static final Map<UUID, Long> ARM_BACK = new HashMap<>();

    // ---- 3.27.2 (Yuval: more of his MCU powers) ----
    /** B: how far his arm reaches for a block to swing on; the pull of the swing; its top speed; its longest. */
    public static final double SWING_RANGE = 32.0;
    public static final double SWING_GRAVITY = 0.07;
    public static final double SWING_MAX_SPEED = 1.9;
    public static final int SWING_MAX_TICKS = 160;
    static final int SWING_COOLDOWN = 6;
    /** Sneak + B: how far the grab reaches, its blow, how long the drag lasts at most, its cooldown. */
    public static final double PULL_RANGE = 24.0;
    static final float PULL_DAMAGE = 4.0F;
    public static final int PULL_TICKS = 14;
    static final int PULL_COOLDOWN = 30;
    /** N: how far the bind reaches, how long it holds, its squeeze (each second), its cooldown after. */
    public static final double WRAP_RANGE = 16.0;
    public static final int WRAP_TICKS = 100;
    static final float WRAP_SQUEEZE = 2.0F;
    static final int WRAP_COOLDOWN = 200;

    /** A swing: where his hand holds, the point he swings about, since when, and his last place (for his speed). */
    record Swing(Vec3 anchor, Vec3 pivot, long since, Vec3 last) {
    }

    /** A creature dragged to him: by whom, until when. */
    record Pull(UUID reed, long until) {
    }

    /** A creature bound: which, where it is held, until when. */
    record Wrap(int target, Vec3 hold, long until) {
    }

    private static final Map<UUID, Swing> SWINGS = new HashMap<>();
    private static final Map<Integer, Pull> PULLS = new HashMap<>();
    private static final Map<UUID, Wrap> WRAPS = new HashMap<>();

    private ReedAbilities() {
    }

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down) {
            if (ability == 4 && data.is(Live.REED_SWINGING)) {
                endSwing(player, data);
            }
            return;
        }
        long now = player.level().getGameTime();
        switch (ability) {
            case 1 -> punch(player, data, now);
            case 2 -> ball(player, data);
            case 3 -> head(player, data);
            case 4 -> {
                if (alt) {
                    pull(player, data, now);
                } else {
                    swing(player, data, now);
                }
            }
            case 5 -> wrap(player, data, now);
            default -> {
            }
        }
    }

    // ---- R: the stretching punch ----

    /** R: the arm stretches out to what he looks at and strikes it. Returns whether he punched. */
    public static boolean punch(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.REED_PUNCH) || !data.isReady(HeroAbility.REED_PUNCH, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.REED_PUNCH, now, PUNCH_COOLDOWN);
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        EntityHitResult hit = Raycasts.entity(player, PUNCH_RANGE, 0.8,
                e -> e instanceof LivingEntity l && FantasticFour.mayHurt(player, l), 1.0F);
        Vec3 fist;
        if (hit != null) {
            LivingEntity target = (LivingEntity) hit.getEntity();
            fist = target.position().add(0, target.getBbHeight() * 0.6, 0);
            float amount = PUNCH_DAMAGE + (float) Math.max(0.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0);
            if (FantasticFour.hurt(player, target, net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK, amount, null)) {
                FantasticFour.push(target, player.position(), 1.6, 0.45, player);
            }
            level.sendParticles(ParticleTypes.CRIT, fist.x, fist.y, fist.z, 12, 0.3, 0.3, 0.3, 0.2);
            level.playSound(null, fist.x, fist.y, fist.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, 0.8F);
        } else {
            BlockHitResult block = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(PUNCH_RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            fist = block.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(PUNCH_RANGE)) : block.getLocation();
            if (block.getType() != HitResult.Type.MISS) {
                level.sendParticles(ParticleTypes.CLOUD, fist.x, fist.y, fist.z, 6, 0.2, 0.2, 0.2, 0.02);
            }
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 0.6F);
        data.set(Live.REED_STRETCHING, true);
        ARM_BACK.put(player.getUUID(), now + PUNCH_TICKS);
        FantasticFour.fx(player, FantasticFxPayload.STRETCH, fist, Vec3.ZERO, PUNCH_TICKS, 0);
        return true;
    }

    // ---- G: the ball ----

    public static void ball(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.REED_BALL)) {
            return;
        }
        boolean on = !data.is(Live.REED_BALL);
        if (on && data.is(Live.REED_HEAD)) {
            endHead(player, data);
        }
        data.set(Live.REED_BALL, on);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.SLIME_SQUISH : SoundEvents.SLIME_JUMP,
                SoundSource.PLAYERS, 1.0F, on ? 0.7F : 1.1F);
        player.displayClientMessage(Component.translatable(on ? "message.enhanced.reed.ball.on" : "message.enhanced.reed.ball.off")
                .withStyle(ChatFormatting.AQUA), true);
        player.refreshDimensions();
    }

    /** Whether the player is Mister Fantastic rolled into his ball. */
    public static boolean balled(Entity entity) {
        return entity instanceof Player player && Powers.get(player).is(Live.REED_BALL);
    }

    /**
     * A blow or a shot struck him in his ball (3.27.7, Yuval: the ball does not dodge; people can hit it and move it): it
     * does him no harm, and the ball flies off the way it was hit, like a ball that is kicked. Returns whether the blow was
     * taken by the ball (always, for a blow or a shot from someone).
     */
    public static boolean bounce(ServerPlayer player, DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        ServerLevel level = player.serverLevel();
        Entity from = direct != null ? direct : attacker;
        if (from == null || from == player) {
            return false;
        }
        if (!(direct instanceof Projectile)) {
            // a blow: harder blows send it further
            double strength = net.minecraft.util.Mth.clamp(0.8 + amount * 0.12, 0.8, 2.4);
            FantasticFour.push(player, from.position(), strength, 0.35, attacker);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.sendParticles(ParticleTypes.ITEM_SLIME, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.4, 0.4, 0.4, 0.1);
        return true;
    }

    /** A shot hits him in his ball: the ball is knocked along the shot's way and the shot drops off it, harmless. */
    public static void reflect(ServerPlayer player, Projectile projectile) {
        Vec3 motion = projectile.getDeltaMovement();
        Vec3 along = new Vec3(motion.x, 0, motion.z);
        if (along.lengthSqr() > 1.0E-4) {
            FantasticFour.push(player, player.position().subtract(along.normalize()), 0.9, 0.25, projectile.getOwner());
        }
        projectile.setDeltaMovement(motion.scale(-0.15).add(0, 0.15, 0));
        projectile.setPos(projectile.position().add(motion.normalize().scale(-0.6)));
        projectile.hurtMarked = true;
        projectile.hasImpulse = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    // ---- V: the stretching neck ----

    public static void head(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.REED_HEAD)) {
            return;
        }
        if (data.is(Live.REED_HEAD)) {
            endHead(player, data);
            return;
        }
        if (data.is(Live.REED_BALL)) {
            ball(player, data);
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(HEAD_START)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double reach = hit.getType() == HitResult.Type.MISS ? HEAD_START : Math.max(1.0, hit.getLocation().distanceTo(eye) - 0.6);
        Vec3 at = eye.add(look.scale(reach));
        HEADS.put(player.getUUID(), new Head(at, player.level().getGameTime()));
        data.set(Live.REED_HEAD, true);
        hold(player, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 0.5F);
        FantasticFour.fx(player, FantasticFxPayload.HEAD, at, Vec3.ZERO, 1, 0);
    }

    static void endHead(ServerPlayer player, PowerData data) {
        HEADS.remove(player.getUUID());
        data.set(Live.REED_HEAD, false);
        hold(player, false);
        FantasticFour.fx(player, FantasticFxPayload.HEAD, player.getEyePosition(), Vec3.ZERO, 0, 0);
    }

    /**
     * 3.26.1 (Yuval): he steers his head (the movement keys move it, his body stays) until he calls it back. Refused when
     * the neck is not out, the step is too long, the head would leave its reach or go into a block. Returns whether it moved.
     */
    public static boolean steerHead(ServerPlayer player, Vec3 to) {
        Head head = HEADS.get(player.getUUID());
        if (head == null || !Powers.get(player).is(Live.REED_HEAD) || !Double.isFinite(to.x + to.y + to.z)
                || head.at().distanceTo(to) > HEAD_STEP + 0.01 || to.distanceTo(player.getEyePosition()) > HEAD_RANGE) {
            return false;
        }
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(to);
        if (!player.level().getBlockState(pos).getCollisionShape(player.level(), pos).isEmpty()) {
            return false;
        }
        HEADS.put(player.getUUID(), new Head(to, head.since()));
        FantasticFour.fx(player, FantasticFxPayload.HEAD, to, Vec3.ZERO, 1, 0);
        return true;
    }

    /** Where his head is while the neck is out (the tests'), or null. */
    public static Vec3 headAt(Player player) {
        Head head = HEADS.get(player.getUUID());
        return head == null ? null : head.at();
    }

    /** His body stays where it is while he looks from his head. */
    private static void hold(ServerPlayer player, boolean on) {
        FantasticFour.setModifier(player, Attributes.MOVEMENT_SPEED, HEAD_HOLD, -1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        FantasticFour.setModifier(player, Attributes.JUMP_STRENGTH, HEAD_JUMP, -1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    // ---- B: the stretch swing (3.27.2) ----

    /** The swing's numbers for Web Assist. */
    public static SwingAssist.Params swingParams() {
        return new SwingAssist.Params(SWING_RANGE, SWING_GRAVITY, SWING_MAX_SPEED);
    }

    /**
     * Where his arm takes hold (Yuval: like Spider-Man's web, Web Assist finding the best thing near, and only ever a
     * block, never the air): the assist's choice with no open-land fallback, or null.
     */
    @org.jetbrains.annotations.Nullable
    public static SwingAssist.Anchor anchorFor(Player player, Vec3 velocity) {
        Vec3 look = player.getLookAngle();
        if (player.onGround()) {
            velocity = SwingAssist.hop(velocity, player.position(), player.position().add(look.scale(10.0)), look, 0.35, 0.3);
        }
        SwingAssist.Anchor anchor = SwingAssist.choose(player.level(), player, player.position(), look, velocity, swingParams(),
                SwingAssist.OpenLand.NONE, null);
        if (anchor != null && anchor.kind() == SwingAssist.Kind.BLOCK) {
            return anchor;
        }
        // (nothing the assist likes: the block he aims at, if it is in reach and above his feet)
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(look.scale(SWING_RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().y > player.getY() + 2.0) {
            Vec3 point = hit.getLocation();
            Vec3 centre = player.position().add(0, SwingAssist.CENTRE, 0);
            return new SwingAssist.Anchor(point, hit.getDirection(), SwingAssist.Kind.BLOCK, point,
                    Math.max(SwingAssist.MIN_ROPE, centre.distanceTo(point)), 0.0);
        }
        return null;
    }

    public static boolean swing(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.REED_SWING) || !data.isReady(HeroAbility.REED_SWING, now)) {
            return false;
        }
        if (data.is(Live.REED_BALL)) {
            ball(player, data);
        }
        if (data.is(Live.REED_HEAD)) {
            endHead(player, data);
        }
        Vec3 velocity = player.position().subtract(player.xo, player.yo, player.zo);
        SwingAssist.Anchor anchor = anchorFor(player, velocity);
        if (anchor == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.reed.swing.none").withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        data.startCooldown(HeroAbility.REED_SWING, now, SWING_COOLDOWN);
        hold(player, anchor, now);
        data.set(Live.REED_SWINGING, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 1.3F);
        return true;
    }

    private static void hold(ServerPlayer player, SwingAssist.Anchor anchor, long now) {
        SWINGS.put(player.getUUID(), new Swing(anchor.point(), anchor.pivot(), now, player.position()));
        FantasticFour.fx(player, FantasticFxPayload.SWING, anchor.point(), anchor.pivot(), 1, 0);
        player.serverLevel().playSound(null, anchor.point().x, anchor.point().y, anchor.point().z, SoundEvents.SLIME_BLOCK_PLACE,
                SoundSource.PLAYERS, 0.8F, 0.9F);
    }

    static void endSwing(ServerPlayer player, PowerData data) {
        SWINGS.remove(player.getUUID());
        data.set(Live.REED_SWINGING, false);
        player.fallDistance = 0.0F;
        FantasticFour.fx(player, FantasticFxPayload.SWING, player.position(), Vec3.ZERO, 0, 0);
    }

    /** Where his hand holds while he swings (the tests'), or null. */
    public static Vec3 swingAnchor(Player player) {
        Swing swing = SWINGS.get(player.getUUID());
        return swing == null ? null : swing.anchor();
    }

    private static void swingTick(ServerPlayer player, PowerData data, long now) {
        Swing swing = SWINGS.get(player.getUUID());
        if (swing == null) {
            data.set(Live.REED_SWINGING, false);
            return;
        }
        player.fallDistance = 0.0F;
        Vec3 velocity = player.position().subtract(swing.last());
        int age = (int) (now - swing.since());
        Vec3 centre = player.position().add(0, SwingAssist.CENTRE, 0);
        net.minecraft.core.BlockPos behind = net.minecraft.core.BlockPos.containing(swing.anchor());
        boolean lost = player.level().getBlockState(behind).isAir() && player.level().getBlockState(
                net.minecraft.core.BlockPos.containing(swing.anchor().add(player.getLookAngle().scale(0.05)))).isAir();
        if (age > SWING_MAX_TICKS || centre.distanceTo(swing.anchor()) > SWING_RANGE * 1.5 + 4.0 || (player.onGround() && age > 12)) {
            endSwing(player, data);
            return;
        }
        // (Web Assist again: past the bottom and rising, still holding B, the other arm takes the next hold and on he swings)
        if (age >= 8 && SwingAssist.releaseNow(swing.pivot(), centre, velocity, age)) {
            SwingAssist.Anchor next = anchorFor(player, velocity);
            if (next != null && next.point().distanceToSqr(swing.anchor()) > 4.0) {
                hold(player, next, now);
                return;
            }
        }
        SWINGS.put(player.getUUID(), new Swing(swing.anchor(), swing.pivot(), swing.since(), player.position()));
        if (lost && age > 2) {
            endSwing(player, data);
        }
    }

    // ---- Sneak + B: the stretch grab (3.27.2) ----

    /** The creature his stretching arm goes for: the one he aims at, or the nearest one ahead (the assist's way). */
    @org.jetbrains.annotations.Nullable
    static LivingEntity reachFor(ServerPlayer player, double range) {
        EntityHitResult hit = Raycasts.entity(player, range, 1.0,
                e -> e instanceof LivingEntity l && l.isAlive() && FantasticFour.mayHurt(player, l), 1.0F);
        if (hit != null) {
            return (LivingEntity) hit.getEntity();
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                e -> e != player && e.isAlive() && FantasticFour.mayHurt(player, e))) {
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double d = to.length();
            if (d > range || d < 0.5) {
                continue;
            }
            double dot = to.scale(1.0 / d).dot(look);
            if (dot < 0.8 || !player.hasLineOfSight(e)) {
                continue;
            }
            double score = d * (2.0 - dot);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    public static boolean pull(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.REED_SWING) || !data.isReady(HeroAbility.REED_PULL, now)) {
            return false;
        }
        LivingEntity target = reachFor(player, PULL_RANGE);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.reed.pull.none").withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        data.startCooldown(HeroAbility.REED_PULL, now, PULL_COOLDOWN);
        FantasticFour.hurt(player, target, DamageTypes.PLAYER_ATTACK, PULL_DAMAGE, null);
        PULLS.put(target.getId(), new Pull(player.getUUID(), now + PULL_TICKS));
        FantasticFour.fx(player, FantasticFxPayload.PULL, target.position(), Vec3.ZERO, target.getId(), PULL_TICKS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 0.7F);
        return true;
    }

    private static void pullTick(ServerLevel level, long now) {
        java.util.Iterator<Map.Entry<Integer, Pull>> it = PULLS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Pull> e = it.next();
            Entity target = level.getEntity(e.getKey());
            Player reed = level.getPlayerByUUID(e.getValue().reed());
            if (target == null) {
                if (now > e.getValue().until() + 40) {
                    it.remove();
                }
                continue;
            }
            if (reed == null || !target.isAlive() || now > e.getValue().until() || target.distanceTo(reed) < 2.2) {
                target.setDeltaMovement(target.getDeltaMovement().scale(0.2));
                target.hurtMarked = true;
                it.remove();
                continue;
            }
            Vec3 to = reed.position().add(reed.getLookAngle().scale(1.2)).subtract(target.position());
            Vec3 v = to.normalize().scale(Math.min(1.4, to.length() * 0.35 + 0.4));
            target.setDeltaMovement(v.x, v.y + 0.08, v.z);
            target.hurtMarked = true;
            target.fallDistance = 0.0F;
        }
    }

    // ---- N: the rubber bind (3.27.2) ----

    public static boolean wrap(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.REED_WRAP)) {
            return false;
        }
        if (data.is(Live.REED_WRAPPING)) {
            endWrap(player, data, now);
            return true;
        }
        if (!data.isReady(HeroAbility.REED_WRAP, now)) {
            return false;
        }
        LivingEntity target = reachFor(player, WRAP_RANGE);
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.enhanced.reed.wrap.none").withStyle(ChatFormatting.AQUA), true);
            return false;
        }
        WRAPS.put(player.getUUID(), new Wrap(target.getId(), target.position(), now + WRAP_TICKS));
        data.set(Live.REED_WRAPPING, true);
        FantasticFour.fx(player, FantasticFxPayload.WRAP, target.position(), Vec3.ZERO, target.getId(), 1);
        player.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.2F, 0.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.reed.wrap.on", target.getDisplayName())
                .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    static void endWrap(ServerPlayer player, PowerData data, long now) {
        Wrap wrap = WRAPS.remove(player.getUUID());
        data.set(Live.REED_WRAPPING, false);
        data.startCooldown(HeroAbility.REED_WRAP, now, WRAP_COOLDOWN);
        FantasticFour.fx(player, FantasticFxPayload.WRAP, wrap == null ? player.position() : wrap.hold(), Vec3.ZERO,
                wrap == null ? -1 : wrap.target(), 0);
    }

    /** The creature he holds bound (the tests'), or -1. */
    public static int wrapped(Player player) {
        Wrap wrap = WRAPS.get(player.getUUID());
        return wrap == null ? -1 : wrap.target();
    }

    private static void wrapTick(ServerPlayer player, PowerData data, long now) {
        Wrap wrap = WRAPS.get(player.getUUID());
        Entity e = wrap == null ? null : player.level().getEntity(wrap.target());
        if (!(e instanceof LivingEntity target) || !target.isAlive() || now >= wrap.until() || target.distanceTo(player) > WRAP_RANGE + 8) {
            endWrap(player, data, now);
            return;
        }
        // held fast where it was caught: no step, no jump, no flight
        if (target.position().distanceToSqr(wrap.hold()) > 0.04) {
            target.teleportTo(wrap.hold().x, Math.min(target.getY(), wrap.hold().y), wrap.hold().z);
        }
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.hurtMarked = true;
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            mob.getNavigation().stop();
        }
        if ((now - (wrap.until() - WRAP_TICKS)) % 20 == 19) {
            FantasticFour.hurt(player, target, DamageTypes.PLAYER_ATTACK, WRAP_SQUEEZE, null);
            player.serverLevel().sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
        }
        if (player.tickCount % 40 == 0) {
            FantasticFour.fx(player, FantasticFxPayload.WRAP, wrap.hold(), Vec3.ZERO, wrap.target(), 1);
        }
    }

    // ---- his body ----

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean body = data.has(HeroAbility.REED_RUBBER);
        FantasticFour.setModifier(player, Attributes.MAX_HEALTH, BODY_HEALTH, 6.0, body);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /**
     * What his rubber body leaves of a blow (Eilon: "he takes punches better with his rubber body, and bombs too"): a
     * punch or a weapon {@link #RUBBER_BLOW}, a blast {@link #RUBBER_BLAST}, a fall nothing.
     */
    public static float rubber(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
            return 0.0F;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            return amount * RUBBER_BLAST;
        }
        Entity direct = source.getDirectEntity();
        if (direct != null && direct == source.getEntity() && direct instanceof LivingEntity) {
            return amount * RUBBER_BLOW;
        }
        return amount;
    }

    // ---- every tick ----

    static void tick(ServerPlayer player, PowerData data) {
        long now = player.level().getGameTime();
        Long back = ARM_BACK.get(player.getUUID());
        if (back != null && now >= back) {
            ARM_BACK.remove(player.getUUID());
            data.set(Live.REED_STRETCHING, false);
        }
        boolean ball = data.is(Live.REED_BALL);
        FantasticFour.setModifier(player, Attributes.MOVEMENT_SPEED, BALL_SPEED, 0.5, ball, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (ball) {
            player.fallDistance = 0.0F;
        }
        if (data.is(Live.REED_SWINGING)) {
            swingTick(player, data, now);
        }
        if (data.is(Live.REED_WRAPPING)) {
            wrapTick(player, data, now);
        }
        if (!PULLS.isEmpty()) {
            pullTick(player.serverLevel(), now);
        }
        if (data.is(Live.REED_HEAD)) {
            Head head = HEADS.get(player.getUUID());
            if (head == null || head.at().distanceToSqr(player.getEyePosition()) > (HEAD_RANGE + 4) * (HEAD_RANGE + 4)) {
                endHead(player, data);
            } else if (player.tickCount % 40 == 0) {
                // (again now and then, for whoever came near since)
                FantasticFour.fx(player, FantasticFxPayload.HEAD, head.at(), Vec3.ZERO, 1, 0);
            }
        }
    }

    static void endAll(ServerPlayer player, PowerData data) {
        if (data.is(Live.REED_HEAD)) {
            endHead(player, data);
        }
        hold(player, false);
        if (data.is(Live.REED_SWINGING)) {
            endSwing(player, data);
        }
        if (data.is(Live.REED_WRAPPING)) {
            endWrap(player, data, player.level().getGameTime());
        }
        data.set(Live.REED_BALL, false);
        data.set(Live.REED_STRETCHING, false);
        FantasticFour.setModifier(player, Attributes.MOVEMENT_SPEED, BALL_SPEED, 0, false);
        FantasticFour.setModifier(player, Attributes.MAX_HEALTH, BODY_HEALTH, 0, false);
        forget(player.getUUID());
        player.refreshDimensions();
    }

    static void forget(UUID player) {
        HEADS.remove(player);
        ARM_BACK.remove(player);
        SWINGS.remove(player);
        WRAPS.remove(player);
        PULLS.values().removeIf(p -> p.reed().equals(player));
    }

    static void clear() {
        HEADS.clear();
        ARM_BACK.clear();
        SWINGS.clear();
        WRAPS.clear();
        PULLS.clear();
    }

    /** Whether a power is Mister Fantastic's. */
    static boolean is(Power power) {
        return power == Power.MISTER_FANTASTIC;
    }
}
