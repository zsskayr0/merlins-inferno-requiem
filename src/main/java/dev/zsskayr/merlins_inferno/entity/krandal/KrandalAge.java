package dev.zsskayr.merlins_inferno.entity.krandal;

import net.minecraft.util.RandomSource;

/**
 * A Krandal's age and the size that comes of it, free of any entity. It grows for as long as it lives, less with every
 * day: fast when young, hardly at all when old, and no more once it has lived {@value #OLDEST} days, where it is
 * {@value #LONGEST} blocks from snout to fin. The model as drawn, {@value #DRAWN} blocks long, is one of about 200 days.
 */
public final class KrandalAge {
    public static final long DAY = 24_000;
    /** Blocks long: newly hatched, as the model is drawn, and at its longest. */
    public static final double HATCHED = 5, DRAWN = 14.45, LONGEST = 25;
    /** The days after which it grows no more. */
    public static final int OLDEST = 1000;
    /** How soon the growing slows: the higher, the more of it is done young. */
    private static final double SLOWING = 3;
    /** A wild one is never met younger than this. */
    public static final int YOUNGEST_MET = 15;

    /** What it is called at each age. It carries a rider and a saddle from {@link Stage#YOUNG} on. */
    public enum Stage {
        HATCHLING(0), JUVENILE(8), YOUNG(30), ADULT(120), ELDER(400), ANCIENT(800);

        public final int fromDay;
        Stage(int fromDay) { this.fromDay = fromDay; }
        public String translationKey() { return "krandal_age.merlins_inferno." + name().toLowerCase(java.util.Locale.ROOT); }
        public static Stage of(double days) {
            Stage stage = HATCHLING;
            for (Stage s : values()) if (days >= s.fromDay) stage = s;
            return stage;
        }
    }
    public static boolean rideable(double days) { return days >= Stage.YOUNG.fromDay; }

    // ---- what size is worth, the drawn model being 1. Bulk grows faster than length; pace hardly at all.
    public static double vigour(double scale) { return Math.pow(scale, 1.5); }
    public static double bite(double scale) { return Math.pow(scale, 1.25); }
    public static double breath(double scale) { return scale; }
    public static double pace(double scale) { return Math.pow(scale, .35); }

    /** A tamed one that is Friends or closer sheds a plate now and then: one tick in this many, thirty hours of its day on average. */
    public static final int SHED_EVERY = 30_000;
    /** Plates a tamed one leaves behind as it comes into a stage: it outgrows the old ones. None before it is Young. */
    public static int moult(Stage into) {
        return switch (into) {
            case HATCHLING, JUVENILE -> 0;
            case YOUNG -> 2;
            case ADULT -> 3;
            case ELDER -> 4;
            case ANCIENT -> 6;
        };
    }

    /** Days of growth in one Krandal Kibble. */
    public static final int KIBBLE_DAYS = 5;

    private KrandalAge() {}

    /** Blocks long at this age. */
    public static double length(double days) {
        double part = Math.clamp(days / OLDEST, 0, 1);
        return HATCHED + (LONGEST - HATCHED) * (1 - Math.exp(-SLOWING * part)) / (1 - Math.exp(-SLOWING));
    }
    /** The size to draw and to measure it at, the drawn model being 1. */
    public static double scale(long ticks) { return length(ticks / (double) DAY) / DRAWN; }
    /** The share of all its growing that is done. */
    public static double grown(long ticks) { return (length(ticks / (double) DAY) - HATCHED) / (LONGEST - HATCHED); }
    /** The age at which it is as long as the model is drawn: what one from before ages were kept is taken to be. */
    public static long drawnAge() {
        double share = (DRAWN - HATCHED) / (LONGEST - HATCHED) * (1 - Math.exp(-SLOWING));
        return Math.round(-Math.log(1 - share) / SLOWING * OLDEST * DAY);
    }
    /** The age of one met in the wild: most are young, a few are old, a very few are as old as they get. */
    public static long met(RandomSource random) {
        double roll = random.nextDouble();
        return Math.round((YOUNGEST_MET + (OLDEST - YOUNGEST_MET) * roll * roll * roll) * DAY);
    }
}
