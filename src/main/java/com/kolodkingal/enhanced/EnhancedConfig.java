package com.kolodkingal.enhanced;

import com.kolodkingal.enhanced.config.AgathaConfig;
import com.kolodkingal.enhanced.config.ApocalypseBossConfig;
import com.kolodkingal.enhanced.config.ApocalypseConfig;
import com.kolodkingal.enhanced.config.ApocalypseShieldConfig;
import com.kolodkingal.enhanced.config.BossConfig;
import com.kolodkingal.enhanced.config.BuildConfig;
import com.kolodkingal.enhanced.config.CyclopsConfig;
import com.kolodkingal.enhanced.config.CustomHeroConfig;
import com.kolodkingal.enhanced.config.DarkholdConfig;
import com.kolodkingal.enhanced.config.HexRunesConfig;
import com.kolodkingal.enhanced.config.PhoenixConfig;
import com.kolodkingal.enhanced.config.SpiderConfig;
import com.kolodkingal.enhanced.config.ThanosBossConfig;
import com.kolodkingal.enhanced.config.ThanosConfig;
import com.kolodkingal.enhanced.config.UltronBossConfig;
import com.kolodkingal.enhanced.config.UltronConfig;
import com.kolodkingal.enhanced.config.VishantiConfig;
import com.kolodkingal.enhanced.config.WitchesRoadConfig;
import com.kolodkingal.enhanced.config.XavierConfig;

import com.kolodkingal.enhanced.config.core.ConfigSpec;
/**
 * Server-side balance numbers. Lives in world/serverconfig/enhanced-server.toml and is synced to clients.
 */
public final class EnhancedConfig {
    private static final ConfigSpec.Builder BUILDER = new ConfigSpec.Builder();

    // ---- Magneto ----
    public static final ConfigSpec.DoubleValue MAGNETO_FLIGHT_SPEED;
    public static final ConfigSpec.IntValue TELEKINESIS_RANGE;
    public static final ConfigSpec.DoubleValue THROW_SPEED;
    public static final ConfigSpec.DoubleValue SHRAPNEL_DAMAGE;
    public static final ConfigSpec.IntValue SHRAPNEL_PIERCE;
    public static final ConfigSpec.IntValue SHRAPNEL_FIRE_INTERVAL;
    public static final ConfigSpec.IntValue DISARM_RANGE;
    public static final ConfigSpec.IntValue DISARM_COOLDOWN;
    public static final ConfigSpec.DoubleValue SHIELD_REFLECT_CHANCE;
    // 3.1: metal blocks with R, the Magnetic Pull (Sneak + R holding nothing), and what every telekinesis shares
    public static final ConfigSpec.IntValue MAGNETO_BLOCK_LIFT_RANGE;
    public static final ConfigSpec.DoubleValue MAGNETO_BLOCK_LIFT_MAX_HARDNESS;
    public static final ConfigSpec.IntValue PULL_RADIUS;
    public static final ConfigSpec.IntValue PULL_MAX_TARGETS;
    public static final ConfigSpec.IntValue PULL_PER_TICK;
    public static final ConfigSpec.IntValue PULL_SCAN_PER_TICK;
    public static final ConfigSpec.IntValue PULL_COOLDOWN;
    public static final ConfigSpec.DoubleValue PULL_EXHAUSTION;
    public static final ConfigSpec.BooleanValue PULL_TAKES_BUILT_METAL;
    public static final ConfigSpec.BooleanValue PULL_BUILT_NEEDS_SIGHT;
    public static final ConfigSpec.IntValue PULL_BUILT_CONE;
    public static final ConfigSpec.BooleanValue PULL_FROM_STORAGE;
    public static final ConfigSpec.BooleanValue PULL_TAKES_GEAR;
    public static final ConfigSpec.BooleanValue PULL_TAKES_PLAYER_GEAR;
    public static final ConfigSpec.BooleanValue PULL_PLAYER_GEAR_TO_FEET;
    public static final ConfigSpec.IntValue PULL_PLAYER_GRACE_TICKS;
    public static final ConfigSpec.IntValue TELEKINESIS_SNEAK_GRACE_TICKS;
    public static final ConfigSpec.IntValue PULL_RETRY_TICKS;
    public static final ConfigSpec.BooleanValue PULL_ANCIENT_DEBRIS;
    public static final ConfigSpec.DoubleValue PULL_TUG;
    public static final ConfigSpec.BooleanValue TELEKINESIS_SPARES_FRIENDS;
    public static final ConfigSpec.IntValue TELEKINESIS_PLAYER_REGRIP_TICKS;

    // ---- Scarlet Witch ----
    public static final ConfigSpec.DoubleValue WANDA_FLIGHT_SPEED;
    public static final ConfigSpec.DoubleValue CHAOS_BEAM_DAMAGE;
    public static final ConfigSpec.IntValue CHAOS_BEAM_RANGE;
    public static final ConfigSpec.IntValue CHAOS_BEAM_NAUSEA_TICKS;
    public static final ConfigSpec.DoubleValue CHAOS_SHIELD_EXHAUSTION;
    public static final ConfigSpec.DoubleValue CHAOS_SHIELD_EXPLOSION_FACTOR;
    public static final ConfigSpec.IntValue CHAOS_SHIELD_WIND_UP_TICKS;
    public static final ConfigSpec.IntValue CHAOS_SHIELD_MAX_TICKS;
    public static final ConfigSpec.DoubleValue CHAOS_SHIELD_STRENGTH;
    public static final ConfigSpec.IntValue CHAOS_SHIELD_COOLDOWN;
    public static final ConfigSpec.IntValue CHAOS_SHIELD_BROKEN_COOLDOWN;
    public static final ConfigSpec.BooleanValue WANDA_SHIELD_UNLIMITED;
    public static final ConfigSpec.BooleanValue WANDA_SHIELD_UNLIMITED_VS_BOSSES;
    public static final ConfigSpec.IntValue BLOCK_LIFT_RANGE;
    public static final ConfigSpec.DoubleValue BLOCK_LIFT_MAX_HARDNESS;
    public static final ConfigSpec.IntValue HEX_DEFAULT_RADIUS;
    public static final ConfigSpec.IntValue HEX_MIN_RADIUS;
    public static final ConfigSpec.IntValue HEX_MAX_RADIUS;
    public static final ConfigSpec.IntValue ULTIMATE_HEX_MAX_RADIUS;
    public static final ConfigSpec.DoubleValue HEX_DEATH_CHANCE;
    public static final ConfigSpec.DoubleValue HEX_HOLD_DAMAGE;
    public static final ConfigSpec.DoubleValue HEX_HOLD_DAMAGE_MAX;
    public static final ConfigSpec.DoubleValue HEX_HOLD_RELEASE_HEALTH;

    // ---- The Vision of the Hex ----
    public static final ConfigSpec.BooleanValue HEX_VISION_ENABLED;
    public static final ConfigSpec.DoubleValue HEX_VISION_HEALTH;
    public static final ConfigSpec.DoubleValue HEX_VISION_PUNCH_DAMAGE;
    public static final ConfigSpec.DoubleValue HEX_VISION_BEAM_DAMAGE;
    public static final ConfigSpec.IntValue HEX_VISION_BEAM_RANGE;
    public static final ConfigSpec.IntValue HEX_VISION_REBUILD_TICKS;

    // ---- Vision ----
    public static final ConfigSpec.DoubleValue VISION_FLIGHT_SPEED;
    public static final ConfigSpec.DoubleValue MIND_STONE_BEAM_DAMAGE;
    public static final ConfigSpec.BooleanValue SOURCE_CODE_FLIGHT_FIRE;

    // ---- Quicksilver ----
    public static final ConfigSpec.IntValue SLOW_MOTION_FACTOR;
    public static final ConfigSpec.IntValue SLOW_MOTION_RADIUS;
    public static final ConfigSpec.DoubleValue QUICKSILVER_SPEED_BONUS;
    public static final ConfigSpec.DoubleValue QUICKSILVER_EXHAUSTION;
    public static final ConfigSpec.DoubleValue QUICKSILVER_ACTION_SPEED;

    // ---- Billy (Wiccan) ----
    public static final ConfigSpec.DoubleValue BILLY_FLIGHT_SPEED;
    public static final ConfigSpec.DoubleValue HEX_BOLT_DAMAGE;
    public static final ConfigSpec.IntValue FREEZE_DURATION;
    public static final ConfigSpec.IntValue NOISE_RANGE;
    // 3.1: his telekinesis tears blocks out of the ground
    public static final ConfigSpec.BooleanValue BILLY_BLOCK_LIFTING;
    public static final ConfigSpec.IntValue BILLY_BLOCK_LIFT_RANGE;
    public static final ConfigSpec.DoubleValue BILLY_BLOCK_LIFT_MAX_HARDNESS;
    public static final ConfigSpec.IntValue BILLY_BLOCK_LIFT_COOLDOWN;
    // 3.2: Billy's continuous Hex Beam
    public static final ConfigSpec.BooleanValue BILLY_BEAM;
    public static final ConfigSpec.DoubleValue BILLY_BEAM_DAMAGE_PER_SECOND;
    public static final ConfigSpec.IntValue BILLY_BEAM_RANGE;
    public static final ConfigSpec.IntValue BILLY_BEAM_INTERVAL;
    public static final ConfigSpec.DoubleValue BILLY_BEAM_EXHAUSTION_PER_SECOND;
    public static final ConfigSpec.DoubleValue BILLY_BEAM_RANK_DAMAGE_BONUS;
    public static final ConfigSpec.DoubleValue BILLY_BEAM_RANK_RANGE_BONUS;
    // 3.2: Billy's Hex Barrier (Sneak + B held)
    public static final ConfigSpec.BooleanValue BILLY_BARRIER;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_HEALTH;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_RANK_STRENGTH_BONUS;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_REGEN;
    public static final ConfigSpec.IntValue BILLY_BARRIER_WIND_UP;
    public static final ConfigSpec.IntValue BILLY_BARRIER_COOLDOWN;
    public static final ConfigSpec.IntValue BILLY_BARRIER_SHATTER_COOLDOWN;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_ARC;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_WIDTH;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_HEIGHT;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_DISTANCE;
    public static final ConfigSpec.DoubleValue BILLY_BARRIER_SPEED_FACTOR;

    // ---- Tommy (Speed) ----
    public static final ConfigSpec.DoubleValue TOMMY_SPEED_BONUS;
    public static final ConfigSpec.DoubleValue TOMMY_EXHAUSTION;

    // ---- Loki ----
    public static final ConfigSpec.DoubleValue LOKI_DAGGER_DAMAGE;
    public static final ConfigSpec.DoubleValue LOKI_BODY_HEALTH;
    public static final ConfigSpec.DoubleValue LOKI_BODY_ARMOR;
    public static final ConfigSpec.DoubleValue LOKI_BODY_TOUGHNESS;
    public static final ConfigSpec.IntValue SCEPTER_CONFUSION_TICKS;
    public static final ConfigSpec.IntValue SCEPTER_NAUSEA_TICKS;
    public static final ConfigSpec.IntValue SCEPTER_SLOWNESS_TICKS;

    // ---- Thor ----
    public static final ConfigSpec.DoubleValue THOR_FLIGHT_SPEED;
    public static final ConfigSpec.BooleanValue MJOLNIR_ANYONE_WORTHY;
    public static final ConfigSpec.BooleanValue MJOLNIR_OWNER_ONLY;
    public static final ConfigSpec.DoubleValue MJOLNIR_THROW_DAMAGE;
    public static final ConfigSpec.DoubleValue STORMBREAKER_THROW_DAMAGE;
    public static final ConfigSpec.IntValue MJOLNIR_THROW_RANGE;
    public static final ConfigSpec.IntValue MJOLNIR_RECALL_RANGE;
    public static final ConfigSpec.DoubleValue THOR_BEAM_DAMAGE;
    public static final ConfigSpec.IntValue THOR_BEAM_INTERVAL;
    public static final ConfigSpec.IntValue THOR_BEAM_RANGE;
    public static final ConfigSpec.IntValue MJOLNIR_BEAM_RANGE;
    public static final ConfigSpec.IntValue STORMBREAKER_BEAM_RANGE;
    public static final ConfigSpec.DoubleValue MJOLNIR_BEAM_MULTIPLIER;
    public static final ConfigSpec.DoubleValue STORMBREAKER_BEAM_MULTIPLIER;
    public static final ConfigSpec.DoubleValue THOR_BEAM_THUNDER_MULTIPLIER;
    public static final ConfigSpec.DoubleValue THOR_BEAM_EXHAUSTION;
    public static final ConfigSpec.DoubleValue GOD_OF_THUNDER_EXHAUSTION;
    public static final ConfigSpec.IntValue BIFROST_COOLDOWN;
    public static final ConfigSpec.IntValue MJOLNIR_SHATTER_COOLDOWN;
    public static final ConfigSpec.DoubleValue MJOLNIR_SHATTER_DAMAGE;
    public static final ConfigSpec.IntValue MJOLNIR_PIN_DURATION;

    static {
        BUILDER.push("magneto");
        MAGNETO_FLIGHT_SPEED = BUILDER.comment("Magneto's flying speed (Creative flight is 0.05).")
                .defineInRange("flightSpeed", 0.075, 0.01, 0.5);
        TELEKINESIS_RANGE = BUILDER.comment("How far away (blocks) every telekinesis (Magneto, Wanda, Billy, the Phoenix) can grab a target.")
                .defineInRange("telekinesisRange", 32, 4, 128);
        THROW_SPEED = BUILDER.comment("Launch speed (blocks per tick) of a telekinetic throw.")
                .defineInRange("throwSpeed", 2.6, 0.5, 6.0);
        SHRAPNEL_DAMAGE = BUILDER.comment("Damage of one iron shrapnel shard.")
                .defineInRange("shrapnelDamage", 4.0, 0.0, 100.0);
        SHRAPNEL_PIERCE = BUILDER.comment("How many creatures a single shard can pierce through.")
                .defineInRange("shrapnelPierce", 3, 1, 16);
        SHRAPNEL_FIRE_INTERVAL = BUILDER.comment("Ticks between shards while the Shrapnel Storm is held (2 = 10 shards/second).")
                .defineInRange("shrapnelFireInterval", 2, 1, 20);
        DISARM_RANGE = BUILDER.comment("Range of Armor & Weapon Strip.")
                .defineInRange("disarmRange", 32, 4, 128);
        DISARM_COOLDOWN = BUILDER.comment("Cooldown of Armor & Weapon Strip, in ticks.")
                .defineInRange("disarmCooldown", 60, 0, 6000);
        SHIELD_REFLECT_CHANCE = BUILDER.comment("Chance that a metal projectile caught by the Magnetic Shield flies back at the shooter (otherwise it drops).")
                .defineInRange("shieldReflectChance", 0.5, 0.0, 1.0);
        MAGNETO_BLOCK_LIFT_RANGE = BUILDER.comment("How far away (blocks) Magneto can tear a metal block out of the ground with R.")
                .defineInRange("blockLiftRange", 24, 2, 128);
        MAGNETO_BLOCK_LIFT_MAX_HARDNESS = BUILDER.comment("Hardest metal block Magneto can lift with R (iron block = 5, ancient debris = 30, block of netherite = 50).")
                .defineInRange("blockLiftMaxHardness", 50.0, 0.0, 100.0);
        PULL_RADIUS = BUILDER.comment("Radius (blocks) of the Magnetic Pull (Sneak + R holding nothing): a sphere round where he pressed; ores come",
                        "through rock.")
                .defineInRange("pullRadius", 8, 2, 32);
        PULL_MAX_TARGETS = BUILDER.comment("The most things (blocks, items, creatures) one pull takes; the nearest first.")
                .defineInRange("pullMaxTargets", 64, 1, 512);
        PULL_PER_TICK = BUILDER.comment("Things the pull takes each tick (2 = 40 a second).")
                .defineInRange("pullPerTick", 2, 1, 64);
        PULL_SCAN_PER_TICK = BUILDER.comment("Blocks the pull looks at in one tick while it searches (a big radius searches over a few ticks).")
                .defineInRange("pullScanPerTick", 8192, 512, 131072);
        PULL_COOLDOWN = BUILDER.comment("Ticks before Magneto can pull again (100 = 5 seconds). Starts only if the pull affected something (took,",
                        "tugged, dissolved, crumbled, scattered).")
                .defineInRange("pullCooldown", 100, 0, 6000);
        PULL_EXHAUSTION = BUILDER.comment("Hunger one pull costs (4 = one hunger point). Nothing if the pull affected nothing.")
                .defineInRange("pullExhaustion", 4.0, 0.0, 40.0);
        PULL_TAKES_BUILT_METAL = BUILDER.comment("The pull also takes metal blocks and fixtures people build with (rails, doors, lanterns, anvils, hoppers,",
                        "pistons...), whole: never one that holds items, never an extended or powered piston. Off: only ores, raw-metal",
                        "blocks, loose metal and creatures' gear.")
                .define("pullTakesBuiltMetal", true);
        PULL_BUILT_NEEDS_SIGHT = BUILDER.comment("Built metal comes only if Magneto can see it (a clear line from his eyes). Ores and raw-metal blocks",
                        "always come through rock. Off: built metal also comes through walls.")
                .define("pullBuiltNeedsSight", true);
        PULL_BUILT_CONE = BUILDER.comment("Built metal comes only from within this cone (degrees) round where he looks, so he turns round to pull the",
                        "rest; 360: all round him. Ores, raw-metal blocks, loose metal, gear and carts come from all round.")
                .defineInRange("pullBuiltCone", 120, 0, 360);
        PULL_FROM_STORAGE = BUILDER.comment("The pull also takes the metal out of chests and other containers, item frames and armour stands he can",
                        "see (claims are asked; never a villager's work block); the container, frame or stand stays. Off: what is",
                        "stored stays where it is.")
                .define("pullFromStorage", false);
        PULL_TAKES_GEAR = BUILDER.comment("The pull tears metal armour and weapons off hostile creatures in reach.")
                .define("pullTakesGear", true);
        PULL_TAKES_PLAYER_GEAR = BUILDER.comment("With PvP on, the pull also acts on players Magneto can see: one metal piece into his inventory, an Iron",
                        "Spider's nanites scattered, or a metal body tugged, once per player per pullPlayerGraceTicks. Off: the pull never",
                        "touches a player.")
                .define("pullTakesPlayerGear", true);
        PULL_PLAYER_GEAR_TO_FEET = BUILDER.comment("The player's piece drops at that player's feet instead of flying into Magneto's inventory.")
                .define("pullPlayerGearToFeet", false);
        PULL_PLAYER_GRACE_TICKS = BUILDER.comment("After the pull acted on a player, no pull acts on that player again for this many ticks (200 = 10 seconds).")
                .defineInRange("pullPlayerGraceTicks", 200, 0, 6000);
        TELEKINESIS_SNEAK_GRACE_TICKS = BUILDER.comment("Every telekinesis (Magneto, Wanda, Billy, the Phoenix): for this many ticks after one of the hero's grips",
                        "ends, Sneak + the key with nothing held does nothing (so a late \"put it down\" press is not a pull or a torn-out",
                        "block).")
                .defineInRange("telekinesisSneakGraceTicks", 20, 0, 100);
        PULL_RETRY_TICKS = BUILDER.comment("After a pull that found nothing, another press does nothing for this many ticks.")
                .defineInRange("pullRetryTicks", 10, 0, 100);
        PULL_ANCIENT_DEBRIS = BUILDER.comment("The pull takes the netherite scrap out of ancient debris (the debris becomes netherrack).")
                .define("pullAncientDebris", true);
        PULL_TUG = BUILDER.comment("How hard the pull tugs Iron Golems and other metal bodies toward him (blocks per tick at most; 0 = it leaves",
                        "them where they are).")
                .defineInRange("pullTug", 1.0, 0.0, 3.0);
        TELEKINESIS_SPARES_FRIENDS = BUILDER.comment("Every telekinesis (Magneto, Wanda, Billy, the Phoenix): a player, or a creature another player owns (a",
                        "pet, a drone, the Vision of a Hex), let go or thrown by someone who may not hurt them (PvP off, a teammate)",
                        "takes no fall, wall or slam damage until it lands.")
                .define("telekinesisSparesFriends", true);
        TELEKINESIS_PLAYER_REGRIP_TICKS = BUILDER.comment("Every telekinesis: after letting go of a player, the same hero cannot grip that player again for this",
                        "many ticks (60 = 3 seconds).")
                .defineInRange("telekinesisPlayerRegripTicks", 60, 0, 1200);
        BUILDER.pop();

        BUILDER.push("scarlet_witch");
        WANDA_FLIGHT_SPEED = BUILDER.comment("Wanda's flying speed (Creative flight is 0.05).")
                .defineInRange("flightSpeed", 0.09, 0.01, 0.5);
        CHAOS_BEAM_DAMAGE = BUILDER.comment("Damage per Chaos Beam hit (5 = 2.5 hearts). Minecraft's damage cooldown allows two hits per second.")
                .defineInRange("chaosBeamDamage", 5.0, 0.0, 100.0);
        CHAOS_BEAM_RANGE = BUILDER.comment("Range in blocks of the Chaos Beam, and also of Vision's Mind Stone beam.")
                .defineInRange("chaosBeamRange", 32, 4, 128);
        CHAOS_BEAM_NAUSEA_TICKS = BUILDER.comment("Duration of the Nausea the Chaos Beam inflicts, in ticks.")
                .defineInRange("chaosBeamNauseaTicks", 100, 0, 6000);
        CHAOS_SHIELD_EXHAUSTION = BUILDER.comment("Food exhaustion per tick while the Chaos Shield is held (4.0 exhaustion = 1 food point).")
                .defineInRange("chaosShieldExhaustion", 0.1, 0.0, 4.0);
        CHAOS_SHIELD_EXPLOSION_FACTOR = BUILDER.comment("Fraction of explosion damage that still gets through the Chaos Shield.")
                .defineInRange("chaosShieldExplosionFactor", 0.25, 0.0, 1.0);
        CHAOS_SHIELD_WIND_UP_TICKS = BUILDER.comment("How long the Chaos Shield takes to form after B is pressed, in ticks (15 = 3/4 of a second).",
                        "It blocks nothing until it is complete.")
                .defineInRange("chaosShieldWindUpTicks", 15, 0, 200);
        CHAOS_SHIELD_MAX_TICKS = BUILDER.comment("How long a complete Chaos Shield can be held before it drops, in ticks (160 = 8 seconds).")
                .defineInRange("chaosShieldMaxTicks", 160, 1, 6000);
        CHAOS_SHIELD_STRENGTH = BUILDER.comment("Points of damage the Chaos Shield can stop before it shatters. Everything it stops wears it down:",
                        "the damage of a projectile, and the explosion damage it takes away.")
                .defineInRange("chaosShieldStrength", 30.0, 1.0, 1000.0);
        CHAOS_SHIELD_COOLDOWN = BUILDER.comment("Ticks before the Chaos Shield can be raised again after it drops (120 = 6 seconds).")
                .defineInRange("chaosShieldCooldown", 120, 0, 6000);
        CHAOS_SHIELD_BROKEN_COOLDOWN = BUILDER.comment("Ticks before the Chaos Shield can be raised again after it shattered or was held to its",
                        "limit (300 = 15 seconds).")
                .defineInRange("chaosShieldBrokenCooldown", 300, 0, 6000);
        WANDA_SHIELD_UNLIMITED = BUILDER.comment("3.2: the Chaos Shield is unlimited. It costs no hunger, has no strength to wear down, never shatters,",
                        "never runs out of time and needs no recharge after it drops (it still takes chaosShieldWindUpTicks to form, and it",
                        "stops exactly what it stops today). false: the old rules, with chaosShieldExhaustion, chaosShieldStrength,",
                        "chaosShieldMaxTicks, chaosShieldCooldown and chaosShieldBrokenCooldown.")
                .define("shieldUnlimited", true);
        WANDA_SHIELD_UNLIMITED_VS_BOSSES = BUILDER.comment("Whether the unlimited Chaos Shield (shieldUnlimited) is unlimited against bosses too. true: it is (it never wears",
                        "down, whoever hits it). false: damage that comes from a boss fight (a boss, a minion of one, a projectile one of them shot) wears the",
                        "shield down by the old rules (chaosShieldStrength points, then it shatters and needs chaosShieldBrokenCooldown), while ordinary mobs and",
                        "players still cannot wear it. The time limit and the hunger stay off in both cases.")
                .define("shieldUnlimitedVsBosses", true);
        BLOCK_LIFT_RANGE = BUILDER.comment("How far away (blocks) Wanda and the Phoenix can tear a block out of the ground (Billy and Magneto have",
                        "their own).")
                .defineInRange("blockLiftRange", 24, 2, 128);
        BLOCK_LIFT_MAX_HARDNESS = BUILDER.comment("Hardest block Wanda and the Phoenix can lift (stone = 1.5, iron block = 5, obsidian = 50; Billy and",
                        "Magneto have their own).")
                .defineInRange("blockLiftMaxHardness", 5.0, 0.0, 100.0);
        HEX_DEFAULT_RADIUS = BUILDER.comment("Radius of a newly created Hex.")
                .defineInRange("hexDefaultRadius", 32, 4, 256);
        HEX_MIN_RADIUS = BUILDER.defineInRange("hexMinRadius", 8, 4, 256);
        HEX_MAX_RADIUS = BUILDER.defineInRange("hexMaxRadius", 96, 4, 256);
        ULTIMATE_HEX_MAX_RADIUS = BUILDER.comment("Largest Hex Ultimate Wanda can stretch (0 = no limit: as far as the world border).")
                .defineInRange("ultimateHexMaxRadius", 0, 0, 30000000);
        HEX_DEATH_CHANCE = BUILDER.comment("Chance that an unauthorised creature without powers dies when crossing the Hex wall.")
                .defineInRange("hexDeathChance", 0.95, 0.0, 1.0);
        HEX_HOLD_DAMAGE = BUILDER.comment("Damage Vision takes the first time he is thrown back at the wall of a Hex he is inside (2 = one heart).",
                        "He can't leave a standing Hex, and comes apart a little at its edge; it never kills him.")
                .defineInRange("hexHoldDamage", 2.0, 0.0, 20.0);
        HEX_HOLD_DAMAGE_MAX = BUILDER.comment("The most one throw back at the wall can do to Vision. Each time he pushes again within three",
                        "seconds it grows by hexHoldDamage, up to this; it never takes his last half heart.")
                .defineInRange("hexHoldDamageMax", 8.0, 0.0, 40.0);
        HEX_HOLD_RELEASE_HEALTH = BUILDER.comment("A badly hurt Wanda can no longer hold Vision in her Hex: at or below this share of her health",
                        "(0.3 = 30%) he can leave it. Her death (which dissolves the Hex) always frees him; 0 = only that does.")
                .defineInRange("hexHoldReleaseHealth", 0.3, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.push("hex_vision");
        HEX_VISION_ENABLED = BUILDER.comment("If true (the default), a Hex brings a Vision to fight at Wanda's side while it stands.")
                .define("enabled", true);
        HEX_VISION_HEALTH = BUILDER.comment("Health of the Vision of the Hex (an Iron Golem has 100; 80 = 40 hearts).")
                .defineInRange("health", 80.0, 1.0, 1000.0);
        HEX_VISION_PUNCH_DAMAGE = BUILDER.comment("Damage of one of his dense punches, about one a second (12 = 6 hearts).")
                .defineInRange("punchDamage", 12.0, 0.0, 100.0);
        HEX_VISION_BEAM_DAMAGE = BUILDER.comment("Damage per hit of his Mind Stone beam, two hits a second.")
                .defineInRange("beamDamage", 4.0, 0.0, 100.0);
        HEX_VISION_BEAM_RANGE = BUILDER.comment("How far (blocks) his Mind Stone beam reaches. Up close he punches instead.")
                .defineInRange("beamRange", 16, 2, 64);
        HEX_VISION_REBUILD_TICKS = BUILDER.comment("How long (ticks) Wanda needs to rebuild him after he falls, while the Hex stands (1200 = a minute).")
                .defineInRange("rebuildTicks", 1200, 20, 72000);
        BUILDER.pop();

        BUILDER.push("vision");
        VISION_FLIGHT_SPEED = BUILDER.defineInRange("flightSpeed", 0.08, 0.01, 0.5);
        MIND_STONE_BEAM_DAMAGE = BUILDER.comment("Damage per hit of the Mind Stone beam (two hits per second at most).")
                .defineInRange("mindStoneBeamDamage", 6.0, 0.0, 100.0);
        SOURCE_CODE_FLIGHT_FIRE = BUILDER.comment("(3.17) Source Code Vision burns while he flies (G on, in the air): his Source Code skin glows and",
                        "flames rise off his whole body and sweep back with his motion. Off: he flies as before.")
                .define("source_code_flight_fire", true);
        // (3.16) Solar Jewel Vision: [vision.solar_jewel]
        com.kolodkingal.enhanced.config.SolarJewelConfig.define(BUILDER);
        // (3.17) Vision's Charged Beam: [vision.charged_beam]
        com.kolodkingal.enhanced.config.ChargedBeamConfig.define(BUILDER);
        BUILDER.pop();

        BUILDER.push("quicksilver");
        SLOW_MOTION_FACTOR = BUILDER.comment("During Quicksilver Time the world around him runs this many times slower.")
                .defineInRange("slowMotionFactor", 10, 2, 20);
        SLOW_MOTION_RADIUS = BUILDER.comment("How far (blocks) from Quicksilver time slows down.")
                .defineInRange("slowMotionRadius", 32, 4, 128);
        QUICKSILVER_SPEED_BONUS = BUILDER.comment("Extra movement speed while he runs in Quicksilver Time or Super Speed",
                        "(3.0 = four times as fast).")
                .defineInRange("speedBonus", 3.0, 0.0, 10.0);
        QUICKSILVER_EXHAUSTION = BUILDER.comment("Food exhaustion per tick while he runs in Quicksilver Time or Super Speed",
                        "(4.0 = 1 food point). Quicksilver Time also costs half of this while he is not running.")
                .defineInRange("exhaustion", 0.03, 0.0, 4.0);
        QUICKSILVER_ACTION_SPEED = BUILDER.comment("While Quicksilver Time or Super Speed is on he mines, attacks, eats, drinks,",
                        "draws bows, loads crossbows, swims and places blocks this many times as fast (4.0 = four times as fast).")
                .defineInRange("actionSpeed", 4.0, 1.0, 10.0);
        BUILDER.pop();

        BUILDER.push("billy");
        BILLY_FLIGHT_SPEED = BUILDER.defineInRange("flightSpeed", 0.08, 0.01, 0.5);
        HEX_BOLT_DAMAGE = BUILDER.comment("Damage of a Hex Bolt to the creature it strikes; each creature it forks to takes half.")
                .defineInRange("hexBoltDamage", 6.0, 0.0, 100.0);
        FREEZE_DURATION = BUILDER.comment("How long (ticks) Billy's Freeze holds creatures spellbound.")
                .defineInRange("freezeDuration", 100, 1, 1200);
        NOISE_RANGE = BUILDER.comment("How far away (blocks) Billy hears the thoughts of creatures while The Noise is on.")
                .defineInRange("noiseRange", 32, 4, 64);
        BILLY_BLOCK_LIFTING = BUILDER.comment("Whether Billy's telekinesis can tear blocks out of the ground (and set them down). Off: he catches",
                        "creatures, items and projectiles only (as in 3.0).")
                .define("blockLifting", true);
        BILLY_BLOCK_LIFT_RANGE = BUILDER.comment("How far away (blocks) Billy can tear a block out of the ground.")
                .defineInRange("blockLiftRange", 16, 2, 128);
        BILLY_BLOCK_LIFT_MAX_HARDNESS = BUILDER.comment("Hardest block Billy can lift (stone = 1.5, ores = 3, iron block = 5).")
                .defineInRange("blockLiftMaxHardness", 3.0, 0.0, 100.0);
        BILLY_BLOCK_LIFT_COOLDOWN = BUILDER.comment("Ticks Billy waits between two blocks torn out of the ground (catching anything else never waits).")
                .defineInRange("blockLiftCooldown", 20, 0, 200);
        BILLY_BEAM = BUILDER.comment("3.2: R is a continuous Hex Beam: held down, a beam leaves his hand along his look and hurts what the crosshair",
                        "is on. false: the old single Hex Bolt (hexBoltDamage), which forks to creatures near the one it struck.")
                .define("beam", true);
        BILLY_BEAM_DAMAGE_PER_SECOND = BUILDER.comment("Damage a second of the Hex Beam does to what the crosshair is on, at his first rank (6 = three hearts).",
                        "It lands every beamInterval ticks, in equal parts. It grows with his Build Magic rank (beamRankDamageBonus).")
                .defineInRange("beamDamagePerSecond", 6.0, 0.0, 200.0);
        BILLY_BEAM_RANGE = BUILDER.comment("How far (blocks) the Hex Beam reaches at his first rank. It grows with his Build Magic rank (beamRankRangeBonus).")
                .defineInRange("beamRange", 20, 4, 128);
        BILLY_BEAM_INTERVAL = BUILDER.comment("Ticks between two hits of the Hex Beam (5 = four hits a second). The beam ignores the creature's damage",
                        "cooldown, so every hit lands.")
                .defineInRange("beamInterval", 5, 1, 40);
        BILLY_BEAM_EXHAUSTION_PER_SECOND = BUILDER.comment("Food exhaustion a second of the Hex Beam costs (4.0 = 1 food point; the old bolt cost none).",
                        "He cannot fire it on an empty stomach.")
                .defineInRange("beamExhaustionPerSecond", 0.8, 0.0, 40.0);
        BILLY_BEAM_RANK_DAMAGE_BONUS = BUILDER.comment("How much stronger the beam is at his highest rank (build_magic_billy.maxRank) than at his first, as a",
                        "fraction: 1.0 = twice the damage. In between it grows evenly with the rank (rank 1: none).")
                .defineInRange("beamRankDamageBonus", 1.0, 0.0, 10.0);
        BILLY_BEAM_RANK_RANGE_BONUS = BUILDER.comment("The same for the range: 1.0 = twice as far at his highest rank.")
                .defineInRange("beamRankRangeBonus", 1.0, 0.0, 10.0);
        BILLY_BARRIER = BUILDER.comment("3.2: Sneak + B, held, raises Billy's Hex Barrier: a plate of blue magic in front of him that stops everything",
                        "coming from the front (see barrierArc): projectiles, beams, blows, explosions and their push, lightning, grips, pulls",
                        "and the attacks of bosses. 3.3: it has no time limit and costs no hunger; it has barrierHealth. false: the key does",
                        "nothing.")
                .define("barrier", true);
        BILLY_BARRIER_HEALTH = BUILDER.comment("3.3.1: the health of the Hex Barrier. Only chaos magic (the Scarlet Witch's powers, the Chaos Beam) and dark",
                        "magic (the Darkhold's, Agatha's) wear it down, each hit by what it would have done; everything else it stops without",
                        "wearing. At 0 it shatters and cannot be raised for barrierShatterCooldown ticks. It keeps what it has left while it is",
                        "down and mends (barrierRegenPerSecond).")
                .defineInRange("barrierHealth", 60.0, 1.0, 1000.0);
        BILLY_BARRIER_RANK_STRENGTH_BONUS = BUILDER.comment("How much more health the Hex Barrier has at his highest rank (build_magic_billy.maxRank) than at his first,",
                        "as a fraction: 1.0 = twice the health. In between it grows evenly with the rank. 0 = barrierHealth at every rank.")
                .defineInRange("barrierRankHealthBonus", 0.0, 0.0, 20.0);
        BILLY_BARRIER_REGEN = BUILDER.comment("3.3: health the Hex Barrier mends a second while it is lowered (1.5: from nothing to 30 in 20 seconds). It",
                        "does not mend while it is raised.")
                .defineInRange("barrierRegenPerSecond", 1.5, 0.0, 100.0);
        BILLY_BARRIER_WIND_UP = BUILDER.comment("How long (ticks) the Hex Barrier takes to form after the key goes down. It stops nothing until it is complete.")
                .defineInRange("barrierWindUpTicks", 8, 0, 100);
        BILLY_BARRIER_COOLDOWN = BUILDER.comment("Ticks before B can be used again after the barrier was lowered (it was complete).")
                .defineInRange("barrierLowerCooldown", 10, 0, 6000); // (3.3: renamed, so a 3.2 file's 200 does not stay)
        BILLY_BARRIER_SHATTER_COOLDOWN = BUILDER.comment("3.3: ticks before the Hex Barrier (and B) can be used again after it shattered (200 = 10 seconds).")
                .defineInRange("barrierShatterCooldown", 200, 0, 6000);
        BILLY_BARRIER_ARC = BUILDER.comment("Half the angle (degrees) of the arc in front of him that the barrier covers: a blow, a projectile or an explosion",
                        "from further round than this (from the side or from behind) is not stopped at all.")
                .defineInRange("barrierArc", 60.0, 10.0, 90.0);
        BILLY_BARRIER_WIDTH = BUILDER.comment("Width (blocks) of the plate the barrier is drawn as.")
                .defineInRange("barrierWidth", 1.4, 0.5, 6.0);
        BILLY_BARRIER_HEIGHT = BUILDER.comment("Height (blocks) of the plate.")
                .defineInRange("barrierHeight", 2.4, 0.5, 6.0);
        BILLY_BARRIER_DISTANCE = BUILDER.comment("How far (blocks) in front of him the plate is held; projectiles are stopped when they reach it.")
                .defineInRange("barrierDistance", 1.6, 0.8, 4.0);
        BILLY_BARRIER_SPEED_FACTOR = BUILDER.comment("How fast he walks while the barrier is raised (1.0 = as usual, 0.6 = at three fifths of the speed).")
                .defineInRange("barrierSpeedFactor", 0.6, 0.1, 1.0);
        // 3.18.1: Billy the Demiurge, his ultimate version ([billy.demiurge]).
        com.kolodkingal.enhanced.config.DemiurgeConfig.define(BUILDER);
        BUILDER.pop();

        BUILDER.push("tommy");
        TOMMY_SPEED_BONUS = BUILDER.comment("Extra movement speed while Tommy runs at super speed (2.5 = three and a half times as fast).")
                .defineInRange("speedBonus", 2.5, 0.0, 10.0);
        TOMMY_EXHAUSTION = BUILDER.comment("Food exhaustion per tick while Tommy runs at super speed (4.0 = 1 food point).")
                .defineInRange("exhaustion", 0.02, 0.0, 4.0);
        BUILDER.pop();

        BUILDER.push("loki");
        LOKI_DAGGER_DAMAGE = BUILDER.comment("Damage of one of Loki's conjured daggers.")
                .defineInRange("daggerDamage", 5.0, 0.0, 100.0);
        SCEPTER_CONFUSION_TICKS = BUILDER.comment("How long a creature stays confused after a melee hit with Loki's Scepter, in ticks (120 = 6 seconds).")
                .defineInRange("scepterConfusionTicks", 120, 0, 6000);
        SCEPTER_NAUSEA_TICKS = BUILDER.comment("How long a player gets Nausea after a melee hit with Loki's Scepter, in ticks (160 = 8 seconds).")
                .defineInRange("scepterNauseaTicks", 160, 0, 6000);
        SCEPTER_SLOWNESS_TICKS = BUILDER.comment("How long a player gets Slowness I after a melee hit with Loki's Scepter, in ticks (60 = 3 seconds).")
                .defineInRange("scepterSlownessTicks", 60, 0, 6000);
        LOKI_BODY_HEALTH = BUILDER.comment("Extra max health of Loki's Asgardian body (10 = 5 hearts, so 30, as Thor's).")
                .defineInRange("bodyHealthBonus", 10.0, 0.0, 100.0);
        LOKI_BODY_ARMOR = BUILDER.comment("Armor of Loki's Asgardian body (6, as Thor's; the Frost Giant form adds 4 more).")
                .defineInRange("bodyArmor", 6.0, 0.0, 30.0);
        LOKI_BODY_TOUGHNESS = BUILDER.comment("Armor toughness of Loki's Asgardian body (2, as diamond armor; Thor's God of Thunder has 6).")
                .defineInRange("bodyToughness", 2.0, 0.0, 20.0);
        BUILDER.pop();

        BUILDER.push("thor");
        THOR_FLIGHT_SPEED = BUILDER.comment("Thor's flying speed while he holds Mjolnir or Stormbreaker (Creative flight is 0.05).")
                .defineInRange("flightSpeed", 0.11, 0.01, 0.5);
        MJOLNIR_ANYONE_WORTHY = BUILDER.comment("If true, everyone is worthy of Mjolnir. If false (the default), only Thor, Vision,",
                        "Creative and Spectator players and those who have earned the Hero of the Village advancement are worthy: they can",
                        "claim a Mjolnir nobody owns yet (see mjolnirOwnerOnly), and lift it.")
                .define("anyoneWorthy", false);
        MJOLNIR_OWNER_ONLY = BUILDER.comment("If true (the default), each Mjolnir belongs to the first worthy player who lifts it, and",
                        "only they can lift it from then on (Creative and Spectator players always can, without taking it).",
                        "If false, Mjolnirs are never claimed: the old rule, where any worthy player can lift any Mjolnir.")
                .define("mjolnirOwnerOnly", true);
        MJOLNIR_THROW_DAMAGE = BUILDER.comment("Damage of a thrown Mjolnir, both ways.")
                .defineInRange("throwDamage", 10.0, 0.0, 100.0);
        STORMBREAKER_THROW_DAMAGE = BUILDER.comment("Damage of a thrown Stormbreaker, both ways (a fifth more than Mjolnir's).")
                .defineInRange("stormbreakerThrowDamage", 12.0, 0.0, 100.0);
        MJOLNIR_THROW_RANGE = BUILDER.comment("How far (blocks) a thrown Mjolnir or Stormbreaker flies before it turns back.")
                .defineInRange("throwRange", 40, 4, 128);
        MJOLNIR_RECALL_RANGE = BUILDER.comment("How far away (blocks) Thor can call Mjolnir or Stormbreaker back from.")
                .defineInRange("recallRange", 64, 4, 256);
        THOR_BEAM_DAMAGE = BUILDER.comment("Damage of one hit of Thor's lightning beam, bare-handed (2 = one heart).",
                        "Mjolnir in hand multiplies it by beamWeaponMultiplier, Stormbreaker by stormbreakerBeamMultiplier, the God",
                        "of Thunder by godOfThunderBeamMultiplier on top.")
                .defineInRange("beamDamage", 2.0, 0.0, 100.0);
        THOR_BEAM_INTERVAL = BUILDER.comment("Ticks between two hits of the lightning beam (5 = four hits a second). The beam ignores",
                        "the creature's damage cooldown, so every hit lands.")
                .defineInRange("beamInterval", 5, 1, 40);
        THOR_BEAM_RANGE = BUILDER.comment("How far (blocks) Thor's lightning beam reaches bare-handed.")
                .defineInRange("beamRange", 24, 4, 128);
        MJOLNIR_BEAM_RANGE = BUILDER.comment("How far (blocks) the beam reaches with Mjolnir in hand.")
                .defineInRange("beamWeaponRange", 48, 4, 256);
        STORMBREAKER_BEAM_RANGE = BUILDER.comment("How far (blocks) the beam reaches with Stormbreaker in hand (a fifth farther than Mjolnir's).")
                .defineInRange("stormbreakerBeamRange", 58, 4, 256);
        MJOLNIR_BEAM_MULTIPLIER = BUILDER.comment("What Mjolnir in hand multiplies the beam's damage by.",
                        "(With Mjolnir or Stormbreaker in hand the first hit on each creature also has the usual effects of lightning on it.)")
                .defineInRange("beamWeaponMultiplier", 2.0, 1.0, 20.0);
        STORMBREAKER_BEAM_MULTIPLIER = BUILDER.comment("What Stormbreaker in hand multiplies the beam's damage by (a fifth more than Mjolnir's).")
                .defineInRange("stormbreakerBeamMultiplier", 2.4, 1.0, 20.0);
        THOR_BEAM_THUNDER_MULTIPLIER = BUILDER.comment("What the God of Thunder multiplies the beam's damage by. Every hit also arcs to the",
                        "next two creatures nearby.")
                .defineInRange("godOfThunderBeamMultiplier", 1.5, 1.0, 20.0);
        THOR_BEAM_EXHAUSTION = BUILDER.comment("Food exhaustion per tick while the lightning beam is fired (4.0 = 1 food point).")
                .defineInRange("beamExhaustion", 0.03, 0.0, 4.0);
        GOD_OF_THUNDER_EXHAUSTION = BUILDER.comment("Food exhaustion per tick while the God of Thunder is unleashed (4.0 = 1 food point).")
                .defineInRange("godOfThunderExhaustion", 0.04, 0.0, 4.0);
        BIFROST_COOLDOWN = BUILDER.comment("Cooldown of the Bifrost (Thor's, or anyone's who wields Stormbreaker or Mjolnir), in ticks.")
                .defineInRange("bifrostCooldown", 1200, 0, 72000);
        MJOLNIR_SHATTER_COOLDOWN = BUILDER.comment("Cooldown of shattering Mjolnir (Sneak + R), in ticks, from the moment it shatters.")
                .defineInRange("shatterCooldown", 300, 0, 72000);
        MJOLNIR_SHATTER_DAMAGE = BUILDER.comment("Damage of each fragment of a shattered Mjolnir to the enemy it strikes.")
                .defineInRange("shatterDamage", 6.0, 0.0, 100.0);
        MJOLNIR_PIN_DURATION = BUILDER.comment("How long (ticks) Mjolnir pins someone down before it lets go by itself (1200 = a minute).")
                .defineInRange("pinDuration", 1200, 20, 72000);
        BUILDER.pop();

        // The heroes and bosses of 3.0 keep their options in a class of their own (each pushes its own section).
        BossConfig.define(BUILDER);
        PhoenixConfig.define(BUILDER);
        SpiderConfig.define(BUILDER);
        ThanosBossConfig.define(BUILDER);
        ThanosConfig.define(BUILDER);
        UltronBossConfig.define(BUILDER);
        UltronConfig.define(BUILDER);
        ApocalypseShieldConfig.define(BUILDER);
        ApocalypseBossConfig.define(BUILDER);
        ApocalypseConfig.define(BUILDER);
        // 3.1: Build Magic, the Scarlet Witch's and Billy's building spells (three sections of their own).
        BuildConfig.define(BUILDER);
        // 3.2: the Book of the Vishanti (section [vishanti]).
        VishantiConfig.define(BUILDER);
        // 3.2: the Darkhold (section [darkhold]).
        DarkholdConfig.define(BUILDER);
        // 3.2: the Witches' Road trials.
        WitchesRoadConfig.define(BUILDER);
        // 3.3: Cyclops (section [cyclops]).
        CyclopsConfig.define(BUILDER);
        // 3.3: the Hero Creator and the custom heroes (section [custom_hero]).
        CustomHeroConfig.define(BUILDER);
        // 3.3, lane PROT: the Hex Runes
        HexRunesConfig.define(BUILDER);
        // 3.3: Professor X (section [professor_x]).
        XavierConfig.define(BUILDER);
        // 3.3: Agatha Harkness (section [agatha]).
        AgathaConfig.define(BUILDER);
        // 3.3: the speedsters' walls and ceilings, Tommy's slow time and the speed strikes (section [speedsters]).
        com.kolodkingal.enhanced.config.SpeedConfig.define(BUILDER);
        // 3.3.1: the Mutant Cure (section [mutant_cure]).
        com.kolodkingal.enhanced.config.CureConfig.define(BUILDER);
        // 3.46: the Hologram Maker (section [hologram]).
        com.kolodkingal.enhanced.config.HologramConfig.define(BUILDER);
        // 3.5 (Asgard): the skeleton defines every option of the realm and its gods; the lanes read them.
        com.kolodkingal.enhanced.config.BifrostConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.AsgardConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.HeimdallConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.OdinConfig.define(BUILDER);
        // 3.6.1: Gungnir, one per world (section [gungnir]).
        com.kolodkingal.enhanced.config.GungnirConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.HelaConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.HelaBossConfig.define(BUILDER);
        // 3.6 (the Infinity Stones, Doctor Strange, the Hulk and Hydra): the skeleton defines every option; the lanes
        // read them.
        com.kolodkingal.enhanced.config.StonesConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.SoulStoneConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.StrangeConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.StoneSitesConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.HulkConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.HydraConfig.define(BUILDER);
        // 3.7 (Wolverine, Deadpool, the X-Men lower lab, the Stone Locator and Agatha's Cottage): the skeleton defines
        // every option; the lanes read them. (Cerebro's console: [professor_x], XavierConfig.)
        com.kolodkingal.enhanced.config.HealingConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.WolverineConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.DeadpoolConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.SchoolLabConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.LocatorConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.CottageConfig.define(BUILDER);
        // 3.7 (Eilon's request, lane L8): the meeting with Death, Rio the Green Witch ([death_meeting]).
        com.kolodkingal.enhanced.config.DeathMeetingConfig.define(BUILDER);
        // 3.8 (the Super Soldier Serum, Captain America, Red Hulk, Iron Man and his suits, Falcon, the tower's armoury,
        // Eternity and Love): the skeleton defines every option of Appendix B; the lanes read them.
        com.kolodkingal.enhanced.config.SerumConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.CaptainConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.RedHulkConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.IronManConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.FalconConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.TowerConfig.define(BUILDER);
        com.kolodkingal.enhanced.config.EternityConfig.define(BUILDER);
        // 3.17: Jim Hammond ([jim]).
        com.kolodkingal.enhanced.config.JimConfig.define(BUILDER);
        // 3.18: the Ultimate switch ([ultimate]): Cosmic Spider-Man works only while it is on, or for granted players.
        com.kolodkingal.enhanced.config.UltimateConfig.define(BUILDER);
        // 3.18.1: the witches' levels ([spellbook_levels]).
        com.kolodkingal.enhanced.config.WitchLevelsConfig.define(BUILDER);
        // 3.20: Storm ([storm]).
        com.kolodkingal.enhanced.config.StormConfig.define(BUILDER);
        // 3.21: Iceman ([iceman]).
        com.kolodkingal.enhanced.config.IcemanConfig.define(BUILDER);
        // 3.39: the hero upgrades ([upgrades]).
        com.kolodkingal.enhanced.config.UpgradeConfig.define(BUILDER);
        // 3.5: the world's own music (section [music]).
        com.kolodkingal.enhanced.config.MusicConfig.define(BUILDER);
    }

    public static final ConfigSpec SPEC = BUILDER.build();

    private EnhancedConfig() {
    }
}
