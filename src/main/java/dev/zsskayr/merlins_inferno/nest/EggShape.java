package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.EnumMap;
import java.util.Map;

/** The shape of each kind of egg, for its block and its model alike. */
public final class EggShape {
    /** Each egg is three boxes one round the other: from, to and width, in sixteenths. */
    public static final Map<WyvernSpecies, int[][]> BOXES = new EnumMap<>(Map.of(
            WyvernSpecies.SOLSTICE, new int[][]{{2, 10, 14}, {1, 13, 12}, {0, 15, 8}},
            WyvernSpecies.TEMPEST, new int[][]{{2, 10, 12}, {1, 14, 10}, {0, 16, 6}},
            WyvernSpecies.VERDANT, new int[][]{{2, 9, 12}, {1, 11, 10}, {0, 13, 6}},
            WyvernSpecies.BOREAL, new int[][]{{3, 11, 16}, {1, 14, 14}, {0, 16, 10}}));

    private EggShape() {}
}
