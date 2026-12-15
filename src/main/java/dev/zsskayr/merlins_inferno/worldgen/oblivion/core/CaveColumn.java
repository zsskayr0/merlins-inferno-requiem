package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** The hollows of one block column, from the lowest up; reused by the caller. */
public final class CaveColumn {
    public static final int MAX = 24;
    public static final int DRY = 0, LAVA = 1, SOUL_LAVA = 2;

    /** How many separate hollows there are, one above the other. */
    public int count;
    /** Highest solid block under each hollow, and its highest air block. */
    public final int[] floor = new int[MAX], ceiling = new int[MAX];
    /** What stands on each floor, and its highest block. */
    public final int[] fluid = new int[MAX], fluidTop = new int[MAX];
    /** True when the last hollow is open to the sky: the ground here is its floor, not the surface. */
    public boolean open;

    /** The hollow that holds height {@code y}, or -1. */
    public int at(int y) {
        for (int i = 0; i < count; i++) {
            if (y > floor[i] && y <= ceiling[i]) {
                return i;
            }
        }
        return -1;
    }
}
