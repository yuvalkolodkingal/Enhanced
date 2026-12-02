package com.kolodkingal.enhanced.config;

import com.kolodkingal.enhanced.config.core.ConfigSpec;

/**
 * Iceman (3.21), Bobby Drake of the X-Men: his Freeze Ray (R held; Sneak + R: ice bursting from the ground), the ice slide
 * (G: he slides on the ice he builds under him to where he looks; Sneak + G: thermal vision), the ice body (V; Sneak + V: the
 * ice giant), the ice shields (B: a great shield before him; Sneak + B: a dome round him), the ice weapons (N; Sneak + N: the
 * ice prison) and a body cold cannot hurt, that fire and blasts barely do. TOML section {@code [iceman]}; {@code
 * EnhancedConfig} calls {@link #define}; read when used.
 */
public final class IcemanConfig {
    public static ConfigSpec.DoubleValue SLIDE_SPEED;
    public static ConfigSpec.IntValue SLIDE_ICE_TICKS;

    public static ConfigSpec.DoubleValue RAY_DAMAGE;
    public static ConfigSpec.IntValue RAY_INTERVAL;
    public static ConfigSpec.DoubleValue RAY_RANGE;
    public static ConfigSpec.IntValue FREEZE_TICKS;
    public static ConfigSpec.DoubleValue FREEZE_BREAK_HEALTH;
    public static ConfigSpec.DoubleValue FREEZE_BREAK_HIT;

    public static ConfigSpec.DoubleValue ERUPTION_DAMAGE;
    public static ConfigSpec.DoubleValue ERUPTION_LENGTH;
    public static ConfigSpec.DoubleValue ERUPTION_LAUNCH;
    public static ConfigSpec.IntValue ERUPTION_COOLDOWN;

    public static ConfigSpec.DoubleValue ICE_ARMOR;
    public static ConfigSpec.DoubleValue ICE_SPEED;
    public static ConfigSpec.DoubleValue ICE_STRENGTH;

    public static ConfigSpec.DoubleValue GIANT_SCALE;
    public static ConfigSpec.DoubleValue GIANT_HEALTH;
    public static ConfigSpec.DoubleValue GIANT_POWER;
    public static ConfigSpec.IntValue GIANT_GROW_TICKS;
    public static ConfigSpec.IntValue GIANT_SECONDS;
    public static ConfigSpec.IntValue GIANT_COOLDOWN;

    public static ConfigSpec.DoubleValue ARROW_DAMAGE;
    public static ConfigSpec.IntValue ARROW_FREEZE_TICKS;

    public static ConfigSpec.DoubleValue SPIKES_DAMAGE;

    public static ConfigSpec.DoubleValue SHIELD_HEALTH;
    public static ConfigSpec.DoubleValue DOME_HEALTH;
    public static ConfigSpec.IntValue SHIELD_COOLDOWN;

    public static ConfigSpec.IntValue PRISON_RANGE;
    public static ConfigSpec.IntValue PRISON_TICKS;
    public static ConfigSpec.IntValue PRISON_COOLDOWN;

    public static ConfigSpec.DoubleValue HEAT_FACTOR;
    public static ConfigSpec.DoubleValue BLAST_FACTOR;
    public static ConfigSpec.IntValue THERMAL_RANGE;

    public static void define(ConfigSpec.Builder builder) {
        builder.comment("Iceman (3.21) of the X-Men. R: Freeze Ray (held; Sneak + R: Ice Eruption from the ground); G: Ice Slide",
                "(Sneak + G: Thermal Vision); V: Ice Body (Sneak + V: Ice Giant); B: Ice Shield (Sneak + B: Ice Dome); N: Ice Weapons",
                "(Sneak + N: Ice Prison). Cold cannot hurt him; fire and explosions barely do.")
                .push("iceman");
        SLIDE_SPEED = builder.comment("How fast he slides on his ice (G), like a flight speed: a little slower than flying.")
                .defineInRange("slideSpeed", 0.08, 0.01, 0.5);
        SLIDE_ICE_TICKS = builder.comment("How long (ticks) the ice he slides on stays before it melts away.")
                .defineInRange("slideIceTicks", 100, 10, 2400);

        RAY_DAMAGE = builder.comment("Damage of each hit of the Freeze Ray.").defineInRange("rayDamage", 3.0, 0.0, 200.0);
        RAY_INTERVAL = builder.comment("Ticks between two hits of the Freeze Ray while it is held.").defineInRange("rayInterval", 4, 1, 100);
        RAY_RANGE = builder.comment("Reach (blocks) of the Freeze Ray (Eilon: about six or seven).")
                .defineInRange("rayRange", 7.0, 2.0, 64.0);
        FREEZE_TICKS = builder.comment("How long (ticks) a creature the Freeze Ray hits stays frozen in its ice.")
                .defineInRange("freezeTicks", 80, 5, 1200);
        FREEZE_BREAK_HEALTH = builder.comment("How much power a frozen hero (one with superpowers) must throw at the ice round him before it breaks",
                        "and he is free (Yuval: about 30). Those without powers wait for it to melt.")
                .defineInRange("freezeBreakHealth", 30.0, 1.0, 10000.0);
        FREEZE_BREAK_HIT = builder.comment("How much of that ice each ability a frozen hero uses breaks (10: three blows).")
                .defineInRange("freezeBreakHit", 10.0, 0.0, 10000.0);

        ERUPTION_DAMAGE = builder.comment("Damage of the Ice Eruption (Sneak + R) to each creature its ice hits.")
                .defineInRange("eruptionDamage", 14.0, 0.0, 500.0);
        ERUPTION_LENGTH = builder.comment("How far (blocks) the Ice Eruption runs along the ground (Eilon: about ten).")
                .defineInRange("eruptionLength", 10.0, 2.0, 64.0);
        ERUPTION_LAUNCH = builder.comment("How hard the Ice Eruption hurls what it hits up and away.")
                .defineInRange("eruptionLaunch", 1.3, 0.0, 10.0);
        ERUPTION_COOLDOWN = builder.comment("Ticks before the next Ice Eruption.").defineInRange("eruptionCooldown", 50, 0, 12000);

        ICE_ARMOR = builder.comment("Armour the ice body (V) adds.").defineInRange("iceArmor", 10.0, 0.0, 30.0);
        ICE_SPEED = builder.comment("How much faster he moves in the ice body (0.3 = 30 percent).").defineInRange("iceSpeed", 0.3, 0.0, 3.0);
        ICE_STRENGTH = builder.comment("Attack damage the ice body adds to his blows.").defineInRange("iceStrength", 4.0, 0.0, 100.0);

        GIANT_SCALE = builder.comment("How many times his size the ice giant is (Sneak + V). 16 is the game's limit: about 29 blocks tall.")
                .defineInRange("giantScale", 16.0, 1.5, 16.0);
        GIANT_HEALTH = builder.comment("How many times his health the ice giant has (Eilon: about twice).")
                .defineInRange("giantHealth", 2.0, 1.0, 20.0);
        GIANT_POWER = builder.comment("How many times as strong and as far-reaching his powers are as the ice giant.")
                .defineInRange("giantPower", 2.5, 1.0, 20.0);
        GIANT_GROW_TICKS = builder.comment("How long (ticks) he takes to grow to the giant (and back).")
                .defineInRange("giantGrowTicks", 40, 1, 400);
        GIANT_SECONDS = builder.comment("How long (seconds) he stays the ice giant before he shrinks back (Yuval: about 45).")
                .defineInRange("giantSeconds", 45, 5, 3600);
        // (3.23.1, Yuval: 120 seconds; a new key, so that the 600 ticks of 3.21.1 in an old file do not stay)
        GIANT_COOLDOWN = builder.comment("Seconds after the giant shrinks back before he can grow into it again (Yuval: 120).")
                .defineInRange("giantRestSeconds", 120, 0, 3600);

        ARROW_DAMAGE = builder.comment("Base damage of an ice arrow from Iceman's ice bow (a plain arrow's is 2; the bow's pull multiplies it).")
                .defineInRange("arrowDamage", 4.0, 0.0, 100.0);
        ARROW_FREEZE_TICKS = builder.comment("How long (ticks) a creature an ice arrow hits stays frozen (0: not at all).")
                .defineInRange("arrowFreezeTicks", 30, 0, 1200);

        SPIKES_DAMAGE = builder.comment("Damage the ice spikes block does to whatever presses against its spiked side.")
                .defineInRange("spikesDamage", 2.0, 0.0, 100.0);

        SHIELD_HEALTH = builder.comment("How much damage the great ice shield (B) stops before it shatters.")
                .defineInRange("shieldHealth", 50.0, 1.0, 10000.0);
        DOME_HEALTH = builder.comment("How much damage the ice dome (Sneak + B) stops before it shatters.")
                .defineInRange("domeHealth", 160.0, 1.0, 10000.0);
        SHIELD_COOLDOWN = builder.comment("Ticks before a shattered shield or dome can be raised again.")
                .defineInRange("shieldCooldown", 100, 0, 12000);

        PRISON_RANGE = builder.comment("How far (blocks) he can raise the ice prison (Sneak + N).").defineInRange("prisonRange", 24, 2, 128);
        PRISON_TICKS = builder.comment("How long (ticks) the ice prison stands before it melts.").defineInRange("prisonTicks", 300, 20, 6000);
        PRISON_COOLDOWN = builder.comment("Ticks before the next ice prison.").defineInRange("prisonCooldown", 160, 0, 12000);

        HEAT_FACTOR = builder.comment("The share of fire, lava and heat damage that still reaches him (0.1 = a tenth).")
                .defineInRange("heatFactor", 0.1, 0.0, 1.0);
        BLAST_FACTOR = builder.comment("The share of explosion damage that still reaches him.")
                .defineInRange("blastFactor", 0.1, 0.0, 1.0);
        THERMAL_RANGE = builder.comment("How far (blocks) his thermal vision (Sneak + G) sees creatures through the walls.")
                .defineInRange("thermalRange", 48, 8, 256);
        builder.pop();
    }

    private IcemanConfig() {
    }
}
