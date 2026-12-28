package dev.zsskayr.merlins_inferno.nest;

import java.util.Locale;

/** How large a nest is: across in blocks, the eggs it warms at once, and what it asks for besides its blocks. */
public enum NestSize {
    SMALL(.47, 9, 1, 1, false), MEDIUM(.73, 14, 2, 2, false), LARGE(1.05, 20, 3, 2, true);

    /** Of the size it was drawn at. */
    final double scale;
    public final int across, eggs, essences;
    public final boolean soul;

    NestSize(double scale, int across, int eggs, int essences, boolean soul) {
        this.scale = scale;
        this.across = across;
        this.eggs = eggs;
        this.essences = essences;
        this.soul = soul;
    }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    /** By number, or null. */
    public static NestSize of(int i) { return i < 0 || i >= values().length ? null : values()[i]; }
}
