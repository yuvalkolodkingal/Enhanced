package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One bolt of Doctor Doom's dark magic (3.29), as every player sees it: an orb of the volley (R: a glowing green sphere with
 * a black heart, trailing sparks) or a great bolt of the Mystic Energy Barrage (Sneak + R: a roaring mass of green energy
 * wrapped in black smoke, bursting in a shock ring where it strikes, and rotting what it strikes). It is its own flight:
 * the server moves it, homes it a little on its mark, and stops it at the first block or creature; the client draws it
 * where it is ({@code client.doom.DoomBoltRenderer}) and sheds its sparks and smoke.
 *
 * <p>A volley is all its bolts at once, each waiting its turn in the caster's raised hand ({@link #delay}) before it
 * leaves: so ten orbs pour out as a rapid stream whatever the caster (a player, the boss, a witch) does meanwhile. Never
 * saved.
 */
public class DoomBoltEntity extends Projectile {
    public static final byte ORB = 0;
    public static final byte BARRAGE = 1;
    /** The longest a bolt flies (ticks) before it fades. */
    static final int FLIGHT_TICKS = 60;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(DoomBoltEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(DoomBoltEntity.class, EntityDataSerializers.INT);
    /** Whether it has left the hand (before: it is not drawn, it waits its turn). */
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(DoomBoltEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private LivingEntity caster;
    @Nullable
    private LivingEntity mark;
    private float damage;
    private int delay;
    private double speed;
    private double sideways;
    private double upward;
    private int flown;

    public DoomBoltEntity(EntityType<? extends DoomBoltEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    static DoomBoltEntity create(ServerLevel level, LivingEntity caster, byte kind, int tint) {
        DoomBoltEntity bolt = new DoomBoltEntity(ModEntities.DOOM_BOLT.get(), level);
        bolt.caster = caster;
        bolt.setOwner(caster);
        bolt.entityData.set(KIND, kind);
        bolt.entityData.set(TINT, tint);
        Vec3 hand = DoomMagic.hand(caster);
        bolt.setPos(hand.x, hand.y - bolt.getBbHeight() * 0.5, hand.z);
        return bolt;
    }

    /** Sets its flight: its mark (or null: where the caster looks), its blow, its turn, its speed, and its place in the fan. */
    void arm(@Nullable LivingEntity mark, float damage, int delay, double speed, double sideways, double upward) {
        this.mark = mark;
        this.damage = damage;
        this.delay = delay;
        this.speed = speed;
        this.sideways = sideways;
        this.upward = upward;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, ORB);
        builder.define(TINT, DoomMagic.DOOM_GREEN);
        builder.define(FLYING, false);
    }

    public byte kind() {
        return entityData.get(KIND);
    }

    public int tint() {
        return entityData.get(TINT);
    }

    public boolean flying() {
        return entityData.get(FLYING);
    }

    public boolean barrage() {
        return kind() == BARRAGE;
    }

    @Override
    public void tick() {
        xo = getX();
        yo = getY();
        zo = getZ();
        if (level().isClientSide()) {
            if (flying()) {
                setPos(position().add(getDeltaMovement()));
                trail();
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (caster == null || caster.isRemoved() || tickCount > delay + FLIGHT_TICKS + 40) {
            discard();
            return;
        }
        if (!flying()) {
            // waiting its turn in the raised hand
            Vec3 hand = DoomMagic.hand(caster);
            setPos(hand.x, hand.y - getBbHeight() * 0.5, hand.z);
            if (tickCount < delay) {
                return;
            }
            launch();
        }
        steer();
        Vec3 from = position().add(0, getBbHeight() * 0.5, 0);
        Vec3 to = from.add(getDeltaMovement());
        BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        EntityHitResult hit = Raycasts.entityBetween(level, this, from, end, barrage() ? 0.7 : 0.35, this::canStrike);
        if (hit != null) {
            strike(level, hit.getLocation(), hit.getEntity());
            return;
        }
        if (wall.getType() != HitResult.Type.MISS) {
            strike(level, wall.getLocation(), null);
            return;
        }
        setPos(position().add(getDeltaMovement()));
        if (++flown > FLIGHT_TICKS) {
            fade(level);
        }
    }

    /** It leaves the hand toward its mark (or where the caster looks now), off the line by its place in the fan. */
    private void launch() {
        Vec3 from = position().add(0, getBbHeight() * 0.5, 0);
        Vec3 aim = mark != null && mark.isAlive() ? mark.position().add(0, mark.getBbHeight() * 0.55, 0)
                : DoomMagic.lookPoint(caster, DoomMagic.REACH);
        Vec3 dir = aim.subtract(from);
        dir = dir.lengthSqr() < 1.0E-4 ? caster.getLookAngle() : dir.normalize();
        Vec3 right = new Vec3(-dir.z, 0, dir.x);
        right = right.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = right.cross(dir).normalize();
        dir = dir.add(right.scale(sideways)).add(up.scale(upward)).normalize();
        setDeltaMovement(dir.scale(speed));
        hasImpulse = true;
        entityData.set(FLYING, true);
        if (!barrage()) {
            level().playSound(null, from.x, from.y, from.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.35F, 1.6F + random.nextFloat() * 0.3F);
        }
    }

    /** An orb closes on its mark as it flies (the fan comes together on it); the barrage flies straight. */
    private void steer() {
        if (mark == null || !mark.isAlive() || mark.level() != level()) {
            return;
        }
        Vec3 want = mark.position().add(0, mark.getBbHeight() * 0.55, 0).subtract(position().add(0, getBbHeight() * 0.5, 0));
        if (want.lengthSqr() < 1.0E-4) {
            return;
        }
        double pull = barrage() ? 0.06 : 0.22;
        Vec3 v = getDeltaMovement().normalize().scale(1.0 - pull).add(want.normalize().scale(pull)).normalize().scale(speed);
        setDeltaMovement(v);
        hasImpulse = true;
    }

    private boolean canStrike(Entity e) {
        if (!(e instanceof LivingEntity living) || !living.isAlive() || e == caster || e.isSpectator()) {
            return false;
        }
        // A bolt passes through its caster's allies (his witches, his master); it strikes its mark always.
        return e == mark || caster != null && DoomMagic.mayHurt(caster, living, true);
    }

    /** It strikes: an orb hurts what it hit; a great bolt bursts. */
    private void strike(ServerLevel level, Vec3 at, @Nullable Entity hit) {
        if (barrage()) {
            DoomMagic.burst(level, caster, this, at, damage, tint());
        } else {
            if (hit != null) {
                StonePowers.hurt(level, caster, hit, ModDamageTypes.HERO_MAGIC, damage, this);
            }
            level.sendParticles(new EnergyParticleOptions(tint(), 1.2F), at.x, at.y, at.z, 9, 0.15, 0.15, 0.15, 0.12);
            level.sendParticles(new EnergyParticleOptions(DoomMagic.DOOM_CORE, 0.7F), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.05);
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.03);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 0.6F, 0.6F);
        }
        discard();
    }

    private void fade(ServerLevel level) {
        Vec3 at = position();
        level.sendParticles(new EnergyParticleOptions(tint(), 0.8F), at.x, at.y, at.z, 5, 0.1, 0.1, 0.1, 0.04);
        discard();
    }

    /** The client: sparks shed behind it, and for the barrage the black smoke it is wrapped in. */
    private void trail() {
        Vec3 v = getDeltaMovement();
        double cy = getY() + getBbHeight() * 0.5;
        int sparks = barrage() ? 4 : 2;
        for (int i = 0; i < sparks; i++) {
            double f = random.nextDouble();
            double spread = barrage() ? 0.45 : 0.12;
            level().addParticle(new EnergyParticleOptions(i % 3 == 0 ? DoomMagic.DOOM_CORE : tint(), barrage() ? 0.55F : 0.3F),
                    getX() - v.x * f + (random.nextDouble() - 0.5) * spread, cy - v.y * f + (random.nextDouble() - 0.5) * spread,
                    getZ() - v.z * f + (random.nextDouble() - 0.5) * spread,
                    -v.x * 0.04 + (random.nextDouble() - 0.5) * 0.05, (random.nextDouble() - 0.5) * 0.05,
                    -v.z * 0.04 + (random.nextDouble() - 0.5) * 0.05);
        }
        if (barrage()) {
            for (int i = 0; i < 2; i++) {
                double f = random.nextDouble();
                level().addParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SQUID_INK,
                        getX() - v.x * f + (random.nextDouble() - 0.5) * 0.6, cy - v.y * f + (random.nextDouble() - 0.5) * 0.6,
                        getZ() - v.z * f + (random.nextDouble() - 0.5) * 0.6, -v.x * 0.05, 0.01, -v.z * 0.05);
            }
        } else if (random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.SMOKE, getX() - v.x * 0.5, cy - v.y * 0.5, getZ() - v.z * 0.5, 0, 0.01, 0);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
