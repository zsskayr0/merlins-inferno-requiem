package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

/** What the core says about one block column; reused by the caller. */
public final class Column {
    public static final int NO_FLUID = Integer.MIN_VALUE;
    public static final int WATER_NONE = 0, WATER_OCEAN = 1, WATER_RIVER = 2, WATER_LAKE = 3, WATER_CRATER = 4;

    /** Exact surface height; {@link #top} is its floor, the highest solid block. */
    public double height;
    public int top;
    /** Highest fluid block of a river, lake or crater standing above the sea, or {@link #NO_FLUID}. The sea itself is not listed. */
    public int fluidTop;
    public boolean lava;
    public int water;
    /** Full width of the river this column is the channel of, 0 outside a channel. */
    public double riverWidth;
    /** Continental elevation: below 0 is sea floor. */
    public double elevation;
    public double temperature;
    public double humidity;
    /** 0..1, how much of an active or dormant cone this column is. */
    public double volcano;
    public boolean activeVolcano;
    /** 0..1, how deep inside a mountain belt this column is. */
    public double belt;
    /** 0..1, how much of a coastal marsh this column is. */
    public double marsh;
    /** A wide regional field, about -1..1, that picks between kindred biomes (autumn woods, black shores). */
    public double region;
    /** A wide field, about -1..1: high values are the wild country where the land itself hunts (Blackbriar, Drownveil). */
    public double wild;
    /** 0..1, how deep inside a Webbed Nest the ground under this column is; the nest lies between {@link #NEST_BOTTOM} and {@link #NEST_TOP}. */
    public double nest;
    public static final int NEST_BOTTOM = -48, NEST_TOP = 32;
    /** 0..1, how deep inside an Emerald Grove this column is (0 outside). */
    public double grove;
    /** 0..1, a sunken, sodden hollow inside a grove (it reads as Gloommire). */
    public double mire;
    /** Small-scale noise, -1 to 1, that roughens where the beach sand meets the sea bed. */
    public double shore;
    public EvergardenBiome biome;
}
