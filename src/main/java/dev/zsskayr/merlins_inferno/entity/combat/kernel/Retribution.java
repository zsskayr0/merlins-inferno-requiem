package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * The answer to being struck outside a recovery. Blows landed while the body is recovering are free: that is the window
 * it left open. Blows traded at any other time add up, and at {@link #LIMIT} of them within {@link #SPAN} ticks the
 * next choice is a counter.
 */
public final class Retribution {
    public static final int LIMIT = 3, SPAN = 60;
    private final long[] strikes = new long[LIMIT];
    private int count;

    public void struck(long now, boolean recovering) {
        if (recovering) return;
        strikes[count % LIMIT] = now;
        count++;
    }

    public boolean owed(long now) {
        if (count < LIMIT) return false;
        for (long strike : strikes) if (now - strike > SPAN) return false;
        return true;
    }

    public void answered() {
        count = 0;
    }
}
