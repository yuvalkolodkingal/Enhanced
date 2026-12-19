package com.kolodkingal.enhanced.fantastic;

import com.kolodkingal.enhanced.ability.AreaTargets;
import com.kolodkingal.enhanced.network.FantasticFxPayload;
import com.kolodkingal.enhanced.platform.net.Net;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.thanos.StonePowers;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * The Fantastic Four of Earth-828 (3.26, Eilon's): {@link Power#MISTER_FANTASTIC} ({@link ReedAbilities}), {@link
 * Power#INVISIBLE_WOMAN} ({@link SueAbilities}), {@link Power#HUMAN_TORCH} ({@link TorchAbilities}) and {@link
 * Power#THING} ({@link ThingAbilities}). They are made by the cosmic rays, in the rocket by the Baxter Building
 * ({@code fantastic.world.CosmicRocket}). What the four share is here: who their blows may hurt, how they hurt, the
 * modifiers of their bodies and the moments everyone near sees ({@link FantasticFxPayload}).
 */
public final class FantasticFour {
    /** The four, in the family's order: Reed, Sue, Johnny, Ben. */
    public static final Set<Power> HEROES = EnumSet.of(Power.MISTER_FANTASTIC, Power.INVISIBLE_WOMAN, Power.HUMAN_TORCH,
            Power.THING);

    private FantasticFour() {
    }

    public static boolean is(Power power) {
        return HEROES.contains(power);
    }

    /** Whether the hero's blows may hurt the creature (PvP, teams, pets, Creative, the area rule). */
    public static boolean mayHurt(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && !target.isSpectator() && AreaTargets.mayHurt(player, target, true);
    }

    /** Hurts the creature with a hero's power (the blow always lands, as the stones' do). */
    public static boolean hurt(ServerPlayer player, Entity target, float amount) {
        return hurt(player, target, ModDamageTypes.HERO_POWER, amount, null);
    }

    public static boolean hurt(ServerPlayer player, Entity target, ResourceKey<DamageType> type, float amount, @Nullable Entity direct) {
        return StonePowers.hurt(player.serverLevel(), player, target, type, amount, direct);
    }

    /** Throws the creature away from {@code from}. */
    public static void push(LivingEntity target, Vec3 from, double strength, double lift, @Nullable Entity pusher) {
        StonePowers.shove(target, from, strength, lift, pusher);
    }

    /** Shows the moment to everyone within 96 blocks (the hero too). */
    public static void fx(ServerPlayer player, int kind, Vec3 a, Vec3 b, int arg, int arg2) {
        fx(player.serverLevel(), player.getId(), kind, a, b, arg, arg2);
    }

    public static void fx(ServerLevel level, int entityId, int kind, Vec3 a, Vec3 b, int arg, int arg2) {
        Net.sendToPlayersNear(level, null, a.x, a.y, a.z, 96, new FantasticFxPayload(kind, entityId, a, b, arg, arg2));
    }

    static void setModifier(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount,
            boolean present) {
        setModifier(entity, attribute, id, amount, present, AttributeModifier.Operation.ADD_VALUE);
    }

    static void setModifier(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount,
            boolean present, AttributeModifier.Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (present) {
            if (existing == null || existing.amount() != amount || existing.operation() != operation) {
                instance.removeModifier(id);
                instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
            }
        } else if (existing != null) {
            instance.removeModifier(id);
        }
    }
}
