package dev.zsskayr.merlins_inferno.entity.courser;

/** What it does where it stands. */
public enum CourserMood {
    STAND, ALERT, GRAZE, DRINK, SIT, SLEEP, WAIT;

    private static final CourserMood[] ALL = values();
    public boolean lying() { return this == SIT || this == SLEEP; }
    public boolean feeding() { return this == GRAZE || this == DRINK; }
    public static CourserMood of(int ordinal) { return ALL[Math.clamp(ordinal, 0, ALL.length - 1)]; }
}
