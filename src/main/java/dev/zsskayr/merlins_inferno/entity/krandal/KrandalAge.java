package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import net.minecraft.util.RandomSource;

/**
 * A Krandal's age and the size that comes of it, free of any entity. It leaves the egg a tadpole and lives in the lava
 * until its arms are out. It grows for as long as it lives, less with every day: fast when young, hardly at all when old, and no more once it has lived {@value #OLDEST} days, where it is
 * {@value #LONGEST} blocks from snout to fin. The model as drawn, {@value #DRAWN} blocks long, is one of about 260 days.
 * The females stay a little smaller.
 */
public final class KrandalAge {
    public static final long DAY = 24_000;
    /** Blocks long: newly hatched, as the model is drawn, and at its longest. */
    public static final double HATCHED = 2, DRAWN = 14.45, LONGEST = 30;
    /** The days after which it grows no more. */
    public static final int OLDEST = 1000;
    /** How soon the growing slows: the higher, the more of it is done young. */
    private static final double SLOWING = 1.1168, EARLY = .85;
    /** What a grown female measures, the male being 1; newborn they are alike. */
    public static final double FEMALE = .90;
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
    /** Before its arms are out it does not leave the lava of its own accord. */
    public static boolean tadpole(double days) { return days < Stage.JUVENILE.fromDay; }
    public static boolean rideable(double days) { return days >= Stage.YOUNG.fromDay; }

    // ---- what size is worth, the drawn model being 1. Bulk grows faster than length; pace hardly at all.
    public static double vigour(double scale) { return Math.pow(scale, 1.5); }
    public static double bite(double scale) { return Math.pow(scale, 1.25); }
    public static double breath(double scale) { return scale; }
    public static double pace(double scale) { return Math.pow(scale, .35); }
    /** A smaller body sounds higher, the largest a little deeper than the drawn one. */
    public static float voice(double scale) { return (float) Math.clamp(Math.pow(scale, -.3), .85, 1.8); }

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

    /** Blocks long at this age, a male. */
    public static double length(double days) {
        double part = Math.pow(Math.clamp(days / OLDEST, 0, 1), EARLY);
        return HATCHED + (LONGEST - HATCHED) * (1 - Math.exp(-SLOWING * part)) / (1 - Math.exp(-SLOWING));
    }
    /** The size to draw and to measure it at, the drawn model being 1. */
    public static double scale(long ticks, boolean female) {
        double days = ticks / (double) DAY;
        return length(days) / DRAWN * (female ? 1 - (1 - FEMALE) * apart(days) : 1);
    }
    /** How far apart the sexes are, 0 to 1: from ten days to a hundred and sixty. */
    private static double apart(double days) {
        double t = Math.clamp((Math.log(1 + days / 8) - Math.log(2.25)) / (Math.log(21) - Math.log(2.25)), 0, 1);
        return t * t * (3 - 2 * t);
    }
    /** How long its legs are for its size, a grown male's being 1: a stride is by that much longer. Read off the bodies its ages are drawn with. */
    private static final double[] AGES = {0, 4, 8, 30, 120, 260, 400, 800, 1000};
    private static final HydeAge.Curve STRIDE = new HydeAge.Curve(AGES, new double[]{.824, .889, .920, .999, 1.001, 1, .986, .971, .968}),
            HER_STRIDE = new HydeAge.Curve(AGES, new double[]{.824, .889, .920, .996, .991, .989, .976, .962, .959});
    public static double stride(double days, boolean female) { return (female ? HER_STRIDE : STRIDE).at(days); }
    /** The share of all its growing that is done. */
    public static double grown(long ticks) { return (length(ticks / (double) DAY) - HATCHED) / (LONGEST - HATCHED); }
    /** The age at which it is as long as the model is drawn: what one from before ages were kept is taken to be. */
    public static long drawnAge() {
        double share = (DRAWN - HATCHED) / (LONGEST - HATCHED) * (1 - Math.exp(-SLOWING));
        return Math.round(Math.pow(-Math.log(1 - share) / SLOWING, 1 / EARLY) * OLDEST * DAY);
    }
    /** An age as clients are told it: hundredths of a day. */
    public static int told(long ticks) { return (int) Math.min(Integer.MAX_VALUE, ticks * 100 / DAY); }
    /** The age of one met in the wild: most are young, a few are old, a very few are as old as they get. */
    public static long met(RandomSource random) {
        double roll = random.nextDouble();
        return Math.round((YOUNGEST_MET + (OLDEST - YOUNGEST_MET) * roll * roll * roll) * DAY);
    }
}
