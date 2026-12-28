package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import static dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Shapes.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * A piece of land {@link #reach} blocks to every side of its middle, and what is raised, bored and grown in it. The four
 * nests are built out of this. After the approved preview, merlins_inferno_docs/docs/wyvern/wild_nests/v08/source/nests.js,
 * step by step: {@code tools/wild_nests/compare.sh} there holds the two against each other, block by block.
 */
public final class NestLand {
    interface Column { void at(int x, int z, double away, double turn); }
    interface Skin { Stuff at(int x, int y, int z, boolean up); }
    /** {@code axis}: the way the limb runs there; {@code along}: how far along it, 0 to 1. Null leaves the place as it is. */
    interface Grain { Stuff at(int x, int y, int z, char axis, double along); }
    interface Place { Stuff at(int x, int y, int z); }
    interface Open { void at(int x, int y, int z, Stuff on); }
    /** How deep in the rock a place is; below 0 is the open. */
    interface Face { double at(double x, double z, double y); }

    public final int reach, high;
    final int span, seed;
    /** How far the halls may go out, where the land about them reaches further than they do. */
    int halls;
    private final byte[] blocks;
    /** How high the ground lies in each column, before anything grew on it. */
    private short[] ground;
    final Dice dice;
    final Waves n, m;
    public final List<Bed> beds = new ArrayList<>();
    /** x, y, z of each egg: the middle of its block. */
    public final List<double[]> eggs = new ArrayList<>();
    /** Open ground low down, where there is game: x, y, z. No tree is planted there. */
    public final List<int[]> glades = new ArrayList<>();
    final Map<Integer, Integer> way = new HashMap<>();

    NestLand(int reach, int high, int seed) {
        this.reach = reach; this.halls = reach; this.high = high; this.seed = seed;
        this.span = 2 * reach + 1;
        this.blocks = new byte[span * span * high];
        this.dice = new Dice(seed); this.n = new Waves(seed); this.m = new Waves(seed + 5);
    }

    /** What grew there and has to be moved as a whole: about which column it stands, and every place it filled. */
    record Growth(int x, int z, Places places) {}
    static final class Places {
        int[] at = new int[512];
        int size;
        void add(int place) { if (size == at.length) at = Arrays.copyOf(at, size * 2); at[size++] = place; }
    }
    final List<Growth> growths = new ArrayList<>();
    private Places growing;
    /** Everything put down by {@code how} belongs to one tree that stands at that column. */
    void growth(int x, int z, Runnable how) {
        growing = new Places();
        how.run();
        growths.add(new Growth(x, z, growing));
        growing = null;
    }

    private int index(int x, int y, int z) { return (y * span + z + reach) * span + x + reach; }
    public boolean has(int x, int y, int z) { return x >= -reach && x <= reach && z >= -reach && z <= reach && y >= 0 && y < high; }
    public Stuff get(int x, int y, int z) { return has(x, y, z) ? Stuff.ALL[blocks[index(x, y, z)]] : Stuff.AIR; }
    void set(int x, int y, int z, Stuff b) {
        if (!has(x, y, z)) return;
        blocks[index(x, y, z)] = (byte) b.ordinal();
        if (growing != null) growing.add(index(x, y, z));
    }
    void add(int x, int y, int z, Stuff b) { if (has(x, y, z) && blocks[index(x, y, z)] == 0) set(x, y, z, b); }
    boolean full(int x, int y, int z) { return get(x, y, z).full(); }
    int top(int x, int z) { return top(x, z, high - 1); }
    int top(int x, int z, int y) { while (y >= 0 && !full(x, y, z)) y--; return y; }
    /** The place with that index: x, y, z. */
    int[] place(int index) { return new int[]{index % span - reach, index / (span * span), index / span % span - reach}; }
    public int ground(int x, int z) { return ground[(z + reach) * span + x + reach]; }

    void round(double x, double z, double r, Column f) {
        for (int i = floor(x - r); i <= x + r + 1; i++) for (int k = floor(z - r); k <= z + r + 1; k++) {
            double d = hypot(i - x, k - z);
            if (d <= r) f.at(i, k, d, atan2(k - z, i - x));
        }
    }

    /** The lie of the land: everything under it is rock. */
    void land(DoubleBinaryOperator height) {
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            for (int y = 0, t = Shapes.round(height.applyAsDouble(x, z)); y <= t; y++) set(x, y, z, Stuff.ROCK);
        }
    }
    void lie() {
        ground = new short[span * span];
        for (int z = -reach; z <= reach; z++) for (int x = -reach; x <= reach; x++) ground[(z + reach) * span + x + reach] = (short) top(x, z);
    }

    /** A standing rock, {@code wide} at each part of its height; jointed: made of columns side by side, as some rock splits. */
    record Stack(double x, double z, int from, int to, double rough, double joint, double high, DoubleUnaryOperator wide) {}
    void stack(Stack s) {
        Pieces pieces = s.joint > 0 ? new Pieces(seed + 3, s.joint) : null;
        for (int y = s.from; y <= s.to; y++) {
            int level = y;
            double r = s.wide.applyAsDouble((double) (y - s.from) / (s.to - s.from)), ledge = s.rough * .5 * n.at(y / 4.2, s.x, s.z);
            round(s.x, s.z, r + s.rough * 2 + 2, (i, k, d, t) -> {
                double q = r + ledge;
                if (pieces != null) {
                    double id = pieces.at(i, k).id();
                    q += (id - .5) * s.joint * .75;
                    if (level > s.to - floor(id * 7919 % 1 * 7) * smooth((d / r - .55) * 3)) return;
                }
                if (d < q - s.rough || d < q + s.rough * n.at(i / 7.0, level / s.high, k / 7.0)) set(i, level, k, Stuff.ROCK);
            });
        }
    }

    /** Whatever is thick and long: from one place to the next, thinning. */
    void limb(List<double[]> through, double from, double to, boolean over, Grain f) {
        List<double[]> all = new ArrayList<>();
        int last = through.size() - 1;
        for (int i = 0; i < last; i++) {
            double[] a = through.get(i), b = through.get(i + 1);
            int steps = Math.max(1, (int) Math.ceil(hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]) * 1.6));
            for (int j = 0; j < steps; j++) { double t = (double) j / steps; all.add(new double[]{mix(a[0], b[0], t), mix(a[1], b[1], t), mix(a[2], b[2], t), i}); }
        }
        double[] end = through.get(last);
        all.add(new double[]{end[0], end[1], end[2], last - 1});
        for (int j = 0; j < all.size(); j++) {
            double[] p = all.get(j), a = through.get((int) p[3]), b = through.get((int) p[3] + 1);
            double r = mix(from, to, (double) j / all.size()), along = (double) j / all.size();
            double i = Math.abs(b[0] - a[0]), up = Math.abs(b[1] - a[1]), k = Math.abs(b[2] - a[2]), most = Math.max(i, Math.max(up, k));
            char axis = i == most ? 'x' : up == most ? 'y' : 'z';
            for (int x = floor(p[0] - r); x <= p[0] + r + 1; x++) for (int y = floor(p[1] - r); y <= p[1] + r + 1; y++) for (int z = floor(p[2] - r); z <= p[2] + r + 1; z++) {
                if (hypot(x - p[0], y - p[1], z - p[2]) >= r + .25) continue;
                Stuff c = f.at(x, y, z, axis, along);
                if (c == null) continue;
                if (over) set(x, y, z, c); else add(x, y, z, c);
            }
        }
    }
    /** A blade or a shard, wide at its foot and pointed. */
    void spike(double x, double y, double z, double[] way, double length, double r, Grain f) {
        double l = hypot(way[0], way[1], way[2]), i = way[0] / l, j = way[1] / l, k = way[2] / l;
        limb(List.of(Shapes.at(x - i * 1.5, y - j * 1.5, z - k * 1.5), Shapes.at(x + i * length, y + j * length, z + k * length)), r, .12, true, f);
    }

    /** One of the mod's own trees, turned by quarters; what is not free is left as it is. Gives back how it is turned. */
    interface Turned { int[] at(int i, int k); }
    Turned tree(Tree tree, int x, int y, int z, int turn, Stuff log, Stuff leaf) {
        int[] q = new int[][]{{1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0}}[turn & 3];
        Turned at = (i, k) -> new int[]{x + i * q[0] + k * q[1], z + i * q[2] + k * q[3]};
        growth(x, z, () -> grow(tree, at, y, turn, log, leaf));
        return at;
    }
    private void grow(Tree tree, Turned at, int y, int turn, Stuff log, Stuff leaf) {
        for (int[] w : tree.wood()) {
            int[] p = at.at(w[0], w[2]);
            int axis = w[3] != 0 && (turn & 1) == 1 ? 3 - w[3] : w[3];
            if (!full(p[0], y + w[1], p[1]) || w[1] > 2) set(p[0], y + w[1], p[1], log.along("yxz".charAt(axis)));
        }
        for (int[] l : tree.leaves()) { int[] p = at.at(l[0], l[2]); add(p[0], y + l[1], p[1], leaf); }
    }

    /** Takes away whatever hangs in the air, held by nothing that comes up from the ground. */
    void loose() {
        boolean[] seen = new boolean[blocks.length];
        int[] queue = new int[1 << 16];
        int size = 0, layer = span * span;
        for (int i = 0; i < layer; i++) if (blocks[i] != 0) { seen[i] = true; if (size == queue.length) queue = Arrays.copyOf(queue, size * 2); queue[size++] = i; }
        while (size > 0) {
            int c = queue[--size], x = c % span, z = c / span % span, y = c / layer;
            for (int i = -1; i < 2; i++) for (int j = -1; j < 2; j++) for (int k = -1; k < 2; k++) {
                int p = x + i, q = y + j, r = z + k;
                if (p < 0 || r < 0 || q < 0 || p >= span || r >= span || q >= high) continue;
                int d = (q * span + r) * span + p;
                if (blocks[d] == 0 || seen[d]) continue;
                seen[d] = true;
                if (size == queue.length) queue = Arrays.copyOf(queue, size * 2);
                queue[size++] = d;
            }
        }
        for (int i = 0; i < blocks.length; i++) if (!seen[i]) blocks[i] = 0;
    }

    /** What a way on foot is made of: {@code thick} by how far along it and how far from its middle, both 0 to 1. */
    record Path(Place top, Place body, DoubleBinaryOperator thick) {}
    /** An animal that must fit through: how wide and how high it is at so many days. */
    interface Body { double[] at(double days); }

    private static final class Cell {
        final int i, k; final double d, along; final boolean end;
        double y; boolean old; List<Cell> by;
        Cell(int i, int k, double d, double y, double along, boolean end) { this.i = i; this.k = k; this.d = d; this.y = y; this.along = along; this.end = end; }
    }
    private static final int[][] BESIDE = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static int key(int x, int z) { return x * 1000 + z; }

    /** A way for somebody on foot: over these places, from one height to the other, never more than a block up or down at a step, and with room for a head. */
    private void trail(List<double[]> line, double r, int head, double flat, int from, int to, Path of) {
        List<double[]> steps = new ArrayList<>();
        double length = 0;
        for (int i = 0; i < line.size() - 1; i++) {
            double[] a = line.get(i), b = line.get(i + 1);
            double l = hypot(b[0] - a[0], b[1] - a[1]);
            int c = Math.max(1, (int) Math.ceil(l * 3));
            for (int j = 0; j < c; j++) { double t = (double) j / c; steps.add(new double[]{mix(a[0], b[0], t), mix(a[1], b[1], t), length + l * j / c}); }
            length += l;
        }
        double[] stop = line.getLast();
        steps.add(new double[]{stop[0], stop[1], length});
        Map<Integer, Cell> at = new LinkedHashMap<>();
        for (double[] s : steps) {
            double y = from + (to - from) * hold((s[2] - flat) / Math.max(1, length - 2 * flat), 0, 1);
            for (int i = floor(s[0] - r - 1); i <= s[0] + r + 2; i++) for (int k = floor(s[1] - r - 1); k <= s[1] + r + 2; k++) {
                double d = hypot(i - s[0], k - s[1]);
                Cell e = at.get(key(i, k));
                if (d < r + .55 * n.at(i / 3.0, 11, k / 3.0) && (e == null || d < e.d)) at.put(key(i, k), new Cell(i, k, d, y, s[2] / length, s[2] < flat || s[2] > length - flat));
            }
        }
        // the climb shared out evenly over the whole of it, bends too
        List<Cell> cells = new ArrayList<>(at.values());
        for (Cell c : cells) { c.by = new ArrayList<>(4); for (int[] b : BESIDE) { Cell e = at.get(key(c.i + b[0], c.k + b[1])); if (e != null) c.by.add(e); } }
        for (int t = 0; t < 900; t++) for (Cell c : cells) {
            if (c.end || c.by.isEmpty()) continue;
            double v = 0;
            for (Cell e : c.by) v += e.y;
            c.y += (v / c.by.size() - c.y) * 1.7;
        }
        for (Cell c : cells) { c.y = Shapes.round(c.y); Integer e = way.get(key(c.i, c.k)); c.old = e != null && Math.abs(e - c.y) < 8; }
        for (Cell c : cells) if (!c.old) for (int j = 1; j <= head; j++) set(c.i, (int) c.y + j, c.k, Stuff.AIR);
        for (Cell c : cells) {
            if (c.old) continue;
            int y = (int) c.y;
            set(c.i, y, c.k, of.top.at(c.i, y, c.k));
            way.put(key(c.i, c.k), y);
            for (int j = 1; j <= of.thick.applyAsDouble(c.along, c.d / r); j++) if (!full(c.i, y - j, c.k)) set(c.i, y - j, c.k, of.body.at(c.i, y - j, c.k));
        }
        List<double[]> walk = new ArrayList<>();
        double n = -9;
        for (double[] s : steps) {
            if (s[2] - n <= .9) continue;
            Integer y = way.get(key(Shapes.round(s[0]), Shapes.round(s[1])));
            if (y != null) { walk.add(new double[]{s[0] + .5, y + 1, s[1] + .5}); n = s[2]; }
        }
        walks.add(walk);
    }
    final List<List<double[]>> walks = new ArrayList<>();

    /** Such a way from one nest straight over to another, bent to the side on which least is in its way. */
    void join(Bed a, Bed b, Body beast, int[] bows, List<Stuff> avoid, Path of) {
        double[] body = beast.at(Math.max(a.days, b.days));
        double r = Math.max(1.9, body[0] / 2 + 1.3), l = hypot(b.x - a.x, b.z - a.z), i = (b.x - a.x) / l, k = (b.z - a.z) / l;
        int head = (int) Math.ceil(body[1] + body[0] * .55 + 2);
        double[][] ends = new double[2][];
        for (int e = 0; e < 2; e++) {
            Bed q = e == 0 ? a : b; int s = e == 0 ? 1 : -1;
            ends[e] = new double[]{q.x + s * i * (q.wide - .6), q.z + s * k * (q.wide - .6), q.x + s * i * (q.wide + r + 2), q.z + s * k * (q.wide + r + 2)};
        }
        List<double[]> best = null;
        double least = 1e9;
        for (int bow : bows) {
            double[] middle = {mix(ends[0][2], ends[1][2], .5) - k * bow, mix(ends[0][3], ends[1][3], .5) + i * bow};
            List<double[]> line = curve(14, Shapes.at(ends[0][0], ends[0][1]), Shapes.at(ends[0][2], ends[0][3]), middle, Shapes.at(ends[1][2], ends[1][3]), Shapes.at(ends[1][0], ends[1][1]));
            double cost = Math.abs(bow) * .8, far = -8;
            for (int c = 1; c < line.size(); c++) far += hypot(line.get(c)[0] - line.get(c - 1)[0], line.get(c)[1] - line.get(c - 1)[1]);
            cost += 500 * Math.max(0, Math.abs(b.y - a.y) / far - .52);
            for (int c = 0; c < line.size(); c++) {
                double x = line.get(c)[0], z = line.get(c)[1];
                int y = Shapes.round(mix(a.y, b.y, (double) c / (line.size() - 1)));
                if (a.from(x, z) <= a.wide + 3 || b.from(x, z) <= b.wide + 3) continue;
                for (int p = -2; p < 3; p++) for (int q = -2; q < 3; q++) for (int j = 1; j < head; j += 2) if (avoid.contains(get(Shapes.round(x + p * r / 2), y + j, Shapes.round(z + q * r / 2)))) cost += .25;
            }
            if (cost < least) { least = cost; best = line; }
        }
        Path wide = new Path(of.top, of.body, (u, e) -> of.thick.applyAsDouble(u, e) * (.45 + .55 * r / 1.9) + r * .35 * (1 - e * e));
        trail(best, r, head, 4, a.y, b.y, wide);
        joined.add(new Bed[]{a, b});
    }
    final List<Bed[]> joined = new ArrayList<>();

    /** A hall: what its shell is made of, by {@code e} from 1 at the wall outward, how far it is from the middle line, and how high over the floor. */
    interface Shell { Stuff at(int x, int y, int z, double e, double away, int over, boolean mouth); }
    interface Keep { boolean at(int x, int y, int z); }
    /** {@code first}, {@code last}: by the side or by the back of a nest it leaves; {@code open}: no wall at all on the outer side; {@code keep}: what must not be cut away for that. */
    record Bore(double first, double last, Body body, boolean open, Keep keep, Shell skin) {}
    /** A place in a hall: the middle of its floor, the way to the open, and how wide and high it is. */
    record Spot(double x, int y, double z, double outX, double outZ, double wide, double high) {}
    interface Hall { Spot at(double along); }
    record Bored(double length, Hall hall) {}

    private record Mouth(double l, int k, double w, double h, boolean big) {}
    private record Way(int k, double[] p, double[] out) {}
    private static final class Floor {
        final int i, k; final double d, g, l; double y; List<Floor> by;
        Floor(int i, int k, double d, double g, double l) { this.i = i; this.k = k; this.d = d; this.g = g; this.l = l; }
    }
    private record Chip(int x, int y, int z, double e, double d, int over, boolean mouth) {}

    /** Out of a bed by the side or by the back of it. */
    private static List<double[]> door(Bed q, int s, double turn, double w) {
        double t = q.turn(), x = sin(t) * cos(turn) + cos(t) * s * sin(turn), z = -cos(t) * cos(turn) + sin(t) * s * sin(turn);
        List<double[]> out = new ArrayList<>();
        for (double r : new double[]{q.wide * .45, q.wide + 1, q.wide + w + 3}) out.add(new double[]{q.x + x * r, q.z + z * r});
        return out;
    }

    /** A hall bored through the mountain from one nest to another, as wide as whoever lives there needs, with mouths out to the open. */
    Bored hall(Bed a, Bed b, Face face, Bore o) {
        int s = b.turn() > a.turn() ? 1 : -1;
        double[] body = o.body.at(Math.max(a.days, b.days));
        double low = (body[1] + body[0] * .55 + 3) / .8, w0 = Math.max(1.4 + .135 * a.length, body[0] * .71 + 2.6), w1 = Math.max(1.4 + .135 * b.length, body[0] * .71 + 2.6);
        double h0 = Math.max(2.2 + .25 * a.length, low), h1 = Math.max(2.2 + .25 * b.length, low);
        DoubleUnaryOperator wide = u -> mix(w0, w1, u), tall = u -> mix(h0, h1, u);
        List<double[]> first = door(a, s, o.first, w0), last = door(b, -s, o.last, w1);
        // along behind the face, and deeper in where the climb would be too steep
        double[] p0 = first.get(2), p1 = last.get(2);
        double t0 = atan2(p0[0], -(p0[1] + 2)), r0 = hypot(p0[0], p0[1] + 2), t1 = atan2(p1[0], -(p1[1] + 2)), r1 = hypot(p1[0], p1[1] + 2), length = 0;
        List<double[]> steps = null;
        for (int bow = 0; bow <= 60; bow += 2) {
            List<double[]> middle = new ArrayList<>();
            int c = Math.max(4, Shapes.round(Math.abs(t1 - t0) * r0 / 5));
            for (int i = 1; i < c; i++) {
                double u = (double) i / c, t = mix(t0, t1, u), y = mix(a.y, b.y, u), r = Math.min(r0, r1) * .7;
                while (r < reach - 3 && face.at(sin(t) * r, -2 - cos(t) * r, y + 3) < 0) r += .5;
                double in = smooth(Math.min(u, 1 - u) * 3.2);
                middle.add(new double[]{t, Math.min(halls * .84 - wide.applyAsDouble(u) - 1, mix(mix(r0, r1, u), Math.max(r + wide.applyAsDouble(u) + 4, 0), in) + bow * sin(PI * u))});
            }
            for (int k = 0; k < 4; k++) for (int i = 1; i < middle.size() - 1; i++) middle.get(i)[1] = (middle.get(i - 1)[1] + middle.get(i)[1] * 2 + middle.get(i + 1)[1]) / 4;
            List<double[]> through = new ArrayList<>(first);
            for (double[] p : middle) through.add(new double[]{sin(p[0]) * p[1], -2 - cos(p[0]) * p[1]});
            through.addAll(last.reversed());
            List<double[]> line = curve(through, 8);
            steps = new ArrayList<>(); length = 0;
            for (int i = 0; i < line.size() - 1; i++) {
                double[] p = line.get(i), q = line.get(i + 1);
                double l = hypot(q[0] - p[0], q[1] - p[1]);
                int n = Math.max(1, (int) Math.ceil(l * 2));
                for (int j = 0; j < n; j++) { double t = (double) j / n; steps.add(new double[]{mix(p[0], q[0], t), mix(p[1], q[1], t), length + l * j / n}); }
                length += l;
            }
            if (Math.abs(b.y - a.y) / (length - (a.wide + b.wide) * .55 - w0 - w1 - 12) < .54) break;
        }
        List<double[]> path = steps;
        double end = length, f0 = a.wide * .55 + w0 + 6, f1 = end - b.wide * .55 - w1 - 6;
        DoubleUnaryOperator level = l -> mix(a.y, b.y, hold((l - f0) / (f1 - f0), 0, 1));
        java.util.function.DoubleFunction<Way> out = l -> {
            int i = 0;
            double want = Math.min(l, end - .6);
            while (i < path.size() && path.get(i)[2] < want) i++;
            if (i == path.size()) i = 0;
            double[] p = path.get(i), v = outward(path, i, s);
            int k = 0;
            while (k < 60 && face.at(p[0] + v[0] * k, p[1] + v[1] * k, level.applyAsDouble(l) + 3) > -1) k++;
            return new Way(k, p, v);
        };
        // mouths where the open is not far: one for a wyvern, then one for no more than its head and its breath
        List<Mouth> mouths = new ArrayList<>();
        double from = a.wide + w0 + 7, to = end - b.wide - w1 - 7;
        int count = Math.max(1, floor((to - from) / (w0 * 1.7 + 9)) + 1);
        for (int i = 0; i < count; i++) {
            double l = count == 1 ? (from + to) / 2 : mix(from, to, (double) i / (count - 1)), u = l / end;
            int k = out.apply(l).k;
            boolean big = i % 2 == 0 || count == 2;
            if (k < wide.applyAsDouble(u) + 32) mouths.add(new Mouth(l, k, wide.applyAsDouble(u) * (big ? .98 : .45), tall.applyAsDouble(u) * (big ? .92 : .55), big));
        }
        if (mouths.stream().noneMatch(Mouth::big)) {
            int k = 99; double l = 0;
            for (double q = from; q <= to; q += 1.5) { int c = out.apply(q).k; if (c < k) { k = c; l = q; } }
            if (k < 55) { mouths.clear(); mouths.add(new Mouth(l, k, wide.applyAsDouble(l / end) * .98, tall.applyAsDouble(l / end) * .92, true)); }
        }
        // or no wall at all on that side: a gallery, its roof on pillars
        double open0 = a.wide + 2, open1 = end - b.wide - 2;
        if (o.open) { mouths.clear(); for (double l = from; l < to; l += 6) mouths.add(new Mouth(l, Math.min(34, out.apply(l).k), 6, tall.applyAsDouble(l / end), true)); }
        double far = Math.max(mouths.stream().mapToInt(Mouth::k).max().orElse(0), 0) + 4, near = Math.max(w0, w1) * 1.5 + 4;
        Map<Integer, Floor> at = new LinkedHashMap<>();
        for (int c = 0; c < path.size(); c++) {
            double[] p = path.get(c), v = outward(path, c, s);
            double x = p[0], z = p[1], l = p[2], reach = mouths.stream().anyMatch(m -> Math.abs(m.l - l) < m.w * 1.5 + 3) ? far : near;
            for (int i = floor(x - reach); i <= x + reach; i++) for (int k = floor(z - reach); k <= z + reach; k++) {
                double d = hypot(i - x, k - z);
                if (d > reach) continue;
                double g = (i - x) * v[0] + (k - z) * v[1];
                if (d > near && g < 0) continue;
                Floor e = at.get(key(i, k));
                if (e == null || d < e.d) at.put(key(i, k), new Floor(i, k, d, g, l));
            }
        }
        // the floor evened out, so that nobody stumbles where it bends
        List<Floor> cells = new ArrayList<>(at.values());
        for (Floor c : cells) {
            c.y = level.applyAsDouble(c.l); c.by = new ArrayList<>(4);
            for (int[] q : BESIDE) { Floor e = at.get(key(c.i + q[0], c.k + q[1])); if (e != null && e.d < wide.applyAsDouble(e.l / end) + 1.5) c.by.add(e); }
        }
        for (int t = 0; t < 22; t++) for (Floor c : cells) if (c.d < wide.applyAsDouble(c.l / end) + 1.5) { double v = c.y; for (Floor e : c.by) v += e.y; c.y = v / (c.by.size() + 1); }
        // small holes in the back wall, for a person and for nobody else
        List<double[]> holes = new ArrayList<>();
        for (double l = from + 4; l < to; l += 17) holes.add(new double[]{l, wide.applyAsDouble(l / end) + 5});
        List<Chip> shell = new ArrayList<>();
        for (Floor c : cells) {
            int i = c.i, k = c.k;
            if (!has(i, 0, k)) continue;
            double u = c.l / end, w = wide.applyAsDouble(u), t = tall.applyAsDouble(u), g = c.g;
            int y0 = Shapes.round(c.y);
            boolean bed = a.from(i, k) < a.wide + .5 || b.from(i, k) < b.wide + .5;
            for (int y = y0 - 14; y < y0 + (o.open && g > 0 ? t * 1.6 + g * .95 : t * 1.5) + 3; y++) {
                int h = Math.max(0, y - y0);
                double r = .10 * n.at(i / 4.5, y / 4.5, k / 4.5), e = arch(c.d / w, h / t) + r;
                boolean mouth = false;
                if (o.open && g > 0) {
                    double side = Math.max(0, Math.abs(c.l - (open0 + open1) / 2) - (open1 - open0) / 2 + 7) / 7, v = arch(side, h / (t * 1.05 + g * .62)) + r;
                    if (v < e && !(g > w && o.keep != null && o.keep.at(i, y, k))) { e = v; mouth = g > w; }
                } else if (g > 0) for (Mouth m : mouths) {
                    double v = arch(Math.abs(c.l - m.l) / (m.w * (1 + .012 * g)), h / m.h) + r;
                    if (v < e) { e = v; mouth = g > w; }
                }
                if (g < 0 && h > 0 && h < 4 && holes.stream().anyMatch(q -> Math.abs(c.l - q[0]) < 1.05 && c.d < q[1])) e = Math.min(e, .9);
                if (y > y0) {
                    if (e < 1) set(i, y, k, Stuff.AIR); else if (e < 1.55 && !bed) shell.add(new Chip(i, y, k, e, c.d, 0, mouth));
                } else if (e < 1.45 && !bed) {
                    if (e < 1 && y > y0 - 4 && (!mouth || full(i, y, k) || full(i, y - 3, k))) set(i, y, k, Stuff.ROCK);
                    shell.add(new Chip(i, y, k, e, c.d, y - y0, mouth));
                }
            }
        }
        // over the floor counts as the floor here, as in the preview: only what lies under it is told apart
        for (Chip c : shell) {
            if (!full(c.x, c.y, c.z) || c.over < 0 && c.e >= 1 && !c.mouth) continue;
            Stuff skin = o.skin.at(c.x, c.y, c.z, c.e, c.d, c.over, c.mouth);
            if (skin != null) set(c.x, c.y, c.z, skin);
        }
        if (o.open) for (Floor c : cells) {
            int y = Shapes.round(c.y);
            if (c.g <= 0 || c.l <= open0 + 3 || c.l >= open1 - 3 || o.keep != null && o.keep.at(c.i, y, c.k)) continue;
            for (int j = 1; j < tall.applyAsDouble(c.l / end); j++) set(c.i, y + j, c.k, Stuff.AIR);
        }
        return new Bored(end, l -> {
            Way w = out.apply(l);
            return new Spot(w.p[0], Shapes.round(level.applyAsDouble(l)), w.p[1], w.out[0], w.out[1], wide.applyAsDouble(l / end), tall.applyAsDouble(l / end));
        });
    }
    /** From this step of a line, the way across it that leads to the open. */
    private static double[] outward(List<double[]> path, int i, int s) {
        double[] q = path.get(Math.min(path.size() - 1, i + 1)), o = path.get(Math.max(0, i - 1));
        double x = q[0] - o[0], z = q[1] - o[1], l = hypot(x, z);
        if (l == 0) l = 1;
        return new double[]{-(z / l) * s, x / l * s};
    }

    void leaves(double x, double y, double z, double r, double flat, Stuff leaf) {
        for (int i = floor(x - r - 1); i <= x + r + 1; i++) for (int j = floor(y - r * flat - 1); j <= y + r * flat + 1; j++) for (int k = floor(z - r - 1); k <= z + r + 1; k++) {
            double d = hypot(i - x, (j - y) / flat, k - z) / r + .28 * m.at(i / 2.6, j / 2.6, k / 2.6);
            if (d < .92) add(i, j, k, leaf);
        }
    }

    /** Gives every bare face of the rock its own look. */
    void paint(Skin f) {
        for (int y = 0; y < high; y++) for (int z = -reach; z <= reach; z++) for (int x = -reach; x <= reach; x++) {
            if (blocks[index(x, y, z)] != Stuff.ROCK.ordinal()) continue;
            boolean up = !full(x, y + 1, z);
            if (up || !full(x + 1, y, z) || !full(x - 1, y, z) || !full(x, y, z + 1) || !full(x, y, z - 1) || y > 0 && !full(x, y - 1, z)) set(x, y, z, f.at(x, y, z, up));
        }
    }
    /** On every place open to the sky. */
    void over(Open f) {
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            int y = top(x, z);
            if (way.containsKey(key(x, z))) continue;
            if (y >= 0 && y < high - 2 && get(x, y + 1, z) == Stuff.AIR) f.at(x, y, z, get(x, y, z));
        }
    }
    int steep(int x, int z, int y) {
        return Math.max(Math.max(Math.abs(top(x + 2, z) - y), Math.abs(top(x - 2, z) - y)), Math.max(Math.abs(top(x, z + 2) - y), Math.abs(top(x, z - 2) - y)));
    }
    /** How many of the 24 about it are ground of the same height, or a step off. */
    int wide(int x, int y, int z) {
        int c = 0;
        for (int i = -2; i < 3; i++) for (int k = -2; k < 3; k++) {
            if (i == 0 && k == 0) continue;
            for (int j = -1; j < 2; j++) if (full(x + i, y + j, z + k) && !full(x + i, y + j + 1, z + k)) { c++; break; }
        }
        return c;
    }
    /** Levels a place for somebody to stand on. */
    void level(int x, int y, int z, double r) {
        round(x, z, r, (i, k, d, t) -> {
            for (int j = y + 1; j < y + 12 + r; j++) if (full(i, j, k)) set(i, j, k, Stuff.AIR);
            for (int j = y; j > y - 3 - (r - d) && j >= 0; j--) if (!full(i, j, k)) set(i, j, k, Stuff.ROCK);
        });
    }

    private static final int[][] ABOUT = {{0, 0}, {3, 0}, {-3, 0}, {0, 3}, {0, -3}, {6, 0}, {-6, 0}, {0, 6}, {0, -6}, {10, 0}, {-10, 0}, {0, 10}, {0, -10}, {9, 9}, {-9, 9}, {9, -9}, {-9, -9}, {16, 0}, {-16, 0}, {0, 16}, {0, -16}};
    private record Glade(int x, int y, int z, double cost) {}
    /** Looks for the glades; {@code grass}: only where grass grows. */
    void grounds(boolean grass) {
        List<Glade> spots = new ArrayList<>();
        for (double x = -reach * .8; x <= reach * .8; x += 4) for (double z = -reach * .75; z <= reach * .8; z += 4) {
            int i = Shapes.round(x), k = Shapes.round(z), y = top(i, k);
            if (hypot(x, z) > reach * .84 || y < 3 || y > 26 || get(i, y, k).wet() || grass && !get(i, y, k).grass()) continue;
            double c = 0;
            for (int[] o : ABOUT) {
                c += Math.max(0, highest(i + o[0], k + o[1]) - y - 1);
                if (Math.abs(o[0]) >= 9 || Math.abs(o[1]) >= 9) continue;
                Stuff on = get(i + o[0], top(i + o[0], k + o[1]), k + o[1]);
                if (on == Stuff.PACKED_ICE || on == Stuff.BLUE_ICE || on == Stuff.WATER) c += 30;
            }
            spots.add(new Glade(i, y + 1, k, c * .4 - z * .04));
        }
        spots.sort(Comparator.comparingDouble(Glade::cost));
        for (Glade s : spots) if (glades.size() < 7 && glades.stream().allMatch(g -> hypot(g[0] - s.x, g[2] - s.z) > reach * .22)) glades.add(new int[]{s.x, s.y, s.z});
    }
    private int highest(int x, int z) {
        if (Math.abs(x) > reach || Math.abs(z) > reach) return 6;
        for (int y = high - 1; y > 0; y--) { Stuff.Shape k = get(x, y, z).shape; if (k != Stuff.Shape.NONE && k != Stuff.Shape.PLANT) return y; }
        return 0;
    }
    boolean glade(int x, int z) { return glades.stream().anyMatch(g -> hypot(g[0] + .5 - x, g[2] + .5 - z) < 15); }

    /** The eggs of a pair, in the middle of its bed. */
    void family(Bed b) {
        double fx = cos(b.facing), fz = sin(b.facing);
        for (int i = 0; i < b.eggs; i++) {
            double u = (i - (b.eggs - 1) / 2.0) * 2.4 + .6 * b.side;
            eggs.add(new double[]{Shapes.round(b.x - fz * u) + .5, b.y + 1, Shapes.round(b.z + fx * u) + .5});
            dice.next();
        }
    }

    /** Takes away single blocks with nothing beside them. */
    NestLand finish() {
        for (int y = 1; y < high; y++) for (int z = -reach; z <= reach; z++) for (int x = -reach; x <= reach; x++) {
            Stuff.Shape k = get(x, y, z).shape;
            if (k != Stuff.Shape.NONE && k != Stuff.Shape.PLANT && free(x, y - 1, z) && free(x, y + 1, z) && free(x + 1, y, z) && free(x - 1, y, z) && free(x, y, z + 1) && free(x, y, z - 1)) set(x, y, z, Stuff.AIR);
        }
        return this;
    }
    private boolean free(int x, int y, int z) { return get(x, y, z) == Stuff.AIR; }
}
