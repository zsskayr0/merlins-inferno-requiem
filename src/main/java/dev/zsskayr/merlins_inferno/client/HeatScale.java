package dev.zsskayr.merlins_inferno.client;

/**
 * The Hell Forge's scale of heat, in degrees Celsius: 0 at its foot, 1 at its top. Nothing is worked below
 * {@link #WORKED}, so all of that is pressed together near the foot.
 *
 * @param high the heat at its top, a little above the most the fuel can give
 */
record HeatScale(int high) {
    static final int LOW = 200, WORKED = 800;
    /** The hottest any core of the mod burns: no need to show more, unless a fuel goes past it. */
    private static final int HOTTEST = 3500;
    private static final double PRESSED = .14;

    static HeatScale of(double fuelMost) {
        int most = (int) Math.ceil(fuelMost), over = (int) Math.ceil((fuelMost + 200) / 100) * 100;
        return new HeatScale(Math.max(WORKED + 200, Math.max(most, Math.min(HOTTEST, over))));
    }

    /** How high a heat stands; what is past either end stays at that end. */
    double at(double heat) {
        double v = Math.clamp(heat, LOW, high);
        return v < WORKED ? PRESSED * (v - LOW) / (WORKED - LOW) : PRESSED + (1 - PRESSED) * (v - WORKED) / (high - WORKED);
    }

    /** The heat that stands so high. */
    double heat(double share) {
        double s = Math.clamp(share, 0, 1);
        return s < PRESSED ? LOW + s / PRESSED * (WORKED - LOW) : WORKED + (s - PRESSED) / (1 - PRESSED) * (high - WORKED);
    }

    /** Degrees between two written marks; there are three small ones between. */
    int jump() { return high <= 2000 ? 200 : 400; }
}
