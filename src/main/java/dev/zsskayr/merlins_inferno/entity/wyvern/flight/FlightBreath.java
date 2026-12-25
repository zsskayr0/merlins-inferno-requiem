package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/**
 * How a wyvern left to its own pace spends its breath: it flies on until it has less than a good reserve, then lets itself
 * glide, slow enough to get it back, and goes on once it has plenty. It never waits for the last of it, nor for all of it.
 */
public final class FlightBreath {
    public static final double LOW = .35, PLENTY = .75;
    private boolean easy;

    /** With the share of its breath it has now: whether it takes it easy. */
    public boolean eases(double share) { return easy = share < (easy ? PLENTY : LOW); }
}
