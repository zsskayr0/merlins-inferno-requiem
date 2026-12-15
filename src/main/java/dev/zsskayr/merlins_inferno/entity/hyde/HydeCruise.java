package dev.zsskayr.merlins_inferno.entity.hyde;

/** Holds a pace for the rider, easing off to get its breath back. Stamina in points, as synced to the client. */
public final class HydeCruise {
    public enum Gait { WALK, TROT, RUN, SPRINT, CHARGE }
    private enum Mode { HOLD, EASE, HALT }
    /** Eases off here, goes back to pace at {@code RESUME_AT}; {@code CRITICAL} stops it outright. */
    public static final int EASE_AT = 40, RESUME_AT = 100, CRITICAL = 10;

    private final Gait chosen;
    private Mode mode = Mode.HOLD;

    public HydeCruise(Gait chosen) { this.chosen = chosen; }
    public Gait chosen() { return chosen; }

    /** The pace to ride this tick, or null to stand and recover. */
    public Gait tick(int stamina, boolean exhausted) {
        // Walk and trot recover on their own; a run costs nothing but gives nothing back either.
        boolean pushing = chosen.ordinal() >= Gait.RUN.ordinal();
        if (exhausted || stamina <= CRITICAL) mode = Mode.HALT;
        else if (mode == Mode.HALT && stamina >= EASE_AT) mode = Mode.EASE;
        else if (mode == Mode.HOLD && pushing && stamina <= EASE_AT) mode = Mode.EASE;
        if (mode == Mode.EASE && stamina >= RESUME_AT) mode = Mode.HOLD;
        return switch (mode) {
            case HOLD -> chosen;
            case EASE -> chosen == Gait.WALK ? Gait.WALK : Gait.TROT;
            case HALT -> null;
        };
    }
}
