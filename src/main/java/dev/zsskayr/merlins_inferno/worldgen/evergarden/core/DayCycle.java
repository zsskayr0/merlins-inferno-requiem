package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

/**
 * The Evergarden's day runs from 6:00 to 20:00, a little longer than the vanilla one. A day is still 24000 ticks, so clocks, moon phases and sleeping
 * stay in step with the world outside; only what the sky shows is bent.
 */
public final class DayCycle {
    /** Of the 24000 ticks of a day, the sun is up for this many. */
    public static final int DAY_TICKS = 14000;

    private DayCycle() {
    }

    /** The day time the sky shows for a real day time: the first {@link #DAY_TICKS} ticks play the vanilla day, the rest the vanilla night. */
    public static long skyTime(long dayTime) {
        long day = Math.floorDiv(dayTime, 24000L), tick = Math.floorMod(dayTime, 24000L);
        long shown = tick < DAY_TICKS ? tick * 12000L / DAY_TICKS : 12000L + (tick - DAY_TICKS) * 12000L / (24000L - DAY_TICKS);
        return day * 24000L + shown;
    }
}
