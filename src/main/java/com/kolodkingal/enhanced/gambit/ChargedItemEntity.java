package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.ability.SlowMotion;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModEntities;
import com.kolodkingal.enhanced.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A thing Gambit charged and threw (3.31): it explodes where it lands, as big as the thing is ({@link ChargeSize}). What
 * stacks is spent in the blast; a tool or a weapon falls where it struck, a little worn, so he does not lose his sword.
 */
public class ChargedItemEntity extends ThrowableItemProjectile {
    /** After this long in the air it goes off by itself. */
    private static final int MAX_LIFE = 100;
    /** What a throw wears a tool by: one in this many of its uses. */
    private static final int WEAR = 20;
    /** Ticks lived, in its own (possibly slowed) time. */
    private double life;
    /** Whether the thing falls where it lands (false for what a Creative player threw: he still holds it). */
    private boolean returns = true;

    public ChargedItemEntity(EntityType<? extends ChargedItemEntity> type, Level level) {
        super(type, level);
    }

    public ChargedItemEntity(Level level, LivingEntity thrower, ItemStack thing, boolean returns) {
        this(ModEntities.CHARGED_ITEM.get(), level);
        setOwner(thrower);
        setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        setItem(thing);
        this.returns = returns && thing.getMaxStackSize() == 1;
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.PLAYING_CARD.get();
    }

    public ChargeSize size() {
        return ChargeSize.of(getItem());
    }

    @Override
    protected double getDefaultGravity() {
        return switch (size()) {
            case CARD -> 0.006;
            case SMALL -> 0.02;
            case TOOL -> 0.025;
            case BLOCK -> 0.035;
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            Vec3 v = getDeltaMovement();
            int motes = size() == ChargeSize.BLOCK ? 4 : 2;
            for (int i = 0; i < motes; i++) {
                double back = random.nextDouble();
                int color = random.nextInt(4) == 0 ? GambitBlast.WHITE : random.nextBoolean() ? GambitBlast.PINK : GambitBlast.VIOLET;
                double wide = size().scale * 0.35;
                level().addParticle(new EnergyParticleOptions(color, 0.6F), getX() - v.x * back + (random.nextDouble() - 0.5) * wide,
                        getY() + 0.15 - v.y * back + (random.nextDouble() - 0.5) * wide, getZ() - v.z * back + (random.nextDouble() - 0.5) * wide,
                        0, 0, 0);
            }
        } else if (isAlive() && (life += SlowMotion.timeScale(this)) > MAX_LIFE) {
            goOff(null);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide() && isAlive()) {
            setPos(result.getLocation());
            goOff(result instanceof EntityHitResult hit ? hit.getEntity() : null);
        }
    }

    private void goOff(@org.jetbrains.annotations.Nullable Entity struck) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        ChargeSize size = size();
        ItemStack left = returns ? worn(getItem().copy()) : ItemStack.EMPTY;
        // (a step back from the wall, so the blast is in the open and what falls does not fall into it)
        Vec3 way = getDeltaMovement();
        Vec3 at = position().add(0, 0.1, 0).subtract(way.lengthSqr() < 1.0E-6 ? Vec3.ZERO : way.normalize().scale(0.25));
        discard();
        GambitBlast.explode(server, getOwner() instanceof ServerPlayer owner && owner.level() == server ? owner : null, at,
                size.radius, size.damage, size.breaks, struck, this);
        if (!left.isEmpty()) {
            ItemEntity fallen = new ItemEntity(server, at.x, at.y, at.z, left);
            fallen.setDefaultPickUpDelay();
            server.addFreshEntity(fallen);
        }
    }

    /** The thing after the blast: worn a little, or broken. */
    private static ItemStack worn(ItemStack stack) {
        if (stack.isDamageableItem()) {
            int damage = stack.getDamageValue() + Math.max(1, stack.getMaxDamage() / WEAR);
            if (damage >= stack.getMaxDamage()) {
                return ItemStack.EMPTY;
            }
            stack.setDamageValue(damage);
        }
        return stack;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Returns", returns);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Returns")) {
            returns = tag.getBoolean("Returns");
        }
    }
}
