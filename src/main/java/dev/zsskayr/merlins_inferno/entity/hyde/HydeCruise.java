package dev.zsskayr.merlins_inferno.entity.hyde;

/**
 * Holds a pace for the rider and minds its breath: from anything faster it falls back to a run, which gives breath back, and
 * goes on at its pace once it has plenty. Only one that is spent stands to get its wind back. Breath as a share of all it holds.
 */
public final class HydeCruise {
    public enum Gait { WALK, TROT, RUN, SPRINT, CHARGE }
    private enum Mode { HOLD, EASE, HALT }
    /** Eases off here, goes back to pace at {@code RESUME_AT}; {@code CRITICAL} stops it outright, until {@code MOVES_AT}. */
    public static final double EASE_AT = .35, RESUME_AT = .75, CRITICAL = .05, MOVES_AT = .2;
    /** Under this it has been standing for breath, and only trots at first. */
    private static final double TROTS = .25;

    private final Gait chosen;
    private Mode mode = Mode.HOLD;
    private boolean lit;

    public HydeCruise(Gait chosen) { this.chosen = chosen; }
    public Gait chosen() { return lit && chosen.ordinal() < Gait.SPRINT.ordinal() ? Gait.SPRINT : chosen; }
    /** Its rider has it burn low, whatever it went at before: it does until it has to ease off, and again once it has its breath back. */
    public void lit(boolean lit) { this.lit = lit; }
    public boolean burns() { return lit && mode == Mode.HOLD; }

    /** The pace to ride this tick, or null to stand and recover. */
    public Gait tick(double breath, boolean exhausted) { return tick(breath, exhausted, false); }
    /** {@code crosses}: it is running over water, or about to. It catches its breath on the other side: easing off there, it would go under. */
    public Gait tick(double breath, boolean exhausted, boolean crosses) {
        Gait chosen = chosen();
        crosses &= lit;
        if (exhausted || !crosses && breath <= CRITICAL && chosen.ordinal() > Gait.TROT.ordinal()) mode = Mode.HALT;
        else if (mode == Mode.HALT && breath >= MOVES_AT) mode = Mode.EASE;
        else if (crosses && mode == Mode.EASE && breath > EASE_AT) mode = Mode.HOLD;
        else if (!crosses && mode == Mode.HOLD && chosen.ordinal() > Gait.RUN.ordinal() && breath <= EASE_AT) mode = Mode.EASE;
        if (mode == Mode.EASE && breath >= RESUME_AT) mode = Mode.HOLD;
        return switch (mode) {
            case HOLD -> chosen;
            case EASE -> slower(chosen, breath < TROTS ? Gait.TROT : Gait.RUN);
            case HALT -> null;
        };
    }
    private static Gait slower(Gait chosen, Gait most) { return chosen.ordinal() < most.ordinal() ? chosen : most; }
}
