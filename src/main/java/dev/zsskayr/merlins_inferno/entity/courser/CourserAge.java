package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import net.minecraft.util.RandomSource;

/**
 * A Courser's age and the size that comes of it, free of any entity. It is born a metre long and on its feet, and has done most of its
 * growing in 25 days; the old are still a little larger. Each stage has a body of its own, which is drawn at the size of the age itself.
 */
public final class CourserAge {
    public static final long DAY = 24_000;
    /** Blocks from nose to tail of the grown one that it is measured by. */
    public static final double LENGTH = 5.07;
    /** The days after which it changes no more, and the age up to which one is met in the wild. */
    public static final int OLDEST = 100;
    private static final int OLDEST_MET = 90;
    /** Days of growth in one Courser Kibble. */
    public static final int KIBBLE_DAYS = 2;

    /** It is ridden, and wears a saddle for one, from {@link Stage#YOUNG_ADULT} on, and the great one from {@link Stage#ADULT}. */
    public enum Stage {
        BABY(0, "baby"), CHILD(3, "child"), TEEN(8, "teen"), YOUNG_ADULT(15, "young"), ADULT(25, "adult"), SENIOR(60, "senior");

        public final int fromDay;
        /** What its body is called among the models. */
        public final String body;
        Stage(int fromDay, String body) {
            this.fromDay = fromDay;
            this.body = body;
        }
        public String translationKey() { return "courser_age.merlins_inferno." + name().toLowerCase(java.util.Locale.ROOT); }
        public static Stage of(double days) {
            Stage stage = BABY;
            for (Stage s : values()) if (days >= s.fromDay) stage = s;
            return stage;
        }
    }
    /** The size of its body at each of those days, the grown one's being 1. */
    private static final HydeAge.Curve SIZE = new HydeAge.Curve(new double[]{0, 3, 8, 15, 25, 60, OLDEST}, new double[]{.30, .43, .62, .82, 1, 1.07, 1.08});
    /** The size that each set of clips was drawn for: see {@link CourserClip#set}. */
    private static final double[] DRAWN = {1, 1, .30, .43, .62};

    private CourserAge() {}

    public static double scale(double days) { return SIZE.at(days); }
    public static double drawn(int set) { return DRAWN[set]; }
    public static boolean rideable(double days) { return days >= Stage.YOUNG_ADULT.fromDay; }
    public static boolean grown(double days) { return days >= Stage.ADULT.fromDay; }
    /** It still goes at its mother's side. */
    public static boolean small(double days) { return days < Stage.YOUNG_ADULT.fromDay; }

    // ---- what size is worth, the grown one being 1
    public static double vigour(double scale) { return Math.pow(scale, 1.5); }
    public static double force(double scale) { return Math.pow(scale, 1.25); }
    public static double breath(double scale) { return Math.pow(scale, .7); }
    /** The young are light on their feet: they keep up with a herd that takes its time. */
    public static double pace(double scale) { return Math.pow(scale, .45); }
    public static float voice(double scale) { return (float) Math.clamp(Math.pow(scale, -.45), .95, 1.7); }

    /** The share of all its growing that is done. */
    public static double progress(double days) { return Math.clamp((scale(days) - .30) / (1 - .30), 0, 1); }
    /** An age as clients are told it: hundredths of a day. */
    public static int told(long ticks) { return (int) Math.min(Integer.MAX_VALUE, ticks * 100 / DAY); }
    /** The age of a grown one met in the wild: most are in their prime, and few are old. */
    public static long met(RandomSource random) {
        double roll = random.nextDouble();
        return Math.round((Stage.ADULT.fromDay + (OLDEST_MET - Stage.ADULT.fromDay) * roll * roll) * DAY);
    }
    /** And of one of the young that go with a couple. */
    public static long young(RandomSource random) { return Math.round(random.nextDouble() * (Stage.YOUNG_ADULT.fromDay - .5) * DAY); }
}
