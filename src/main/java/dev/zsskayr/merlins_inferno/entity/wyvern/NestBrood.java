package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** The rules by which a wild nest goes on from one generation to the next, free of the game. */
public final class NestBrood {
    enum Role { HER, HIS, YOUNG }
    /** What one of them is in the nest, and in which bed. */
    record Place(Role role, int bed) {
        String written() { return role.name().toLowerCase(Locale.ROOT) + ":" + bed; }
        /** Null for what cannot be read. */
        static Place read(String text) {
            int at = text.indexOf(':');
            try {
                return new Place(Role.valueOf(text.substring(0, Math.max(0, at)).toUpperCase(Locale.ROOT)), Integer.parseInt(text.substring(at + 1)));
            } catch (IllegalArgumentException none) {
                return null;
            }
        }
        Place mate() { return new Place(role == Role.HER ? Role.HIS : Role.HER, bed); }
    }

    static final int MINUTE = 1200;
    /** What of a day's warmth an egg has there in a day: those of the wild take their time. */
    public static final double WARMTH = .25;
    /** Ticks from one egg that is laid there to the next, and those after which another pair takes a nest that stands empty. */
    static final long LAYS = 10 * WyvernAge.DAY, SETTLES = 20 * WyvernAge.DAY;
    /** A look a minute: one in so many of them somebody comes from elsewhere to stay, and to pass through. */
    static final int STAYS = 200, PASSES = 45;
    /** Minutes a place has to have been seen empty before it is held to be free. */
    static final int BARE = 3;

    private NestBrood() {}

    static Role seat(boolean female) { return female ? Role.HER : Role.HIS; }
    /** How many young there are at once in a nest of so many beds: a crowd of them is heavy on the game. */
    public static int most(int beds) { return Math.min(3, 1 + beds / 3); }

    /**
     * Where one that has come of age is to live: with one that was left alone, if they are no kin, or else in a bed nobody has;
     * null when it has to look elsewhere. {@code others}: with whom it cannot have young.
     */
    static Place takes(boolean female, int beds, Predicate<Place> free, Predicate<Place> kin) {
        Place empty = null;
        for (int i = 0; i < beds; i++) {
            Place one = new Place(seat(female), i);
            if (!free.test(one)) continue;
            if (free.test(one.mate())) empty = empty == null ? one : empty;
            else if (!kin.test(one.mate())) return one;
        }
        return empty;
    }

    private static final double[] TURNS = {0, .8, -.8, 1.5, -1.5, 2.3, -2.3, Math.PI};
    /** Where the {@code i}th of the young of a bed sleeps: before the two of them, and off the eggs. */
    public static double[] spot(NestPlan.Home home, List<double[]> eggs, int i) {
        double[] m = home.middle(), best = m;
        double most = -1e9;
        for (int k = 0; k < TURNS.length; k++) for (double far : new double[]{.5, .3, .7}) {
            double a = home.yaw() + TURNS[(k + 2 * i) % TURNS.length], r = home.wide() * far;
            double[] one = {m[0] - Math.sin(a) * r, m[1], m[2] - Math.cos(a) * r};
            double off = eggs.stream().mapToDouble(egg -> Math.hypot(egg[0] + .5 - one[0], egg[2] + .5 - one[2])).min().orElse(9);
            double beside = Math.min(Math.hypot(home.hers()[0] - one[0], home.hers()[2] - one[2]), Math.hypot(home.his()[0] - one[0], home.his()[2] - one[2]));
            double good = Math.min(off, 2) * 2 + Math.min(beside, 3) - .15 * k;
            if (good > most) {
                most = good;
                best = one;
            }
        }
        return best;
    }
}
