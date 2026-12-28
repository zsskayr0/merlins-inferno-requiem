package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Arrays;
import java.util.UUID;
import net.minecraft.util.RandomSource;

/**
 * What a creature is made of beyond its traits: how much health, breath, strength and pace it was born with, and what is wrong
 * in its blood. Each has its places, two genes to a place, one from either parent. For the first four they add up, so good
 * parents have better young over generations and never all at once; a flaw only shows in one that has it from both sides.
 * They are seen in what it can do, and told only of one whose blood was read. Never changed, only replaced.
 */
public final class Genes {
    /** What adds up, and the most it comes to, to either side. */
    public enum Gift {
        HEALTH(CreatureStat.MAX_HEALTH, .15), BREATH(CreatureStat.MAX_STAMINA, .15), STRENGTH(CreatureStat.ATTACK_DAMAGE, .15), PACE(CreatureStat.SPRINT_SPEED, .06);
        final CreatureStat stat;
        final double most;
        Gift(CreatureStat stat, double most) {
            this.stat = stat;
            this.most = most;
        }
        /** The most it comes to, as a share of what its kind has. */
        public double most() { return most; }
    }
    /** What hides until both sides have it: weaker by a twentieth, or fewer young and further apart. */
    public enum Flaw {
        FRAIL(CreatureStat.MAX_HEALTH), BREATHLESS(CreatureStat.MAX_STAMINA), SPARSE(null);
        static final double COSTS = .05;
        final CreatureStat stat;
        Flaw(CreatureStat stat) { this.stat = stat; }
    }
    /** Places of each gift. */
    private static final int PLACES = 4;
    private static final int GIFTS = Gift.values().length * PLACES * 2, ALL = GIFTS + Flaw.values().length * 2;
    /** Of the genes in the wild: how many are any better than plain, as many being worse, and how many carry a flaw. */
    private static final double BETTER = .25, FLAWED = .12;
    /** How often one is not what the parent had. */
    static final double CHANGES = .01;

    /** By place, two and two; -1, 0 or 1 for a gift, 0 or 1 for a flaw. */
    private final byte[] of;

    private Genes(byte[] of) { this.of = of; }

    /** One nobody bred. */
    public static Genes wild(RandomSource random) {
        byte[] of = new byte[ALL];
        for (int i = 0; i < ALL; i++) of[i] = any(i, random);
        return new Genes(of);
    }
    private static byte any(int i, RandomSource random) {
        double at = random.nextDouble();
        return (byte) (i >= GIFTS ? at < FLAWED ? 1 : 0 : at < BETTER ? 1 : at < 2 * BETTER ? -1 : 0);
    }
    /** What one has that was there before any had genes: as much of the good as of the bad, so that it is what it always was. */
    public static Genes settled(UUID who) {
        RandomSource random = RandomSource.create(who.getMostSignificantBits() ^ who.getLeastSignificantBits());
        byte[] of = wild(random).of;
        for (Gift gift : Gift.values()) {
            int from = gift.ordinal() * PLACES * 2;
            for (int sum = sum(of, gift); sum != 0; sum = sum(of, gift)) {
                int i = from + random.nextInt(PLACES * 2), less = Integer.signum(sum);
                if (of[i] != -less) of[i] -= (byte) less;
            }
        }
        for (int i = GIFTS; i < ALL; i += 2) if (of[i] + of[i + 1] == 2) of[i] = 0;
        return new Genes(of);
    }
    /** One of each two from either parent. */
    static Genes young(Genes mother, Genes father, RandomSource random) {
        byte[] of = new byte[ALL];
        for (int i = 0; i < ALL; i++) of[i] = random.nextDouble() < CHANGES ? any(i, random) : (i % 2 == 0 ? mother : father).of[i / 2 * 2 + random.nextInt(2)];
        return new Genes(of);
    }

    private static int sum(byte[] of, Gift gift) {
        int sum = 0, from = gift.ordinal() * PLACES * 2;
        for (int i = from; i < from + PLACES * 2; i++) sum += of[i];
        return sum;
    }
    public boolean has(Flaw flaw) { return of[GIFTS + 2 * flaw.ordinal()] + of[GIFTS + 2 * flaw.ordinal() + 1] == 2; }
    /** It has that from one side only: nothing is seen of it, and its young may have it. */
    public boolean hides(Flaw flaw) { return of[GIFTS + 2 * flaw.ordinal()] + of[GIFTS + 2 * flaw.ordinal() + 1] == 1; }
    /** How much of the most there is of that gift it has, from -1 to 1. */
    public double share(Gift gift) { return sum(of, gift) / (double) (PLACES * 2); }
    /** What it makes of that stat, 1 being as its kind is. */
    public double factor(CreatureStat stat) {
        double factor = 1;
        for (Gift gift : Gift.values()) if (gift.stat == stat) factor += gift.most * sum(of, gift) / (PLACES * 2);
        for (Flaw flaw : Flaw.values()) if (flaw.stat == stat && has(flaw)) factor -= Flaw.COSTS;
        return factor;
    }

    public String encode() {
        StringBuilder s = new StringBuilder(ALL);
        for (byte b : of) s.append("-0+".charAt(b + 1));
        return s.toString();
    }
    /** Null when that is not one. */
    public static Genes decode(String text) {
        if (text == null || text.length() != ALL) return null;
        byte[] of = new byte[ALL];
        for (int i = 0; i < ALL; i++) {
            of[i] = (byte) ("-0+".indexOf(text.charAt(i)) - 1);
            if (of[i] < (i < GIFTS ? -1 : 0)) return null;
        }
        return new Genes(of);
    }

    @Override public boolean equals(Object other) { return other instanceof Genes it && Arrays.equals(of, it.of); }
    @Override public int hashCode() { return Arrays.hashCode(of); }
    @Override public String toString() { return encode(); }
}
