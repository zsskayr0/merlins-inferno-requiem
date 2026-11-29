package dev.zsskayr.merlins_inferno.worldgen.feature;

/** The per-block dice of {@link YmirTouchedProcessor}: pure, so the same block always rolls the same wherever it is asked. */
public final class YmirTouchedRoll {
    private YmirTouchedRoll() {
    }

    /** A uniform 32-bit value (0 to 2^32 - 1) for the block at this position in the world of this seed. */
    public static long roll(long seed, int x, int y, int z) {
        long h = seed ^ 0x59D1A7E3C0FFEE11L;
        h ^= x * 0x9E3779B97F4A7C15L;
        h = Long.rotateLeft(h, 27) * 0xBF58476D1CE4E5B9L;
        h ^= y * 0x94D049BB133111EBL;
        h = Long.rotateLeft(h, 31) * 0x9E3779B97F4A7C15L;
        h ^= z * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return h >>> 32;
    }
}
