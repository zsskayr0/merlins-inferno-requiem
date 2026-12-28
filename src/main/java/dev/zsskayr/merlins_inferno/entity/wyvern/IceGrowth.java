package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

/**
 * What a Boreal's breath raises: spikes that take the shape of whatever it strikes, or a ring of small ones about something it has caught. Laid out
 * where the world is known for certain, and told to the others one by one. In blocks, from the corner of a block of the world.
 */
public final class IceGrowth {
    /** No ground for a spike there. */
    static final int NOWHERE = Integer.MIN_VALUE;
    /** Whether there is something to stand on, or that is in the way, at a place. */
    public interface Solid { boolean at(double x, double y, double z); }
    /** Something the spikes keep clear of: its middle, and how far round it. */
    record Round(double[] at, double far) {}
    /** Shorter than this none is worth its while. */
    private static final double LEAST = .8;

    private final List<IceSpike> all = new ArrayList<>(), roots = new ArrayList<>();
    /** How large it is, an adult's being 1; it decides what cubes it is built of. */
    public final double size;
    private IceGrowth(double size) { this.size = size; }

    /** Every one of them, each splinter after the one it stands on. */
    public List<IceSpike> spikes() { return all; }
    /** Those that stand on something themselves. */
    public List<IceSpike> roots() { return roots; }
    private void add(IceSpike one) {
        all.add(one);
        if (one.on == null) roots.add(one);
    }
    private IceGrowth done() {
        for (IceSpike one : roots) one.sinks(all, size);
        return this;
    }

    /** How large the ice of a Boreal can grow, an adult's being 1, by how large it is itself. */
    static double size(double body) {
        double[] of = {.3, .56, 1, 1.24, 1.65, 2.21}, is = {.25, .45, 1, 1.4, 2, 3.2};
        if (body <= of[0]) return is[0];
        for (int i = 1; i < of.length; i++) if (body <= of[i]) return is[i - 1] + (is[i] - is[i - 1]) * (body - of[i - 1]) / (of[i] - of[i - 1]);
        return is[is.length - 1];
    }
    /** Ticks of breath until all of it stands. */
    static int full(double size) { return (int) Math.round(24 * Math.pow(size, .55)); }

    // ---- where the breath strikes

    /**
     * Nothing of it is laid out beforehand: each takes the slope of what it stands on, a great one, others that grow across it and past it, some
     * that creep along the ground or the rock, and small ones about them, all at angles of their own.
     */
    static final class Thicket {
        private static final double[] UP = {0, 1, 0};
        /** Where it strikes, straight out of that, and towards whoever breathes. */
        final double[] A, out, back;
        final double size;
        final int seed;
        final Solid solid;
        /** How far it may come towards whoever breathes, whether what it strikes is no wider than a trunk, and how high the ground under it is. */
        double room = 999, floor;
        boolean thin;
        /** What it keeps clear of, and what it does not even come up near. */
        final List<Round> clear = new ArrayList<>();
        Round bare;

        private final Random random;
        private final IceGrowth ice;
        private final boolean ground;
        private final double turn, broad, slim;
        private final double[] across, up, ahead;

        Thicket(double[] at, double[] out, double[] back, double size, int seed, Solid solid, boolean thin) {
            A = at;
            this.out = out;
            this.back = back;
            this.size = size;
            this.seed = seed;
            this.solid = solid;
            this.thin = thin;
            floor = at[1];
            ice = new IceGrowth(size);
            random = new Random(seed * 7919);
            ground = out[1] > .7;
            broad = thin ? Math.min(size, 1.2) : size;
            slim = thin ? .74 * broad / size : 1;
            turn = random.next() * Vec.TAU;
            across = along(out, 0);
            up = along(out, Math.PI / 2);
            double[] flat = {out[0], 0, out[2]};
            ahead = Vec.len(flat) > .3 ? Vec.unit(flat) : Vec.unit(new double[]{back[0], 0, back[2] == 0 && back[0] == 0 ? 1 : back[2]});
        }

        private double some(double a, double b) { return a + random.next() * (b - a); }
        private boolean solid(double[] p, double[] n, double d) { return solid.at(p[0] + n[0] * d, p[1] + n[1] * d, p[2] + n[2] * d); }
        /** Where the line through a place meets something, seen from the side that is open there; null when that is farther out or deeper in than so. */
        private double[] meets(double[] p, double[] n, double from, double to) {
            double d = .5;
            if (solid(p, n, d)) {
                while (solid(p, n, d)) if ((d += .25) > from) return null;
                return Vec.mad(p, n, d - .125);
            }
            while (!solid(p, n, d)) if ((d -= .25) < to) return null;
            return Vec.mad(p, n, d + .125);
        }
        private Double high(double[] p, double[] q, double[] n) {
            double[] m = meets(q, n, 5, -5);
            return m == null ? null : Vec.dot(Vec.mad(m, p, -1), n);
        }
        private double slope(double[] p, double[] n, double[] a, double w) {
            Double u = high(p, Vec.mad(p, a, w), n), v = high(p, Vec.mad(p, a, -w), n);
            return u == null || v == null ? 0 : Mth.clamp((v - u) / (2 * w), -1, 1);
        }
        private double[] face(double[] p, double[] n, double w) {
            double[] x = along(n, 0), y = along(n, Math.PI / 2);
            return Vec.unit(Vec.mad(Vec.mad(n, x, slope(p, n, x, w)), y, slope(p, n, y, w)));
        }
        private record Root(double[] at, double[] out, boolean ground) {}
        /** On the ground at a place seen from above, or on the rock at one seen from ahead. */
        private Root root(double x, double y, boolean below) {
            double[] p, n = below ? UP : out;
            if (!below) p = Vec.mad(Vec.mad(A, across, x), up, y);
            else if (ground) p = new double[]{A[0] + x, A[1], A[2] + y};
            else {
                p = Vec.mad(Vec.mad(A, across, x), ahead, y);
                p[1] = floor;
            }
            double[] m = below ? meets(p, n, ground ? Math.max(4, 6 * size) : 6, ground ? -6 - 6 * size : -6) : meets(p, n, 5, -7);
            if (m == null || !below && m[1] < floor + .6 && out[1] > -.7) return null;
            if (bare != null && Mth.lengthSquared(m[0] - bare.at[0], m[2] - bare.at[2]) < bare.far * bare.far && Math.abs(m[1] - bare.at[1]) < bare.far * 1.5) return null;
            return new Root(m, face(m, n, Math.max(1, size * .8)), below);
        }
        /** How long it can be before it runs into something, or into whoever breathes. */
        private double free(double[] at, double[] dir, double length) {
            for (Round one : clear) {
                double[] w = Vec.mad(one.at, at, -1);
                double t = Vec.dot(w, dir), off = Vec.dot(w, w) - t * t;
                if (t > 0 && off < one.far * one.far) length = Math.min(length, t - Math.sqrt(one.far * one.far - off));
            }
            for (double t = 1.5; t < length; t += .5) if (solid(at, dir, t) && solid(at, dir, t + .75) && solid(at, dir, t + 1.5)) return Math.min(length, t + 1);
            return length;
        }
        /** How far there is something behind it. */
        private double behind(Root on) {
            double d = .25;
            while (d < 3.5 && solid(on.at, on.out, -d)) d += .25;
            return d;
        }
        private IceSpike grow(Root on, double[] way, double length, double thick, int splinters, double late) {
            if (on == null) return null;
            double[] dir = Vec.unit(way);
            if (Vec.dot(dir, on.out) < .16) dir = Vec.unit(Vec.mad(dir, on.out, .3));
            length = free(on.at, dir, Math.min(length, room / Math.max(.3, Vec.dot(dir, back))));
            if (length < LEAST) return null;
            double[] bend = {(random.next() - .5) * .1, random.next() * .05, (random.next() - .5) * .1};
            IceSpike one = new IceSpike(on.at, dir, length, thick * slim, bend, seed * 97 + ice.all.size() * 13, null, 0);
            List<IceSpike> more = splinters > 0 ? split(one, splinters, seed * 31 + ice.all.size() * 7) : List.of();
            one.start = Math.min(.5, late * .42 + random.next() * .06);
            one.out = on.out;
            double under = on.ground ? 2 : thin ? .9 : 3.5, there = behind(on);
            one.under = Math.min(under, there * .9);
            one.open = (on.ground || !thin) && there >= under;
            one.floor = on.ground ? on.at[1] : floor;
            ice.add(one);
            more.forEach(ice::add);
            return one;
        }
        /** Splinters that stand on a great one, near enough along it. */
        private List<IceSpike> split(IceSpike on, int many, int seed) {
            List<IceSpike> out = new ArrayList<>();
            for (int i = 0; i < many; i++) {
                double s = .16 + .4 * (i + random.next() * .8) / many, j = s * on.steps(), u = j % 1;
                int low = (int) j, high = Math.min(on.steps(), low + 1), side = (int) (random.next() * on.sides);
                double[] c = Vec.mix(on.line[low], on.line[high], u), p = Vec.mix(Vec.mix(on.edges[low][side], on.edges[high][side], u), c, .5);
                double[] away = Vec.unit(Vec.mad(p, c, -1)), dir = Vec.unit(Vec.mad(on.dir, away, .10 + random.next() * .17));
                double length = on.length * (.2 + random.next() * .17);
                out.add(new IceSpike(Vec.mad(on.at, p, 1), dir, length, Math.max(.16, length * .13), Vec.scale(away, -.05), seed + i, on, s));
            }
            return out;
        }
        private static double[] tilt(double[] n, double a, double degrees) {
            double d = Math.toRadians(degrees);
            return Vec.mad(Vec.scale(n, Math.cos(d)), along(n, a), Math.sin(d));
        }
        /** From there across that one, close by it at {@code s} of its length, and on past it. */
        private IceSpike across(Root from, IceSpike by, double s, int side, double past, double most, double thick, int splinters, double late) {
            if (from == null || by == null) return null;
            double[] to = Vec.mad(by.at, by.dir, by.length * s), x = Vec.unit(Vec.cross(by.dir, Vec.mad(to, from.at, -1)));
            double[] go = Vec.mad(Vec.mad(to, x, side * (by.thick * (1 - s) + thick * size * slim * .5)), from.at, -1);
            return grow(from, go, Math.min(most, Vec.len(go) * past), thick * size, splinters, late);
        }
        private Root spot(double a, double d) {
            double x = Math.cos(turn + a) * d, y = Math.sin(turn + a) * d;
            return ground ? root(x * size, y * size * .8, true) : root(x * broad * (thin ? .10 : 1), y * broad * .75, false);
        }
        /** On a trunk they go up and down it: sideways they would come out behind. */
        private double about(Root p, double a, double most) { return thin && !p.ground ? (p.at[1] > A[1] ? 1 : -1) * Math.PI / 2 + some(-most, most) : a; }
        /** The way about its own slope that leads away from where the breath strikes. */
        private double wayOut(Root p) {
            double[] d = Vec.mad(p.at, A, -1);
            return Math.atan2(Vec.dot(d, along(p.out, Math.PI / 2)), Vec.dot(d, along(p.out, 0)));
        }

        IceGrowth grow() {
            Root first = root(0, 0, ground);
            if (first == null) return ice;
            double[] toward = Vec.unit(Vec.mad(back, out, ground ? 0 : .6)), way;
            if (ground) {
                double a = random.next() * Vec.TAU;
                way = tilt(first.out, a, some(8, 30));
            } else {
                double a = random.next() * Vec.TAU;
                way = Vec.mad(toward, along(out, a), some(.05, .30));
            }
            IceSpike great = grow(first, way, 12.8 * size, 1.95 * size, 5, 0);
            double a1 = random.next() * Vec.TAU;
            IceSpike one = across(spot(a1, some(4.6, 6)), great, some(.5, .62), 1, 1.75, 12 * size, 1.35, 3, .25);
            IceSpike two = across(spot(a1 + some(1.7, 2.6), some(4.4, 5.8)), great, some(.34, .48), -1, 1.9, 10.5 * size, 1.2, 2, .35);
            across(spot(a1 + some(3.4, 4.4), some(4.4, 6.4)), one != null ? one : great, some(.45, .65), random.next() < .5 ? 1 : -1, 1.7, 9 * size, 1.2, 2, .5);
            across(spot(a1 - some(.5, 1.1), some(4.4, 6)), two != null ? two : great, some(.45, .65), 1, 1.6, 8 * size, 1, 1, .6);
            for (int i = 0; i < 5; i++) {
                double a = (i + random.next() * .7) * Vec.TAU / 5, d = some(2.4, 5.4);
                Root p = spot(a, d);
                if (p != null) grow(p, tilt(p.out, about(p, random.next() < .75 ? wayOut(p) : random.next() * Vec.TAU, .6), some(18, 52)), some(3.8, 7.2) * broad, some(.8, 1.15) * size, i < 3 ? 1 : 0, d / 8);
            }
            // along what they stand on, close to it
            for (int i = 0; i < 5; i++) {
                double a = (i + random.next() * .8) * Vec.TAU / 5, d = some(2.6, 5.6);
                Root p = spot(a, d);
                if (p != null) grow(p, tilt(p.out, about(p, wayOut(p) + some(-.5, .5), .2), some(60, 78)), some(4, 7.6) * broad * (Vec.dot(Vec.mad(p.at, A, -1), back) > size ? .7 : 1), some(.7, 1.05) * size, 0, d / 7);
            }
            for (int i = 0; i < 9; i++) {
                double a = random.next() * Vec.TAU, d = some(3.5, 9.4);
                Root p = spot(a, d);
                if (p != null) grow(p, tilt(p.out, about(p, random.next() * Vec.TAU, .6), some(0, 58)), some(1.5, 3.8) * broad, some(.42, .75) * size, 0, d / 9);
            }
            // before a rock or a trunk the ground answers too, up through what comes out of it
            if (!ground && A[1] - floor < 9 * Math.max(1, size)) for (int i = 0; i < 7; i++) {
                double x = (i - 3 + some(-.4, .4)) * (thin ? 1.5 : 1.9) * broad;
                Root p = root(x, some(1.6, 5.4) * broad, true);
                if (p == null) continue;
                IceSpike to = i % 3 == 1 && one != null ? one : i % 3 == 2 && two != null ? two : great;
                if (to != null && i % 2 == 1) across(p, to, some(.3, .6), i % 4 < 2 ? 1 : -1, some(1.2, 1.5), 9.5 * broad, some(.9, 1.35) * broad / size, 1, .3 + random.next() * .4);
                else grow(p, tilt(p.out, random.next() * Vec.TAU, some(8, 44)), some(2.4, 5.6) * broad, some(.6, 1.05) * broad, 0, .4 + random.next() * .4);
            }
            for (IceSpike each : ice.roots) each.gone = .1 + (1 - each.start / .5) * .6 + random.next() * .18;
            return ice.done();
        }
    }
    private static double[] along(double[] n, double a) {
        double[] x = Vec.unit(Vec.cross(Math.abs(n[1]) > .8 ? new double[]{0, 0, 1} : new double[]{0, 1, 0}, n)), y = Vec.cross(n, x);
        return Vec.mad(Vec.scale(x, Math.cos(a)), y, Math.sin(a));
    }

    // ---- about something small

    /** The ground under a place, or {@link #NOWHERE}. */
    interface Ground { int at(double x, double z); }
    /** About a body so wide and so high, whose middle is at {@code x} and {@code z}. */
    static IceGrowth cage(int seed, double x, double z, double width, double height, Ground ground) {
        Random random = new Random(seed);
        IceGrowth out = new IceGrowth(.45);
        double more = (width - .6) / 2, tall = Mth.clamp(height / 1.95, .55, 1.4);
        for (int i = 0; i < 6; i++) {
            double a = i / 6.0 * Mth.TWO_PI + random.next() * .3, d = 1.2 + more + random.next() * .12, length = (2.3 + random.next() * 1.1) * tall, in = Math.toRadians(9 + random.next() * 8);
            out.put(new double[]{x + Math.sin(a) * d, 0, z + Math.cos(a) * d}, new double[]{-Math.sin(a) * Math.sin(in), Math.cos(in), -Math.cos(a) * Math.sin(in)},
                    length, .34 + random.next() * .07, new double[]{Math.sin(a) * -.05, 0, Math.cos(a) * -.05}, seed * 41 + i * 9, i * .07, random.next() * .25, ground);
        }
        for (int i = 0; i < 7; i++) {
            double a = i / 7.0 * Mth.TWO_PI + random.next() * .6, d = 1.85 + more + random.next() * .35, length = .55 + random.next() * .6;
            out.put(new double[]{x + Math.sin(a) * d, 0, z + Math.cos(a) * d}, new double[]{Math.sin(a) * .35, 1, Math.cos(a) * .35}, length, length * .25, new double[3], seed * 43 + i * 5,
                    .2 + random.next() * .3, .1 + random.next() * .3, ground);
        }
        return out.done();
    }
    private void put(double[] at, double[] dir, double length, double thick, double[] bend, int seed, double start, double gone, Ground ground) {
        int high = ground.at(at[0], at[2]);
        if (high == NOWHERE) return;
        at[1] = high;
        IceSpike one = new IceSpike(at, Vec.unit(dir), length, thick, bend, seed, null, 0);
        one.start = start;
        one.gone = gone;
        one.floor = high;
        add(one);
    }

    // ---- told to the others

    void write(FriendlyByteBuf out) {
        out.writeFloat((float) size);
        out.writeVarInt(all.size());
        for (IceSpike one : all) {
            out.writeVarInt(one.on == null ? 0 : roots.indexOf(one.on) + 1);
            write(out, one.at);
            write(out, one.dir);
            out.writeFloat((float) one.length);
            out.writeFloat((float) one.thick);
            write(out, one.bend);
            out.writeInt(one.seed);
            if (one.on != null) {
                out.writeFloat((float) one.share);
                continue;
            }
            write(out, one.out);
            for (double d : new double[]{one.start, one.gone, one.under, one.floor, one.way}) out.writeFloat((float) d);
            out.writeBoolean(one.open);
        }
    }
    static IceGrowth read(FriendlyByteBuf in) {
        IceGrowth ice = new IceGrowth(in.readFloat());
        for (int i = Math.min(in.readVarInt(), 512); i > 0; i--) {
            int root = in.readVarInt();
            double[] at = three(in), dir = three(in);
            float length = in.readFloat(), thick = in.readFloat();
            double[] bend = three(in);
            int seed = in.readInt();
            IceSpike one = new IceSpike(at, dir, length, thick, bend, seed, root == 0 ? null : ice.roots.get(root - 1), root == 0 ? 0 : in.readFloat());
            if (root == 0) {
                one.out = three(in);
                one.start = in.readFloat();
                one.gone = in.readFloat();
                one.under = in.readFloat();
                one.floor = in.readFloat();
                one.way = in.readFloat();
                one.open = in.readBoolean();
            }
            ice.add(one);
        }
        return ice;
    }
    private static void write(FriendlyByteBuf out, double[] p) { for (double d : p) out.writeFloat((float) d); }
    private static double[] three(FriendlyByteBuf in) { return new double[]{in.readFloat(), in.readFloat(), in.readFloat()}; }

    /** From 0 to 1, the same row of them for the same seed. */
    public static final class Random {
        private int state;
        public Random(int seed) { state = seed; }
        public double next() {
            state += 0x6D2B79F5;
            int t = (state ^ state >>> 15) * (1 | state);
            t = t + (t ^ t >>> 7) * (61 | t) ^ t;
            return ((t ^ t >>> 14) & 0xFFFFFFFFL) / 4294967296.0;
        }
    }
}
