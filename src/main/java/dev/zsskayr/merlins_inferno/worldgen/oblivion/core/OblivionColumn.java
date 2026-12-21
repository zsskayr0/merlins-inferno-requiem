package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** What the core says about one block column of the Oblivion; reused by the caller. */
public final class OblivionColumn {
    public static final int NO_FLUID = Integer.MIN_VALUE;
    public static final int LAVA_NONE = 0, LAVA_OCEAN = 1, LAVA_RIVER = 2, LAVA_LAKE = 3, LAVA_CRATER = 4;

    /** Exact surface height; {@link #top} is its floor, the highest solid block. */
    public double height;
    public int top;
    /** What lava stands on this column, one of the {@code LAVA_} kinds. */
    public int lava;
    /** Highest block of that lava, the ocean's included, or {@link #NO_FLUID}. */
    public int fluidTop;
    /** Full width of the river this column is the channel of, 0 outside a channel. */
    public double riverWidth;
    /** Continental elevation: below 0 is ocean bed. */
    public double elevation;
    /** 0..1, how far out over the ocean's trench this column is: 0 on the shelf, 1 over the deep floor. */
    public double trench;
    /** What the ocean's bed is here, one of the {@code BED_} kinds, and how far a thing standing on it rises over the bed. */
    public int seabed, bedRise;
    public static final int BED_PLAIN = 0, BED_SAND = 1, BED_FISSURE = 2, BED_COLUMN = 3, BED_TERRACE = 4, BED_CARMITE = 5, BED_SOUL = 6,
            BED_FUMAROLE = 7, BED_VENT = 8, BED_BONE = 9, BED_SANDSTONE = 10, BED_SOUL_FISSURE = 11;
    /** 0..1, how deep inside a mountain belt this column is. */
    public double belt;
    /** 0..1, how much of a plateau this column stands on. */
    public double plateau;
    /** 0..1, how level the country is here: 1 on the great plains, 0 in the hills. */
    public double flat;
    /** 0..1, how much of a cliff coast this stretch of shore is (0 is a low, open shore). */
    public double cliff;
    /** 0..1, how much of a volcanic cone this column is. */
    public double volcano;
    public boolean activeVolcano;
    /** Climate, about -1..1. */
    public double humidity, heat;
    public OblivionBiome biome;
}
