package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The Baxter Building's elevator (3.26): the server's side of its screen. */
public final class Elevator {
    private Elevator() {
    }

    /** Whether the player stands by one of the elevator's panels. */
    static boolean near(ServerPlayer player) {
        for (int f = 0; f < Baxter.FLOORS.length; f++) {
            BlockPos panel = Baxter.panel(f);
            if (player.distanceToSqr(Vec3.atCenterOf(panel)) < 36 && player.level().getBlockState(panel).is(ModBlocks.BAXTER_ELEVATOR.get())) {
                return true;
            }
        }
        return false;
    }

    /** The rider chose a floor: the doors close, and open on it. Returns whether he went. */
    public static boolean ride(ServerPlayer player, int floor) {
        if (floor < 0 || floor >= Baxter.FLOORS.length || !near(player) || player.isPassenger()) {
            return false;
        }
        Vec3 to = Baxter.elevatorSpot(floor);
        if (Math.abs(player.getY() - to.y) < 1) {
            return false;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.6F, 1.4F);
        player.teleportTo(to.x, to.y, to.z);
        player.setYRot(180.0F);
        player.setYHeadRot(180.0F);
        player.fallDistance = 0.0F;
        player.level().playSound(null, to.x, to.y, to.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
        player.displayClientMessage(Component.translatable("message.enhanced.baxter.arrived",
                Component.translatable("screen.enhanced.elevator." + Baxter.FLOOR_IDS[floor])).withStyle(ChatFormatting.AQUA), true);
        return true;
    }
}
