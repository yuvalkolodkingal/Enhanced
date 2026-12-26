package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.asgard.AsgardProgress;
import com.kolodkingal.enhanced.registry.ModAttachments;
import com.kolodkingal.enhanced.item.GungnirItem;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * (3.27, Eilon) Thor the All-Father: Thor who has once held Gungnir, his father's spear (anywhere in his inventory), takes up
 * the Odin Force for good (3.27.2, Yuval: he need not keep carrying it; {@link AsgardProgress#ALLFATHER}, cleared when he is
 * Thor no more). All his powers turn the Odin Force's gold (OdinAbilities.GOLD), and everything he is grows three times as
 * strong: his blows, his speed on foot and in the air, his armour, his health and his lightning. As the All-Father he can
 * also charge his axe and his hammer with golden energy (Sneak + B): for {@link #CHARGE_TICKS} they shine gold and strike
 * twice as hard again.
 */
public final class ThorAllFather {
    /** Everything three times as strong. */
    public static final double FACTOR = 3.0;
    /** A golden weapon strikes this many times harder again (its throw, its beam, and +{@link #CHARGED_MELEE} in the hand). */
    public static final double CHARGED_FACTOR = 2.0;
    public static final double CHARGED_MELEE = 10.0;
    /** How long a golden charge lasts: a minute. */
    public static final int CHARGE_TICKS = 1200;
    /** The cooldown of the charge. */
    public static final int CHARGE_COOLDOWN = 100;
    /** The fastest the All-Father flies. */
    public static final float MAX_FLIGHT = 0.4F;
    /** His powers in the Odin Force's colours (3.27.2: Odin's own). */
    public static final int GOLD = com.kolodkingal.enhanced.odin.OdinAbilities.GOLD;
    public static final int GOLD_GLOW = com.kolodkingal.enhanced.odin.OdinAbilities.WHITE_GOLD;

    private static final ResourceLocation STRENGTH = Enhanced.id("thor_allfather_strength");
    private static final ResourceLocation SPEED = Enhanced.id("thor_allfather_speed");
    private static final ResourceLocation ARMOR = Enhanced.id("thor_allfather_armor");
    private static final ResourceLocation TOUGHNESS = Enhanced.id("thor_allfather_toughness");
    private static final ResourceLocation HEALTH = Enhanced.id("thor_allfather_health");
    private static final ResourceLocation GOLD_BLOW = Enhanced.id("thor_gold_weapon");

    private ThorAllFather() {
    }

    /** Whether this player is Thor the All-Father (synced: the client asks it for the golden lightning). */
    public static boolean is(@Nullable Entity entity) {
        return entity instanceof Player player && Powers.get(player).is(Live.THOR_ALLFATHER);
    }

    public static boolean is(PowerData data) {
        return data.is(Live.THOR_ALLFATHER);
    }

    /** The factor of all his powers: 3 as the All-Father, else 1. */
    public static double factor(@Nullable Entity entity) {
        return is(entity) ? FACTOR : 1.0;
    }

    /** Gungnir anywhere in his inventory (hands, armour slots and all). */
    public static boolean carriesGungnir(Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (GungnirItem.isGungnir(inventory.getItem(slot))) {
                return true;
            }
        }
        return GungnirItem.isGungnir(player.getOffhandItem());
    }

    /** (3.39) Whether the Odin Force comes to him: Gungnir calls it, and for a Thor who upgrades, the menu's All-Father. */
    private static boolean worthy(ServerPlayer player) {
        return Powers.is(player, Power.THOR) && com.kolodkingal.enhanced.upgrade.Upgrades.active(player) != null
                ? com.kolodkingal.enhanced.upgrade.Upgrades.open(player, com.kolodkingal.enhanced.upgrade.UpgradeTree.THOR_ALLFATHER)
                : carriesGungnir(player);
    }

    /** Every tick of Thor: the first time Gungnir comes to him he takes up the Odin Force, and keeps it from then on. */
    public static void tick(ServerPlayer player, PowerData data) {
        AsgardProgress progress = ModAttachments.ASGARD.get(player);
        boolean thor = data.power() == Power.THOR
                || data.power() == Power.CUSTOM && data.has(com.kolodkingal.enhanced.custom.HeroAbility.THOR_ALLFATHER); // (3.34.5)
        if (thor && !progress.has(AsgardProgress.ALLFATHER) && !player.isSpectator() && worthy(player)) {
            progress = progress.with(AsgardProgress.ALLFATHER);
            ModAttachments.ASGARD.set(player, progress);
            rise(player);
        }
        boolean now = thor && progress.has(AsgardProgress.ALLFATHER);
        if (now != data.is(Live.THOR_ALLFATHER)) {
            data.set(Live.THOR_ALLFATHER, now);
        }
        ServerLevel level = player.serverLevel();
        if (now && player.tickCount % 4 == 0) {
            level.sendParticles(new EnergyParticleOptions(GOLD, 0.6F), player.getX(), player.getY() + 1.0, player.getZ(), 2,
                    0.35, 0.6, 0.35, 0.02);
        }
        if (player.tickCount % 10 == 0) {
            expireCharges(player, level.getGameTime());
        }
        if (player.tickCount % 3 == 0 && ThorAbilities.holdsWeapon(player) && charged(ThorAbilities.heldWeapon(player), level.getGameTime())) {
            level.sendParticles(new EnergyParticleOptions(GOLD, 0.5F), player.getX(), player.getY() + 1.1, player.getZ(), 1,
                    0.4, 0.3, 0.4, 0.04);
        }
    }

    /** He takes up Gungnir: golden lightning falls on him. */
    private static void rise(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(player.getX(), player.getY(), player.getZ());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(new EnergyParticleOptions(GOLD, 1.4F), player.getX(), player.getY() + 1.0, player.getZ(), 80,
                0.6, 1.2, 0.6, 0.3);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 0.8F);
        player.displayClientMessage(Component.translatable("message.enhanced.thor.allfather.on").withStyle(ChatFormatting.GOLD), true);
    }

    /** He is Thor no more: the Odin Force leaves him (held Gungnir again as Thor, he takes it up again). */
    public static void forget(ServerPlayer player, PowerData data) {
        data.set(Live.THOR_ALLFATHER, false);
        lose(player);
    }

    /** The Odin Force is not his any more, whoever he is now. */
    public static void lose(ServerPlayer player) {
        AsgardProgress progress = ModAttachments.ASGARD.get(player);
        if (progress.has(AsgardProgress.ALLFATHER)) {
            ModAttachments.ASGARD.set(player, progress.without(AsgardProgress.ALLFATHER));
        }
    }

    /** His body as the All-Father (with Thor's own body, ThorAbilities.applyBody, already on). */
    public static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = is(data);
        // three times the strength, the speed, the armour and the health of Thor
        PowerTicker.setModifier(player, Attributes.ATTACK_DAMAGE, STRENGTH, FACTOR - 1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        PowerTicker.setModifier(player, Attributes.MOVEMENT_SPEED, SPEED, FACTOR - 1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        PowerTicker.setModifier(player, Attributes.ARMOR, ARMOR, FACTOR - 1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        PowerTicker.setModifier(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS, 6.0, on);
        PowerTicker.setModifier(player, Attributes.MAX_HEALTH, HEALTH, FACTOR - 1.0, on, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        boolean golden = ThorAbilities.holdsWeapon(player) && charged(ThorAbilities.heldWeapon(player), player.serverLevel().getGameTime());
        PowerTicker.setModifier(player, Attributes.ATTACK_DAMAGE, GOLD_BLOW, CHARGED_MELEE, golden);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /** His flight speed: three times Thor's, up to {@link #MAX_FLIGHT}. */
    public static float flightSpeed(float thors) {
        return Math.min(MAX_FLIGHT, thors * (float) FACTOR);
    }

    // ---- Sneak + B: the golden charge ----

    /** Whether the weapon shines with golden energy at {@code now}. */
    public static boolean charged(ItemStack stack, long now) {
        Long until = stack.get(ModDataComponents.GOLD_CHARGE.get());
        return until != null && until > now;
    }

    /** What a golden charge adds to the weapon's own strength: {@link #CHARGED_FACTOR} while it lasts, else 1. */
    public static double chargeFactor(ItemStack stack, long now) {
        return charged(stack, now) ? CHARGED_FACTOR : 1.0;
    }

    /**
     * Sneak + B: the All-Father charges every Mjolnir and Stormbreaker he carries with golden energy. Returns how many weapons
     * he charged (0: he is not the All-Father, has none, or the charge is not ready).
     */
    public static int charge(ServerPlayer player, PowerData data) {
        if (!is(data)) {
            player.displayClientMessage(Component.translatable("message.enhanced.thor.gold_charge.needs_gungnir"), true);
            return 0;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (!data.isReady(com.kolodkingal.enhanced.custom.HeroAbility.THOR_GOLD_CHARGE, now)) {
            return 0;
        }
        int charged = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            charged += chargeStack(inventory.getItem(slot), now);
        }
        if (ThorAbilities.isWeapon(player.getOffhandItem()) && !hasSlotFor(player, player.getOffhandItem())) {
            charged += chargeStack(player.getOffhandItem(), now);
        }
        if (charged == 0) {
            player.displayClientMessage(Component.translatable("message.enhanced.thor.gold_charge.no_weapon"), true);
            return 0;
        }
        data.startCooldown(com.kolodkingal.enhanced.custom.HeroAbility.THOR_GOLD_CHARGE, now, CHARGE_COOLDOWN);
        level.sendParticles(new EnergyParticleOptions(GOLD, 1.2F), player.getX(), player.getY() + 1.2, player.getZ(), 60,
                0.5, 0.8, 0.5, 0.25);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.4F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6F, 1.5F);
        player.displayClientMessage(Component.translatable("message.enhanced.thor.gold_charge.on").withStyle(ChatFormatting.GOLD), true);
        return charged;
    }

    private static boolean hasSlotFor(Player player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot) == stack) {
                return true;
            }
        }
        return false;
    }

    private static int chargeStack(ItemStack stack, long now) {
        if (!ThorAbilities.isWeapon(stack)) {
            return 0;
        }
        stack.set(ModDataComponents.GOLD_CHARGE.get(), now + CHARGE_TICKS);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return 1;
    }

    /** A charge that has run out leaves the weapon (its golden shine too). */
    public static void expire(ItemStack stack, long now) {
        Long until = stack.get(ModDataComponents.GOLD_CHARGE.get());
        if (until != null && until <= now) {
            stack.remove(ModDataComponents.GOLD_CHARGE.get());
            stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        }
    }

    private static void expireCharges(Player player, long now) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            expire(inventory.getItem(slot), now);
        }
        expire(player.getOffhandItem(), now);
    }
}
