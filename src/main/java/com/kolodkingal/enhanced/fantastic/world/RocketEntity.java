package com.kolodkingal.enhanced.fantastic.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Fantastic Four's rocket on its pad by the Baxter Building (3.26), Eilon's: up to {@link #SEATS} people get in (walk
 * onto the pad, into the rocket); when the first is in, a countdown of {@link #COUNTDOWN} ticks runs so that the others
 * can get in too; then it launches, rises into space, and the storm of cosmic rays strikes it ({@link CosmicRays}): each
 * of them chooses who he becomes. Never saved: {@link FantasticWorld} sets a new one on the pad.
 */
public class RocketEntity extends Entity {
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLIGHT = SynchedEntityData.defineId(RocketEntity.class, EntityDataSerializers.INT);
    public static final int SEATS = 4;
    /** The countdown from the first one in to the launch: 10 seconds. */
    public static final int COUNTDOWN = 200;
    /** The ticks of the climb to space, where the cosmic rays strike. */
    public static final int CLIMB = 160;
    /** How long it waits in space for them all to choose before it brings the rest home. */
    public static final int WAIT = 1200;
    /** Where the riders sit (above its feet). */
    public static final double CABIN = 8.0;
    /** The highest it climbs. */
    static final double CEILING = 300.0;

    private final Set<UUID> crew = new HashSet<>();
    private boolean stormed;

    public RocketEntity(EntityType<? extends RocketEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** The ticks left of the countdown (-1: none running). */
    public int countdown() {
        return entityData.get(COUNT);
    }

    /** The ticks since it launched (-1: on its pad). */
    public int flight() {
        return entityData.get(FLIGHT);
    }

    public boolean launched() {
        return flight() >= 0;
    }

    /** Whether the player may get in now. */
    public boolean mayBoard(ServerPlayer player) {
        return !launched() && getPassengers().size() < SEATS && !player.isPassenger() && !player.isSpectator()
                && player.isAlive() && !player.isShiftKeyDown();
    }

    /** He gets in (the tests' and the pad's). Returns whether he is in. */
    public boolean board(ServerPlayer player) {
        if (!mayBoard(player) || !player.startRiding(this, true)) {
            return false;
        }
        crew.add(player.getUUID());
        if (countdown() < 0) {
            entityData.set(COUNT, COUNTDOWN);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.enhanced.rocket.boarded", getPassengers().size(), SEATS)
                .withStyle(ChatFormatting.AQUA), false);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (launched()) {
                Vec3 at = position();
                for (int i = 0; i < 4; i++) {
                    level().addParticle(ParticleTypes.FLAME, at.x + (random.nextDouble() - 0.5) * 1.2, at.y - 0.3,
                            at.z + (random.nextDouble() - 0.5) * 1.2, 0, -0.4, 0);
                }
                level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y - 1, at.z, 0, -0.05, 0);
            }
            return;
        }
        if (!launched()) {
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(getX() - 1.6, getY() - 0.5, getZ() - 1.6,
                    getX() + 1.6, getY() + 2.5, getZ() + 1.6), this::mayBoard)) {
                board(player);
            }
            int count = countdown();
            if (count >= 0) {
                if (getPassengers().isEmpty()) {
                    entityData.set(COUNT, -1);
                    return;
                }
                if (count % 20 == 0) {
                    for (Entity rider : getPassengers()) {
                        if (rider instanceof ServerPlayer p) {
                            p.displayClientMessage(count == 0 ? Component.translatable("message.enhanced.rocket.liftoff")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                    : Component.translatable("message.enhanced.rocket.countdown", count / 20, getPassengers().size(), SEATS)
                                    .withStyle(ChatFormatting.YELLOW), true);
                        }
                    }
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1.0F,
                            count == 0 ? 2.0F : 1.0F);
                }
                if (count == 0) {
                    launch(level);
                } else {
                    entityData.set(COUNT, count - 1);
                }
            }
            return;
        }
        int t = flight() + 1;
        entityData.set(FLIGHT, t);
        if (t <= CLIMB) {
            double speed = Math.min(2.0, 0.05 + t * 0.02);
            setPos(getX(), Math.min(CEILING, getY() + speed), getZ());
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() - 0.5, getZ(), 12, 0.5, 0.3, 0.5, 0.05);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() - 1.5, getZ(), 8, 0.8, 0.5, 0.8, 0.02);
            if (t % 10 == 0) {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 3.0F, 0.5F);
            }
        } else if (!stormed) {
            stormed = true;
            CosmicRays.storm(level, this);
        }
        // whoever falls out on the way gets down slowly
        for (UUID id : crew) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.getVehicle() != this && !CosmicRays.pending(p) && p.level() == level && p.getY() > Baxter.GROUND + 20
                    && !p.hasEffect(MobEffects.SLOW_FALLING)) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 40, 0));
            }
        }
        if (stormed && (getPassengers().isEmpty() || t > CLIMB + WAIT)) {
            for (Entity rider : getPassengers()) {
                if (rider instanceof ServerPlayer p) {
                    CosmicRays.home(p, false);
                }
            }
            ejectPassengers();
            discard();
        }
    }

    private void launch(ServerLevel level) {
        entityData.set(COUNT, -1);
        entityData.set(FLIGHT, 0);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < SEATS;
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        int i = Math.max(0, getPassengers().indexOf(passenger));
        double dx = (i % 2 == 0 ? -0.35 : 0.35);
        double dz = (i < 2 ? -0.35 : 0.35);
        return position().add(dx, CABIN, dz);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COUNT, -1);
        builder.define(FLIGHT, -1);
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
        return distance < 384 * 384;
    }

    //#if >=1.21.4
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif
}
