package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Arrays;
import java.util.function.ToDoubleFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;

/**
 * A nature made of scales from 0 to 100: what it was born with, and what its life has made of that. Life takes a scale so far
 * and no further, and left alone it goes back to where it was born. The five personalities are marks among the scales: whatever
 * is a number by personality is, for one of these, mixed from the marks it stands between. Traits have no part in it: they are
 * what the body does. Never changed, only replaced.
 */
public final class Temperament {
    public enum Scale { AGGRESSION, COURAGE, COMPANIONSHIP, CURIOSITY, PLAY }
    public static final String TAG = "Temperament";
    /** Points life may take a scale to either side, and hours of its day after which half of that is gone again. */
    public static final double LIMIT = 30, HALF_LIFE_MINUTES = 180;
    /** How much nearer another personality has to be before it goes by that name. */
    private static final double KEEPS = 3;
    /** Points past its bounds up to which a word of the scales is kept. */
    private static final double HOLDS = 5;
    /** Points one may be born away from the mark of its personality. */
    private static final int BORN = 25;
    private static final int COUNT = Scale.values().length;
    private static final Personality[] MARKS = Personality.values();

    private final int[] birth;
    private final double[] life;
    /** Of each personality in it, in their order; one in all. */
    private final double[] shares = new double[MARKS.length];

    private Temperament(int[] birth, double[] life) {
        this.birth = birth;
        this.life = life;
        double total = 0;
        for (int i = 0; i < MARKS.length; i++) {
            double d = away(MARKS[i]);
            total += shares[i] = 1 / Math.max(1e-6, d * d * d * d);
        }
        for (int i = 0; i < shares.length; i++) shares[i] /= total;
    }

    /** Where a personality stands on the scales. */
    static double mark(Personality its, Scale scale) {
        return (switch (its) {
            //                            aggr cour comp curi play
            case BOLD -> new int[]{       55, 90, 50, 55, 60};
            case CALM -> new int[]{       15, 55, 65, 30, 35};
            case AGGRESSIVE -> new int[]{ 90, 70, 30, 35, 35};
            case CAUTIOUS -> new int[]{   25, 15, 60, 30, 15};
            case CURIOUS -> new int[]{    35, 50, 50, 90, 75};
        })[scale.ordinal()];
    }

    /** One born with this personality, and no two alike. */
    public static Temperament born(Personality its, RandomSource random) {
        for (int spread = BORN; ; spread--) {
            int[] birth = new int[COUNT];
            for (Scale s : Scale.values()) {
                double off = (random.nextDouble() + random.nextDouble() - 1) * spread;
                birth[s.ordinal()] = (int) Math.round(Math.clamp(mark(its, s) + off, 0, 100));
            }
            Temperament one = new Temperament(birth, new double[COUNT]);
            if (spread <= 0 || one.nearest() == its) return one;
        }
    }
    /** One that is exactly this, from 0 to 100 each: born so, with no life behind it, and time takes it nowhere else. */
    public static Temperament chosen(int aggression, int courage, int companionship, int curiosity, int play) {
        return checked(new int[]{aggression, courage, companionship, curiosity, play}, new double[COUNT]);
    }

    /** The same one with a single scale chosen: born so from now on, and nothing its life has made of that one is left. */
    public Temperament set(Scale scale, int value) {
        int[] born = birth.clone();
        double[] lived = life.clone();
        born[scale.ordinal()] = Math.clamp(value, 0, 100);
        lived[scale.ordinal()] = 0;
        return new Temperament(born, lived);
    }
    /** What lies between: {@code marks} are pairs, the places in rising order, each with what is there; flat past either end. */
    public static double ramp(double at, double... marks) {
        if (at <= marks[0]) return marks[1];
        for (int i = 2; i < marks.length; i += 2)
            if (at <= marks[i]) return marks[i - 1] + (marks[i + 1] - marks[i - 1]) * (at - marks[i - 2]) / (marks[i] - marks[i - 2]);
        return marks[marks.length - 1];
    }

    public int birth(Scale scale) { return birth[scale.ordinal()]; }
    public double now(Scale scale) { return Math.clamp(birth[scale.ordinal()] + life[scale.ordinal()], 0, 100); }

    /** Something that happened to it. The further life has taken a scale already, the less more of the same does. */
    public Temperament felt(Scale scale, double points) {
        double[] next = life.clone();
        int i = scale.ordinal();
        double room = next[i] * points > 0 ? 1 - Math.abs(next[i]) / LIMIT : 1;
        next[i] = Math.clamp(next[i] + points * room, -LIMIT, LIMIT);
        return new Temperament(birth, next);
    }
    /** Time goes by, and it is drawn back to what it was born as. */
    public Temperament settled(double minutes) {
        double[] next = life.clone();
        double kept = Math.pow(.5, minutes / HALF_LIFE_MINUTES);
        for (int i = 0; i < COUNT; i++) next[i] = Math.abs(next[i]) < .01 ? 0 : next[i] * kept;
        return new Temperament(birth, next);
    }

    private double away(Personality its) {
        double sum = 0;
        for (Scale s : Scale.values()) sum += Math.pow(now(s) - mark(its, s), 2);
        return Math.sqrt(sum);
    }
    Personality nearest() {
        Personality best = MARKS[0];
        for (Personality p : MARKS) if (away(p) < away(best)) best = p;
        return best;
    }
    /** The personality it goes by: the one it has already, until another is clearly nearer. */
    public Personality word(Personality already) {
        Personality near = nearest();
        return away(near) < away(already) - KEEPS ? near : already;
    }
    /** The word it is shown by, its personality being that; {@code already} is the one until now, null for one just met. */
    TemperWord shown(Personality its, TemperWord already) {
        for (TemperWord w : new TemperWord[]{TemperWord.PLAYFUL, TemperWord.PROTECTIVE, TemperWord.INDEPENDENT})
            if (told(w, w == already ? HOLDS : 0)) return w;
        return TemperWord.of(its);
    }
    private boolean told(TemperWord word, double slack) {
        return switch (word) {
            case PLAYFUL -> now(Scale.PLAY) >= 78 - slack && now(Scale.PLAY) >= now(Scale.CURIOSITY) - slack;
            case PROTECTIVE -> now(Scale.COMPANIONSHIP) >= 62 - slack && now(Scale.COURAGE) >= 62 - slack;
            case INDEPENDENT -> now(Scale.COMPANIONSHIP) <= 32 + slack && now(Scale.AGGRESSION) < 85 + slack;
            default -> false;
        };
    }
    /** A number the personalities have, for this one. */
    public double mix(ToDoubleFunction<Personality> number) {
        double sum = 0;
        for (int i = 0; i < MARKS.length; i++) sum += shares[i] * number.applyAsDouble(MARKS[i]);
        return sum;
    }
    /** Points it is over what the personalities it is mixed from would have on this scale. */
    public double over(Scale scale) { return now(scale) - mix(p -> mark(p, scale)); }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Birth", birth);
        ListTag list = new ListTag();
        for (double d : life) list.add(DoubleTag.valueOf(d));
        tag.put("Life", list);
        return tag;
    }
    static Temperament load(CompoundTag tag) {
        int[] birth = tag.getIntArray("Birth");
        ListTag list = tag.getList("Life", Tag.TAG_DOUBLE);
        double[] life = new double[COUNT];
        for (int i = 0; i < Math.min(COUNT, list.size()); i++) life[i] = list.getDouble(i);
        return checked(birth, life);
    }
    /** Whole points are enough for whoever only reads it. */
    String encode() {
        StringBuilder s = new StringBuilder();
        for (int b : birth) s.append(b).append(',');
        for (double d : life) s.append(Math.round(d)).append(',');
        return s.substring(0, s.length() - 1);
    }
    static Temperament decode(String text) {
        String[] parts = text.split(",");
        if (parts.length != 2 * COUNT) return null;
        try {
            int[] all = Arrays.stream(parts).mapToInt(Integer::parseInt).toArray();
            return checked(Arrays.copyOf(all, COUNT), Arrays.stream(all, COUNT, 2 * COUNT).asDoubleStream().toArray());
        } catch (NumberFormatException e) {
            return null;
        }
    }
    private static Temperament checked(int[] birth, double[] life) {
        if (birth.length != COUNT) return null;
        for (int i = 0; i < COUNT; i++) {
            if (!Double.isFinite(life[i])) return null;
            birth[i] = Math.clamp(birth[i], 0, 100);
            life[i] = Math.clamp(life[i], -LIMIT, LIMIT);
        }
        return new Temperament(birth, life);
    }

    @Override public boolean equals(Object other) { return other instanceof Temperament o && Arrays.equals(birth, o.birth) && Arrays.equals(life, o.life); }
    @Override public int hashCode() { return 31 * Arrays.hashCode(birth) + Arrays.hashCode(life); }
    @Override public String toString() { return encode(); }
}
