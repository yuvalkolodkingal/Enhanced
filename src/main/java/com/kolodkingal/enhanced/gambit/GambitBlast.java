package com.kolodkingal.enhanced.gambit;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.ability.BlockRights;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The explosion of a thing Gambit charged (3.31): it hurts and throws back what he may hurt round it (never himself), less
 * the farther, and breaks blocks only where a power may ({@link BlockRights#mayBlast}). Pink, violet and white.
 */
public final class GambitBlast {
    public static final int PINK = 0xFF4FD8;
    public static final int VIOLET = 0x9A3CFF;
    public static final int WHITE = 0xFFF0FF;
    /** What the edge of the blast still does of its full damage. */
    private static final float EDGE = 0.4F;
    /** Blocks harder than this against explosions stand (obsidian is 1200, stone 6). */
    private static final float TOUGH = 100.0F;

    /**
     * @param struck the creature it struck itself: it takes the full damage
     * @param direct the thing that exploded, or null for his touch
     * @return who was hurt
     */
    public static List<LivingEntity> explode(ServerLevel level, @Nullable ServerPlayer owner, Vec3 at, double radius,
            float damage, double breaks, @Nullable Entity struck, @Nullable Entity direct) {
        show(level, at, radius);
        List<LivingEntity> hurt = new ArrayList<>();
        if (owner == null) {
            return hurt; // (he left the server while it flew: only the light is left)
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1.0),
                e -> e != owner && e.isAlive() && !e.isSpectator())) {
            Vec3 centre = e.getBoundingBox().getCenter();
            double away = Math.max(0.0, centre.distanceTo(at) - e.getBbWidth() * 0.5);
            boolean hit = e == struck;
            if (!hit && away > radius || !AreaTargets.mayHurt(owner, e, hit)) {
                continue;
            }
            float share = hit ? 1.0F : 1.0F - (1.0F - EDGE) * (float) Math.min(1.0, away / radius);
            if (StonePowers.hurt(level, owner, e, ModDamageTypes.GAMBIT_BLAST, damage * share, direct)) {
                StonePowers.shove(e, hit ? owner.position() : at, (0.35 + 0.2 * radius) * share, 0.18 + 0.05 * radius, owner);
                hurt.add(e);
            }
        }
        if (breaks > 0.0) {
            breakBlocks(level, owner, at, breaks);
        }
        return hurt;
    }

    /** Breaks the blocks within {@code radius}; about one in three drops. Returns how many broke. */
    static int breakBlocks(ServerLevel level, ServerPlayer owner, Vec3 at, double radius) {
        int broken = 0;
        int r = (int) Math.ceil(radius);
        BlockPos heart = BlockPos.containing(at);
        for (BlockPos near : BlockPos.betweenClosed(heart.offset(-r, -r, -r), heart.offset(r, r, r))) {
            if (Vec3.atCenterOf(near).distanceTo(at) > radius) {
                continue;
            }
            BlockPos pos = near.immutable();
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0.0F
                    || state.getBlock().getExplosionResistance() > TOUGH || !BlockRights.mayBlast(owner, level, pos)) {
                continue;
            }
            if (level.destroyBlock(pos, level.random.nextInt(3) == 0, owner)) {
                broken++;
            }
        }
        return broken;
    }

    private static void show(ServerLevel level, Vec3 at, double radius) {
        double spread = radius * 0.22;
        int many = (int) (14 + radius * 14);
        level.sendParticles(new EnergyParticleOptions(PINK, 1.6F), at.x, at.y, at.z, many, spread, spread, spread, 0.12 * radius);
        level.sendParticles(new EnergyParticleOptions(VIOLET, 1.4F), at.x, at.y, at.z, many * 2 / 3, spread, spread, spread, 0.1 * radius);
        level.sendParticles(new EnergyParticleOptions(WHITE, 1.1F), at.x, at.y, at.z, many / 3, spread * 0.5, spread * 0.5, spread * 0.5, 0.07 * radius);
        level.sendParticles(radius >= 3.0 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        float big = (float) Math.min(1.0, radius / 4.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F + 1.2F * big, 1.7F - 0.8F * big);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    private GambitBlast() {
    }
}
