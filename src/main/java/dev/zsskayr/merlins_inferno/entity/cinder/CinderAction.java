package dev.zsskayr.merlins_inferno.entity.cinder;

/**
 * Behavioural states. The body itself is procedural ({@link CinderBody}): a state only weights its
 * layers, so a change of state never swaps a pose. Order is the network id: append, never reorder.
 */
public enum CinderAction {
    SWIM(Kind.LOCOMOTION, 0, 8, Integer.MAX_VALUE),
    FAST(Kind.LOCOMOTION, 0, 8, Integer.MAX_VALUE),
    /** Breach: out of the lava in an arch, through the prey and back in (or back down its own hole). */
    LEAP(Kind.ATTACK, CinderTuning.LEAP_TIMEOUT, 0, CinderTuning.LEAP_WINDUP),
    /** Skimming breach at prey that is itself in the lava. */
    DASH(Kind.ATTACK, CinderTuning.DASH_TIMEOUT, 0, CinderTuning.DASH_WINDUP),
    HURT(Kind.REACTION, 14, 0, Integer.MAX_VALUE),
    /** Stranded: the front of the body rears into the cobra stance. */
    RISE(Kind.TRANSITION, 40, 0, Integer.MAX_VALUE),
    LAND_IDLE(Kind.LOCOMOTION, 0, 8, Integer.MAX_VALUE),
    LAND_ATTACK(Kind.ATTACK, CinderTuning.LAND_TIMEOUT, 0, CinderTuning.LAND_WINDUP),
    /** The cobra stance sagging as the body chills. */
    COOLING(Kind.LOCOMOTION, 0, 10, Integer.MAX_VALUE),
    DEATH(Kind.TERMINAL, 56, 0, Integer.MAX_VALUE);

    /** Priority rises down the list: a kind may only be cut short by a higher one. */
    public enum Kind { LOCOMOTION, TRANSITION, ATTACK, REACTION, TERMINAL }

    /** Length of a locked state (for attacks, a safety cap: they end with their path). */
    public final int ticks;
    public final Kind kind;
    /** Minimum time in a locomotion state before another locomotion swap. */
    public final int dwell;
    /** From this age on an attack is committed (launched) and a hit no longer staggers it. */
    public final int commit;

    CinderAction(Kind kind, int ticks, int dwell, int commit) {
        this.kind = kind; this.ticks = ticks; this.dwell = dwell; this.commit = commit;
    }

    public static CinderAction fromId(int id) { return values()[Math.max(0, Math.min(values().length - 1, id))]; }
    public static CinderAction fromName(String name, CinderAction fallback) {
        for (CinderAction action : values()) if (action.name().equals(name)) return action;
        return fallback;
    }
    public boolean attacking() { return kind == Kind.ATTACK; }
    public boolean locomotion() { return kind == Kind.LOCOMOTION; }
    /** Plays to completion unless something of higher priority cuts in. */
    public boolean locked() { return kind != Kind.LOCOMOTION; }
    public boolean committed(int age) { return attacking() && age >= commit; }
}
