package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.ability.WandaAbilities;
import com.kolodkingal.enhanced.network.SentryFxPayload;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The hill the Sentry tore out of the ground at his full potential (3.44): it hangs over him until he hurls it, and where it
 * strikes it breaks over everyone near. Made of the ground it came from (drawn by {@code SentryHillRenderer}); never saved.
 */
public class SentryHillEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<BlockState> TOP = SynchedEntityData.defineId(SentryHillEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockState> UNDER = SynchedEntityData.defineId(SentryHillEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<BlockState> DEEP = SynchedEntityData.defineId(SentryHillEntity.class, EntityDataSerializers.BLOCK_STATE);

    /** How much of it hangs under the level of the ground it was torn from. */
    public static final double ROOT = 3.0;
    public static final int RISE_TICKS = 16;
    public static final double SPEED = 2.0;
    public static final int LIFETIME = 100;
    /** Before his full potential doubles it (it always does: he throws none without it). */
    public static final float DAMAGE = 24.0F;
    public static final float DAMAGE_FAR = 12.0F;
    public static final double NEAR = 5.0;
    public static final double FAR = 9.0;

    /** The parts of its way. */
    private enum Way { HANGS, FLIES, FALLS }

    private Way way = Way.HANGS;
    private int ticks;

    public SentryHillEntity(EntityType<? extends SentryHillEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TOP, Blocks.GRASS_BLOCK.defaultBlockState());
        builder.define(UNDER, Blocks.DIRT.defaultBlockState());
        builder.define(DEEP, Blocks.STONE.defaultBlockState());
    }

    void setGround(BlockState top, BlockState under, BlockState deep) {
        entityData.set(TOP, top);
        entityData.set(UNDER, under);
        entityData.set(DEEP, deep);
    }

    public BlockState top() {
        return entityData.get(TOP);
    }

    public BlockState under() {
        return entityData.get(UNDER);
    }

    public BlockState deep() {
        return entityData.get(DEEP);
    }

    public boolean thrown() {
        return way != Way.HANGS;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return false; // (it is far too big for the game's own thin ray: see fly)
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** The middle of it. */
    private Vec3 core() {
        return position().add(0.0, getBbHeight() * 0.5, 0.0);
    }

    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel level)) {
            // (the server tells where it is; between two words of it, it goes on as it went)
            baseTick();
            setPos(position().add(getDeltaMovement()));
            return;
        }
        baseTick();
        ticks++;
        if (!(getOwner() instanceof ServerPlayer owner) || owner.level() != level) {
            discard();
            return;
        }
        if (way == Way.HANGS) {
            hang(owner);
        } else {
            fly(level, owner);
        }
    }

    /** Over his head, as high as the sky there lets it. */
    private void hang(ServerPlayer owner) {
        Vec3 eyes = owner.getEyePosition();
        Vec3 up = eyes.add(0.0, 10.0, 0.0);
        BlockHitResult roof = level().clip(new ClipContext(eyes, up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        double room = roof.getType() == HitResult.Type.MISS ? 10.0 : roof.getLocation().y - eyes.y;
        Vec3 there = eyes.add(0.0, Math.max(0.6, Math.min(3.2, room - getBbHeight() * 0.5)), 0.0);
        double k = Math.min(1.0, (double) ticks / RISE_TICKS);
        Vec3 to = there.subtract(position());
        Vec3 step = to.scale(0.08 + 0.5 * k * k);
        if (step.length() > 3.0) {
            step = step.normalize().scale(3.0);
        }
        setPos(position().add(step));
        setDeltaMovement(Vec3.ZERO);
        if (ticks % 3 == 0) {
            ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under()), getX(), getY(), getZ(), 5, 2.0, 0.3, 2.0, 0.0);
        }
    }

    /** It flies at what he looks at now (a creature near his look is meant itself). */
    void hurl(ServerPlayer owner) {
        way = Way.FLIES;
        ticks = 0;
        Vec3 eyes = owner.getEyePosition();
        Vec3 look = owner.getLookAngle();
        Vec3 target = level().clip(new ClipContext(eyes, eyes.add(look.scale(80.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
        double reach = target.distanceTo(eyes);
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(eyes, target).inflate(2.5), e -> SentryAbilities.victim(owner, e))) {
            Vec3 c = Shelters.middle(e);
            double along = c.subtract(eyes).dot(look);
            if (along > 1.0 && along <= reach + 2.0 && along < best && c.distanceTo(eyes.add(look.scale(along))) < 2.0 + e.getBbWidth()) {
                best = along;
                target = c;
            }
        }
        Vec3 dir = target.subtract(core());
        setDeltaMovement((dir.lengthSqr() < 1.0E-4 ? look : dir.normalize()).scale(SPEED));
        SentryAbilities.sound(owner, SoundEvents.TRIDENT_THROW.value(), 1.6F, 0.5F);
        SentryAbilities.sound(owner, SoundEvents.MACE_SMASH_AIR, 1.6F, 0.5F);
    }

    /** He lets go of it. */
    void fall() {
        way = Way.FALLS;
        ticks = 0;
        setDeltaMovement(0.0, -0.9, 0.0);
    }

    private void fly(ServerLevel level, ServerPlayer owner) {
        Vec3 from = core();
        Vec3 to = from.add(getDeltaMovement());
        if (way == Way.FLIES) {
            WandaAbilities.ShieldStop wall = WandaAbilities.shieldAcross(level, owner, from, to, 1.0F);
            if (wall != null) {
                WandaAbilities.pay(wall, owner, DAMAGE);
                breakUp(level, owner, wall.point(), false);
                return;
            }
        }
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        if (hit.getType() != HitResult.Type.MISS) {
            breakUp(level, owner, hit.getLocation(), way == Way.FLIES);
            return;
        }
        if (way == Way.FLIES && !level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(getDeltaMovement()).deflate(0.6),
                e -> SentryAbilities.victim(owner, e)).isEmpty()) {
            breakUp(level, owner, to, true);
            return;
        }
        if (ticks > LIFETIME) {
            breakUp(level, owner, to, false);
            return;
        }
        setPos(position().add(getDeltaMovement()));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under()), from.x, from.y, from.z, 10, 1.6, 1.2, 1.6, 0.1);
    }

    /** It strikes, and comes apart over everybody near. */
    private void breakUp(ServerLevel level, ServerPlayer owner, Vec3 at, boolean hurts) {
        if (hurts) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(FAR + 1.0), e -> SentryAbilities.victim(owner, e))) {
                double far = Math.max(0.0, Shelters.middle(e).distanceTo(at) - e.getBbWidth() * 0.5);
                if (far <= FAR && SentryAbilities.blow(owner, e, far <= NEAR ? DAMAGE : DAMAGE_FAR)) {
                    StonePowers.shove(e, at, 1.6, 0.6, owner);
                }
            }
        }
        SentryAbilities.fx(owner, SentryFxPayload.HILL, getId(), at);
        for (BlockState state : new BlockState[]{top(), under(), deep()}) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + 1.0, at.z, 120, 2.6, 1.4, 2.6, 0.3);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 8, 2.0, 0.8, 2.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.5F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2.0F, 0.5F);
        discard();
    }
}
