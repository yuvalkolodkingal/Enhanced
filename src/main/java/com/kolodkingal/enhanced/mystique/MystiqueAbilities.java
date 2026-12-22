package com.kolodkingal.enhanced.mystique;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.ability.Raycasts;
import com.kolodkingal.enhanced.asgard.npc.AsgardianEntity;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.protect.Shelters;
import com.kolodkingal.enhanced.registry.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;

/**
 * Mystique (3.32): Raven Darkhölme of the X-Men, Eilon's ask. One power, the change of shape: R makes her a random animal
 * (another one each time), Sneak + R whoever she looks at, creature or player, as Loki does; Sneak + R at nothing is her
 * own shape again. Her body ({@link HeroAbility#MYSTIQUE_BODY}) has two more hearts, is faster and hits harder.
 *
 * <p>The shape is {@link PowerData#form()}, drawn for everyone by {@code client.Shapeshifts}; creatures of the kind she
 * passes as leave her alone ({@code LokiAbilities.passesAs}).
 */
public final class MystiqueAbilities {
    public static final double RANGE = 24.0;
    public static final double HEALTH_BONUS = 4.0;
    public static final double ATTACK_BONUS = 4.0;
    public static final double SPEED_BONUS = 0.25;

    /** What R makes of her: only animals, and only ones that every version of the game has. */
    public static final List<EntityType<?>> ANIMALS = List.of(EntityType.CAT, EntityType.OCELOT, EntityType.WOLF, EntityType.FOX,
            EntityType.RABBIT, EntityType.PIG, EntityType.COW, EntityType.MOOSHROOM, EntityType.SHEEP, EntityType.GOAT,
            EntityType.CHICKEN, EntityType.PARROT, EntityType.BAT, EntityType.BEE, EntityType.HORSE, EntityType.DONKEY,
            EntityType.LLAMA, EntityType.CAMEL, EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.TURTLE, EntityType.FROG,
            EntityType.AXOLOTL, EntityType.ARMADILLO);

    private static final ResourceLocation BODY_HEALTH = Enhanced.id("mystique_body_health");
    private static final ResourceLocation BODY_ATTACK = Enhanced.id("mystique_body_attack");
    private static final ResourceLocation BODY_SPEED = Enhanced.id("mystique_body_speed");

    /** Her skin turning over, and the glint on its edge. */
    private static final int SCALE_BLUE = 0x2F62C8;
    private static final int SCALE_GLINT = 0x9FD0FF;

    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        if (!down || ability != 1 || player.isSpectator()) {
            return;
        }
        if (alt) {
            copy(player, data);
        } else {
            randomAnimal(player, data);
        }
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
        data.setForm(form.serialize());
        if (!form.isPlayer()) {
            // Creatures of her new kind stop hunting her at once, as they do Loki.
            for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48.0),
                    mob -> mob.getType() == form.type() && !Shelters.shelters(player, mob))) {
                if (mob.getTarget() == player) {
                    mob.setTarget(null);
                }
                if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                        && mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
            }
        }
        ripple(player);
        player.displayClientMessage(Component.translatable("message.enhanced.shapeshift.into", name), true);
    }

    /** Her own shape again (also what a Soul Stone does to her: {@code LokiAbilities.unmask}). */
    public static void trueForm(ServerPlayer player, PowerData data) {
        data.setForm("");
        ripple(player);
    }

    /** The change: her scales turn over from the feet up, a wave of blue with a glint on it. */
    private static void ripple(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 36; i++) {
            double angle = i * Math.PI * 2.0 / 12.0 + i / 12 * 0.26;
            double x = player.getX() + Math.cos(angle) * 0.45;
            double z = player.getZ() + Math.sin(angle) * 0.45;
            // (a count of 0 sends one particle with the offsets as its motion: up along her body)
            level.sendParticles(new EnergyParticleOptions(i % 3 == 0 ? SCALE_GLINT : SCALE_BLUE, 1.2F), x,
                    player.getY() + 0.1 + i / 12 * 0.6, z, 0, 0.0, 0.09, 0.0, 1.0);
        }
        level.sendParticles(new EnergyParticleOptions(SCALE_BLUE, 1.4F), player.getX(), player.getY() + 0.9, player.getZ(),
                30, 0.25, 0.5, 0.25, 0.02);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    static void tick(PowerData data) {
        if (data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) && !data.form().isEmpty() && LokiForm.of(data).isEmpty()) {
            data.setForm(""); // (the creature she copied no longer exists: a removed mod)
        }
    }

    static void applyBody(ServerPlayer player, PowerData data) {
        boolean on = data.has(HeroAbility.MYSTIQUE_BODY);
        double k = on ? data.bodyScale(HeroAbility.MYSTIQUE_BODY) : 0.0;
        set(player, Attributes.MAX_HEALTH, BODY_HEALTH, HEALTH_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_DAMAGE, BODY_ATTACK, ATTACK_BONUS * k, on, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.MOVEMENT_SPEED, BODY_SPEED, SPEED_BONUS * k, on, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount,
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
    }

    private MystiqueAbilities() {
    }
}
