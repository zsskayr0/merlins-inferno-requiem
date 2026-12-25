package dev.zsskayr.merlins_inferno.entity.hyde;

/** How water bears a Hyde that runs over it alight, for as long as it runs. Heights in blocks, paces in blocks a tick. Pure Java, no game state. */
public final class HydeSkim {
    private HydeSkim() {}

    /** Any slower than this and it goes under. */
    public static final double SLOWEST = 6.0 / 20;
    /** It runs that much clear of the water, so that nothing takes it for being in it. */
    public static final double CLEAR = .01;
    /** How far the water may rise and fall from where it stood, as it does down a stream, for it to go with it. */
    public static final double UP = 1.1, DOWN = .6;

    /**
     * The height that it runs at, or not a number where the water does not bear it. It went {@code from} there {@code to} there
     * at that {@code pace}, over water whose top is at {@code top}, or not a number for none.
     * {@code stood}: something bore it before. {@code ground}: it is on solid ground now, be that dry or the bed.
     */
    public static double bears(double from, double to, double top, double pace, boolean stood, boolean ground) {
        double at = top + CLEAR;
        if (Double.isNaN(top) || pace < SLOWEST || from < at - UP || ground && to >= top) return Double.NaN;
        return to <= at + (stood ? DOWN : 0) ? at : Double.NaN;
    }
}
