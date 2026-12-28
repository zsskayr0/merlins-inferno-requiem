package dev.zsskayr.merlins_inferno.entity.hyde;

/**
 * How far a ridden Hyde is alight. The key held is the full charge, for as long as it is down. A click, which only a Bonded one
 * answers, leaves it burning low until the next click: slower than the charge, and far cheaper. Pure Java, no game state.
 */
public final class HydeFlame {
    public enum Burn { OFF, LOW, FULL }
    /** A press of up to so many ticks is a click. */
    public static final int CLICK = 5;
    private boolean kept;
    private int held;

    /** Whether it burns low by itself. */
    public boolean kept() { return kept; }

    /** Once a tick under a rider: what is asked of it now. A press while it burns low lifts it to the full charge, and a long one falls back. */
    public Burn tick(boolean key, boolean bonded) {
        if (!bonded) kept = false;
        if (key) {
            held++;
            return Burn.FULL;
        }
        if (bonded && held > 0 && held <= CLICK) kept = !kept;
        held = 0;
        return kept ? Burn.LOW : Burn.OFF;
    }

    /** Going by itself, or kept at its pace, it burns low for as long as that says so, and no click counts; the key held is the full charge still. */
    public Burn led(boolean key, boolean low, boolean bonded) {
        kept = low && bonded;
        held = 0;
        return key ? Burn.FULL : kept ? Burn.LOW : Burn.OFF;
    }
    /** Takes over how it burns already. */
    public void keep(boolean low) {
        kept = low;
        held = 0;
    }

    /**
     * Whether one that follows burns low with the one it follows: it catches when that burns low, and stays alight for as long as
     * that is alight at all. It gives its own breath for it, never its blood: it goes out at a fifth of its breath, and does not
     * catch again until it has half.
     */
    public static boolean kindles(boolean lit, Burn leader, int breath, int most) {
        return lit ? leader != Burn.OFF && breath * 5 > most : leader == Burn.LOW && breath * 2 > most;
    }
    /** How far behind it keeps then, in blocks, and the pace that keeps it there, a tick: faster the further it is off, up to its own most. */
    public static final double BEHIND = 12;
    public static double follows(double leader, double off, double most) { return Math.clamp(leader + (off - BEHIND) * .05, 0, most); }

    public void out() {
        kept = false;
        held = 0;
    }
}
