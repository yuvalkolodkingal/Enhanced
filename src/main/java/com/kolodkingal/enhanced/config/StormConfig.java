package com.kolodkingal.enhanced.config;

import com.kolodkingal.enhanced.config.core.ConfigSpec;

/**
 * Storm (3.20), Ororo Munroe of the X-Men: her Lightning Blast (R held: lightning from both hands; Sneak + R: a stronger
 * bolt from the sky), her flight, the Superstorm (V: a storm of grey cloud and lightning comes down from the sky onto where
 * she looks), the Weather Change (B: the sky turns to a thunderstorm, and her lightning is stronger while it rages) and her
 * mind, closed to every telepath but Ultimate Wanda and Jean Grey. Her body is an ordinary human's. TOML section
 * {@code [storm]}; {@code EnhancedConfig} calls {@link #define}; read when used.
 */
public final class StormConfig {
    public static ConfigSpec.DoubleValue FLIGHT_SPEED;
    public static ConfigSpec.DoubleValue STORM_MULTIPLIER;

    public static ConfigSpec.DoubleValue BLAST_DAMAGE;
    public static ConfigSpec.IntValue BLAST_INTERVAL;
    public static ConfigSpec.IntValue BLAST_RANGE;

    public static ConfigSpec.DoubleValue SKY_BOLT_DAMAGE;
    public static ConfigSpec.DoubleValue SKY_BOLT_RADIUS;
    public static ConfigSpec.IntValue SKY_BOLT_RANGE;
    public static ConfigSpec.IntValue SKY_BOLT_COOLDOWN;
    public static ConfigSpec.BooleanValue SKY_BOLT_FIRE;

    public static ConfigSpec.DoubleValue SUPERSTORM_RADIUS;
    public static ConfigSpec.IntValue SUPERSTORM_TICKS;
    public static ConfigSpec.DoubleValue SUPERSTORM_DAMAGE;
    public static ConfigSpec.DoubleValue SUPERSTORM_BOLT_DAMAGE;
    public static ConfigSpec.IntValue SUPERSTORM_BOLT_INTERVAL;
    public static ConfigSpec.DoubleValue SUPERSTORM_PULL;
    public static ConfigSpec.IntValue SUPERSTORM_RANGE;
    public static ConfigSpec.IntValue SUPERSTORM_COOLDOWN;

    public static ConfigSpec.BooleanValue WEATHER_CHANGES_SKY;
    public static ConfigSpec.IntValue WEATHER_COOLDOWN;
    public static ConfigSpec.DoubleValue WIND_DAMAGE;
    public static ConfigSpec.DoubleValue WIND_RADIUS;
    public static ConfigSpec.DoubleValue WIND_LAUNCH;
    public static ConfigSpec.IntValue WIND_RANGE;
    public static ConfigSpec.IntValue WIND_COOLDOWN;

    public static void define(ConfigSpec.Builder builder) {
        builder.comment("Storm (3.20) of the X-Men. R: Lightning Blast (held: lightning from both hands; Sneak + R: a stronger bolt from",
                "the sky); G: Flight; V: Superstorm; B: Weather Change (a thunderstorm; her lightning is stronger while it rages); N: Hurricane.",
                "Her mind cannot be read or taken except by Ultimate Wanda and Jean Grey. Her body is an ordinary human's.")
                .push("storm");
        FLIGHT_SPEED = builder.defineInRange("flightSpeed", 0.08, 0.01, 0.5);
        STORM_MULTIPLIER = builder.comment("How many times as strong all her lightning is while it storms (her Weather Change, or a",
                "thunderstorm of the world's own). The Superstorm is also this much wider.")
                .defineInRange("stormMultiplier", 1.5, 1.0, 10.0);

        BLAST_DAMAGE = builder.comment("Damage of each hit of the Lightning Blast on what she looks at.")
                .defineInRange("blastDamage", 4.5, 0.0, 200.0);
        BLAST_INTERVAL = builder.comment("Ticks between two hits of the Lightning Blast while it is held.")
                .defineInRange("blastInterval", 4, 1, 100);
        BLAST_RANGE = builder.comment("Reach (blocks) of the Lightning Blast.").defineInRange("blastRange", 32, 4, 128);

        SKY_BOLT_DAMAGE = builder.comment("Damage of the bolt from the sky (Sneak + R) where it falls.")
                .defineInRange("skyBoltDamage", 14.0, 0.0, 500.0);
        SKY_BOLT_RADIUS = builder.comment("Radius (blocks) round the bolt from the sky that it strikes.")
                .defineInRange("skyBoltRadius", 2.5, 0.5, 16.0);
        SKY_BOLT_RANGE = builder.comment("How far (blocks) she can call a bolt down.").defineInRange("skyBoltRange", 64, 4, 256);
        SKY_BOLT_COOLDOWN = builder.comment("Ticks between two bolts from the sky.").defineInRange("skyBoltCooldown", 30, 0, 1200);
        SKY_BOLT_FIRE = builder.comment("Whether the bolt from the sky sets fire where it falls, as lightning does (never with mobGriefing off).")
                .define("skyBoltFire", true);

        SUPERSTORM_RADIUS = builder.comment("Radius (blocks) of the Superstorm.").defineInRange("superstormRadius", 9.0, 2.0, 48.0);
        SUPERSTORM_TICKS = builder.comment("How long (ticks) the Superstorm rages once it has come down.")
                .defineInRange("superstormTicks", 200, 20, 2400);
        SUPERSTORM_DAMAGE = builder.comment("Damage the Superstorm's winds do every half second to each creature inside.")
                .defineInRange("superstormDamage", 2.5, 0.0, 100.0);
        SUPERSTORM_BOLT_DAMAGE = builder.comment("Damage of each bolt of lightning that strikes inside the Superstorm.")
                .defineInRange("superstormBoltDamage", 6.0, 0.0, 200.0);
        SUPERSTORM_BOLT_INTERVAL = builder.comment("Ticks between two bolts inside the Superstorm.")
                .defineInRange("superstormBoltInterval", 6, 1, 100);
        SUPERSTORM_PULL = builder.comment("How hard the Superstorm's winds whirl creatures round and up (0: not at all).")
                .defineInRange("superstormPull", 0.12, 0.0, 2.0);
        SUPERSTORM_RANGE = builder.comment("How far (blocks) she can call the Superstorm down.").defineInRange("superstormRange", 48, 4, 256);
        SUPERSTORM_COOLDOWN = builder.comment("Ticks before she can call another Superstorm.")
                .defineInRange("superstormCooldown", 400, 0, 12000);

        WEATHER_CHANGES_SKY = builder.comment("Whether the Weather Change really turns the world's weather to a thunderstorm (off: only her",
                "lightning grows stronger).").define("weatherChangesSky", true);
        WEATHER_COOLDOWN = builder.comment("Ticks before the Weather Change can be used again.").defineInRange("weatherCooldown", 40, 0, 12000);

        WIND_DAMAGE = builder.comment("Damage of the Hurricane (N) to each creature it hits.").defineInRange("windDamage", 8.0, 0.0, 200.0);
        WIND_RADIUS = builder.comment("Radius (blocks) of the blast where the Hurricane hits.").defineInRange("windRadius", 3.5, 0.5, 16.0);
        WIND_LAUNCH = builder.comment("How hard the Hurricane hurls what it hits away from her (and up).").defineInRange("windLaunch", 3.2, 0.0, 10.0);
        WIND_RANGE = builder.comment("How far (blocks) the Hurricane reaches.").defineInRange("windRange", 32, 4, 128);
        WIND_COOLDOWN = builder.comment("Ticks before she can call the Hurricane again.").defineInRange("windCooldown", 100, 0, 12000);
        builder.pop();
    }

    private StormConfig() {
    }
}
