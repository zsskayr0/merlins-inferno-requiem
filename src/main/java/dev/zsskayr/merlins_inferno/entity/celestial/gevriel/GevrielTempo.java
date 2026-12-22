package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

/**
 * How much faster than authored Gevri'el's actions play. Every action tick (the handoff's numbers) is divided by it, and the
 * renderer plays the gesture clips this much faster, so the damage still lands on the drawn impact.
 */
public final class GevrielTempo {
    public static final float TEMPO = 1.5f;

    private GevrielTempo() {
    }

    /** An authored tick at the live tempo. */
    public static int at(int authored) {
        return Math.round(authored / TEMPO);
    }
}
