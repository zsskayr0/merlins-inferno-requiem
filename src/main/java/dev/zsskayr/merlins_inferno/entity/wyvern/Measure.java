package dev.zsskayr.merlins_inferno.entity.wyvern;

import java.util.Locale;

/** Distances and times as a player reads them: never a number without its unit. */
public final class Measure {
    /** Blocks a second a wyvern goes at on its own, for how long a trip will take. */
    public static final double PACE = 50;
    private Measure() {}
    public static String distance(double blocks) {
        return blocks < 999.5 ? Math.round(blocks) + " m" : String.format(Locale.ROOT, blocks < 99_950 ? "%.1f km" : "%.0f km", blocks / 1000);
    }
    public static String time(double seconds) {
        long s = Math.round(seconds), m = Math.round(seconds / 60);
        return s < 60 ? s + " s" : m < 60 ? m + " min" : m / 60 + " h" + (m % 60 == 0 ? "" : " " + m % 60 + " min");
    }
    public static String told(double blocks, double seconds) { return distance(blocks) + " \u00b7 " + time(seconds); }
}
