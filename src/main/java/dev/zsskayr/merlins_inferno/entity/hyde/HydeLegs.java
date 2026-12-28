package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.function.DoubleUnaryOperator;

/**
 * What finds its way over the ground can do with its legs, in blocks a tick: what it slows down to for a corner, and its run. {@code turn}: what it comes round by
 * in a tick at a pace, in radians, a little under what it could. {@code sheds}, {@code stops}: what it loses in a tick by easing off, and by letting itself stop.
 * {@code asked}: ticks from asking for something to the first of it. {@code leaps}: how wide a hole it clears in a bound, in blocks. {@code drop}: how deep it goes
 * down at once; one that a fall can hurt goes round what is deeper, or stops before it, and keeps off fire and lava.
 * Pure Java, no game state.
 */
public record HydeLegs(double trot, double run, DoubleUnaryOperator turn, double sheds, double stops, double asked, int leaps, double drop) {
    public static final HydeLegs HYDE = new HydeLegs(HydeLocomotion.WALK_SPEED, HydeLocomotion.RUN_SPEED, pace -> .09, .045, .07, 2.2, 4, 48);

    /** No fall hurts it. */
    public boolean sure() { return drop >= HYDE.drop; }

    /** The most it can go at on a bend with that radius, in blocks. */
    double round(double radius) {
        if (this == HYDE) return .09 * radius;
        double slow = 0, fast = 4;
        for (int i = 0; i < 14; i++) {
            double pace = (slow + fast) / 2;
            if (pace <= turn.applyAsDouble(pace) * radius) slow = pace;
            else fast = pace;
        }
        return slow;
    }
}
