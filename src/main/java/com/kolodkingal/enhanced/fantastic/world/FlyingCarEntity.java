package com.kolodkingal.enhanced.fantastic.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A flying car of Earth-828 (3.26): a rounded car of the 1960s' future, white and coloured, with a glass bubble, that flies
 * along its lane over the streets and is gone after a while ({@link FantasticWorld} sends new ones near the players). It
 * moves the same on both sides from its synced speed, so it glides smoothly. Nothing hits it and it hits nothing. Never saved.
 *
 * <p>(3.26.2) A <em>parked</em> car is one to fly: it stands on the plaza ({@link FantasticWorld}), a right-click gets in
 * (2 seats), and the one in front drives it (3.27.1: the server flies it from his keys): W/S along where he looks (look up to climb),
 * A/D to the sides, Space up, Ctrl down, Shift out. Left alone it sinks slowly to the ground. A parked car is saved.
 */
public class FlyingCarEntity extends Entity {
    private static final EntityDataAccessor<Float> VX = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> VZ = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PARKED = SynchedEntityData.defineId(FlyingCarEntity.class, EntityDataSerializers.BOOLEAN);
    /** A driven car's top speed (blocks a tick) and how fast it gets there. */
    public static final double DRIVE_SPEED = 1.1;
    static final double GRIP = 0.12;
    public static final int SEATS = 2;
    /**
     * The driver's keys on his own side (forward, sideways, up), set each tick by the client (FantasticFx); always zero on
     * a server.
     */
    public static final float[] CLIENT_INPUT = new float[3];
    /** (3.27.1) The drivers' keys on the server, by driver. */
    private static final java.util.Map<java.util.UUID, float[]> INPUTS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final float[] NO_KEYS = new float[3];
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

    /** Makes it a car to fly, standing where it is. */
    public void park(int color, float yaw) {
        entityData.set(PARKED, true);
        entityData.set(COLOR, color);
        noPhysics = false;
        setYRot(yaw);
    }

    public boolean parked() {
        return entityData.get(PARKED);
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
        if (parked()) {
            noPhysics = false;
            drive();
            return;
        }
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

    /**
     * A parked car's tick (3.27.1: on the server alone, from the keys its driver's client sends, {@link #input}; the
     * clients draw it where the server says, every tick): with nobody at the wheel it sinks slowly down.
     */
    private void drive() {
        if (level().isClientSide()) {
            return;
        }
        if (getFirstPassenger() instanceof Player driver) {
            float[] in = INPUTS.getOrDefault(driver.getUUID(), NO_KEYS);
            setYRot(driver.getYRot());
            Vec3 v = steer(getDeltaMovement(), driver.getYRot(), driver.getXRot(), in[0], in[1], in[2]);
            setDeltaMovement(v);
            move(MoverType.SELF, v);
            hasImpulse = true;
            return;
        }
        Vec3 v = getDeltaMovement().scale(0.8);
        v = onGround() ? new Vec3(0, 0, 0) : new Vec3(v.x, Math.max(-0.3, v.y - 0.03), v.z);
        setDeltaMovement(v);
        if (v.lengthSqr() > 1.0E-6) {
            move(MoverType.SELF, v);
            hasImpulse = true;
        }
    }

    /** (3.27.1) The keys a driver's client sent, kept for his car's ticks on the server. */
    public static void input(net.minecraft.server.level.ServerPlayer player, int forward, int strafe, int up) {
        if (!(player.getVehicle() instanceof FlyingCarEntity car) || car.getFirstPassenger() != player) {
            INPUTS.remove(player.getUUID());
            return;
        }
        INPUTS.put(player.getUUID(), new float[] {Mth.clamp(forward, -1, 1), Mth.clamp(strafe, -1, 1), Mth.clamp(up, -1, 1)});
    }

    /** The keys of a driver (the tests'). */
    public static void forget(java.util.UUID driver) {
        INPUTS.remove(driver);
    }

    /**
     * The car's next speed from its speed {@code v}, the driver's look and his keys: forward along the look (so looking up
     * climbs), sideways flat, up/down straight. It eases toward the wanted speed, and stops slowly without keys.
     */
    public static Vec3 steer(Vec3 v, float yaw, float pitch, float forward, float strafe, float up) {
        float y = yaw * Mth.DEG_TO_RAD;
        float p = pitch * Mth.DEG_TO_RAD;
        Vec3 look = new Vec3(-Mth.sin(y) * Mth.cos(p), -Mth.sin(p), Mth.cos(y) * Mth.cos(p));
        Vec3 left = new Vec3(Mth.cos(y), 0, Mth.sin(y));
        Vec3 want = look.scale(forward * DRIVE_SPEED).add(left.scale(strafe * DRIVE_SPEED * 0.6)).add(0, up * 0.6, 0);
        if (want.lengthSqr() > DRIVE_SPEED * DRIVE_SPEED) {
            want = want.normalize().scale(DRIVE_SPEED);
        }
        return v.add(want.subtract(v).scale(GRIP));
    }

    /**
     * (3.27.1) Nobody "controls" it in the game's sense: the game then let the driver's client move it and send the
     * server where it went, which never worked in the game (Yuval: the cars could not be used). The server flies it.
     */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        INPUTS.remove(passenger.getUUID());
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return parked() && getPassengers().size() < SEATS;
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        int i = Math.max(0, getPassengers().indexOf(passenger));
        double back = i == 0 ? 0.25 : -0.45;
        float y = getYRot() * Mth.DEG_TO_RAD;
        return position().add(-Mth.sin(y) * back, 0.45, Mth.cos(y) * back);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PARKED, false);
        builder.define(VX, 0.0F);
        builder.define(VZ, 0.0F);
        builder.define(COLOR, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.getInt("Parked") != 0) {
            park(tag.getInt("Color"), getYRot());
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Parked", parked() ? 1 : 0);
        tag.putInt("Color", color());
    }

    @Override
    public boolean shouldBeSaved() {
        return parked() && super.shouldBeSaved();
    }

    @Override
    public boolean isPickable() {
        return parked();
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
