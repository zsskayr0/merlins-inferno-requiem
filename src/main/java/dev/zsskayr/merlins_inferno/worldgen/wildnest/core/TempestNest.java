package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;
import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Tempest: a storm that turned to stone. Rocks that rise in a spiral about its eye, each with horns bent by the wind that
 * hold a woven nest between them.
 */
final class TempestNest {
    private static final int[][] LINKS1 = {{2, 0}, {1, 0}}, LINKS2 = {{1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 0}};
    /** Rocks nobody lives on: x, z, how high, how wide. */
    private static final double[][][] LONE = {{{-30, 16, 24, 4}, {28, -22, 34, 5}, {32, 20, 17, 5}, {-24, -28, 22, 4}}, {{-10, 44, 20, 4}, {54, -20, 40, 6}, {-48, -28, 34, 6}, {-60, 28, 20, 5}},
            {{-76, 44, 26, 6}, {-80, -20, 46, 6}, {76, -48, 44, 7}, {0, 78, 20, 6}, {88, 8, 26, 5}, {-38, 66, 22, 5}}};

    private final NestLand w;
    private final Waves n, m;
    private final Pieces joints;
    private final int[][] links;
    private final double[][] lone;
    private final Function<String, Tree> trees;

    private TempestNest(int size, int seed, Function<String, Tree> trees) {
        this.w = new NestLand(new int[]{52, 76, 98}[size], new int[]{106, 124, 152}[size], seed); this.n = w.n; this.m = w.m; this.trees = trees;
        this.joints = new Pieces(seed + 3, 4.2); this.lone = LONE[size];
        this.links = size == 0 ? new int[0][] : size == 1 ? LINKS1 : LINKS2;
        switch (size) {
            case 0 -> bed(size, 0, 0, 54, 60, 1, 1, FRONT);
            case 1 -> { bed(size, 6, -20, 72, 300, 2, 1, FRONT); bed(size, -36, 12, 57, 80, 1, -1, 2.5); bed(size, 36, 22, 46, 55, 1, 1, .8); }
            default -> {
                bed(size, 0, -2, 98, 1200, 2, 1, FRONT);
                ring(48, 38, 55, 1, 1); ring(-14, 49, 80, 1, 1); ring(-74, 61, 180, 2, 1); ring(-133, 73, 420, 2, 1); ring(166, 86, 600, 1, -1);
            }
        }
    }
    static NestLand grow(int size, int seed, Function<String, Tree> trees) { return new TempestNest(size, seed, trees).grow(); }

    private void bed(int size, double x, double z, int y, int days, int eggs, int side, double facing) {
        Bed b = new Bed(x, y, z, days, eggs, side).looking(facing);
        b.length = 10.8 * grown(days); b.wide = Math.max(size > 0 ? 8.6 : 7.4, b.length * .66);
        w.beds.add(b);
    }
    private void ring(double degrees, int y, int days, int eggs, int side) {
        double a = degrees * PI / 180;
        bed(2, cos(a) * 63, sin(a) * 63, y, days, eggs, side, a);
    }
    private static double head(Bed b) { return b.wide + 1.2; }
    private static int rows(Bed b) { return 4 + Shapes.round(b.wide / 3.2); }

    /** Twisted, narrow at the waist: each height a little further round than the one under it. */
    private void rock(double x, double z, int to, double r, boolean flat) {
        double lean = w.dice.next() * 6.3, off = r * .5;
        for (int i = 0; i < (flat ? 3 : 1); i++) {
            double a = lean + i * 2.1;
            w.stack(new NestLand.Stack(flat ? x + cos(a) * off : x, flat ? z + sin(a) * off : z, 0, flat && i > 0 ? to - 2 : to, 1.1, 3.4 + r * .16, 24,
                    t -> r * (flat ? .78 : 1) * (t < .5 ? mix(1.5, .72, smooth(t * 2)) : mix(.72, 1, smooth((t - .5) * 2.4))) - (flat ? 0 : smooth((t - .82) * 5.5) * r * .8)));
        }
        if (flat) w.stack(new NestLand.Stack(x, z, Shapes.round(to * .55), to, .8, 3.4, 24, t -> r * mix(.7, 1, smooth(t * 1.3))));
    }

    private Stuff skin(int x, int y, int z, boolean up) {
        double p = n.at(x / 9.0, y / 14.0, z / 9.0), q = m.at(x / 4.0, y / 5.0, z / 4.0);
        if (up && w.wide(x, y, z) > 7 && !(y > 24 && q > .3)) return y > 24 ? p > 0 ? MOSS_BLOCK : MOSSY_COBBLESTONE : n.at(x / 7.0, 8, z / 7.0) > .3 ? PODZOL : GRASS_AUTUMN;
        double s = n.at((x + z) / 15.0, y / 5.0 + atan2(z, x) * 1.6, 7);
        return joints.at(x, z).edge() < .5 && q > -.35 ? DEEPSLATE : s > .46 ? DEEPSLATE : p > .34 ? STONE : p < -.42 ? ANDESITE : y < 18 && q > .35 ? MOSSY_COBBLESTONE : TUFF;
    }

    private NestLand grow() {
        List<Bed> beds = w.beds;
        for (int[] l : links) { door(beds.get(l[0]), beds.get(l[1])); door(beds.get(l[1]), beds.get(l[0])); }
        List<double[]> feet = new ArrayList<>();
        for (Bed b : beds) feet.add(new double[]{b.x, b.z, head(b)});
        for (double[] l : lone) feet.add(new double[]{l[0], l[1], l[3]});
        w.land((x, z) -> {
            double h = 4 + 3.5 * n.at(x / 22, 0, z / 22) + 1.5 * n.at(x / 8, 2, z / 8);
            for (double[] f : feet) h = Math.max(h, 4 + f[2] * 1.5 * (1 - (hypot(x - f[0], z - f[1]) - f[2]) / (f[2] * 1.7)) + 2.5 * n.at(x / 4, 5, z / 4));
            return h;
        });
        for (double[] l : lone) rock(l[0], l[1], (int) l[2], l[3], false);
        for (Bed b : beds) { rock(b.x, b.z, b.y, head(b), true); w.level(b.x, b.y, b.z, b.wide + .4); }
        for (Bed b : beds) horns(b);
        w.paint(this::skin);
        for (Bed b : beds) weave(b);
        // arches of the same stone, from each nest to the next
        NestLand.Path arch = new NestLand.Path((x, y, z) -> { double q = n.at(x / 4.0, 6, z / 4.0); return q > .25 ? MOSS_BLOCK : q > -.2 ? MOSSY_COBBLESTONE : TUFF; }, (x, y, z) -> ROCK,
                (u, e) -> (2.2 + 9 * pow(Math.abs(2 * u - 1), 2.4)) * (1 - .55 * e) + 1);
        for (int[] l : links) w.join(beds.get(l[0]), beds.get(l[1]), d -> new double[]{2.56 * grown(d), 2.82 * grown(d)}, new int[]{0, 4, -4, 8, -8, 12, -12, 16, -16}, List.of(ROCK, TUFF, DEEPSLATE, STONE, ANDESITE), arch);
        fallen();
        w.paint(this::skin);
        w.lie();
        w.grounds(false);
        List<int[]> stood = new ArrayList<>();
        w.over((x, y, z, on) -> plant(x, y, z, on, stood));
        w.loose();
        return w.finish();
    }

    private static void door(Bed a, Bed b) {
        a.doors.add(new double[]{atan2(b.z - a.z, b.x - a.x), StrictMath.asin(Math.min(.95, (1.28 * grown(Math.max(a.days, b.days)) + 3) / (head(a) + 3)))});
    }

    /** The horns, as far from one another as they can be. */
    private void horns(Bed b) {
        int c = b.wide > 9 ? 5 : b.wide > 6.5 ? 4 : 3;
        List<Double> free = new ArrayList<>(), own = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            double a = b.facing + i / 48.0 * 2 * PI;
            if (apart(a, b.facing) > 1.12 && b.doors.stream().allMatch(d -> apart(a, d[0]) > d[1] + .12)) free.add(a);
        }
        double a = free.getFirst();
        for (double q : free) if (apart(q, b.facing + PI) < apart(a, b.facing + PI)) a = q;
        own.add(a);
        while (own.size() < c) {
            a = free.getFirst();
            for (double q : free) if (nearest(own, q) > nearest(own, a)) a = q;
            if (nearest(own, a) < .42) break;
            own.add(a);
        }
        double o = head(b);
        for (int i = 0; i < own.size(); i++) {
            double at = own.get(i), l = (15 + b.wide * 1.5) * (i > 0 ? .62 + .3 * w.dice.next() : 1.05), q = 2.0 + b.wide * .19;
            List<double[]> line = curve(12, horn(b, at, o * .55, -16 - b.wide, -.25), horn(b, at, o + 1.2, -6, -.10), horn(b, at, o + 3 + b.wide * .16, l * .22, .05), horn(b, at, o + 2.6 + b.wide * .16, l * .55, .28),
                    horn(b, at, o - .5, l * .84, .62), horn(b, at, o * .62, l, 1.02));
            w.limb(line, q * 1.25, .55, true, (x, y, z, s, t) -> n.at(x / 3.2, y / 7.0, z / 3.2) > -.82 ? ROCK : null);
        }
    }
    private static double nearest(List<Double> own, double a) { double d = 9; for (double o : own) d = Math.min(d, apart(o, a)); return d; }
    private static double[] horn(Bed b, double a, double r, double y, double t) { return new double[]{b.x + cos(a + t) * r, b.y + y, b.z + sin(a + t) * r}; }

    private Stuff wood() { return w.dice.one(SPRUCE_Y, DARK_OAK_Y, SPRUCE_Y, STRIPPED_DARK_OAK_Y, DARK_OAK_Y); }

    private void weave(Bed b) {
        double f = b.facing, gap = .62, head = head(b);
        int rows = rows(b);
        NestLand.Keep out = (i, j, k) -> b.from(i, k) > b.wide + .3 && !(j > b.y + 1 && apart(atan2(k - b.z, i - b.x), f) < gap);
        // whole trunks the storm brought, laid across one another and far out over the edge
        for (int i = 0, c = 8 + Shapes.round(b.wide * .7); i < c; i++) {
            double a = f + .75 + i * (2 * PI - 1.5) / (c - 1) + (w.dice.next() - .5) * .3, r = b.wide + 1.9 + w.dice.next() * 1.4, t = a + PI / 2 + (w.dice.next() - .5) * .9, l = b.wide * (.9 + .5 * w.dice.next()) + 3;
            double x = b.x + cos(a) * r, z = b.z + sin(a) * r, y = b.y + 1 + w.dice.next() * (rows - 2), s = (w.dice.next() - .35) * 4.5;
            Stuff log = wood();
            w.limb(List.of(at(x - cos(t) * l * .6, y - s * .4, z - sin(t) * l * .6), at(x + cos(t) * l, y + s, z + sin(t) * l)), .72 + b.wide * .035, .4, false, (p, j, k, q, u) -> out.at(p, j, k) ? log.along(q) : null);
        }
        for (int i = 0, c = 16 + Shapes.round(b.wide * 2); i < c; i++) {
            double a = (double) i / c * 2 * PI + w.dice.next() * .3, r0 = head * .7, r1 = b.wide + rows * .55 + 1.8 + w.dice.next() * 2.6, y = b.y - 5 - w.dice.next() * b.wide * .8;
            w.limb(List.of(at(b.x + cos(a) * r0, y, b.z + sin(a) * r0), at(b.x + cos(a + .2) * r1, b.y + 1.6, b.z + sin(a + .2) * r1)), .55 + b.wide * .03, .4, false, (p, j, k, q, u) -> SPRUCE_Y.along(q));
        }
        for (int row = -1; row < rows + 2; row++) {
            double rad = b.wide + 1 + row * .55, thick = 1.0 + b.wide * .03;
            int up = row;
            w.round(b.x, b.z, rad + 3, (x, z, d, t) -> {
                if (up >= rim(b, rows, t) || Math.abs(d - rad) >= thick || up > 0 && apart(t, f) < gap + up * .10) return;
                double c = Math.abs(cos(t)), s = Math.abs(sin(t));
                Stuff log = wood();
                w.set(x, b.y + 1 + up, z, log.along(c > .74 ? 'z' : s > .74 ? 'x' : w.dice.one('x', 'z')));
            });
        }
        for (int row = 0; row < rows + 1; row++) for (int i = 0, c = 11 + Shapes.round(b.wide * .7); i < c; i++) {
            double a = (i + row * .37 + w.dice.next() * .5) / c * 2 * PI, l = b.wide * (.42 + .22 * w.dice.next()), t = a + PI / 2 + (row % 2 == 1 ? .22 : -.22);
            if (row > rim(b, rows, a) || row > 0 && apart(a, f) < gap + .35 + row * .12) continue;
            double r = b.wide + 1.5 + row * .55, x = b.x + cos(a) * r, z = b.z + sin(a) * r, y = b.y + 1 + row, s = (w.dice.next() - .5) * 1.6;
            w.limb(List.of(at(x - cos(t) * l, y - s, z - sin(t) * l), at(x + cos(t) * l, y + s, z + sin(t) * l)), .5, .4, true, (p, j, k, q, u) -> out.at(p, j, k) ? wood().along(q) : null);
        }
        w.round(b.x, b.z, b.wide + .6, (x, z, d, t) -> {
            double q = n.at(x / 2.6, 7, z / 2.6);
            w.set(x, b.y, z, d < 2.6 ? PODZOL : q > .22 ? LEAF_RED : q > -.12 ? LEAF_AMBER : q > -.42 ? PODZOL : LEAF_RUST);
            if (!w.full(x, b.y - 1, z)) w.set(x, b.y - 1, z, SPRUCE_X);
            for (int y = b.y + 1; y < b.y + 9 + b.wide; y++) if (d < b.wide - .2) w.set(x, y, z, AIR);
        });
        w.family(b);
    }
    /** How many rows the wall of a nest has there: more at the back. */
    private double rim(Bed b, int rows, double t) { return rows - 2 + Shapes.round(2.6 * smooth((apart(t, b.facing) - .9) / 1.4) + 1.2 * n.at(cos(t) * 2.2 + b.x, 3, sin(t) * 2.2)); }

    /** What is left of an arch that fell, so that the lone rocks belong to it too. */
    private void fallen() {
        for (double[] o : lone) {
            if (o[2] <= 23) continue;
            double x = o[0], z = o[1], to = o[2], r = o[3];
            Bed b = w.beds.getFirst();
            for (Bed q : w.beds) if (q.from(x, z) < b.from(x, z)) b = q;
            double t = atan2(b.z - z, b.x - x), l = (b.from(x, z) - r - head(b)) * .34;
            w.limb(curve(8, at(x, to - 9, z), at(x + cos(t) * (r + 1), to - 4, z + sin(t) * (r + 1)), at(x + cos(t) * (r + l), to + 1, z + sin(t) * (r + l))), 3, .7, false, (i, j, k, q, u) -> n.at(i / 3.0, j / 3.0, k / 3.0) > -.7 ? ROCK : null);
        }
    }

    private void plant(int x, int y, int z, Stuff on, List<int[]> stood) {
        if (on != GRASS_AUTUMN && on != PODZOL) return;
        double r = w.dice.next();
        Bed first = w.beds.getFirst();
        if (y < 24 && r > .95 && n.at(x / 15.0, 12, z / 15.0) > -.25 && w.steep(x, z, y) < 5 && hypot(x, z) < w.reach - 7 && stood.stream().allMatch(p -> hypot(p[0] - x, p[1] - z) > 8)
                && w.beds.stream().allMatch(b -> b.from(x, z) > head(b) * 1.45 + 7) && apart(atan2(z - first.z, x - first.x), first.facing + .42) > .34 && !w.glade(x, z)) {
            stood.add(new int[]{x, z});
            Tree tree = trees.apply("amber" + w.dice.one(1, 1, 2, 2, 3, 3, 4));
            w.tree(tree, x, y + 1, z, w.dice.below(4), OAK_Y, LEAF_AMBERWOOD);
        } else if (r < .2) w.add(x, y + 1, z, r < .07 ? FERN_AUTUMN : BLADE_AUTUMN);
    }
}
