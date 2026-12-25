package dev.zsskayr.merlins_inferno.entity.wyvern;

/** Tells a real dive from a mere descent, so that the air screams once for each of them and for nothing else. */
final class Plunge {
    /** Blocks a second downwards, and how steep: the sine of some forty degrees. */
    static final double SINKING = 50, STEEP = .64, TUCKED = .55;
    /** Ticks it has to go on before it is heard, and ticks out of it before the next one can be. */
    static final int SURE = 2, REST = 80;
    private int down, out = REST;

    /** Once a tick; true when this is the moment to hear it. */
    boolean tick(double tuck, double falling, double speed) {
        if (tuck <= TUCKED || falling < SINKING || falling < speed * STEEP) {
            down = 0;
            out = Math.min(REST, out + 1);
            return false;
        }
        if (++down < SURE) return false;
        boolean heard = out >= REST;
        out = 0;
        return heard;
    }
}
