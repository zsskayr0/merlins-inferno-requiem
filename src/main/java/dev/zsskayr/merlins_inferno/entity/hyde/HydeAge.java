package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial;
import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * The biology of a Hyde's age, free of any entity: stages, growth curves and what each age can do. Age is counted in
 * ticks of simulation (the animal was loaded and ticking), never in daylight, so a dimension without a sun, a night
 * slept through or a {@code /time set} change nothing. 24 000 ticks are one day of growth.
 *
 * <p>Stages are labels, not sizes. Every curve is a monotone cubic through the reference points, so size and
 * condition change a little every day and nothing jumps at a boundary.
 */
public final class HydeAge {
    private HydeAge() {}

    public static final long DAY = 24_000;
    /** The approved model is a 25-day adult: scale and attributes are exactly 1 there. */
    public static final long ADULT_AGE = 25 * DAY;
    /** Growth stops here; a Hyde Kibble past it would do nothing. */
    public static final long GROWTH_CAP = 90 * DAY;
    /** Older than this only counts days; nothing about the body changes. */
    public static final long MAX_AGE = 100_000 * DAY;

    /** A tamed one that is Friends or closer sheds a tuft now and then: one tick in this many, thirty hours of its day on average. */
    public static final int SHED_EVERY = 30_000;
    /** Tufts a tamed one leaves as it comes into a stage: the coat it outgrew. None while it is young. */
    public static int moult(Stage into) {
        return switch (into) {
            case BABY, CHILD, TEEN -> 0;
            case YOUNG_ADULT -> 2;
            case ADULT -> 3;
            case SENIOR -> 4;
        };
    }

    public enum Stage {
        BABY(0), CHILD(3), TEEN(8), YOUNG_ADULT(15), ADULT(25), SENIOR(60);

        public final int fromDay;
        Stage(int fromDay) { this.fromDay = fromDay; }
        public long fromTicks() { return fromDay * DAY; }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public String translationKey() { return "hyde_age.merlins_inferno." + id(); }
        public Stage next() { return this == SENIOR ? SENIOR : values()[ordinal() + 1]; }

        public static Stage of(long ticks) {
            Stage stage = BABY;
            for (Stage s : values()) if (ticks >= s.fromTicks()) stage = s;
            return stage;
        }
        public static Stage byId(String id) {
            for (Stage s : values()) if (s.id().equals(id) || s.name().equals(id)) return s;
            return null;
        }
    }

    // ---- capabilities. One threshold per ability, so a stage can be moved without hunting for checks.

    /** Not yet grown: can be challenged and tamed, keeps to its mother, does not hunt or breed. */
    public static boolean young(long ticks) { return ticks < Stage.YOUNG_ADULT.fromTicks(); }
    /** Carries a rider and a saddle. */
    public static boolean rideable(long ticks) { return ticks >= Stage.TEEN.fromTicks(); }
    /** Grown enough to bear armor. */
    public static boolean armorable(long ticks) { return ticks >= Stage.YOUNG_ADULT.fromTicks(); }
    /** Old enough to be taken from the wild: a baby stays with its mother. */
    public static boolean tameable(long ticks) { return young(ticks) && ticks >= Stage.CHILD.fromTicks(); }
    /** Stands its ground. A baby only runs. */
    public static boolean fights(long ticks) { return ticks >= Stage.CHILD.fromTicks(); }
    /** One of somebody's that is too small for a fight runs to them instead. */
    public static boolean hides(long ticks) { return ticks < Stage.TEEN.fromTicks(); }
    public static boolean climbs(long ticks) { return ticks >= Stage.CHILD.fromTicks(); }
    public static boolean glides(long ticks) { return ticks >= Stage.TEEN.fromTicks(); }
    /** Bursts of speed: the charge, and the dash used to catch up. */
    public static boolean charges(long ticks) { return ticks >= Stage.TEEN.fromTicks(); }

    // ---- curves, in days

    private static final Curve SCALE = new Curve(
            new double[]{0, 3, 8, 15, 25, 60, 90}, new double[]{.25, .38, .55, .78, 1, 1.08, 1.20});
    private static final Curve HEALTH = new Curve(
            new double[]{0, 3, 8, 15, 25, 60}, new double[]{.20, .35, .60, .85, 1, 1.25});
    /** Young adults are at their peak; seniors keep less in reserve. */
    private static final Curve STAMINA = new Curve(
            new double[]{0, 3, 8, 15, 25, 60}, new double[]{.25, .50, .80, 1.10, 1, .80});
    private static final Curve BITE = new Curve(
            new double[]{0, 3, 8, 15, 25}, new double[]{.15, .25, .50, .80, 1});
    /** Weight: a senior is the hardest to push around. */
    private static final Curve STEADINESS = new Curve(
            new double[]{0, 3, 8, 15, 25, 60}, new double[]{.25, .35, .55, .80, 1, 1.10});
    /** Short legs at first; from young adulthood on, no age is slower than another. */
    private static final Curve PACE = new Curve(
            new double[]{0, 3, 8, 15}, new double[]{.70, .82, .93, 1});
    /** How high a ridden bound goes, against an adult's. */
    private static final Curve BOUND = new Curve(
            new double[]{0, 3, 8, 15, 25}, new double[]{.35, .45, .70, .90, 1});

    // ---- the two sexes. Newborn they are alike; from two days to twenty the female falls a little behind, and stays so.

    /** What a grown female measures, the male being 1. */
    public static final double FEMALE = .90;
    /** How far apart the sexes are, 0 to 1. */
    private static double apart(double days) {
        double t = Math.clamp((Math.log(1 + days / 4) - Math.log(1.5)) / (Math.log(6) - Math.log(1.5)), 0, 1);
        return t * t * (3 - 2 * t);
    }
    public static double scale(long ticks, boolean female) { return scale(ticks) * (female ? 1 - (1 - FEMALE) * apart(days(ticks)) : 1); }

    /** How long its legs are for its size, a grown male's being 1: a stride is by that much longer. Read off the bodies its ages are drawn with. */
    private static final double[] AGES = {0, 3, 8, 15, 25, 60, 90};
    private static final Curve STRIDE = new Curve(AGES, new double[]{.981, 1.075, 1.124, 1.050, 1, .979, .944}),
            HER_STRIDE = new Curve(AGES, new double[]{.981, 1.077, 1.160, 1.112, 1.064, 1.046, 1.011});
    public static double stride(double days, boolean female) { return (female ? HER_STRIDE : STRIDE).at(days); }

    public static double days(long ticks) { return ticks / (double) DAY; }
    /** A male's size; see {@link #scale(long, boolean)}. */
    public static double scale(long ticks) { return SCALE.at(days(ticks)); }
    public static double health(long ticks) { return HEALTH.at(days(ticks)); }
    public static double stamina(long ticks) { return STAMINA.at(days(ticks)); }
    public static double bite(long ticks) { return BITE.at(days(ticks)); }
    public static double steadiness(long ticks) { return STEADINESS.at(days(ticks)); }
    public static double pace(long ticks) { return PACE.at(days(ticks)); }
    public static double bound(long ticks) { return BOUND.at(days(ticks)); }
    /** A step as tall as the legs, never less than an ordinary mob's, never more than the adult's block. */
    public static double step(long ticks) { return Math.max(.6, Math.min(1, scale(ticks))); }
    /** Reach of a bite or a ram, against the adult's: it follows the jaw, but a cub still has to touch what it bites. */
    public static double reach(long ticks) { return Math.max(.45, scale(ticks)); }
    /** Higher voice for a smaller body. */
    public static float voice(long ticks) { return (float) (1 + (1 - Math.min(1, scale(ticks))) * .8); }

    /** 0 at the start of the current stage, 1 at the next one; 1 for seniors. */
    public static double stageProgress(long ticks) {
        Stage stage = Stage.of(ticks);
        if (stage == Stage.SENIOR) return 1;
        long from = stage.fromTicks(), to = stage.next().fromTicks();
        return (ticks - from) / (double) (to - from);
    }

    /** Share of all the growth there is, birth to the cap. */
    public static double growthProgress(long ticks) {
        return Math.min(1, Math.max(0, ticks / (double) GROWTH_CAP));
    }

    public static long clamp(long ticks) { return Math.max(0, Math.min(MAX_AGE, ticks)); }

    // ---- wild ages

    /** A random age, in ticks, between two days. */
    public static long between(RandomSource random, double fromDay, double toDay) {
        return Math.round((fromDay + random.nextDouble() * (toDay - fromDay)) * DAY);
    }

    /**
     * How old a wild Hyde is when it appears, from its place in its group. Cubs are babies or children, a lone youngster
     * is a child or a teen, a pack's grown offspring is a young adult or a fresh adult, and the parents of a place are
     * adults, now and then old ones.
     */
    public static long wild(HydeSocial.Role role, RandomSource random) {
        return switch (role) {
            case CUB -> random.nextFloat() < .4F ? between(random, 0, 3) : between(random, 3, 8);
            case JUVENILE -> random.nextFloat() < .3F ? between(random, 5, 8) : between(random, 8, 15);
            case ADULT -> between(random, 15, 35);
            case MOTHER, MATE -> random.nextFloat() < .15F ? between(random, 60, 95) : between(random, 25, 60);
            case WANDERER -> random.nextFloat() < .06F ? between(random, 60, 80) : between(random, 15, 45);
        };
    }

    /**
     * Age for a save that never had one. A Hyde the old system called young keeps being young: a cub is a child, any
     * other youngster a teen, older the closer it was to growing up. Everything else is the reference adult, so a grown
     * Hyde keeps exactly its size and attributes.
     */
    public static long migrate(int oldYouthTicks, int oldMaturityTicks, HydeSocial.Role role) {
        if (oldYouthTicks <= 0) return ADULT_AGE;
        if (role == HydeSocial.Role.CUB) return 5 * DAY;
        double left = Math.min(1, oldYouthTicks / (double) Math.max(1, oldMaturityTicks));
        return Math.round((14 - 5 * left) * DAY);
    }

    /** Monotone cubic Hermite (PCHIP) through the points, flat at the last one and constant past both ends. */
    public static final class Curve {
        private final double[] x, y, m;

        public Curve(double[] x, double[] y) {
            this.x = x;
            this.y = y;
            int n = x.length;
            double[] d = new double[n - 1], h = new double[n - 1];
            for (int i = 0; i < n - 1; i++) {
                h[i] = x[i + 1] - x[i];
                d[i] = (y[i + 1] - y[i]) / h[i];
            }
            m = new double[n];
            m[0] = d[0];
            for (int i = 1; i < n - 1; i++) {
                if (d[i - 1] * d[i] <= 0) continue; // an extremum: the curve turns with a flat tangent
                double w1 = 2 * h[i] + h[i - 1], w2 = h[i] + 2 * h[i - 1];
                m[i] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i]);
            }
            m[n - 1] = 0; // it settles: no kink where the curve stops
        }

        public double at(double t) {
            if (t <= x[0]) return y[0];
            int last = x.length - 1;
            if (t >= x[last]) return y[last];
            int i = 0;
            while (t > x[i + 1]) i++;
            double h = x[i + 1] - x[i], s = (t - x[i]) / h, s2 = s * s, s3 = s2 * s;
            return (2 * s3 - 3 * s2 + 1) * y[i] + (s3 - 2 * s2 + s) * h * m[i]
                    + (-2 * s3 + 3 * s2) * y[i + 1] + (s3 - s2) * h * m[i + 1];
        }
    }
}
