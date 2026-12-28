package dev.zsskayr.merlins_inferno.entity.wyvern;

import net.minecraft.util.RandomSource;

/**
 * A wyvern's age and what comes of it, free of any entity. It grows for as long as it lives, ever more slowly, and no more
 * once it has lived {@value #OLDEST} days. Everything here is a share of what the same animal is as an adult, so that every
 * kind grows alike; what its age does to its shape and its colours is the client's (WyvernShape).
 */
public final class WyvernAge {
    public static final long DAY = 24_000;
    /** The day it comes of age, where every measure is the adult's: also the age of one from before ages were kept. */
    public static final int ADULT = 50;
    /** The days after which it grows no more. */
    public static final int OLDEST = 1200;
    /** The oldest one that is met in the wild, for now: the old ones are to have places of their own. */
    private static final int OLDEST_MET = 240;

    /** What it is called at each age. */
    public enum Stage {
        HATCHLING(0), JUVENILE(5), ADOLESCENT(15), YOUNG_ADULT(30), ADULT(WyvernAge.ADULT), MATURE(120), OLD(300), VERY_OLD(600), ANCIENT(OLDEST);

        public final int fromDay;
        Stage(int fromDay) { this.fromDay = fromDay; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String translationKey() { return "wyvern_age.merlins_inferno." + id(); }
        public static Stage of(double days) {
            Stage stage = HATCHLING;
            for (Stage s : values()) if (days >= s.fromDay) stage = s;
            return stage;
        }
    }

    /** A measure given at the start of each stage: smooth in between, and never past either end of it. */
    public static final class Curve {
        /** Its own, for whoever asks for a curve before anything else of this class: the curves below are made with it. */
        private static double along(double days) { return Math.log(1 + Math.max(0, days) / 6); }
        private static final double[] AT = java.util.Arrays.stream(Stage.values()).mapToDouble(s -> along(s.fromDay)).toArray();
        private final double[] y, slope;
        public Curve(double... y) {
            if (y.length != AT.length) throw new IllegalArgumentException("one for each stage");
            this.y = y;
            slope = new double[y.length];
            for (int i = 1; i < y.length - 1; i++) {
                double a = (y[i] - y[i - 1]) / (AT[i] - AT[i - 1]), b = (y[i + 1] - y[i]) / (AT[i + 1] - AT[i]);
                slope[i] = a * b <= 0 ? 0 : 2 * a * b / (a + b);
            }
        }
        public double at(double days) {
            double x = along(days);
            int i = 0;
            while (i < y.length - 2 && x > AT[i + 1]) i++;
            double h = AT[i + 1] - AT[i], t = Math.clamp((x - AT[i]) / h, 0, 1), s = 1 - t;
            return (1 + 2 * t) * s * s * y[i] + t * s * s * h * slope[i] + t * t * (3 - 2 * t) * y[i + 1] - t * t * s * h * slope[i + 1];
        }
    }
    /** Days as growing counts them: many of the first, few of the last. */
    public static double along(double days) { return Curve.along(days); }
    public static double days(double along) { return 6 * (Math.exp(along) - 1); }
    /** How far it has come from one age to another, 0 to 1. */
    public static double between(double days, double from, double to) {
        double t = Math.clamp((along(days) - along(from)) / (along(to) - along(from)), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static final Curve
            SIZE = new Curve(.125, .31, .56, .75, 1, 1.24, 1.65, 1.97, 2.21),
            HEALTH = new Curve(.05, .16, .40, .68, 1, 1.35, 1.95, 2.45, 2.9),
            BITE = new Curve(.08, .22, .48, .74, 1, 1.2, 1.5, 1.75, 2),
            HIDE = new Curve(.15, .35, .62, .85, 1, 1.08, 1.18, 1.26, 1.33),
            BREATH = new Curve(.2, .3, .5, .75, 1, 1.12, 1.25, 1.36, 1.45),
            WINGS = new Curve(.7, .72, .8, .92, 1, 1.02, 1.04, 1.05, 1.06),
            TURN = new Curve(1.15, 1.15, 1.12, 1.06, 1, .97, .91, .87, .84),
            FLAME = new Curve(.3, .35, .55, .8, 1, 1.05, 1.1, 1.13, 1.15),
            VOICE = new Curve(1.75, 1.5, 1.24, 1.1, 1, .95, .87, .82, .78),
            LEGS = new Curve(1.07, 1.21, 1.1, 1.03, 1, .99, .96, .93, .91),
            BACK = new Curve(1.35, .95, .89, .94, 1, 1.06, 1.11, 1.14, 1.17),
            GOES = new Curve(.21, .55, .82, .92, 1, 1.12, 1.28, 1.4, 1.5);

    private WyvernAge() {}

    /** Snout to tail. */
    public static double size(double days) { return SIZE.at(days); }
    public static double health(double days) { return HEALTH.at(days); }
    /** All its blows, and what its breath strikes for. */
    public static double bite(double days) { return BITE.at(days); }
    /** Armour and toughness. */
    public static double hide(double days) { return HIDE.at(days); }
    /** The most breath it holds. */
    public static double stamina(double days) { return BREATH.at(days); }
    /** How fast it flies, and how hard it turns. */
    public static double wings(double days) { return WINGS.at(days); }
    public static double turn(double days) { return TURN.at(days); }
    /** How far its flame goes. */
    public static double flame(double days) { return FLAME.at(days); }
    public static double voice(double days) { return VOICE.at(days); }
    /** How fast it goes on its feet: a small one takes short steps, and more of them. */
    public static double goes(double days) { return GOES.at(days); }
    /** A stride of its, against an adult's drawn at its size: the young are long in the leg. */
    public static double legs(double days) { return LEGS.at(days); }
    /** How far its back is from its middle, against an adult's of its size: the old are deep in the body. */
    public static double back(double days) { return BACK.at(days); }
    /** How fast it breathes and beats its wings: the smaller, the faster. */
    public static double quick(double days) { return Math.clamp(Math.pow(size(days), -.4), .7, 1.9); }
    /** How grown its gait is: 0 a hatchling's, 1 a juvenile's, 2 an adult's. */
    public static double gait(double days) { return between(days, 1.5, 7) + between(days, 11, 30); }
    /** How far it stands and sleeps as an adult does, and no more as a hatchling. */
    public static double poise(double days) { return between(days, 2, 12); }
    /** What a blow moves: nothing moves a grown one. */
    public static double steady(double days) { return between(days, 3, 30); }

    // ---- what it can do

    /** Leaps and glides, before it can fly. */
    public static boolean leaps(double days) { return days >= Stage.JUVENILE.fromDay && !flies(days); }
    /** Flies, and carries whoever it belongs to. */
    public static boolean flies(double days) { return days >= Stage.ADOLESCENT.fromDay; }
    /** Charges, and strikes out of a dive. */
    public static boolean fights(double days) { return days >= Stage.YOUNG_ADULT.fromDay; }
    /** All that its kind can do: a breath held for as long as it has any, the bolt, the vanishing. */
    public static boolean grown(double days) { return days >= Stage.ADULT.fromDay; }
    /** How much is seen to lie on its back as its load. */
    public static int packs(double days) { return days >= Stage.OLD.fromDay ? 3 : days >= Stage.MATURE.fromDay ? 2 : grown(days) ? 1 : 0; }
    /** Ticks it can hold a breath for before it has to draw another. */
    public static int holds(double days) {
        return grown(days) ? Integer.MAX_VALUE : flies(days) ? (int) Math.round(30 + 50 * between(days, Stage.ADOLESCENT.fromDay, ADULT)) : 0;
    }

    /** The age of one met in the wild: grown, most of them not for long. The young come with the nests. */
    public static long met(RandomSource random) {
        double roll = random.nextDouble();
        return Math.round((ADULT + (OLDEST_MET - ADULT) * roll * roll * roll) * DAY);
    }
}
