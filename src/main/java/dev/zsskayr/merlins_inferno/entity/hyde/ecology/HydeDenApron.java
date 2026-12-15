package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

/**
 * The skirt of ground a den grows into its surroundings, so the rock mass rises out of the terrain instead of sitting
 * on it. Around the den's footprint every column is raised towards the rock next to it, with a concave fall that reaches
 * the original ground at {@link #radius}: a talus at the foot of a wall, a gentle swell at the foot of a slope. The rise is
 * capped, softer on the side the den opens to, and broken by a little noise so the skirt never draws a clean contour.
 * Pure, so the profile is tested without a world; HydeDenPiece lays it with the ground's own blocks.
 */
public final class HydeDenApron {
    private HydeDenApron() {}

    /** Most the skirt lifts a column, in blocks; half of it on the open side. */
    public static final int MAX_RISE = 8;

    /** How far the skirt reaches past the footprint, from the den's longer side. */
    public static int radius(int longerSide) { return Math.max(5, Math.min(9, longerSide / 6)); }

    /**
     * How much one rock column {@code distance} blocks away lifts this column: {@code above} is how far that rock stands
     * over this column's ground. Zero at {@code radius + 1} and beyond.
     */
    public static double rise(int above, double distance, int radius, boolean front) {
        if (above <= 0 || distance > radius) return 0;
        double w = 1 - distance / (radius + 1);
        double cap = front ? MAX_RISE / 2.0 : MAX_RISE;
        return Math.min(cap, above * w * w);
    }

    /** Smooth noise in [-1, 1] over the plane, about {@code scale} blocks across. */
    public static double noise(int x, int z, long seed, double scale) {
        double fx = x / scale, fz = z / scale;
        int ix = (int) Math.floor(fx), iz = (int) Math.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = hash(ix, iz, seed), b = hash(ix + 1, iz, seed), c = hash(ix, iz + 1, seed), d = hash(ix + 1, iz + 1, seed);
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * tz;
    }

    private static double hash(int x, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 29)) * 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return ((h >>> 11) * 0x1.0p-53) * 2 - 1;
    }
}
