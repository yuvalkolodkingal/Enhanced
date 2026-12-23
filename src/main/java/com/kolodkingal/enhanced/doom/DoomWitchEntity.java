package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One of Doctor Doom's three witches (3.29), "enhanced:doom_witch": a sorceress in a purple, green or orange suit with the
 * smooth black mask that shows no eyes ({@link #suit()}: 0, 1, 2), drawn by {@code client.doom.DoomWitchRenderer}.
 *
 * <p>She hovers near her master ({@link #setOwner}: the Doom player who summoned her, or the court's Doom boss) and fights
 * for him: whoever he fights, whoever hurts him or her, or (the court's) the one player she is set against
 * ({@link #setHostileTo}). She casts his magic in her colour (orbs, now and then a short barrage: {@link DoomMagic}),
 * and every so often she plays her trick: in a puff of green-black smoke she takes the shape of the one she fights or of
 * an animal for a few seconds ({@link #disguise()}, drawn as that), then shows herself again. Summoned by a player she
 * leaves after {@link #setLifetime} ticks and is never saved; the court's witches stay and are saved.
 */
public class DoomWitchEntity extends PathfinderMob {
    public static final int PURPLE = 0;
    public static final int GREEN = 1;
    public static final int ORANGE = 2;

    /** Her magic's blows. */
    public static final float ORB_DAMAGE = 3.0F;
    public static final float BARRAGE_DAMAGE = 4.0F;
    static final int ORBS = 3;
    static final int BARRAGE_BOLTS = 2;
    /** How far she sees whom she fights, and how close to them she circles. */
    static final double SIGHT = 40.0;
    static final double CIRCLE = 7.0;
    /** How long her trick lasts, and how often she may play it. */
    public static final int DISGUISE_TICKS = 100;
    static final int DISGUISE_EVERY = 260;

    private static final EntityDataAccessor<Integer> SUIT = SynchedEntityData.defineId(DoomWitchEntity.class, EntityDataSerializers.INT);
    /** The shape of her trick ({@link LokiForm#serialize}), or "" for herself. */
    private static final EntityDataAccessor<String> DISGUISE = SynchedEntityData.defineId(DoomWitchEntity.class, EntityDataSerializers.STRING);
    /** 0 nothing, 1 an orb volley from one raised hand, 2 the barrage from both: her pose. */
    private static final EntityDataAccessor<Byte> CASTING = SynchedEntityData.defineId(DoomWitchEntity.class, EntityDataSerializers.BYTE);

    @Nullable
    private UUID ownerId;
    @Nullable
    private UUID hostileTo;
    /** Ticks she stays (a player's summons), or 0: for ever (the court's). */
    private int lifetime;
    private int orbWait = 30;
    private int barrageWait = 100;
    private int trickWait = DISGUISE_EVERY;
    private int disguiseLeft;
    private int castLeft;
    private int ownerGone;
    /** (3.29.2) How far from a boss master the court's witches will chase anyone. */
    static final double LEASH = 40.0;

    public DoomWitchEntity(EntityType<? extends DoomWitchEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.FOLLOW_RANGE, SIGHT)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    // ------------------------------------------------------------------------------------------------------------
    // The court's API

    /** Her three sisters at once round {@code at}, purple, green and orange, serving {@code owner}; they arrive in smoke. */
    public static List<DoomWitchEntity> spawnTrio(ServerLevel level, LivingEntity owner, Vec3 at) {
        List<DoomWitchEntity> trio = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            DoomWitchEntity witch = new DoomWitchEntity(ModEntities.DOOM_WITCH.get(), level);
            double yaw = Math.toRadians(owner.getYRot());
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 spot = at.add(side.scale((i - 1) * 1.8)).add(ahead.scale(i == 1 ? 0.8 : 0.0)).add(0, 1.2, 0);
            witch.moveTo(spot.x, spot.y, spot.z, owner.getYRot(), 0.0F);
            witch.setYHeadRot(owner.getYRot());
            witch.setSuit(i);
            witch.setOwner(owner);
            witch.trickWait = DISGUISE_EVERY / 2 + i * 60;
            witch.orbWait = 20 + i * 12;
            level.addFreshEntity(witch);
            witch.arrive(level);
            trio.add(witch);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.4F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 1.2F, 0.7F);
        return trio;
    }

    /** The witches serving {@code owner} near him. */
    public static List<DoomWitchEntity> of(ServerLevel level, LivingEntity owner) {
        return level.getEntitiesOfClass(DoomWitchEntity.class, owner.getBoundingBox().inflate(128.0),
                w -> owner.getUUID().equals(w.ownerId) && w.isAlive());
    }

    /** Sends away the witches serving {@code owner} (in smoke). */
    public static void dismissOf(ServerLevel level, LivingEntity owner) {
        for (DoomWitchEntity witch : of(level, owner)) {
            witch.vanish();
        }
    }

    public void setSuit(int suit) {
        entityData.set(SUIT, Mth.clamp(suit, 0, 2));
    }

    /** 0 purple, 1 green, 2 orange. */
    public int suit() {
        return Mth.clamp(entityData.get(SUIT), 0, 2);
    }

    public void setOwner(@Nullable LivingEntity owner) {
        ownerId = owner == null ? null : owner.getUUID();
    }

    @Nullable
    public UUID ownerId() {
        return ownerId;
    }

    /** She fights this player (the court's: the player who refused Doom), whatever her master does. */
    public void setHostileTo(@Nullable UUID player) {
        hostileTo = player;
    }

    @Nullable
    public UUID hostileTo() {
        return hostileTo;
    }

    /** She fights nobody unless her master or she is attacked (the court's: a deal made). */
    public void clearHostility() {
        hostileTo = null;
        setTarget(null);
        setLastHurtByMob(null);
    }

    /** She leaves after {@code ticks} ticks from now (0: she stays). */
    public void setLifetime(int ticks) {
        lifetime = ticks <= 0 ? 0 : tickCount + ticks;
    }

    /** The shape of her trick, or "" while she is herself (the client draws that shape). */
    public String disguise() {
        return entityData.get(DISGUISE);
    }

    /** Her pose: 0 none, 1 casting orbs, 2 the barrage. */
    public int casting() {
        return entityData.get(CASTING);
    }

    @Nullable
    public LivingEntity owner() {
        if (ownerId != null && level() instanceof ServerLevel server && server.getEntity(ownerId) instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Her mind

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SUIT, PURPLE);
        builder.define(DISGUISE, "");
        builder.define(CASTING, (byte) 0);
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public void tick() {
        super.tick();
        fallDistance = 0.0F;
        if (level().isClientSide()) {
            if (disguise().isEmpty() && tickCount % 3 == 0) {
                // the hem of her magic: a few motes of her colour round her hands and skirt
                int tint = DoomMagic.WITCH_TINTS[suit()];
                level().addParticle(new EnergyParticleOptions(tint, 0.5F), getRandomX(0.5), getY() + 0.2 + random.nextDouble() * 0.6,
                        getRandomZ(0.5), 0, -0.01, 0);
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (lifetime > 0 && tickCount >= lifetime) {
            vanish();
            return;
        }
        LivingEntity owner = owner();
        if (ownerId != null && owner == null && lifetime > 0 && ++ownerGone > 100) {
            vanish();
            return;
        }
        if (owner != null) {
            ownerGone = 0;
        }
        // (3.29.2) Yuval: they went on following him once he was Odin. A player's witches serve Doctor Doom only: the
        // moment their master is any other hero (or none) they leave, however he changed.
        if (owner instanceof Player master
                && com.kolodkingal.enhanced.ability.Demiurge.keysOf(com.kolodkingal.enhanced.power.Powers.get(master))
                != com.kolodkingal.enhanced.power.Power.DOCTOR_DOOM
                && !com.kolodkingal.enhanced.power.Powers.get(master).has(com.kolodkingal.enhanced.custom.HeroAbility.DOOM_WITCHES)) {
            vanish();
            return;
        }
        LivingEntity target = chooseTarget(level, owner);
        // (3.29.2) the court's witches keep to their master's hall: no chase beyond LEASH of the boss
        if (target != null && owner != null && !(owner instanceof Player) && target.distanceToSqr(owner) > LEASH * LEASH) {
            target = null;
        }
        setTarget(target);
        fly(owner, target);
        if (castLeft > 0 && --castLeft == 0) {
            entityData.set(CASTING, (byte) 0);
        }
        if (disguiseLeft > 0 && --disguiseLeft == 0) {
            entityData.set(DISGUISE, "");
            smoke(level);
        }
        if (target == null) {
            return;
        }
        if (--trickWait <= 0 && disguise().isEmpty()) {
            trickWait = DISGUISE_EVERY + random.nextInt(80);
            trick(level, target);
        }
        if (!disguise().isEmpty() || !hasLineOfSight(target)) {
            return;
        }
        if (--barrageWait <= 0) {
            barrageWait = 160 + random.nextInt(60);
            orbWait = Math.max(orbWait, 30);
            cast(2, DoomMagic.BARRAGE_GAP * BARRAGE_BOLTS + 10);
            DoomMagic.barrage(this, target, BARRAGE_DAMAGE, DoomMagic.WITCH_TINTS[suit()], BARRAGE_BOLTS);
        } else if (--orbWait <= 0) {
            orbWait = 50 + random.nextInt(25);
            cast(1, ORBS * DoomMagic.ORB_GAP + 10);
            DoomMagic.orbs(this, target, ORBS, ORB_DAMAGE, DoomMagic.WITCH_TINTS[suit()]);
        }
    }

    private void cast(int pose, int ticks) {
        entityData.set(CASTING, (byte) pose);
        castLeft = ticks;
    }

    /** Whom she fights now: the one she is set against, her master's enemy, whoever hurt him or her; or nobody. */
    @Nullable
    private LivingEntity chooseTarget(ServerLevel level, @Nullable LivingEntity owner) {
        if (hostileTo != null && level.getEntity(hostileTo) instanceof LivingEntity foe && fair(foe)) {
            return foe;
        }
        List<LivingEntity> wanted = new ArrayList<>();
        if (owner instanceof Mob mob) {
            wanted.add(mob.getTarget());
        }
        if (owner != null) {
            if (owner.tickCount - owner.getLastHurtByMobTimestamp() < 200) {
                wanted.add(owner.getLastHurtByMob());
            }
            if (owner.tickCount - owner.getLastHurtMobTimestamp() < 200) {
                wanted.add(owner.getLastHurtMob());
            }
        }
        if (tickCount - getLastHurtByMobTimestamp() < 300) {
            wanted.add(getLastHurtByMob());
        }
        LivingEntity current = getTarget();
        if (current != null && fair(current) && wanted.contains(current)) {
            return current;
        }
        for (LivingEntity e : wanted) {
            if (e != null && fair(e)) {
                return e;
            }
        }
        return null;
    }

    private boolean fair(LivingEntity e) {
        return e.isAlive() && e.level() == level() && e != this && !e.isSpectator() && distanceToSqr(e) <= SIGHT * SIGHT
                && !(e instanceof Player p && p.isCreative()) && DoomMagic.mayHurt(this, e, true);
    }

    /** She floats: beside her master when there is no one to fight, circling above whoever she fights. */
    private void fly(@Nullable LivingEntity owner, @Nullable LivingEntity target) {
        Vec3 want;
        double t = (tickCount + suit() * 40) * 0.035;
        if (target != null) {
            double angle = t + suit() * (Math.PI * 2.0 / 3.0);
            want = target.position().add(Math.cos(angle) * CIRCLE, 3.0 + Math.sin(t * 2.1) * 0.6, Math.sin(angle) * CIRCLE);
        } else if (owner != null) {
            if (distanceToSqr(owner) > 48 * 48) {
                Vec3 to = owner.position().add(0, 1.5, 0);
                DoomMagic.teleportFx((ServerLevel) level(), this, position(), to);
                teleportTo(to.x, to.y, to.z);
            }
            double yaw = Math.toRadians(owner.getYRot() + 180.0 + (suit() - 1) * 50.0);
            want = owner.position().add(-Math.sin(yaw) * 2.6, 1.4 + Math.sin(t * 1.7) * 0.25, Math.cos(yaw) * 2.6);
        } else {
            want = position().add(0, Math.sin(t * 1.7) * 0.02, 0);
        }
        Vec3 to = want.subtract(position());
        double len = to.length();
        Vec3 v = len < 0.05 ? Vec3.ZERO : to.scale(Math.min(0.55, len * 0.12) / len);
        setDeltaMovement(getDeltaMovement().scale(0.6).add(v.scale(0.4)));
        LivingEntity face = target != null ? target : owner;
        if (face != null) {
            double dx = face.getX() - getX();
            double dz = face.getZ() - getZ();
            double dy = face.getEyeY() - getEyeY();
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0 / Math.PI));
            setYRot(yaw);
            setYHeadRot(yaw);
            yBodyRot = yaw;
            setXRot(target != null ? pitch : 0.0F);
        }
    }

    @Override
    public void travel(Vec3 input) {
        move(MoverType.SELF, getDeltaMovement());
    }

    /** Her trick: the shape of whom she fights, or of an animal, for {@link #DISGUISE_TICKS}. */
    private void trick(ServerLevel level, LivingEntity target) {
        LokiForm form;
        if (random.nextBoolean() && !target.getType().is(ModTags.SHAPESHIFT_IMMUNE)) {
            form = target instanceof Player player ? LokiForm.player(player.getUUID(), player.getGameProfile().getName())
                    : LokiForm.creature(target.getType());
        } else {
            form = LokiForm.creature(DoomWitchAbilities.ANIMALS[random.nextInt(DoomWitchAbilities.ANIMALS.length)]);
        }
        entityData.set(DISGUISE, form.serialize());
        disguiseLeft = DISGUISE_TICKS;
        smoke(level);
    }

    /** Her arrival: green-black smoke round her, edged in her colour. */
    void arrive(ServerLevel level) {
        smoke(level);
        level.sendParticles(new EnergyParticleOptions(DoomMagic.DOOM_GREEN, 1.6F), getX(), getY() + 1.0, getZ(), 30, 0.4, 0.9, 0.4, 0.06);
    }

    private void smoke(ServerLevel level) {
        Vec3 at = position().add(0, 1.0, 0);
        DoomMagic.fx(level, getId(), DoomFxPayload.SMOKE, at, Vec3.ZERO, DoomMagic.WITCH_TINTS[suit()], 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 24, 0.4, 0.8, 0.4, 0.03);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 12, 0.3, 0.6, 0.3, 0.04);
        level.sendParticles(new EnergyParticleOptions(DoomMagic.WITCH_TINTS[suit()], 1.3F), at.x, at.y, at.z, 30, 0.4, 0.8, 0.4, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.0F, 0.8F);
    }

    /** She leaves in smoke. */
    public void vanish() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            smoke(level);
        }
        discard();
    }

    // ------------------------------------------------------------------------------------------------------------
    // Body

    @Override
    public boolean isAlliedTo(Entity other) {
        if (other instanceof LivingEntity living && DoomMagic.sameCourt(this, living)) {
            return true;
        }
        return super.isAlliedTo(other);
    }

    @Override
    public boolean shouldBeSaved() {
        return lifetime <= 0 && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** (3.29.2) They never pass a portal or go to another world after anyone: they serve where they were called. */
    @Override
    public boolean canChangeDimensions(Level oldLevel, Level newLevel) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Suit", suit());
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }
        if (hostileTo != null) {
            tag.putUUID("HostileTo", hostileTo);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSuit(tag.getInt("Suit"));
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        hostileTo = tag.hasUUID("HostileTo") ? tag.getUUID("HostileTo") : null;
    }
}
