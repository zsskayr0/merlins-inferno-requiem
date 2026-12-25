package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** Small vector, quaternion (x, y, z, w) and easing helpers for the flight engine. Every result is a new array. */
public final class Vec {
    private Vec() {}
    public static final double TAU = Math.PI * 2;

    public static double[] of(double x, double y, double z) { return new double[]{x, y, z}; }
    public static double clamp(double x, double a, double b) { return Math.max(a, Math.min(b, x)); }
    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    public static double smooth(double x) { x = clamp(x, 0, 1); return x * x * (3 - 2 * x); }
    public static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    public static double len(double[] a) { return Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]); }
    public static double[] cross(double[] a, double[] b) {
        return of(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }
    /** {@code a + b * k} */
    public static double[] mad(double[] a, double[] b, double k) { return of(a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k); }
    public static double[] scale(double[] a, double k) { return of(a[0] * k, a[1] * k, a[2] * k); }
    public static double[] unit(double[] a) { double l = len(a); return scale(a, 1 / (l == 0 ? 1 : l)); }
    public static double[] mix(double[] a, double[] b, double t) {
        double[] out = new double[a.length];
        for (int i = 0; i < out.length; i++) out[i] = a[i] + (b[i] - a[i]) * t;
        return out;
    }

    public static double[] qmul(double[] a, double[] b) {
        return new double[]{a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }
    public static double[] qrot(double[] q, double[] v) {
        double[] t = scale(cross(q, v), 2);
        return mad(mad(v, t, q[3]), cross(q, t), 1);
    }
    public static double[] qaxis(double[] axis, double angle) {
        double s = Math.sin(angle / 2);
        return new double[]{axis[0] * s, axis[1] * s, axis[2] * s, Math.cos(angle / 2)};
    }
    public static double[] qunit(double[] q) {
        double n = Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]);
        return new double[]{q[0] / n, q[1] / n, q[2] / n, q[3] / n};
    }
    public static double[] slerp(double[] a, double[] b, double t) {
        double d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3], sign = d < 0 ? -1 : 1;
        d = Math.min(1, d * sign);
        double u = 1 - t, v = t;
        if (d < .9999) {
            double h = Math.acos(d), s = Math.sin(h);
            u = Math.sin((1 - t) * h) / s;
            v = Math.sin(t * h) / s;
        }
        v *= sign;
        return qunit(new double[]{a[0] * u + b[0] * v, a[1] * u + b[1] * v, a[2] * u + b[2] * v, a[3] * u + b[3] * v});
    }

    /** Yaw 0 looks at -Z and turns left as it grows; pitch is up. Radians. */
    public static double[] heading(double yaw, double pitch) {
        return of(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch));
    }
    /** A turn as a view has it: yaw, pitch and how far it leans to its right. */
    public static double[] view(double[] q) {
        double[] f = qrot(q, of(0, 0, -1)), r = qrot(q, of(1, 0, 0));
        double yaw = Math.hypot(f[0], f[2]) > 1e-4 ? yawOf(f) : 0;
        double[] flat = of(Math.cos(yaw), 0, -Math.sin(yaw));
        return of(yaw, Math.asin(clamp(f[1], -1, 1)), Math.atan2(dot(cross(flat, r), f), dot(flat, r)));
    }
    /** The turn of a view: {@link #view} the other way round. */
    public static double[] ofView(double yaw, double pitch, double lean) {
        return qmul(qmul(qaxis(of(0, 1, 0), yaw), qaxis(of(1, 0, 0), pitch)), qaxis(of(0, 0, 1), -lean));
    }
    /** The yaw a direction looks along. */
    public static double yawOf(double[] f) { return Math.atan2(-f[0], -f[2]); }
    public static double wrap(double radians) { return radians - TAU * Math.rint(radians / TAU); }

    /** Between the game's degrees (0 at +Z, turning right) and the engine's radians (0 at -Z, turning left). */
    public static double fromGameYaw(float degrees) { return wrap(Math.PI - Math.toRadians(degrees)); }
    public static float toGameYaw(double radians) { return (float) Math.toDegrees(wrap(Math.PI - radians)); }
}
