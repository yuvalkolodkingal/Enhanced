package com.kolodkingal.enhanced.gambit.guild;

import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Breaking into a guild's vault (3.34): used once, its lock turns for {@link #CRACK_TICKS} ticks while the thief stays
 * within {@link #REACH} blocks of it; the alarm sends every guard around at them. Walking off, or dying, ends it.
 */
public final class VaultCracking {
    /** Eight seconds at the lock. */
    public static final int CRACK_TICKS = 160;
    /** How far from the vault its thief may move, dodging the guards. */
    public static final double REACH = 4.5;
    /** How far the alarm is heard. */
    public static final double ALARM = 24.0;

    private static final class Job {
        final ResourceKey<Level> level;
        final BlockPos vault;
        int ticks;

        Job(ResourceKey<Level> level, BlockPos vault) {
            this.level = level;
            this.vault = vault;
        }
    }

    private static final Map<UUID, Job> JOBS = new HashMap<>();

    /** The player puts a hand to the lock. */
    static void start(ServerPlayer player, BlockPos vault, GuildVaultBlock block) {
        if (player.isSpectator() || cracking(player)) {
            return;
        }
        Guild guild = block.guild();
        if (player.getInventory().contains(new ItemStack(guild.emblem()))) {
            say(player, Component.translatable("message.enhanced.guild_vault.have", new ItemStack(guild.emblem()).getHoverName()), ChatFormatting.GRAY);
            return;
        }
        JOBS.put(player.getUUID(), new Job(player.level().dimension(), vault.immutable()));
        player.serverLevel().playSound(null, vault, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 0.7F);
        alarm(player, vault, guild);
    }

    public static boolean cracking(ServerPlayer player) {
        return JOBS.containsKey(player.getUUID());
    }

    /** Every guard of the guild that hears it comes for the thief (never for Gambit). */
    private static void alarm(ServerPlayer player, BlockPos vault, Guild guild) {
        if (player.isCreative() || Powers.is(player, Power.GAMBIT)) {
            return;
        }
        for (GuildGuardEntity guard : player.serverLevel().getEntitiesOfClass(GuildGuardEntity.class,
                new net.minecraft.world.phys.AABB(vault).inflate(ALARM), g -> g.isAlive() && g.guild() == guild)) {
            if (guard.canAttack(player)) {
                guard.setTarget(player);
            }
        }
    }

    /** Every player's tick. */
    public static void tick(ServerPlayer player) {
        Job job = JOBS.get(player.getUUID());
        if (job == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 middle = Vec3.atCenterOf(job.vault);
        if (!player.isAlive() || level.dimension() != job.level || player.distanceToSqr(middle) > REACH * REACH) {
            JOBS.remove(player.getUUID());
            say(player, Component.translatable("message.enhanced.guild_vault.left"), ChatFormatting.RED);
            return;
        }
        BlockState state = level.getBlockState(job.vault);
        if (!(state.getBlock() instanceof GuildVaultBlock block) || state.getValue(GuildVaultBlock.OPEN)) {
            JOBS.remove(player.getUUID());
            return;
        }
        job.ticks++;
        if (job.ticks % 8 == 0) {
            level.playSound(null, job.vault, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, 0.8F + 0.8F * job.ticks / CRACK_TICKS);
            Vec3 face = middle.relative(state.getValue(GuildVaultBlock.FACING), 0.6);
            level.sendParticles(ParticleTypes.CRIT, face.x, face.y, face.z, 3, 0.15, 0.15, 0.15, 0.05);
        }
        if (job.ticks % 40 == 0) {
            level.playSound(null, job.vault, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.2F, 0.7F);
            alarm(player, job.vault, block.guild());
        }
        if (job.ticks < CRACK_TICKS) {
            if (job.ticks % 4 == 1) {
                int done = job.ticks * 20 / CRACK_TICKS;
                player.displayClientMessage(Component.translatable("message.enhanced.guild_vault.cracking").withStyle(ChatFormatting.WHITE)
                        .append(Component.literal(" " + "|".repeat(done)).withStyle(s -> s.withColor(block.guild().color())))
                        .append(Component.literal("|".repeat(20 - done)).withStyle(ChatFormatting.DARK_GRAY)), true);
            }
            return;
        }
        JOBS.remove(player.getUUID());
        block.open(level, job.vault, state);
        ItemStack emblem = new ItemStack(block.guild().emblem());
        Component name = emblem.getHoverName();
        if (!player.getInventory().add(emblem)) {
            player.drop(emblem, false);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
        player.displayClientMessage(Component.translatable("message.enhanced.guild_vault.open", name)
                .withStyle(s -> s.withColor(block.guild().color())), true);
    }

    private static void say(ServerPlayer player, Component text, ChatFormatting color) {
        player.displayClientMessage(text.copy().withStyle(color), true);
    }

    public static void forget(UUID player) {
        JOBS.remove(player);
    }

    public static void clear() {
        JOBS.clear();
    }

    private VaultCracking() {
    }
}
