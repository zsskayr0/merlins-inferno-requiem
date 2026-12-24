package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

/**
 * The bed of the rivers and lakes of the Evergarden, as {@link WildFlora#STREAMS} has it for the land they cross, with small patches of
 * clay, and a shelf one block under the water where reeds stand. Immutable, shared by every thread.
 */
public final class RiverBed {
    public static final byte NONE = 0, PEBBLES = 1, MOSSY = 2, CLAY = 3, MURKY = 4, MUD = 5, PALE = 6, SAND = 7, DARK = 8;
    /** Of the heights handed in: how far they reach past the chunk, and the length of a side. */
    public static final int MARGIN = 3, SIDE = 16 + 2 * MARGIN;
    /** How far from land the bed is that of the bank and reeds may have their shelf, in blocks, and how far land is looked for. */
    private static final double BANK = 2.1, FAR = 9;
    /** How far down the side of a step the bed is laid. */
    private static final int STEP = 4;
    private static final int CLAY_CELL = 14;

    /**
     * What to lay on each column of a chunk, at {@code z * 16 + x}.
     *
     * @param kind of the bed, {@link #NONE} to leave it
     * @param low lowest block to lay
     * @param floor lowest block of water once it is laid, a block higher on a shelf
     */
    public record Laid(byte[] kind, int[] low, int[] floor) {
    }

    private final long seed;
    private final Noise noise;

    public RiverBed(long worldSeed) {
        seed = worldSeed ^ 0x42454453L;
        noise = new Noise(seed);
    }

    /** Index into the heights, for a column up to {@link #MARGIN} blocks out of the chunk. */
    public static int at(int dx, int dz) {
        return (dz + MARGIN) * SIDE + dx + MARGIN;
    }

    /**
     * @param floors lowest block above the ground, chunk and margin, see {@link #at}
     * @param water highest block of water on each column of the chunk, below its floor where it is dry
     * @param flora of the same chunk
     */
    public Laid lay(int chunkX, int chunkZ, int[] floors, int[] water, WildFlora.Growth flora) {
        Laid out = new Laid(new byte[256], new int[256], new int[256]);
        for (int i = 0; i < 256; i++) {
            int dx = i & 15, dz = i >> 4, floor = floors[at(dx, dz)], x = (chunkX << 4) + dx, z = (chunkZ << 4) + dz;
            out.floor[i] = floor;
            if (flora.stream()[i] == null || water[i] < floor) continue;
            WildFlora.Stream stream = WildFlora.STREAMS.get(flora.stream()[i]);
            double bank = bank(floors, dx, dz, water[i]);
            out.kind[i] = clay(x, z) ? CLAY : stream.bank() && bank <= BANK || noise.noise(x / 9.0, z / 9.0) > stream.much() ? stream.other() : stream.bed();
            int beside = Math.min(Math.min(floors[at(dx - 1, dz)], floors[at(dx + 1, dz)]), Math.min(floors[at(dx, dz - 1)], floors[at(dx, dz + 1)]));
            out.low[i] = Math.clamp(beside, floor - STEP, floor - 1);
            if (flora.stand()[i] && bank <= BANK && water[i] == floor + 1) out.floor[i]++;
        }
        return out;
    }

    /** Blocks from a column to the nearest one whose ground reaches the water's surface. */
    private static double bank(int[] floors, int dx, int dz, int water) {
        double best = FAR;
        for (int q = -MARGIN; q <= MARGIN; q++) {
            for (int p = -MARGIN; p <= MARGIN; p++) {
                if (floors[at(dx + p, dz + q)] > water) best = Math.min(best, Math.hypot(p, q));
            }
        }
        return best;
    }

    /** Patches three to five blocks wide, about a twentieth of the bed. */
    boolean clay(int x, int z) {
        int i = Math.floorDiv(x, CLAY_CELL), j = Math.floorDiv(z, CLAY_CELL);
        for (int q = j - 1; q <= j + 1; q++) {
            for (int p = i - 1; p <= i + 1; p++) {
                if (chance(p, q, 1) > .7) continue;
                double far = Math.hypot(x - (p + chance(p, q, 2)) * CLAY_CELL, z - (q + chance(p, q, 3)) * CLAY_CELL);
                if (far < 1.5 + 1.1 * chance(p, q, 4) + .5 * noise.noise(x / 2.7, z / 2.7)) return true;
            }
        }
        return false;
    }

    private double chance(int x, int z, long salt) {
        return Noise.unit(Noise.hash(seed, x, z, salt));
    }
}
