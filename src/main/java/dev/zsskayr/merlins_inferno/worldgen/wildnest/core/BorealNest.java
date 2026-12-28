package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;
import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff.*;

import java.util.List;

/** Boreal: shelves in the cold walls round a glacier, each behind blades of ice raised against the wind. */
final class BorealNest {
    /** The halls: from which nest to which, and how far round to the back of each they leave it. */
    private static final double[][][] HALLS = {{}, {{1, 0, .9, 1.0}, {0, 2, 1.0, .9}}, {{3, 1, .9, .9}, {1, 0, .9, 1.0}, {0, 2, 1.0, .9}, {2, 4, .9, .1}, {5, 4, .9, 1.2}}};

    private final int size, R, H, RR, far;
    private final double high, g;
    private final NestLand w;
    private final Waves n, m;
    private final Pieces floes;
    /** Beside which nests a rock stands to look out from. */
    private final boolean[] look;

    private BorealNest(int size, int seed) {
        this.size = size;
        this.R = new int[]{82, 112, 132}[size]; this.H = new int[]{88, 106, 136}[size]; this.RR = new int[]{34, 46, 60}[size]; this.far = new int[]{62, 90, 116}[size];
        this.high = new int[]{58, 76, 96}[size]; this.g = RR / 60.0;
        this.w = new NestLand(R, H, seed); w.halls = far; this.n = w.n; this.m = w.m; this.floes = new Pieces(seed + 2, 7.5);
        switch (size) {
            case 0 -> { bed(2, -29, 36, 60, 1, 1, FRONT); look = new boolean[1]; }
            case 1 -> { bed(0, -37, 54, 320, 2, 1, FRONT); bed(-38, -14, 30, 70, 1, -1, .5); bed(40, -10, 38, 55, 1, 1, PI - .5); look = new boolean[]{false, false, true}; }
            default -> {
                bed(0, -48, 72, 1200, 2, 1, FRONT); bed(-52, -22, 53, 600, 1, -1, .55); bed(54, -20, 58, 420, 2, 1, PI - .55);
                bed(-72, 24, 38, 80, 1, -1, .2); bed(74, 24, 38, 180, 1, 1, PI - .2); bed(30, -44, 34, 60, 1, 1, FRONT + .2);
                look = new boolean[]{false, true, true, false, false, false};
            }
        }
    }
    static NestLand grow(int size, int seed) { return new BorealNest(size, seed).grow(); }

    private void bed(int x, int z, int y, int days, int eggs, int side, double facing) {
        Bed b = new Bed(x, y, z, days, eggs, side).looking(facing);
        b.length = 17 * grown(days); b.wide = Math.max(size > 0 ? 11 : 10, b.length * .60);
        w.beds.add(b);
    }

    /** Its back goes down to the land about it, ribbed like a mountain and nowhere a wall. */
    private double fall(double x, double z) {
        double r = hypot(x, z);
        if (r == 0) r = 1;
        double rib = Math.abs(n.at(x / r * 4.2, 4 + r / 90, z / r * 4.2)), q = r + 13 * (rib - .28) * smooth((r - far * .62) / 20), u = hold((q - far * .80) / (R - 4 - far * .80), 0, 1);
        return (1 - .20 * smooth((q - far * .60) / (far * .22))) * pow(1 - u, 1.15);
    }
    private double wall(double x, double z) { return hypot(x, z + 2) - RR - Math.max(0, z + 2) * .62 + 5 * n.at(x / 18, 1, z / 18); }
    private double ice(double x, double z) { return 4 + 9 * g - Math.abs(x + 6 * g * sin(z / 24 / g)) + Math.max(0, -z - 20 * g) * .16; }
    private Stuff patch(int x, int y, int z) { double p = n.at(x / 10.0, y / 9.0, z / 10.0); return p > .36 ? TUFF : p < -.40 ? BASALT : DEEPSLATE; }
    private Stuff cold(int x, int y, int z, char axis, double t) { return t <= .55 && m.at(x / 2.4, y / 3.0, z / 2.4) > -.25 ? BLUE_ICE : PACKED_ICE; }

    private NestLand grow() {
        w.land((x, z) -> {
            double s = wall(x, z), low = 5 + 2.2 * n.at(x / 13, 3, z / 13) + Math.max(0, -z) * .16;
            return s < 0 ? z > 34 * g + 5 * n.at(x / 14, 5, 1) ? 3 : low + 3 * smooth((s + 7) / 7) : low;
        });
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double s = wall(x, z);
            if (s < -6) continue;
            double t = 6 + (high + Math.min(26, s * .5) - high * .35 * smooth((z - 6.0) / RR) - 6) * fall(x, z) + 5 * n.at(x / 17.0, 6, z / 17.0) + 2 * n.at(x / 6.0, 7, z / 6.0);
            for (int y = 3; y < Math.min(H - 3, t); y++) if (s + 2.8 * n.at(x / 6.5, y / 5.0, z / 6.5) + 1.5 * n.at(x, y / 3.2, 3) > (y - 5) * .13) w.set(x, y, z, ROCK);
        }
        for (Bed b : w.beds) shelf(b);
        w.paint(this::skin);
        glacier();
        for (int i = 0; i < w.beds.size(); i++) dress(w.beds.get(i), look[i]);
        halls();
        w.paint((x, y, z, up) -> up && w.wide(x, y, z) > 20 ? SNOW : patch(x, y, z));
        w.lie();
        w.grounds(false);
        w.over(this::plant);
        return w.finish();
    }

    private void shelf(Bed b) {
        double fx = cos(b.facing), fz = sin(b.facing);
        w.stack(new NestLand.Stack(b.x - fx * 2, b.z - fz * 2, Math.max(3, b.y - Shapes.round(12 + b.wide * 1.5)), b.y, 1.7, 0, 10, t -> (b.wide + 3.4) * pow(t, .62)));
        w.round(b.x, b.z, b.wide + 3.2, (x, z, d, t) -> {
            double c = d / (b.wide + 3.4);
            int ceiling = b.y + 5 + Shapes.round((9 + b.wide * .8) * Math.sqrt(Math.max(0, 1 - c * c)) + n.at(x / 4.0, 2, z / 4.0));
            for (int y = b.y + 1; y < ceiling; y++) w.set(x, y, z, AIR);
            for (int y = b.y - 2; y <= b.y; y++) w.set(x, y, z, ROCK);
        });
        for (int d = 0; d < 30; d++) w.round(b.x + fx * (b.wide + d), b.z + fz * (b.wide + d), b.wide * .9, (x, z, e, t) -> { for (int y = b.y + 1; y < H; y++) w.set(x, y, z, AIR); });
    }

    private Stuff skin(int x, int y, int z, boolean up) {
        if (y <= 3 && up && wall(x, z) < 0) {
            Pieces.Piece p = floes.at(x, z);
            return p.edge() > 1.1 ? p.id() > .75 ? PACKED_ICE : SNOW : WATER;
        }
        if (up && (wall(x, z) > -3 && y < high - 8 ? n.at(x / 13.0, y / 11.0, z / 13.0) > .40 && w.wide(x, y, z) > 9 : w.wide(x, y, z) > 7)) return SNOW;
        double f = n.at((x + z * .6) / 5.5, 4, (z - x * .6) / 5.5), l = m.at(x / 9.0, 3, z / 9.0);
        if (f > .44 && l > -.25 && y < high) return m.at(x / 3.0, y / 9.0, z / 3.0) > .1 ? BLUE_ICE : PACKED_ICE;
        return patch(x, y, z);
    }

    private void glacier() {
        for (int x = -R; x <= R; x++) for (int z = -RR - 6; z <= 46 * g; z++) {
            double q = ice(x, z) + 2 * n.at(x / 6.0, 1, z / 6.0);
            if (q <= 0) continue;
            double h = 5 + Math.max(0, 30 * g - z) * .28 + Math.min(q * 1.1, 7 * g) + (z < -34 * g ? (-34 * g - z) * 1.3 : 0) + 1.6 * n.at(x / 4.0, 3, z / 4.0), c = Math.abs(n.at(x / 11.0, 8, z / 3.6));
            for (int y = 2; y <= h; y++) {
                if (w.full(x, y, z) && !(y > h - 3 && w.get(x, y, z) != DEEPSLATE)) continue;
                if (y > h - 3 && c < .10 && z > -34 * g) { w.set(x, y, z, AIR); continue; }
                w.set(x, y, z, y > h - 1 ? c < .4 ? PACKED_ICE : SNOW : m.at(x / 4.0, y / 6.0, z / 4.0) > 0 ? BLUE_ICE : PACKED_ICE);
            }
        }
    }

    private void dress(Bed b, boolean lookout) {
        double r = b.wide + 1.6;
        int c = 11 + Shapes.round(b.wide * .8);
        w.round(b.x, b.z, b.wide + 3.4, (x, z, d, t) -> {
            double a = apart(t, b.facing);
            int h = d < b.wide ? 0 : Shapes.round((d - b.wide) * .9 * smooth((a - .7) / .5) + .6 * n.at(x / 3.0, 4, z / 3.0));
            if (!w.full(x, b.y - 1, z)) return;
            for (int y = b.y; y <= b.y + h; y++) w.set(x, y, z, d > b.wide - 2 && n.at(x / 3.0, 6, z / 3.0) > .35 ? PACKED_ICE : SNOW);
        });
        for (int i = 0; i < c; i++) {
            double s = (double) i / (c - 1) - .5, a = b.facing + PI + s * 4.0 + (w.dice.next() - .5) * .14, k = 1 - Math.abs(s) * 1.5, l = (3 + b.wide * 1.1) * (.34 + .80 * k) * (.72 + .5 * w.dice.next()), x = b.x + cos(a) * r, z = b.z + sin(a) * r;
            double[] way = {-cos(a) * (.18 + .16 * w.dice.next()) + (w.dice.next() - .5) * .3, 1, -sin(a) * (.18 + .16 * w.dice.next()) + (w.dice.next() - .5) * .3};
            w.spike(x, b.y, z, way, l, 1.25 + b.wide * .10, this::cold);
            if (i % 2 == 1 && Math.abs(s) > .16) w.spike(b.x + cos(a) * (r + 1.2), b.y, b.z + sin(a) * (r + 1.2), new double[]{cos(a) * .85, .75, sin(a) * .85}, l * .55, .7 + b.wide * .05, this::cold);
        }
        // what ran over the edge and froze there
        for (int i = 0; i < 130 + b.wide * 26; i++) {
            double a = b.facing + (w.dice.next() - .5) * 3.6, o = b.wide + 1 + w.dice.next() * 3.4;
            int x = Shapes.round(b.x + cos(a) * o), z = Shapes.round(b.z + sin(a) * o), y = b.y;
            while (y > 4 && !w.full(x, y, z) && y > b.y - 4) y--;
            if (!w.full(x, y, z)) continue;
            while (y > 4 && w.full(x, y - 1, z)) y--;
            double v = w.dice.next();
            int l = 2 + Shapes.round((3 + b.wide * .8) * (v * v) * (1 - Math.abs(apart(a, b.facing)) / 2.4));
            for (int j = 1; j <= l; j++) w.add(x, y - j, z, j > l * .6 ? PACKED_ICE : BLUE_ICE);
        }
        if (lookout) lookout(b);
        w.family(b);
    }
    private void lookout(Bed b) {
        double a = b.facing - b.side * 1.12, o = b.wide + 3.5 + b.wide * .55, x = b.x + cos(a) * o, z = b.z + sin(a) * o, q = 3.5 + b.wide * .45;
        int y = b.y - 2;
        w.stack(new NestLand.Stack(x, z, Math.max(3, y - 14 - Shapes.round(b.wide)), y, 1.3, 0, 10, t -> q * pow(t, .6)));
        w.round(x, z, q + 3, (i, k, d, t) -> {
            for (int j = y + 1; j < y + 9 + b.wide; j++) if (w.full(i, j, k) && d < q && b.from(i, k) > b.wide + 1) w.set(i, j, k, AIR);
            for (int j = 3; j <= y; j++) if (w.get(i, j, k) == ROCK) w.set(i, j, k, j == w.top(i, k, y) ? SNOW : patch(i, j, k));
        });
    }

    /** What a gallery is lined with: clear ice. */
    private Stuff shell(int x, int y, int z, double e, double d, int over, boolean mouth) {
        double p = n.at(x / 9.0, y / 7.0, z / 9.0), q = m.at(x / 4.5, y / 4.5, z / 4.5);
        if (over == 0 && e < 1) return p > .22 ? PACKED_ICE : q > .5 && d > 1.7 ? BLUE_ICE : SNOW;
        if (over < 0 && !mouth) return null;
        double edge = 1.24 + .14 * q + .10 * p;
        if (over < 0) {
            double v = .5 + .5 * n.at(x / 2.6, 5, z / 2.6);
            return -over < 2 + 8 * (v * v) ? q > 0 ? BLUE_ICE : PACKED_ICE : null;
        }
        return e < edge ? q > -.05 ? BLUE_ICE : PACKED_ICE : e < edge + .09 ? TUFF : null;
    }

    private void halls() {
        List<Bed> beds = w.beds;
        for (double[] h : HALLS[size]) {
            Bed a = beds.get((int) h[0]), b = beds.get((int) h[1]);
            NestLand.Keep others = (x, y, z) -> beds.stream().anyMatch(q -> q != a && q != b && y < q.y && q.from(x, z) < q.wide + 3);
            NestLand.Bored bored = w.hall(a, b, (x, z, y) -> wall(x, z) - (y - 5) * .13, new NestLand.Bore(h[2], h[3], d -> new double[]{2.66 * grown(d), 2.93 * grown(d)}, true, others, this::shell));
            NestLand.Hall hall = bored.hall();
            for (double l = a.wide + 6; l < bored.length() - b.wide - 4; l += 1.2 + w.dice.next() * 1.4) {
                NestLand.Spot c = hall.at(l);
                double o = (w.dice.next() < .5 ? -1 : 1) * c.wide() * (.62 + .3 * w.dice.next()), x = c.x() + c.outX() * o, z = c.z() + c.outZ() * o;
                int y = c.y() + 3;
                while (y < c.y() + c.high() * 1.3 && !w.full(Shapes.round(x), y, Shapes.round(z))) y++;
                if (w.full(Shapes.round(x), y, Shapes.round(z))) w.spike(x, y + .5, z, new double[]{0, -1, 0}, 1 + c.high() * .36 * pow(w.dice.next(), 1.5), .75, this::cold);
            }
            // pillars of ice where the rock over them still reaches out
            for (double l = a.wide + hall.at(0).wide() + 9; l < bored.length() - b.wide - 10; l += 19 + w.dice.next() * 6) pillar(hall.at(l));
        }
    }
    private void pillar(NestLand.Spot c) {
        for (double o : new double[]{c.wide() + 2.2, c.wide() + .8}) {
            double x = c.x() + c.outX() * o, z = c.z() + c.outZ() * o;
            int i = Shapes.round(x), k = Shapes.round(z), low = c.y() + 2, up = c.y() + 3;
            while (low > c.y() - 5 && !w.full(i, low, k)) low--;
            while (up < c.y() + c.high() * 2.1 && !w.full(i, up, k)) up++;
            if (low <= c.y() - 5 || up - low < 6 || !w.full(i, up, k)) continue;
            double wide = 1.1 + .5 * w.dice.next();
            for (int y = low - 1; y <= up + 1; y++) {
                double t = hold((double) (y - low) / (up - low), 0, 1), r = wide + 2.3 * pow(Math.abs(2 * t - 1), 3) + .5 * n.at(x, y / 3.0, z);
                int at = y;
                w.round(x, z, r, (p, q, d, s) -> { if (!w.full(p, at, q)) w.set(p, at, q, cold(p, at, q, 'y', .3)); });
            }
            return;
        }
    }

    /** Firs with snow on them. */
    private void plant(int x, int y, int z, Stuff on) {
        if (on != SNOW || y <= 4 || w.dice.next() < .986 || w.steep(x, z, y) > 4 || w.beds.stream().anyMatch(b -> b.from(x, z) < b.wide * 2 + 6) || ice(x, z) > -3 || w.glade(x, z)) return;
        w.growth(x, z, () -> fir(x, y, z));
    }
    private void fir(int x, int y, int z) {
        int h = 8 + w.dice.below(7);
        for (int j = 1; j < h; j++) w.set(x, y + j, z, SPRUCE_Y);
        for (int j = 2; j <= h + 1; j++) {
            double r = (1 - (double) (j - 2) / h) * 3.1 * (j % 2 == 1 ? 1 : .68) + .4;
            int up = j;
            w.round(x, z, r, (i, k, d, t) -> {
                w.add(i, y + up, k, LEAF_FIR);
                if ((up % 2 == 1 || up > h - 1) && w.get(i, y + up + 1, k) == AIR && w.dice.next() < .7 && d > .7) w.add(i, y + up + 1, k, LEAF_FIR);
            });
        }
        w.set(x, y + h + 2, z, SNOW);
        for (int i = -4; i < 5; i++) for (int k = -4; k < 5; k++) for (int j = h + 3; j > 1; j--) {
            Stuff b = w.get(x + i, y + j, z + k);
            if (b == AIR) continue;
            if (b.shape == Shape.LEAF && hash(x + i, j, z + k, 3) < .62) w.set(x + i, y + j, z + k, SNOW);
            break;
        }
    }
}
