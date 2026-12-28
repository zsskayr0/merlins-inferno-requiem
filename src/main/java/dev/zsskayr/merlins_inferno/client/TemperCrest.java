package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.TemperFangs.*;

/**
 * The Courser's temperament: its face from the front, its crest up, a feather to a scale, the longer the more of it.
 * Behind each, in pencil, the most it could be; dashed, how long it was at birth. Only pixels here, no game.
 */
final class TemperCrest implements TemperChart {
    static final TemperChart CREST = new TemperCrest();

    /** Where the feathers spread from, how far round each is turned, how far out it can reach, and where all of them begin. */
    private static final double X = 82, Y = 167, NEAR = 13, WIDE = 9.5, BEND = .1;
    private static final double[] TURN = {-64, -32, 0, 32, 64}, FAR = {57, 80, 83, 80, 57};
    /** The outer ones lie under the inner. */
    private static final int[] ORDER = {0, 4, 1, 3, 2};
    private static final double[] ALONG = {.12, .24, .38, .52, .66, .79, .9};
    /** The points of its face, on the sheet: the paper round it, what is ink, and what is cut out of the ink. */
    private static final double[] ROUND = {52.2, 163.5, 49.6, 165.5, 47.5, 167.9, 46.7, 169.5, 47, 171, 49.7, 172.8, 54.5, 174.3, 62.1, 175.1, 67.3, 174.7, 69.9, 182.1, 73.9,
                    189.9, 74.5, 194.7, 74.1, 199.2, 74.9, 202.3, 75.8, 203.8, 77.4, 205.2, 81.1, 206.3, 83.7, 206.2, 85.9, 205.5, 87.6, 204.4, 89,
                    202.5, 89.9, 199.2, 89.5, 194.7, 90.1, 189.9, 94.1, 182.1, 96.7, 174.7, 104.2, 175.3, 110, 174.7, 115, 172.6, 116.8, 171.2, 117.3,
                    170, 117.1, 168.9, 116, 167.4, 113, 164.9, 108, 162.2, 102.4, 160, 103.2, 157, 102.8, 153.2, 100.5, 151.9, 96.9, 151.4, 96.2,
                    148.7, 94.9, 146.4, 93.6, 145.9, 91.7, 146.3, 87.6, 148.4, 85.3, 144.6, 83.2, 142.8, 82.2, 142.3, 80.9, 142.7, 79.4, 144, 76.8,
                    148.3, 72.7, 146.3, 70.5, 145.9, 69.3, 146.3, 68.2, 148, 67.4, 151.1, 63.8, 151.7, 61.2, 153.3, 60.9, 156.6, 61.8, 160, 56.3,
                    161.5};
    private static final double[][] FACE = {
            {85.7, 148.9, 84.6, 146.9, 83, 145.1, 82, 144.3, 81.2, 145, 79.3, 147.5, 78.3, 149.7, 77.7, 151.6, 77.6, 154.3, 78, 156.8, 80.5, 156.5,
                    84.4, 156.5, 86, 156.8, 86.4, 155.1, 86.5, 153.4, 86.1, 150.5},
            {72.7, 148.4, 70.4, 147.9, 69.7, 149.7, 69.3, 151.6, 69.3, 153.8, 69.5, 155.5, 70.1, 157, 70.8, 158.3, 71.9, 159.6, 73.9, 158.2, 76.4,
                    157.2, 76, 154.3, 76, 152.3, 76.3, 150.6, 75.5, 149.8, 74.2, 149},
            {94.9, 154.1, 95, 152.6, 94.8, 151.1, 94.4, 149.5, 93.6, 147.9, 91.3, 148.5, 89.5, 149.5, 87.8, 150.7, 88, 154.3, 87.6, 157.2, 90.1,
                    158.2, 92.1, 159.6, 93.6, 157.7, 94.2, 156.3},
            {65, 153.4, 62.9, 154.2, 62.9, 155.5, 63, 157.2, 64, 159.9, 66.9, 160, 68.5, 160.5, 70, 161.4, 70.7, 160.6, 69.5, 159.1, 68.3, 156.9,
                    67.9, 155.8, 67.7, 153.1, 66.3, 153.1},
            {100.9, 158.6, 101.2, 156.9, 101.1, 154.2, 99, 153.5, 96.6, 153.3, 96.3, 155, 95.4, 157.7, 94.5, 159.3, 93.3, 160.6, 94, 161.4, 95.5,
                    160.5, 97.1, 160, 98.9, 159.8, 100.2, 159.9},
            {56, 163.8, 54.1, 164.7, 51.6, 166.4, 50.3, 167.7, 48.6, 169.8, 51.2, 171.3, 52.9, 171.9, 55.9, 172.6, 59.4, 173, 64.5, 173.1, 66.1,
                    172.9, 67.3, 172.6, 67.1, 170.3, 67.2, 167.7, 64.6, 168.8, 62.4, 169.3, 59.9, 169.4, 53.8, 169, 59.5, 166.8, 61.9, 166.1, 64.1,
                    165.8, 67.5, 166.2, 68.3, 164.2, 69.1, 162.7, 67.9, 162, 66.5, 161.6, 64.3, 161.4, 59.3, 162.6},
            {113.2, 171.4, 115.4, 169.8, 115, 169.2, 113.4, 167.6, 112, 166.5, 108.3, 164.5, 103.5, 162.5, 101.3, 161.8, 99.7, 161.4, 97.5, 161.6,
                    96.1, 162, 94.9, 162.7, 95.7, 164.2, 96.5, 166.2, 99.9, 165.8, 102.1, 166.1, 104.5, 166.8, 110.2, 169, 104.1, 169.4, 101.6, 169.3,
                    99.4, 168.8, 96.8, 167.7, 96.9, 170.3, 96.7, 172.6, 97.9, 172.9, 99.5, 173.1, 104.2, 173.4, 106.5, 173.3, 110.6, 172.5},
            {69.2, 166.3, 68.8, 167.8, 68.6, 170.3, 69.1, 174, 71.7, 181.3, 73.6, 185.3, 75.7, 189.2, 75.9, 189.9, 76.4, 194.6, 76.1, 199.1, 76.5,
                    201, 77, 202, 77.7, 202.9, 78.5, 203.5, 79.5, 204, 80.7, 204.3, 82.7, 204.4, 85, 203.8, 86.3, 202.9, 87, 202, 87.8, 199.8, 87.9,
                    199.1, 87.6, 196.6, 87.6, 194, 88.3, 189.2, 91.8, 182.3, 93.5, 178.2, 94.9, 174, 95.3, 171.2, 95.3, 168.6, 94.8, 166.3, 94.3,
                    164.8, 92.6, 162.1, 90.7, 160.5, 88.7, 159.3, 87.3, 158.7, 85.1, 158.2, 79.7, 158.1, 78.2, 158.3, 76, 159, 74, 160.1, 72.7, 161,
                    71.4, 162.1, 70.5, 163.4}
    }, CUTS = {
            {73, 171.5, 74.7, 172.3, 76.1, 173.7, 77.2, 175.7, 77.7, 177.3, 75.2, 177.1, 73.8, 176.7, 72.6, 176, 71.7, 175.2, 70.6, 173.5, 70.1,
                    171.4, 71.6, 171.3},
            {93.1, 174.1, 91.9, 175.6, 90.2, 176.7, 88.8, 177.1, 86.3, 177.3, 87.5, 174.3, 88.8, 172.7, 89.8, 172, 91.7, 171.4, 93.9, 171.4, 93.6,
                    172.9},
            {82.5, 198.6, 85.6, 196.5, 83.6, 200, 82.9, 200.5, 82, 200.8, 81.1, 200.5, 80.4, 200, 78.4, 196.5, 81.5, 198.6, 82, 198.8},
            {83, 171.2, 82, 178.6, 81.2, 172.5, 80.9, 169.4, 81.2, 166.8, 82, 162.8, 83, 167.8}
    };

    private TemperCrest() {}

    @Override public String marks() { return "courser/"; }
    @Override public int left() { return LEFT; }
    @Override public int top() { return TOP; }
    @Override public int side() { return SIDE; }
    @Override public int[] legend() { return new int[]{64, 73}; }
    @Override public double[] tip(int i, double value) { return mid(i, share(value), 1); }
    /** How far out along its feather it is pulled. */
    @Override public double value(int i, double x, double y) {
        double a = angle(i, 1), out = (x - X) * Math.sin(a) - (y - Y) * Math.cos(a);
        return Math.clamp(((out - NEAR) / (FAR[i] - NEAR) - LEAST) / (1 - LEAST) * 100, 0, 100);
    }
    @Override public int[] mark(int i) {
        double[] end = mid(i, 1, 1);
        double a = Math.toRadians(TURN[i] * 1.05);
        return new int[]{(int) Math.round(Math.clamp(end[0] + Math.sin(a) * 13, 23, 141)), (int) Math.round(end[1] - Math.cos(a) * 11 - (i == 0 || i == 4 ? 5 : 0))};
    }

    private static double angle(int i, double z) { return Math.toRadians(TURN[i]) + BEND * z * Math.signum(TURN[i]); }
    /** The middle of a feather that has so much of its full length, from its root at 0 to its tip at 1. */
    private static double[] mid(int i, double share, double z) {
        double a = angle(i, z), out = NEAR + (FAR[i] - NEAR) * share * z;
        return new double[]{X + Math.sin(a) * out, Y - Math.cos(a) * out};
    }
    /** Half its width there: narrow at the quill, broadest past its middle. */
    private static double half(double z) { return WIDE * (.42 + .58 * Math.sin(Math.min(1, z / .55) * Math.PI / 2)) * Math.sqrt(Math.max(0, 1 - Math.pow(z, 3.2))); }
    /** Which way it runs between two of its points, as a step of one. */
    private static double[] way(double[] from, double[] to) {
        double dx = to[0] - from[0], dy = to[1] - from[1], l = Math.hypot(dx, dy);
        return new double[]{dx / l, dy / l};
    }
    private static double[] beside(double[] at, double[] way, double by) { return new double[]{at[0] + way[1] * by, at[1] - way[0] * by}; }
    private static double[] between(double[] a, double[] b, double t) { return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t}; }

    private static double[][] outline(int i, double share) {
        int n = ALONG.length;
        double[][] p = new double[2 * n + 3][];
        double[] root = mid(i, share, 0), up = way(root, mid(i, share, .04));
        p[0] = beside(root, up, 2.4);
        p[2 * n + 2] = beside(root, up, -2.4);
        for (int k = 0; k < n; k++) {
            double z = ALONG[k];
            double[] at = mid(i, share, z), way = way(mid(i, share, z - .02), mid(i, share, z + .02));
            p[1 + k] = beside(at, way, half(z));
            p[2 * n + 1 - k] = beside(at, way, -half(z));
        }
        p[n + 1] = mid(i, share, 1);
        return p;
    }

    @Override public int[] paint(double dots, int n, int[] now, int[] birth) {
        var pen = new Pen(dots, n);
        for (int i : ORDER) pen.pencil(outline(i, 1));
        for (int i : ORDER) feather(pen, i, share(now[i]), birth == null ? -1 : share(birth[i]));
        pen.fill(points(ROUND), PAPER);
        for (double[] one : FACE) pen.fill(points(one), INK);
        for (double[] one : CUTS) pen.fill(points(one), PAPER);
        return pen.px;
    }
    private static void feather(Pen pen, int i, double share, double born) {
        double[][] shape = outline(i, share), quill = new double[25][];
        // where the vane has parted, on either side
        shape[4] = between(shape[4], mid(i, share, .52), .2);
        shape[12] = between(shape[12], mid(i, share, .5), .22);
        for (int k = 0; k < quill.length; k++) quill[k] = mid(i, share, k / 24.0);
        boolean[] in = pen.skin(shape, (x, y) -> {
            int near = 0;
            for (int k = 1; k < quill.length; k++) if (Math.hypot(quill[k][0] - x, quill[k][1] - y) < Math.hypot(quill[near][0] - x, quill[near][1] - y)) near = k;
            double[] at = quill[near], way = way(quill[Math.max(0, near - 1)], quill[Math.min(24, near + 1)]);
            return Math.clamp(((y - at[1]) * way[0] - (x - at[0]) * way[1]) / (2 * half(near / 24.0) + .1) + .5, 0, 1);
        });
        double[][] rib = java.util.Arrays.copyOfRange(quill, 1, 22);
        twice(pen, rib, .7, 0, RED[3], 0, 0, in, 0);
        for (double z : new double[]{.2, .34, .48, .62, .76}) {
            double[] from = mid(i, share, z), to = mid(i, share, z + .13), way = way(from, to);
            for (int side = -1; side <= 1; side += 2) pen.line(new double[][]{from, beside(to, way, side * half(z) * .85)}, RED[2], 5, 2, in, 0);
        }
        pen.ring(shape, INK);
        if (born < 0) return;
        double[] end = mid(i, born, 1), way = way(end, mid(i, born, .9)), back = {end[0] + way[0] * 3, end[1] + way[1] * 3};
        twice(pen, new double[][]{beside(back, way, 8), end, beside(back, way, -8)}, 0, .7, BORN, 3, 2, in, INK); // two pixels thick, so that it reads
    }
    /** A line, and the same again a step away. */
    private static void twice(Pen pen, double[][] line, double dx, double dy, int colour, int on, int off, boolean[] inside, int other) {
        pen.line(line, colour, on, off, inside, other);
        double[][] next = new double[line.length][];
        for (int k = 0; k < line.length; k++) next[k] = new double[]{line[k][0] + dx, line[k][1] + dy};
        pen.line(next, colour, on, off, inside, other);
    }
}
