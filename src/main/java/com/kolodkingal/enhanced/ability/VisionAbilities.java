package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.EnhancedConfig;
import com.kolodkingal.enhanced.custom.AbilityColors;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.item.InfinityStone;
import com.kolodkingal.enhanced.particle.EnergyParticleOptions;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModDamageTypes;
import com.kolodkingal.enhanced.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vision: a synthetic body with the Mind Stone in its forehead. Flies, fires the Mind Stone's beam (the stone's voice
 * sounds as it starts), phases through walls, and (3.17) charges a beam that grows with the charge.
 */
public final class VisionAbilities {
    private static final ResourceLocation BODY_HEALTH = Enhanced.id("vision_body_health");
    private static final ResourceLocation BODY_ARMOR = Enhanced.id("vision_body_armor");

    /** (3.17) The modifiers Density added (before it was removed): taken off any player who still carries them. */
    private static final String[][] OLD_DENSE = {{"armor", "vision_dense_armor"}, {"knockback", "vision_dense_knockback"},
            {"damage", "vision_dense_damage"}, {"punch", "vision_dense_punch"}, {"speed", "vision_dense_speed"},
            {"gravity", "vision_dense_gravity"}};

    // ---- input ----

    /** His own key: the Sneak variant is Sneak held. */
    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down) {
        onKey(player, data, ability, down, player.isShiftKeyDown());
    }

    /**
     * Key {@code ability} (his home key of the ability) went down or up; {@code alt}: its Sneak variant (3.4: said
     * explicitly, as a custom hero's key router calls it). None of Vision's keys has one.
     */
    static void onKey(ServerPlayer player, PowerData data, int ability, boolean down, boolean alt) {
        // (3.16) Solar Jewel Vision: the jewel's beam and Overload on R, the eye beams on N
        boolean solar = data.power() == Power.VISION && SolarJewel.solar(data);
        if (solar && ability == 1 && SolarJewel.onBeamKey(player, data, down, alt)) {
            return;
        }
        if (solar && ability == 5 && !alt) {
            SolarJewel.onEyesKey(player, data, down);
            return;
        }
        switch (ability) {
            case 1 -> {
                boolean start = down && !player.isSpectator() && !data.visionPhased();
                if (start && !data.beamActive()) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.8F);
                    // The Mind Stone in his forehead wakes with its own voice.
                    InfinityStone.MIND.use(player.level(), player.position(), InfinityStone.UNDER, 1.0F);
                }
                data.setBeamActive(start);
            }
            case 2 -> {
                if (down) {
                    PowerTicker.toggleFlight(player);
                }
            }
            case 3 -> {
                if (down) {
                    togglePhase(player, data);
                }
            }
            case 4 -> ChargedBeam.onKey(player, data, down, ChargedBeam.visionProfile(data), HeroAbility.VISION_CHARGED_BEAM);
            case 5 -> {
                if (down && alt) {
                    com.kolodkingal.enhanced.mind.MindPalace.press(player);
                } else if (down) {
                    data.setDisguise(!data.disguise());
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8F, 1.2F);
                    player.serverLevel().sendParticles(new EnergyParticleOptions(AbilityColors.color(player, HeroAbility.VISION_DISGUISE, Powers.glow(player)), 1.4F),
                            player.getX(), player.getY() + 1, player.getZ(), 30, 0.3, 0.8, 0.3, 0.02);
                    player.displayClientMessage(Component.translatable(data.disguise()
                            ? "message.enhanced.disguise.on" : "message.enhanced.disguise.off"), true);
                }
            }
            default -> {
            }
        }
    }

    /**
     * His upkeep, every tick; 3.4: also a custom hero's with any of his abilities, each part only for the ability it is
     * (the synthetic body, the phasing, the beam, the charged beam).
     */
    static void tick(ServerPlayer player, PowerData data) {
        // A synthetic body: never hungry, never out of breath (3.17: each by his body or by its own pick, the shared helper)
        if (data.has(HeroAbility.VISION_BODY) || data.has(HeroAbility.VISION_NO_HUNGER)) {
            BodyPassives.neverHungry(player);
        }
        if (data.has(HeroAbility.VISION_BODY) || data.has(HeroAbility.VISION_WATER_BREATHING)) {
            BodyPassives.neverBreathless(player);
        }

        boolean phased = data.has(HeroAbility.VISION_PHASE) && data.visionPhased();
        if (phased) {
            phaseTick(player, data);
        }
        // (3.16) the Solar Jewel: the sun, the eye beams, the Overload
        boolean solar = SolarJewel.solar(data);
        if (solar) {
            SolarJewel.tick(player, data);
        } else {
            SolarJewel.end(player, data);
        }
        // (3.34.5) a custom hero's solar beam says that it is one (the beam's flag is the Mind Stone's too)
        boolean gold = data.is(Live.SOLAR_BEAM);
        if (gold && (!data.beamActive() || !solar)) {
            data.set(Live.SOLAR_BEAM, false);
        }
        if (data.beamActive() && gold && solar) {
            if (phased) {
                data.setBeamActive(false);
            } else {
                SolarJewel.beamTick(player, data);
            }
        } else if (data.beamActive() && data.has(HeroAbility.VISION_MIND_BEAM)) {
            if (phased) {
                data.setBeamActive(false);
            } else if (solar && data.power() == Power.VISION) {
                SolarJewel.beamTick(player, data);
            } else {
                beamTick(player);
            }
        }
        if (data.has(HeroAbility.VISION_CHARGED_BEAM)) {
            ChargedBeam.tick(player, data, ChargedBeam.visionProfile(data), HeroAbility.VISION_CHARGED_BEAM);
        }
    }

    /** (3.34.5) A custom hero loses the Solar Jewel's attacks: they end. (Vision himself: Powers.setPower, as before.) */
    static void endAll(ServerPlayer player, PowerData data) {
        if (data.power() != Power.CUSTOM) {
            return;
        }
        SolarJewel.end(player, data);
        if (data.is(Live.SOLAR_BEAM)) {
            data.set(Live.SOLAR_BEAM, false);
            data.setBeamActive(false);
        }
    }

    /**
     * The synthetic body's stats, kept in sync with the player's state (3.4: a custom hero's by his body row, the body's
     * amounts by its strength).
     */
    static void applyBody(ServerPlayer player, PowerData data) {
        boolean vision = data.has(HeroAbility.VISION_BODY);
        float scale = data.bodyScale(HeroAbility.VISION_BODY);
        PowerTicker.setModifier(player, Attributes.MAX_HEALTH, BODY_HEALTH, 10.0 * scale, vision);
        PowerTicker.setModifier(player, Attributes.ARMOR, BODY_ARMOR, 8.0 * scale, vision);
        PowerTicker.setModifier(player, Attributes.ARMOR, Enhanced.id(OLD_DENSE[0][1]), 12.0, false);
        PowerTicker.setModifier(player, Attributes.KNOCKBACK_RESISTANCE, Enhanced.id(OLD_DENSE[1][1]), 1.0, false);
        PowerTicker.setModifier(player, Attributes.ATTACK_DAMAGE, Enhanced.id(OLD_DENSE[2][1]), 6.0, false);
        PowerTicker.setModifier(player, Attributes.ATTACK_KNOCKBACK, Enhanced.id(OLD_DENSE[3][1]), 1.5, false);
        PowerTicker.setModifier(player, Attributes.MOVEMENT_SPEED, Enhanced.id(OLD_DENSE[4][1]), -0.3, false, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        PowerTicker.setModifier(player, Attributes.GRAVITY, Enhanced.id(OLD_DENSE[5][1]), 0.04, false);
        // 3.12: Vision as his Source Code: stronger, harder to hurt, and fire does not touch him
        boolean source = vision && "source_code".equals(data.variant());
        PowerTicker.setModifier(player, Attributes.ATTACK_DAMAGE, SOURCE_DAMAGE, 5.0, source);
        PowerTicker.setModifier(player, Attributes.ARMOR, SOURCE_ARMOR, 6.0, source);
        PowerTicker.setModifier(player, Attributes.ARMOR_TOUGHNESS, SOURCE_TOUGHNESS, 6.0, source);
        PowerTicker.setModifier(player, Attributes.MAX_HEALTH, SOURCE_HEALTH, 10.0, source);
        PowerTicker.setModifier(player, Attributes.MOVEMENT_SPEED, SOURCE_SPEED, 0.025, source);
        if (source) {
            player.clearFire();
            if (!player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)
                    || player.getEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE).getDuration() < 40) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,
                        100, 0, true, false, true));
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static final ResourceLocation SOURCE_DAMAGE = Enhanced.id("vision_source_code_damage");
    private static final ResourceLocation SOURCE_ARMOR = Enhanced.id("vision_source_code_armor");
    private static final ResourceLocation SOURCE_TOUGHNESS = Enhanced.id("vision_source_code_toughness");
    private static final ResourceLocation SOURCE_HEALTH = Enhanced.id("vision_source_code_health");
    private static final ResourceLocation SOURCE_SPEED = Enhanced.id("vision_source_code_speed");

    /** Vision phasing, or (3.3) a custom hero whose Phasing passes through walls: the same rules for both. */
    public static boolean isPhased(Player player) {
        PowerData data = Powers.get(player);
        return data.has(HeroAbility.VISION_PHASE) && data.visionPhased() || com.kolodkingal.enhanced.custom.CustomHeroes.isPhased(player)
                // (3.6: Doctor Strange's spirit out of his body passes through walls as Vision does: lane L3.)
                || com.kolodkingal.enhanced.strange.AstralProjection.isAstral(player);
    }

    // ---- Ability 1: Mind Stone beam ----

    private static void beamTick(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        HitResult hit = Raycasts.any(player, EnhancedConfig.CHAOS_BEAM_RANGE.get(), WandaAbilities.BEAM_TARGET, 1.0F);
        // 3.3: a wall in the way (a Chaos Shield, Billy's barrier from the front, a Hex that keeps him out) ends the beam there.
        WandaAbilities.ShieldStop shield = WandaAbilities.shieldAcross(level, player, player.getEyePosition(), hit.getLocation(), 1.0F);
        if (shield != null) {
            if (player.tickCount % 10 == 0) {
                WandaAbilities.pay(shield, player, EnhancedConfig.MIND_STONE_BEAM_DAMAGE.get().floatValue());
            }
            Vec3 at = shield.point();
            if (player.tickCount % 2 == 0) {
                level.sendParticles(new EnergyParticleOptions(shield.color(), 1.4F), at.x, at.y, at.z, 4, 0.12, 0.12, 0.12, 0.12);
            }
            return;
        }
        if (hit instanceof EntityHitResult entityHit) {
            // (3.16) Source Code Vision's beam is stronger
            boolean source = burning(Powers.get(player));
            float factor = source
                    ? com.kolodkingal.enhanced.config.SolarJewelConfig.SOURCE_CODE_BEAM_FACTOR.get().floatValue() : 1.0F;
            entityHit.getEntity().hurt(ModDamageTypes.source(level, ModDamageTypes.MIND_STONE_BEAM, player, player),
                    EnhancedConfig.MIND_STONE_BEAM_DAMAGE.get().floatValue() * factor);
            if (source) {
                // (3.17) Source Code Vision's beam is fire: what it strikes burns
                BeamFire.ignite(entityHit.getEntity(), com.kolodkingal.enhanced.config.SolarJewelConfig.SOURCE_CODE_BURN_SECONDS.get());
            }
        }
        Vec3 end = hit.getLocation();
        if (burning(Powers.get(player))
                && com.kolodkingal.enhanced.config.SolarJewelConfig.BEAM_FIRE.get() && player.tickCount % BeamFire.GROUND_INTERVAL == 0) {
            BeamFire.strike(player, level, hit, 0, 2);
        }
        if (player.tickCount % 2 == 0) {
            level.sendParticles(new EnergyParticleOptions(AbilityColors.color(player, HeroAbility.VISION_MIND_BEAM, Powers.glow(player)), 1.4F), end.x, end.y, end.z,
                    4, 0.12, 0.12, 0.12, 0.12);
            // (3.16) Source Code Vision's beam is fire: flames where it strikes
            if (burning(Powers.get(player))) {
                Embers.burst(level, end.x, end.y, end.z, 3, 0.12, 0.12, 0.12, 0.03);
            }
        }
    }

    /**
     * (3.17) Whether his beams burn: Source Code Vision's (his look), or a custom hero's with {@link HeroAbility#VISION_BURNING_BEAMS}.
     * The Mind Stone beam and the Charged Beam ask it; both sides.
     */
    public static boolean burning(PowerData data) {
        // (The hero has every row of his, so the row alone says nothing for him: his look does. A custom hero has it by the pick.)
        return data.power() == Power.VISION ? "source_code".equals(data.variant())
                : data.power() == Power.CUSTOM && data.has(HeroAbility.VISION_BURNING_BEAMS);
    }

    // ---- Ability 3: Phase (intangibility) ----

    private static void togglePhase(ServerPlayer player, PowerData data) {
        if (data.visionPhased()) {
            // Can't become solid inside a wall; slightly sunk into the floor is fine, he rises out of it.
            Double lift = freeSpaceAbove(player);
            if (lift == null) {
                player.displayClientMessage(Component.translatable("message.enhanced.phase.inside_wall"), true);
                return;
            }
            if (lift > 0) {
                player.teleportTo(player.getX(), player.getY() + lift, player.getZ());
            }
            data.setVisionPhased(false);
            player.displayClientMessage(Component.translatable("message.enhanced.phase.off"), true);
        } else {
            data.setBeamActive(false);
            data.setVisionPhased(true);
            // Start floating right away, so he doesn't sink into the floor before the next tick.
            if (player.mayFly() && !player.getAbilities().flying) {
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            }
            player.displayClientMessage(Component.translatable("message.enhanced.phase.on"), true);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VISION_PHASE.get(), SoundSource.PLAYERS, 1.0F,
                data.visionPhased() ? 1.15F : 0.85F);
    }

    /** How far up (0 to 1 block) Vision must rise to stand free of blocks, or null if he is stuck deeper in a wall. */
    private static Double freeSpaceAbove(ServerPlayer player) {
        for (int step = 0; step <= 10; step++) {
            double dy = step * 0.1;
            if (player.level().noCollision(player, player.getBoundingBox().move(0, dy, 0))) {
                return dy;
            }
        }
        return null;
    }

    private static void phaseTick(ServerPlayer player, PowerData data) {
        // Intangible: he floats instead of sinking through the floor.
        Abilities abilities = player.getAbilities();
        if (player.mayFly() && !abilities.flying) {
            abilities.flying = true;
            player.onUpdateAbilities();
        }
        player.resetFallDistance();
        // Lava and fire pass through him like everything else.
        player.clearFire();
        // Walls can't hold him, but the world border does.
        WorldBorder border = player.level().getWorldBorder();
        if (!border.isWithinBounds(player.getBoundingBox())) {
            double half = player.getBbWidth() / 2 + 1.0E-3;
            player.teleportTo(Mth.clamp(player.getX(), border.getMinX() + half, border.getMaxX() - half), player.getY(),
                    Mth.clamp(player.getZ(), border.getMinZ() + half, border.getMaxZ() - half));
        }
        if (!player.isSpectator() && player.tickCount % 4 == 0) {
            player.serverLevel().sendParticles(new EnergyParticleOptions(AbilityColors.color(player, HeroAbility.VISION_PHASE, Powers.glow(player)), 0.9F),
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    1, 0.3, 0.7, 0.3, 0.0);
            // (3.16) Source Code Vision phases in a shimmer of embers
            if ("source_code".equals(data.variant())) {
                player.serverLevel().sendParticles(ParticleTypes.SMALL_FLAME, player.getX(), player.getY() + 1.0, player.getZ(),
                        1, 0.3, 0.7, 0.3, 0.0);
            }
        }
    }

    private VisionAbilities() {
    }
}
