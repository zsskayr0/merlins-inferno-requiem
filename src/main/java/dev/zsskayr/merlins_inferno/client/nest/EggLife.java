package dev.zsskayr.merlins_inferno.client.nest;

import static dev.zsskayr.merlins_inferno.client.nest.Turn.*;
import static dev.zsskayr.merlins_inferno.nest.EggBirth.ease;
import static dev.zsskayr.merlins_inferno.nest.EggBirth.span;

import dev.zsskayr.merlins_inferno.client.nest.EggModel.Piece;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggBirth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An egg while it is kept and as it opens: where each of its scales is, how it is tinted and lit, and what goes on about it.
 * The same moment always gives the same picture. A shell is hard: no scale moves until it hatches. After the drawing in
 * merlins_inferno_docs/docs/wyvern/hatching/v01/source/hatch.js.
 */
final class EggLife {
    /**
     * A moment of it: days along, seconds since it began to hatch or -1, its own clock, how right the place is and how near its
     * keeper, which way they are, its heartbeats so far and its lava's time, how high it lies over the floor, and whether in a Nest block.
     */
    record Moment(double day, double birth, double clock, double live, double near, double front, double pulse, double boil, double raised, boolean nested) {}
    /** One scale at that moment. */
    static final class Look {
        double size = 1;
        double[] turn, pin, go, tint, glow;
        /** Off the egg: how high it still is for having lain there; not a number while it is a part of it. */
        double off = Double.NaN;
    }

    private final EggModel model;
    private final WyvernSpecies species;
    private final double opens, open;
    private final List<Piece> pieces;
    private final Look[] looks;
    final Bits bits = new Bits();

    private Moment m;
    private double b, t, day, x, grow, left;
    /** How the whole egg is turned, and how high it is. */
    private double[] whole = NONE;
    private double high;

    EggLife(WyvernSpecies species) {
        this.species = species;
        model = EggModel.of(species);
        pieces = model.pieces();
        looks = new Look[pieces.size()];
        opens = EggBirth.opens(species);
        open = EggBirth.open(species);
    }
    EggModel model() { return model; }
    Look[] looks() { return looks; }
    List<Piece> pieces() { return pieces; }
    double[] whole() { return whole; }
    double high() { return high; }
    boolean opening() { return b >= opens; }

    /** By chance, but the same for the same two numbers. */
    private static double rnd(double i, double j) {
        double v = Math.sin(i * 127.1 + j * 311.7 + 13.7) * 43758.5453;
        return v - Math.floor(v);
    }
    private static double rnd(double i) { return rnd(i, 0); }
    private static double unit01(double v) { return Math.clamp(v, 0, 1); }

    /** {@code all}: with what goes on about it, and not only its own scales. */
    void at(Moment now, boolean all) {
        m = now;
        b = now.birth;
        t = now.clock;
        day = now.day;
        bits.clear();
        x = b < 0 ? 0 : unit01((b - opens) / (open - opens));
        grow = unit01(day / 3);
        left = b < 0 ? 1 : 1 - span(b, EggBirth.GONE - 4, EggBirth.GONE - .3);
        double live = now.live, wake = b < 0 ? 0 : span(b, 0, opens), away = b < 0 ? 1 : 1 - span(b, opens, open), beat = live * beat(now.pulse);
        // now and then the one inside knocks
        double knock = 0;
        if (b >= 0 || day > 2.2) {
            double per = b >= 0 ? EggBirth.KNOCKS : 4.2, q = (b >= 0 ? b : t) % per;
            knock = live * Math.exp(-q * 9) * Math.sin(q * 34) * (b >= 0 ? .05 + .06 * wake : .035) * away;
            if (species == WyvernSpecies.BOREAL && b > 2.4) knock = 0;
        }
        double lean = live * now.near * ease(day - 1.8) * .07 * away * (.75 + .25 * Math.sin(t * .9));
        double floats = species == WyvernSpecies.TEMPEST ? live * ease((day - 2) / .8) * away * (.075 + .02 * Math.sin(t * 1.4)) : 0;
        whole = mul(about(Math.cos(now.front), 0, -Math.sin(now.front), lean), about(0, 0, 1, knock));
        high = now.raised + floats;
        sparking();
        for (int i = 0; i < looks.length; i++) {
            Piece s = pieces.get(i);
            Look w = looks[i] = new Look();
            switch (species) {
                case SOLSTICE -> melts(s, w, live, beat, wake);
                case TEMPEST -> scatters(s, w);
                case VERDANT -> unfolds(s, w);
                case BOREAL -> freezes(s, w, live, wake);
            }
            if (b < 0 && live < 1) { // dull where it cannot come along
                double[] had = w.tint == null ? new double[]{.30, .30, .30, 0} : w.tint;
                w.tint = new double[]{lerp(.30, had[0], live), lerp(.30, had[1], live), lerp(.30, had[2], live), lerp(.5, had[3], live)};
            }
            Double k = lit.get(s.no());
            if (k != null) w.glow = new double[]{.02 * k, .07 * k, .11 * k};
            w.size *= left;
        }
        heat = 0;
        if (live > .02 && all) switch (species) {
            case SOLSTICE -> fire(live, wake);
            case TEMPEST -> {
                leaves(live);
                crackle();
            }
            case VERDANT -> garden(live);
            case BOREAL -> ice(live);
        }
    }
    private static double beat(double pulse) {
        double at = pulse - Math.floor(pulse);
        return bump(at, .1) + .7 * bump(at, .27);
    }
    private static double bump(double x, double c) { return Math.exp(-(x - c) * (x - c) / (.045 * .045)); }

    /** Where a place on a scale is as that scale is now. */
    double[] placed(Piece s, Look w, double[] p) {
        if (w.size != 1) p = plus(times(s.middle(), 1 - w.size), times(p, w.size));
        if (w.turn != null) p = plus(plus(on(w.turn, minus(p, w.pin)), w.pin), w.go);
        return Double.isNaN(w.off) ? all(p) : new double[]{p[0], p[1] + w.off, p[2]};
    }
    double[] turned(Look w, double[] n) {
        if (w.turn != null) n = on(w.turn, n);
        return Double.isNaN(w.off) ? on(whole, n) : n;
    }
    private double[] all(double[] p) {
        double[] o = on(whole, p);
        o[1] += high;
        return o;
    }

    // ---- how each of them opens

    /** Its scales run down it, and set as a ring of black glass. */
    private void melts(Piece s, Look w, double live, double beat, double wake) {
        double heat = live * (.14 + .75 * grow + .6 * wake) * (.45 + .75 * beat) * (s.shell() ? 1 : .05 + .30 * wake);
        w.glow = new double[]{heat, heat * .36, heat * .07};
        if (b < 0) return;
        if (s.shell()) {
            w.size = 1 - span(b, opens - .2, opens + 1);
            return;
        }
        double at = (1 - s.up()) * .55 + rnd(s.no()) * .12, u = unit01((x - at) / .42);
        if (u <= 0) return;
        double e = ease(u), far = lerp(s.far(), .90 + .30 * rnd(s.no(), 2), e * e);
        double[] p = polar(s.turn() + (rnd(s.no(), 3) - .5) * .3, far, lerp(s.middle()[1], .02 + .04 * rnd(s.no(), 4) - m.raised, Math.pow(u, 2.2)));
        w.go = minus(p, s.middle());
        w.turn = about(s.across(), -e * 1.45);
        w.pin = s.middle();
        double hot = Math.sin(Math.min(1, u * 1.25) * Math.PI), cool = span(b, open - 1, open + 3) * e, embers = e * (1 - cool);
        w.tint = new double[]{.10, .085, .12, e * .93};
        w.glow = new double[]{hot * .95 + embers * .5, hot * .34 + embers * .12, hot * .05};
        w.size = lerp(1, .85, e);
    }

    /** They lift off and go round it, ever wider, and then the wind lets go. */
    private void scatters(Piece s, Look w) {
        if (b < 0) return;
        if (s.shell()) {
            w.size = 1 - span(b, opens - .2, opens + 1);
            return;
        }
        int i = s.no();
        double late = ((1 - s.up()) * .34 + rnd(i) * .08) * (open - opens), u = Math.max(0, b - opens - late);
        if (u <= 0) return;
        double end = open + .5 + rnd(i, 5) * .9 - opens - late, k = Math.min(u, end), rise = 1 - Math.exp(-k * .9), wide = .45 + .35 * rnd(i, 6);
        double a = s.turn() - (k * 1.2 + k * k * .33), y = s.middle()[1] + (.55 + rnd(i, 7) - .4 * s.up()) * rise, fall = 0;
        double[] p = polar(a, s.far() + wide * (1 - Math.exp(-k * .8)), y);
        if (u > end) {
            double lands = Math.sqrt(2 * (y + m.raised) / 3.2), f = Math.min(u - end, lands), far = s.far() + wide * (1 - Math.exp(-end * .8));
            p = plus(p, times(polar(a - Math.PI / 2, 1, 0), (1.2 + .66 * end) * far * .42 * f));
            p[1] = Math.max(.02 - m.raised, y - 1.6 * f * f);
            fall = f / lands;
        }
        double[] heading = about(0, 1, 0, a - s.turn()), air = mul(heading, about(s.across(), k * (3 + 3 * rnd(i, 8)) % ROUND)), flat = mul(heading, s.flat() ? NONE : about(s.across(), -1.5));
        w.go = minus(p, s.middle());
        w.pin = s.middle();
        w.turn = fall > 0 ? between(air, flat, ease(fall)) : air;
        w.off = m.raised;
    }

    /** It opens as a flower does: each petal turns out at its foot, and curls more towards its tip. */
    private void unfolds(Piece s, Look w) {
        if (b < 0) return;
        if (s.shell()) {
            w.size = 1 - span(b, opens - .1, opens + .5);
            return;
        }
        if (x <= 0) return;
        long petal = Math.round(s.turn() / (Math.PI / 4));
        boolean odd = petal % 2 != 0;
        double a = petal * Math.PI / 4, after = Math.max(0, b - open), e = ease((x - (odd ? 0 : .16)) / .84) * (1 + .06 * Math.sin(after * 3) * Math.exp(-after * .8));
        double[] side = {Math.cos(a), 0, -Math.sin(a)}, c = s.middle(), pin = polar(a, .46, .26), q = polar(a, .36, .42);
        double[] foot = about(side, e * (odd ? 1.36 : 1.18)), tip = about(side, e * .42 * unit01((c[1] - .42) / .3));
        double[] bent = plus(on(tip, minus(c, q)), q);
        w.turn = mul(foot, tip);
        w.pin = c;
        w.go = minus(plus(on(foot, minus(bent, pin)), pin), c);
    }

    /** Rime climbs it; it freezes through, all is still, and the ice breaks. */
    private void freezes(Piece s, Look w, double live, double wake) {
        int i = s.no();
        w.tint = new double[]{.80, .90, .98, .78 * live * unit01(grow * 1.15 + wake * .9 - s.up() * .9 + (rnd(i) - .5) * .3)};
        if (b > 2.2) {
            double c = span(b, 3.3, opens);
            w.tint = new double[]{.72, .87, .99, .9};
            w.glow = s.shell() ? new double[]{.25 * c, .7 * c, .9 * c} : new double[]{.05 * c, .14 * c, .18 * c};
        }
        if (b < opens) return;
        boolean top = s.up() > .52;
        double parts = ROUND / (top ? 3 : 5), a = Math.floor((s.turn() + (top ? .4 : 0)) / parts + .5) * parts - (top ? .4 : 0), u = b - opens;
        double out = top ? 1.15 : .8, high = top ? .5 : .15, thrown = top ? 2.1 : 1.1, lands = (thrown + Math.sqrt(thrown * thrown + 18 * high)) / 9, f = Math.min(u, lands), after = Math.max(0, u - lands);
        double[] pin = polar(a, .3, top ? .66 : .28), turn = about(Math.cos(a), 0, -Math.sin(a), Math.min(1, u / lands) * (top ? 2.1 : 1.35));
        double[] c = plus(plus(on(turn, minus(s.middle(), pin)), pin), polar(a, out * f * 1.7, thrown * f - 4.5 * f * f));
        if (after > 0) {
            c = plus(c, polar(s.turn() + rnd(i, 2) * 2, .22 * (1 - Math.exp(-after * 5)) * (1 + rnd(i)), 0));
            c[1] = lerp(c[1], .02 + .05 * rnd(i, 3), Math.min(1, after * 5));
        }
        c[1] = Math.max(c[1], .02);
        w.turn = turn;
        w.pin = s.middle();
        w.go = minus(c, s.middle());
        w.off = m.raised * (1 - Math.min(1, u / lands));
        double g = Math.max(0, 1 - u * 2.2);
        w.tint = new double[]{.62, .78, .92, .8};
        w.glow = new double[]{.25 * g, .5 * g, .6 * g};
        if (s.shell()) w.size = Math.max(0, 1 - u * 5);
    }

    // ---- the Solstice: lava in its nest, embers, and the heat of it

    private static final double[][] LAVA = {{.60, .13, .03}, {.80, .27, .04}, {.93, .44, .07}, {.98, .63, .14}, {1, .84, .36}}, CRUST = {{.09, .07, .08}, {.13, .10, .11}, {.17, .13, .13}};
    private record Bubble(double id, double u, double lasts, double[] p, double big) {}

    private void fire(double live, double wake) {
        double much = b < 0 ? Math.pow(grow, .65) : 1, after = b < 0 ? 0 : Math.max(0, b - open);
        if (m.nested) lava(much * live, wake);
        double strong = live * (b < 0 ? much : 1 + .35 * wake) * (1 - ease((x - .15) / .7));
        heat = strong;
        long n = Math.round(live * (4 + 26 * Math.max(0, grow - .2) + (b >= 0 ? 34 * (1 - Math.min(1, after / 3)) : 0)) * left);
        for (int i = 0; i < n; i++) {
            double lasts = 1.8 + rnd(i) * 1.6, q = t / lasts + rnd(i, 1), u = q - Math.floor(q), a = rnd(i, Math.floor(q) + 2) * ROUND, f = 1 - u;
            double[] p = polar(a + u * .8, .30 + .12 * rnd(i, 3) + .10 * Math.sin(u * 5 + i), .25 + u * (.8 + .7 * rnd(i, 4)));
            bits.cube(Bits.BRIGHT, p, .012 + .022 * f, new double[]{1, .35 + .45 * f * f, .08 + .15 * f * f});
        }
    }
    /** It wells up a little higher each day, and bubbles; when the egg opens it sinks away and sets under the hatchling. */
    private void lava(double k, double wake) {
        double sinks = b < 0 ? 0 : ease((b - opens - .4) / (open - opens - .6)), cold = b < 0 ? 0 : unit01((b - open + 1.6) / 4);
        double top = lerp(lerp(lerp(.165, .395, k), .175, sinks), .10, 1 - left), wide = lerp(.60, .74, Math.min(1, k * 1.6)), px = 1 / 16.0, hot = b < 0 ? k : 1 + .5 * wake, quick = .7 + .3 * hot;
        List<Bubble> all = new ArrayList<>();
        for (int i = 0; i < 15 && sinks <= .55; i++) {
            double lasts = 1.5 + 1.5 * rnd(i, 1), q = m.boil / lasts + rnd(i, 2), c = Math.floor(q), id = i * 23 + c * 7;
            if (rnd(id, 1) > .22 + .78 * k) continue;
            double side = Math.floor(rnd(id, 2) * 4) * Math.PI / 2, aside = (rnd(id, 3) - .5) * .95;
            all.add(new Bubble(id, q - c, lasts / quick, polar(side + aside, .545 + .07 * rnd(id, 4), top), .09 + .10 * rnd(id, 5)));
        }
        // still pools and slow bright veins, square by square
        for (int i = -12; i < 12; i++) for (int j = -12; j < 12; j++) {
            double X = (i + .5) * px, Z = (j + .5) * px;
            if (Math.hypot(X, Z) > wide) continue;
            double wave = Math.sin(i * .55 + t * .32) + Math.sin(j * .62 - t * .27) + Math.sin((i + j) * .38 + t * .21) + Math.sin((i - j) * .47 - t * .24);
            double v = Math.clamp(.42 + wave * .17 + .20 * (rnd(i * 31 + j * 57 + 4000, 3) - .5), 0, .999);
            for (Bubble p : all) { // the ring one leaves as it bursts
                double f = p.u - .62;
                if (f > 0 && Math.abs(Math.hypot(X - p.p[0], Z - p.p[2]) - f * .75) < .05) v = Math.min(.999, v + .45 * (1 - f / .38));
            }
            double[] c = LAVA[(int) (v * 5)];
            double set = unit01(cold * 1.7 - v * .75);
            if (set > 0) c = mix(c, CRUST[(int) (rnd(i * 13 + j * 71 + 900, 4) * 3)], set);
            double a = i * px, e = j * px;
            bits.face(set > .8 ? Bits.SOLID : Bits.BRIGHT, Bits.UP, new double[]{a, top, e}, new double[]{a + px, top, e}, new double[]{a + px, top, e + px}, new double[]{a, top, e + px}, c);
        }
        // a bubble swells, shines, bursts, and throws a few drops that fall back
        for (Bubble p : all) {
            if (p.u < .62) {
                double w = p.big * (.35 + .65 * ease(p.u / .62));
                double[] q = {p.p[0] + (p.u > .5 ? .006 * Math.sin(t * 60) : 0), top + w * .22, p.p[2]};
                bits.cube(Bits.BRIGHT, q, w * 1.25, w * .5, LAVA[1]);
                bits.cube(Bits.BRIGHT, along(q, Bits.UP, w * .38), w * .95, w * .4, LAVA[2]);
                bits.cube(Bits.BRIGHT, along(q, Bits.UP, w * .66), w * .55, w * .24, LAVA[p.u > .45 ? 4 : 3]);
                continue;
            }
            double f = (p.u - .62) * p.lasts, n = 4 + Math.floor(5 * rnd(p.id, 6));
            for (int i = 0; i < n; i++) {
                double a = rnd(p.id + i, 7) * ROUND, y = (1.2 + 1.1 * rnd(p.id + i, 8)) * f - 2.6 * f * f, s = .10 + .14 * rnd(p.id + i, 9);
                if (y >= 0) bits.cube(Bits.BRIGHT, plus(p.p, new double[]{Math.sin(a) * s * f, y + .02, Math.cos(a) * s * f}), .030 + .026 * rnd(p.id + i, 10), LAVA[Math.max(1, 4 - (int) (f * 4))]);
            }
        }
    }
    private double heat;
    /** The light it throws about it, soft, breathing with the fire: round discs that face whoever looks, {@code right} and {@code up} being theirs. */
    void glare(double[] right, double[] up) {
        double strong = heat * (.92 + .08 * Math.sin(t * 1.7));
        if (strong < .02) return;
        int rings = 9, round = 24;
        double[] out = cross(right, up);
        for (int i = 0; i < rings; i++) for (int j = 0; j < round; j++) {
            double r = i / (double) rings, s = (i + 1.0) / rings, a = j * ROUND / round, e = (j + 1) * ROUND / round;
            both(out, glare(right, up, a, r), glare(right, up, a, s), glare(right, up, e, s), glare(right, up, e, r), warm(r, strong), warm(s, strong));
        }
    }
    private static double[] glare(double[] right, double[] up, double a, double r) { return along(along(new double[]{0, .60, 0}, right, Math.cos(a) * r * 1.35), up, Math.sin(a) * r * 1.35); }
    private static double[] warm(double r, double strong) {
        return times(mix(new double[]{.75, .20, .03}, new double[]{1, .55, .16}, unit01(1.3 - r * 2)), Math.pow(1 - r, 2.2) * strong * 1.15);
    }
    /** Mere light, seen from either side; the first and the last corner are of one colour, the two between of another. */
    private void both(double[] out, double[] a, double[] b, double[] c, double[] d, double[] in, double[] rim) {
        bits.face(Bits.LIGHT, out, a, b, c, d, in, rim, rim, in);
        bits.face(Bits.LIGHT, times(out, -1), a, b, c, d, in, rim, rim, in);
    }

    // ---- the Tempest: leaves in the wind, and sparks along its seams

    private record Spark(List<double[]> way, double k, double id) {}
    private final List<Spark> sparks = new ArrayList<>();
    private final Map<Integer, Double> lit = new HashMap<>();

    /** Each runs from scale to scale along the seams for a blink: few on the first day, many by the third. */
    private void sparking() {
        sparks.clear();
        lit.clear();
        if (species != WyvernSpecies.TEMPEST || b > opens + .5 || m.live < .5) return;
        double often = b >= 0 ? 1 : lerp(.12, .85, grow);
        List<Piece> all = pieces.stream().filter(s -> !s.shell() && !s.flat()).toList(), tops = all.stream().filter(s -> s.up() > .42).toList();
        for (int c = 0; c < 8; c++) {
            double lasts = (b >= 0 ? .8 : 2.1) + c * .19, q = t / lasts + c * .29, n = Math.floor(q), age = (q - n) * lasts, id = n * 7 + c * 131, goes = .26 + .2 * rnd(id, 1);
            if (age > goes || rnd(id, 2) > often) continue;
            double blink = Math.floor(age / .06), k = (rnd(id + blink, 3) > .22 ? 1 : .35) * (1 - .5 * age / goes), way = rnd(id, 5) * ROUND;
            Piece at = tops.get((int) (rnd(id, 4) * tops.size()));
            List<double[]> path = new ArrayList<>();
            Set<Integer> been = new HashSet<>();
            for (int h = 0; h < 6 + 5 * rnd(id, 6); h++) {
                been.add(at.no());
                lit.merge(at.no(), k, Math::max);
                path.add(along(new double[]{at.middle()[0], at.low() + .012, at.middle()[2]}, at.out(), .06));
                Piece best = null;
                double least = 9;
                for (Piece s : all) {
                    if (been.contains(s.no())) continue;
                    double[] d = minus(s.middle(), at.middle());
                    double l = Math.sqrt(dot(d, d));
                    if (l > .3) continue;
                    double side = Math.IEEEremainder(s.turn() - at.turn(), ROUND) * at.far(), w = l - .8 * (side * Math.cos(way) + d[1] * Math.sin(way)) + .10 * rnd(s.no() + id, 7);
                    if (w < least) {
                        least = w;
                        best = s;
                    }
                }
                if (best == null) break;
                at = best;
            }
            sparks.add(new Spark(path, k, id + blink));
        }
    }
    private void crackle() {
        for (Spark s : sparks) for (int i = 0; i + 1 < s.way.size(); i++) {
            double[] a = s.way.get(i), z = s.way.get(i + 1), h = {(a[0] + z[0]) / 2, a[1], (a[2] + z[2]) / 2}, v = {h[0], z[1], h[2]}, c = {.50 + .45 * s.k, .74 + .24 * s.k, 1};
            double g = s.id + i * 9;
            double[][] way = {along(mix(a, h, .5), Bits.UP, off(g, 1)), along(h, Bits.UP, off(g, 2)), plus(mix(h, v, .5), new double[]{off(g, 3), 0, off(g, 4)}), along(v, Bits.UP, off(g, 5)), z};
            double[] p = all(a);
            for (double[] q : way) {
                double[] e = all(q), d = minus(e, p);
                double l = Math.sqrt(dot(d, d));
                if (l < .004) continue;
                bits.bar(Bits.BRIGHT, p, times(d, 1 / l), l + .003, .011, .009, c, c);
                p = e;
            }
            if (rnd(s.id, i + 20) > .6) bits.bar(Bits.BRIGHT, all(h), on(whole, unit(rnd(s.id, i + 21) - .5, -.5 - rnd(s.id, i + 22), rnd(s.id, i + 23) - .5)), .05 + .05 * rnd(s.id, i + 24), .008, .003, c, c);
        }
    }
    private static double off(double i, int j) { return .022 * (rnd(i, j) - .5); }

    /** Autumn leaves as the game would draw them: flat square pixels, three tones and a stalk. */
    private static final String[][] LEAF = {{"..a..", ".abb.", "abcba", ".bcb.", "..s..", "..s.."}, {".ab.", "abcb", "bcba", ".bs.", "..s."}, {"a.b.a", "abcba", ".bcb.", "abcba", "..s..", "..s.."}};
    private static final double[][] AUTUMN = {{.78, .30, .10}, {.90, .52, .13}, {.62, .17, .10}, {.86, .68, .22}, {.50, .30, .13}};
    private static final double[] STALK = {.33, .20, .11};
    private void leaf(double[] p, double a, double tip, double roll, double px, double[] c, int kind) {
        double[] r = mul(about(0, 1, 0, a), mul(about(1, 0, 0, tip), about(0, 0, 1, roll))), d = on(r, 0, 0, px), x = on(r, px, 0, 0), dark = times(c, .78), light = times(c, 1.22);
        String[] rows = LEAF[kind];
        for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) {
            double[] k = switch (rows[j].charAt(i)) {
                case 'a' -> dark;
                case 'b' -> c;
                case 'c' -> light;
                case 's' -> STALK;
                default -> null;
            };
            if (k == null) continue;
            double[] q = along(along(p, x, i - rows[j].length() / 2.0), d, j - rows.length / 2.0), e = plus(q, x);
            bits.face(Bits.SOLID, Bits.UP, q, e, plus(e, d), plus(q, d), k);
        }
    }
    /** They lie about its nest; each day more of them rise and go round it, a slow storm. When it is born the wind lets go, and they stay where they fall. */
    private void leaves(double live) {
        double stop = open + .4, w = -.62;
        for (int i = 0; i < 108; i++) {
            double h = rnd(i, 1), up = live * (b >= 0 ? 1 : ease((day - .15 - 2.5 * rnd(i, 2)) / .45)), f = Math.max(0, b - stop - 1.6 * rnd(i, 5)), T = t - f, low = .012 + .002 * (i % 4);
            double a = i % 3 * ROUND / 3 + h * 3.6 + .55 * (rnd(i, 4) - .5) + .12 * Math.sin(T * .4 + i) + w * T + w * (1 - Math.exp(-1.1 * f)) / 1.1;
            double y = Math.max(low, .22 + 1.15 * h + .06 * Math.sin(T * .5 + i) - .42 * f), far = .90 + .30 * h * h + .10 * rnd(i, 8) + .04 * Math.sin(T * .37 + i * 2) + .22 * (1 - Math.exp(-.8 * f));
            double k = up * (f > 0 ? unit01((y - .012) / .12) : 1), face = up < 1 ? lerp(i, IEEE(a + Math.PI), up) : a + Math.PI;
            double[] p = mix(polar(rnd(i, 6) * ROUND, 1.0 + .75 * rnd(i, 7), low), polar(a, far, y), up);
            leaf(p, face + .5 * Math.sin(i), k * (.45 * Math.sin(T * .9 + i)), k * (.5 + .7 * Math.sin(T * .7 + i * 1.7)), (i % 3 == 0 ? .031 : .026) * left * live, AUTUMN[i % 5], i % 3);
        }
    }
    private static double IEEE(double a) { return Math.IEEEremainder(a, ROUND); }

    // ---- the Verdant: shoots, buds and flowers on its scales, and the petals within

    private static final double[][] PETAL = {{.93, .55, .68}, {.97, .90, .93}, {.80, .62, .92}, {.98, .86, .45}}, ROSE = {{.72, .20, .36}, {.86, .40, .52}, {.95, .66, .72}, {.99, .88, .86}};
    private static final double[] STEM = {.24, .44, .16}, SHOOT = {.38, .60, .22}, BLADE = {.40, .62, .24}, POLLEN = {.98, .82, .30}, WIDE = {.13, .25, .28, .17};
    private void garden(double live) {
        double shown = live * left;
        for (int n = 0; n < looks.length; n++) {
            Piece s = pieces.get(n);
            int i = s.no();
            if (s.shell() || s.flat() || rnd(i, 9) > .34) continue;
            double born = rnd(i, 1) * 1.5, g = ease((day - born) / 1.1) * shown;
            if (g <= 0) continue;
            // they ride the petal they grew on, and turn up to the light as it opens
            double u = b < 0 ? 0 : ease(x), l = (.07 + .10 * g) * g, near = m.near * .5 * ease(day - 2);
            double[] p = placed(s, looks[n], along(along(s.middle(), s.out(), lerp(.055, -.03, u)), Bits.UP, .02));
            double[] way = unit(s.out()[0] * .8 + .15 * Math.sin(t * 1.1 + i) + near * Math.sin(m.front), .75 + 1.6 * u, s.out()[2] * .8 + near * Math.cos(m.front) + .1 * Math.cos(t * .9 + i)), e = along(p, way, l);
            bits.bar(Bits.SOLID, p, way, l, .016 * shown, .012 * shown, STEM, SHOOT);
            bits.flake(along(p, way, l * .55), i, .5, .022 * g, BLADE);
            double bud = ease((day - 1.3 - born * .4) / .7) * shown, open = ease((day - 2.05 - rnd(i, 4) * .5) / .5) * shown;
            double[] c = PETAL[i % 4];
            if (bud > 0 && open < 1) bits.cube(Bits.SOLID, e, .034 * bud, times(c, .85));
            if (open <= 0) continue;
            for (int k = 0; k < 5; k++) {
                double a = k / 5.0 * ROUND + i;
                bits.flake(plus(e, new double[]{Math.cos(a) * .032 * open, .012, Math.sin(a) * .032 * open}), a, .3, .023 * open, c);
            }
            bits.cube(Bits.SOLID, along(e, Bits.UP, .02), .02 * shown, POLLEN);
        }
        // the inner petals, rose at the heart and pale at the tip
        if (b > opens) for (int j = 0; j < 8; j++) {
            double a = j * Math.PI / 4 + .2, e = ease((x - (j % 2 == 1 ? 0 : .16)) / .84), bends = e * (j % 2 == 1 ? 1.12 : .86);
            double[] side = {Math.cos(a), 0, -Math.sin(a)}, p = polar(a, .22, .30);
            for (int i = 0; i < 3; i++) {
                double[] d = on(about(side, bends), 0, 1, 0);
                bits.slab(p, d, side, .155 * left, WIDE[i] * left, WIDE[i + 1] * left, .016 * left, ROSE[i], ROSE[i + 1]);
                p = along(p, d, .155 * left);
                bends += .24 * e;
            }
        }
        if (day > 2.2 || b >= 0) for (int i = 0; i < 10; i++) {
            double q = t / (4 + 2 * rnd(i)) + rnd(i, 1), u = q - Math.floor(q);
            falls(i, u, .024 * shown * Math.min(1, Math.min(u * 10, (1 - u) * 8)));
        }
        // those the opening shakes off come down once, and stay where they land
        if (b > 2.4) for (int i = 10; i < 54; i++) {
            double u = (b - 2.4 - 6.5 * rnd(i, 1)) / (4 + 2 * rnd(i));
            if (u > 0) falls(i, Math.min(1, u), .024 * left * Math.min(1, u * 10));
        }
    }
    private void falls(int i, double u, double w) {
        double[] c = PETAL[i % 3], p = polar(rnd(i, 2) * ROUND + u, .35 + .7 * u + .1 * Math.sin(u * 9 + i), Math.max(.012, 1.15 - 1.2 * u + .08 * Math.sin(u * 14 + i)));
        if (u < 1) bits.flake(p, u * 9 + i, u * 11, w, c);
        else bits.slab(p, new double[]{Math.cos(i), 0, Math.sin(i)}, new double[]{-Math.sin(i), 0, Math.cos(i)}, w * 1.7, w * 1.6, w * 1.2, .006, c, c);
    }

    // ---- the Boreal: needles of ice, snow, and the northern lights

    private static final double[] DEEP = {.50, .70, .92}, PALE = {.90, .97, 1}, BROKEN = {.70, .85, .98}, SNOW = {.86, .94, 1};
    private void ice(double live) {
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * ROUND + rnd(i) * .3, g = ease(day - .7 - rnd(i, 1) * 1.1) * (1 + (b >= 0 ? .5 * span(b, 0, 2.4) : 0)) * live * left;
            if (g <= 0) continue;
            double[] p = polar(a, .92 + .12 * rnd(i, 3), 0);
            if (b > opens && Math.abs(Math.IEEEremainder(a - m.front, ROUND)) < .5) { // those in its way are broken
                if (b - opens < 3) for (int k = 0; k < 3; k++) bits.cube(Bits.SOLID, plus(p, new double[]{.2 * (rnd(i, k) - .5), .02, .2 * (rnd(i, k + 5) - .5)}), .04, BROKEN);
                continue;
            }
            bits.bar(Bits.SOLID, p, unit(Math.sin(a) * .35, 1, Math.cos(a) * .35), (.16 + .24 * rnd(i, 2)) * g, .075 * Math.min(1, live * left), .012, DEEP, PALE);
        }
        for (int i = 0; i < (6 + 16 * grow) * live * left; i++) {
            double q = t / (3.5 + 2 * rnd(i)) + rnd(i, 1), u = q - Math.floor(q);
            bits.cube(Bits.SOLID, polar(rnd(i, 2) * ROUND + u * .7, .45 + .55 * rnd(i, 3), 1.3 * (1 - u) + .02), .014, SNOW);
        }
        double much = live * ease((day - 1.9) / .8) * (b < 2.4 ? 1 : b < 4.4 ? .25 : 1 + .6 * Math.exp(-(b - 4.4)));
        if (b >= 4.4) much *= 1 - ease((b - 5) / 2.6);
        lights(much, b < 4.4 ? 1 : 1 + 1.3 * ease((b - 4.4) / 3));
    }
    /** A ring about its middle, wide, thin and tilted like Saturn's, green within and violet where it fades. */
    private void lights(double much, double spread) {
        if (much < .02) return;
        int round = 72;
        double[] steps = {0, .08, .16, .30, .48, .68, .86, 1}, lean = about(Math.cos(.5), 0, Math.sin(.5), .24), out = on(lean, 0, 1, 0);
        double[][] was = null;
        for (int i = 0; i <= round; i++) {
            double x = i / (double) round, a = x * ROUND + t * .06, wave = .025 * Math.sin(a * 3 + t * .25);
            double[][] now = new double[steps.length * 2][];
            for (int j = 0; j < steps.length; j++) {
                double far = lerp(.74, 1.50, steps[j]) * spread;
                now[j * 2] = plus(on(lean, far * Math.cos(a), wave, far * Math.sin(a)), new double[]{0, .80, 0});
                now[j * 2 + 1] = shine(x, steps[j], much);
            }
            if (was != null) for (int j = 0; j + 1 < steps.length; j++) {
                bits.face(Bits.LIGHT, out, was[j * 2], was[j * 2 + 2], now[j * 2 + 2], now[j * 2], was[j * 2 + 1], was[j * 2 + 3], now[j * 2 + 3], now[j * 2 + 1]);
                bits.face(Bits.LIGHT, times(out, -1), was[j * 2], was[j * 2 + 2], now[j * 2 + 2], now[j * 2], was[j * 2 + 1], was[j * 2 + 3], now[j * 2 + 3], now[j * 2 + 1]);
            }
            was = now;
        }
    }
    private double[] shine(double x, double across, double much) {
        double v = across + .05 * Math.sin(x * 12.566 + t * .2), veil = .55 + .45 * noise(x * 6 + t * .06, 6), thread = .80 + .20 * noise(x * 3 + v * 9, 64);
        double f = ease(v / .16) * Math.pow(unit01(1 - v), 1.3) * veil * thread * much * .95;
        return times(mix(mix(new double[]{.30, .95, .62}, new double[]{.28, .72, .90}, ease((v - .10) / .40)), new double[]{.62, .42, .92}, ease((v - .45) / .50)), f);
    }
    private static double noise(double x, double round) {
        double i = Math.floor(x), f = x - i;
        return lerp(hash(i, round), hash(i + 1, round), f * f * (3 - 2 * f));
    }
    private static double hash(double i, double round) {
        double k = ((i % round) + round) % round, v = Math.sin(k * 91.7 + round) * 4375.5;
        return v - Math.floor(v);
    }
}
