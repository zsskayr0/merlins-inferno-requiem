package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.function.Predicate;

/**
 * A way out of a move into another, open on ticks {@code from}..{@code to} (both included) while {@link #when} holds.
 * Links are tried in the order they were declared; the first that fits is taken.
 *
 * @param structural part of the same blow (a charge and its recovery, the signature's sentences): it never counts
 *                   against the chain's length and is taken whatever the pressure
 */
public record Link(int from, int to, String target, boolean structural, Predicate<Context> when) {
    /**
     * @param situation the world as the body sees it this tick
     * @param hit       this move has struck someone
     * @param crashed   a charge was stopped short by the world
     * @param arrived   a charge has covered its distance
     * @param aborted   the move could not be carried out (a blocked dive, a lost mark)
     * @param redirects charges already chained into this one
     * @param roll      0 to 1, drawn once when the move began: the same answer for every link of it
     */
    public record Context(Situation situation, boolean hit, boolean crashed, boolean arrived, boolean aborted, int redirects,
                          double roll) {
    }

    public boolean open(int tick) {
        return tick >= from && tick <= to;
    }
}
