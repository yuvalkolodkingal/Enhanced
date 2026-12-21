package com.kolodkingal.enhanced.fantastic.world;

import com.kolodkingal.enhanced.asgard.npc.AsgardTalk;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * H.E.R.B.I.E.'s kitchen (3.26.3, Eilon): ask him for something to eat and he heats it, a few seconds of humming with
 * smoke rising from his hands, then brings it over to you hot ("Bzzzt!"). Raw food you carry is what he cooks (one piece),
 * otherwise he makes a hot meal of his own.
 */
public final class HerbieKitchen {
    public static final int HEAT_TICKS = 60;
    /** What he cooks from what (the raw food a player carries). */
    public static final Map<Item, Item> COOKED = new LinkedHashMap<>();
    /** What he makes when the player brought nothing to cook. */
    static final Item[] MEALS = {Items.COOKED_BEEF, Items.BAKED_POTATO, Items.COOKED_CHICKEN, Items.MUSHROOM_STEW, Items.COOKED_SALMON};

    static {
        COOKED.put(Items.BEEF, Items.COOKED_BEEF);
        COOKED.put(Items.PORKCHOP, Items.COOKED_PORKCHOP);
        COOKED.put(Items.CHICKEN, Items.COOKED_CHICKEN);
        COOKED.put(Items.MUTTON, Items.COOKED_MUTTON);
        COOKED.put(Items.RABBIT, Items.COOKED_RABBIT);
        COOKED.put(Items.COD, Items.COOKED_COD);
        COOKED.put(Items.SALMON, Items.COOKED_SALMON);
        COOKED.put(Items.POTATO, Items.BAKED_POTATO);
        COOKED.put(Items.KELP, Items.DRIED_KELP);
    }

    /** A meal on its way: for whom, by which robot, where, when it is ready, and what. */
    record Order(UUID player, UUID herbie, ResourceKey<Level> level, long ready, ItemStack meal) {
    }

    private static final List<Order> ORDERS = new ArrayList<>();

    private HerbieKitchen() {
    }

    /** The player asks {@code herbie} for food. Returns whether a meal is now on its way (one at a time each). */
    public static boolean order(ServerPlayer player, AsgardianEntity herbie) {
        if (pending(player)) {
            return false;
        }
        ItemStack meal = null;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && meal == null; i++) {
            ItemStack stack = inv.getItem(i);
            Item cooked = stack.isEmpty() ? null : COOKED.get(stack.getItem());
            if (cooked != null) {
                herbie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(stack.getItem()));
                stack.shrink(1);
                meal = new ItemStack(cooked);
            }
        }
        if (meal == null) {
            meal = new ItemStack(MEALS[player.getRandom().nextInt(MEALS.length)]);
            herbie.setItemSlot(EquipmentSlot.MAINHAND, meal.copy());
        }
        ServerLevel level = player.serverLevel();
        ORDERS.add(new Order(player.getUUID(), herbie.getUUID(), level.dimension(), level.getGameTime() + HEAT_TICKS, meal));
        level.playSound(null, herbie.getX(), herbie.getY(), herbie.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.8F, 1.8F);
        return true;
    }

    /** Whether a meal is on its way to {@code player}. */
    public static boolean pending(ServerPlayer player) {
        for (Order o : ORDERS) {
            if (o.player().equals(player.getUUID())) {
                return true;
            }
        }
        return false;
    }

    public static void tick(MinecraftServer server) {
        if (ORDERS.isEmpty()) {
            return;
        }
        Iterator<Order> it = ORDERS.iterator();
        while (it.hasNext()) {
            Order o = it.next();
            ServerLevel level = server.getLevel(o.level());
            ServerPlayer player = server.getPlayerList().getPlayer(o.player());
            if (level == null || player == null || !(level.getEntity(o.herbie()) instanceof AsgardianEntity herbie) || !herbie.isAlive()) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (now < o.ready()) {
                // heating: smoke and a glow from his hands, his hum
                if (now % 5 == 0) {
                    Vec3 hands = herbie.position().add(herbie.getLookAngle().scale(0.4)).add(0, 1.0, 0);
                    level.sendParticles(ParticleTypes.SMOKE, hands.x, hands.y, hands.z, 3, 0.1, 0.05, 0.1, 0.01);
                    level.sendParticles(ParticleTypes.SMALL_FLAME, hands.x, hands.y - 0.1, hands.z, 1, 0.08, 0.02, 0.08, 0.0);
                }
                if (now % 20 == 0) {
                    level.playSound(null, herbie.getX(), herbie.getY(), herbie.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.NEUTRAL, 0.9F, 2.0F);
                }
                continue;
            }
            it.remove();
            // he brings it over (the house puts him back at his place after)
            if (player.level() == level && player.distanceToSqr(herbie) < 24 * 24) {
                Vec3 front = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4));
                herbie.moveTo(front.x, player.getY(), front.z, player.getYRot() + 180.0F, 0.0F);
                herbie.setYHeadRot(player.getYRot() + 180.0F);
            }
            herbie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            ItemStack meal = o.meal().copy();
            if (!player.getInventory().add(meal)) {
                player.drop(meal, false);
            }
            level.sendParticles(ParticleTypes.SMOKE, herbie.getX(), herbie.getY() + 1.2, herbie.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
            level.playSound(null, herbie.getX(), herbie.getY(), herbie.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.NEUTRAL, 1.0F, 1.6F);
            AsgardTalk.speak(herbie, player, "npc.enhanced.herbie.ready", List.of());
        }
    }

    static void clear() {
        ORDERS.clear();
    }
}
