package com.kolodkingal.enhanced.doom;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.darkhold.DarkholdBook;
import com.kolodkingal.enhanced.network.DoomFxPayload;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModTags;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A standing spell of Doctor Doom's (3.29), seen by everyone where it stands and drawn by
 * {@code client.doom.DoomSpellRenderer}:
 * <ul>
 * <li>{@link #RUNES} the Dark Rune Trap: a great circle of green light on the ground with black runes rising out of it;
 * what stands in it is bound (Spellbound) every half second and burned every second, for far longer than Agatha's.</li>
 * <li>{@link #DOME} the giant shield: a dome of green-black magic round its caster, which follows him; no projectile
 * crosses it and nothing outside it can hurt what stands inside it ({@link DoomEvents}).</li>
 * <li>{@link #THROW} the grip of a mob caster's Magic Throw: green-black chains of magic hold a creature up in the air,
 * and when the grip lets go the creature is hurled.</li>
 * </ul>
 * One of each kind for each caster at a time ({@link #of}). Never saved.
 */
public class DoomSpellEntity extends Entity {
    public static final byte RUNES = 0;
    public static final byte DOME = 1;
    public static final byte THROW = 2;

    /** The dome's radius (blocks). */
    public static final double DOME_RADIUS = 7.5;
    /** The runes: their radius and how long they burn (Agatha's: 4 blocks, 5 seconds). */
    public static final double RUNE_RADIUS = 7.0;
    public static final int RUNE_TICKS = 300;
    public static final float RUNE_DAMAGE_PER_SECOND = 3.0F;
    /** How high the runes reach above the circle, and below it. */
    static final double RUNE_HEIGHT = 3.0;
    static final double RUNE_BELOW = 1.0;
    static final int RUNE_BIND_TICKS = 15;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.INT);
    /** The caster's entity id (the dome follows him; the client draws the grip's chains from his hand). */
    private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.INT);
    /** The creature the grip holds (THROW), or -1. */
    private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(DoomSpellEntity.class, EntityDataSerializers.INT);

    /** The standing spells by caster and kind (server side). */
    private static final Map<String, DoomSpellEntity> LIVE = new ConcurrentHashMap<>();

    @Nullable
    private LivingEntity caster;
    @Nullable
    private LivingEntity held;
    private Vec3 holdAt = Vec3.ZERO;

    public DoomSpellEntity(EntityType<? extends DoomSpellEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    static DoomSpellEntity create(ServerLevel level, LivingEntity caster, byte kind, Vec3 center, float radius, int ticks, int tint) {
        DoomSpellEntity spell = new DoomSpellEntity(ModEntities.DOOM_SPELL.get(), level);
        spell.caster = caster;
        spell.setPos(center.x, center.y, center.z);
        spell.entityData.set(KIND, kind);
        spell.entityData.set(TINT, tint);
        spell.entityData.set(RADIUS, radius);
        spell.entityData.set(LIFE, Math.max(1, ticks));
        spell.entityData.set(CASTER, caster.getId());
        LIVE.put(key(caster, kind), spell);
        return spell;
    }

    private static String key(LivingEntity caster, byte kind) {
        return caster.getUUID() + ":" + kind;
    }

    /** The caster's standing spell of this kind, or null. */
    @Nullable
    public static DoomSpellEntity of(LivingEntity caster, byte kind) {
        DoomSpellEntity spell = LIVE.get(key(caster, kind));
        if (spell != null && (spell.isRemoved() || spell.level() != caster.level())) {
            LIVE.remove(key(caster, kind), spell);
            return null;
        }
        return spell;
    }

    /** Puts out the caster's standing spell of this kind (a new one replaces it, or it ends early). */
    public static void endOf(ServerLevel level, LivingEntity caster, byte kind) {
        DoomSpellEntity spell = LIVE.remove(key(caster, kind));
        if (spell != null && !spell.isRemoved()) {
            spell.end();
        }
    }

    /** Every dome standing now in {@code level} (for the damage guard). */
    public static List<DoomSpellEntity> domes(Level level) {
        List<DoomSpellEntity> out = new ArrayList<>();
        for (DoomSpellEntity spell : LIVE.values()) {
            if (spell.kind() == DOME && !spell.isRemoved() && spell.level() == level) {
                out.add(spell);
            }
        }
        return out;
    }

    /** The grip takes hold of {@code target}: it hangs where it is, lifted a little, until the grip lets go. */
    void hold(LivingEntity target) {
        held = target;
        holdAt = target.position().add(0, 1.6, 0);
        entityData.set(HELD, target.getId());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, RUNES);
        builder.define(TINT, DoomMagic.DOOM_GREEN);
        builder.define(RADIUS, 1.0F);
        builder.define(LIFE, 100);
        builder.define(CASTER, -1);
        builder.define(HELD, -1);
    }

    public byte kind() {
        return entityData.get(KIND);
    }

    public int tint() {
        return entityData.get(TINT);
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    public int life() {
        return entityData.get(LIFE);
    }

    public int casterId() {
        return entityData.get(CASTER);
    }

    public int heldId() {
        return entityData.get(HELD);
    }

    /** How far it stands into its life, 0 to 1. */
    public float progress(float partialTick) {
        return Math.min(1.0F, (tickCount + partialTick) / life());
    }

    /**
     * How strongly it stands at {@code time} (ticks with the partial tick), 0 to 1: it swells in over the first ten ticks and
     * fades over the last fifteen.
     */
    public float strength(float time) {
        float in = Math.min(1.0F, time / 10.0F);
        float out = Math.min(1.0F, Math.max(0.0F, (life() - time) / 15.0F));
        return Math.min(in, out);
    }

    @Nullable
    public LivingEntity caster() {
        return caster;
    }

    /** Whether {@code at} is inside this dome. */
    public boolean inside(Vec3 at) {
        return at.distanceToSqr(position()) <= radius() * radius();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (kind() == DOME && level().getEntity(casterId()) instanceof LivingEntity owner) {
                setPos(owner.getX(), owner.getY(), owner.getZ());
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (caster == null || !caster.isAlive() || caster.level() != level || tickCount >= life()) {
            end();
            return;
        }
        switch (kind()) {
            case RUNES -> runesTick(level);
            case DOME -> domeTick(level);
            case THROW -> throwTick(level);
            default -> end();
        }
    }

    private void runesTick(ServerLevel level) {
        boolean bind = tickCount % 10 == 1;
        boolean burn = tickCount % 20 == 0;
        if (!bind && !burn) {
            return;
        }
        double r = radius();
        Vec3 c = position();
        AABB box = new AABB(c.x - r, c.y - RUNE_BELOW, c.z - r, c.x + r, c.y + RUNE_HEIGHT, c.z + r);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != caster && !e.isSpectator())) {
            double dx = e.getX() - c.x;
            double dz = e.getZ() - c.z;
            if (dx * dx + dz * dz > r * r || !DoomMagic.mayHurt(caster, e, false)) {
                continue;
            }
            if (bind && !DarkholdBook.bossLike(e) && !e.getType().is(ModTags.SPELLBOUND_IMMUNE)) {
                e.addEffect(new MobEffectInstance(ModEffects.SPELLBOUND, RUNE_BIND_TICKS, 0, false, false, true), caster);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RUNE_BIND_TICKS, 3, false, false, false), caster);
            }
            if (burn) {
                StonePowers.hurt(level, caster, e, ModDamageTypes.HERO_MAGIC, RUNE_DAMAGE_PER_SECOND * DoomAbilities.boost(caster), this);
                level.sendParticles(new EnergyParticleOptions(tint(), 1.0F), e.getX(), e.getY() + 0.3, e.getZ(), 6, 0.3, 0.1, 0.3, 0.05);
                level.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 0.5, e.getZ(), 3, 0.25, 0.3, 0.25, 0.02);
            }
        }
        if (burn && tickCount % 60 == 0) {
            level.playSound(null, c.x, c.y, c.z, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 1.2F, 0.6F);
        }
    }

    private void domeTick(ServerLevel level) {
        setPos(caster.getX(), caster.getY(), caster.getZ());
        double r = radius();
        Vec3 c = position();
        // No projectile of another crosses it: it bursts on the dome's face.
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(r + 3.0), p -> !p.isRemoved())) {
            Entity shooter = p.getOwner();
            if (shooter == caster || shooter instanceof LivingEntity living && !DoomMagic.mayHurt(caster, living, true)) {
                continue;
            }
            double now = p.position().distanceTo(c);
            double next = p.position().add(p.getDeltaMovement()).distanceTo(c);
            boolean crossing = (now >= r - 0.5 && next < r + 0.5 && next < now) || (now > r && next <= r);
            if (crossing) {
                Vec3 at = c.add(p.position().subtract(c).normalize().scale(r));
                DoomMagic.fx(level, caster.getId(), DoomFxPayload.SHIELD_HIT, at, c, 0, tint());
                level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.0F, 0.6F);
                p.discard();
            }
        }
        if (tickCount % 40 == 0) {
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.6F);
        }
    }

    private void throwTick(ServerLevel level) {
        if (held == null || !held.isAlive() || held.level() != level) {
            end();
            return;
        }
        // It rises into the air and hangs there, shaking in the grip.
        float k = Math.min(1.0F, tickCount / 8.0F);
        Vec3 want = held.position().lerp(holdAt, 0.25 * k);
        held.setDeltaMovement(want.subtract(held.position()).scale(0.6));
        held.fallDistance = 0.0F;
        held.hurtMarked = true;
        setPos(held.getX(), held.getY(), held.getZ());
        if (tickCount >= life() - 1) {
            DoomMagic.hurl(level, caster, held);
            end();
        }
    }

    /** It goes out now. */
    private void end() {
        if (caster != null) {
            LIVE.remove(key(caster, kind()), this);
        }
        discard();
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
    public boolean isAttackable() {
        return false;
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
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    //#if >=1.21.4
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif
}
