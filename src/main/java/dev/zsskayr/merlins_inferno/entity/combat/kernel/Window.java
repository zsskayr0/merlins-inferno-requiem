package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * Ticks {@code from}..{@code to} of a move (both included) in which {@link #volume} hurts. {@code tellFrom} is the tick
 * its warning appears on the ground, or -1 for a blow that is read from the body alone.
 */
public record Window(int from, int to, Volume volume, Hit hit, int tellFrom) {
    public Window {
        if (to < from) throw new IllegalArgumentException("window ends before it starts");
    }

    public boolean open(int tick) {
        return tick >= from && tick <= to;
    }

    public boolean told(float tick) {
        return tellFrom >= 0 && tick >= tellFrom && tick <= to + 1;
    }
}
