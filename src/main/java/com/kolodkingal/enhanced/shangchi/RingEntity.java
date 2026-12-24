package com.kolodkingal.enhanced.shangchi;

import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of the Ten Rings away from Shang-Chi's arms (3.36): shot at an enemy ({@link #SHOT}), or grown and lying flat in the
 * air as a step under his feet ({@link #STEP}, solid as a boat is, for anyone); then on its way back to him
 * ({@link #BACK}, through everything). {@link ShangChiAbilities} counts it off his arm when it leaves and on again when it
 * has come back, or is lost. The client draws it ({@code ShangChiFx}). Never saved.
 */
public class RingEntity extends Entity {
    public static final int SHOT = 0;
    public static final int STEP = 1;
    public static final int BACK = 2;

    /** A step: how wide, how thick (blocks), and how long it grows (ticks, in the picture only). */
    public static final float STEP_WIDTH = 2.2F;
    public static final float STEP_THICK = 0.2F;
    public static final int GROW_TICKS = 4;
    private static final float SHOT_SIZE = 0.5F;

    public static final double SHOT_SPEED = 1.7;
    public static final double SHOT_RANGE = 26.0;
    /** However far he has gone, a ring is back on his arm after this long. */
    private static final int LONGEST_WAY_BACK = 60;

    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(RingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(RingEntity.class, EntityDataSerializers.INT);

    /** (Server) the way it flies, where it left, and how long it has been on its way back. */
    private Vec3 way = Vec3.ZERO;
    private Vec3 from = Vec3.ZERO;
    private int backTicks;

    public RingEntity(EntityType<? extends RingEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static RingEntity shoot(ServerLevel level, Player owner, Vec3 from, Vec3 way) {
        RingEntity ring = make(level, owner, SHOT, from);
        ring.way = way.normalize();
        ring.from = from;
        level.addFreshEntity(ring);
        return ring;
    }

    /** A step whose top is at {@code top}. */
    static RingEntity step(ServerLevel level, Player owner, Vec3 top) {
        RingEntity ring = make(level, owner, STEP, top.subtract(0.0, STEP_THICK, 0.0));
        level.addFreshEntity(ring);
        return ring;
    }

    private static RingEntity make(ServerLevel level, Player owner, int kind, Vec3 at) {
        RingEntity ring = new RingEntity(ModEntities.TEN_RING.get(), level);
        ring.entityData.set(DATA_OWNER, owner.getId());
        ring.entityData.set(DATA_KIND, kind);
        ring.refreshDimensions();
        ring.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        return ring;
    }

    public int ownerId() {
        return entityData.get(DATA_OWNER);
    }

    public int kind() {
        return entityData.get(DATA_KIND);
    }

    public double top() {
        return getY() + STEP_THICK;
    }

    /** It lets go of what it does and flies back to him. */
    public void goBack() {
        if (kind() != BACK) {
            entityData.set(DATA_KIND, BACK);
            refreshDimensions();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (!(level.getEntity(ownerId()) instanceof ServerPlayer owner) || !owner.isAlive() || !ShangChiAbilities.owns(owner, this)) {
            discard(); // (he is gone, or it is not his any more: ShangChiAbilities puts it back on his arm)
            return;
        }
        if (kind() == SHOT) {
            fly(level, owner);
        } else if (kind() == BACK) {
            home(owner);
        }
    }

    private void fly(ServerLevel level, ServerPlayer owner) {
        Vec3 here = position();
        Vec3 next = here.add(way.scale(SHOT_SPEED));
        Vec3 hit = ShangChiAbilities.ringStrikes(level, owner, this, here, next);
        if (hit != null) {
            setPos(hit);
            goBack();
            return;
        }
        setPos(next);
        if (next.distanceToSqr(from) > SHOT_RANGE * SHOT_RANGE) {
            goBack();
        }
    }

    private void home(ServerPlayer owner) {
        Vec3 to = owner.position().add(0.0, owner.getBbHeight() * 0.6, 0.0).subtract(position());
        double speed = Math.min(3.0, 0.9 + backTicks * 0.12);
        if (to.length() <= speed + 0.4 || ++backTicks > LONGEST_WAY_BACK) {
            discard();
            ShangChiAbilities.ringHome(owner, this);
            return;
        }
        setPos(position().add(to.normalize().scale(speed)));
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return kind() == STEP ? EntityDimensions.fixed(STEP_WIDTH, STEP_THICK) : EntityDimensions.fixed(SHOT_SIZE, SHOT_SIZE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_KIND.equals(key)) {
            refreshDimensions();
        }
    }

    /** Whether it holds up what stands on it: only as a step. */
    public boolean solid() {
        return isAlive() && kind() == STEP;
    }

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
        builder.define(DATA_KIND, SHOT);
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
