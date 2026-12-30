package com.kolodkingal.enhanced.sentry;

import com.kolodkingal.enhanced.ability.BlockRights;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.ability.Telekinesis;
import com.kolodkingal.enhanced.boss.BossFights;
import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * V at the Sentry's full potential (3.44, Eilon): he looks at the ground, and a whole hill tears itself out of it and hangs
 * over him ({@link SentryHillEntity}); V again and it flies at what he looks at, Sneak + V and it falls. A creature or an arrow
 * he looks at is lifted as ever ({@link Telekinesis}), and Sneak + V with nothing held still lifts a block.
 *
 * <p>The hill leaves its hole only in natural ground (earth, sand, rock) that he may break, with {@code mobGriefing} on: never
 * in what somebody built.
 */
public final class SentryHill {
    public static final double RANGE = 40.0;
    /** How wide the hill is, from its middle, and how deep its hole. */
    public static final int RADIUS = 4;
    private static final int DEPTH = 3;
    /** Five seconds from throwing one to raising the next. */
    public static final int REST = 100;

    private static final Map<UUID, SentryHillEntity> HILLS = new HashMap<>();

    /** The hill over him, or null. */
    @Nullable
    public static SentryHillEntity over(ServerPlayer player) {
        SentryHillEntity hill = HILLS.get(player.getUUID());
        if (hill != null && (hill.isRemoved() || hill.thrown() || hill.level() != player.level())) {
            HILLS.remove(player.getUUID());
            return null;
        }
        return hill;
    }

    /** The key V. @return whether the hill has answered it (if not, it is his usual telekinesis) */
    static boolean press(ServerPlayer player, PowerData data, boolean alt) {
        SentryHillEntity hill = over(player);
        if (hill != null) {
            if (alt) {
                drop(player);
            } else {
                HILLS.remove(player.getUUID());
                hill.hurl(player);
                data.startCooldown(HeroAbility.SENTRY_TELEKINESIS, player.level().getGameTime(), REST);
            }
            return true;
        }
        if (alt || !data.fullPotential() || player.isSpectator() || Telekinesis.isHolding(player) || BossFights.isLocked(player)
                || Raycasts.entity(player, EnhancedConfig.TELEKINESIS_RANGE.get(), 0.3, e -> Telekinesis.canLift(player, e, Telekinesis.Mode.SENTRY)
                || Telekinesis.refusal(player, e, Telekinesis.Mode.SENTRY) != null, 1.0F) != null) {
            return false;
        }
        if (!data.isReady(HeroAbility.SENTRY_TELEKINESIS, player.level().getGameTime())) {
            return true; // (the HUD counts it)
        }
        return raise(player);
    }

    private static boolean raise(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.translatable("message.enhanced.sentry.no_hill").withStyle(net.minecraft.ChatFormatting.GOLD), true);
            return true;
        }
        BlockPos ground = hit.getBlockPos();
        if (Shelters.keepsOut(level, player, eyes, ground)) {
            player.displayClientMessage(Component.translatable("message.enhanced.shelter.grip_stopped"), true);
            return true;
        }
        BlockState top = level.getBlockState(ground);
        BlockState under = level.getBlockState(ground.below());
        BlockState deep = level.getBlockState(ground.below(DEPTH));
        top = natural(top) ? top : Blocks.STONE.defaultBlockState();
        under = natural(under) ? under : top.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : top;
        deep = natural(deep) ? deep : Blocks.STONE.defaultBlockState();
        SentryHillEntity hill = new SentryHillEntity(ModEntities.SENTRY_HILL.get(), level);
        hill.setOwner(player);
        hill.setGround(top, under, deep);
        hill.setPos(ground.getX() + 0.5, ground.getY() + 1.0 - SentryHillEntity.ROOT, ground.getZ() + 0.5);
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            dig(player, level, ground);
        }
        level.addFreshEntity(hill);
        HILLS.put(player.getUUID(), hill);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, top), ground.getX() + 0.5, ground.getY() + 1.2, ground.getZ() + 0.5,
                160, 2.6, 0.6, 2.6, 0.2);
        level.playSound(null, ground, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6F, 0.5F);
        level.playSound(null, ground, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
        return true;
    }

    /** The bowl the hill leaves: only natural ground that he may break. */
    private static void dig(ServerPlayer player, ServerLevel level, BlockPos ground) {
        for (int dy = 1; dy >= -DEPTH; dy--) {
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    double r = (dx * dx + dz * dz) / ((RADIUS + 0.3) * (RADIUS + 0.3)) + dy * dy / ((DEPTH + 0.4) * (DEPTH + 0.4));
                    BlockPos pos = ground.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (r > 1.0 || !natural(state) || state.hasBlockEntity() || !BlockRights.mayBlast(player, level, pos)) {
                        continue;
                    }
                    BlockPos above = pos.above();
                    BlockState plant = level.getBlockState(above);
                    if (!plant.isAir() && plant.canBeReplaced() && plant.getFluidState().isEmpty()) {
                        level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); // (it goes with the hill)
                    }
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /** Earth, sand and rock as the world is made of them. */
    static boolean natural(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.TERRACOTTA) || state.is(BlockTags.NYLIUM) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.END_STONE) || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.CALCITE);
    }

    /** It falls from over him, and hurts nobody. */
    static void drop(ServerPlayer player) {
        SentryHillEntity hill = HILLS.remove(player.getUUID());
        if (hill != null && !hill.isRemoved() && !hill.thrown()) {
            hill.fall();
        }
    }

    static void clear() {
        HILLS.clear();
    }

    private SentryHill() {
    }
}
