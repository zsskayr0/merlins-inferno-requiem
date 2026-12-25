package dev.zsskayr.merlins_inferno.entity.creature.manners;

/**
 * What a creature says with its head. Each is a movement laid over whatever its body is doing, so any skeleton with a neck
 * and a head can make it: how far the head is given over to what it points at, and what it does about that direction.
 */
public enum Sign {
    /** It looks at something. */
    LOOK(2.2),
    /** It looks at something and nods at it twice: there, see. */
    SHOW(2.9),
    /** It tosses its head that way three times: come. */
    LEAD(3.3),
    /** It looks back at whoever is on its back. */
    RIDER(2.4),
    /** Its head to one side. */
    ASK(2.2),
    /** Neck up and jaws wide. */
    ROAR(2.4);

    /**
     * {@code toward}: how much of the way its head is turned to what it means, 0 to 1. The rest is in radians: raised over that
     * way, swept to its left, leant to a side, and how far its jaw hangs.
     */
    public record Pose(double toward, double pitch, double yaw, double roll, double jaw) {}
    public static final Pose NONE = new Pose(0, 0, 0, 0, 0);
    private static final Sign[] ALL = values();

    public final double seconds;
    Sign(double seconds) { this.seconds = seconds; }
    public static Sign of(int ordinal) { return ALL[Math.floorMod(ordinal, ALL.length)]; }

    public Pose at(double t) {
        if (t <= 0 || t >= seconds) return NONE;
        double on = smooth(t / .4) * smooth((seconds - t) / .5);
        return switch (this) {
            case LOOK -> new Pose(on, 0, 0, .1 * on, 0);
            case SHOW -> new Pose(on, -.34 * waves(t, .75, 1.35, 2), 0, 0, .12 * on);
            case LEAD -> {
                double toss = Math.abs(waves(t, .35, 2.4, 1.5)); // three arches
                yield new Pose(on * (.45 + .55 * toss), .3 * toss, 0, 0, .16 * toss);
            }
            case RIDER -> new Pose(on, .05 * on, 0, .16 * on, 0);
            case ASK -> new Pose(on, .06 * on, 0, .42 * on, 0);
            case ROAR -> {
                double open = smooth((t - .3) / .25) * smooth((seconds - .35 - t) / .4);
                yield new Pose(on, .42 * on, .3 * open * Math.sin((t - .3) * 3.4), 0, .72 * open);
            }
        };
    }
    /** So many whole swings between two moments, coming in and out softly. */
    private static double waves(double t, double from, double lasts, double times) {
        double k = (t - from) / lasts;
        return k <= 0 || k >= 1 ? 0 : Math.sin(k * times * 2 * Math.PI) * smooth(k * 5) * smooth((1 - k) * 5);
    }
    private static double smooth(double k) {
        k = Math.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
