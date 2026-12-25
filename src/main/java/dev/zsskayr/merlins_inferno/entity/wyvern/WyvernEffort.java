package dev.zsskayr.merlins_inferno.entity.wyvern;

/** What the mount HUD's ribbons say of its fire and its charge: full as they begin, empty as they give out. Client only. */
final class WyvernEffort {
    /** The strike out of a dive, and the charge on foot from its first step, at their longest. In ticks. */
    static final int STRIKE_TICKS = 22, CHARGE_TICKS = 9 + 70;

    private int chargedAt = -1;
    private double lit;

    /** A clip or a gesture has begun. Off its feet the charge is one gesture, on them two clips in a row. */
    void began(String name, String before, int tick) {
        if (name.startsWith("charge_start") || name.equals("charge") && !before.startsWith("charge")) chargedAt = tick;
    }

    void lit(double stamina) { lit = stamina; }

    /** Of the breath it had as the fire was lit, over the {@code floor} at which it goes out. */
    float fire(double stamina, double floor) {
        lit = Math.max(lit, stamina);
        return lit <= floor ? 0 : (float) Math.clamp((stamina - floor) / (lit - floor), 0, 1);
    }

    float charge(String clip, int tick) {
        return clip.equals("charge_start") || clip.equals("charge") ? Math.max(0, left(tick - chargedAt, CHARGE_TICKS)) : -1;
    }

    static float strike(String gesture, int age) { return gesture.startsWith("strike_") ? left(age, STRIKE_TICKS) : -1; }

    /** Negative once it is over. */
    private static float left(int age, int length) { return age > length ? -1 : 1 - Math.max(0, age) / (float) length; }
}
