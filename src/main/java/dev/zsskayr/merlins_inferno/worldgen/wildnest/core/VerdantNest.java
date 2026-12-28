package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;
import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Verdant: in the fork of the great rowans of the Emerald Grove, block for block those of the mod. */
final class VerdantNest {
    /** A tree with a nest: which, where it stands, how it is turned, where in it the bed lies, days, eggs, side. */
    private record Home(String tree, int x, int z, int turn, int i, int j, int k, int days, int eggs, int side) {}
    private record Other(String tree, int x, int z, int turn) {}
    private static final List<List<Home>> HOMES = List.of(List.of(new Home("t367", 8, 6, 0, -15, 38, -11, 60, 1, 1)),
            List.of(new Home("t367", 12, -14, 0, -19, 42, -13, 320, 2, 1), new Home("t366", -54, 34, 0, 11, 24, -8, 70, 1, -1), new Home("t365", 56, 32, 0, -13, 22, -1, 50, 1, 1)),
            List.of(new Home("t367", 22, -36, 0, -27, 42, -17, 1200, 2, 1), new Home("t367", -72, 2, 2, -15, 38, -11, 180, 1, -1), new Home("t366", 50, -20, 0, 29, 26, -11, 420, 2, 1),
                    new Home("t365", -26, 52, 0, -13, 22, 3, 600, 1, -1), new Home("t366", 30, 66, 0, 11, 24, -8, 80, 1, 1), new Home("t365", 84, 48, 0, -13, 22, -1, 60, 1, 1)));
    private static final List<List<Other>> OTHERS = List.of(List.of(new Other("t365", -34, -34, 1), new Other("t366", 34, -30, 2)), List.of(new Other("t365", -52, -50, 1), new Other("t366", 62, -52, 2)),
            List.of(new Other("t365", -60, -72, 1), new Other("t366", 84, -76, 2), new Other("t366", -86, 62, 3)));
    private static final int[][][] LINKS = {{}, {{1, 0}, {0, 2}}, {{1, 0}, {0, 2}, {1, 3}, {3, 4}, {2, 5}}};

    private final int size;
    private final NestLand w;
    private final Waves n;
    private final Function<String, Tree> trees;

    private VerdantNest(int size, int seed, Function<String, Tree> trees) {
        this.size = size; this.trees = trees;
        this.w = new NestLand(new int[]{58, 88, 116}[size], new int[]{112, 112, 116}[size], seed); this.n = w.n;
    }
    static NestLand grow(int size, int seed, Function<String, Tree> trees) { return new VerdantNest(size, seed, trees).grow(); }

    private double height(double x, double z) { return 5 + 2.8 * n.at(x / 22, 0, z / 22) + 1.1 * n.at(x / 7, 3, z / 7); }
    /** How low the ground lies about the foot of a tree there. */
    private int foot(int x, int z) {
        int y = 99;
        for (int i = -7; i < 8; i++) for (int k = -7; k < 8; k++) if (hypot(i, k) < 7) y = Math.min(y, Shapes.round(height(x + i, z + k)));
        return y;
    }
    private NestLand.Turned stand(String tree, int x, int z, int turn) { return w.tree(trees.apply(tree), x, foot(x, z), z, turn, ROWANWOOD_Y, LEAF_ROWAN); }

    private NestLand grow() {
        w.land(this::height);
        w.lie();
        w.paint((x, y, z, up) -> up ? n.at(x / 9.0, 5, z / 9.0) > .22 ? MOSS_BLOCK : n.at(x / 6.0, 6, z / 6.0) > .42 ? PODZOL : GRASS_SPRING : DIRT);
        for (Other o : OTHERS.get(size)) stand(o.tree, o.x, o.z, o.turn);
        for (Home h : HOMES.get(size)) {
            int[] at = stand(h.tree, h.x, h.z, h.turn).at(h.i, h.k);
            Bed b = new Bed(at[0], foot(h.x, h.z) + h.j, at[1], h.days, h.eggs, h.side);
            b.length = 11.7 * grown(h.days); b.wide = Math.max(size > 0 ? 8.8 : 7.5, b.length * .62);
            w.beds.add(b);
        }
        for (Bed b : w.beds) { b.facing = open(b); clear(b); weave(b); }
        NestLand.Path bough = new NestLand.Path((x, y, z) -> n.at(x / 4.0, 6, z / 4.0) > -.05 ? MOSS_BLOCK : ROWANWOOD_X, (x, y, z) -> ROWANWOOD_Y.along(Math.abs(n.at(x / 5.0, 2, z / 5.0)) > .3 ? 'x' : 'z'),
                (u, e) -> (1.4 + 3.4 * ((2 * u - 1) * (2 * u - 1))) * (1 - .5 * e) + .8);
        for (int[] l : LINKS[size]) w.join(w.beds.get(l[0]), w.beds.get(l[1]), d -> new double[]{2.34 * grown(d), 2.57 * grown(d)}, new int[]{0, 5, -5, 10, -10, 15, -15, 20, -20, 26, -26, 32, -32, 38, -38},
                List.of(ROWANWOOD_Y, ROWANWOOD_X, ROWANWOOD_Z), bough);
        // no leaves where they come and go
        for (int q = 0; q < w.walks.size(); q++) {
            Bed[] pair = w.joined.get(q);
            double b = 2.45 * grown(Math.max(pair[0].days, pair[1].days)), r = b / 2 + 5, tall = b * 1.7 + 6;
            for (double[] p : w.walks.get(q)) w.round(p[0], p[2], r, (i, k, d, t) -> {
                double c = d / (r + .5);
                for (int j = -2; j < tall * Math.sqrt(Math.max(0, 1 - c * c)) + 1.5 * n.at(i / 4.0, 5, k / 4.0); j++) if (w.get(i, floor(p[1]) + j, k).shape == Shape.LEAF) w.set(i, floor(p[1]) + j, k, AIR);
            });
        }
        w.over((x, y, z, on) -> {
            if (y > 14 || on != GRASS_SPRING && on != MOSS_BLOCK && on != PODZOL) return;
            double r = w.dice.next();
            if (r < .30) w.add(x, y + 1, z, r < .11 ? FERN_SPRING : r < .27 ? BLADE_SPRING : w.dice.one(PINK_TULIP, ALLIUM, AZURE_BLUET, OXEYE_DAISY));
        });
        w.loose();
        return w.finish();
    }

    private boolean wood(int x, int y, int z) { return w.get(x, y, z).rowanwood(); }
    /** The side the limbs leave open. */
    private double open(Bed b) {
        double best = -1e9, side = 0;
        for (int i = 0; i < 24; i++) {
            double a = i / 24.0 * 2 * PI, c = -14 * apart(a, FRONT);
            for (double d = b.wide * .6; d < b.wide * 2.4; d += 1.5) for (double u = -.45; u <= .45; u += .15) for (int y = 1; y < 9; y += 2) if (wood(Shapes.round(b.x + cos(a + u) * d), b.y + y, Shapes.round(b.z + sin(a + u) * d))) c -= 1.6;
            if (c > best) { best = c; side = a; }
        }
        return side;
    }
    /** What the pair broke away to lie here and to come and go. */
    private void clear(Bed b) {
        double r = b.wide + 2.2, fx = cos(b.facing), fz = sin(b.facing);
        w.round(b.x, b.z, r + 2, (x, z, d, t) -> {
            double c = d / (r + 2.5), tall = 7 + b.wide * .55 * Math.sqrt(Math.max(0, 1 - c * c)) + 1.5 * n.at(x / 3.0, 1, z / 3.0);
            for (int y = b.y + 1; y < b.y + tall; y++) if (d < b.wide - .5 || !wood(x, y, z)) w.set(x, y, z, AIR);
        });
        for (double d = b.wide * .8; d < b.wide * 2 + 22; d++) {
            double q = b.wide * .72 + d * .10, far = d;
            w.round(b.x + fx * d, b.z + fz * d, q, (x, z, e, t) -> {
                double tall = 5.5 + b.wide * .5 + far * .12 + n.at(x / 4.0, 6, z / 4.0) * 2;
                for (int y = b.y - Shapes.round(far * .10); y < b.y + tall - pow(e / q, 3) * 5; y++) if (w.get(x, y, z).shape == Shape.LEAF) w.set(x, y, z, AIR);
            });
        }
    }

    private void weave(Bed b) {
        double r = b.wide + 2.2, f = b.facing;
        // boughs trained from the limbs of the tree to the rim of the nest
        List<int[]> near = new ArrayList<>();
        for (int x = floor(b.x - r - 9); x <= b.x + r + 9; x++) for (int z = floor(b.z - r - 9); z <= b.z + r + 9; z++) for (int y = b.y - 13; y < b.y - 1; y++) if (wood(x, y, z)) near.add(new int[]{x, y, z});
        int c = 13 + Shapes.round(b.wide);
        for (int i = 0; i < c; i++) {
            double a = f + (double) i / c * 2 * PI + (w.dice.next() - .5) * .2, least = 1e9;
            double[] e = {b.x + cos(a) * r, b.y + .2, b.z + sin(a) * r};
            int[] best = null;
            for (int[] p : near) { double l = hypot(p[0] - e[0], (p[1] - e[1]) * .8 + 4, p[2] - e[2]); if (l < least) { least = l; best = p; } }
            if (best == null) continue;
            double[] k = {mix(best[0], e[0], .55), mix(best[1], e[1], .35) - 1, mix(best[2], e[2], .55)};
            List<double[]> line = curve(8, at(best[0], best[1], best[2]), k, e, at(b.x + cos(a + .25) * (r + .8), b.y + 2 + w.dice.next() * 1.6, b.z + sin(a + .25) * (r + .8)));
            w.limb(line, 1.15 + b.wide * .045, .5, true, (x, y, z, q, t) -> y > b.y && b.from(x, z) < b.wide + .4 ? null : ROWANWOOD_Y.along(q));
        }
        w.round(b.x, b.z, b.wide + 1.8, (x, z, d, t) -> {
            double s = d / (b.wide + 2);
            int deep = 1 + Shapes.round((2.2 + b.wide * .16) * Math.sqrt(Math.max(0, 1 - s * s)) + n.at(x / 3.0, 2, z / 3.0));
            for (int y = b.y - deep; y <= b.y; y++) w.set(x, y, z, y == b.y && d < b.wide + .7 ? MOSS_BLOCK : w.dice.one(ROWANWOOD_X, ROWANWOOD_Z, ROWANWOOD_X));
        });
        // the rim, plaited: high at the back, open before them
        for (int row = 0; row < 3 + (b.wide > 9 ? 1 : 0) + (b.wide > 13 ? 1 : 0); row++) {
            List<double[]> line = new ArrayList<>();
            double gap = .72 + row * .16;
            for (double t = gap; t <= 2 * PI - gap; t += .14) {
                double a = f + t, o = b.wide + 1.5 + row * .35 + .6 * sin(t * (4 + row) + row * 2);
                line.add(new double[]{b.x + cos(a) * o, b.y + .9 + row * 1.25 + .75 * sin(t * (3 + row % 2) + row * 2.1), b.z + sin(a) * o});
            }
            w.limb(line, .70 + b.wide * .022, .5, true, (x, y, z, q, t) -> b.from(x, z) < b.wide - .2 ? null : ROWANWOOD_Y.along(q));
        }
        for (int i = 0, k = 5 + Shapes.round(b.wide / 3); i < k; i++) {
            double a = f + 1.3 + (double) i / (k - 1) * (2 * PI - 2.6), h = 4 + b.wide * .35 * (.6 + .7 * w.dice.next()), o = b.wide + 2;
            List<double[]> line = curve(8, at(b.x + cos(a) * o, b.y, b.z + sin(a) * o), at(b.x + cos(a) * (o + 1.6), b.y + h * .5, b.z + sin(a) * (o + 1.6)), at(b.x + cos(a + .2) * (o + .4), b.y + h, b.z + sin(a + .2) * (o + .4)));
            w.limb(line, .7 + b.wide * .02, .45, true, (x, y, z, q, t) -> ROWANWOOD_Y.along(q));
            double[] e = line.getLast();
            w.leaves(e[0], e[1], e[2], 2 + b.wide * .13, .7, LEAF_ROWAN);
        }
        w.round(b.x, b.z, b.wide + .8, (x, z, d, t) -> {
            if (w.get(x, b.y + 1, z) != AIR || w.get(x, b.y, z) != MOSS_BLOCK) return;
            double q = w.dice.next();
            if (d > b.wide * .72 && q < .38) w.add(x, b.y + 1, z, w.dice.one(FERN_SPRING, BLADE_SPRING, PINK_TULIP, ALLIUM, AZURE_BLUET, OXEYE_DAISY, FERN_SPRING));
            else if (q < .06) w.add(x, b.y + 1, z, BLADE_SPRING);
        });
        for (int i = 0; i < 20 + b.wide * 4; i++) {
            double a = f + .9 + w.dice.next() * (2 * PI - 1.8), o = b.wide + 1.5 + w.dice.next() * 3;
            int x = Shapes.round(b.x + cos(a) * o), z = Shapes.round(b.z + sin(a) * o), y = b.y + 1;
            while (y > b.y - 9 && !(w.full(x, y, z) && w.get(x, y - 1, z) == AIR)) y--;
            int l = 2 + floor(w.dice.next() * (3 + b.wide * .5));
            for (int j = 1; y > b.y - 9 && j <= l && w.get(x, y - j, z) == AIR; j++) w.add(x, y - j, z, VINE);
        }
        w.family(b);
    }
}
