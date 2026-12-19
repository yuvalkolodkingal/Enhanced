package com.kolodkingal.enhanced.entity;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * (3.27, Eilon) One giant ball of scrap metal of Magneto's Scrap Storm (Sneak + V): iron, anvils, chains, rails and rusty
 * copper pressed together. It gathers for {@link #GATHER_TICKS} over his shoulder, then flies straight at what he looks at
 * that moment, through the air (no gravity): whoever it hits takes {@link #DAMAGE} and is hurled back, everyone within
 * {@link #SPLASH} blocks of where it crashes takes {@link #SPLASH_DAMAGE}. Drawn by {@code ScrapBallRenderer}.
 */
public class ScrapBallEntity extends ThrowableProjectile {
    public static final int GATHER_TICKS = 10;
    public static final double SPEED = 1.6;
    public static final float DAMAGE = 16.0F;
    public static final float SPLASH_DAMAGE = 7.0F;
    public static final double SPLASH = 3.0;
    public static final int LIFETIME = 140;

    /** Where it gathers, beside his head (left or right, by the ball's number). */
    private int side = 1;
    private boolean launched;
    private int struck = -1;

    public ScrapBallEntity(EntityType<? extends ScrapBallEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    /** Which side of him it gathers on: 1 right, -1 left. */
    public void setSide(int side) {
        this.side = side;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** The point beside him where it gathers. */
    public static Vec3 gatherPoint(Entity owner, int side) {
        Vec3 look = owner.getLookAngle();
        Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1, 0, 0);
        }
        return owner.getEyePosition().add(right.scale(2.2 * side)).add(0, 1.4, 0);
    }

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            Entity owner = getOwner();
            if (!launched) {
                if (owner == null || !owner.isAlive()) {
                    discard();
                    return;
                }
                Vec3 at = gatherPoint(owner, side);
                setPos(at.x, at.y - getBbHeight() / 2.0, at.z);
                setDeltaMovement(Vec3.ZERO);
                if (level() instanceof ServerLevel server && tickCount % 2 == 0) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()),
                            at.x, at.y, at.z, 6, 1.2, 1.2, 1.2, 0.05);
                }
                if (tickCount >= GATHER_TICKS) {
                    launch(owner);
                }
                tickCount++;
                return;
            }
            if (tickCount > LIFETIME) {
                crash(position());
                return;
            }
        }
        super.tick();
    }

    /** It flies at what its owner looks at now. */
    void launch(Entity owner) {
        launched = true;
        Vec3 from = position().add(0, getBbHeight() / 2.0, 0);
        Vec3 target = owner.getEyePosition().add(owner.getLookAngle().scale(48.0));
        net.minecraft.world.phys.BlockHitResult block = level().clip(new net.minecraft.world.level.ClipContext(owner.getEyePosition(),
                target, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, owner));
        if (block.getType() != HitResult.Type.MISS) {
            target = block.getLocation();
        }
        // a creature in his sights (within a block and a half of where he looks, before the wall) is aimed at itself
        Vec3 eye = owner.getEyePosition();
        Vec3 look = owner.getLookAngle();
        double reach = target.distanceTo(eye);
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, target).inflate(2.0),
                e -> e != owner && e.isAlive() && !e.isSpectator())) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            double along = c.subtract(eye).dot(look);
            if (along <= 1.0 || along > reach) {
                continue;
            }
            double off = c.distanceTo(eye.add(look.scale(along)));
            if (off < 1.5 + e.getBbWidth() && along < best) {
                best = along;
                target = c;
            }
        }
        Vec3 dir = target.subtract(from);
        dir = dir.lengthSqr() < 1.0E-4 ? owner.getLookAngle() : dir.normalize();
        setDeltaMovement(dir.scale(SPEED));
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    public boolean launched() {
        return launched;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return launched && super.canHitEntity(target) && target != getOwner() && !(target instanceof ScrapBallEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level() instanceof ServerLevel level && result.getEntity() instanceof LivingEntity target
                && getOwner() instanceof LivingEntity owner && AreaTargets.mayHurt(owner, target, true)) {
            struck = target.getId();
            if (target.hurt(ModDamageTypes.source(level, ModDamageTypes.SHRAPNEL, owner, this), DAMAGE)) {
                Vec3 push = getDeltaMovement().normalize();
                target.knockback(2.0, -push.x, -push.z);
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide() && isAlive() && launched) {
            Vec3 at = result.getLocation();
            if (result instanceof EntityHitResult hit) {
                at = hit.getEntity().position().add(0, hit.getEntity().getBbHeight() * 0.5, 0);
            }
            crash(at);
        }
    }

    /** It crashes: the splash round {@code at}, the scrap flying apart, the clang; and it is gone. */
    void crash(Vec3 at) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        if (getOwner() instanceof LivingEntity owner) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(SPLASH),
                    e -> e != owner && e.getId() != struck && e.isAlive() && !e.isSpectator() && AreaTargets.mayHurt(owner, e, false))) {
                if (e.distanceToSqr(at) <= SPLASH * SPLASH + 4.0) {
                    e.hurt(ModDamageTypes.source(level, ModDamageTypes.SHRAPNEL, owner, this), SPLASH_DAMAGE);
                    Vec3 away = e.position().subtract(at);
                    if (away.lengthSqr() > 1.0E-4) {
                        e.knockback(1.0, -away.x, -away.z);
                    }
                }
            }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), at.x, at.y, at.z,
                60, 1.0, 1.0, 1.0, 0.2);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState()), at.x, at.y, at.z,
                30, 1.0, 1.0, 1.0, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.5, 0.5, 0.5, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.6F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7F, 1.3F);
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("launched", launched);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        launched = tag.getBoolean("launched");
    }
}
