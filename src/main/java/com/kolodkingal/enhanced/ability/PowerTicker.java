package com.kolodkingal.enhanced.ability;

import com.kolodkingal.enhanced.Enhanced;
import com.kolodkingal.enhanced.custom.CustomHeroes;
import com.kolodkingal.enhanced.custom.HeroAbility;
import com.kolodkingal.enhanced.platform.Platform;
import com.kolodkingal.enhanced.power.Live;
import com.kolodkingal.enhanced.power.Power;
import com.kolodkingal.enhanced.power.PowerData;
import com.kolodkingal.enhanced.power.Powers;
import com.kolodkingal.enhanced.registry.ModEffects;
import com.kolodkingal.enhanced.darkhold.DarkholdBook;
import com.kolodkingal.enhanced.protect.HexRunes;
import com.kolodkingal.enhanced.vishanti.VishantiBook;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.phys.Vec3;

/** Runs every hero's per-tick logic and keeps passive bonuses (flight, crown stats) in sync with the player's state. */
public final class PowerTicker {
    private static final ResourceLocation FLIGHT_ID = Enhanced.id("power_flight");

    /** Called at the end of every server player tick. */
    public static void tick(ServerPlayer player) {
        PowerData data = Powers.get(player);
        if (!player.isAlive()) {
            // A dead body must not keep beaming or firing while its player sits on the death screen.
            stopHoldAbilities(data);
            Powers.syncIfDirty(player);
            return;
        }
        MagnetoAbilities.helmetTick(player, data);
        QuicksilverAbilities.gogglesTick(player, data);
        ThorAbilities.everyPlayerTick(player, data);
        VishantiBook.everyPlayerTick(player);
        DarkholdBook.everyPlayerTick(player);
        HeroServers.everyPlayerTick(player, data);
        UltimateWanda.everyPlayerTick(player); // (3.19: the client told when its universe's sky turns red)
        applyPassives(player, data);
        heroTick(data.power(), player, data);
        Telekinesis.tickHolder(player, data);
        data.setFlying(player.getAbilities().flying);
        Powers.syncIfDirty(player);
    }

    /** Flight permission and speed, plus the Scarlet Witch's crown bonuses. */
    public static void applyPassives(ServerPlayer player, PowerData data) {
        Power power = data.power();
        // Thor needs his weapon to fly.
        // (3.3: a power Agatha has drained does not fly either.)
        // (3.18: Cosmic Spider-Man flies, and a custom hero with the cosmic row while he is cosmic.)
        boolean cosmic = CosmicSpider.canFly(player);
        // (3.33: Mystique's wings, or the wings of the animal she is; a custom hero with her rows and Rogue with her power too)
        boolean raven = com.kolodkingal.enhanced.mystique.MystiqueAbilities.flies(data);
        boolean canFly = (power.canFly() || cosmic || raven) && !(power == Power.THOR && !ThorAbilities.canFly(player, data))
                && !(power == Power.CUSTOM && !cosmic && !raven && !CustomHeroes.canFly(player))
                // (3.8: Iron Man flies in a powered suit that flies, Falcon with his Exo-Wings on, Love with her axe.)
                && !(power == Power.IRON_MAN && !com.kolodkingal.enhanced.ironman.IronSuits.canFly(player))
                && !(power == Power.FALCON && !com.kolodkingal.enhanced.falcon.FalconWings.canFly(player))
                && !(power == Power.LOVE && !com.kolodkingal.enhanced.love.LoveAbilities.canFly(player))
                // (3.23.1: Rogue flies only with a flier's power on her keys)
                && !(power == Power.ROGUE && !raven && !com.kolodkingal.enhanced.rogue.RogueAbilities.flies(player, data))
                // (3.39: one who has still to buy his flight in the upgrade menu stays on the ground)
                && (cosmic || raven || com.kolodkingal.enhanced.upgrade.Upgrades.flies(player))
                && !HexRunes.silences(player) && !player.hasEffect(ModEffects.DRAINED); // 3.3: the Hex Runes hold a sorcerer's powers, flight too
        setModifier(player, Platform.get().attributes().creativeFlight(), FLIGHT_ID, 1.0, canFly);

        Abilities abilities = player.getAbilities();
        boolean survivalLike = !player.isCreative() && !player.isSpectator();
        // (3.8: Iron Man's speed is his suit's; Falcon's is 0 behind his Wing Shield: he hovers still.)
        float speed = !survivalLike || !canFly ? 0.05F : cosmic ? Math.max(CosmicSpider.flightSpeed(),
                power == Power.CUSTOM && CustomHeroes.canFly(player) ? CustomHeroes.flightSpeed(player) : 0.0F)
                : raven ? com.kolodkingal.enhanced.mystique.MystiqueAbilities.flightSpeed(data)
                : power == Power.CUSTOM ? CustomHeroes.flightSpeed(player)
                : power == Power.IRON_MAN ? com.kolodkingal.enhanced.ironman.IronSuits.flightSpeed(player)
                : power == Power.FALCON ? com.kolodkingal.enhanced.falcon.FalconWings.flightSpeed(player)
                : power == Power.ROGUE ? com.kolodkingal.enhanced.rogue.RogueAbilities.flightSpeed(data)
                : Demiurge.is(data) ? Math.max(Demiurge.flightSpeed(), power.flightSpeed()) // (3.18.1)
                : UltimateWanda.is(data) ? UltimateWanda.flightSpeed(power) // (3.19)
                : power == Power.THOR && ThorAllFather.is(data) ? ThorAllFather.flightSpeed(power.flightSpeed() * lookFlight(data)) // (3.27)
                : power.flightSpeed() * lookFlight(data);
        if (survivalLike && canFly) {
            // (3.18.1) in another's slowed time a hero flies as slowly as everything round him (Slowness never slows flight)
            speed /= SlowMotion.playerFactor(player);
        }
        if (survivalLike && canFly && data.fullPotential()) {
            speed *= com.kolodkingal.enhanced.sentry.SentryPotential.FLIGHT; // (3.44)
        }
        boolean changed = false;
        if (Math.abs(abilities.getFlyingSpeed() - speed) > 1.0E-4F) {
            abilities.setFlyingSpeed(speed);
            changed = true;
        }
        if (abilities.flying && !player.mayFly()) {
            abilities.flying = false;
            changed = true;
        }
        if (changed) {
            player.onUpdateAbilities();
        }
        WandaAbilities.applyCrown(player, data);
        VisionAbilities.applyBody(player, data);
        if (SlowMotion.slowTimeOf(data) == Power.NONE) {
            // (Tommy's slow time, 3.3, is set by his own tick, like Quicksilver Time; 3.4: so is a custom hero's with one.)
            data.setSlowMo(false);
        }
        if (!data.acts(Power.QUICKSILVER)) {
            QuicksilverAbilities.applySpeed(player, data);
        }
        TommyAbilities.applySpeed(player, data);
        LokiAbilities.applyForm(player, data);
        ThorAbilities.applyBody(player, data);
        ThorAllFather.applyBody(player, data); // (3.27)
        HeroServers.applyBody(player, data);
        Demiurge.applyBody(player, data); // (3.18.1: Billy the Demiurge's body, and gone from whoever is not)
        UltimateWanda.applyBody(player, data); // (3.19: Ultimate Wanda's)
    }

    /**
     * The tick of hero {@code hero}'s code for this player: his own power's, or (3.4) one of a custom hero's sources
     * (each hero's tick runs only the parts of the abilities the player has).
     */
    public static void heroTick(Power hero, ServerPlayer player, PowerData data) {
        switch (hero) {
            case MAGNETO -> MagnetoAbilities.tick(player, data);
            case SCARLET_WITCH -> {
                WandaAbilities.tick(player, data);
                if (data.power() == Power.SCARLET_WITCH) {
                    UltimateWanda.tick(player, data); // (3.19: Ultimate checked, her upkeep)
                } else if (data.power() == Power.CUSTOM) {
                    UltimateWanda.customTick(player, data); // (3.34.5)
                }
            }
            case QUICKSILVER -> QuicksilverAbilities.tick(player, data);
            case VISION -> VisionAbilities.tick(player, data);
            case BILLY -> {
                BillyAbilities.tick(player, data);
                if (data.power() == Power.BILLY || data.power() == Power.CUSTOM) {
                    Demiurge.tick(player, data); // (3.18.1: Ultimate checked, the borrowed magic's upkeep)
                }
            }
            case TOMMY -> TommyAbilities.tick(player, data);
            case LOKI -> LokiAbilities.tick(player, data);
            case THOR -> ThorAbilities.tick(player, data);
            case PHOENIX, SPIDER_MAN, THANOS, ULTRON, APOCALYPSE, AGATHA, CYCLOPS, PROFESSOR_X, CUSTOM, HEIMDALL, ODIN,
                    HELA, DOCTOR_STRANGE, HULK, WOLVERINE, DEADPOOL, CAPTAIN_AMERICA, RED_HULK, IRON_MAN, FALCON,
                    LOVE, JIM_HAMMOND, STORM, ICEMAN, BEAST, ROGUE, NIGHTCRAWLER, MISTER_FANTASTIC, INVISIBLE_WOMAN, HUMAN_TORCH, THING, DOCTOR_DOOM, DOOM_WITCH, GAMBIT, MYSTIQUE, SHANG_CHI, SENTRY -> HeroServers.tick(hero, player, data);
            case NONE -> {
            }
        }
    }

    /** The player is about to lose this power: everything it left in the world ends. */
    public static void endPower(ServerPlayer player, PowerData data) {
        heroEnd(data.power(), player, data);
    }

    /** Everything hero {@code hero}'s code left in the world for this player ends (his power, or 3.4 a custom hero's source). */
    public static void heroEnd(Power hero, ServerPlayer player, PowerData data) {
        switch (hero) {
            case MAGNETO -> MagnetoAbilities.endAll(player, data);
            case SCARLET_WITCH -> WandaAbilities.endAll(player, data);
            case LOKI -> LokiAbilities.endAll(player, data);
            case THOR -> ThorAbilities.endAll(player, data);
            case BILLY -> {
                Power borrowed = data.power() == Power.BILLY ? data.borrowed() : Power.NONE;
                if (borrowed != Power.NONE) {
                    heroEnd(borrowed, player, data); // (3.18.1: and the magic the Demiurge took on)
                }
                BillyAbilities.endAll(player, data);
            }
            case TOMMY -> TommyAbilities.endAll(player, data);
            case VISION -> VisionAbilities.endAll(player, data);
            case QUICKSILVER -> QuicksilverAbilities.endAll(player, data);
            case PHOENIX, SPIDER_MAN, THANOS, ULTRON, APOCALYPSE, AGATHA, CYCLOPS, PROFESSOR_X, CUSTOM, HEIMDALL, ODIN,
                    HELA, DOCTOR_STRANGE, HULK, WOLVERINE, DEADPOOL, CAPTAIN_AMERICA, RED_HULK, IRON_MAN, FALCON,
                    LOVE, JIM_HAMMOND, STORM, ICEMAN, BEAST, ROGUE, NIGHTCRAWLER, MISTER_FANTASTIC, INVISIBLE_WOMAN, HUMAN_TORCH, THING, DOCTOR_DOOM, DOOM_WITCH, GAMBIT, MYSTIQUE, SHANG_CHI, SENTRY -> HeroServers.endAll(hero, player, data);
            default -> {
            }
        }
    }

    /**
     * Releases every hold-to-use ability (beam, shrapnel, shield) and stops Quicksilver Time slowing the world and
     * any run at super speed. (Which mode is chosen is kept: it comes back with the player.)
     */
    public static void stopHoldAbilities(PowerData data) {
        data.setBeamActive(false);
        data.setChaosShieldActive(false);
        data.setShrapnelActive(false);
        data.setSlowMo(false);
        data.set(Live.SPEEDING, false);
        data.set(Live.CALLING_LIGHTNING, false);
        data.set(Live.BEAMING, false);
        HeroServers.stopHold(data);
    }

    /** The hero's flight key: take off or land, the same as double-tapping Space. */
    public static void toggleFlight(ServerPlayer player) {
        if (!player.mayFly() || MjolnirPin.isPinned(player)) {
            return;
        }
        Abilities abilities = player.getAbilities();
        abilities.flying = !abilities.flying;
        if (abilities.flying && player.onGround()) {
            player.setDeltaMovement(new Vec3(0, 0.45, 0));
            player.hurtMarked = true;
        }
        player.onUpdateAbilities();
        player.displayClientMessage(Component.translatable(abilities.flying
                ? "message.enhanced.flight.on" : "message.enhanced.flight.off"), true);
    }

    /**
     * Adds or removes a permanent attribute modifier. Permanent (saved) modifiers are used so that max health and
     * flight are already correct when the player's health and abilities are loaded on login.
     */
    /** 3.12: the earned looks fly faster: Vision's Source Code by half again, the nanotech Ultron by two fifths. */
    static float lookFlight(PowerData data) {
        String look = data.variant();
        return data.power() == Power.VISION && "source_code".equals(look) ? 1.5F
                : com.kolodkingal.enhanced.power.Characters.is(data, com.kolodkingal.enhanced.power.Characters.NANO_ULTRON) ? 1.4F : 1.0F;
    }

    static void setModifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present) {
        setModifier(player, attribute, id, amount, present, AttributeModifier.Operation.ADD_VALUE);
    }

    static void setModifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, boolean present,
                            AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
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

    private PowerTicker() {
    }
}
