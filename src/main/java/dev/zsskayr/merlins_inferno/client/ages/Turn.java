package dev.zsskayr.merlins_inferno.client.ages;

/**
 * The little of turning and placing that growing needs, on plain numbers: a turn is nine of them by rows, a bone's own
 * transform a turn and three more for its shift, a placed bone a 3x4 by rows. A bone turns as GeckoLib has it: Rz Ry Rx.
 */
public final class Turn {
    private Turn() {}

    static double clamp(double x, double a, double b) { return Math.max(a, Math.min(b, x)); }
    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    static double ease(double t) { t = clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double[] scale(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }
    static double[] mix(double[] a, double[] b, double t) { return new double[]{lerp(a[0], b[0], t), lerp(a[1], b[1], t), lerp(a[2], b[2], t)}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double length(double[] a) { return Math.sqrt(dot(a, a)); }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] unit(double[] a) { double l = length(a); return scale(a, 1 / (l == 0 ? 1 : l)); }

    static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        for (int r = 0; r < 9; r += 3) for (int c = 0; c < 3; c++) o[r + c] = a[r] * b[c] + a[r + 1] * b[3 + c] + a[r + 2] * b[6 + c];
        return o;
    }
    static double[] back(double[] a) { return new double[]{a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8]}; }
    /** From a bone's three angles, in radians. */
    public static double[] of(double x, double y, double z) {
        double a = Math.sin(x), A = Math.cos(x), b = Math.sin(y), B = Math.cos(y), c = Math.sin(z), C = Math.cos(z);
        return new double[]{C * B, C * b * a - c * A, C * b * A + c * a, c * B, c * b * a + C * A, c * b * A - C * a, -b, B * a, B * A};
    }
    /** Its angles again: of the two answers there are, the one nearer to what the bone had. */
    public static double[] angles(double[] m, double x, double y, double z) {
        double b = Math.asin(clamp(-m[6], -1, 1)), a = Math.atan2(m[7], m[8]), c = Math.atan2(m[3], m[0]);
        double[] one = {near(a, x), near(b, y), near(c, z)}, two = {near(a + Math.PI, x), near(Math.PI - b, y), near(c + Math.PI, z)};
        return far(two, x, y, z) < far(one, x, y, z) ? two : one;
    }
    private static double near(double v, double n) { return v + 2 * Math.PI * Math.round((n - v) / (2 * Math.PI)); }
    private static double far(double[] v, double x, double y, double z) { return Math.abs(v[0] - x) + Math.abs(v[1] - y) + Math.abs(v[2] - z); }

    static double[] toQ(double[] m) {
        double t = m[0] + m[4] + m[8], s;
        if (t > 0) { s = Math.sqrt(t + 1) * 2; return new double[]{(m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s, s / 4}; }
        if (m[0] > m[4] && m[0] > m[8]) { s = Math.sqrt(1 + m[0] - m[4] - m[8]) * 2; return new double[]{s / 4, (m[1] + m[3]) / s, (m[2] + m[6]) / s, (m[7] - m[5]) / s}; }
        if (m[4] > m[8]) { s = Math.sqrt(1 + m[4] - m[0] - m[8]) * 2; return new double[]{(m[1] + m[3]) / s, s / 4, (m[5] + m[7]) / s, (m[2] - m[6]) / s}; }
        s = Math.sqrt(1 + m[8] - m[0] - m[4]) * 2;
        return new double[]{(m[2] + m[6]) / s, (m[5] + m[7]) / s, s / 4, (m[3] - m[1]) / s};
    }
    static double[] fromQ(double x, double y, double z, double w) {
        return new double[]{1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
                2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
    }
    static double[] slerp(double[] from, double[] to, double t) {
        if (t <= 0) return from;
        if (t >= 1) return to;
        double[] a = toQ(from), b = toQ(to), o = new double[4];
        double d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3], u = 1 - t, v = t;
        if (d < 0) { for (int i = 0; i < 4; i++) b[i] = -b[i]; d = -d; }
        if (d <= .9999) { double h = Math.acos(d), s = Math.sin(h); u = Math.sin((1 - t) * h) / s; v = Math.sin(t * h) / s; }
        double l = 0;
        for (int i = 0; i < 4; i++) { o[i] = a[i] * u + b[i] * v; l += o[i] * o[i]; }
        l = Math.sqrt(l);
        return fromQ(o[0] / l, o[1] / l, o[2] / l, o[3] / l);
    }
    static double[] about(double[] axis, double angle) {
        double k = Math.sin(angle / 2);
        return fromQ(axis[0] * k, axis[1] * k, axis[2] * k, Math.cos(angle / 2));
    }
    /** The least turn that takes one way to another; null when they are the same. */
    static double[] swing(double[] a, double[] b) {
        double[] x = cross(a, b);
        double l = length(x);
        return l < 1e-9 ? null : about(scale(x, 1 / l), Math.atan2(l, dot(a, b)));
    }

    static double[] at(double[] m, double[] p) {
        return new double[]{m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3], m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7], m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]};
    }
    static double[] turnOf(double[] m) { return new double[]{m[0], m[1], m[2], m[4], m[5], m[6], m[8], m[9], m[10]}; }
    static double[] compose(double[] a, double[] b) {
        double[] o = new double[12];
        for (int r = 0; r < 12; r += 4) {
            for (int c = 0; c < 4; c++) o[r + c] = a[r] * b[c] + a[r + 1] * b[4 + c] + a[r + 2] * b[8 + c];
            o[r + 3] += a[r + 3];
        }
        return o;
    }
    /** A bone's own transform about its joint, placed. */
    static double[] own(double[] l, double[] p) {
        return new double[]{l[0], l[1], l[2], p[0] + l[9] - l[0] * p[0] - l[1] * p[1] - l[2] * p[2], l[3], l[4], l[5], p[1] + l[10] - l[3] * p[0] - l[4] * p[1] - l[5] * p[2],
                l[6], l[7], l[8], p[2] + l[11] - l[6] * p[0] - l[7] * p[1] - l[8] * p[2]};
    }
}
