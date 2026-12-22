package dev.zsskayr.merlins_inferno.grimmorium;

import net.neoforged.neoforge.common.ModConfigSpec;

/** The Grimmorium's server settings, kept with the world. */
public final class GrimmoriumConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue REVEAL_ALL = BUILDER
            .comment("Open every published page of the Grimmorium to every player, as if all of it had been found.",
                    "Pages still sealed by a Circle the world has not reached stay sealed.")
            .define("revealAll", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private GrimmoriumConfig() {}

    public static boolean revealAll() { return SPEC.isLoaded() && REVEAL_ALL.get(); }
}
