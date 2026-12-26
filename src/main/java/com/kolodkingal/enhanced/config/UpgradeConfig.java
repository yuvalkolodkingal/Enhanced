package com.kolodkingal.enhanced.config;

import com.kolodkingal.enhanced.config.core.ConfigSpec;

/**
 * The hero upgrades (3.39), TOML section {@code [upgrades]}: a new hero starts with one ability and one look, and the rest are
 * bought with experience levels in the upgrade menu. Off: every hero has everything from the start, as before 3.39 (what the
 * players bought is kept for when it is on again).
 */
public final class UpgradeConfig {
    /** What becomes of a hero's upgrades when the player becomes another hero (3.41). */
    public enum KeepProgress {
        /** They are gone: the hero starts from the beginning if he comes back. */
        NORMAL,
        /** Kept only of a hero all of whose abilities are open. */
        EASIER,
        /** Always kept. */
        EASY
    }

    public static ConfigSpec.EnumValue<KeepProgress> KEEP_PROGRESS;
    public static ConfigSpec.BooleanValue ENABLED;
    public static ConfigSpec.DoubleValue COST_SCALE;

    public static void define(ConfigSpec.Builder builder) {
        builder.push("upgrades");
        ENABLED = builder.comment("Whether a new hero starts with one ability and buys the others with experience in the upgrade menu.",
                        "Off: every hero has all of its abilities and looks at once.")
                .define("enabled", true);
        COST_SCALE = builder.comment("Multiplies the experience levels every upgrade costs (0: upgrades are free).")
                .defineInRange("costScale", 1.0, 0.0, 10.0);
        KEEP_PROGRESS = builder.comment("What becomes of a hero's upgrades when the player becomes another hero.",
                        "NORMAL: they are lost on every change. EASIER: kept only of a hero whose abilities are all open. EASY: always kept.")
                .defineEnum("keepProgress", KeepProgress.NORMAL);
        builder.pop();
    }

    private UpgradeConfig() {
    }
}
