package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** What the core says about one block column of the Oblivion; reused by the caller. */
public final class OblivionColumn {
    /** Exact surface height; {@link #top} is its floor, the highest solid block. */
    public double height;
    public int top;
    /** Under the lava ocean. */
    public boolean sea;
    /** Continental elevation: below 0 is ocean bed. */
    public double elevation;
    /** 0..1, how deep inside a mountain belt this column is. */
    public double belt;
    /** 0..1, how much of a plateau this column stands on. */
    public double plateau;
    /** 0..1, how level the country is here: 1 on the great plains, 0 in the hills. */
    public double flat;
    /** 0..1, how much of a cliff coast this stretch of shore is (0 is a low, open shore). */
    public double cliff;
}
