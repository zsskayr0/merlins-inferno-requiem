package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;

/**
 * The clock of a hatching, in seconds since the egg began to open, for the egg and the one inside alike: when the shell
 * opens, and when the hatchling lifts its head, calls, climbs out and stands before its keeper. After the drawing in
 * merlins_inferno_docs/docs/wyvern/hatching/v01.
 */
public final class EggBirth {
    /** All of it, and how long what is left of the egg lies there. */
    public static final double LONG = 18, GONE = 60;
    /** Between two knocks from inside, while it hatches. */
    public static final double KNOCKS = 1.05;
    /** Its steps to the rim, its leap over it, and how far that takes it. */
    public static final double STEPS = .55, LEAP = .62, OVER = .95;
    /** How high it lies over the floor of a Nest block, and how high the egg does. */
    public static final double BED = .21, RAISED = 1 - WyvernEggBlock.SUNK;
    private static final double HIGH = .40, EASES = .4;

    private EggBirth() {}

    /** When the shell begins to open, and when it is open. */
    public static double opens(WyvernSpecies species) {
        return switch (species) {
            case SOLSTICE, TEMPEST -> 3;
            case VERDANT -> 2.6;
            case BOREAL -> 4.4;
        };
    }
    public static double open(WyvernSpecies species) {
        return switch (species) {
            case SOLSTICE -> 7.6;
            case TEMPEST -> 7.4;
            case VERDANT -> 7.2;
            case BOREAL -> 6.6;
        };
    }
    public static double looks(WyvernSpecies species) {
        return switch (species) {
            case SOLSTICE -> open(species) - .8;
            case TEMPEST -> open(species) - .4;
            case VERDANT -> open(species) - 1.4;
            case BOREAL -> opens(species) + 1.1;
        };
    }
    public static double calls(WyvernSpecies species) { return looks(species) + 3; }
    public static double walks(WyvernSpecies species) { return looks(species) + 5.2; }
    /** When it stands still again, having walked on so long after its leap. Less than nothing: it never left its bed. */
    public static double rests(WyvernSpecies species, double onward) { return walks(species) + (onward < 0 ? 0 : STEPS + LEAP + onward); }
    /** How far from the middle of its egg it stops, at most. */
    public static double near(WyvernSpecies species) { return species == WyvernSpecies.BOREAL ? 1.5 : 1.8; }
    /** How long it walks on after the leap to come so far, at that pace. */
    public static double onward(double far, double pace) { return Math.max(.15, (far - OVER) / pace - STEPS); }
    /** How far through its leap it looks, 0 to 1 and back. */
    public static double leaping(WyvernSpecies species, double b, double onward) {
        double u = (b - walks(species) - STEPS) / LEAP;
        return onward < 0 || u <= 0 || u >= 1 ? 0 : ease(Math.min(1, Math.min(u * 5, (1 - u) * 5)));
    }

    /**
     * How far ahead of its feet the middle of it is as it lies curled, and how far to its right, in blocks at a scale of 1, and
     * how long its leg is. Measured on the models; a test holds them to it.
     */
    public static double[] lying(WyvernSpecies species, boolean female) {
        return switch (species) {
            case SOLSTICE -> female ? new double[]{-.377, -.141, 1.053} : new double[]{-.366, -.141, 1.050};
            case TEMPEST -> female ? new double[]{-.210, -.132, 1.012} : new double[]{-.192, -.113, 1.015};
            case VERDANT -> female ? new double[]{-.015, -.487, 1.095} : new double[]{.060, -.520, 1.090};
            case BOREAL -> female ? new double[]{-.251, -.175, 1.139} : new double[]{-.377, -.130, 1.133};
        };
    }

    /** How far it has come at that moment; its speed comes and goes just as its walk does. */
    public static double far(WyvernSpecies species, double b, double onward, double pace) {
        double u = b - walks(species);
        if (onward < 0 || u <= 0) return 0;
        double before = Math.min(u, STEPS), after = Math.max(0, u - STEPS - LEAP), fade = Math.max(0, after - onward);
        double ran = gathered(before) + Math.max(0, before - EASES), ground = Math.min(after, onward) + Math.min(fade, EASES) - gathered(fade);
        return pace * (ran + ground) + OVER * leapt(species, b);
    }
    /** How high it is then over the floor it was laid on: from its bed, over the rim, to ground so far above that floor. */
    public static double high(WyvernSpecies species, double b, double onward, double bed, double drop) {
        if (onward < 0) return bed;
        double l = leapt(species, b);
        return bed * (1 - l) + drop * l + 4 * HIGH * l * (1 - l);
    }
    private static double leapt(WyvernSpecies species, double b) { return Math.clamp((b - walks(species) - STEPS) / LEAP, 0, 1); }
    /** What a speed that comes smoothly has covered of the way it would have at once. */
    private static double gathered(double u) {
        u = Math.clamp(u, 0, EASES);
        return u * u * u / (EASES * EASES) - u * u * u * u / (2 * EASES * EASES * EASES);
    }
    public static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
    public static double span(double t, double from, double to) { return ease((t - from) / (to - from)); }
}
