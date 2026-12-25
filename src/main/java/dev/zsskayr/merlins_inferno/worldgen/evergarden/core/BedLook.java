package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/** How the gravel of a river of the Evergarden looks under water: one drawing of {@link #SIDE} by {@link #SIDE} blocks for each. */
public enum BedLook {
    CLEAN, MOSSY, MURKY, PALE;

    /** Blocks along a side of the drawing, after which it starts anew. */
    public static final int SIDE = 8;

    public final String texture = "block/river_bed/" + name().toLowerCase(Locale.ROOT);

    /** The look of the rivers and lakes of a land, by the path of its biome; null for the sea and for what is no land of its own. */
    @Nullable
    public static BedLook of(String biome) {
        return switch (biome) {
            case "everspring", "emerald_grove", "amberwood", "drownveil", "blackbriar_forest", "sporebloom" -> MOSSY;
            case "runic_highlands", "frostpine_woods" -> CLEAN;
            case "gloommire" -> MURKY;
            case "vestra" -> PALE;
            default -> null;
        };
    }
}
