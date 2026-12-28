package dev.zsskayr.merlins_inferno.client.nest;

import java.util.Arrays;

/** Small coloured faces of no texture, gathered before they are drawn: solid ones lit by the world, bright ones, and mere light. */
final class Bits {
    /** What a face is drawn with. */
    static final int SOLID = 0, BRIGHT = 1, LIGHT = 2;
    /** To a face: four corners of place and colour, its normal, and which of those it is. */
    static final int SIZE = 28;
    float[] all = new float[SIZE * 1024];
    int length;

    void clear() { length = 0; }
    int faces() { return length / SIZE; }

    /** A face, turned so that its corners go round as seen from where {@code out} points. */
    void face(int kind, double[] out, double[] a, double[] b, double[] c, double[] d, double[] ka, double[] kb, double[] kc, double[] kd) {
        double[] n = Turn.cross(Turn.minus(b, a), Turn.minus(d, a));
        double l = Math.sqrt(Turn.dot(n, n));
        if (l < 1e-9) return;
        if (all.length < length + SIZE) all = Arrays.copyOf(all, all.length * 2);
        boolean back = Turn.dot(n, out) < 0;
        corner(a, ka);
        corner(back ? d : b, back ? kd : kb);
        corner(c, kc);
        corner(back ? b : d, back ? kb : kd);
        double s = back ? -1 / l : 1 / l;
        for (int i = 0; i < 3; i++) all[length++] = (float) (n[i] * s);
        all[length++] = kind;
    }
    void face(int kind, double[] out, double[] a, double[] b, double[] c, double[] d, double[] colour) { face(kind, out, a, b, c, d, colour, colour, colour, colour); }
    private void corner(double[] p, double[] k) {
        for (int i = 0; i < 3; i++) all[length++] = (float) p[i];
        for (int i = 0; i < 3; i++) all[length++] = (float) Math.clamp(k[i], 0, 1);
    }

    private static final int[][] ROUND = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    static final double[] UP = {0, 1, 0};

    /** A bar from a point along a way, thinner to its end. */
    void bar(int kind, double[] p, double[] way, double length, double wide, double end, double[] from, double[] to) {
        double[] x = Turn.unit(Turn.cross(way, Math.abs(way[1]) > .9 ? new double[]{1, 0, .2} : UP)), y = Turn.cross(way, x), e = Turn.along(p, way, length);
        double[][] a = new double[4][], z = new double[4][];
        for (int i = 0; i < 4; i++) {
            a[i] = Turn.along(Turn.along(p, x, ROUND[i][0] * wide / 2), y, ROUND[i][1] * wide / 2);
            z[i] = Turn.along(Turn.along(e, x, ROUND[i][0] * end / 2), y, ROUND[i][1] * end / 2);
        }
        double[][] outs = {Turn.times(y, -1), x, y, Turn.times(x, -1)};
        for (int i = 0; i < 4; i++) face(kind, outs[i], a[i], a[(i + 1) % 4], z[(i + 1) % 4], z[i], from, from, to, to);
        face(kind, way, z[0], z[1], z[2], z[3], to);
    }
    /** A thin leaf of something, narrower or wider to its end. */
    void slab(double[] p, double[] way, double[] side, double length, double wide, double end, double thick, double[] from, double[] to) {
        double[] up = Turn.cross(side, way), e = Turn.along(p, way, length);
        double[][] q = new double[8][];
        for (int i = 0; i < 8; i++) q[i] = Turn.along(Turn.along(i < 4 ? p : e, side, ((i & 1) == 0 ? -1 : 1) * (i < 4 ? wide : end) / 2), up, ((i & 2) == 0 ? -1 : 1) * thick / 2);
        face(SOLID, up, q[2], q[3], q[7], q[6], from, from, to, to);
        face(SOLID, Turn.times(up, -1), q[0], q[1], q[5], q[4], from, from, to, to);
        face(SOLID, side, q[1], q[3], q[7], q[5], from, from, to, to);
        face(SOLID, Turn.times(side, -1), q[0], q[2], q[6], q[4], from, from, to, to);
        face(SOLID, way, q[4], q[5], q[7], q[6], to);
    }
    /** A box about a point. */
    void cube(int kind, double[] p, double wide, double high, double[] colour) {
        for (int axis = 0; axis < 3; axis++) for (int s = -1; s <= 1; s += 2) {
            double[] n = new double[3];
            n[axis] = s;
            double[][] c = new double[4][];
            for (int i = 0; i < 4; i++) {
                double[] v = {0, 0, 0};
                v[axis] = s;
                v[(axis + 1) % 3] = ROUND[i][0];
                v[(axis + 2) % 3] = ROUND[i][1];
                c[i] = new double[]{p[0] + v[0] * wide / 2, p[1] + v[1] * high / 2, p[2] + v[2] * wide / 2};
            }
            face(kind, n, c[0], c[1], c[2], c[3], colour);
        }
    }
    void cube(int kind, double[] p, double wide, double[] colour) { cube(kind, p, wide, wide, colour); }
    /** A petal, or a leaf no larger than one. */
    void flake(double[] p, double a, double b, double wide, double[] colour) {
        double[] x = {Math.cos(a) * wide, Math.sin(b) * wide * .6, Math.sin(a) * wide}, z = {-Math.sin(a) * wide, Math.cos(b) * wide * .6, Math.cos(a) * wide};
        double[][] c = new double[4][];
        for (int i = 0; i < 4; i++) c[i] = Turn.along(Turn.along(p, x, ROUND[i][0]), z, ROUND[i][1] * .7);
        face(SOLID, UP, c[0], c[1], c[2], c[3], colour);
    }
}
