package com.kolodkingal.enhanced.mystique;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.Platform;
import com.kolodkingal.enhanced.power.LokiForm;
import com.kolodkingal.enhanced.power.PowerData;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What an animal's shape gives Mystique (3.33, Yuval: "when she transforms into animal she gets their abilities but not if
 * she transforms to mutant"): a bat flies and sees in the dark, a dolphin swims, a spider climbs, a bee stings with
 * poison. A player's shape gives nothing, whoever that player is, nor does a character of this mod.
 *
 * <p>The table is by the creature's id, so that a creature only some versions have can be in it. Whatever is not in it
 * still has what the game itself says of its kind: breathing under water, no harm from a fall, no harm from fire.
 *
 * <p>(3.34.1, Yuval: "not be actual potions, just be modifiers") None of it is a potion effect: it is attribute modifiers
 * and rules of its own. Only sight in the dark is still the game's effect, unseen, because the game has no attribute for it.
 */
public final class AnimalGifts {
    public enum Trait {
        /** Flies (double-tap Space, or G). */
        FLY,
        /** Falls slowly, unless she sneaks. */
        FLUTTER,
        /** Lands on her feet. */
        SOFT_FALL,
        /** Swims fast and breathes under water. */
        SWIM,
        /** Climbs walls. */
        CLIMB,
        /** Fire and lava do nothing. */
        FIREPROOF,
        /** Never freezes. */
        WARM,
        /** Sees in the dark. */
        NIGHT_EYES,
        /** Her blows poison. */
        POISON,
        /** Her blows throw far. */
        RAM,
        /** Creepers and phantoms run from her. */
        SCARES_CREEPERS,
        /** Feeds on the grass she stands on. */
        GRAZE,
        /** Harmful effects wash off her. */
        MILK,
        /** Heals in water. */
        REGROW
    }

    /**
     * One creature's gifts. {@code speed} multiplies the walk, {@code jump} is added to the jump's strength (0.42 clears a
     * block, 0.6 two, 0.8 four), {@code attack} and {@code armor} are points, {@code step} blocks, {@code fly} the
     * flight's speed.
     */
    public record Gift(double speed, double jump, double attack, double armor, double sturdy, double step, float fly,
                       Set<Trait> traits) {
        boolean is(Trait trait) {
            return traits.contains(trait);
        }
    }

    public static final Gift NONE = new Gift(0, 0, 0, 0, 0, 0, 0, Set.of());
    private static final Map<String, Gift> TABLE = new HashMap<>();
    private static final Map<EntityType<?>, Gift> RESOLVED = new HashMap<>();

    private static final ResourceLocation SPEED = Enhanced.id("mystique_shape_speed");
    private static final ResourceLocation JUMP = Enhanced.id("mystique_shape_jump");
    private static final ResourceLocation ATTACK = Enhanced.id("mystique_shape_attack");
    private static final ResourceLocation ARMOR = Enhanced.id("mystique_shape_armor");
    private static final ResourceLocation KNOCKBACK = Enhanced.id("mystique_shape_knockback");
    private static final ResourceLocation STEP = Enhanced.id("mystique_shape_step");
    private static final ResourceLocation FALL = Enhanced.id("mystique_shape_fall");
    private static final ResourceLocation SWIM_SPEED = Enhanced.id("mystique_shape_swim");
    private static final ResourceLocation GRAVITY = Enhanced.id("mystique_shape_gravity");

    /** With this, swimming is as fast as with a dolphin's grace. */
    private static final double SWIM_BONUS = 1.5;
    /** Gravity while she flutters down: 0.01 of the usual 0.08, as in the game's slow falling. */
    private static final double FLUTTER_GRAVITY = -0.875;

    private static final ResourceLocation LOCATOR = Enhanced.id("mystique_unseen_on_locator_bar");
    /** (night vision flickers in its last ten seconds) */
    private static final int NIGHT_TICKS = 260;
    private static final int STING_TICKS = 120;
    private static final double RAM_PUSH = 1.6;
    private static final double SCARE_RANGE = 8.0;

    /** Until when (game time) someone who lost her wings in the air comes down gently. */
    private static final Map<UUID, Long> LANDING = new HashMap<>();
    /** Where someone who may flutter was last seen: lower than that, she is falling. */
    private static final Map<UUID, Double> HEIGHT = new HashMap<>();

    static {
        // ---- the animals of R ----
        gift("cat ocelot", 0.3, 0.1, 0, 0, 0, 0, 0, Trait.SOFT_FALL, Trait.NIGHT_EYES, Trait.SCARES_CREEPERS);
        gift("wolf", 0.35, 0, 3, 0, 0, 0, 0, Trait.NIGHT_EYES);
        gift("fox", 0.4, 0.2, 1, 0, 0, 0, 0, Trait.SOFT_FALL, Trait.NIGHT_EYES);
        gift("rabbit", 0.3, 0.3, 0, 0, 0, 0, 0, Trait.SOFT_FALL);
        gift("pig", 0.1, 0, 0, 2, 0, 0, 0, Trait.GRAZE);
        gift("cow mooshroom", 0, 0, 0, 4, 0.2, 0, 0, Trait.GRAZE, Trait.MILK);
        gift("sheep", 0, 0, 0, 3, 0, 0, 0, Trait.GRAZE, Trait.SOFT_FALL, Trait.WARM);
        gift("goat", 0.15, 0.38, 1, 0, 0, 0, 0, Trait.RAM, Trait.SOFT_FALL, Trait.GRAZE, Trait.WARM);
        gift("chicken", 0, 0, 0, 0, 0, 0, 0, Trait.FLUTTER, Trait.SOFT_FALL);
        gift("parrot", 0, 0, 0, 0, 0, 0, 0.055F, Trait.FLY);
        gift("bat", 0, 0, 0, 0, 0, 0, 0.06F, Trait.FLY, Trait.NIGHT_EYES);
        gift("bee", 0, 0, 0, 0, 0, 0, 0.045F, Trait.FLY, Trait.POISON);
        gift("horse zombie_horse skeleton_horse", 0.8, 0.25, 1, 0, 0, 0.5, 0, Trait.GRAZE);
        gift("donkey mule", 0.45, 0.12, 1, 3, 0.2, 0.5, 0, Trait.GRAZE);
        gift("llama trader_llama", 0.2, 0, 1, 3, 0.4, 0.5, 0, Trait.GRAZE, Trait.WARM);
        gift("camel camel_husk", 0.45, 0, 0, 2, 0.4, 0.9, 0);
        gift("panda", 0, 0, 5, 4, 0.5, 0, 0);
        gift("polar_bear", 0.1, 0, 5, 4, 0.6, 0.5, 0, Trait.SWIM, Trait.WARM);
        gift("turtle", 0, 0, 0, 12, 0.6, 0, 0, Trait.SWIM);
        gift("frog", 0, 0.35, 0, 0, 0, 0, 0, Trait.SWIM, Trait.SOFT_FALL);
        gift("axolotl", 0, 0, 1, 0, 0, 0, 0, Trait.SWIM, Trait.REGROW);
        gift("armadillo", 0, 0, 0, 14, 0.4, 0, 0);
        // ---- and other animals she may copy ----
        gift("dolphin", 0, 0, 2, 0, 0, 0, 0, Trait.SWIM);
        gift("cod salmon tropical_fish tadpole squid glow_squid nautilus", 0, 0, 0, 0, 0, 0, 0, Trait.SWIM);
        gift("pufferfish", 0, 0, 0, 0, 0, 0, 0, Trait.SWIM, Trait.POISON);
        gift("guardian", 0, 0, 2, 6, 0, 0, 0, Trait.SWIM);
        gift("spider", 0.2, 0, 1, 0, 0, 0, 0, Trait.CLIMB, Trait.NIGHT_EYES);
        gift("cave_spider", 0.2, 0, 1, 0, 0, 0, 0, Trait.CLIMB, Trait.NIGHT_EYES, Trait.POISON);
        gift("sniffer", 0, 0, 0, 6, 0.6, 0.5, 0, Trait.GRAZE);
        gift("hoglin zoglin", 0.1, 0, 5, 4, 0.6, 0, 0, Trait.RAM);
        gift("ravager", 0.1, 0, 7, 8, 0.8, 0.5, 0, Trait.RAM);
        gift("strider", 0, 0, 0, 0, 0, 0, 0, Trait.FIREPROOF);
        gift("allay vex", 0, 0, 0, 0, 0, 0, 0.055F, Trait.FLY);
        gift("phantom", 0, 0, 2, 0, 0, 0, 0.08F, Trait.FLY, Trait.NIGHT_EYES);
        gift("ghast happy_ghast", 0, 0, 0, 0, 0, 0, 0.05F, Trait.FLY, Trait.FIREPROOF);
        gift("blaze", 0, 0, 1, 0, 0, 0, 0.05F, Trait.FLY, Trait.FIREPROOF);
    }

    private static void gift(String ids, double speed, double jump, double attack, double armor, double sturdy, double step,
                             float fly, Trait... traits) {
        Set<Trait> set = EnumSet.noneOf(Trait.class);
        set.addAll(List.of(traits));
        Gift gift = new Gift(speed, jump, attack, armor, sturdy, step, fly, set);
        for (String id : ids.split(" ")) {
            TABLE.put(id, gift);
        }
    }

    /** What the shape she is in gives her: nothing as herself, in a player's shape or in that of a character of this mod. */
    public static Gift of(PowerData data) {
        if (!data.has(HeroAbility.MYSTIQUE_SHAPESHIFT) || data.form().isEmpty()) {
            return NONE;
        }
        return LokiForm.of(data).filter(form -> !form.isPlayer()).map(form -> of(form.type())).orElse(NONE);
    }

    public static Gift of(EntityType<?> type) {
        return RESOLVED.computeIfAbsent(type, AnimalGifts::resolve);
    }

    private static Gift resolve(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id.getNamespace().equals(Enhanced.MODID)) {
            return NONE;
        }
        Gift gift = id.getNamespace().equals("minecraft") ? TABLE.getOrDefault(id.getPath(), NONE) : NONE;
        Set<Trait> traits = EnumSet.noneOf(Trait.class);
        traits.addAll(gift.traits());
        if (type.is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) {
            traits.add(Trait.SOFT_FALL);
        }
        if (type.is(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES)) {
            traits.add(Trait.WARM);
        }
        if (type.fireImmune()) {
            traits.add(Trait.FIREPROOF);
        }
        return new Gift(gift.speed(), gift.jump(), gift.attack(), gift.armor(), gift.sturdy(), gift.step(), gift.fly(), traits);
    }

    /** Every tick, for every player: the attributes of the shape while she is in it, and none of them when she is not. */
    static void apply(ServerPlayer player, PowerData data) {
        Gift gift = of(data);
        attribute(player, Attributes.MOVEMENT_SPEED, SPEED, gift.speed(), Operation.ADD_MULTIPLIED_BASE);
        attribute(player, Attributes.JUMP_STRENGTH, JUMP, gift.jump(), Operation.ADD_VALUE);
        attribute(player, Attributes.ATTACK_DAMAGE, ATTACK, gift.attack(), Operation.ADD_VALUE);
        attribute(player, Attributes.ARMOR, ARMOR, gift.armor(), Operation.ADD_VALUE);
        attribute(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK, gift.sturdy(), Operation.ADD_VALUE);
        attribute(player, Attributes.STEP_HEIGHT, STEP, gift.step(), Operation.ADD_VALUE);
        attribute(player, Attributes.FALL_DAMAGE_MULTIPLIER, FALL, gift.is(Trait.SOFT_FALL) || gift.is(Trait.CLIMB) ? -1.0 : 0.0,
                Operation.ADD_MULTIPLIED_TOTAL);
        attribute(player, Platform.get().attributes().swimSpeed(), SWIM_SPEED, gift.is(Trait.SWIM) ? SWIM_BONUS : 0.0,
                Operation.ADD_MULTIPLIED_BASE);
        boolean flutters = flutters(player, gift);
        attribute(player, Attributes.GRAVITY, GRAVITY, flutters ? FLUTTER_GRAVITY : 0.0, Operation.ADD_MULTIPLIED_TOTAL);
        if (flutters) {
            player.fallDistance = 0.0F;
        }
        //#if >=1.21.11
        //$$ // (3.34.2, Yuval) an animal is not a player on anyone's locator bar
        //$$ attribute(player, Attributes.WAYPOINT_TRANSMIT_RANGE, LOCATOR, MystiqueAbilities.inCreatureShape(data) ? -1.0 : 0.0,
        //$$         Operation.ADD_MULTIPLIED_TOTAL);
        //#endif
    }

    /**
     * Whether she comes down slowly now: a chicken's shape (unless she sneaks), or wings just folded in the air. Only on the
     * way down, so that it never makes a jump higher.
     */
    private static boolean flutters(ServerPlayer player, Gift gift) {
        UUID id = player.getUUID();
        Long landing = LANDING.get(id);
        if (landing != null && (player.onGround() || player.level().getGameTime() >= landing)) {
            LANDING.remove(id);
            landing = null;
        }
        boolean may = landing != null || gift.is(Trait.FLUTTER) && !player.isShiftKeyDown();
        if (!may || player.onGround() || player.isInWater() || player.getAbilities().flying || player.isSpectator()) {
            HEIGHT.remove(id);
            return false;
        }
        double y = player.getY();
        Double before = HEIGHT.put(id, y);
        if (before == null) {
            return false;
        }
        // (no word from her game since the last look: as it was)
        return y < before || y == before && player.getAttribute(Attributes.GRAVITY).hasModifier(GRAVITY);
    }

    /** She lost her wings in the air: for this long, or until she lands, she comes down gently. */
    static void landGently(ServerPlayer player, int ticks) {
        LANDING.put(player.getUUID(), player.level().getGameTime() + ticks);
    }

    static void forget(UUID player) {
        LANDING.remove(player);
        HEIGHT.remove(player);
    }

    private static void attribute(ServerPlayer player, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                                  ResourceLocation id, double amount, Operation operation) {
        MystiqueAbilities.set(player, attribute, id, amount, amount != 0.0, operation);
    }

    /** Every tick of her own: what the shape does by itself. */
    static void tick(ServerPlayer player, PowerData data) {
        Gift gift = of(data);
        if (gift == NONE || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        if (gift.is(Trait.SWIM)) {
            player.setAirSupply(player.getMaxAirSupply());
        }
        if (gift.is(Trait.FIREPROOF)) {
            player.clearFire(); // (and fire's damage: MystiqueAbilities.fireproof)
        }
        if (gift.is(Trait.WARM)) {
            player.setTicksFrozen(0);
        }
        if (gift.is(Trait.NIGHT_EYES)) {
            seeInTheDark(player);
        }
        if (gift.is(Trait.REGROW) && player.isInWater() && now % 30 == 0) {
            player.heal(1.0F);
        }
        if (gift.is(Trait.GRAZE) && now % 100 == 0 && player.onGround() && player.getFoodData().needsFood()
                && player.level().getBlockState(player.getOnPos()).is(BlockTags.DIRT)) {
            player.getFoodData().eat(1, 0.6F);
        }
        if (gift.is(Trait.MILK) && now % 20 == 0) {
            List<Holder<MobEffect>> bad = new ArrayList<>();
            for (MobEffectInstance e : player.getActiveEffects()) {
                // (what milk cures: the game's own effects, not a hero's hold on her)
                if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                        && e.getEffect().getRegisteredName().startsWith("minecraft:")) {
                    bad.add(e.getEffect());
                }
            }
            bad.forEach(player::removeEffect);
        }
        if (gift.is(Trait.SCARES_CREEPERS) && now % 10 == 0) {
            for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SCARE_RANGE),
                    mob -> mob instanceof Creeper || mob instanceof Phantom)) {
                mob.setTarget(null);
                Vec3 away = mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
                Vec3 to = mob.position().add(away.scale(6.0));
                mob.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
            }
        }
    }

    /** Night vision with no particles and no icon, kept on her while the shape lasts. */
    private static void seeInTheDark(ServerPlayer player) {
        MobEffectInstance now = player.getEffect(MobEffects.NIGHT_VISION);
        if (now == null || now.getDuration() >= 0 && now.getDuration() < NIGHT_TICKS - 20) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_TICKS, 0, false, false, false));
        }
    }

    /** She changed shape: the long effect of the old one does not stay on her. */
    static void changed(ServerPlayer player) {
        MobEffectInstance night = player.getEffect(MobEffects.NIGHT_VISION);
        if (night != null && !night.isVisible() && !night.showIcon() && night.getDuration() <= NIGHT_TICKS) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** Her blow landed: a bee's sting, a goat's ram. */
    public static void onMeleeHit(ServerPlayer player, LivingEntity target) {
        Gift gift = of(com.kolodkingal.enhanced.power.Powers.get(player));
        if (gift.is(Trait.POISON)) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, STING_TICKS, 0), player);
        }
        if (gift.is(Trait.RAM)) {
            target.knockback(RAM_PUSH, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
    }

    private AnimalGifts() {
    }
}
