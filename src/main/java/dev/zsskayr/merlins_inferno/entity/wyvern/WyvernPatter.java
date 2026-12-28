package dev.zsskayr.merlins_inferno.entity.wyvern;

/**
 * Keeps the feet and the wings of a young wyvern from running into a rattle: a juvenile at a run puts its feet down seven times a second, and beats its
 * wings half as fast again as a grown one. Those of the grown are heard one by one as they are.
 */
final class WyvernPatter {
    /** Fewest ticks from one footfall heard to the next of the same young one, of any of a brood, and from one beat of its wings to the next. */
    static final int STEP = 12, BROOD = 6, BEAT = 14;
    /** Blocks within which the others are heard along with it. */
    private static final double NEAR = 24;

    private static long stepped = Long.MIN_VALUE / 2;
    private static double sx, sz;
    private long step = Long.MIN_VALUE / 2, beat = Long.MIN_VALUE / 2;

    static boolean light(double days) { return days < WyvernAge.Stage.YOUNG_ADULT.fromDay; }

    /** Whether a footfall there and then is heard. */
    boolean steps(double days, long now, double x, double z) {
        if (!light(days)) return true;
        if (Math.abs(now - step) < STEP || Math.abs(now - stepped) < BROOD && Math.hypot(x - sx, z - sz) < NEAR) return false;
        step = stepped = now;
        sx = x;
        sz = z;
        return true;
    }
    boolean beats(double days, long now) {
        if (!light(days)) return true;
        if (Math.abs(now - beat) < BEAT) return false;
        beat = now;
        return true;
    }
}
