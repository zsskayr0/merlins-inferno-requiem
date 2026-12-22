package dev.zsskayr.merlins_inferno.client.grimmorium;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The Grimmorium's settings on this computer. */
public final class GrimmoriumClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue NOTICES = BUILDER
            .comment("Show a small slip when the Grimmorium notes something new.")
            .define("notices", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private GrimmoriumClientConfig() {}

    public static boolean notices() { return !SPEC.isLoaded() || NOTICES.get(); }
}
