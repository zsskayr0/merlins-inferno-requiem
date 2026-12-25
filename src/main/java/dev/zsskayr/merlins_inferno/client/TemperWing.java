package dev.zsskayr.merlins_inferno.client;

import java.util.Arrays;

/**
 * A temperament drawn as a wyvern's wing: a finger to a scale, the longer the more of it, and the skin torn between their
 * tips. Behind it, in pencil, the most it could be; dashed, the edge it was born with. Only pixels here, no game.
 */
final class TemperWing {
    static final int FINGERS = 5;
    /** Room round the wrist besides the longest finger, and between the picture's top and that finger's tip. */
    private static final int MARGIN = 40, TOP = 4;
    /** Which way each finger points, in degrees, down being positive; and how long it is with nothing of its scale. */
    private static final double[] ANGLES = {-88, -50, -16, 18, 52};
    private static final double LEAST = .28;
    private static final int INK = 0xff38271f, BONE = 0xff685040, PENCIL = 0xff8f7a64, BORN = 0xfffaeed2, PAPER = 0xffe4d3b1, HATCH = 0xffd4c19e;
    private static final int[] SKIN = {0xffc44e3e, 0xffa32f2a, 0xff7c1f1f, 0xff541619};
    /** How far in the torn edge stands along each piece of skin: straight cuts, nicks and here and there a rip. */
    private static final double[][][] TORN = {
            {{.07, .10}, {.13, .06}, {.24, .19}, {.29, .15}, {.40, .27}, {.47, .22}, {.53, .29}, {.66, .20}, {.71, .24}, {.83, .11}, {.89, .13}},
            {{.09, .13}, {.20, .17}, {.25, .12}, {.37, .25}, {.43, .44}, {.47, .26}, {.58, .23}, {.63, .27}, {.77, .15}, {.82, .18}, {.93, .06}},
            {{.06, .08}, {.17, .18}, {.22, .15}, {.34, .24}, {.46, .28}, {.51, .21}, {.64, .25}, {.70, .18}, {.75, .21}, {.90, .10}},
            {{.10, .12}, {.15, .09}, {.29, .22}, {.41, .24}, {.46, .20}, {.56, .27}, {.61, .47}, {.66, .24}, {.80, .13}, {.85, .16}, {.94, .05}},
            {{.08, .11}, {.21, .15}, {.27, .10}, {.42, .19}, {.48, .14}, {.60, .20}, {.74, .12}, {.79, .15}, {.92, .05}}};
    /** The edge at birth is clean, so that it reads over the torn one. */
    private static final double[][] CLEAN = {{.25, .15}, {.5, .23}, {.75, .15}};

    /** Side of the picture, in the sheet's units, and where the wrist is in it. */
    static int side(int r) { return r + 2 * MARGIN; }
    static int wristX() { return MARGIN; }
    static int wristY(int r) { return r + TOP; }

    /** Where a finger ends, from the wrist. */
    static double[] tip(int finger, double value, double r) {
        double a = Math.toRadians(ANGLES[finger]), l = r * (LEAST + (1 - LEAST) * value / 100);
        return new double[]{Math.cos(a) * l, Math.sin(a) * l};
    }
    /** What a finger pulled to this point, from the wrist, comes to: 0 to 100. */
    static double value(int finger, double x, double y, double r) {
        double a = Math.toRadians(ANGLES[finger]);
        return Math.clamp(((x * Math.cos(a) + y * Math.sin(a)) / r - LEAST) / (1 - LEAST) * 100, 0, 100);
    }

    private final int n;
    private final double r, dots;
    private final int[] px;

    private TemperWing(int r, double dots, int n) {
        this.r = r;
        this.dots = dots;
        this.n = n;
        px = new int[n * n];
    }

    /** The picture, {@code n} by {@code n}, ARGB, {@code dots} of its pixels to one of the sheet's units. {@code birth} may be null. */
    static int[] paint(int r, double dots, int n, int[] now, int[] birth) {
        var wing = new TemperWing(r, dots, n);
        wing.draw(now, birth);
        return wing.px;
    }

    // ---- the hand

    private int[] at(double x, double y) { return new int[]{(int) Math.round((x + MARGIN) * dots), (int) Math.round((y + r + TOP) * dots)}; }
    private int[] at(double[] p) { return at(p[0], p[1]); }
    private int[][] all(double[][] ps) { return Arrays.stream(ps).map(this::at).toArray(int[][]::new); }
    private boolean in(int x, int y) { return x >= 0 && y >= 0 && x < n && y < n; }

    /** A line of so many pixels on and so many off; {@code on} 0 for a whole one. */
    private void stroke(int[] a, int[] b, int c, int on, int off, int phase, boolean[] inside) {
        int l = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])));
        for (int j = 0; j <= l; j++) {
            int x = (int) Math.round(a[0] + (b[0] - a[0]) * (double) j / l), y = (int) Math.round(a[1] + (b[1] - a[1]) * (double) j / l);
            if ((on == 0 || (j + phase) % (on + off) < on) && in(x, y) && (inside == null || inside[y * n + x])) px[y * n + x] = c;
        }
    }
    private void fill(int c, double[]... shape) {
        boolean[] mask = mask(shape);
        for (int i = 0; i < mask.length; i++) if (mask[i]) px[i] = c;
    }
    /** The pixels of a shape, its outline with them. */
    private boolean[] mask(double[]... shape) { return mask(all(shape), n); }
    static boolean[] mask(int[][] p, int n) {
        boolean[] mask = new boolean[n * n];
        double[] cuts = new double[p.length];
        for (int y = 0; y < n; y++) {
            int k = 0;
            for (int i = 0; i < p.length; i++) {
                int[] a = p[i], b = p[(i + 1) % p.length];
                if (a[1] <= y != b[1] <= y) cuts[k++] = a[0] + (y - a[1]) * (double) (b[0] - a[0]) / (b[1] - a[1]);
            }
            Arrays.sort(cuts, 0, k);
            for (int i = 0; i + 1 < k; i += 2)
                for (int x = Math.max(0, (int) Math.ceil(cuts[i])); x <= Math.min(n - 1, cuts[i + 1]); x++) mask[y * n + x] = true;
        }
        for (int i = 0; i < p.length; i++) {
            int[] a = p[i], b = p[(i + 1) % p.length];
            int l = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])));
            for (int j = 0; j <= l; j++) {
                int x = (int) Math.round(a[0] + (b[0] - a[0]) * (double) j / l), y = (int) Math.round(a[1] + (b[1] - a[1]) * (double) j / l);
                if (x >= 0 && y >= 0 && x < n && y < n) mask[y * n + x] = true;
            }
        }
        return mask;
    }

    // ---- the wing

    /** The fingertips, and last where the skin meets the arm. */
    private double[][] tips(int[] v) {
        double[][] p = new double[FINGERS + 1][];
        for (int i = 0; i < FINGERS; i++) p[i] = tip(i, v[i], r);
        p[FINGERS] = new double[]{-.2 * r, .86 * r};
        return p;
    }
    private double[][] rim(double[][] tips, boolean torn) {
        var edge = new java.util.ArrayList<double[]>();
        for (int i = 0; i < FINGERS; i++) {
            double[] a = tips[i], b = tips[i + 1];
            edge.add(a);
            for (double[] cut : torn ? TORN[i] : CLEAN)
                edge.add(new double[]{(a[0] + (b[0] - a[0]) * cut[0]) * (1 - cut[1]), (a[1] + (b[1] - a[1]) * cut[0]) * (1 - cut[1])});
        }
        edge.add(tips[FINGERS]);
        return edge.toArray(double[][]::new);
    }
    private static double[][] fromWrist(double[][] rim) {
        double[][] all = new double[rim.length + 1][];
        all[0] = new double[2];
        System.arraycopy(rim, 0, all, 1, rim.length);
        return all;
    }

    private void draw(int[] now, int[] birth) {
        double[][] most = tips(new int[]{100, 100, 100, 100, 100}), mostRim = rim(most, true), tips = tips(now), rim = rim(tips, true);
        int[] wrist = at(0, 0);
        boolean[] could = mask(fromWrist(mostRim)), skin = mask(fromWrist(rim));
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++)
            if (could[y * n + x]) px[y * n + x] = (x + y) % 5 == 0 && (x / 3 + y / 5) % 4 != 0 ? HATCH : PAPER;
        int[][] line = all(mostRim);
        for (int i = 0; i + 1 < line.length; i++) stroke(line[i], line[i + 1], PENCIL, 9, 1, i * 3, null);
        for (int i = 0; i < FINGERS; i++) stroke(wrist, at(most[i]), PENCIL, 4, 3, 0, null);

        double[] angle = new double[FINGERS + 1];
        for (int i = 0; i < FINGERS; i++) angle[i] = Math.toRadians(ANGLES[i]);
        angle[FINGERS] = Math.atan2(tips[FINGERS][1], tips[FINGERS][0]);
        shade(skin, wrist, angle);
        folds(skin, tips, angle);

        line = all(rim);
        for (int i = 0; i + 1 < line.length; i++) {
            int[] a = line[i], b = line[i + 1];
            for (int k = 0; k < 2; k++) {
                double z = k == 0 ? .25 : .6, x = a[0] + (b[0] - a[0]) * z, y = a[1] + (b[1] - a[1]) * z, l = Math.max(1, Math.hypot(x - wrist[0], y - wrist[1]));
                int in = 3 + (i * 2 + 1 + k) % 5;
                stroke(new int[]{(int) Math.round(x), (int) Math.round(y)}, new int[]{(int) Math.round(x - (x - wrist[0]) * in / l), (int) Math.round(y - (y - wrist[1]) * in / l)}, SKIN[3], 0, 0, 0, skin);
            }
            stroke(a, b, INK, 0, 0, 0, null);
        }
        if (birth != null) born(all(rim(tips(birth), false)), skin);
        for (int i = 0; i < FINGERS; i++) finger(tips[i], new double[]{-1.5, -1.9, -2.1, 1.6, 1.9}[i]);
        arm();
    }
    /** Dark under each finger, lit before the next one. */
    private void shade(boolean[] skin, int[] wrist, double[] angle) {
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            if (!skin[y * n + x]) continue;
            double a = Math.atan2(y - wrist[1], x - wrist[0]);
            if (a < angle[0] - .2) a += 2 * Math.PI;
            int i = 0;
            while (i < FINGERS - 1 && a >= angle[i + 1]) i++;
            double f = (a - angle[i]) / (angle[i + 1] - angle[i]), cut = .17 + .035 * (((int) Math.hypot(x - wrist[0], y - wrist[1]) / 5 + i) % 3);
            px[y * n + x] = SKIN[f < cut * .55 ? 3 : f < cut || f < cut + .16 && Math.floorMod(x - y, 3) == 0 ? 2 : f > .8 && (x + y) % 3 != 0 ? 0 : 1];
        }
    }
    /** Folds of the skin, run out from the wrist. */
    private void folds(boolean[] skin, double[][] tips, double[] angle) {
        double[][] folds = {{.34, .30, .80}, {.50, .46, .92}, {.63, .24, .70}, {.76, .55, .88}};
        for (int i = 0; i < FINGERS; i++) for (int m = 0; m < folds.length; m++) {
            double a = angle[i] + (angle[i + 1] - angle[i]) * folds[m][0], from = folds[m][1], to = folds[m][2], bend = m % 2 == 0 ? .035 : -.035;
            double l = Math.min(Math.hypot(tips[i][0], tips[i][1]), Math.hypot(tips[i + 1][0], tips[i + 1][1]));
            int[] p = ray(a, l * from), q = ray(a + bend, l * (from + to) / 2), s = ray(a - .01, l * to);
            int c = SKIN[m % 2 == 1 ? 2 : 3];
            stroke(p, q, c, 7, 2, i * 2 + m, skin);
            stroke(q, s, c, 7, 2, i * 2 + m, skin);
        }
    }
    private int[] ray(double a, double l) { return at(Math.cos(a) * l, Math.sin(a) * l); }
    private void born(int[][] edge, boolean[] skin) {
        int k = 0;
        for (int i = 0; i + 1 < edge.length; i++) {
            int[] a = edge[i], b = edge[i + 1];
            int l = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])));
            for (int j = 0; j < l; j++) {
                int x = (int) Math.round(a[0] + (b[0] - a[0]) * (double) j / l), y = (int) Math.round(a[1] + (b[1] - a[1]) * (double) j / l);
                if (++k % 6 < 4 && in(x, y)) px[y * n + x] = skin[y * n + x] ? BORN : INK;
            }
        }
    }
    /** Three bones, a knuckle where they meet and light along their top. {@code bow}: how far it bends, at fifty long. */
    private void finger(double[] tip, double bow) {
        double l = Math.hypot(tip[0], tip[1]), dx = tip[0] / l, dy = tip[1] / l, ux = -dy, uy = dx, b = bow * l / 50;
        double[][] p = {{0, 0}, {tip[0] * .40 + ux * b, tip[1] * .40 + uy * b}, {tip[0] * .73 + ux * b * .7, tip[1] * .73 + uy * b * .7}, tip};
        double[] wide = {4, 2.9, 2.1, .7};
        for (int i = 0; i < 3; i++) {
            double[] s = p[i], e = p[i + 1];
            double m = Math.max(.1, Math.hypot(e[0] - s[0], e[1] - s[1])), x = -(e[1] - s[1]) / m, y = (e[0] - s[0]) / m, w = wide[i] / 2, v = wide[i + 1] / 2;
            fill(INK, new double[]{s[0] + x * w, s[1] + y * w}, new double[]{e[0] + x * v, e[1] + y * v}, new double[]{e[0] - x * v, e[1] - y * v}, new double[]{s[0] - x * w, s[1] - y * w});
        }
        for (int i = 0; i < 2; i++) stroke(at(p[i][0] * .86 + p[i + 1][0] * .14, p[i][1] * .86 + p[i + 1][1] * .14),
                at(p[i][0] * .25 + p[i + 1][0] * .75, p[i][1] * .25 + p[i + 1][1] * .75), BONE, 6, 1, 0, null);
        for (int i = 1; i < 3; i++) {
            double k = i == 1 ? 2.5 : 1.9, x = p[i][0], y = p[i][1];
            fill(INK, new double[]{x - dx * k * 1.1, y - dy * k * 1.1}, new double[]{x + ux * k, y + uy * k}, new double[]{x + dx * k * 1.1, y + dy * k * 1.1}, new double[]{x - ux * k, y - uy * k});
            stroke(at(x, y), at(x, y), BONE, 0, 0, 0, null);
        }
    }
    private void arm() {
        fill(INK, sized(3, -2, 4, 3, 0, 7, -2, 17, -3, 26, -7, 38, -9, 48, -11, 45, -12, 51, -14, 46, -16, 49, -14, 36, -12, 26, -8, 14, -6, 5, -5, -1));
        for (double[][] s : new double[][][]{sized(-2, 5, -5, 19), sized(-6, 11, -10, 27), sized(-9, 27, -12, 41), sized(-6, 25, -10, 41)}) stroke(at(s[0]), at(s[1]), BONE, 5, 2, 0, null);
        fill(INK, sized(-5, 2, -9, -3, -11, -9, -10, -17, -7, -11, -5, -7, 0, -4)); // the thumb's claw
        double[][] s = sized(-8, -5, -9, -11);
        stroke(at(s[0]), at(s[1]), BONE, 0, 0, 0, null);
    }
    /** Points drawn for a wing 58 long. */
    private double[][] sized(double... xy) {
        double[][] p = new double[xy.length / 2][];
        for (int i = 0; i < p.length; i++) p[i] = new double[]{xy[2 * i] * r / 58, xy[2 * i + 1] * r / 58};
        return p;
    }
}
