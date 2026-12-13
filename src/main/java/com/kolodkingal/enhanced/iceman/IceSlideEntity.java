package com.kolodkingal.enhanced.iceman;

import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * (3.24.1) One piece of Iceman's ice slide. Yuval: with the slide laid out of ice blocks he got stuck in the ice and
 * choked; the slide is now drawn, not built: a run of these, each a thin plate of ice under where he slid, that grows
 * out of nothing as he passes, stands a while and then cracks and shatters. Nothing of it is a block, so nobody can be
 * stuck in it or choke in it.
 *
 * <p>Each piece is solid from above, as a boat is (anyone can climb onto the slide and walk on it before it breaks),
 * except for Iceman himself while he glides right by it: then it never stops him (a piece laid at his feet would
 * otherwise hold him up as he slides down). The client draws it ({@code IcemanFx}): a sheet of ice tilted along his way,
 * with crystals along its edges. Never saved.
 */
public class IceSlideEntity extends Entity {
    /** How thick the plate is (blocks, for a slide of size 1). */
    public static final float THICK = 0.3F;
    /** How long it takes to grow, and how long before its end it starts to crack (ticks). */
    public static final int GROW_TICKS = 5;
    public static final int CRACK_TICKS = 20;

    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(IceSlideEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(IceSlideEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_WIDTH = SynchedEntityData.defineId(IceSlideEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(IceSlideEntity.class, EntityDataSerializers.FLOAT);

    public IceSlideEntity(EntityType<? extends IceSlideEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /**
     * Lays a piece of {@code owner}'s slide with its top at {@code top}, along {@code dir} (its tilt), {@code width}
     * blocks across, for {@code life} ticks.
     */
    public static IceSlideEntity lay(ServerLevel level, Player owner, Vec3 top, Vec3 dir, float width, int life) {
        IceSlideEntity piece = new IceSlideEntity(ModEntities.ICE_SLIDE.get(), level);
        float size = Math.max(1.0F, owner.getScale());
        piece.entityData.set(DATA_OWNER, owner.getId());
        piece.entityData.set(DATA_LIFE, life);
        piece.entityData.set(DATA_SIZE, size);
        piece.entityData.set(DATA_WIDTH, width);
        piece.refreshDimensions();
        double horizontal = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float yaw = horizontal < 1.0E-4 ? owner.getYRot() : (float) (Math.atan2(-dir.x, dir.z) * 180.0 / Math.PI);
        float pitch = horizontal < 1.0E-4 && Math.abs(dir.y) < 1.0E-4 ? 0.0F
                : (float) Math.max(-60.0, Math.min(60.0, -Math.atan2(dir.y, horizontal) * 180.0 / Math.PI));
        piece.moveTo(top.x, top.y - THICK * size, top.z, yaw, pitch);
        level.addFreshEntity(piece);
        return piece;
    }

    public int ownerId() {
        return entityData.get(DATA_OWNER);
    }

    public int life() {
        return entityData.get(DATA_LIFE);
    }

    public float width() {
        return entityData.get(DATA_WIDTH);
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    /** The top of the plate, where feet stand on it. */
    public double top() {
        return getY() + THICK * size();
    }

    /** Whether its maker glides right by it now (then it lets him through). */
    public boolean ownerGlidesBy() {
        Entity owner = level().getEntity(ownerId());
        if (!(owner instanceof Player p) || !p.getAbilities().flying) {
            return false;
        }
        double reach = width() * 0.5 + 1.5 * size();
        double dx = p.getX() - getX();
        double dz = p.getZ() - getZ();
        return dx * dx + dz * dz < reach * reach && p.getY() > getY() - 3.0 * size() && p.getY() < top() + 3.0 * size();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        if (tickCount >= life()) {
            if (level() instanceof ServerLevel level) {
                double w = width() * 0.4;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), getX(), top(), getZ(),
                        (int) (6 + 4 * width()), w, 0.1, w, 0.0);
                if (random.nextInt(3) == 0) {
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.35F,
                            1.3F + random.nextFloat() * 0.4F);
                }
            }
            discard();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(Math.max(0.5F, width()), THICK * Math.max(1.0F, size()));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_WIDTH.equals(key) || DATA_SIZE.equals(key)) {
            refreshDimensions();
        }
    }

    /** Whether it holds up what stands on it now: always, but for its maker gliding by. */
    public boolean solid() {
        return isAlive() && !ownerGlidesBy();
    }

    /** Solid from above, as a boat, except for its maker gliding by. */
    @Override
    public boolean canBeCollidedWith() {
        return solid();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_LIFE, 100);
        builder.define(DATA_WIDTH, 3.0F);
        builder.define(DATA_SIZE, 1.0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    //#if >=1.21.4
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif
}
