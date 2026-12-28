package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What two Krandals do where they are at home. {@code A} is the mother, the father or the older one; the lengths are in those of their bodies. Each scene goes
 * the same way wherever it is and whichever way it faces: how much of the lava it takes is seen from that once, and then a place is looked for that has it.
 */
final class LavaScenes {
    private final Doer A, B;
    private final Swim a, b;
    /** How long each is. */
    private final double L, l;
    private final boolean[] is = new boolean[6], there = new boolean[2];
    /** As much of it as there is room for: whether they leave the lava, and how wide their rounds are and how deep they go. */
    private final boolean leaps;
    private final double wide, deep;

    private LavaScenes(Scene.Cast c, double[] at, double[] its, int less) {
        leaps = less == 0;
        wide = less < 2 ? 1 : .72;
        deep = less < 2 ? 1 : .8;
        A = new Doer(c.a(), c.land(), 0, at, idle(c.a()));
        B = new Doer(c.b(), c.land(), 1, its, idle(c.b()));
        a = A.swim;
        b = B.swim;
        L = a.length;
        l = b.length;
    }
    private static String idle(Figure f) { return tadpole(f) ? "tad_idle" : "surface_idle"; }
    private static boolean tadpole(Figure f) { return KrandalAge.tadpole(f.days); }

    /** Places that are tried before it is given up. */
    private static final int TRIES = 6;
    /** How often there is less of it before it is none. */
    private static int least(Scene scene) { return scene == Scene.TAG || scene == Scene.ROAM ? 2 : scene == Scene.RIDE || scene == Scene.LEAP ? 1 : 0; }
    /** With both of them on their way from where they are to where it begins. Takes a while; null when there is no room for it. */
    static Take take(Scene scene, Scene.Cast c) {
        for (int less = 0; less <= least(scene); less++) {
            Take take = take(scene, c, scene == Scene.RIDE || scene == Scene.LEAP ? less * 2 : less);
            if (take != null) return take;
        }
        return null;
    }
    private static Take take(Scene scene, Scene.Cast c, int less) {
        Pool pool = c.land().pool;
        double[][] slots = slots(scene, c.a().length, c.b().length);
        Take alone = alone(scene, c, less);
        if (pool == null || alone == null) return null;
        List<double[]> room = room(alone, c, true);
        List<Berth> tried = new ArrayList<>();
        for (Berth berth : berths(c, slots)) {
            if (tried.stream().anyMatch(berth::like) || !berth.fits(pool, room) || !way(pool, c.a(), c.atA(), berth.of(slots[0])) || !way(pool, c.b(), c.atB(), berth.of(slots[1]))) continue;
            Take take = play(scene, c, less, c.atA(), c.atB(), new double[][]{berth.of(slots[0]), berth.of(slots[1])});
            if (take != null && pool.takes(room(take, c, false))) return take;
            tried.add(berth);
            if (tried.size() == TRIES) break;
        }
        return null;
    }
    /** With both of them where it begins, and nothing else about. */
    static Take alone(Scene scene, Scene.Cast c, int less) {
        double[][] slots = slots(scene, c.a().length, c.b().length);
        return play(scene, c, less, slots[0], slots[1], null);
    }
    /** Where each of the two is to be as it begins: x, z, heading. */
    private static double[][] slots(Scene scene, double L, double l) {
        return new double[][]{scene == Scene.RIDE ? of(-.15 * L, 1.25 * L, .25) : of(0, 0, 0), switch (scene) {
            case RIDE -> of(0, -.1 * L, 0);
            case SWIM -> of(.55 * L, .15 * L, .9);
            case BED -> of(-.62 * L, -.25 * L, -.9);
            case LEAP -> of(.15 * L, -.34 * L, 1.2);
            case TAG -> of(1.1 * l, 1.3 * l, .4);
            case ROAM -> of(.75 * L, .5 * L, .6);
            case DRIFT -> of(.95 * L, .75 * L, .5);
            default -> throw new IllegalArgumentException(scene + " is not one for the lava");
        }};
    }
    /** {@code to}: where each of them goes first, or null for two that are there already. */
    private static Take play(Scene scene, Scene.Cast c, int less, double[] at, double[] its, double[][] to) {
        LavaScenes s = new LavaScenes(c, at, its, less);
        Runnable one = switch (scene) {
            case SWIM -> s::besideA;
            case RIDE -> s::rideA;
            case BED -> s::bedA;
            case LEAP -> s::leapA;
            case TAG -> s::tagA;
            case ROAM -> s::togetherA;
            default -> s::driftA;
        }, two = switch (scene) {
            case SWIM -> s::besideB;
            case RIDE -> s::rideB;
            case BED -> s::bedB;
            case LEAP -> s::leapB;
            case TAG -> s::tagB;
            case ROAM -> s::togetherB;
            default -> s::driftB;
        };
        if (to == null) return new Stage(c.land(), s.A, s.B, one, two).play(scene.stays());
        s.a.from(at[3]);
        s.b.from(its[3]);
        return new Stage(c.land(), s.A, s.B, () -> {
            s.comes(s.A, s.a, s.b, to[0]);
            one.run();
        }, () -> {
            s.comes(s.B, s.b, s.a, to[1]);
            two.run();
        }).play(scene.stays());
    }
    /** Up to the surface and over to its place, and there it waits for the other one. */
    private void comes(Doer D, Swim s, Swim o, double[] to) {
        s.shuns = o;
        boolean tiny = s.length < o.length * .5;
        if (tiny) s.yields = 1.3;
        // her head stays where it is while something very small turns next to it
        D.look(Aim.eyes(1 - D.which), o.length < s.length * .5 ? .4 : .8, .5);
        D.pause(.3);
        s.comes(to[0], to[1], pace(D.body));
        D.until(() -> {
            // nobody is in its way right where it is to be, once a large one is done turning there
            boolean clear = !tiny || there[1 - D.which];
            s.room = (tiny ? .34 : Swim.ROOM) * (clear ? smooth(s.far(to[0], to[1]) / (o.length * .25)) : 1);
            return clear && s.far(to[0], to[1]) < .05 * s.length + .1 && s.y > s.line - .06 * s.length;
        }, 45);
        s.rests(to[0], to[1], to[2]);
        D.until(() -> s.far(to[0], to[1]) < .03 * s.length + .05 && Math.abs(wrap(s.h - to[2])) < .1, 10);
        there[D.which] = true;
        D.until(() -> there[1 - D.which], 50);
        s.shuns = null;
        s.room = Swim.ROOM;
        s.yields = Swim.YIELDS;
        s.rests();
    }
    /** Blocks a second at which one of them comes over. */
    private static double pace(Figure f) { return f.length > 6 ? .42 * f.length : 1.6 * f.length; }

    // ---- where there is room for it

    /** The whole of a scene set down somewhere else, and turned. */
    private record Berth(double x, double z, double turn, double worth) {
        double[] of(double[] at) {
            double c = Math.cos(turn), s = Math.sin(turn);
            return new double[]{x + at[0] * c + at[1] * s, z - at[0] * s + at[1] * c, at.length > 2 ? at[2] + turn : 0};
        }
        /** Whether it is all but the same place. */
        boolean like(Berth o) { return Math.hypot(x - o.x, z - o.z) < 7 && Math.abs(wrap(turn - o.turn)) < 1.1; }
        boolean fits(Pool pool, List<double[]> room) {
            double c = Math.cos(turn), s = Math.sin(turn);
            for (double[] p : room) if (!pool.holds(x + p[0] * c + p[1] * s, z - p[0] * s + p[1] * c, p[2], p[3])) return false;
            return true;
        }
    }
    private static final int TURNS = 12;
    /** Frames in which one that lay by the shore gets away from it. */
    private static final int AWAY = 120;
    /** All there are, those first at which the two are soonest. */
    private static List<Berth> berths(Scene.Cast c, double[][] slots) {
        List<Berth> all = new ArrayList<>();
        double far = Pool.MOST, grain = Math.max(1, c.b().length * .3);
        for (int k = 0; k < TURNS; k++) {
            double turn = k * TAU / TURNS;
            for (double x = -far; x <= far; x += grain * 2) for (double z = -far; z <= far; z += grain * 2) {
                Berth berth = new Berth(x, z, turn, 0);
                double takes = Math.max(takes(c.a(), c.atA(), berth.of(slots[0])), takes(c.b(), c.atB(), berth.of(slots[1])));
                if (takes < 25) all.add(new Berth(x, z, turn, takes));
            }
        }
        all.sort(Comparator.comparingDouble(Berth::worth));
        return all;
    }
    /** Seconds from there to its place, about. */
    private static double takes(Figure f, double[] from, double[] to) {
        return Math.hypot(Math.hypot(to[0] - from[0], to[1] - from[1]), from[3]) / pace(f) + Math.abs(wrap(to[2] - from[2])) * .4;
    }
    /** Whether nothing is in its way there. */
    private static boolean way(Pool pool, Figure f, double[] from, double[] to) {
        double far = Math.hypot(to[0] - from[0], to[1] - from[1]), low = -1.5 * f.scale, high = f.scale;
        // by the shore it is only to get away from there
        for (double s = f.length * .3; s <= far; s++) if (!pool.holds(lerp(from[0], to[0], s / Math.max(1, far)), lerp(from[1], to[1], s / Math.max(1, far)), low, high)) return false;
        return true;
    }
    /** How far each of them reaches in it, block by block: x, z, how far down and how far up. {@code whole}: with some to spare to either side of a body, and from the very first on. */
    static List<double[]> room(Take take, Scene.Cast c, boolean whole) {
        Map<Long, double[]> all = new HashMap<>();
        for (int i = 0; i < 2; i++) {
            Figure f = i == 0 ? c.a() : c.b();
            double wide = whole ? 1.2 * f.scale : .8 * f.scale;
            double x0 = take.number(i, Take.X, 0), z0 = take.number(i, Take.Z, 0);
            for (int t = 0; t < take.frames; t += 2) {
                double[] on = heading(take.number(i, Take.H, t), 0);
                double x = take.number(i, Take.X, t), z = take.number(i, Take.Z, t), tip = take.number(i, Take.PIT, t), y = take.number(i, Take.Y, t) + 1.17 * f.scale;
                for (double s = -.5; s <= .5; s += Math.min(.25, .8 / f.length)) for (int side = -1; side <= 1; side++) {
                    if (side != 0 && s < -.25) continue; // its tail
                    double far = s * f.length, u = x + on[0] * far * Math.cos(tip) - on[2] * side * wide, v = z + on[2] * far * Math.cos(tip) + on[0] * side * wide, at = y + far * Math.sin(tip);
                    if (!whole && t < AWAY && Math.hypot(u - x0, v - z0) < f.length * .6) continue;
                    double[] p = all.computeIfAbsent((long) Math.floor(u) << 32 ^ (long) Math.floor(v) & 0xFFFFFFFFL, q -> new double[]{Math.floor(u) + .5, Math.floor(v) + .5, 0, 0});
                    p[2] = Math.min(p[2], at - 1.2 * f.scale);
                    p[3] = Math.max(p[3], at + 1.2 * f.scale);
                }
            }
        }
        return List.copyOf(all.values());
    }

    /** So far ahead of the first one's middle and to its right, as it faces now: x and z. */
    private static double[] by(Swim o, double ahead, double right) {
        double[] f = Vec.heading(o.h, 0);
        return new double[]{o.x + f[0] * ahead - f[2] * right, o.z + f[2] * ahead + f[0] * right};
    }
    private double since(double from, double takes) { return clamp((A.stage.now / 60.0 - from) / takes, 0, 1); }
    private double now() { return A.stage.now / 60.0; }

    /** Where a small one is right against her throat. */
    private double close() { return .088 * L + .15 * l; }

    // ---- at her side: wherever she goes, it goes, in the wave that she makes

    private void besideA() {
        a.rests();
        A.pause(.8);
        A.look(Aim.eyes(1), .8, .6);
        A.until(() -> is[0], 12);
        A.pause(1.6);
        A.away(1);
        double[] c = by(a, 0, -.74 * L);
        a.round(c[0], c[1], .74 * L, 1, .26 * L);
        is[1] = true;
        A.until(() -> is[2], 12);
        A.look(Aim.eyes(1), .7, .7);
        A.pause(1.8);
        A.away(.8);
        A.until(() -> is[3], 14);
        A.look(Aim.eyes(1), .9, .5);
        A.pause(2.2);
        a.rests();
        A.pause(2);
        A.cue(Cue.MURMUR, 1.5);
        A.until(() -> is[4], 8);
        A.pause(2.4);
        A.away(1);
    }
    private void besideB() {
        double r = close();
        B.pause(.4);
        B.look(Aim.eyes(0), 1, .3);
        b.keeps(a, .5 * L, () -> of(.36 * L, .11 * L, 0));
        B.until(() -> b.far(by(a, .36 * L, .11 * L)[0], by(a, .36 * L, .11 * L)[1]) < .25 * l, 8);
        b.keeps(a, 1.5 * l, () -> new double[]{.35 * L, .10 * L + .32 * l, 0, 1.25});
        B.pause(1.1);
        is[0] = true;
        B.cue(Cue.CHIRP, .5);
        B.tip(Aim.part(0, Aim.Part.CHEEK, 1), B.toward(0, 0), .5);
        B.pause(1.2);
        B.release(.5);
        B.until(() -> is[1], 5);
        B.away(1);
        b.keeps(a, .55 * L, () -> of(.265 * L, r + .02 * L, 0));
        B.pause(6.2);
        // under her throat to the other side, belly up on the way
        double from = now();
        b.keeps(a, .7 * L, () -> {
            double u = smooth(since(from, 2.6));
            return of(.265 * L, lerp(r + .02 * L, -r - .02 * L, u), Math.sin(u * Math.PI) * (.115 * L + .12 * l));
        });
        B.pause(.45);
        is[2] = true;
        b.rolls(1, 1.7);
        B.pause(3.6);
        B.look(Aim.eyes(0), .6, .5);
        B.pause(1.2);
        b.keeps(a, .7 * L, () -> of(.27 * L, -r - .85 * l, 0));
        B.away(.4);
        B.pause(1.4);
        b.leaps(.42 * l, 1.9 * l, 12, .45 * l, 2.2 * l);
        is[3] = true;
        b.keeps(a, .55 * L, () -> of(.27 * L, -r - .4 * l, 0));
        B.pause(2.6);
        b.keeps(a, 1.6 * l, () -> new double[]{.34 * L, -.10 * L - .32 * l, 0, -1.25});
        B.look(Aim.eyes(0), 1, .5);
        B.pause(1.6);
        B.tip(Aim.part(0, Aim.Part.CHEEK, -1), B.toward(0, 0), .6);
        is[4] = true;
        B.pause(1.8);
        B.release(.7);
        B.pause(.8);
    }

    // ---- a ride: she comes up from under it

    private static final double NAPE = .135, HIGH = .137;
    private void rideA() {
        A.pause(1.2);
        A.look(Aim.eyes(1), .8, .6);
        A.until(() -> is[0], 8);
        A.pause(.5);
        A.away(.8);
        a.deep(.27 * deep * L, .16 * L);
        double[] p = {b.x, b.z}, f = Vec.heading(b.h, 0), at = {p[0] - f[0] * NAPE * L, p[1] - f[2] * NAPE * L};
        double[] before = {at[0] - f[0] * .7 * L, at[1] - f[2] * .7 * L};
        a.goes(before[0], before[1], .3 * L, .28 * L, 8);
        a.goes(at[0], at[1], .26 * L, .04 * L, 10);
        a.course(w -> {
            w[0] = (at[0] - a.x) * 1.2;
            w[1] = (a.line - a.deepNow() - a.y) * 1.8;
            w[2] = (at[1] - a.z) * 1.2;
        });
        A.pause(.4);
        up[0] = 1;
        a.deep(0, .062 * L);
        A.until(() -> is[1], 9);
        A.until(() -> a.y > a.line - .03 * L, 5);
        A.pause(.6);
        double[] c = by(a, 0, .7 * L);
        a.round(c[0], c[1], .7 * L, -1, .24 * L);
        A.pause(13.5);
        is[2] = true;
        a.deep(.2 * L, .055 * L);
        a.round(c[0], c[1], .7 * L, -1, .13 * L);
        A.until(() -> is[3], 9);
        A.pause(.8);
        a.deep(0, .1 * L);
        a.rests();
        A.pause(1);
        A.look(Aim.eyes(1), .9, .7);
        A.pause(3);
        A.cue(Cue.MURMUR, 1.4);
        A.pause(2.4);
    }
    private final double[] up = {0};
    private void rideB() {
        b.rests();
        B.look(Aim.eyes(0), .7, .5);
        B.pause(.8);
        b.does("tad_call", .3, 1);
        B.cue(Cue.WHINE, .8);
        B.pause(2);
        is[0] = true;
        B.away(.6);
        B.until(() -> up[0] > 0, 20);
        b.does("tad_look", .5, 1.4);
        double high = HIGH * L;
        B.until(() -> Swim.over(a, NAPE * L, high) > b.y - .02 * l, 9);
        b.rides(a, NAPE * L, high);
        is[1] = true;
        B.cue(Cue.CHIRP, .5);
        B.pause(3);
        double[] s = by(a, 2 * L, 1.2 * L);
        B.look(Aim.at(s[0], .1 * L, s[1]), .8, .8);
        B.pause(3);
        B.away(.8);
        B.pause(.8);
        b.does("tad_call", .3, 1);
        B.cue(Cue.CHIRP, .5);
        B.pause(3.4);
        double[] o = by(a, 1.5 * L, -1.4 * L);
        B.look(Aim.at(o[0], .15 * L, o[1]), .8, .8);
        B.pause(2.4);
        B.away(.8);
        B.until(() -> is[2] && Swim.over(a, NAPE * L, high) < b.line - .02 * l, 14);
        b.off();
        is[3] = true;
        B.pause(.7);
        b.keeps(a, 1.6 * l, () -> new double[]{.37 * L, .10 * L + .36 * l, 0, 1.2});
        B.look(Aim.eyes(0), 1, .5);
        B.pause(3);
        B.tip(Aim.part(0, Aim.Part.CHEEK, 1), B.toward(0, 0), .6);
        B.pause(1.8);
        B.release(.7);
        B.pause(.8);
    }

    // ---- bedtime

    private void bedA() {
        a.rests();
        A.pause(.8);
        A.look(Aim.eyes(1), .9, .7);
        A.pause(1.2);
        A.cue(Cue.MURMUR, 1.4);
        a.curls(-1.9);
        A.until(() -> is[0], 14);
        A.pause(.6);
        // her head comes round to it, low
        double[] p = by(a, .40 * L, -.30 * L);
        A.look(Aim.at(p[0], -.02 * L, p[1]), 1, 1.8);
        A.nod(-.05, 1.8);
        A.pause(3);
        A.cue(Cue.MURMUR, 1.6);
        A.pause(1.5);
        A.face("closed");
        a.sleeps(true);
        A.pause(7);
    }
    private void bedB() {
        double r = close();
        B.pause(.5);
        B.look(Aim.eyes(0), .8, .4);
        b.keeps(a, 1.7 * l, () -> of(.30 * L, -r - .5 * l, 0));
        B.until(() -> b.far(by(a, .30 * L, -r - .5 * l)[0], by(a, .30 * L, -r - .5 * l)[1]) < .3 * l, 9);
        B.away(.8);
        b.keeps(a, .7 * l, () -> new double[]{.175 * L, -r - .16 * l, 0, -.62});
        B.pause(2.6);
        is[0] = true;
        B.pause(.8);
        b.leans(-.16, .8);
        B.pause(1.2);
        b.sleeps(true);
        B.face("closed");
        B.pause(8);
    }

    // ---- how to get out of the lava, and back in

    private void leapA() {
        a.rests();
        A.look(Aim.eyes(1), .8, .6);
        A.pause(1.4);
        A.away(.6);
        // out in a wide bow, and back past it
        double[] c = by(a, 0, -.62 * wide * L);
        a.round(c[0], c[1], .62 * wide * L, 1, .46 * deep * L);
        double from = a.h;
        A.until(() -> a.h - from > 2.5, 12);
        double[] g = by(b, .30 * L, 0);
        a.course(w -> {
            double ex = g[0] - a.x, ez = g[1] - a.z, far = Math.max(.01, Math.hypot(ex, ez));
            w[0] = ex / far * .55 * deep * L;
            w[2] = ez / far * .55 * deep * L;
            w[1] = (a.line - a.y) * 1.4;
        });
        A.until(() -> a.far(g[0], g[1]) < .92 * L, 8);
        a.leaps(.27 * wide * L, 1.0 * deep * L, 13, .24 * wide * L, .72 * deep * L);
        is[0] = true;
        A.pause(.3);
        a.nimble = 1.5;
        a.keeps(b, .4 * L, () -> new double[]{-.1 * L, .30 * L, 0, 0});
        A.look(Aim.eyes(1), .9, .6);
        A.until(() -> is[1], 10);
        a.nimble = 1;
        a.keeps(b, .5 * L, () -> new double[]{-.1 * L, .27 * L, 0, 0});
        A.until(() -> is[2], 16);
        A.away(.4);
        a.leaps(.2 * wide * L, .85 * deep * L, 13, .22 * wide * L, .66 * deep * L);
        is[3] = true;
        A.pause(1.2);
        a.rests();
        A.look(Aim.eyes(1), .9, .6);
        A.until(() -> is[4], 9);
        A.pause(2.6);
    }
    private void leapB() {
        b.rests();
        B.look(Aim.eyes(0), 1, .4);
        B.until(() -> is[0], 16);
        B.cue(Cue.CHIRP, .5);
        b.rolls(1, .8);
        B.pause(.7);
        B.away(.4);
        double[] g = by(b, 3.2 * l, 0);
        b.to(g[0], g[1], 1.5 * l);
        B.pause(.8);
        b.leaps(.13 * l, .7 * l, 12, .2 * l, 1.5 * l);
        B.pause(.5);
        b.rests();
        B.pause(.4);
        B.look(Aim.eyes(0), 1, .4);
        is[1] = true;
        B.pause(1.6);
        B.away(.4);
        g = by(b, 9 * l, 1.5 * l);
        b.to(g[0], g[1], 1.8 * l);
        B.pause(1.3);
        b.leaps(.34 * l, 1.5 * l, 12, .4 * l, 2 * l);
        B.cue(Cue.CHIRP, .5);
        double[] f = by(b, 30 * l, 0);
        b.to(f[0], f[1], 1.9 * l);
        B.pause(1.6);
        is[2] = true;
        B.pause(.45);
        b.leaps(.62 * l, 2.4 * l, 12, .55 * l, 2.6 * l);
        b.rolls(1, .7);
        b.rests();
        B.until(() -> is[3], 6);
        B.look(Aim.eyes(0), 1, .4);
        B.pause(1.2);
        b.keeps(a, 2 * l, () -> new double[]{.36 * L, -.10 * L - .36 * l, 0, -1.2});
        B.until(() -> b.far(by(a, .36 * L, -.10 * L - .36 * l)[0], by(a, .36 * L, -.10 * L - .36 * l)[1]) < .25 * l, 8);
        B.pause(.6);
        is[4] = true;
        B.tip(Aim.part(0, Aim.Part.CHEEK, -1), B.toward(0, 0), .6);
        B.pause(1.8);
        B.release(.7);
        B.pause(.6);
    }

    // ---- you are it

    /** Two grown ones make room for each other. */
    private void apart() {
        if (l < 6) return;
        a.shuns = b;
        b.shuns = a;
    }
    /** The pace of a game, the width of its rounds. */
    private double fast() { return (a.length > 6 ? .54 * L : 1.75 * L) * (wide + 1) / 2; }
    private double wide() { return (a.length > 6 ? .66 * L : 1.25 * L) * wide; }
    private void chases(Swim s, Swim o, double fast) {
        double began = now();
        s.course(w -> {
            double[] p = by(o, -.44 * o.length - .40 * s.length, 0);
            double ex = p[0] - s.x, ez = p[1] - s.z, far = Math.max(.01, Math.hypot(ex, ez)), v = Math.min(fast * 1.7, fast * (.8 + .02 * (now() - began)) + far * .55);
            w[0] = ex / far * v;
            w[1] = (o.air ? s.line - s.y : clamp(o.y - o.line, -.5 * s.length, 0) + s.line - s.y) * 1.4;
            w[2] = ez / far * v;
        });
    }
    private boolean near(Swim s, Swim o, double close) {
        double[] p = by(o, -.42 * o.length, 0), q = by(s, .34 * s.length, 0);
        return Math.hypot(p[0] - q[0], p[1] - q[1]) < (close - .08) * s.length;
    }
    /** Round one way, round the other, a leap in between. */
    private void flees(Doer D, Swim s, double fast, boolean leaps) {
        double[] c = by(s, 0, -wide());
        s.round(c[0], c[1], wide(), 1, fast);
        double from = s.h;
        D.until(() -> s.h - from > 3.6, 9);
        double[] o = by(s, 0, wide());
        s.round(o[0], o[1], wide(), -1, fast);
        double then = s.h;
        D.until(() -> then - s.h > .7, 5);
        if (leaps) s.leaps((s.length > 6 ? .16 : .42) * s.length, (s.length > 6 ? .85 : 1.9) * s.length, s.length > 6 ? 13 : 12, (s.length > 6 ? .2 : .4) * s.length, fast * 1.1);
        double[] e = by(s, 0, wide());
        s.round(e[0], e[1], wide(), -1, fast);
        double last = s.h;
        D.until(() -> last - s.h > 2.2, 8);
    }
    private void tagA() {
        apart();
        boolean large = L > 6;
        a.rests();
        A.look(Aim.eyes(1), .8, .5);
        A.until(() -> is[0], 8);
        A.pause(.25);
        A.away(.3);
        flees(A, a, fast(), leaps);
        a.nimble = .8;
        is[5] = true;
        double[] c = by(a, 0, -wide());
        a.round(c[0], c[1], wide(), 1, fast() * .5);
        A.until(() -> is[1], 20);
        // caught: over it goes, and after the other one
        A.cue(Cue.CHIRP, .4);
        a.rolls(1, large ? 1.7 : .8);
        a.nimble = 1.15;
        A.look(Aim.eyes(1), .8, .3);
        chases(a, b, fast());
        A.until(() -> is[4], 30);
        A.until(() -> near(a, b, .3), 20);
        is[2] = true;
        together(A, a, b, false);
    }
    private void tagB() {
        boolean large = l > 6;
        B.look(Aim.eyes(0), 1, .4);
        B.pause(.7);
        // down, and up again right beside it
        double[] p = by(a, .05 * L, .62 * L);
        b.deep(.25 * l, .3 * l);
        b.goes(p[0], p[1], fast() * .8, .5 * l, 6);
        b.deep(0, .6 * l);
        double[] q = by(a, .2 * L, .34 * L);
        b.goes(q[0], q[1], fast() * .5, .3 * l, 4);
        B.gape(.35, .2);
        B.cue(Cue.CLACK, .2);
        B.tip(Aim.part(0, Aim.Part.CHEEK, 1), B.toward(.5, 0), .3);
        B.pause(.45);
        B.gape(0, .1);
        B.release(.3);
        is[0] = true;
        B.pause(large ? 1.1 : .7);
        chases(b, a, fast());
        B.until(() -> is[5], 30);
        B.until(() -> near(b, a, .3), 20);
        B.gape(.4, .15);
        B.pause(.3);
        B.gape(0, .1);
        B.cue(Cue.CLACK, .2);
        is[1] = true;
        B.away(.2);
        flees(B, b, fast(), leaps);
        is[4] = true;
        double[] c = by(b, 0, -wide());
        b.round(c[0], c[1], wide(), 1, fast() * .5);
        B.until(() -> is[2], 25);
        together(B, b, a, true);
    }
    /** One swims on slowly, the one that caught it comes up beside it, and there they float. */
    private void together(Doer D, Swim s, Swim o, boolean leads) {
        D.look(Aim.eyes(1 - D.which), .7, .5);
        if (leads) {
            // straight on, so that it never turns into the other one
            double[] c = by(s, 9 * L, 0);
            s.to(c[0], c[1], fast() * .42);
            D.until(() -> is[3], 14);
            s.rests();
            D.pause(2.4);
            D.away(.8);
            D.pause(1.2);
        } else {
            // on whichever side of it this one is
            double[] f = Vec.heading(o.h, 0);
            double at = (s.x - o.x) * -f[2] + (s.z - o.z) * f[0] < 0 ? -1 : 1, side = at * (l > 6 ? .31 * L : .27 * L);
            // it draws level by its own way ahead, and never turns back for its place
            double from = now(), behind = clamp((s.x - o.x) * f[0] + (s.z - o.z) * f[2], -1.1 * L, -.02 * L), out = Math.max(1.25, Math.abs(((s.x - o.x) * -f[2] + (s.z - o.z) * f[0]) / side));
            s.keeps(o, fast(), () -> of(lerp(behind, -.02 * L, smooth(since(from, 5))), side * lerp(out, 1, smooth(since(from + 2, 4))), 0));
            D.pause(5.5);
            s.keeps(o, fast() * .7, () -> of(-.02 * L, side, 0));
            D.until(() -> {
                double[] p = by(o, -.02 * L, side);
                return s.far(p[0], p[1]) < .1 * L && Math.abs(wrap(s.h - o.h)) < .3;
            }, 12);
            is[3] = true;
            D.pause(.8);
            D.touch(Aim.Part.CHEEK, at, Aim.part(1 - D.which, Aim.Part.CHEEK, at), D.toward(at * .25, 0), 0, 1, .8);
            D.cue(Cue.MURMUR, 1);
            D.pause(1.6);
            D.release(.8);
            D.away(.8);
            D.pause(.8);
        }
    }

    // ---- two that know each other well

    private void togetherA() {
        a.rests();
        A.look(Aim.eyes(1), .8, .6);
        A.until(() -> is[0], 10);
        A.pause(.6);
        A.away(1);
        double[] c = by(a, 0, -1.15 * wide * L);
        a.round(c[0], c[1], 1.15 * wide * L, 1, .36 * L);
        is[1] = true;
        A.pause(9);
        // the other one goes over this time
        a.deep(.33 * deep * L, .15 * L);
        A.pause(.8);
        is[2] = true;
        A.pause(4.2);
        a.deep(0, .15 * L);
        A.until(() -> is[3], 12);
        if (leaps) a.leaps(.2 * L, .9 * L, 13, .22 * L, .66 * L);
        double[] e = by(a, 0, -1.15 * wide * L);
        a.round(e[0], e[1], 1.15 * wide * L, 1, .28 * L);
        A.pause(2.6);
        a.rests();
        A.look(Aim.eyes(1), .8, .6);
        A.pause(4.2);
        A.away(1);
        A.pause(.8);
    }
    private void togetherB() {
        double r = .31 * L;
        B.pause(.4);
        B.look(Aim.eyes(0), .9, .5);
        b.keeps(a, .5 * L, () -> of(0, r, 0));
        B.until(() -> b.far(by(a, 0, r)[0], by(a, 0, r)[1]) < .1 * L, 9);
        B.touch(Aim.Part.CHEEK, 1, Aim.part(0, Aim.Part.CHEEK, 1), B.toward(.25, 0), 0, 1, .9);
        B.cue(Cue.MURMUR, 1);
        B.pause(1.5);
        B.release(.7);
        is[0] = true;
        B.until(() -> is[1], 4);
        B.away(.8);
        B.pause(3.6);
        double from = now();
        b.keeps(a, .6 * L, () -> {
            double u = smooth(since(from, 4));
            return of(-.04 * L * Math.sin(u * Math.PI), lerp(r, -r, u), Math.sin(u * Math.PI) * .30 * deep * L);
        });
        B.until(() -> is[2], 9);
        double then = now();
        b.keeps(a, .6 * L, () -> of(.02 * L, lerp(-r, r, smooth(since(then, 3.8))), 0));
        B.pause(6);
        apart();
        B.look(Aim.eyes(0), .6, .5);
        b.keeps(a, .6 * L, () -> of(.03 * L, r + .10 * L, 0));
        B.pause(2.2);
        B.away(.5);
        is[3] = true;
        B.pause(.3);
        if (leaps) b.leaps(.2 * L, .9 * L, 13, .22 * L, .66 * L);
        a.shuns = b.shuns = null;
        double back = now();
        b.keeps(a, .55 * L, () -> of(0, lerp(r + .10 * L, r, smooth(since(back + 1, 3))), 0));
        B.pause(4.6);
        B.touch(Aim.Part.CHEEK, 1, Aim.part(0, Aim.Part.CHEEK, 1), B.toward(.25, 0), 0, 1, 1);
        B.cue(Cue.MURMUR, 1.4);
        B.pause(2.2);
        B.release(.8);
        B.pause(.5);
    }

    private void driftA() {
        a.rests();
        A.look(Aim.eyes(1), .7, .6);
        A.pause(3);
        A.away(1.2);
        A.until(() -> is[0], 14);
        A.pause(1);
        a.curls(.5);
        A.pause(2);
        a.sleeps(true);
        A.face("closed");
        A.pause(9);
    }
    private void driftB() {
        double r = .31 * L;
        B.pause(.6);
        B.look(Aim.eyes(0), .7, .5);
        b.keeps(a, .3 * L, () -> of(-.05 * L, r + .1 * L, 0));
        B.until(() -> b.far(by(a, -.05 * L, r + .1 * L)[0], by(a, -.05 * L, r + .1 * L)[1]) < .06 * L, 12);
        b.keeps(a, .1 * L, () -> of(-.05 * L, r, 0));
        B.away(1);
        B.pause(3);
        is[0] = true;
        b.curls(.5);
        B.touch(Aim.Part.CHIN, 1, Aim.bone(0, "neck", 0, .05 * L, 0), B.toward(.6, -.1), 0, 1, 2);
        B.cue(Cue.MURMUR, 1.5);
        B.pause(3.4);
        b.sleeps(true);
        B.face("closed");
        B.pause(9);
    }
}
