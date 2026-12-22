package dev.zsskayr.merlins_inferno.entity.cinder;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

/**
 * The flight path of one strike, for the root to follow tick by tick. Pure geometry, so it is tested
 * without a world.
 *
 * <p>An <b>arch</b> leaves the lava steeply, passes through the bite point and plunges back in past
 * the prey; the body, following the head's path, only ever shows the arch between the two holes. A
 * <b>retract</b> rises to the bite point and pulls back down the same path, for prey with no lava
 * behind it and for strikes on land. The path is a centripetal Catmull-Rom spline (it never loops or
 * overshoots between its points), walked by arc length so speed is exactly what the profile says.
 */
public final class CinderLunge {
    private static final int SAMPLES = 24;
    private final double[] xs, ys, zs, arc;
    private final int count;
    private final double bite, end;
    private final boolean retract;
    private final double cruise;
    private double s, speed;
    private int hold;
    private boolean returning, done;

    private CinderLunge(double[][] controls, boolean retract, double cruise, double entrySpeed) {
        int segments = controls.length - 3;
        count = segments * SAMPLES + 1;
        xs = new double[count]; ys = new double[count]; zs = new double[count]; arc = new double[count];
        double biteArc = 0;
        int n = 0;
        for (int seg = 0; seg < segments; seg++) {
            for (int i = seg == 0 ? 0 : 1; i <= SAMPLES; i++) {
                double[] p = catmullRom(controls[seg], controls[seg + 1], controls[seg + 2], controls[seg + 3], (double)i / SAMPLES);
                xs[n] = p[0]; ys[n] = p[1]; zs[n] = p[2];
                if (n > 0) arc[n] = arc[n - 1] + Math.sqrt(sq(xs[n] - xs[n - 1]) + sq(ys[n] - ys[n - 1]) + sq(zs[n] - zs[n - 1]));
                n++;
            }
            if (seg == 0) biteArc = arc[n - 1];
        }
        this.bite = biteArc;
        this.end = arc[count - 1];
        this.retract = retract;
        this.cruise = cruise;
        this.speed = Math.max(.2, Math.min(cruise, entrySpeed));
    }

    /**
     * Out of the lava at {@code start}, through {@code bite} and back in at {@code exit}.
     * {@code dir} is the horizontal unit direction toward the prey.
     */
    public static CinderLunge arch(double[] start, double[] bite, double[] exit, double[] dir, double cruise, double entrySpeed) {
        double[] before = add(start, unit(dir[0], BREACH_RISE, dir[2]), -3);
        double[] after = add(exit, unit(dir[0], -PLUNGE_DROP, dir[2]), 3);
        return new CinderLunge(new double[][]{before, start, bite, exit, after}, false, cruise, entrySpeed);
    }

    /** Up to {@code bite} and back down the same path to {@code start}. */
    public static CinderLunge retract(double[] start, double[] bite, double[] dir, double rise, double cruise, double entrySpeed) {
        double[] before = add(start, unit(dir[0], rise, dir[2]), -3);
        double[] after = add(bite, dir, 3);
        return new CinderLunge(new double[][]{before, start, bite, after}, true, cruise, entrySpeed);
    }

    /** Advances one tick and returns where the root should be now. */
    public double[] step() {
        if (done) return point(s);
        if (!returning) {
            double cap = Math.abs(s - bite) < BITE_REACH ? Math.min(cruise, BITE_SPEED) : cruise;
            speed = speed < cap ? Math.min(cap, speed + STRIKE_ACCEL) : Math.max(cap, speed - STRIKE_ACCEL * 1.5);
            if (retract) {
                s = Math.min(bite, s + speed);
                if (s >= bite) { returning = true; speed = 0; hold = RETRACT_HOLD; }
            } else {
                s = Math.min(end, s + speed);
                if (s >= end) done = true;
            }
        } else if (hold > 0) {
            hold--;
        } else {
            speed = Math.min(RETRACT_SPEED, speed + RETRACT_ACCEL);
            s = Math.max(0, s - speed);
            if (s <= 0) done = true;
        }
        return point(s);
    }

    public boolean done() { return done; }
    public boolean returning() { return returning; }
    /** Jaws close while the head passes within reach of the bite point on the way out, and at full extension. */
    public boolean biting() { return returning ? hold > 0 : Math.abs(s - bite) <= BITE_REACH; }
    public double progress() { return s; }
    public double biteArc() { return bite; }
    public double length() { return retract ? bite : end; }

    /** Direction of the path at the current point, outward; a retracting head keeps facing out. */
    public double[] heading() {
        double[] a = point(Math.max(0, s - .25)), b = point(Math.min(end, s + .25));
        return unit(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
    }

    public double[] point(double at) {
        if (at <= 0) return new double[]{xs[0], ys[0], zs[0]};
        if (at >= end) return new double[]{xs[count - 1], ys[count - 1], zs[count - 1]};
        int lo = 0, hi = count - 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (arc[mid] <= at) lo = mid; else hi = mid;
        }
        double f = (at - arc[lo]) / Math.max(1e-9, arc[hi] - arc[lo]);
        return new double[]{xs[lo] + (xs[hi] - xs[lo]) * f, ys[lo] + (ys[hi] - ys[lo]) * f, zs[lo] + (zs[hi] - zs[lo]) * f};
    }

    /** Samples the path every {@code spacing} blocks, for clearance checks. */
    public double[][] samples(double spacing) {
        double length = length();
        int n = (int)Math.ceil(length / spacing);
        double[][] out = new double[n + 1][];
        for (int i = 0; i <= n; i++) out[i] = point(Math.min(length, i * spacing));
        return out;
    }

    // Maths.

    /** Centripetal Catmull-Rom between p1 and p2 (Barry and Goldman's pyramid). */
    private static double[] catmullRom(double[] p0, double[] p1, double[] p2, double[] p3, double u) {
        double t0 = 0, t1 = t0 + knot(p0, p1), t2 = t1 + knot(p1, p2), t3 = t2 + knot(p2, p3);
        double t = t1 + (t2 - t1) * u;
        double[] a1 = lerp(p0, p1, (t - t0) / (t1 - t0)), a2 = lerp(p1, p2, (t - t1) / (t2 - t1)), a3 = lerp(p2, p3, (t - t2) / (t3 - t2));
        double[] b1 = lerp(a1, a2, (t - t0) / (t2 - t0)), b2 = lerp(a2, a3, (t - t1) / (t3 - t1));
        return lerp(b1, b2, (t - t1) / (t2 - t1));
    }
    private static double knot(double[] a, double[] b) {
        return Math.max(1e-4, Math.sqrt(Math.sqrt(sq(b[0] - a[0]) + sq(b[1] - a[1]) + sq(b[2] - a[2]))));
    }
    private static double[] lerp(double[] a, double[] b, double f) {
        return new double[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }
    private static double[] add(double[] a, double[] d, double scale) {
        return new double[]{a[0] + d[0] * scale, a[1] + d[1] * scale, a[2] + d[2] * scale};
    }
    static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return l < 1e-9 ? new double[]{0, 0, 1} : new double[]{x / l, y / l, z / l};
    }
    private static double sq(double v) { return v * v; }
}
