package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * A move's own time. It runs with the world's ticks but can be held (a paralysis, a debug pause): both sides know the
 * start and how long it has been held, so the drawn blow stays on the resolved one.
 */
public final class CombatClock {
    private long start;
    private int held;

    public void start(long now) {
        start = now;
        held = 0;
    }

    /** This tick does not count. */
    public void hold() {
        held++;
    }

    public long start() {
        return start;
    }

    public int held() {
        return held;
    }

    public int elapsed(long now) {
        return elapsed(now, start, held);
    }

    public static int elapsed(long now, long start, int held) {
        return (int) Math.max(0, now - start - held);
    }
}
