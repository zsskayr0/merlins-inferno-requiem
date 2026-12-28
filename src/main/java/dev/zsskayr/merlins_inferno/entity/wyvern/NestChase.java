package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

/**
 * How those of a nest hunt one who runs off with an egg of theirs, free of the game: one keeps at the thief's heels, one bars the
 * way before them, the others ring them round, and only one at a time comes down on them, after a cry that gives it away.
 */
final class NestChase {
    enum Part { HEELS, HEADS, ROUND }
    /** Blocks behind them and over them, blocks before them and over them, and how wide and high the ring of the others is. */
    static final double BEHIND = 18, OVER = 12, BEFORE = 28, BARS = 7, WIDE = 30, HIGH = 20;
    /** Seconds from its cry until it comes down, from one coming down to the cry of the next, and those one has for it at most. */
    static final double CRIES = 1.2, GAP = 2.5, MOST = 9;
    /** Blocks a second under which they stand, and which way they went last still counts. */
    private static final double STANDS = 1.5;
    private static final int NOBODY = -1;

    private double[] was, way = of(0, 0, -1);
    private int strikes = NOBODY, last = NOBODY;
    private double since, next;
    private boolean cried;

    /** The part of the {@code i}th of them, by how long each is at it. */
    static Part part(int i) { return i == 0 ? Part.HEELS : i == 1 ? Part.HEADS : Part.ROUND; }

    /** Where they are now, {@code dt} seconds after the last time. */
    void moved(double[] at, double dt) {
        if (was != null && dt > 0) {
            double[] go = of(at[0] - was[0], 0, at[2] - was[2]);
            if (len(go) > STANDS * dt) way = unit(mad(scale(way, .5), unit(go), 1));
        }
        was = at.clone();
    }
    double[] way() { return way; }
    /** Where one with that part is to be; for the ring it is the middle of it. */
    double[] place(Part part, double[] who) {
        return switch (part) {
            case HEELS -> of(who[0] - way[0] * BEHIND, who[1] + OVER, who[2] - way[2] * BEHIND);
            case HEADS -> of(who[0] + way[0] * BEFORE, who[1] + BARS, who[2] + way[2] * BEFORE);
            case ROUND -> who;
        };
    }

    /** Whether it is this one's turn to come down on them, {@code all} of them being after them. It takes the turn when nobody has it. */
    boolean turn(int one, int all, double now) {
        if (strikes != NOBODY && now - since > MOST) done(now);
        if (strikes == NOBODY && now >= next + (one == last && all > 1 ? 2 : 0)) {
            strikes = one;
            since = now;
            cried = false;
        }
        return strikes == one;
    }
    /** It has only just cried out: they are to hear it first. */
    boolean cries(double now) { return now - since < CRIES; }
    /** Whether it has not cried out yet; asked once. */
    boolean cry() { return cried != (cried = true); }
    /** It has been down on them, or cannot any more. */
    void done(double now) {
        last = strikes;
        strikes = NOBODY;
        next = now + GAP;
    }
    void leaves(int one, double now) { if (strikes == one) done(now); }
}
