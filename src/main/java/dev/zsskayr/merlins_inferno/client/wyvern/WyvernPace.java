package dev.zsskayr.merlins_inferno.client.wyvern;

/**
 * The pace a wyvern was going at when its rider's hands left the keys for a menu. It goes on at it until they are back,
 * as in a cruise; the fast one only while there is breath to spare.
 */
public final class WyvernPace {
    /** Blocks a second from which a flight with no key held is more than a glide, and from which only driving it on keeps it up. */
    private static final double FLOWN = 32, DRIVEN = 64;
    /** The share of its breath the fast pace leaves alone. */
    private static final double SPARE = .25;

    private boolean ahead, fast;

    /** The hands are on the keys: what they ask for, and how fast it is flying, zero on its feet or hovering. */
    public void ridden(boolean ahead, boolean fast, boolean brake, double speed) {
        this.fast = !brake && (fast || speed > DRIVEN);
        this.ahead = !brake && (ahead || this.fast || speed > FLOWN);
    }
    /** The hands are off them. */
    public void left(double breath) { fast &= breath > SPARE; }
    public void end() { ahead = fast = false; }

    public boolean ahead() { return ahead; }
    public boolean fast() { return fast; }
}
