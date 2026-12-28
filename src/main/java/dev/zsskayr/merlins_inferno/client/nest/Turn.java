package dev.zsskayr.merlins_inferno.client.nest;

/** Turns as nine numbers, by rows, and what is done with them and with places. */
final class Turn {
    static final double ROUND = 2 * Math.PI;
    static final double[] NONE = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    private Turn() {}

    static double[] about(double x, double y, double z, double angle) {
        double k = Math.sin(angle / 2), w = Math.cos(angle / 2);
        return of(x * k, y * k, z * k, w);
    }
    static double[] about(double[] axis, double angle) { return about(axis[0], axis[1], axis[2], angle); }
    private static double[] of(double x, double y, double z, double w) {
        return new double[]{1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w),
                2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
    }
    static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
        return o;
    }
    static double[] on(double[] m, double... v) {
        return new double[]{m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
    }
    /** The shortest way from one to the other. */
    static double[] between(double[] a, double[] b, double t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        var from = quat(a);
        var q = from.slerp(quat(b), t);
        return of(q.x, q.y, q.z, q.w);
    }
    private static org.joml.Quaterniond quat(double[] m) {
        return new org.joml.Quaterniond().setFromNormalized(new org.joml.Matrix3d(m[0], m[3], m[6], m[1], m[4], m[7], m[2], m[5], m[8]));
    }
    static double[] plus(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    static double[] minus(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    static double[] times(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }
    static double[] along(double[] p, double[] way, double k) { return new double[]{p[0] + way[0] * k, p[1] + way[1] * k, p[2] + way[2] * k}; }
    static double[] mix(double[] a, double[] b, double t) { return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }
    static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] unit(double... a) { return times(a, 1 / Math.sqrt(dot(a, a))); }
    /** So far out from the middle that way, in radians from south to east, at that height. */
    static double[] polar(double a, double far, double y) { return new double[]{Math.sin(a) * far, y, Math.cos(a) * far}; }
    static double lerp(double a, double b, double t) { return a + (b - a) * t; }
}
