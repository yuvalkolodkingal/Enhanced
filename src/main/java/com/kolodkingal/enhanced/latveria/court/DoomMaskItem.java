package com.kolodkingal.enhanced.latveria.court;

import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Doom's Mask (3.29): what Doom leaves when he is beaten. Whoever puts it on (use) becomes Doctor Doom
 * ({@link Court#MASK_POWER}: his look and his powers) in a storm of green lightning and black smoke, and the mask is used up
 * (not in Creative). One sworn to Doom is released from his deal by it (the Book falls to ash; he broke no word).
 */
public class DoomMaskItem extends Item {
    public DoomMaskItem(Properties properties) {
        super(properties);
    }

    /** How long the transformation takes, from the mask raised to the face to Doom standing there (ticks). */
    public static final int TRANSFORM_TICKS = 44;
    /** The players in the middle of it, and how far they are (server side only; a log-out ends it, the mask kept). */
    private static final Map<UUID, Integer> TRANSFORMING = new HashMap<>();

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            if (Powers.is(server, Court.MASK_POWER)) {
                server.displayClientMessage(Component.translatable("message.enhanced.doom_mask.already").withStyle(ChatFormatting.GRAY), true);
            } else if (!TRANSFORMING.containsKey(server.getUUID())) {
                TRANSFORMING.put(server.getUUID(), 0);
                ServerLevel serverLevel = server.serverLevel();
                serverLevel.playSound(null, server.getX(), server.getY(), server.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4F, 0.5F);
                serverLevel.playSound(null, server.getX(), server.getY(), server.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    /** Whether the player is in the middle of becoming Doom. */
    public static boolean transforming(ServerPlayer player) {
        return TRANSFORMING.containsKey(player.getUUID());
    }

    /**
     * Each tick of a player who put the mask on: green-black smoke gathers and wraps him, green lightning comes down on him
     * from the air and climbs round him in a double helix, faster and faster, while he is lifted a little off the floor;
     * at the end the flash, the thunder and the ring thrown out along the floor, and he is Doom ({@link #transform}).
     */
    public static void tick(ServerPlayer player) {
        Integer at = TRANSFORMING.get(player.getUUID());
        if (at == null) {
            return;
        }
        if (!player.isAlive() || player.isRemoved()) {
            TRANSFORMING.remove(player.getUUID());
            return;
        }
        int t = at + 1;
        TRANSFORMING.put(player.getUUID(), t);
        ServerLevel level = player.serverLevel();
        RandomSource random = player.getRandom();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        float k = t / (float) TRANSFORM_TICKS;
        // the double helix of green and black, climbing faster as it comes to the end
        for (int i = 0; i < 4; i++) {
            double a = t * (0.25 + k * 0.5) + i * Math.PI / 2.0;
            double h = (t * 0.09 + i * 0.6) % 2.4;
            double r = 1.2 - k * 0.6;
            level.sendParticles(new EnergyParticleOptions(i % 2 == 0 ? Court.GREEN : Court.BLACK, i % 2 == 0 ? 1.0F : 1.4F),
                    x + Math.cos(a) * r, y + h, z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.6F), x, y + 1.0, z, 2, 0.5, 0.8, 0.5, 0.01);
        level.sendParticles(ParticleTypes.ENCHANT, x, y + 1.2, z, 4, 1.2, 1.0, 1.2, 0.8);
        if (t % 5 == 0) { // (lightning from the air onto him)
            Vec3 sky = new Vec3(x + (random.nextDouble() - 0.5) * 5.0, y + 6.0 + random.nextDouble() * 2.0, z + (random.nextDouble() - 0.5) * 5.0);
            CourtFx.arc(level, sky, new Vec3(x, y + 1.0 + random.nextDouble() * 0.8, z), Court.GREEN, random);
            level.playSound(null, x, y, z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35F, 1.4F + random.nextFloat() * 0.4F);
        }
        if (t < 24) { // lifted a hand's breadth off the floor, and held there
            player.setDeltaMovement(0.0, 0.03, 0.0);
            player.hurtMarked = true;
        } else {
            player.setDeltaMovement(0.0, 0.0, 0.0);
            player.hurtMarked = true;
        }
        if (t == 24) {
            level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.2F, 0.8F);
        }
        if (t < TRANSFORM_TICKS) {
            return;
        }
        TRANSFORMING.remove(player.getUUID());
        if (!player.getAbilities().instabuild && !take(player)) {
            return; // (the mask was dropped while it gathered: nothing happens)
        }
        transform(player);
    }

    /** Takes one mask from the player's hands or pack; false if he has none any more. */
    private static boolean take(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof DoomMaskItem) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    /** The end of it: the flash, the thunder, the ring along the floor, and he is Doctor Doom. */
    public static void transform(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        for (int i = 0; i < 90; i++) { // (a pillar of green and black from his feet to well over his head)
            double h = i / 90.0 * 6.0;
            double a = i * 0.5;
            level.sendParticles(new EnergyParticleOptions(Court.GREEN, 1.5F), x + Math.cos(a) * 0.7, y + h, z + Math.sin(a) * 0.7, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(new EnergyParticleOptions(Court.BLACK, 1.9F), x - Math.cos(a) * 0.7, y + h, z - Math.sin(a) * 0.7, 1, 0.0, 0.0, 0.0, 0.0);
        }
        CourtFx.shockRing(level, new Vec3(x, y + 0.15, z), 8.0);
        Court.flare(level, new Vec3(x, y + 1.0, z), 120, 0.8);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 1.0, z, 40, 0.5, 1.0, 0.5, 0.03);
        level.sendParticles(new EnergyParticleOptions(Court.CORE, 3.0F), x, y + 1.2, z, 4, 0.1, 0.2, 0.1, 0.0);
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, x, y, z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.9F, 0.5F);
        Powers.awaken(player, Court.MASK_POWER);
        CourtData.get(player.server).setVictor(player.getUUID());
        CourtDeal.check(player); // (a sworn one is released at once, not two seconds later)
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.enhanced.doom_mask.desc").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("item.enhanced.doom_mask.desc2").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
