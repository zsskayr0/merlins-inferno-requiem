package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.Arrays;

/**
 * What the cave carvers may not touch in a chunk: a river, lake or crater that stands above the sea, the bed under it and the banks that hold it. They
 * run once the water is there, take it for something to dig through and leave air behind.
 */
public final class WaterSeal {
    /** The core's column at a block position; read before the next is asked for. */
    @FunctionalInterface public interface Columns { Column at(int x, int z); }
    /** How thick the bed is left, and how wide the banks. */
    public static final int BED = 10, BANK = 2;
    private static final int UNKNOWN = Integer.MIN_VALUE, OPEN = Integer.MAX_VALUE;

    private final Columns columns;
    private final int x0, z0;
    /** By column, the first time it is asked for: the lowest and the highest block that stays. */
    private final int[] low = new int[256], high = new int[256];

    public WaterSeal(int chunkX, int chunkZ, Columns columns) {
        x0 = chunkX << 4;
        z0 = chunkZ << 4;
        this.columns = columns;
        Arrays.fill(low, UNKNOWN);
    }

    /** Whether a block stays. Only the last four bits of x and z count: they are the ones within the chunk. */
    public boolean holds(int x, int y, int z) {
        int i = (z & 15) << 4 | (x & 15);
        if (low[i] == UNKNOWN) look(i, x0 + (x & 15), z0 + (z & 15));
        return y >= low[i] && y <= high[i];
    }
    private void look(int i, int x, int z) {
        int from = OPEN, to = UNKNOWN;
        for (int dz = -BANK; dz <= BANK; dz++) for (int dx = -BANK; dx <= BANK; dx++) {
            Column column = columns.at(x + dx, z + dz);
            if (column.fluidTop == Column.NO_FLUID) continue;
            from = Math.min(from, column.top - BED + 1);
            to = Math.max(to, column.fluidTop);
        }
        low[i] = from;
        high[i] = to;
    }
}
