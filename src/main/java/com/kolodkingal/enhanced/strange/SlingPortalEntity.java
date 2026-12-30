package com.kolodkingal.enhanced.strange;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One ring of a pair of Sling-Ring portals (3.6, Doctor Strange's N and the Sling Ring): a vertical ring of orange sparks
 * of radius {@link #RADIUS}, standing on the ground (its centre {@link #CENTER_UP} above its feet) and facing {@link
 * #facing()}; whoever passes through comes out of its twin ({@link SlingPortals#pass}). Never saved. The pair, its twin
 * and its life are {@link SlingPortals}'; drawn by {@code SlingPortalRenderer} (a spinning ring of sparks round a
 * dark-gold swirl: the far side is never rendered).
 */
public class SlingPortalEntity extends Entity {
    /** The ring's radius, and how high its centre stands above its feet. */
    public static final double RADIUS = 1.2;
    public static final double CENTER_UP = 1.25;

    private static final EntityDataAccessor<Float> FACING = SynchedEntityData.defineId(SlingPortalEntity.class,
            EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(SlingPortalEntity.class,
            EntityDataSerializers.INT);
    /** (3.16) a custom hero's colour: the one his Sling Ring's pick chose, or -1 (Strange's own). */
    private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(SlingPortalEntity.class,
            EntityDataSerializers.INT);

    /** The pair this ring is of (server). */
    @Nullable
    UUID pair;
    /**
     * What was near the ring last tick (server): its centre then, so a pass is a crossing of the plane between two
     * ticks.
     */
    final Map<Integer, Vec3> last = new HashMap<>();

    public SlingPortalEntity(EntityType<? extends SlingPortalEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FACING, 0.0F);
        builder.define(LIFE, 160);
        builder.define(TINT, -1);
    }

    /**
     * (3.29.5, Yuval) The flag on a tint that draws the pair as Doctor Doom's own tear in space and time (the one that opens
     * before him while he chooses), not a Sling Ring. Kept in the tint so the wire stays as it was.
     */
    public static final int TEAR = 0x1000000;

    /**
     * (3.38.3, Yuval) The flag on a tint that draws the pair as Captain Universe's own: a web of cosmic light spun across the
     * air and torn open on the stars, nothing of a Sling Ring's spinning sparks.
     */
    public static final int COSMIC = 0x2000000;

    /** (3.38.3) Whether this is Captain Universe's web of stars ({@link #COSMIC}), drawn by {@code CosmicPortalFx}. */
    public boolean cosmic() {
        int raw = entityData.get(TINT);
        return raw >= 0 && (raw & COSMIC) != 0;
    }

    /** (3.16) a custom hero's colour: the colour chosen for the ring (RGB), or -1. */
    public int tint() {
        int raw = entityData.get(TINT);
        return raw < 0 ? raw : raw & 0xFFFFFF;
    }

    /** (3.29.5) Whether this is Doctor Doom's tear ({@link #TEAR}), drawn by {@code DoomFx} instead of as a ring. */
    public boolean tear() {
        int raw = entityData.get(TINT);
        return raw >= 0 && (raw & TEAR) != 0;
    }

    public void setTint(int rgb) {
        entityData.set(TINT, rgb);
    }

    /** The yaw the ring faces (degrees, the game's: 0 south): a traveller crossing it forward goes this way. */
    public float facing() {
        return entityData.get(FACING);
    }

    public void setFacing(float yaw) {
        entityData.set(FACING, yaw);
        setYRot(yaw);
    }

    /** The ticks the ring lives (its spark ring closes at the end of them). */
    public int life() {
        return entityData.get(LIFE);
    }

    public void setLife(int ticks) {
        entityData.set(LIFE, ticks);
    }

    /** The centre of the ring. */
    public Vec3 center() {
        return position().add(0, CENTER_UP, 0);
    }

    /** The direction it faces (a unit vector in the horizontal plane). */
    public Vec3 normal() {
        return normal(facing());
    }

    /** The horizontal unit vector a yaw faces (the game's: 0 is south, +z). */
    public static Vec3 normal(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            SlingPortals.ringTick(level, this);
        } else if (cosmic()) {
            stardust();
        } else if (tickCount > 2 && tickCount < life() - 4) {
            sparks();
        }
    }

    /** Client (3.38.3): slow motes of starlight drifting out of the web, not sparks off a wheel. */
    private void stardust() {
        if (tickCount < 6 || tickCount > life() - 6 || random.nextInt(3) != 0) {
            return;
        }
        Vec3 n = normal();
        Vec3 side = new Vec3(n.z, 0, -n.x);
        double a = random.nextDouble() * Math.PI * 2;
        double r = Math.sqrt(random.nextDouble()) * RADIUS;
        Vec3 at = center().add(side.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
        Vec3 v = n.scale((random.nextBoolean() ? 1 : -1) * 0.02).add(0, 0.012, 0);
        level().addParticle(new com.kolodkingal.enhanced.particle.EnergyParticleOptions(random.nextInt(3) == 0 ? 0xFFFFFF : tint(), 0.3F),
                at.x, at.y, at.z, v.x, v.y, v.z);
    }

    /** Client: sparks flung off the rim, along it and a little out (the film's dripping embers). */
    private void sparks() {
        Vec3 c = center();
        Vec3 n = normal();
        Vec3 side = new Vec3(n.z, 0, -n.x);
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            Vec3 radial = side.scale(Math.cos(a)).add(0, Math.sin(a), 0);
            Vec3 at = c.add(radial.scale(RADIUS));
            Vec3 tangent = side.scale(-Math.sin(a)).add(0, Math.cos(a), 0);
            Vec3 v = tangent.scale(0.12).add(radial.scale(0.05)).add(0, -0.02, 0);
            // (3.16) a custom hero's colour
            int tint = tint();
            int c0 = i == 0 ? 0xFFE0A8 : 0xF29A2E;
            level().addParticle(new com.kolodkingal.enhanced.particle.EnergyParticleOptions(tint < 0 ? c0
                    : com.kolodkingal.enhanced.custom.AbilityColors.recolor(c0, tint), 0.35F), at.x, at.y, at.z, v.x,
                    v.y, v.z);
        }
    }

    @Override
    protected AABB makeBoundingBox() {
        Vec3 c = position().add(0, CENTER_UP, 0);
        return new AABB(c, c).inflate(RADIUS + 0.1);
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
