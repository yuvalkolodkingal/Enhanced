package com.kolodkingal.enhanced.config;

import com.kolodkingal.enhanced.config.core.ConfigSpec;

/**
 * The hero upgrades (3.39), TOML section {@code [upgrades]}: a new hero starts with one ability and one look, and the rest are
 * bought with experience levels in the upgrade menu. Off: every hero has everything from the start, as before 3.39 (what the
 * players bought is kept for when it is on again).
 */
public final class UpgradeConfig {
    public static ConfigSpec.BooleanValue ENABLED;
    public static ConfigSpec.DoubleValue COST_SCALE;

    public static void define(ConfigSpec.Builder builder) {
        builder.push("upgrades");
        ENABLED = builder.comment("Whether a new hero starts with one ability and buys the others with experience in the upgrade menu.",
                        "Off: every hero has all of its abilities and looks at once.")
                .define("enabled", true);
        COST_SCALE = builder.comment("Multiplies the experience levels every upgrade costs (0: upgrades are free).")
                .defineInRange("costScale", 1.0, 0.0, 10.0);
        builder.pop();
    }

    private UpgradeConfig() {
    }
}
