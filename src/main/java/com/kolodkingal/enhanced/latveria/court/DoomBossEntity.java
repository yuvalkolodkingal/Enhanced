package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.mystique.Unnoticed;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.boss.BossGrip;
import com.kolodkingal.enhanced.boss.BossHooks;
import com.kolodkingal.enhanced.doom.DoomMagic;
import com.kolodkingal.enhanced.latveria.Latveria;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Doctor Doom on his throne (3.29), the boss of Latveria. He sits on the giant throne of Castle Doom ({@link Act#SEATED})
 * and grants an audience to whoever comes before it ({@link CourtDialogue}); defied, or struck, he rises and fights with
 * his dark magic ({@link DoomMagic}: the volleys of ten orbs, the Mystic Energy Barrage, rune traps under his foe, the
 * Magic Throw, the blade round his hand at arm's length, steps through green portals, and the giant dome when he is low),
 * hovering over the hall with his three witches beside him. At half his health he ascends ({@link Act#ASCEND}) and the
 * green storm begins: the second phase, faster, with double volleys, green lightning and the hall's stones lifting round
 * him. He never leaves the hall ({@link Court#HALL_RADIUS} round its middle); when nobody is left to fight he is back on
 * his throne, whole. Beaten, he falls to one knee, his mask cracks from his face, and he is gone through a portal
 * (he is back on the throne the next day): the mask is left for whoever beat him.
 *
 * <p><b>Fair.</b> Every casting has a wind-up the players see and hear (his pose, green lightning gathering, a sound)
 * before the magic comes; the rune trap is drawn where his foe stood when he began, not where he is; no single blow takes
 * more than {@link #BLOW_CAP} of his health (the phases are seen); the dome only lessens what he takes.
 *
 * <p>He is never saved ({@link Court} seats him anew). His mind is this class's own tick, not the game's goals.
 */
public class DoomBossEntity extends Monster implements BossHooks {
    public static final double HEALTH = 500.0;
    /** The most one blow takes (health points). */
    public static final float BLOW_CAP = 45.0F;
    /** How long he rises from the throne, ascends at half health and kneels when he falls (ticks). */
    public static final int RISE_TICKS = 40;
    public static final int ASCEND_TICKS = 70;
    public static final int FALL_TICKS = 60;
    /** How long with nobody to fight before he goes back to the throne (ticks). */
    public static final int GIVE_UP_TICKS = 100;
    /** The dome: how long it stands, how much of a blow gets through it. */
    public static final int DOME_TICKS = 160;
    public static final float DOME_FACTOR = 0.25F;

    /** What he is doing: synced, and what the client poses him by. {@code windup}: ticks before the casting fires. */
    public enum Act {
        SEATED(0), RISING(0), HOVER(0), ORBS(16), BARRAGE(30), RUNES(22), THROW(16), BLADE(9), DOME(20), ASCEND(0), FALLEN(0);

        public final int windup;

        Act(int windup) {
            this.windup = windup;
        }

        /** Whether nothing hurts him in it. */
        public boolean untouchable() {
            return this == RISING || this == ASCEND || this == FALLEN;
        }

        public static Act byId(int id) {
            Act[] all = values();
            return id >= 0 && id < all.length ? all[id] : SEATED;
        }
    }

    private static final EntityDataAccessor<Byte> DATA_ACT = SynchedEntityData.defineId(DoomBossEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_ACT_TICK = SynchedEntityData.defineId(DoomBossEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(DoomBossEntity.class, EntityDataSerializers.BYTE);

    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable("entity.enhanced.doctor_doom_boss"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
    private BlockPos seat = Latveria.THRONE_SEAT;
    private Direction facing = Latveria.THRONE_FACING;
    private final Set<UUID> attackers = new HashSet<>();
    @Nullable
    private UUID foeId;
    private int foeTicks;
    private int cooldown;
    private int idle;
    private int domeTicks;
    private int domeCooldown;
    private int throwCooldown;
    private int stepCooldown;
    private int secondVolley;
    private int sameAct;
    private Act lastAct = Act.HOVER;
    private Vec3 runeSpot = Vec3.ZERO;
    @Nullable
    private ServerPlayer killer;
    /** Whether he has left his mask in this fall. */
    private boolean maskLeft;

    public DoomBossEntity(EntityType<? extends DoomBossEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
        xpReward = 0;
        bossBar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, (byte) Act.SEATED.ordinal());
        builder.define(DATA_ACT_TICK, 0L);
        builder.define(DATA_PHASE, (byte) 1);
    }

    @Override
    protected void registerGoals() {
        // (His mind is his own tick: no goals.)
    }

    // ---------------------------------------------------------------------------------------------------------
    // His throne and his state

    /** Puts him on the throne whose seat block is {@code seat}, facing {@code facing}: seated, whole, at peace. */
    public void enthrone(BlockPos seat, Direction facing) {
        this.seat = seat.immutable();
        this.facing = facing;
        Vec3 at = seatPos();
        float yaw = facing.toYRot();
        moveTo(at.x, at.y, at.z, yaw, 0.0F);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setDeltaMovement(Vec3.ZERO);
        setHealth(getMaxHealth());
        setAct(Act.SEATED);
        entityData.set(DATA_PHASE, (byte) 1);
        attackers.clear();
        foeId = null;
        setTarget(null);
        idle = 0;
        domeTicks = 0;
        domeCooldown = 0;
        throwCooldown = 0;
        stepCooldown = 0;
        secondVolley = 0;
        bossBar.removeAllPlayers();
        bossBar.setVisible(false);
    }

    /** The seat block of his throne, and the way it faces. */
    public BlockPos seat() {
        return seat;
    }

    public Direction facing() {
        return facing;
    }

    /** Where he sits: on top of the seat block, in its middle. */
    public Vec3 seatPos() {
        return new Vec3(seat.getX() + 0.5, seat.getY() + 1.0, seat.getZ() + 0.5);
    }

    /** The middle of the hall he fights in: before the throne. */
    public Vec3 hallCentre() {
        BlockPos middle = seat.relative(facing, 10);
        return new Vec3(middle.getX() + 0.5, seat.getY(), middle.getZ() + 0.5);
    }

    public Act act() {
        return Act.byId(entityData.get(DATA_ACT));
    }

    /** Ticks since his act began (with the partial tick): what every pose is drawn from. */
    public float actTime(float partial) {
        return Math.max(0.0F, level().getGameTime() + partial - entityData.get(DATA_ACT_TICK));
    }

    public int actTicks() {
        return (int) Math.max(0L, level().getGameTime() - entityData.get(DATA_ACT_TICK));
    }

    void setAct(Act act) {
        entityData.set(DATA_ACT, (byte) act.ordinal());
        entityData.set(DATA_ACT_TICK, level().getGameTime());
    }

    /** The phase of the fight: 1, and 2 from half his health (the storm). */
    public int phase() {
        return entityData.get(DATA_PHASE);
    }

    public boolean fighting() {
        Act act = act();
        return act != Act.SEATED && act != Act.FALLEN;
    }

    /** Whether the dome stands round him. */
    public boolean domed() {
        return domeTicks > 0;
    }

    public float fraction() {
        return getMaxHealth() <= 0.0F ? 0.0F : Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------------------------------------------------
    // The audience

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || act() != Act.SEATED) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return player instanceof ServerPlayer server && CourtDialogue.begin(server, this) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /**
     * He is defied (the talk's answer, {@code struck} false) or struck on his throne: he rises, and the fight begins
     * with his witches. Nothing if he is not seated.
     */
    public void challenge(@Nullable ServerPlayer by, boolean struck) {
        if (act() != Act.SEATED || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (by != null) {
            foeId = by.getUUID();
            foeTicks = 0;
        }
        Court.announce(level, position(), 48.0, struck ? "npc.enhanced.doctor_doom.struck" : "npc.enhanced.doctor_doom.face_loss");
        setAct(Act.RISING);
        idle = 0;
        bossBar.setVisible(true);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7F, 0.6F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.4F, 0.5F);
    }

    // ---------------------------------------------------------------------------------------------------------
    // His tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Act act = act();
        switch (act) {
            case SEATED -> seatedTick(level);
            case RISING -> risingTick(level);
            case ASCEND -> ascendTick(level);
            case FALLEN -> fallenTick(level);
            default -> fightTick(level, act);
        }
        if (act != Act.SEATED) {
            bossBar.setProgress(fraction());
            bars(level);
        }
    }

    /** On the throne: he does not move from it; his eyes follow whoever stands before him. */
    private void seatedTick(ServerLevel level) {
        Vec3 at = seatPos();
        float yaw = facing.toYRot();
        if (position().distanceToSqr(at) > 1.0E-4) {
            setPos(at.x, at.y, at.z);
        }
        setDeltaMovement(Vec3.ZERO);
        setYRot(yaw);
        setYBodyRot(yaw);
        Player near = level.getNearestPlayer(this, 14.0);
        float head = yaw;
        float pitch = 0.0F;
        if (near != null && !near.isSpectator()) {
            Vec3 to = near.getEyePosition().subtract(getEyePosition());
            float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            head = yaw + Mth.clamp(Mth.wrapDegrees(want - yaw), -55.0F, 55.0F);
            pitch = Mth.clamp((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG), -25.0F, 35.0F);
        }
        setYHeadRot(Mth.rotLerp(0.15F, getYHeadRot(), head));
        setXRot(Mth.lerp(0.15F, getXRot(), pitch));
        if (getHealth() < getMaxHealth()) {
            setHealth(getMaxHealth());
        }
        if (tickCount % 6 == 0) { // (green light breathes from his hands on the throne's arms, and wisps of black rise)
            Vec3 side = new Vec3(facing.getStepZ(), 0.0, -facing.getStepX()).scale(0.55);
            Vec3 fwd = new Vec3(facing.getStepX(), 0.0, facing.getStepZ()).scale(0.35);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 hand = at.add(side.scale(s)).add(fwd).add(0.0, 0.35, 0.0);
                level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.45F), hand.x, hand.y, hand.z, 1, 0.06, 0.04, 0.06, 0.005);
            }
            if (tickCount % 24 == 0) {
                level.sendParticles(new EnergyParticleOptions(Court.BLACK, 0.9F), at.x, at.y + 0.8, at.z, 1, 0.4, 0.4, 0.4, 0.004);
            }
        }
    }

    /** He rises from the throne into the air before it, green lightning crackling round his hands; then the fight is on. */
    private void risingTick(ServerLevel level) {
        int t = actTicks();
        Vec3 from = seatPos();
        Vec3 to = from.add(facing.getStepX() * 2.5, 2.6, facing.getStepZ() * 2.5);
        float k = Mth.clamp(t / (float) RISE_TICKS, 0.0F, 1.0F);
        float ease = k * k * (3.0F - 2.0F * k);
        Vec3 at = from.lerp(to, ease);
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        double turn = t * 0.45;
        for (int i = 0; i < 3; i++) {
            double a = turn + i * Mth.TWO_PI / 3.0;
            level.sendParticles(new EnergyParticleOptions(i == 0 ? Court.CORE : Court.GREEN, 1.1F),
                    at.x + Math.cos(a) * 1.1, at.y + (t % 20) / 20.0 * 2.0, at.z + Math.sin(a) * 1.1, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (t % 4 == 0) {
            Court.smoke(level, at.add(0.0, 0.2, 0.0), 4);
        }
        if (t % 3 == 0) { // (as in the film: the magic crackles round his raised hands)
            for (int s = -1; s <= 1; s += 2) {
                Vec3 hand = handPos(s);
                Vec3 end = hand.add((random.nextDouble() - 0.5) * 1.6, random.nextDouble() * 1.2 - 0.2, (random.nextDouble() - 0.5) * 1.6);
                CourtFx.arc(level, hand, end, Court.GREEN, random);
            }
        }
        if (t == RISE_TICKS / 2) {
            CourtFx.debris(level, BlockPos.containing(from.x, seat.getY() + 1.0, from.z), 4.0, 18, random);
        }
        if (t >= RISE_TICKS) {
            setAct(Act.HOVER);
            cooldown = 30;
            Court.flare(level, at.add(0.0, 1.0, 0.0), 60, 0.8);
            CourtWitches.get().rouse(level, this, foe(level));
        }
    }

    /** The players he fights: alive, in the hall, not watching from Creative or as spectators. */
    public List<ServerPlayer> foes(ServerLevel level) {
        Vec3 centre = hallCentre();
        double reach = Court.HALL_RADIUS + 6.0;
        List<ServerPlayer> foes = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - centre.x;
            double dz = player.getZ() - centre.z;
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && !Unnoticed.by(this, player)
                    && dx * dx + dz * dz <= reach * reach
                    && Math.abs(player.getY() - centre.y) <= 28.0) {
                foes.add(player);
            }
        }
        return foes;
    }

    /** The one he is after: the one who defied him while he is there, else the nearest; kept for a while. */
    @Nullable
    private ServerPlayer foe(ServerLevel level) {
        List<ServerPlayer> foes = foes(level);
        ServerPlayer current = null;
        ServerPlayer nearest = null;
        for (ServerPlayer player : foes) {
            if (player.getUUID().equals(foeId)) {
                current = player;
            }
            if (nearest == null || player.distanceToSqr(this) < nearest.distanceToSqr(this)) {
                nearest = player;
            }
        }
        if (current == null || foeTicks > 160) {
            if (nearest != null && (current == null || nearest != current)) {
                foeId = nearest.getUUID();
                foeTicks = 0;
                CourtWitches.get().rouse(level, this, nearest);
            }
            current = nearest;
        }
        setTarget(current);
        return current;
    }

    /** The fight: he hovers round his foe inside the hall and casts; nobody left, he goes back to his throne. */
    private void fightTick(ServerLevel level, Act act) {
        foeTicks++;
        ServerPlayer foe = foe(level);
        if (foe == null) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            if (++idle >= GIVE_UP_TICKS) {
                returnToThrone(level);
            }
            return;
        }
        idle = 0;
        domeTicks = Math.max(0, domeTicks - 1);
        domeCooldown = Math.max(0, domeCooldown - 1);
        throwCooldown = Math.max(0, throwCooldown - 1);
        stepCooldown = Math.max(0, stepCooldown - 1);
        lookAt(EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        hover(foe, act != Act.HOVER);
        ambience(level);

        if (phase() == 1 && fraction() <= 0.5F) {
            ascend(level);
            return;
        }
        if (secondVolley > 0 && --secondVolley == 0) {
            DoomMagic.orbs(this, foe, 10, 4.0F, Court.GREEN);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
        if (act == Act.HOVER) {
            if (--cooldown <= 0) {
                begin(level, foe, choose(foe));
            }
            return;
        }
        windup(level, act, foe);
        if (actTicks() >= act.windup) {
            fire(level, act, foe);
            setAct(Act.HOVER);
            cooldown = (phase() == 1 ? 46 : 28) + random.nextInt(14);
        }
    }

    /** Glides to a place on a slow ring round his foe, above him, inside the hall. */
    private void hover(ServerPlayer foe, boolean casting) {
        boolean storm = phase() >= 2;
        double ring = storm ? 11.0 : 9.0;
        double angle = tickCount * (storm ? 0.03 : 0.018) + getId();
        Vec3 want = new Vec3(foe.getX() + Math.cos(angle) * ring, foe.getY() + (storm ? 5.0 : 3.0), foe.getZ() + Math.sin(angle) * ring);
        want = inHall(want);
        Vec3 step = want.subtract(position()).scale(0.09);
        double top = casting ? 0.12 : storm ? 0.5 : 0.38;
        if (step.lengthSqr() > top * top) {
            step = step.normalize().scale(top);
        }
        setDeltaMovement(step.add(0.0, Math.sin(tickCount * 0.12) * 0.012, 0.0));
        hasImpulse = true;
    }

    /** The point nearest {@code at} that is inside his hall (its ring, and from the throne's floor up nine blocks). */
    public Vec3 inHall(Vec3 at) {
        Vec3 centre = hallCentre();
        double dx = at.x - centre.x;
        double dz = at.z - centre.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double most = Court.HALL_RADIUS - 2.0;
        if (flat > most) {
            dx *= most / flat;
            dz *= most / flat;
        }
        return new Vec3(centre.x + dx, Mth.clamp(at.y, seat.getY() + 1.0, seat.getY() + 10.0), centre.z + dz);
    }

    /** What he casts next, by how near his foe is and what he has left. */
    private Act choose(ServerPlayer foe) {
        double distance = distanceTo(foe);
        if (fraction() < 0.3F && domeCooldown <= 0) {
            return Act.DOME;
        }
        if (distance < 4.5) {
            return Act.BLADE;
        }
        if (distance < 13.0 && throwCooldown <= 0 && hasLineOfSight(foe) && random.nextFloat() < 0.5F) {
            return Act.THROW;
        }
        int orbs = 4;
        int barrage = phase() >= 2 ? 3 : 2;
        int runes = foe.onGround() ? 3 : 1;
        if (sameAct >= 2) { // (never the same casting three times running)
            orbs = lastAct == Act.ORBS ? 0 : orbs;
            barrage = lastAct == Act.BARRAGE ? 0 : barrage;
            runes = lastAct == Act.RUNES ? 0 : runes;
        }
        int roll = random.nextInt(orbs + barrage + runes);
        return roll < orbs ? Act.ORBS : roll < orbs + barrage ? Act.BARRAGE : Act.RUNES;
    }

    /** Begins a casting: its wind-up starts (the pose, the sound), and what it aims at is fixed. */
    private void begin(ServerLevel level, ServerPlayer foe, Act act) {
        // In the storm he steps through the air to a new place before he casts, now and then.
        if (phase() >= 2 && stepCooldown <= 0 && act != Act.BLADE && random.nextFloat() < 0.45F) {
            stepAway(level, foe);
        }
        sameAct = act == lastAct ? sameAct + 1 : 1;
        lastAct = act;
        setAct(act);
        switch (act) {
            case RUNES -> {
                runeSpot = foe.position();
                level.playSound(null, runeSpot.x, runeSpot.y, runeSpot.z, SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.4F, 0.6F);
            }
            case BARRAGE -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.6F, 1.3F);
            case THROW -> {
                throwCooldown = 240;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.HOSTILE, 1.3F, 0.7F);
            }
            case DOME -> {
                domeCooldown = 600;
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.6F, 0.6F);
            }
            case BLADE -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.HOSTILE, 0.9F, 1.5F);
            default -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.2F, 1.2F);
        }
    }

    /** The wind-up the players see: embers gather where the magic will come from, or where it will fall. */
    private void windup(ServerLevel level, Act act, ServerPlayer foe) {
        int t = actTicks();
        Vec3 look = getLookAngle();
        Vec3 hand = getEyePosition().add(look.scale(0.7)).add(0.0, -0.25, 0.0);
        switch (act) {
            case ORBS -> {
                level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.6F + t * 0.04F), hand.x, hand.y, hand.z, 3, 0.25, 0.25, 0.25, 0.01);
                level.sendParticles(new EnergyParticleOptions(Court.BLACK, 0.5F + t * 0.03F), hand.x, hand.y, hand.z, 1, 0.1, 0.1, 0.1, 0.0);
                if (t % 3 == 0) {
                    CourtFx.arc(level, hand, hand.add((random.nextDouble() - 0.5) * 1.2, (random.nextDouble() - 0.5) * 1.2, (random.nextDouble() - 0.5) * 1.2),
                            Court.GREEN, random);
                }
            }
            case BARRAGE -> {
                // a ring of embers drawn in to a growing heart over his head
                Vec3 heart = position().add(0.0, getBbHeight() + 1.1, 0.0);
                double r = 2.4 * (1.0 - t / (double) act.windup) + 0.2;
                for (int i = 0; i < 6; i++) {
                    double a = t * 0.5 + i * Mth.TWO_PI / 6.0;
                    level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.9F), heart.x + Math.cos(a) * r, heart.y + Math.sin(a * 0.5) * 0.3,
                            heart.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                }
                level.sendParticles(new EnergyParticleOptions(Court.CORE, 0.8F + t * 0.07F), heart.x, heart.y, heart.z, 2, 0.1, 0.1, 0.1, 0.0);
                level.sendParticles(new EnergyParticleOptions(Court.BLACK, 0.6F + t * 0.05F), heart.x, heart.y, heart.z, 1, 0.05, 0.05, 0.05, 0.0);
                if (t % 4 == 0) { // (lightning leaps from his raised hands into it)
                    CourtFx.arc(level, handPos(1).add(0.0, 0.6, 0.0), heart, Court.GREEN, random);
                    CourtFx.arc(level, handPos(-1).add(0.0, 0.6, 0.0), heart, Court.GREEN, random);
                }
            }
            case RUNES -> {
                // the circle is shown on the floor before it closes: whoever steps out of it is free
                for (int i = 0; i < 10; i++) {
                    double a = t * 0.3 + i * Mth.TWO_PI / 10.0;
                    level.sendParticles(new EnergyParticleOptions(i % 2 == 0 ? Court.GREEN : Court.BLACK, 0.8F), runeSpot.x + Math.cos(a) * 4.5,
                            runeSpot.y + 0.15, runeSpot.z + Math.sin(a) * 4.5, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            case THROW -> level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.7F), foe.getX(), foe.getY() + 0.2, foe.getZ(), 4, 0.5, 0.1, 0.5, 0.02);
            case DOME -> {
                double r = 3.5 * t / (double) act.windup;
                for (int i = 0; i < 12; i++) {
                    double a = i * Mth.TWO_PI / 12.0 + t * 0.2;
                    level.sendParticles(new EnergyParticleOptions(Court.GREEN, 1.0F), getX() + Math.cos(a) * r, getY() + 1.0, getZ() + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            default -> level.sendParticles(new EnergyParticleOptions(Court.CORE, 0.7F), hand.x, hand.y, hand.z, 2, 0.15, 0.15, 0.15, 0.0);
        }
    }

    /** The casting itself: the court's dark magic. */
    private void fire(ServerLevel level, Act act, ServerPlayer foe) {
        switch (act) {
            case ORBS -> {
                DoomMagic.orbs(this, foe, 10, 4.0F, Court.GREEN);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.3F, 0.8F);
                if (phase() >= 2) {
                    secondVolley = 12; // (the storm: a second volley on the heels of the first)
                }
            }
            case BARRAGE -> {
                DoomMagic.barrage(this, foe, 12.0F, Court.GREEN);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.5F, 0.6F);
            }
            case RUNES -> DoomMagic.runeTrap(this, runeSpot, 4.5, 120);
            case THROW -> {
                if (distanceTo(foe) < 18.0 && hasLineOfSight(foe)) {
                    DoomMagic.magicThrow(this, foe);
                }
            }
            case BLADE -> {
                DoomMagic.bladeSlash(this, foe);
                swing(InteractionHand.MAIN_HAND);
                if (stepCooldown <= 0 && random.nextFloat() < 0.6F) {
                    stepAway(level, foe); // (he does not stay at arm's length)
                }
            }
            case DOME -> {
                DoomMagic.dome(this, DOME_TICKS);
                domeTicks = DOME_TICKS;
                Court.announce(level, position(), 48.0, "npc.enhanced.doctor_doom.dome");
            }
            default -> {
            }
        }
    }

    /** A step through the air: he is gone in smoke and stands elsewhere in the hall, away from his foe. */
    private void stepAway(ServerLevel level, ServerPlayer foe) {
        Vec3 from = position();
        Vec3 to = stepSpot(level, foe.position());
        if (to == null) {
            return;
        }
        stepCooldown = 160;
        Court.smoke(level, from.add(0.0, 1.0, 0.0), 24);
        setPos(to.x, to.y, to.z);
        setDeltaMovement(Vec3.ZERO);
        DoomMagic.teleportFx(level, this, from, to);
        Court.smoke(level, to.add(0.0, 1.0, 0.0), 24);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.2F, 0.5F);
    }

    /** Somewhere in the hall, nine to sixteen blocks from {@code foe}, where he may step to from where he is; null if he finds none. */
    @Nullable
    public Vec3 stepSpot(ServerLevel level, Vec3 foe) {
        Vec3 to = null;
        for (int tries = 0; tries < 8 && to == null; tries++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = 9.0 + random.nextDouble() * 7.0;
            Vec3 at = inHall(new Vec3(foe.x + Math.cos(a) * r, foe.y + 3.0 + random.nextDouble() * 2.0, foe.z + Math.sin(a) * r));
            // (3.34.4: only where he can see from here. The ring he fights in is wider than the hall: he used to step out
            // through its walls, and fall, his mask with him, outside the castle)
            if (level.noCollision(this, getBoundingBox().move(at.subtract(position()))) && clear(level, position().add(0.0, 1.0, 0.0), at.add(0.0, 1.0, 0.0))) {
                to = at;
            }
        }
        return to;
    }

    /** Half his health is gone: he ascends, and the storm begins. */
    private void ascend(ServerLevel level) {
        setAct(Act.ASCEND);
        secondVolley = 0;
        entityData.set(DATA_PHASE, (byte) 2);
        Court.announce(level, position(), 48.0, "npc.enhanced.doctor_doom.storm");
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0F, 0.5F);
    }

    private void ascendTick(ServerLevel level) {
        int t = actTicks();
        Vec3 centre = hallCentre();
        Vec3 want = new Vec3(centre.x, seat.getY() + 8.0, centre.z);
        Vec3 step = want.subtract(position()).scale(0.1);
        setDeltaMovement(step.lengthSqr() > 0.2 ? step.normalize().scale(0.45) : step);
        hasImpulse = true;
        // a column of green light spiralling up to him, and a wheel of black smoke turning round him
        for (int i = 0; i < 4; i++) {
            double a = t * 0.35 + i * Mth.HALF_PI;
            double r = 1.6 + Math.sin(t * 0.1) * 0.4;
            level.sendParticles(new EnergyParticleOptions(i % 2 == 0 ? Court.GREEN : Court.CORE, 1.2F), getX() + Math.cos(a) * r,
                    getY() + 0.2 + (t * 0.07 + i * 0.5) % 2.2, getZ() + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.6F), getX() + Math.cos(-a) * 3.2, getY() + 1.0, getZ() + Math.sin(-a) * 3.2,
                    1, 0.1, 0.4, 0.1, 0.0);
        }
        if (t == 20) {
            // the shock that clears the air round him: it throws his foes back, and hurts nobody
            for (ServerPlayer player : foes(level)) {
                Vec3 away = player.position().subtract(position()).multiply(1.0, 0.0, 1.0);
                if (away.lengthSqr() < 12.0 * 12.0) {
                    away = away.lengthSqr() < 1.0E-4 ? new Vec3(facing.getStepX(), 0.0, facing.getStepZ()) : away.normalize();
                    player.push(away.x * 1.3, 0.45, away.z * 1.3);
                    player.hurtMarked = true;
                }
            }
            Court.flare(level, position().add(0.0, 1.0, 0.0), 160, 2.5);
            CourtFx.shockRing(level, new Vec3(getX(), seat.getY() + 1.05, getZ()), 12.0);
            CourtFx.debris(level, BlockPos.containing(getX(), seat.getY() + 1.0, getZ()), 9.0, 40, random);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4F, 0.6F);
        }
        if (t % 2 == 0) { // (lightning crackles off him into the air round him)
            CourtFx.arc(level, position().add(0.0, 1.2, 0.0), position().add((random.nextDouble() - 0.5) * 6.0, 1.2 + (random.nextDouble() - 0.5) * 4.0,
                    (random.nextDouble() - 0.5) * 6.0), Court.GREEN, random);
        }
        if (t == 34 || t == 48 || t == 62) {
            bolt(level);
        }
        if (t >= ASCEND_TICKS) {
            setAct(Act.HOVER);
            cooldown = 20;
        }
    }

    /** A bolt of the green storm from him down to the floor somewhere in the hall: light and thunder only, it hurts nobody. */
    private void bolt(ServerLevel level) {
        Vec3 centre = hallCentre();
        double a = random.nextDouble() * Mth.TWO_PI;
        double r = 4.0 + random.nextDouble() * (Court.HALL_RADIUS - 8.0);
        Vec3 ground = new Vec3(centre.x + Math.cos(a) * r, seat.getY() + 1.0, centre.z + Math.sin(a) * r);
        Vec3 sky = new Vec3(ground.x + (random.nextDouble() - 0.5) * 4.0, seat.getY() + 12.0, ground.z + (random.nextDouble() - 0.5) * 4.0);
        CourtFx.bolt(level, sky, ground, random);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.1F, 1.3F + random.nextFloat() * 0.3F);
    }

    /** The green storm of the second phase: green motes and ash drift through the hall, a bolt now and then. */
    private void ambience(ServerLevel level) {
        if (phase() >= 2) {
            Vec3 centre = hallCentre();
            if (tickCount % 2 == 0) {
                level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.6F), centre.x, seat.getY() + 9.0, centre.z, 6, 12.0, 0.5, 12.0, 0.02);
                level.sendParticles(ParticleTypes.ASH, centre.x, seat.getY() + 5.0, centre.z, 12, 12.0, 4.0, 12.0, 0.0);
            }
            if (tickCount % 70 == 0) {
                bolt(level);
            }
            if (tickCount % 5 == 0) { // (the magic he is full of crackles off him)
                CourtFx.arc(level, position().add(0.0, 1.0, 0.0), position().add((random.nextDouble() - 0.5) * 3.0, 1.0 + (random.nextDouble() - 0.5) * 2.5,
                        (random.nextDouble() - 0.5) * 3.0), Court.GREEN, random);
            }
        }
        if (tickCount % 3 == 0) { // (the green-black trail he hovers on)
            level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.0F), getX(), getY() + 0.1, getZ(), 2, 0.25, 0.1, 0.25, 0.0);
            level.sendParticles(new EnergyParticleOptions(Court.GREEN, 0.5F), getX(), getY() + 0.1, getZ(), 1, 0.25, 0.1, 0.25, 0.01);
        }
    }

    /** Nobody is left to fight: he is back on his throne, whole, and his witches at peace before him. */
    public void returnToThrone(ServerLevel level) {
        Vec3 from = position();
        Court.smoke(level, from.add(0.0, 1.0, 0.0), 30);
        enthrone(seat, facing);
        DoomMagic.teleportFx(level, this, from, seatPos());
        Court.smoke(level, seatPos().add(0.0, 1.0, 0.0), 30);
        CourtWitches.get().calm(level, this);
    }

    /** The bar is shown to whoever is in or near the hall. */
    private void bars(ServerLevel level) {
        if (tickCount % 10 != 0) {
            return;
        }
        Vec3 centre = hallCentre();
        double reach = Court.HALL_RADIUS + 18.0;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(centre) <= reach * reach) {
                bossBar.addPlayer(player);
            } else {
                bossBar.removePlayer(player);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------
    // What hurts him

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.isInvulnerableTo(source);
        }
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FREEZING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.WITHER) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return source.is(DamageTypes.GENERIC_KILL) && super.hurt(source, amount);
        }
        Entity attacker = source.getEntity();
        ServerPlayer player = attacker instanceof ServerPlayer p ? p : null;
        Act act = act();
        if (act == Act.SEATED) {
            // Struck on his throne: the blow does nothing, and he rises.
            if (player != null && !player.isSpectator()) {
                challenge(player, true);
            }
            return false;
        }
        if (act.untouchable() || amount <= 0.0F || attacker == this || attacker != null && CourtWitches.get().ofCourt(attacker)) {
            return false;
        }
        if (player != null) {
            attackers.add(player.getUUID());
        }
        float taken = Math.min(amount, BLOW_CAP * 2.0F);
        if (domed()) {
            taken *= DOME_FACTOR;
        }
        return super.hurt(source, taken);
    }

    /** After his armour, no blow takes more than {@link #BLOW_CAP}. */
    @Override
    protected float getDamageAfterArmorAbsorb(DamageSource source, float amount) {
        return Math.min(BLOW_CAP, super.getDamageAfterArmorAbsorb(source, amount));
    }

    /** A blow that would kill him brings him to his knees instead (the fight is won); {@code /kill} kills him. */
    @Override
    public void die(DamageSource source) {
        if (act() == Act.SEATED || act() == Act.FALLEN || source.is(DamageTypes.GENERIC_KILL) || !(level() instanceof ServerLevel level)) {
            bossBar.removeAllPlayers();
            super.die(source);
            return;
        }
        setHealth(1.0F);
        Entity cause = source.getEntity();
        killer = cause instanceof ServerPlayer player ? player
                : cause instanceof Projectile shot && shot.getOwner() instanceof ServerPlayer player ? player : null;
        fall(level);
    }

    /** He falls: his magic goes out, his witches are gone, and he comes down to one knee on the floor of his hall. */
    public void fall(ServerLevel level) {
        if (act() == Act.FALLEN) {
            return;
        }
        setAct(Act.FALLEN);
        maskLeft = false;
        domeTicks = 0;
        secondVolley = 0;
        setDeltaMovement(Vec3.ZERO);
        // (3.39) a mission of the heroes who stood against him in his hall
        for (ServerPlayer hero : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(48.0), p -> !p.isSpectator())) {
            com.kolodkingal.enhanced.upgrade.Upgrades.bossBeaten(hero, "doctor_doom_boss");
        }
        CourtWitches.get().dismiss(level, this);
        Court.announce(level, position(), 48.0, "npc.enhanced.doctor_doom.fallen");
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 0.7F, 0.6F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.6F, 0.5F);
    }

    /** When, in his fall, the mask cracks from his face (ticks into it). */
    public static final int MASK_CRACK_TICKS = 34;

    /**
     * Beaten: he sinks to the floor and kneels while the magic sputters out of him (the green flickers and dies in black
     * smoke); his mask cracks and falls from his face; then a green portal opens behind him and he is gone through it,
     * leaving the mask on the floor of his hall for whoever beat him.
     */
    private void fallenTick(ServerLevel level) {
        int t = actTicks();
        setDeltaMovement(0.0, -0.14, 0.0); // (down to the floor of the hall, which lies below his throne)
        hasImpulse = true;
        Vec3 chest = position().add(0.0, 1.0, 0.0);
        if (t < MASK_CRACK_TICKS && t % 3 == 0 && random.nextFloat() < 0.7F) { // (the last of his magic, sputtering)
            CourtFx.arc(level, chest, chest.add((random.nextDouble() - 0.5) * 2.0, (random.nextDouble() - 0.5) * 1.6, (random.nextDouble() - 0.5) * 2.0),
                    Court.GREEN, random);
        }
        level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.2F), chest.x, chest.y, chest.z, 2, 0.3, 0.5, 0.3, 0.01);
        if (t % 5 == 0) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, chest.x, chest.y, chest.z, 2, 0.3, 0.4, 0.3, 0.01);
        }
        // (3.34.4: from that tick on, once. His ticks are not all there: in a speedster's or a Time Stone's slowed time he has
        // one in several, and when the very tick was asked for, the mask was mostly never left)
        if (t >= MASK_CRACK_TICKS && !maskLeft) {
            Vec3 face = getEyePosition();
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.DOOM_MASK.get())),
                    face.x, face.y, face.z, 24, 0.15, 0.15, 0.15, 0.12);
            level.playSound(null, face.x, face.y, face.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6F, 1.6F);
            level.playSound(null, face.x, face.y, face.z, SoundEvents.ITEM_BREAK, SoundSource.HOSTILE, 1.2F, 0.6F);
            dropMask(level);
        }
        if (t > MASK_CRACK_TICKS) { // the portal behind him, a ring of green fire turning
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            Vec3 back = new Vec3(Math.sin(yaw), 0.0, -Math.cos(yaw)).scale(0.9);
            CourtFx.portalRing(level, position().add(back).add(0.0, 1.1, 0.0), getYRot(), Mth.clamp((t - MASK_CRACK_TICKS) / 12.0F, 0.0F, 1.0F) * 1.4, t);
        }
        if (t == MASK_CRACK_TICKS + 6) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 0.5F, 1.4F);
        }
        if (t < FALL_TICKS) {
            return;
        }
        CourtData data = CourtData.get(level.getServer());
        data.setFellDay(Court.day(level.getServer()));
        if (killer != null) {
            attackers.add(killer.getUUID());
        }
        for (UUID id : attackers) {
            data.setVictor(id);
        }
        Vec3 from = position();
        DoomMagic.teleportFx(level, this, from, seatPos());
        Court.smoke(level, from.add(0.0, 1.0, 0.0), 60);
        Court.flare(level, from.add(0.0, 1.0, 0.0), 120, 1.2);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 0.4F);
        bossBar.removeAllPlayers();
        discard();
    }

    /**
     * The mask he leaves: for whoever beat him. It does not burn, does not fade and is not blown up. It falls from his face;
     * (3.34.4) if the one who beat him is far from there, or behind a wall, it comes down beside that player instead.
     */
    private void dropMask(ServerLevel level) {
        maskLeft = true;
        Vec3 at = getEyePosition().add(getLookAngle().scale(0.4));
        Vec3 push = new Vec3(getLookAngle().x * 0.15, 0.22, getLookAngle().z * 0.15);
        ServerPlayer victor = victorHere(level);
        if (victor != null && (victor.distanceToSqr(this) > MASK_NEAR * MASK_NEAR || !clear(level, getEyePosition(), victor.getEyePosition()))) {
            at = victor.position().add(0.0, 1.0, 0.0);
            push = new Vec3(0.0, 0.22, 0.0);
        }
        ItemEntity mask = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ModItems.DOOM_MASK.get()));
        mask.setDeltaMovement(push);
        mask.setUnlimitedLifetime();
        mask.setInvulnerable(true);
        mask.setGlowingTag(true);
        mask.setDefaultPickUpDelay();
        level.addFreshEntity(mask);
    }

    /** How far from him (blocks) the one who beat him may be for the mask to be left at his own feet. */
    private static final double MASK_NEAR = 16.0;

    /** The one who beat him, if in this world and alive: who struck the last blow, else the nearest who fought him. */
    @Nullable
    private ServerPlayer victorHere(ServerLevel level) {
        ServerPlayer nearest = null;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            if (killer != null && player.getUUID().equals(killer.getUUID())) {
                return player;
            }
            if (attackers.contains(player.getUUID()) && (nearest == null || player.distanceToSqr(this) < nearest.distanceToSqr(this))) {
                nearest = player;
            }
        }
        return nearest;
    }

    /** Whether no block stands between the two points. */
    private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Where his right ({@code side} 1) or left (-1) hand is, about (for the lightning round his hands). */
    public Vec3 handPos(int side) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        return position().add(right.scale(0.4 * side)).add(fwd.scale(0.25)).add(0.0, 0.85, 0.0);
    }

    @Override
    public void heal(float amount) {
        if (act() == Act.SEATED) {
            super.heal(amount);
        }
    }

    /** Only Glowing touches him (no slowness, no poison, no weakness). */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.is(MobEffects.GLOWING);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        bossBar.removeAllPlayers();
        super.remove(reason);
    }

    // ---------------------------------------------------------------------------------------------------------
    // The heroes against him

    /** Telekinesis holds him as a boss, and never on his throne or while nothing touches him. */
    @Nullable
    @Override
    public String gripRefusal(ServerPlayer holder, Telekinesis.Mode mode) {
        return act() == Act.SEATED || act().untouchable() ? BossGrip.UNTOUCHABLE : null;
    }

    @Override
    public int holdTicks() {
        return 40;
    }

    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected int getBaseExperienceReward() {
        return 0;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_SKELETON_HURT;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }
}
