package com.kolodkingal.enhanced.config;

import com.kolodkingal.enhanced.config.core.ConfigSpec;

/** The Hologram Maker (3.46), TOML section {@code [hologram]}. */
public final class HologramConfig {
    public static ConfigSpec.BooleanValue OWN_PICTURES;

    public static void define(ConfigSpec.Builder builder) {
        builder.push("hologram");
        OWN_PICTURES = builder.comment("Whether players may show pictures of their own (a drawing they load, paint or take from a banner) in holograms.",
                        "Off: only the heroes and the ready-made symbols.")
                .define("ownPictures", true);
        builder.pop();
    }

    private HologramConfig() {
    }
}
