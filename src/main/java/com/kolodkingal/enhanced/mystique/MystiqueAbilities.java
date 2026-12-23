package com.kolodkingal.enhanced.mystique;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.PowerTicker;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;

/**
 * Mystique (3.32): Raven Darkhölme of the X-Men, Eilon's ask. One power, the change of shape: R makes her a random animal
 * (another one each time), Sneak + R whoever she looks at, creature or player, as Loki does; Sneak + R at nothing is her
 * own shape again. Her body ({@link HeroAbility#MYSTIQUE_BODY}) has two more hearts, is faster and hits harder, and (3.33)
 * no poison works on it. G grows wings on her back or folds them away ({@link HeroAbility#MYSTIQUE_WINGS}); an animal's
 * shape gives her what the animal can do ({@link AnimalGifts}), a player's shape only the looks.
 *
 * <p>The shape is {@link PowerData#form()}, drawn for everyone by {@code client.Shapeshifts}; creatures of the kind she
 * passes as leave her alone ({@code LokiAbilities.passesAs}), and in an animal's shape so does everyone else until she
 * attacks them ({@link Unnoticed}).
 */
public final class MystiqueAbilities {
    public static final double RANGE = 24.0;
    public static final double HEALTH_BONUS = 4.0;
    public static final double ATTACK_BONUS = 4.0;
    public static final double SPEED_BONUS = 0.25;
    /** Her wings' speed in the air (Falcon's is 0.1). */
    public static final float WINGS_SPEED = 0.08F;
    /** Folding her wings (or losing a bird's shape) in the air she comes down gently for this long. */
    private static final int LANDING_TICKS = 100;

    /** What R makes of her: only animals, and only ones that every version of the game has. */
    public static final List<EntityType<?>> ANIMALS = List.of(EntityType.CAT, EntityType.OCELOT, EntityType.WOLF, EntityType.FOX,
            EntityType.RABBIT, EntityType.PIG, EntityType.COW, EntityType.MOOSHROOM, EntityType.SHEEP, EntityType.GOAT,
            EntityType.CHICKEN, EntityType.PARROT, EntityType.BAT, EntityType.BEE, EntityType.HORSE, EntityType.DONKEY,
            EntityType.LLAMA, EntityType.CAMEL, EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.TURTLE, EntityType.FROG,
            EntityType.AXOLOTL, EntityType.ARMADILLO);

    private static final ResourceLocation BODY_HEALTH = Enhanced.id("mystique_body_health");
    private static final ResourceLocation BODY_ATTACK = Enhanced.id("mystique_body_attack");
    private static final ResourceLocation BODY_SPEED = Enhanced.id("mystique_body_speed");

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down || player.isSpectator()) {
            return;
        }
        if (ability == 2) {
            wings(player, data);
            return;
        }
        if (ability != 1) {
            return;
        }
        if (alt) {
            copy(player, data);
        } else {
            randomAnimal(player, data);
        }
    }

    /** Whether she is in the shape of a creature (not herself, not another player). */
    public static boolean inCreatureShape(PowerData data) {
        return data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) && !data.form().isEmpty()
                && LokiForm.of(data).filter(form -> !form.isPlayer()).isPresent();
    }

    /** G: grows her wings or folds them away; in the shape of an animal that flies, takes off or lands. */
    private static void wings(ServerPlayer player, PowerData data) {
        if (!data.has(HeroAbility.MYSTIQUE_WINGS)) {
            return;
        }
        if (inCreatureShape(data)) {
            if (AnimalGifts.of(data).is(AnimalGifts.Trait.FLY)) {
                PowerTicker.toggleFlight(player);
            } else {
                player.displayClientMessage(Component.translatable("message.enhanced.mystique.wings.shape"), true);
            }
            return;
        }
        boolean out = !data.is(Live.MYSTIQUE_WINGS);
        data.set(Live.MYSTIQUE_WINGS, out);
        if (!out) {
            land(player);
        }
        PowerTicker.applyPassives(player, data);
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS,
                0.5F, out ? 1.5F : 1.9F);
        player.displayClientMessage(Component.translatable(out ? "message.enhanced.mystique.wings.on"
                : "message.enhanced.mystique.wings.off"), true);
    }

    /** She can't fly any more: in the air, she comes down gently. */
    private static void land(ServerPlayer player) {
        if (player.getAbilities().flying && !player.isCreative() && !player.isSpectator()) {
            AnimalGifts.landGently(player, LANDING_TICKS);
        }
    }

    /** Whether her wings, or the wings of the animal she is, carry her now. */
    public static boolean flies(PowerData data) {
        return inCreatureShape(data) ? AnimalGifts.of(data).is(AnimalGifts.Trait.FLY)
                : data.has(HeroAbility.MYSTIQUE_WINGS) && data.is(Live.MYSTIQUE_WINGS);
    }

    public static float flightSpeed(PowerData data) {
        return inCreatureShape(data) ? AnimalGifts.of(data).fly() : WINGS_SPEED;
    }

    /** Whether she climbs walls: a spider's shape. Both sides. */
    public static boolean climbs(PowerData data) {
        return AnimalGifts.of(data).is(AnimalGifts.Trait.CLIMB);
    }

    /** Whether fire does nothing to them: Mystique in the shape of a creature it does nothing to. */
    public static boolean fireproof(LivingEntity entity) {
        return entity instanceof ServerPlayer player && AnimalGifts.of(Powers.get(player)).is(AnimalGifts.Trait.FIREPROOF);
    }

    /** Whether poison does nothing to this player. */
    public static boolean poisonProof(PowerData data) {
        return data.has(HeroAbility.MYSTIQUE_BODY);
    }

    /** R: a random animal, never the one she already is. */
    private static void randomAnimal(ServerPlayer player, PowerData data) {
        EntityType<?> now = LokiForm.of(data).filter(form -> !form.isPlayer()).map(LokiForm::type).orElse(null);
        EntityType<?> animal;
        do {
            animal = ANIMALS.get(player.getRandom().nextInt(ANIMALS.size()));
        } while (animal == now);
        become(player, data, LokiForm.creature(animal), LokiForm.creature(animal).displayName());
    }

    /** Sneak + R: whoever she looks at; at nothing, herself. */
    private static void copy(ServerPlayer player, PowerData data) {
        EntityHitResult hit = Raycasts.entity(player, RANGE, 0.3,
                e -> e != player && e.isAlive() && !e.isSpectator() && (e instanceof Mob || e instanceof Player), 1.0F);
        if (hit == null) {
            if (data.form().isEmpty()) {
                player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.nothing"), true);
            } else {
                trueForm(player, data);
                player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.self"), true);
            }
            return;
        }
        Entity target = hit.getEntity();
        Component name = target instanceof Player ? target.getName() : AsgardianEntity.kindOf(target);
        if (target.getType().is(ModTags.SHAPESHIFT_IMMUNE)) {
            player.displayClientMessage(Component.translatable("message.enhanced.mystique.cannot", name), true);
            return;
        }
        LokiForm form = target instanceof Player other
                ? LokiForm.player(other.getUUID(), other.getGameProfile().getName())
                : LokiForm.creature(target.getType());
        if (!form.serialize().equals(data.form())) {
            become(player, data, form, name);
        }
    }

    private static void become(ServerPlayer player, PowerData data, LokiForm form, Component name) {
        boolean flew = flies(data);
        data.setForm(form.serialize());
        if (!form.isPlayer()) {
            data.set(Live.MYSTIQUE_WINGS, false);
        }
        changed(player, data, flew);
        player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.into", name), true);
    }

    /** Her own shape again (also what a Soul Stone does to her: {@code LokiAbilities.unmask}). */
    public static void trueForm(ServerPlayer player, PowerData data) {
        boolean flew = flies(data);
        data.setForm("");
        changed(player, data, flew);
    }

    /**
     * Her shape changed. The change itself, her scales standing up and turning over in a wave from her eyes down, is drawn
     * by {@code client.ScaleFlip}; here is its sound, and what the old shape gave her goes.
     */
    private static void changed(ServerPlayer player, PowerData data, boolean flew) {
        if (flew && !flies(data)) {
            land(player);
        }
        AnimalGifts.changed(player);
        Unnoticed.changed(player, data);
        PowerTicker.applyPassives(player, data);
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.PLAYERS, 0.6F, 1.3F);
        // (the rustle of the scales)
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMADILLO_ROLL, SoundSource.PLAYERS,
                0.9F, 0.8F);
    }

    static void tick(ServerPlayer player, PowerData data) {
        if (data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) && !data.form().isEmpty() && LokiForm.of(data).isEmpty()) {
            data.setForm(""); // (the creature she copied no longer exists: a removed mod)
        }
        AnimalGifts.tick(player, data);
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.MYSTIQUE_BODY);
        double k = on ? data.bodyScale(HeroAbility.MYSTIQUE_BODY) : 0.0;
        set(player, Attributes.MAX_HEALTH, BODY_HEALTH, HEALTH_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_DAMAGE, BODY_ATTACK, ATTACK_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, BODY_SPEED, SPEED_BONUS * k, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        AnimalGifts.apply(player, data);
        if (on && player.hasEffect(MobEffects.POISON)) {
            player.removeEffect(MobEffects.POISON); // (she had it before she was Mystique; new poison never takes: CommonEvents)
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount,
            boolean present, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (!present) {
            if (existing != null) {
                instance.removeModifier(id);
            }
        } else if (existing == null || existing.amount() != amount || existing.operation() != operation) {
            instance.removeModifier(id);
            instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
        }
    }

    static void endAll(PowerData data) {
        if (data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) && !data.form().isEmpty()) {
            data.setForm("");
        }
        data.set(Live.MYSTIQUE_WINGS, false);
    }

    private MystiqueAbilities() {
    }
}
