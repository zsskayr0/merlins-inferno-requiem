package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Where a body fits and how it gets there. What cannot be costs {@link #NO}, and everything else more the rougher it is. */
final class Place {
    private Place() {}
    static final double NO = Double.POSITIVE_INFINITY;

    static double headingOf(double x, double z) { return Math.atan2(-x, -z); }
    /** Something of a body that has its nose to -Z, for one that faces another way. */
    static double[] turned(double heading, double[] v) {
        double c = Math.cos(heading), s = Math.sin(heading);
        return of(c * v[0] + s * v[2], v[1], c * v[2] - s * v[0]);
    }
    /** From 0 to 1, the same for the same two numbers. */
    static double chance(double i, double j) {
        double x = Math.sin(i * 127.1 + j * 311.7 + 13.7) * 43758.5453;
        return x - Math.floor(x);
    }

    /** How it stands over the ground at a place: how high, and how it slopes to its nose and to its side. {@code lies}, 0 to 1: with its belly on it. */
    static double[] seat(Land land, Figure a, double x, double z, double h, double lies) {
        if (land.flat()) return new double[3];
        double s = Math.sin(h), c = Math.cos(h), mx = 0, mz = 0, mh = 0;
        double[][] feet = new double[4][];
        for (int i = 0; i < 4; i++) {
            double[] p = a.stance(i);
            feet[i] = of(p[0], land.tread(x + c * p[0] + s * p[2], z - s * p[0] + c * p[2], h), p[2]);
            mx += p[0] / 4;
            mh += feet[i][1] / 4;
            mz += p[2] / 4;
        }
        double ab = 0, aa = 0, bb = 0, ba = 0;
        for (double[] p : feet) {
            ab += (p[0] - mx) * (p[1] - mh);
            aa += (p[0] - mx) * (p[0] - mx);
            ba += (p[2] - mz) * (p[1] - mh);
            bb += (p[2] - mz) * (p[2] - mz);
        }
        double px = clamp(ab / aa, -.36, .36), pz = clamp(ba / bb, -.40, .40), middle = a.body(), y = mh - px * mx + pz * (middle - mz), over = 0;
        for (int i = 0; i <= 5; i++) for (int j = -1; j <= 1; j++) {
            double u = j * .45, v = lerp(a.fore(), a.aft(), i / 5.0);
            over = Math.max(over, land.at(x + c * u + s * v, z - s * u + c * v) - (y + px * u + pz * (v - middle)));
        }
        return of(y + lerp(Math.max(0, over - .7), over, lies), Math.atan(-pz), Math.atan(px));
    }
    /** What it costs it to be there with a move: nothing on flat ground. */
    static double fits(Land land, Figure a, String move, double x, double z, double h, boolean flip) {
        if (land.flat()) return Math.abs(x) < Land.HALF - 9 && Math.abs(z) < Land.HALF - 9 ? 0 : NO;
        double lies = Breed.lies(move) ? 1 : 0, s = Math.sin(h), c = Math.cos(h), middle = a.body(), sum = 0;
        double[] seat = seat(land, a, x, z, h, lies);
        double rough = a.breed.rough(a.scale), y = seat[0], tz = -Math.tan(seat[1]), tx = Math.tan(seat[2]);
        for (int i = 0; i < 4; i++) {
            double[] p = a.stance(i);
            double q = Math.abs(land.tread(x + c * p[0] + s * p[2], z - s * p[0] + c * p[2], h) - (y + tx * p[0] + tz * (p[2] - middle)));
            if (q > .95 * rough) return NO;
            sum += q * q * 3;
        }
        for (double[] p : a.print(move)) {
            double u = flip ? -p[0] : p[0], v = p[1], wx = x + c * u + s * v, wz = z - s * u + c * v;
            if (Math.abs(wx) > Land.HALF - 3 || Math.abs(wz) > Land.HALF - 3) return NO;
            double over = land.top(wx, wz) - (y + tx * u + tz * (v - middle) + p[2]);
            if (over > .9 * rough || over > -.1 && land.thing(wx, wz) > 0) return NO;
            if (over > 0) sum += over * over * (lies > 0 ? .5 : .25);
        }
        return sum;
    }
    static double fits(Land land, Figure a, String move, double[] at, double h) { return fits(land, a, move, at[0], at[2], h, false); }
    /** Two beside each other are to be about as high. */
    static double level(Land land, Figure a, double[] p, double hp, Figure b, double[] q, double hq, double lies, double most) {
        double d = Math.abs(seat(land, a, p[0], p[2], hp, lies)[0] - seat(land, b, q[0], q[2], hq, lies)[0]);
        return d > most ? NO : d * 2;
    }

    /** A place and a way to face, and on which side of it the other is: 1 its left, -1 its right. All in it is measured from there, mirrored as that says. */
    record Frame(double x, double y, double z, double h, int m) {
        double[] at(double right, double up, double back) {
            double[] q = turned(h, of(right * m, 0, back));
            return of(q[0] + x, y + up, q[2] + z);
        }
        double[] way(double right, double up, double back) { return turned(h, of(right * m, up, back)); }
        double heading(double turn) { return h + turn * m; }
        double heading(double right, double back) {
            double[] d = way(right, 0, back);
            return headingOf(d[0], d[2]);
        }
        double[] middle() { return of(x, y, z); }
        Frame side(int m) { return new Frame(x, y, z, h, m); }
        Frame high(double y) { return new Frame(x, y, z, h, m); }
    }
    static Frame frame(double x, double z, double h) { return new Frame(x, 0, z, h, 1); }

    interface Worth { double of(double x, double z, double h); }
    record Spot(double cost, double x, double z, double h) {
        Frame frame() { return Place.frame(x, z, h); }
    }
    /** Tries many places round a point, those near it first, and gives those that will do, the best of them first. */
    static List<Spot> seek(double x, double z, double seed, double far, int tries, Worth worth) {
        List<Spot> all = new ArrayList<>();
        for (int i = 0; i < tries; i++) {
            double r = far * Math.sqrt(i / (double) tries), t = i * 2.39996 + seed, px = x + Math.cos(t) * r, pz = z + Math.sin(t) * r, h = chance(i, seed) * TAU, c = worth.of(px, pz, h);
            if (c < NO) all.add(new Spot(c + r * .10, px, pz, h));
        }
        all.sort(Comparator.comparingDouble(Spot::cost));
        return all;
    }

    private static final double[] ROUNDS = {-.30, -.12, .06, .24};
    /** The room a body takes in a move, as rounds that nobody walks into: of {@code r} down to its hips, and less along its tail. */
    static List<Land.Round> rounds(Figure a, String move, double x, double z, double h, double r) {
        double[] f = heading(h, 0);
        List<Land.Round> out = new ArrayList<>();
        for (double t : ROUNDS) if (-t * a.length > -a.hips(move)[2]) out.add(new Land.Round(x - f[0] * a.length * t, z - f[2] * a.length * t, r));
        for (int i = 2; i <= a.tails(); i += 2) {
            double[] p = turned(h, a.tail(move, i));
            out.add(new Land.Round(x + p[0], z + p[2], r * lerp(.9, .5, i / (double) a.tails())));
        }
        return out;
    }
    static List<Land.Round> rounds(Figure a, double x, double z, double h, double r) { return rounds(a, "idle", x, z, h, r); }

    /** The longest way anybody goes for a scene, in blocks. */
    private static final double FARTHEST = 42;
    /**
     * How one gets from where it is to a place so that it comes there facing {@code h}: up to it from behind if there is room for that. The first of it is
     * where it is; with only that in it, it is as good as there and steps over. Null when there is no way. {@code careful}: nothing of it, tail and all,
     * may sweep over what it is not to walk into. {@code owner}: where somebody stands that it goes round but may reach over, or null; with a third number in it, wings and all go round them.
     */
    static List<double[]> way(Land land, Figure who, double[] from, double[] to, double h, List<Land.Round> shun, double[] owner, boolean careful, double girth) {
        double[] p = {from[0], from[1]}, q = {to[0], to[2]}, f = heading(h, 0);
        double far = Math.hypot(q[0] - p[0], q[1] - p[1]), wide = who.wide("walk");
        if (far < who.length * .3 && Math.abs(wrap(h - from[2])) < 1.2 && land.clear(p, q, Math.min(1, wide * .6), List.of())) return List.of(p);
        List<Land.Round> solid = solid(shun, girth);
        if (over(who, q[0], q[1], h, solid.stream().map(s -> careful ? s : new Land.Round(s.x(), s.z(), s.r() * .7)).toList())) return null;
        // whatever it already stands in is not in its way out
        List<Land.Round> open = (owner == null ? shun.stream() : java.util.stream.Stream.concat(shun.stream(), java.util.stream.Stream.of(new Land.Round(owner[0], owner[1], owner.length > 2 ? wide + .6 : 1.6)))).map(s -> s.holds(p[0], p[1]) ? new Land.Round(s.x(), s.z(), Math.hypot(p[0] - s.x(), p[1] - s.z()) * .95) : s).toList();
        for (double less : new double[]{1, .8, .64}) {
            List<Land.Round> about = open.stream().map(s -> new Land.Round(s.x(), s.z(), s.r() * less)).toList();
            for (double r : new double[]{wide + .1, wide * .9}) for (double back : new double[]{.45, .28, .12}) {
                double[] before = {q[0] - f[0] * who.length * back, q[1] - f[2] * who.length * back};
                if (!land.clear(before, q, r * .8, List.of())) continue;
                List<double[]> path = land.way(p, before, r, about);
                if (path == null) continue;
                List<double[]> all = new ArrayList<>(path);
                all.add(q);
                if (length(all) > FARTHEST || !turns(land, who, from, all.get(1)) || careful && sweeps(who, from, all, h, solid)
                        || owner != null && owner.length > 2 && sweeps(who, from, all, h, List.of(new Land.Round(owner[0], owner[1], .62)))) continue;
                return all;
            }
        }
        return null;
    }
    /** Whether it can turn where it stands to where the way begins. */
    private static boolean turns(Land land, Figure who, double[] from, double[] next) {
        if (fits(land, who, "idle", from[0], from[1], from[2], false) >= NO) return true; // it stands there all the same
        double d = wrap(headingOf(next[0] - from[0], next[1] - from[1]) - from[2]);
        for (double k : new double[]{.35, .7, 1}) if (fits(land, who, "idle", from[0], from[1], from[2] + d * k, false) >= NO) return false;
        return true;
    }
    /** The rounds as wide as what is in them, with some air round the thinner ends of it. */
    private static List<Land.Round> solid(List<Land.Round> shun, double girth) {
        double widest = shun.stream().mapToDouble(Land.Round::r).max().orElse(1), as = girth / widest;
        return shun.stream().map(s -> new Land.Round(s.x(), s.z(), s.r() * as + (s.r() < widest * .95 ? girth / 3 : 0))).toList();
    }
    private static boolean sweeps(Figure who, double[] from, List<double[]> way, double h, List<Land.Round> shun) {
        double turns = Line.turns(from, from[2], way);
        for (double t = 0; t <= Math.abs(turns); t += .2) if (over(who, from[0], from[1], from[2] + Math.copySign(t, turns), shun)) return true;
        List<double[]> stops = new ArrayList<>(Line.stops(way));
        stops.addFirst(of(from[0], from[1], from[2] + turns));
        stops.add(of(way.getLast()[0], way.getLast()[1], h));
        Line line = Line.through(stops);
        // up to its place it comes as near as it has to; before that its wings need their room
        double wings = Math.max(0, who.wide("walk") - who.breed.girth(who.scale)) * .8;
        List<Land.Round> past = shun.stream().map(s -> new Land.Round(s.x(), s.z(), s.r() + wings)).toList();
        for (double u = 0; u < line.length; u += .8) {
            double[] p = line.at(u), a = line.at(u - .25), b = line.at(u + .25);
            if (over(who, p[0], p[1], headingOf(b[0] - a[0], b[1] - a[1]), u < line.length - 3 ? past : shun)) return true;
        }
        return false;
    }
    private static boolean over(Figure who, double x, double z, double h, List<Land.Round> shun) {
        double[] f = heading(h, 0), end = who.tail("idle", who.tails());
        double front = who.snout("idle")[2], back = end[2];
        for (int i = who.breed.nears(); i <= 9; i++) for (Land.Round s : shun) {
            double far = lerp(front, back, i / 9.0);
            if (Math.hypot(x - f[0] * far - s.x(), z - f[2] * far - s.z()) < s.r()) return true;
        }
        return false;
    }
    static double length(List<double[]> way) {
        double all = 0;
        for (int i = 1; i < way.size(); i++) all += Math.hypot(way.get(i)[0] - way.get(i - 1)[0], way.get(i)[1] - way.get(i - 1)[1]);
        return all;
    }
    /** Whether two can be on their ways at once without coming near each other. */
    static boolean apart(List<double[]> one, List<double[]> other, double least) {
        Line a = new Line(one), b = new Line(other);
        for (double u = 0; u <= a.length + .5; u++) for (double v = 0; v <= b.length + .5; v++) {
            double[] p = a.at(u), q = b.at(v);
            if (Math.hypot(p[0] - q[0], p[1] - q[1]) < least) return false;
        }
        return true;
    }
}
