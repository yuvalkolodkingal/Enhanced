package com.kolodkingal.enhanced.fantastic.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A flying car of Earth-828 (3.26): a rounded car of the 1960s' future, white and coloured, with a glass bubble, that flies
 * along its lane over the streets and is gone after a while ({@link FantasticWorld} sends new ones near the players). It
 * moves the same on both sides from its synced speed, so it glides smoothly. Nothing hits it and it hits nothing. Never saved.
 */
public class FlyingCarEntity extends Entity {
    private static final EntityDataAccessor<Float> VX = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VZ = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.INT);
    /** How long a car flies before it is gone (ticks). */
    public static final int LIFE = 700;
    /** The cars' colours (their body; the renderer picks the concrete of it). */
    public static final int COLORS = 6;

    public FlyingCarEntity(EntityType<? extends FlyingCarEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Sets it flying along {@code speed} (blocks a tick), in colour {@code color}. */
    public void launch(Vec3 speed, int color) {
        entityData.set(VX, (float) speed.x);
        entityData.set(VZ, (float) speed.z);
        entityData.set(COLOR, color);
        setYRot((float) (Math.atan2(-speed.x, speed.z) * 180.0 / Math.PI));
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public Vec3 speed() {
        return new Vec3(entityData.get(VX), 0, entityData.get(VZ));
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = speed();
        double bob = Math.sin((tickCount + getId()) * 0.08) * 0.01;
        setPos(getX() + v.x, getY() + bob, getZ() + v.z);
        if (v.lengthSqr() > 1.0E-6) {
            setYRot((float) (Math.atan2(-v.x, v.z) * 180.0 / Math.PI));
        }
        if (!level().isClientSide() && tickCount > LIFE) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(VX, 0.0F);
        builder.define(VZ, 0.0F);
        builder.define(COLOR, 0);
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
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256 * 256;
    }

    //#if >=1.21.4
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif
}
