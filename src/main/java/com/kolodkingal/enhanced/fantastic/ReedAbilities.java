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
    /** (3.34.3) When B went down for his swing, and who is being pulled to his hold (since when). */
    private static final Map<UUID, Long> PRESSED = new HashMap<>();
    private static final Map<UUID, Long> GRAPPLES = new HashMap<>();
    /** B let go within this many ticks of the press: a grapple, not a swing. */
    public static final int GRAPPLE_TAP = 6;
    /** A grapple ends this near the hold (blocks from his middle), or after this many ticks at most. */
    public static final double GRAPPLE_ARRIVE = 2.2;
    public static final int GRAPPLE_MAX_TICKS = 40;
    private static final Map<Integer, Pull> PULLS = new HashMap<>();
    private static final Map<UUID, Wrap> WRAPS = new HashMap<>();

    /**
     * (3.34.3, Yuval: "remove that weird slime effect, in the colour of Mister Fantastic") the specks his rubber body
     * throws off where it lands or strikes: his suit's blue, not slime green.
     */
    public static final net.minecraft.core.particles.DustParticleOptions RUBBER =
            new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.08F, 0.5F, 0.69F), 1.3F);

    private ReedAbilities() {
    }

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        long now = player.level().getGameTime();
        if (!down) {
            if (ability == 4 && data.is(Live.REED_SWINGING) && !GRAPPLES.containsKey(player.getUUID())) {
                // (3.34.3, Yuval: "grapple or swing, depending on how you use it") a tap of B pulls him to the hold; a
                // hold of B swings him from it
                Long pressed = PRESSED.get(player.getUUID());
                if (pressed != null && now - pressed <= GRAPPLE_TAP && SWINGS.containsKey(player.getUUID())) {
                    grapple(player, now);
                } else {
                    endSwing(player, data);
                }
            }
            if (ability == 1) {
                release(player, data, now);
            }
            return;
        }
        switch (ability) {
            case 1 -> windUp(player, data, now);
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

    /** (3.30, Yuval: the feeling) R held: how long the arm winds up to its strongest punch, and the longest it is held. */
    public static final int CHARGE_TICKS = 20;
    static final int CHARGE_HOLD_MAX = 60;
    /** A wound-up punch at its strongest: this much more damage, this much further thrown. */
    static final float CHARGE_DAMAGE = 0.9F;
    static final double CHARGE_PUSH = 2.0;

    /** Since when each one winds up his punch (R held). */
    private static final Map<UUID, Long> WINDS = new HashMap<>();

    /** A blow on its way: the fist lands at {@code at} on tick {@code when}; {@code target} (or -1, a block) takes it. */
    record Blow(UUID reed, ServerLevel level, int target, Vec3 at, long when, float amount, double push, float charge) {
    }

    private static final java.util.List<Blow> BLOWS = new java.util.ArrayList<>();

    /** R down: he draws his arm back, winding it up (the longer he holds R, the harder the punch). */
    static void windUp(ServerPlayer player, PowerData data, long now) {
        if (!data.has(HeroAbility.REED_PUNCH) || !data.isReady(HeroAbility.REED_PUNCH, now) || WINDS.containsKey(player.getUUID())) {
            return;
        }
        WINDS.put(player.getUUID(), now);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 0.8F, 0.7F);
        FantasticFour.fx(player, FantasticFxPayload.WIND, player.position(), Vec3.ZERO, 1, 0);
    }

    /** How wound up his punch is, 0 (a tap) to 1 (held {@link #CHARGE_TICKS}). */
    public static float charge(Player player, long now) {
        Long since = WINDS.get(player.getUUID());
        return since == null ? 0.0F : net.minecraft.util.Mth.clamp((now - since - 3) / (float) CHARGE_TICKS, 0.0F, 1.0F);
    }

    /** R up: the punch goes, as hard as he wound it. */
    static void release(ServerPlayer player, PowerData data, long now) {
        if (!WINDS.containsKey(player.getUUID())) {
            return;
        }
        float charge = charge(player, now);
        WINDS.remove(player.getUUID());
        FantasticFour.fx(player, FantasticFxPayload.WIND, player.position(), Vec3.ZERO, 0, 0);
        punch(player, data, now, charge);
    }

    /** R: the arm stretches out to what he looks at and strikes it (a tap). Returns whether he punched. */
    public static boolean punch(ServerPlayer player, PowerData data, long now) {
        return punch(player, data, now, 0.0F);
    }

    /**
     * The arm shoots out to what he looks at and strikes it when the fist gets there (3.30: a long punch takes a moment
     * to arrive, then snaps back), harder and further the more it was wound up ({@code charge} 0 to 1).
     */
    public static boolean punch(ServerPlayer player, PowerData data, long now, float charge) {
        if (!data.has(HeroAbility.REED_PUNCH) || !data.isReady(HeroAbility.REED_PUNCH, now)) {
            return false;
        }
        data.startCooldown(HeroAbility.REED_PUNCH, now, PUNCH_COOLDOWN);
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        EntityHitResult hit = Raycasts.entity(player, PUNCH_RANGE, 0.8 + charge * 0.4,
                e -> e instanceof LivingEntity l && FantasticFour.mayHurt(player, l), 1.0F);
        Vec3 fist;
        int target = -1;
        if (hit != null) {
            LivingEntity victim = (LivingEntity) hit.getEntity();
            fist = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
            target = victim.getId();
        } else {
            BlockHitResult block = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(PUNCH_RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            fist = block.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(PUNCH_RANGE)) : block.getLocation();
            target = block.getType() == HitResult.Type.MISS ? -2 : -1;
        }
        // (the fist flies about ten blocks a tick: a near blow lands at once, a far one a moment later)
        int travel = travel(eye.distanceTo(fist));
        float amount = (PUNCH_DAMAGE + (float) Math.max(0.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE) - 1.0)) * (1.0F + CHARGE_DAMAGE * charge);
        Blow blow = new Blow(player.getUUID(), player.serverLevel(), target, fist, now + travel, amount, 1.6 + CHARGE_PUSH * charge, charge);
        if (travel == 0) {
            land(level, blow);
        } else {
            BLOWS.add(blow);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F,
                0.75F - 0.25F * charge);
        data.set(Live.REED_STRETCHING, true);
        int life = PUNCH_TICKS + travel * 2;
        ARM_BACK.put(player.getUUID(), now + life);
        FantasticFour.fx(player, FantasticFxPayload.STRETCH, fist, new Vec3(charge, 0, 0), life, travel);
        return true;
    }

    /** How many ticks the fist takes to get {@code distance} blocks out (0: it lands now). */
    public static int travel(double distance) {
        return distance < 5.0 ? 0 : Math.min(3, (int) Math.ceil((distance - 5.0) / 7.0));
    }

    /** The fist gets there: the blow lands on what it was thrown at (if it is still in the way), or on the block. */
    private static void land(ServerLevel level, Blow blow) {
        ServerPlayer reed = (ServerPlayer) level.getPlayerByUUID(blow.reed());
        Vec3 fist = blow.at();
        boolean struck = false;
        if (reed != null && blow.target() >= 0 && level.getEntity(blow.target()) instanceof LivingEntity victim && victim.isAlive()
                && victim.getBoundingBox().inflate(1.5).contains(fist)) {
            fist = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
            if (FantasticFour.hurt(reed, victim, DamageTypes.PLAYER_ATTACK, blow.amount(), null)) {
                FantasticFour.push(victim, reed.position(), blow.push(), 0.45 + 0.2 * blow.charge(), reed);
            }
            level.sendParticles(ParticleTypes.CRIT, fist.x, fist.y, fist.z, 12 + (int) (18 * blow.charge()), 0.3, 0.3, 0.3, 0.2);
            level.playSound(null, fist.x, fist.y, fist.z, blow.charge() > 0.6F ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    SoundSource.PLAYERS, 1.2F, 0.8F);
            struck = true;
        } else if (blow.target() == -1) {
            level.sendParticles(ParticleTypes.CLOUD, fist.x, fist.y, fist.z, 6, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, fist.x, fist.y, fist.z, SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 0.9F, 0.8F);
            struck = true;
        }
        if (reed != null && struck) {
            FantasticFour.fx(reed, FantasticFxPayload.IMPACT, fist, Vec3.ZERO, Math.round(100 * (0.35F + 0.65F * blow.charge())),
                    blow.target() >= 0 ? 1 : 0);
        }
    }

    /**
     * (3.30) The flying fists that reach their mark now, every level's (run by the server's tick, so a blow lands even when
     * the one who threw it is not ticked as a player).
     */
    public static void serverTick() {
        if (BLOWS.isEmpty()) {
            return;
        }
        java.util.List<Blow> due = new java.util.ArrayList<>();
        java.util.Iterator<Blow> it = BLOWS.iterator();
        while (it.hasNext()) {
            Blow b = it.next();
            if (b.level().getGameTime() >= b.when()) {
                it.remove();
                due.add(b);
            }
        }
        for (Blow b : due) {
            land(b.level(), b);
        }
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
        level.sendParticles(RUBBER, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.4, 0.4, 0.4, 0.1);
        return true;
    }

    /**
     * (3.34.3, Yuval: "the ball only immune to physical, not magic and other things") A blow, a weapon or a thrown or shot
     * thing: what the rubber ball shrugs off (it is still knocked away). Magic, energy, the mind, fire, frost, lightning
     * and explosions are not physical: they hurt him in his ball as anywhere.
     */
    public static boolean physical(DamageSource source) {
        if (source.is(net.minecraft.tags.DamageTypeTags.WITCH_RESISTANT_TO) || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || source.is(net.minecraft.tags.DamageTypeTags.IS_LIGHTNING)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING)
                || source.is(com.kolodkingal.enhanced.registry.ModTags.MAGIC_DAMAGE) || source.is(com.kolodkingal.enhanced.registry.ModTags.ENERGY_DAMAGE)
                || source.is(com.kolodkingal.enhanced.registry.ModTags.MIND_POWER) || source.is(com.kolodkingal.enhanced.registry.ModTags.DARK_MAGIC)) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        // a creature's own blow, or a thing that flew into him (an arrow, a trident, a thrown boulder)
        return direct instanceof LivingEntity || direct instanceof Projectile
                || direct != null && direct == source.getEntity();
    }

    /** (3.34.3) Whether a shot is a thing (an arrow, a dagger, a boulder) the ball knocks off, not magic, fire or energy. */
    public static boolean physicalShot(Projectile projectile) {
        return !(projectile instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile)
                && !(projectile instanceof com.kolodkingal.enhanced.doom.DoomBoltEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.hydra.HydraBoltEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.ironman.IronMissileEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.entity.JimFireballEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.entity.MjolnirFragmentEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.thanos.ThanosOrbEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.thanos.ThanosMeteorEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.ultron.UltronBoltEntity)
                && !(projectile instanceof com.kolodkingal.enhanced.gambit.ChargedItemEntity);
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
        PRESSED.put(player.getUUID(), now);
        GRAPPLES.remove(player.getUUID());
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

    /** (3.34.3) B tapped: his arm pulls him in to the block it holds, as a grappling hook would. */
    private static void grapple(ServerPlayer player, long now) {
        Swing swing = SWINGS.get(player.getUUID());
        GRAPPLES.put(player.getUUID(), now);
        FantasticFour.fx(player, FantasticFxPayload.SWING, swing.anchor(), swing.anchor(), 2, 0);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    /** Whether he is being pulled in to his hold now (the tests'). */
    /** (Tests) B has been held since this tick (a swing held long enough is let go of, not turned into a grapple). */
    public static void heldSince(Player player, long tick) {
        PRESSED.put(player.getUUID(), tick);
    }

    public static boolean grappling(Player player) {
        return GRAPPLES.containsKey(player.getUUID());
    }

    static void endSwing(ServerPlayer player, PowerData data) {
        GRAPPLES.remove(player.getUUID());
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

    /** Whether a block is there at {@code point} (on a face of it: any block within a hair of it). */
    static boolean heldBlock(net.minecraft.world.level.Level level, Vec3 point) {
        double e = 0.08;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(point.add(dx * e, dy * e, dz * e));
                    if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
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
        // (3.34.3, Yuval: "swing like Spider-Man, so you can move around with it") the hold is lost only when no block is
        // left at the point he holds (it was tested a step toward where he looked: looking ahead past a hold behind him
        // found only air, and let go of every swing after a moment)
        boolean lost = !heldBlock(player.level(), swing.anchor());
        Long pulled = GRAPPLES.get(player.getUUID());
        if (pulled != null) {
            if (centre.distanceTo(swing.anchor()) < GRAPPLE_ARRIVE || now - pulled > GRAPPLE_MAX_TICKS || lost) {
                endSwing(player, data);
            } else {
                SWINGS.put(player.getUUID(), new Swing(swing.anchor(), swing.pivot(), swing.since(), player.position()));
            }
            return;
        }
        if (player.onGround() && age > 12) {
            // (3.34.3, Yuval: "so you could actually move around with it") back on the ground with B still held, he
            // springs off on the next hold ahead, as Spider-Man's next web goes out; only with none does the swing end
            SwingAssist.Anchor next = anchorFor(player, player.getLookAngle().scale(0.4));
            if (next != null) {
                hold(player, next, now);
            } else {
                endSwing(player, data);
            }
            return;
        }
        if (age > SWING_MAX_TICKS || centre.distanceTo(swing.anchor()) > SWING_RANGE * 1.5 + 4.0) {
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
            fling(player, data, now);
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

    /** (3.30) How hard N again throws what he held bound; what it takes when it hits something. */
    public static final double FLING_SPEED = 1.9;
    static final float FLING_DAMAGE = 6.0F;
    static final int FLING_TICKS = 40;

    /** A creature thrown: by whom, since when. */
    record Fling(UUID reed, long since) {
    }

    private static final Map<Integer, Fling> FLUNG = new HashMap<>();

    /**
     * (3.30, Yuval: as interactive as possible) N again while he holds a creature bound: he swings it round and throws it
     * where he looks; it is hurt when it strikes the ground or a wall.
     */
    static void fling(ServerPlayer player, PowerData data, long now) {
        Wrap wrap = WRAPS.get(player.getUUID());
        Entity e = wrap == null ? null : player.level().getEntity(wrap.target());
        endWrap(player, data, now);
        if (!(e instanceof LivingEntity target) || !target.isAlive()) {
            return;
        }
        Vec3 look = player.getLookAngle();
        Vec3 v = look.scale(FLING_SPEED).add(0, 0.35, 0);
        target.setDeltaMovement(v);
        target.hurtMarked = true;
        target.hasImpulse = true;
        FLUNG.put(target.getId(), new Fling(player.getUUID(), now));
        player.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.3F, 0.5F);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
        FantasticFour.fx(player, FantasticFxPayload.FLING, target.position(), v, target.getId(), 8);
    }

    /** Whether a creature is flying, thrown by Reed (the tests'). */
    public static boolean flung(Entity entity) {
        return FLUNG.containsKey(entity.getId());
    }

    private static void flingTick(ServerPlayer player, long now) {
        java.util.Iterator<Map.Entry<Integer, Fling>> it = FLUNG.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Fling> e = it.next();
            if (!e.getValue().reed().equals(player.getUUID())) {
                continue;
            }
            long age = now - e.getValue().since();
            Entity target = player.level().getEntity(e.getKey());
            if (!(target instanceof LivingEntity living) || !living.isAlive() || age > FLING_TICKS) {
                it.remove();
                continue;
            }
            if (age > 2 && (living.horizontalCollision || living.onGround() || living.isInWater())) {
                it.remove();
                if (!living.isInWater()) {
                    FantasticFour.hurt(player, living, DamageTypes.PLAYER_ATTACK, FLING_DAMAGE, null);
                    player.serverLevel().sendParticles(ParticleTypes.EXPLOSION, living.getX(), living.getY() + 0.5, living.getZ(), 1, 0, 0, 0, 0);
                    player.level().playSound(null, living.getX(), living.getY(), living.getZ(), SoundEvents.GENERIC_SMALL_FALL,
                            SoundSource.PLAYERS, 1.2F, 0.6F);
                }
                living.fallDistance = 0.0F;
            }
        }
    }

    // ---- 3.30: the rubber body moving him (his own client moves him; the server tells the others) ----

    /** Who glides spread out like a parachute (the fall does not count meanwhile). */
    private static final java.util.Set<UUID> GLIDERS = new java.util.HashSet<>();
    /** When each creature was last struck by his rolling ball. */
    private static final Map<Integer, Long> RAMMED = new HashMap<>();
    static final float RAM_DAMAGE = 3.0F;

    /** His client glided or bounced him ({@link com.kolodkingal.enhanced.network.ReedMovePayload}). */
    public static void moved(ServerPlayer player, int kind, int value) {
        PowerData data = Powers.get(player);
        if (!data.has(HeroAbility.REED_RUBBER)) {
            return;
        }
        if (kind == com.kolodkingal.enhanced.network.ReedMovePayload.GLIDE) {
            boolean on = value == 1 && !player.onGround();
            if (on ? GLIDERS.add(player.getUUID()) : GLIDERS.remove(player.getUUID())) {
                player.fallDistance = 0.0F;
                if (on) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELYTRA_FLYING,
                            SoundSource.PLAYERS, 0.25F, 1.6F);
                }
                FantasticFour.fx(player, FantasticFxPayload.BOUNCE, player.position(), Vec3.ZERO, on ? -1 : -2, 0);
            }
        } else if (kind == com.kolodkingal.enhanced.network.ReedMovePayload.BOUNCE) {
            int strength = net.minecraft.util.Mth.clamp(value, 0, 100);
            player.fallDistance = 0.0F;
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_JUMP_SMALL,
                    SoundSource.PLAYERS, 0.6F + strength / 100.0F, 1.3F - strength / 250.0F);
            player.serverLevel().sendParticles(RUBBER, player.getX(), player.getY() + 0.1, player.getZ(),
                    4 + strength / 8, 0.4, 0.05, 0.4, 0.1);
            FantasticFour.fx(player, FantasticFxPayload.BOUNCE, player.position(), Vec3.ZERO, strength, 0);
        }
    }

    /** Whether he glides spread out (the tests'). */
    public static boolean gliding(Player player) {
        return GLIDERS.contains(player.getUUID());
    }

    /** (3.30) His ball rolling fast into a creature knocks it over. */
    private static void ramTick(ServerPlayer player, long now) {
        Vec3 v = player.position().subtract(player.xo, player.yo, player.zo);
        double speed = Math.sqrt(v.x * v.x + v.z * v.z);
        if (speed < 0.28) {
            return;
        }
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(0.35).expandTowards(v),
                e -> e != player && e.isAlive() && FantasticFour.mayHurt(player, e))) {
            Long last = RAMMED.get(e.getId());
            if (last != null && now - last < 15) {
                continue;
            }
            RAMMED.put(e.getId(), now);
            FantasticFour.hurt(player, e, DamageTypes.PLAYER_ATTACK, RAM_DAMAGE + (float) (speed * 6.0), null);
            FantasticFour.push(e, player.position(), 0.8 + speed * 2.0, 0.35, player);
            player.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.SLIME_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, 0.7F);
            player.serverLevel().sendParticles(RUBBER, e.getX(), e.getY() + 0.5, e.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        }
        if (RAMMED.size() > 64) {
            RAMMED.values().removeIf(t -> now - t > 40);
        }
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
            player.serverLevel().sendParticles(RUBBER, target.getX(), target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
        }
        if (player.tickCount % 40 == 0) {
            FantasticFour.fx(player, FantasticFxPayload.WRAP, wrap.hold(), Vec3.ZERO, wrap.target(), 1);
        }
    }

    // ---- his body ----

    /** (3.30) How much further his stretching arms reach to mine, build, open and strike by hand. */
    public static final double REACH_BONUS = 6.0;
    private static final ResourceLocation BLOCK_REACH = Enhanced.id("reed_block_reach");
    private static final ResourceLocation ENTITY_REACH = Enhanced.id("reed_entity_reach");

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean body = data.has(HeroAbility.REED_RUBBER);
        FantasticFour.setModifier(player, Attributes.MAX_HEALTH, BODY_HEALTH, 6.0, body);
        FantasticFour.setModifier(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH, REACH_BONUS, body);
        FantasticFour.setModifier(player, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH, REACH_BONUS * 0.5, body);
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
        Long wind = WINDS.get(player.getUUID());
        if (wind != null && now - wind > CHARGE_HOLD_MAX) {
            release(player, data, now);
        }
        Long back = ARM_BACK.get(player.getUUID());
        if (back != null && now >= back) {
            ARM_BACK.remove(player.getUUID());
            data.set(Live.REED_STRETCHING, false);
        }
        boolean ball = data.is(Live.REED_BALL);
        FantasticFour.setModifier(player, Attributes.MOVEMENT_SPEED, BALL_SPEED, 0.5, ball, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (ball) {
            player.fallDistance = 0.0F;
            ramTick(player, now);
        }
        if (!FLUNG.isEmpty()) {
            flingTick(player, now);
        }
        if (GLIDERS.contains(player.getUUID())) {
            player.fallDistance = 0.0F;
            if (player.onGround() || player.isInWater() || data.is(Live.REED_BALL)) {
                moved(player, com.kolodkingal.enhanced.network.ReedMovePayload.GLIDE, 0);
            }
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
        FantasticFour.setModifier(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH, 0, false);
        FantasticFour.setModifier(player, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH, 0, false);
        forget(player.getUUID());
        player.refreshDimensions();
    }

    static void forget(UUID player) {
        WINDS.remove(player);
        GLIDERS.remove(player);
        FLUNG.values().removeIf(f -> f.reed().equals(player));
        BLOWS.removeIf(b -> b.reed().equals(player));
        HEADS.remove(player);
        ARM_BACK.remove(player);
        SWINGS.remove(player);
        PRESSED.remove(player);
        GRAPPLES.remove(player);
        WRAPS.remove(player);
        PULLS.values().removeIf(p -> p.reed().equals(player));
    }

    static void clear() {
        WINDS.clear();
        GLIDERS.clear();
        FLUNG.clear();
        RAMMED.clear();
        BLOWS.clear();
        HEADS.clear();
        ARM_BACK.clear();
        SWINGS.clear();
        PRESSED.clear();
        GRAPPLES.clear();
        WRAPS.clear();
        PULLS.clear();
    }

    /** Whether a power is Mister Fantastic's. */
    static boolean is(Power power) {
        return power == Power.MISTER_FANTASTIC;
    }
}
