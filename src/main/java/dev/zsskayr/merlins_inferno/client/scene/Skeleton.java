package dev.zsskayr.merlins_inferno.client.scene;

import java.util.Arrays;

/**
 * Joints that hang on each other, and the turns they are moved by. A turn is nine numbers by rows; a joint's own transform is a turn and
 * the three of its shift; a placed one is a 3x4 by rows. Lengths are the model's, 16 to a block.
 */
public abstract class Skeleton {
    private static final double D = Math.PI / 180;
    private static final double[] I3 = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    public String[] names;
    /** The one that each hangs on, which comes before it, or -1. */
    public int[] parent;
    public double[][] pivot;

    public abstract int bone(String name);
    public abstract boolean jointed(String name);

    public double[] turned(double[][] L, int bone) {
        double[] m = I3;
        for (int b = bone; b >= 0; b = parent[b]) m = mul(L[b], m);
        return m;
    }
    public double[][] bones(double[][] L) {
        double[][] m = new double[L.length][];
        for (int i = 0; i < L.length; i++) {
            double[] own = own(L, i);
            m[i] = parent[i] < 0 ? own : compose(m[parent[i]], own);
        }
        return m;
    }
    public double[] own(double[][] L, int i) {
        double[] l = L[i], p = pivot[i];
        return new double[]{l[0], l[1], l[2], p[0] + l[9] - l[0] * p[0] - l[1] * p[1] - l[2] * p[2],
                    l[3], l[4], l[5], p[1] + l[10] - l[3] * p[0] - l[4] * p[1] - l[5] * p[2],
                l[6], l[7], l[8], p[2] + l[11] - l[6] * p[0] - l[7] * p[1] - l[8] * p[2]};
    }
    /** Where a joint is with the body posed so. */
    public double[] joint(double[][] L, int bone) {
        double[] m = own(L, bone);
        for (int b = parent[bone]; b >= 0; b = parent[b]) m = compose(own(L, b), m);
        return at(m, pivot[bone][0], pivot[bone][1], pivot[bone][2]);
    }
    public void reach(double[][] L, int upper, int lower, int end, double[] goal) {
        double[] a = joint(L, upper), b = joint(L, lower), c = joint(L, end), up = minus(a, b), down = minus(c, b), n = cross(up, down);
        double one = Math.sqrt(dot(up, up)), two = Math.sqrt(dot(down, down)), flat = Math.sqrt(dot(n, n));
        if (flat < 1e-6) return;
        double[] way = minus(goal, a);
        double far = Math.clamp(Math.sqrt(dot(way, way)), Math.abs(one - two) * 1.05 + .01, (one + two) * .99);
        double open = Math.acos(Math.clamp((one * one + two * two - far * far) / (2 * one * two), -1, 1)) - Math.atan2(flat, dot(up, down));
        swing(L, lower, about(unit(n), open));
        double[] now = minus(joint(L, end), a), axis = cross(now, way);
        double s = Math.sqrt(dot(axis, axis));
        if (s > 1e-6) swing(L, upper, about(unit(axis), Math.atan2(s, dot(now, way))));
    }
    /** Turns a joint by a turn given in the model's space. */
    public void swing(double[][] L, int bone, double[] turn) {
        double[] over = turned(L, parent[bone]);
        L[bone] = local(mul(mul(mul(transpose(over), turn), over), L[bone]), L[bone][9], L[bone][10], L[bone][11]);
    }

    // ---- turns

    public static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
        return o;
    }
    public static double[] transpose(double[] a) { return new double[]{a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8]}; }
    /** Rz * Ry * Rx, in degrees. */
    public static double[] euler(double x, double y, double z) {
        double a = Math.sin(x * D), A = Math.cos(x * D), b = Math.sin(y * D), B = Math.cos(y * D), c = Math.sin(z * D), C = Math.cos(z * D);
        return new double[]{C * B, C * b * a - c * A, C * b * A + c * a, c * B, c * b * a + C * A, c * b * A - C * a, -b, B * a, B * A};
    }
    public static double[] toQ(double[] m) {
        double t = m[0] + m[4] + m[8], s;
        if (t > 0) {
            s = Math.sqrt(t + 1) * 2;
            return new double[]{(m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s, s / 4};
        }
        if (m[0] > m[4] && m[0] > m[8]) {
            s = Math.sqrt(1 + m[0] - m[4] - m[8]) * 2;
            return new double[]{s / 4, (m[1] + m[3]) / s, (m[2] + m[6]) / s, (m[7] - m[5]) / s};
        }
        if (m[4] > m[8]) {
            s = Math.sqrt(1 + m[4] - m[0] - m[8]) * 2;
            return new double[]{(m[1] + m[3]) / s, s / 4, (m[5] + m[7]) / s, (m[2] - m[6]) / s};
        }
        s = Math.sqrt(1 + m[8] - m[0] - m[4]) * 2;
        return new double[]{(m[2] + m[6]) / s, (m[5] + m[7]) / s, s / 4, (m[3] - m[1]) / s};
    }
    public static double[] fromQ(double[] q) {
        double x = q[0], y = q[1], z = q[2], w = q[3];
        return new double[]{1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 2 * (x * y + z * w), 1 - 2 * (x * x + z * z),
                2 * (y * z - x * w), 2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
    }
    public static double[] slerp(double[] A, double[] B, double t) {
        if (t <= 0) return A;
        if (t >= 1) return B;
        double[] a = toQ(A), b = toQ(B), o = new double[4];
        double d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3], sign = d < 0 ? -1 : 1;
        d *= sign;
        if (d > .99999) return B;
        double h = Math.acos(d), s = Math.sin(h), u = Math.sin((1 - t) * h) / s, v = Math.sin(t * h) / s * sign;
        for (int i = 0; i < 4; i++) o[i] = a[i] * u + b[i] * v;
        return fromQ(o);
    }
    public static double[] local(double[] turn, double x, double y, double z) {
        double[] o = Arrays.copyOf(turn, 12);
        o[9] = x;
        o[10] = y;
        o[11] = z;
        return o;
    }
    public static double[][] blend(double[][] a, double[][] b, double t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        double[][] o = new double[a.length][];
        for (int i = 0; i < o.length; i++) o[i] = local(slerp(a[i], b[i], t), a[i][9] + (b[i][9] - a[i][9]) * t,
                a[i][10] + (b[i][10] - a[i][10]) * t, a[i][11] + (b[i][11] - a[i][11]) * t);
        return o;
    }
    public static double[] about(double[] axis, double angle) {
        double k = Math.sin(angle / 2);
        return fromQ(new double[]{axis[0] * k, axis[1] * k, axis[2] * k, Math.cos(angle / 2)});
    }
    public static double[] apply(double[] m, double[] v) {
        return new double[]{m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
    }
    public static double[] minus(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    public static double[] compose(double[] a, double[] b) {
        double[] o = new double[12];
        for (int r = 0; r < 12; r += 4) {
            for (int c = 0; c < 4; c++) o[r + c] = a[r] * b[c] + a[r + 1] * b[4 + c] + a[r + 2] * b[8 + c];
            o[r + 3] += a[r + 3];
        }
        return o;
    }
    public static double[] at(double[] m, double x, double y, double z) {
        return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
    }
    public static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    public static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
    public static double[] unit(double[] a) {
        double l = Math.sqrt(dot(a, a));
        if (l == 0) l = 1;
        return new double[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
