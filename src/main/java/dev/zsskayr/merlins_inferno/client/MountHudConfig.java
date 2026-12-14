package dev.zsskayr.merlins_inferno.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client file merlins_inferno-hud-client.toml. Loaded on both sides; holds no client classes. */
public final class MountHudConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    static {
        BUILDER.comment("Creature HUD: name, health and stamina of the creature you ride, bottom-left.").push("mountHud");
    }
    public static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Show the mount HUD. When off, the vanilla mount hearts come back.")
            .define("enabled", true);
    public static final ModConfigSpec.DoubleValue SCALE = BUILDER
            .comment("Size relative to the GUI scale. Snapped so every texel stays a whole number of screen pixels.")
            .defineInRange("scale", 1.0, 0.5, 3.0);
    public static final ModConfigSpec.IntValue OFFSET_X = BUILDER
            .comment("Horizontal shift in GUI pixels from the bottom-left corner. Positive moves right.")
            .defineInRange("offsetX", 0, -4000, 4000);
    public static final ModConfigSpec.IntValue OFFSET_Y = BUILDER
            .comment("Vertical shift in GUI pixels from the bottom-left corner. Negative moves up.")
            .defineInRange("offsetY", 0, -4000, 4000);
    public static final ModConfigSpec.DoubleValue OPACITY = BUILDER
            .defineInRange("opacity", 1.0, 0.1, 1.0);
    static {
        BUILDER.pop();
    }
    public static final ModConfigSpec SPEC = BUILDER.build();
    public static final String FILE = "merlins_inferno-hud-client.toml";

    private MountHudConfig() {}
}
