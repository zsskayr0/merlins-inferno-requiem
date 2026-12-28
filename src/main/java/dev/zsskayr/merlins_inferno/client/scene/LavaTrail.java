package dev.zsskayr.merlins_inferno.client.scene;

/**
 * Where the parts of one body were when it was last seen, and what it does to the surface it swims at since then. It is seen a frame at a time, at any
 * moment between two ticks: how fast a part goes comes from the time between two looks at it, not from the tick.
 */
public final class LavaTrail {
    /** The parts of a Krandal that are looked at, and how large each is next to the whole. */
    public static final String[] POINTS = {"head", "neck", "body", "tail_02", "tail_04", "tail_06", "tail_08"};
    static final int BODY = 2;
    /** Blocks a second: up or down through the surface for a splash, along it for rings. */
    static final double BREAKS = 1.1, STIRS = .6;
    /** Ticks: two looks nearer than that tell nothing, farther apart than that they are of two swims; and from one splash of a part to its next. */
    private static final double SOON = .5, LATE = 4;
    private static final int GAP = 6;
    /** Ticks from one ring of a part to its next. */
    private static final int EACH = 3;

    static double share(int point) { return point == BODY ? 1.2 : point < BODY ? 1 : .6; }
    /** Head, body and the middle of the tail draw rings after them. */
    static boolean stirs(int point) { return point == 0 || point == BODY || point == 4; }

    /** What comes of it, where in the world. */
    public interface Does {
        void splash(double x, double z, double v, double size, double vx, double vz);
        void wake(double x, double z, double v, double size);
    }

    private double[][] was;
    private double time;
    private final int[] splashed = new int[POINTS.length];
    private int ticks, stirred;

    /** It is out of it, or not looked at. */
    public void forget() { was = null; }

    /**
     * Once a tick. {@code now}: each part in the world, or null for one it has not, as seen at {@code at}, in ticks. {@code scale}: how large it is.
     * {@code near}: whether all of it is worth drawing, or only the largest of it.
     */
    public void look(double[][] now, double at, double surface, double scale, boolean near, Does does) {
        ticks++;
        double dt = at - time;
        if (was != null && dt >= 0 && dt < SOON) return;
        double[][] old = was != null && dt > 0 && dt <= LATE ? was : null;
        was = now;
        time = at;
        if (old == null) return;
        boolean stirs = ticks - stirred >= EACH;
        if (stirs) stirred = ticks;
        for (int c = 0; c < now.length; c++) {
            double[] a = old[c], b = now[c];
            if (a == null || b == null) continue;
            double s = 20 / dt, vx = (b[0] - a[0]) * s, vy = (b[1] - a[1]) * s, vz = (b[2] - a[2]) * s, fast = Math.hypot(vx, vz), size = scale * share(c);
            if (a[1] < surface != b[1] < surface && Math.abs(vy) > BREAKS && ticks - splashed[c] >= GAP) {
                splashed[c] = ticks;
                double u = (surface - a[1]) / (b[1] - a[1]);
                does.splash(a[0] + (b[0] - a[0]) * u, a[2] + (b[2] - a[2]) * u, Math.abs(vy), size, vx, vz);
            }
            if (stirs && (near ? stirs(c) : c == BODY) && fast > STIRS && Math.abs(b[1] - surface) < scale * .75) does.wake(b[0], b[2], fast, size);
        }
    }
}
