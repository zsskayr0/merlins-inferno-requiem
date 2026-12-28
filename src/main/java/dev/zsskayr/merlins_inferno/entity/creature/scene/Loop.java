package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A loop to run round, drawn in or out where something is in the way. */
final class Loop {
    private static final int N = 48, FINE = 480;
    /** How far out it may go at each of its corners, against a round one. */
    private static final double[] OUT = {1, .92, 1.08, .84, 1.17, .76, .68, .6};
    private static final double NONE = 1e6, NEVER = 1e9;

    private final Line line;
    final double length;
    private Loop(Line line) {
        this.line = line;
        length = line.length;
    }
    /** Where it is so far along, and which way it goes there: x, z, heading. */
    double[] at(double along) {
        double[] p = line.at(within(along)), a = line.at(within(along - .3)), b = line.at(within(along + .3));
        return new double[]{p[0], p[1], Place.headingOf(b[0] - a[0], b[1] - a[1])};
    }
    private double within(double along) { return along - Math.floor(along / length) * length; }

    private record Found(double cost, double x, double z, double round, double[] out) {}

    /** The best one near the middle of the land for two so long, with so much room to either side; null when there is none. */
    static Loop find(Land land, double longest, double wide, double seed) {
        Found best = null;
        for (int c = 0; c < 46; c++) {
            double r = 15 * Math.sqrt(c / 46.0), t = c * 2.4 + seed, x = Math.cos(t) * r, z = Math.sin(t) * r;
            for (double size : new double[]{1, .84, .70}) {
                double base = r * .10 + (1 - size) * 12;
                if (best != null && base >= best.cost) continue;
                Found f = round(land, x, z, longest * size, wide, base);
                if (f != null && (best == null || f.cost < best.cost)) best = f;
            }
        }
        return best == null ? null : new Loop(drawn(best));
    }
    private static Found round(Land land, double x, double z, double radius, double wide, double base) {
        double[][] cost = new double[N][OUT.length], high = new double[N][OUT.length];
        for (int i = 0; i < N; i++) {
            double c = Math.cos(i * TAU / N), s = Math.sin(i * TAU / N);
            boolean open = false;
            for (int o = 0; o < OUT.length; o++) {
                double px = x + c * radius * OUT[o], pz = z + s * radius * OUT[o];
                boolean fits = land.room(px, pz) >= wide;
                open |= fits;
                cost[i][o] = fits ? (OUT[o] - 1) * (OUT[o] - 1) * 5 : NONE;
                high[i][o] = land.at(px, pz);
            }
            if (!open) return null;
        }
        // from every place it can begin at, the cheapest way round that comes back to it
        Found best = null;
        for (int from = 0; from < OUT.length; from++) {
            if (cost[0][from] >= NONE) continue;
            double[] sum = new double[OUT.length];
            Arrays.fill(sum, NEVER);
            sum[from] = cost[0][from];
            int[][] came = new int[N + 1][OUT.length];
            for (int i = 1; i <= N; i++) {
                double[] next = new double[OUT.length];
                for (int to = 0; to < OUT.length; to++) {
                    double least = NEVER;
                    for (int o = 0; o < OUT.length; o++) {
                        double d = OUT[to] - OUT[o], v = sum[o] + d * d * 260 + Math.abs(high[i % N][to] - high[i - 1][o]) * .10;
                        if (v >= least) continue;
                        least = v;
                        came[i][to] = o;
                    }
                    next[to] = least + cost[i % N][to];
                }
                sum = next;
            }
            if (sum[from] >= NONE / 10 || best != null && base + sum[from] >= best.cost) continue;
            double[] out = new double[N];
            for (int i = N, o = from; i > 0; i--) out[i - 1] = OUT[o = came[i][o]];
            best = new Found(base + sum[from], x, z, radius, out);
            if (land.flat()) break;
        }
        return best;
    }
    private static Line drawn(Found f) {
        double[] out = f.out;
        for (int pass = 0; pass < 4; pass++) {
            double[] now = new double[N];
            for (int i = 0; i < N; i++) now[i] = (out[(i + N - 1) % N] + out[i] * 2 + out[(i + 1) % N]) / 4;
            out = now;
        }
        List<double[]> all = new ArrayList<>();
        for (int i = 0; i <= FINE; i++) {
            double at = i % FINE * N / (double) FINE, u = at - Math.floor(at), g = i * TAU / FINE;
            int j = (int) at;
            double p = out[(j + N - 1) % N], q = out[j], r = out[(j + 1) % N], s = out[(j + 2) % N];
            double v = f.round * .5 * (2 * q + (r - p) * u + (2 * p - 5 * q + 4 * r - s) * u * u + (3 * q - p - 3 * r + s) * u * u * u);
            all.add(new double[]{f.x + Math.cos(g) * v, f.z + Math.sin(g) * v});
        }
        return new Line(all);
    }
}
