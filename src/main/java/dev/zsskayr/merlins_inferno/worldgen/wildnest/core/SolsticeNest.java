package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;
import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff.*;

import java.util.ArrayList;
import java.util.List;

/** Solstice: a volcano of pale stone by the sea, its crater a deep dark well with a lake of lava at the bottom and nests in its walls all the way round. */
final class SolsticeNest {
    private static final double LEAN = .11, GAP = -2.78;
    /** Which way from the middle, how high, how many days old, eggs, side. */
    private static final double[][][] BEDS = {{{.06, 26, 60, 1, 1}}, {{0, 40, 320, 2, 1}, {-1.5, 25, 70, 1, -1}, {1.45, 30, 50, 1, 1}},
            {{0, 55, 1200, 2, 1}, {-1.02, 45, 600, 1, -1}, {1.0, 41, 420, 2, 1}, {-1.92, 34, 90, 1, -1}, {1.86, 31, 200, 1, 1}, {2.62, 26, 60, 1, 1}}};
    private static final double[][][] HALLS = {{}, {{1, 0, 1.15, 1.2}, {0, 2, 1.2, 1.15}}, {{3, 1, 1.1, 1.2}, {1, 0, 1.2, 1.2}, {0, 2, 1.2, 1.2}, {2, 4, 1.2, 1.2}, {4, 5, 1.2, 1.2}}};
    private static final double[][] FALLS = {{2.3}, {-.62, .74}, {-.50, .52, -1.48, 2.24}};

    private final int size, R, H, RR;
    private final double high, crest;
    private final NestLand w;
    private final Waves n, m;
    private final List<Bed> beds;
    private final double[] roof;

    private SolsticeNest(int size, int seed) {
        this.size = size;
        this.R = new int[]{84, 122, 132}[size]; this.H = new int[]{84, 106, 128}[size]; this.RR = new int[]{25, 39, 52}[size];
        this.high = new int[]{50, 70, 92}[size]; this.crest = RR + LEAN * high;
        this.w = new NestLand(R, H, seed); this.n = w.n; this.m = w.m; this.beds = w.beds;
        for (double[] b : BEDS[size]) {
            double length = 11 * grown(b[2]), wide = Math.max(size > 0 ? 9.6 : 8, length * .69), q = RR + LEAN * b[1] + wide * .92;
            Bed bed = new Bed(sin(b[0]) * q, b[1], -2 - cos(b[0]) * q, (int) b[2], (int) b[3], (int) b[4]).looking(atan2(cos(b[0]), -sin(b[0])));
            bed.wide = wide; bed.length = length;
            beds.add(bed);
        }
        this.roof = beds.stream().mapToDouble(b -> 6.5 + b.wide * .88).toArray();
    }
    static NestLand grow(int size, int seed) { return new SolsticeNest(size, seed).grow(); }

    // how deep in the rock of the crater's wall a place is, and how high the mountain stands there: highest at the back, lowest where it looks out to sea
    private double wall(double x, double z) { return hypot(x, z + 2) - RR + 3.4 * n.at(x / 17, 1, z / 17) + 1.6 * n.at(x / 6.5, 5, z / 6.5); }
    private double front(double x, double z) { return smooth((cos(atan2(x, z + 2)) + .25) / 1.2); }
    private static double turn(double x, double z) { return atan2(x, -(z + 2)); }
    private double rim(double x, double z) {
        double t = turn(x, z), gap = smooth(1.25 - apart(t, GAP) / .30);
        return high * (1.03 - .36 * front(x, z) - .20 * gap) + high * .085 * n.at(cos(t) * 2.4, 6, sin(t) * 2.4) + 2.5 * n.at(x / 8, 6, z / 8);
    }
    private double slope(double x, double z) {
        double r = hypot(x, z + 2), f = front(x, z), wide = beds.getFirst().wide * 1.75 * (1 - .35 * f) + 3, out = Math.max(0, r - crest - wide * .5), top = rim(x, z), t = turn(x, z);
        double rib = n.at(cos(t) * R / 21, 2 + r / 60, sin(t) * R / 21), gully = 1 + .24 * smooth(1 - Math.abs(rib) * 1.9) + .07 * n.at(x / 7, 3, z / 7), k = (R * (.80 - .20 * f) - crest) * .54;
        return 4 + (top - 4) * StrictMath.exp(-pow(Math.max(0, out - wide * .5) * gully / k, 1.25)) - Math.max(0, r - R * (.70 - .08 * f)) * .22 * smooth(f * 2.2);
    }
    /** Where the lava once ran over the lowest place of the rim and down to the sea, and set there. */
    private double flow(double x, double z) {
        double r = hypot(x, z + 2), t = turn(x, z) - GAP - .10 * sin(r / 13) - .05 * n.at(r / 6, 1, 2), wide = (3.2 + RR * .10 + (r - crest) * .10) * (1 + .3 * n.at(x / 6, 5, z / 6));
        return wide - Math.abs(atan2(sin(t), cos(t))) * r;
    }
    private double lake(double x, double z) { return RR * .60 + 3 * n.at(x / 9, 4, z / 9) - hypot(x, z + 2); }

    private record Hollow(double e, double along, double across) {}
    /** Where in the hollow of a nest a place is: under 1 is air, 1 its wall. */
    private Hollow hollow(int b, int x, int y, int z) {
        Bed q = beds.get(b);
        double c = cos(q.facing), d = sin(q.facing), i = x - q.x, k = z - q.z, t = i * c + k * d, u = -i * d + k * c, h = Math.max(0, y - q.y), away = t < 0 ? hypot(t, u) : Math.abs(u), e = smooth(t / q.wide);
        double wide = mix(q.wide + 1.6, q.wide * 1.02 + 1, e) + (h > 1 ? .8 * n.at(x / 4.0, y / 4.0, z / 4.0) : 0), tall = roof[b] * mix(1, .86, e) + 1.3 * n.at(x / 5.0, 2, z / 5.0);
        return new Hollow(arch(away / wide, h / tall), t, u);
    }

    private NestLand grow() {
        w.land((x, z) -> {
            double s = wall(x, z);
            if (s < 2) return lake(x, z) > 0 ? 5 : 6 + Math.max(0, s + RR * .22) * .55 + 1.2 * n.at(x / 5, 3, z / 5);
            double h = slope(x, z);
            return Math.max(1, h < 4 + 2 * n.at(x / 13, 4, z / 13) ? h - 1 : 3);
        });
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double s = wall(x, z);
            if (s < -6) continue;
            double t = slope(x, z) + 1.6 * n.at(x / 6.0, 7, z / 6.0) + (hypot(x, z) > crest - 2 ? 1.6 * smooth(flow(x, z) / 2.5) : 0), sway = 2.5 * n.at(x / 26.0, 3, z / 26.0);
            for (int y = 1; y < Math.min(H - 6, t); y++) {
                double bed = n.at(4, (y + sway) / 3.4, 9);
                if (s + 1.5 * n.at(x / 6.5, y / 7.0, z / 6.5) + 1.7 * bed > (y - 5) * LEAN + 3.4 * smooth((y - t + 7) / 7)) w.set(x, y, z, ROCK);
            }
        }
        for (int i = 0; i < beds.size(); i++) hollowOut(i);
        crack();
        w.paint(this::skin);
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            if (wall(x, z) < 0) {
                double l = lake(x, z);
                if (l > 0) w.set(x, 5, z, l < 1.6 || m.at(x / 4.0, 8, z / 4.0) > .55 ? MAGMA : LAVA);
                continue;
            }
            for (int y = 2; y < 4; y++) if (w.get(x, y, z) == AIR && hypot(x, z) > crest) w.set(x, y, z, slope(x, z) > -3.5 + 2 * n.at(x / 9.0, 8, z / 9.0) ? SHOAL : SEA);
        }
        falls();
        for (int i = 0; i < beds.size(); i++) dress(i);
        halls();
        w.paint(this::skin);
        w.lie();
        w.grounds(true);
        w.over(this::plant);
        return w.finish();
    }

    private void hollowOut(int i) {
        Bed b = beds.get(i);
        double c = cos(b.facing), d = sin(b.facing), lip = b.wide * .92;
        w.stack(new NestLand.Stack(b.x + c * lip * .9, b.z + d * lip * .9, Math.max(3, b.y - Shapes.round(9 + b.wide * 1.2)), b.y, 1.6, 0, 10, t -> (b.wide * .98 + 1) * pow(t, .55)));
        int q = Shapes.round(b.wide * 2 + 26);
        for (int x = b.x - q; x <= b.x + q; x++) for (int z = b.z - q; z <= b.z + q; z++) {
            if (hollow(i, x, b.y + 1, z).along > b.wide * 2 + 22) continue;
            for (int y = b.y + 1; y < b.y + roof[i] + 3; y++) if (hollow(i, x, y, z).e < 1) w.set(x, y, z, AIR);
            if (b.from(x, z) < b.wide + 3) for (int y = b.y - 3; y <= b.y; y++) w.set(x, y, z, ROCK);
        }
    }

    private void cut(double x, int y, double z, int high) {
        for (int[] o : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) {
            int i = Shapes.round(x) + o[0], k = Shapes.round(z) + o[1];
            for (int j = 0; j < high; j++) w.set(i, y + j, k, AIR);
            for (int j = 1; j < 4; j++) if (!w.full(i, y - j, k)) w.set(i, y - j, k, ROCK);
        }
    }
    /**
     * A crack in the slope, through the mountain and into the lowest nest: for a person, and for no wyvern. A path leads up
     * to it, round the mountain and never steeper than one can walk.
     */
    private void crack() {
        Bed b = beds.getFirst();
        for (Bed q : beds) if (q.y < b.y) b = q;
        double vx = -cos(b.facing), vz = -sin(b.facing), x = 0, z = 0;
        int y = b.y + 1;
        for (double l = b.wide * .7; l < 110; l += .5) {
            double bend = 2.6 * sin(Math.max(0, l - b.wide) / 6.5) + n.at(l / 5, 3, 1);
            x = b.x + vx * l - vz * bend; z = b.z + vz * l + vx * bend;
            if (l > b.wide + 6 && w.top(Shapes.round(x), Shapes.round(z)) < y + 3) break;
            cut(x, y, z, n.at(l / 4, 1, 7) > .1 ? 7 : 4);
        }
        int span = 2 * R + 1;
        short[] land = new short[span * span];
        for (int i = -R; i <= R; i++) for (int k = -R; k <= R; k++) land[(k + R) * span + i + R] = (short) w.top(i, k);
        List<double[]> trod = new ArrayList<>();
        double was = Double.NaN, h = y, side = Math.signum(sin(turn(x, z) - GAP));
        if (side == 0) side = 1;
        for (int k = 0; k < 220 && h > 6; k++) {
            double out = atan2(z + 2, x), least = 1e9, bx = x, bz = z, bt = was;
            for (int c = 0; c < 13; c++) {
                double t = out + side * (-.35 + c * .16), i = x + cos(t) * .8, j = z + sin(t) * .8;
                int on = land(land, i, j);
                double d = Math.abs(on + 1 - (h - .3)) + (on < 4 ? 20 : 0) + (trodden(trod, k - 7, i, j) ? 30 : 0) + (Double.isNaN(was) ? 0 : apart(t, was) * .8) + (hypot(i, j) > R * .82 ? 9 : 0);
                if (d < least) { least = d; bx = i; bz = j; bt = t; }
            }
            x = bx; z = bz; was = bt;
            trod.add(new double[]{x, z});
            h += hold(land(land, x, z) + 1 - h, -.42, .3);
            cut(x, Shapes.round(h), z, 4);
        }
    }
    private int land(short[] land, double x, double z) { return land[(Shapes.round(z) + R) * (2 * R + 1) + Shapes.round(x) + R]; }
    private static boolean trodden(List<double[]> trod, int before, double x, double z) {
        for (int i = 0; i < before && i < trod.size(); i++) if (hypot(trod.get(i)[0] - x, trod.get(i)[1] - z) < 5) return true;
        return false;
    }

    private Stuff skin(int x, int y, int z, boolean up) {
        double p = n.at(x / 11.0, y / 8.0, z / 11.0), q = m.at(x / 5.0, y / 5.0, z / 5.0);
        for (int i = 0; i < beds.size(); i++) {
            Bed b = beds.get(i);
            double d = b.from(x, z);
            if (d > b.wide * 2 + 16 || y > b.y + roof[i] * 1.6 || y < b.y - b.wide * 2.4 - 6) continue;
            Hollow h = hollow(i, x, Math.max(y, b.y), z);
            double e = h.e, edge = 1.17 + .13 * q + .10 * p;
            if (y >= b.y && e < 1.0 && up) {
                double c = Math.abs(n.at(x / 5.5, 3, z / 5.5));
                if (d < b.wide * 1.05) {
                    if (c < .08 && d > 2) return d < b.wide * .8 && c < .035 ? LAVA : MAGMA;
                    if (hypot(x - b.x - cos(b.facing) * b.wide * .5, z - b.z - sin(b.facing) * b.wide * .5) < 3.2 && q > .05) return MAGMA;
                }
                return p > .28 ? BLACKSTONE : q > .42 ? OBSIDIAN : SMOOTH_BASALT;
            }
            if (y >= b.y && e < edge) return q > -.05 ? OBSIDIAN : p > .1 ? SMOOTH_BASALT : BLACKSTONE;
            if (y >= b.y && e < edge + .10) return p > 0 ? TUFF : SMOOTH_BASALT;
            if (y < b.y && h.along > 0 && Math.abs(h.across) < b.wide * 1.3) {
                double v = .5 + .5 * n.at(h.across / 3.1 + b.x, 5, b.z), l = 3 + b.wide * 1.9 * pow(v, 2.2) * hold(1.35 - Math.abs(h.across) / b.wide, 0, 1), gone = b.y - y;
                if (gone < l * .66) return q > -.1 ? OBSIDIAN : BLACKSTONE;
                if (gone < l) return p > .1 ? SMOOTH_BASALT : BLACKSTONE;
                if (gone < l + 2) return TUFF;
            }
        }
        double s = wall(x, z) - (y - 5) * LEAN, brim = rim(x, z) - 7 + 5 * p + 2.5 * q, band = n.at(3, (y + 2.5 * n.at(x / 26.0, 3, z / 26.0)) / 3.4, 8);
        if (s < 5 + 2 * q && y < brim) {
            if (y < 7 && s < -1) return m.at(x / 6.0, 2, z / 6.0) > .30 ? MAGMA : q > .1 ? BLACKSTONE : SMOOTH_BASALT;
            return y > brim - 5 ? band > .1 ? TUFF : ANDESITE : band > .46 ? TUFF : band < -.52 ? BLACKSTONE : p > .42 ? DEEPSLATE : SMOOTH_BASALT;
        }
        double f = s > -1 && y > 1 ? flow(x, z) + 1.2 * q : -9;
        if (f > 0) {
            double c = Math.abs(n.at(x / 5.0, 8, z / 5.0));
            return f > 2.6 && c < .07 && y > 4 ? c < .025 && y > 9 ? LAVA : MAGMA : p > .25 ? BLACKSTONE : q > .45 ? TUFF : SMOOTH_BASALT;
        }
        if (y <= 5) return SAND;
        if (up && w.wide(x, y, z) > 8 && n.at(x / 15.0, 1, z / 15.0) + .35 * n.at(x / 5.0, 2, z / 5.0) > (y < 22 ? -.60 : mix(-.30, .42, smooth((y - 22) / (high * .62))))) return GRASS_SUMMER;
        return band > .50 ? WHITE_TERRACOTTA : p > .34 ? DIORITE : CALCITE;
    }

    /** Lava that breaks out of the wall and falls into the lake. */
    private void falls() {
        for (double a : FALLS[size]) {
            int top = Shapes.round(high * (.34 + .16 * w.dice.next()));
            for (int y = top; y > 5; y--) for (int o = -1; o < 2; o++) {
                double t = a + (o + .8 * n.at(y / 6.0, a, 3)) / RR, r = RR * .5;
                while (r < R && !w.full(Shapes.round(sin(t) * r), y, Shapes.round(-2 - cos(t) * r))) r += .4;
                int x = Shapes.round(sin(t) * r), z = Shapes.round(-2 - cos(t) * r);
                if (o != 0 && y > top - 3 || beds.stream().anyMatch(b -> b.from(x, z) < b.wide + 4)) continue;
                w.set(x, y, z, o != 0 && m.at(y / 3.0, o, a) > -.1 ? MAGMA : LAVA);
            }
        }
    }

    private Stuff glass(int i, int j, int k, double from, double t) { return t > from ? GLASS : m.at(i / 3.0, j / 4.0, k / 3.0) > .3 ? BLACKSTONE : OBSIDIAN; }

    /** Glass that ran down the mouth and set: long at the sides, short where they come and go. */
    private void dress(int at) {
        Bed b = beds.get(at);
        double cx = cos(b.facing), cz = sin(b.facing);
        int c = 9 + Shapes.round(b.wide * .9);
        for (int i = 0; i < c; i++) {
            double u = ((double) i / (c - 1) * 2 - 1) * b.wide * .98 + (w.dice.next() - .5) * 1.5, t = b.wide * (.55 + .75 * w.dice.next()), x = b.x + cx * t - cz * u, z = b.z + cz * t + cx * u;
            int y = b.y + 2;
            while (y < b.y + roof[at] + 6 && !w.full(Shapes.round(x), y, Shapes.round(z))) y++;
            if (y >= b.y + roof[at] + 5) continue;
            double s = Math.abs(u) / b.wide, l = Math.min(y - b.y - 1, (1.2 + roof[at] * .46 * pow(s, 1.6)) * (.6 + .8 * w.dice.next()));
            double[] way = {(w.dice.next() - .5) * .12, -1, (w.dice.next() - .5) * .12};
            w.spike(x, y + .5, z, way, l, .5 + l * .10, (i_, j, k, a, v) -> glass(i_, j, k, .72, v));
        }
        for (int i = 0; i < 5 + b.wide / 4; i++) {
            double a = b.facing + PI + (w.dice.next() - .5) * 2.6, r = b.wide * .94, l = (1.6 + b.wide * .30) * (.5 + w.dice.next());
            w.spike(b.x + cos(a) * r, b.y, b.z + sin(a) * r, new double[]{-cos(a) * .35, 1, -sin(a) * .35}, l, .5 + l * .14, (i_, j, k, x, v) -> v > .7 ? GLASS : OBSIDIAN);
        }
        w.round(b.x, b.z, b.wide * .95, (x, z, d, t) -> { if (d > b.wide * .7 && w.dice.next() < .06 && w.get(x, b.y, z) == MAGMA) w.add(x, b.y + 1, z, FIRE); });
        w.family(b);
    }

    /** What a hall is lined with: the same molten glass. */
    private Stuff shell(int x, int y, int z, double e, double d, int over, boolean mouth) {
        double p = n.at(x / 9.0, y / 7.0, z / 9.0), q = m.at(x / 4.5, y / 4.5, z / 4.5), c = Math.abs(n.at(x / 5.5, 3, z / 5.5));
        if (over == 0 && e < 1) return d > 1.7 && !mouth && c < .10 ? d > 2.6 && c < .045 ? LAVA : MAGMA : p > .28 ? BLACKSTONE : q > .42 ? OBSIDIAN : SMOOTH_BASALT;
        double edge = 1.24 + .14 * q + .10 * p;
        if (over < 0 && mouth) {
            double v = .5 + .5 * n.at(x / 3.1, 5, z / 3.1), l = 3 + 9 * v * v;
            return -over < l * .7 ? q > -.1 ? OBSIDIAN : BLACKSTONE : -over < l ? SMOOTH_BASALT : null;
        }
        return e < edge ? q > -.05 ? OBSIDIAN : p > .1 ? SMOOTH_BASALT : BLACKSTONE : e < edge + .09 ? TUFF : null;
    }

    private void halls() {
        for (double[] h : HALLS[size]) {
            Bed a = beds.get((int) h[0]), b = beds.get((int) h[1]);
            NestLand.Bored bored = w.hall(a, b, (x, z, y) -> wall(x, z) - (y - 5) * LEAN, new NestLand.Bore(h[2], h[3], d -> new double[]{2.74 * grown(d), 3.02 * grown(d)}, false, null, this::shell));
            for (double l = a.wide + 8; l < bored.length() - b.wide - 6; l += 2.2 + w.dice.next() * 2) {
                NestLand.Spot c = bored.hall().at(l);
                double o = (w.dice.next() < .5 ? -1 : 1) * c.wide() * (.60 + .3 * w.dice.next()), x = c.x() + c.outX() * o, z = c.z() + c.outZ() * o;
                int y = c.y() + 3;
                while (y < c.y() + c.high() * 1.3 && !w.full(Shapes.round(x), y, Shapes.round(z))) y++;
                if (w.full(Shapes.round(x), y, Shapes.round(z))) {
                    double[] way = {(w.dice.next() - .5) * .1, -1, (w.dice.next() - .5) * .1};
                    w.spike(x, y + .5, z, way, 1 + c.high() * .30 * w.dice.next(), .7, (i, j, k, s, v) -> glass(i, j, k, .72, v));
                }
                int i = Shapes.round(c.x() - c.outX() * o), k = Shapes.round(c.z() - c.outZ() * o);
                if (w.get(i, c.y(), k) == MAGMA && w.dice.next() < .5) w.add(i, c.y() + 1, k, FIRE);
            }
        }
    }

    private void plant(int x, int y, int z, Stuff on) {
        if (on != GRASS_SUMMER) return;
        double r = w.dice.next();
        if (r < .22) { w.add(x, y + 1, z, r < .012 ? POPPY : BLADE_SUMMER); return; }
        if (r <= .986 - .006 * n.at(x / 14.0, 6, z / 14.0) || w.steep(x, z, y) >= 4 || w.glade(x, z)) return;
        w.growth(x, z, () -> tree(x, y, z));
    }
    private void tree(int x, int y, int z) {
        if (w.dice.next() < .45) {
            int h = 7 + w.dice.below(6);
            w.set(x, y + 1, z, SPRUCE_Y);
            for (int j = 2; j < h; j++) { int up = y + j; w.round(x, z, .4 + 1.5 * pow(sin(PI * hold((double) j / h, .1, 1)), .8), (i, k, d, t) -> w.add(i, up, k, LEAF_CYPRESS)); }
        } else {
            for (int j = 1; j < 4; j++) w.set(x + (j > 2 ? 1 : 0), y + j, z, OAK_Y);
            w.leaves(x + 1, y + 5, z, 2.9, .72, LEAF_OLIVE);
        }
    }
}
