package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import java.util.ArrayList;
import java.util.List;

/** The sums the nests are grown with. {@link StrictMath} throughout: the same nest has to come out on every machine. */
final class Shapes {
    static final double PI = Math.PI, TURN = 2 * Math.PI;
    /** Towards the south, where a nest looks unless it is said otherwise. */
    static final double FRONT = PI / 2;

    private Shapes() {}

    static double sin(double a) { return StrictMath.sin(a); }
    static double cos(double a) { return StrictMath.cos(a); }
    static double atan2(double y, double x) { return StrictMath.atan2(y, x); }
    static double pow(double a, double b) { return StrictMath.pow(a, b); }
    static double hypot(double a, double b) { return Math.sqrt(a * a + b * b); }
    static double hypot(double a, double b, double c) { return Math.sqrt(a * a + b * b + c * c); }
    static int floor(double v) { return (int) Math.floor(v); }
    static int round(double v) { return (int) Math.floor(v + .5); }
    static double hold(double v, double low, double high) { return Math.max(low, Math.min(high, v)); }
    static double mix(double a, double b, double t) { return a + (b - a) * t; }
    static double smooth(double t) { t = hold(t, 0, 1); return t * t * (3 - 2 * t); }
    /** How far apart two directions are, 0 to half a turn. */
    static double apart(double a, double b) { return Math.abs(((a - b + PI) % TURN + TURN) % TURN - PI); }
    /** Round in a box: 1 on the skin of a hall that wide and that high. */
    static double arch(double side, double up) { return pow(pow(side, 2.4) + pow(up, 2.4), 1 / 2.4); }

    static double hash(int x, int y, int z, int seed) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647 + seed * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
    }

    /** Slow waves through space, -1 to 1. */
    record Waves(int seed) {
        double at(double x, double y, double z) {
            int i = floor(x), j = floor(y), k = floor(z);
            double u = smooth(x - i), v = smooth(y - j), w = smooth(z - k);
            double near = mix(mix(hash(i, j, k, seed), hash(i + 1, j, k, seed), u), mix(hash(i, j + 1, k, seed), hash(i + 1, j + 1, k, seed), u), v);
            double far = mix(mix(hash(i, j, k + 1, seed), hash(i + 1, j, k + 1, seed), u), mix(hash(i, j + 1, k + 1, seed), hash(i + 1, j + 1, k + 1, seed), u), v);
            return 2 * mix(near, far, w) - 1;
        }
    }

    /** Broken ground: which piece somebody stands on, and how far it is to its edge. */
    record Pieces(int seed, double size) {
        record Piece(double id, double edge) {}
        Piece at(double x, double z) {
            x /= size; z /= size;
            int i = floor(x), k = floor(z);
            double first = 9, second = 9, id = 0;
            for (int p = -1; p < 2; p++) for (int q = -1; q < 2; q++) {
                double h = hash(i + p, 7, k + q, seed), d = hypot(i + p + .15 + .7 * h - x, k + q + .15 + .7 * hash(i + p, 9, k + q, seed) - z);
                if (d < first) { second = first; first = d; id = h; } else if (d < second) second = d;
            }
            return new Piece(id, (second - first) * size);
        }
    }

    static final class Dice {
        private int state;
        Dice(int seed) { state = seed; }
        double next() {
            state += 0x6D2B79F5;
            int t = (state ^ state >>> 15) * (1 | state);
            t = t + (t ^ t >>> 7) * (61 | t) ^ t;
            return ((t ^ t >>> 14) & 0xFFFFFFFFL) / 4294967296.0;
        }
        int below(int n) { return floor(next() * n); }
        @SafeVarargs final <T> T one(T... of) { return of[floor(next() * of.length)]; }
    }

    /** A soft line through these places, {@code n} steps from each to the next. */
    static List<double[]> curve(List<double[]> through, int n) {
        List<double[]> line = new ArrayList<>();
        int last = through.size() - 1;
        for (int i = 0; i < last; i++) {
            double[] a = through.get(Math.max(0, i - 1)), b = through.get(i), c = through.get(i + 1), d = through.get(Math.min(last, i + 2));
            for (int j = 0; j < n; j++) {
                double t = (double) j / n;
                double[] p = new double[b.length];
                for (int k = 0; k < p.length; k++) p[k] = .5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
                line.add(p);
            }
        }
        line.add(through.get(last));
        return line;
    }
    static List<double[]> curve(int n, double[]... through) { return curve(List.of(through), n); }
    static double[] at(double... p) { return p; }

    /** How long one is against an adult of 60 days, by its age in days (see WyvernAge): 11 m at 60 and 23 m at 1,200 for a Solstice. */
    static double grown(double days) {
        double[][] steps = {{30, .86}, {60, 1}, {120, 1.24}, {300, 1.55}, {600, 1.80}, {1200, 2.09}};
        for (int i = 1; i < steps.length; i++) {
            if (days <= steps[i][0]) return mix(steps[i - 1][1], steps[i][1], hold(StrictMath.log(days / steps[i - 1][0]) / StrictMath.log(steps[i][0] / steps[i - 1][0]), 0, 1));
        }
        return 2.09;
    }
}
