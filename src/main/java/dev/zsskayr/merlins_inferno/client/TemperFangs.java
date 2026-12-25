package dev.zsskayr.merlins_inferno.client;

import java.util.function.DoubleBinaryOperator;

/**
 * A temperament drawn as what hangs from a beast: the claws of the Hyde's forepaw, the great teeth of the Krandal's upper jaw.
 * One to a scale, the longer the more of it. Behind each, in pencil, the most it could be; dashed, how long it was at birth.
 * Only pixels here, no game.
 */
abstract class TemperFangs implements TemperChart {
    static final TemperChart PAW = new Paw(), HEAD = new Head();

    private static final int LEFT = 4, TOP = 56, SIDE = 152, COUNT = 5;
    private static final double LEAST = .28;
    private static final int INK = 0xff38271f, BONE = 0xff685040, PENCIL = 0xff8f7a64, BORN = 0xfffaeed2, PAPER = 0xffe4d3b1, HATCH = 0xffd4c19e;
    private static final int[] RED = {0xffc44e3e, 0xffa32f2a, 0xff7c1f1f, 0xff541619};

    /** Where each one comes out, on the sheet, and how long it can be. */
    final double[][] root;
    private final double[] most;

    private TemperFangs(double[][] root, double... most) {
        this.root = root;
        this.most = most;
    }

    @Override public int left() { return LEFT; }
    @Override public int top() { return TOP; }
    @Override public int side() { return SIDE; }
    @Override public int[] legend() { return new int[]{64, 73}; }
    @Override public double[] tip(int i, double value) { return mid(i, share(value), 1); }
    /** They hang, so how far down it is pulled says it all, however they bend on the way. */
    @Override public double value(int i, double x, double y) { return Math.clamp(((y - root[i][1]) / most[i] - LEAST) / (1 - LEAST) * 100, 0, 100); }
    @Override public int[] paint(double dots, int n, int[] now, int[] birth) {
        var pen = new Pen(dots, n);
        draw(pen, now, birth);
        return pen.px;
    }

    private static double share(double value) { return LEAST + (1 - LEAST) * value / 100; }
    /** How long one is that has so much of its full length. */
    final double length(int i, double share) { return most[i] * share; }

    /** The middle of one, from its root at 0 to its tip at 1. */
    abstract double[] mid(int i, double share, double z);
    /** Half its width there. */
    abstract double half(double z);
    /** Its outline. */
    abstract double[][] outline(int i, double share);
    /** How wide the shading takes it to be at its root. */
    abstract double shaded();
    abstract void grain(Pen pen, int i, double share, boolean[] inside);
    /** The mark of its length at birth, about where it ended. */
    abstract double[][] notch(double x, double y);
    abstract void behind(Pen pen);
    abstract void beast(Pen pen);

    private void draw(Pen pen, int[] now, int[] birth) {
        for (int i = 0; i < COUNT; i++) pen.pencil(outline(i, share(100)));
        behind(pen);
        for (int which = 0; which < COUNT; which++) {
            int i = which;
            double share = share(now[i]), y = root[i][1], long_ = length(i, share);
            double[][] shape = outline(i, share);
            boolean[] in = pen.skin(shape, (px, py) -> {
                double z = Math.clamp((py - y) / long_, 0, .97);
                return Math.clamp((px - mid(i, share, z)[0]) / (shaded() * half(z) + .1) + .5, 0, 1);
            });
            grain(pen, i, share, in);
            pen.ring(shape, INK);
            if (birth == null) continue;
            double[] end = mid(i, share(birth[i]), 1);
            double[][] mark = notch(end[0], end[1]);
            pen.line(mark, BORN, 3, 2, in, INK);
            for (double[] p : mark) p[1] += .7; // two pixels thick, so that it reads
            pen.line(mark, BORN, 3, 2, in, INK);
        }
        beast(pen);
    }
    /** A scratch down one of them, {@code aside} of its width from the middle, from {@code from} to {@code to} of its length. */
    final void scratch(Pen pen, int i, double share, double aside, double from, double to, int colour, int on, int off, boolean[] inside) {
        double[][] p = new double[3][];
        for (int k = 0; k < 3; k++) {
            double z = from + (to - from) * k / 2;
            double[] at = mid(i, share, z);
            p[k] = new double[]{at[0] + aside * 15 * (1 - z), at[1]};
        }
        pen.line(p, colour, on, off, inside, 0);
    }
    private static double[][] points(double... xy) {
        double[][] p = new double[xy.length / 2][];
        for (int i = 0; i < p.length; i++) p[i] = new double[]{xy[2 * i], xy[2 * i + 1]};
        return p;
    }
    /** The same points, from another. */
    private static double[][] from(double x, double y, double... xy) {
        double[][] p = points(xy);
        for (double[] one : p) {
            one[0] += x;
            one[1] += y;
        }
        return p;
    }

    // ---- the Hyde's forepaw

    private static final class Paw extends TemperFangs {
        private static final double[] ALONG = {.12, .26, .4, .54, .67, .79, .9};

        Paw() { super(points(31, 107, 57, 114, 83, 116, 109, 113, 135, 106), 63, 67, 69, 67, 63); }

        @Override public String marks() { return "hyde/"; }
        @Override public int[] mark(int i) { return new int[]{(int) Math.max(23, root[i][0] - 10), (int) (root[i][1] + length(i, 1) + 11)}; }
        @Override double[] mid(int i, double share, double z) {
            return new double[]{root[i][0] + (6.5 * Math.sin(z * Math.PI * .9) - 13 * Math.pow(z, 2.2)) * Math.pow(share, .7), root[i][1] + length(i, share) * z};
        }
        @Override double half(double z) { return Math.pow(1 - Math.pow(z, 1.9), .8); }
        @Override double shaded() { return 16; }
        @Override double[][] outline(int i, double share) {
            int n = ALONG.length;
            double[][] p = new double[2 * n + 3][];
            p[0] = new double[]{root[i][0] - 8, root[i][1] - 6};
            p[2 * n + 2] = new double[]{root[i][0] + 8, root[i][1] - 6};
            for (int k = 0; k < n; k++) {
                double[] at = mid(i, share, ALONG[k]);
                double w = 8 * half(ALONG[k]);
                p[1 + k] = new double[]{at[0] - w + (k == 2 ? 1.1 : 0), at[1]}; // a nick to either side
                p[2 * n + 1 - k] = new double[]{at[0] + w - (k == 3 ? 1.5 : 0), at[1]};
            }
            p[n + 1] = mid(i, share, 1);
            return p;
        }
        @Override void grain(Pen pen, int i, double share, boolean[] inside) {
            double[] along = {.1, .25, .4, .55, .7, .82};
            double[][] flute = new double[along.length][];
            for (int k = 0; k < along.length; k++) {
                flute[k] = mid(i, share, along[k]);
                flute[k][0] += 1.5 * (1 - along[k]);
            }
            pen.line(flute, RED[3], 0, 0, inside, 0);
            for (double[] p : flute) p[0] += .7;
            pen.line(flute, RED[3], 9, 2, inside, 0);
            scratch(pen, i, share, -.28, .15, .5, RED[2], 7, 3, inside);
            scratch(pen, i, share, .33, .08, .45, RED[2], 7, 3, inside);
            scratch(pen, i, share, .27, .55, .8, RED[2], 7, 3, inside);
        }
        @Override double[][] notch(double x, double y) { return from(x, y, -7, -2.5, 0, 0, 9, -2.5); }
        @Override void behind(Pen pen) {}
        /** A foreleg down from the left, a toe over every claw, the fur parting round its root. */
        @Override void beast(Pen pen) {
            double[][] leg = points(17, 98, 12, 91, 17, 90, 13, 82, 20, 82, 17, 73, 24, 75, 24, 65, 31, 70, 36, 63, 42, 69, 50, 63, 55, 69, 64, 63, 68, 69, 77, 64, 78, 72, 86, 70,
                    86, 77, 95, 77, 100, 83, 112, 84, 120, 90, 130, 92, 136, 99, 110, 108, 54, 108);
            pen.fill(leg, INK);
            for (double[] at : root) pen.fill(toe(at), INK);
            boolean[] in = pen.mask(leg);
            for (double[] at : root) {
                double[][] q = toe(at);
                pen.line(new double[][]{q[2], q[3], q[4], q[5], q[6]}, BONE, 13, 2, null, 0);
                pen.line(points(q[3][0] + 2, q[3][1] + 6, q[4][0] + 1, q[4][1] + 5, q[5][0] - 1, q[5][1] + 5), BONE, 5, 2, null, 0);
            }
            for (int i = 0; i + 1 < root.length; i++) {
                double[][] q = toe(root[i]);
                pen.line(points(q[7][0] + .3, q[7][1] + 4, q[7][0] + .6, q[7][1] - 2, q[6][0] + .8, q[6][1] - 1), PAPER, 0, 0, null, 0);
                pen.line(points(q[7][0] + 1, q[7][1] + 4, q[7][0] + 1.3, q[7][1] - 2), PAPER, 0, 0, null, 0);
            }
            double[] hairs = {25, 78, 8, 22, 88, 6, 34, 74, 9, 31, 86, 6, 44, 72, 8, 42, 83, 8, 54, 73, 9, 52, 86, 6, 64, 71, 8, 63, 82, 9, 74, 73, 8, 74, 85, 7, 84, 78, 8,
                    94, 83, 7, 86, 90, 5, 104, 88, 5, 117, 92, 4};
            for (int i = 0; i < hairs.length; i += 3) pen.line(from(hairs[i], hairs[i + 1], 0, 0, 1.6, hairs[i + 2] * .5, 1.2, hairs[i + 2]), BONE, 0, 0, in, 0);
        }
        private static double[][] toe(double[] at) {
            return from(at[0], at[1], -12, 3, -13, -5, -10.5, -12, -5, -16.5, 2, -17.5, 8, -14.5, 12, -8, 12.5, 1, 11, 7, 7.5, 2.5, 5.5, 10, 1.5, 3.5, -2, 8, -4.5, 3, -8.5, 9, -9.5, 2.5);
        }
    }

    // ---- the Krandal's head, from the side

    private static final class Head extends TemperFangs {
        private static final double[] ALONG = {.14, .3, .46, .6, .74, .87};
        private static final double LEAN = -8;

        Head() { super(points(33, 113, 59, 117, 85, 114, 110, 117, 136, 111), 63, 66, 70, 66, 63); }

        @Override public String marks() { return "krandal/"; }
        @Override public int[] mark(int i) { return new int[]{(int) (root[i][0] + LEAN), (int) (root[i][1] + length(i, 1) + 11)}; }
        @Override double[] mid(int i, double share, double z) { return new double[]{root[i][0] + LEAN * share * z * z, root[i][1] + length(i, share) * z}; }
        @Override double half(double z) { return Math.pow(1 - Math.pow(z, 1.5), .9); }
        @Override double shaded() { return 17; }
        @Override double[][] outline(int i, double share) {
            int n = ALONG.length;
            double[][] p = new double[2 * n + 3][];
            p[0] = new double[]{root[i][0] - 8.6, root[i][1] - 7};
            p[2 * n + 2] = new double[]{root[i][0] + 8.6, root[i][1] - 7};
            for (int k = 0; k < n; k++) {
                double[] at = mid(i, share, ALONG[k]);
                double w = 8.6 * half(ALONG[k]);
                p[1 + k] = new double[]{at[0] - w + (k == 3 ? 1.2 : 0), at[1]};
                p[2 * n + 1 - k] = new double[]{at[0] + w - (k == 2 ? 1.4 : 0), at[1]};
            }
            p[n + 1] = mid(i, share, 1);
            return p;
        }
        @Override void grain(Pen pen, int i, double share, boolean[] inside) {
            scratch(pen, i, share, -.28, .1, .5, RED[3], 8, 3, inside);
            scratch(pen, i, share, .1, .2, .8, RED[3], 8, 3, inside);
            scratch(pen, i, share, .36, .08, .42, RED[3], 8, 3, inside);
            scratch(pen, i, share, -.1, .55, .85, RED[3], 8, 3, inside);
        }
        @Override double[][] notch(double x, double y) { return from(x, y, -8, -3, 0, 0, 9, -3); }
        /** The small teeth between the great ones, bone and not red: they measure nothing. */
        @Override void behind(Pen pen) {
            double[] small = {46, 114, 4.4, 17, 72, 114, 4.6, 19, 98, 114, 4.4, 17, 123, 113, 4.4, 18, 20, 110, 3.6, 12};
            for (int i = 0; i < small.length; i += 4) {
                double x = small[i], y = small[i + 1], w = small[i + 2], l = small[i + 3];
                double[][] tooth = from(x, y, -w, -4, -w * .8, l * .45, -2, l, w * .6, l * .5, w, -4);
                pen.fill(tooth, 0xfff0e3c6);
                pen.line(from(x, y, -w * .5, 0, -w * .4, l * .5, -1.5, l - 3), 0xffbea886, 0, 0, pen.mask(tooth), 0);
                pen.ring(tooth, INK);
            }
        }
        /** Scutes on the neck, two horns over the brow, a long snout and the knob of its nose. */
        @Override void beast(Pen pen) {
            pen.fill(points(9, 82, 11, 70, 20, 77), INK);
            pen.fill(points(17, 77, 21, 64, 31, 74), INK);
            double[][] head = points(8, 104, 11, 97, 8, 90, 12, 82, 20, 77, 28, 74, 34, 67, 44, 64, 54, 65, 62, 70, 66, 78, 74, 83, 86, 86, 100, 89, 114, 91, 124, 91, 130, 85, 139, 83,
                    148, 86, 153, 93, 154, 103, 150, 111, 143, 113, 136, 117, 129, 113, 121, 113, 116, 119, 110, 122, 103, 118, 98, 113, 92, 115, 85, 119, 78, 116, 72, 114, 66, 119,
                    59, 122, 52, 118, 46, 113, 40, 115, 33, 118, 26, 114, 19, 113, 13, 110);
            pen.fill(head, INK);
            boolean[] in = pen.mask(head);
            double[][] eye = points(38, 78, 43, 77, 54, 82, 57, 86, 49, 87, 42, 84);
            pen.fill(eye, RED[0]);
            pen.ring(eye, INK);
            pen.line(points(48, 79.5, 49, 82, 48.6, 86), INK, 0, 0, null, 0);
            pen.line(points(48.7, 79.5, 49.7, 82, 49.3, 86), INK, 0, 0, null, 0);
            pen.line(points(34, 74, 43, 72, 56, 76, 62, 82), BONE, 0, 0, in, 0); // its lids
            pen.line(points(35, 82, 38, 88, 48, 92, 59, 91), BONE, 9, 2, in, 0);
            pen.line(points(136, 90, 141, 87.5, 146, 90, 144, 94, 139, 93.5, 136, 90), BONE, 0, 0, in, 0); // its nostril
            pen.line(points(140, 90.5, 143, 91), PAPER, 0, 0, null, 0);
            for (double[] at : root) { // the gum over each tooth
                pen.line(from(at[0], at[1], -9, -3, -6, -8, 0, -10, 6, -8, 9, -3), RED[2], 0, 0, in, 0);
                pen.line(from(at[0], at[1], -6, -11.5, 0, -13, 6, -11.5), BONE, 4, 2, in, 0);
            }
            pen.line(points(66, 87, 84, 91.5, 106, 95, 126, 97), BONE, 11, 3, in, 0);
            pen.line(points(72, 95, 92, 98, 118, 101), BONE, 5, 5, in, 0);
            for (double[] at : points(15, 88, 23, 84, 18, 97, 27, 94, 36, 98, 30, 104, 48, 100, 60, 98))
                pen.line(from(at[0], at[1], -3.5, -2.5, 1, -3.5, 4, 0, 1.5, 3, -3, 2.5), BONE, 6, 1, in, 0);
            for (double[] at : points(132, 101, 138, 99, 145, 101, 149, 97, 147, 106, 128, 105)) {
                pen.line(from(at[0], at[1], 0, 0, 1.6, 0), BONE, 0, 0, in, 0);
                pen.line(from(at[0], at[1], .3, .7, 1.6, .7), BONE, 0, 0, in, 0);
            }
        }
    }

    // ---- the hand

    /** Draws in the sheet's units on the picture's pixels. */
    private static final class Pen {
        private final double dots;
        private final int n, left, top;
        final int[] px;

        Pen(double dots, int n) {
            this.dots = dots;
            this.n = n;
            left = (int) Math.rint(LEFT * dots);
            top = (int) Math.rint(TOP * dots);
            px = new int[n * n];
        }

        private int[][] at(double[][] ps) {
            int[][] p = new int[ps.length][];
            for (int i = 0; i < p.length; i++) p[i] = new int[]{(int) Math.rint(ps[i][0] * dots) - left, (int) Math.rint(ps[i][1] * dots) - top};
            return p;
        }
        boolean[] mask(double[][] shape) { return TemperWing.mask(at(shape), n); }
        void fill(double[][] shape, int c) {
            boolean[] in = mask(shape);
            for (int i = 0; i < in.length; i++) if (in[i]) px[i] = c;
        }
        void ring(double[][] shape, int c) {
            double[][] round = java.util.Arrays.copyOf(shape, shape.length + 1);
            round[shape.length] = shape[0];
            line(round, c, 0, 0, null, 0);
        }
        /** So many pixels on and so many off, {@code on} 0 for a whole line; where it leaves {@code inside} it is {@code other}, 0 for nothing. */
        void line(double[][] ps, int c, int on, int off, boolean[] inside, int other) {
            int[][] p = at(ps);
            int k = 0;
            for (int i = 0; i + 1 < p.length; i++) {
                int[] a = p[i], b = p[i + 1];
                int l = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])));
                for (int j = 0; j <= l; j++) {
                    if (j > 0) k++;
                    int x = (int) Math.rint(a[0] + (b[0] - a[0]) * (double) j / l), y = (int) Math.rint(a[1] + (b[1] - a[1]) * (double) j / l);
                    if (on > 0 && k % (on + off) >= on || x < 0 || y < 0 || x >= n || y >= n) continue;
                    int drawn = inside == null || inside[y * n + x] ? c : other;
                    if (drawn != 0) px[y * n + x] = drawn;
                }
            }
        }
        /** The most it could be. */
        void pencil(double[][] shape) {
            boolean[] in = mask(shape);
            for (int i = 0; i < in.length; i++) {
                int x = i % n + left, y = i / n + top;
                if (in[i]) px[i] = (x + y) % 5 == 0 && (x / 3 + y / 5) % 4 != 0 ? HATCH : PAPER;
            }
            double[][] round = java.util.Arrays.copyOf(shape, shape.length + 1);
            round[shape.length] = shape[0];
            line(round, PENCIL, 9, 1, null, 0);
        }
        /** Red, by where a pixel lies across the shape: from 0, the dark edge, to 1. Returns the shape's pixels. */
        boolean[] skin(double[][] shape, DoubleBinaryOperator across) {
            boolean[] in = mask(shape);
            for (int i = 0; i < in.length; i++) {
                if (!in[i]) continue;
                int x = i % n + left, y = i / n + top;
                double f = across.applyAsDouble(x / dots, y / dots), cut = .24 + .05 * (y / 5 % 3);
                px[i] = RED[f < cut * .6 ? 3 : f < cut || f < cut + .2 && Math.floorMod(x - y, 3) == 0 ? 2 : f > .8 && (x + y) % 3 != 0 ? 0 : 1];
            }
            return in;
        }
    }
}
