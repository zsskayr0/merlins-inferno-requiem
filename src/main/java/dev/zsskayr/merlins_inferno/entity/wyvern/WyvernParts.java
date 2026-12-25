package dev.zsskayr.merlins_inferno.entity.wyvern;

/** What a wyvern leaves behind, alive and dead, free of any entity. */
public final class WyvernParts {
    private WyvernParts() {}

    /** Days of growth in one Wyvern Kibble. */
    public static final int KIBBLE_DAYS = 5;
    /** A tamed one that is Friends or closer loses a scale now and then: one tick in this many, thirty hours of its day on average. */
    public static final int SHED_EVERY = 30_000;

    /** Scales a tamed one outgrows as it comes into a stage. */
    public static int moult(WyvernAge.Stage into) {
        return switch (into) {
            case HATCHLING -> 0;
            case JUVENILE -> 1;
            case ADOLESCENT, YOUNG_ADULT -> 2;
            case ADULT -> 3;
            case MATURE -> 4;
            case OLD -> 6;
            case VERY_OLD -> 8;
            case ANCIENT -> 10;
        };
    }
    /** Those of every stage past {@code from} up to {@code to}, by their ordinals. */
    public static int moults(int from, int to) {
        int scales = 0;
        for (int i = from + 1; i <= to; i++) scales += moult(WyvernAge.Stage.values()[i]);
        return scales;
    }
    /** How many times over its loot table is given, an adult's being once: by its hide more than by its length. */
    public static double shares(double days) { return Math.pow(WyvernAge.size(days), 1.5); }
}
