package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What a young one does with its mother or its father: the first of the two is the grown one. */
final class YoungScenes {
    private YoungScenes() {}
    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case NEST -> Nest.plan(c);
            case TAIL -> Tail.plan(c);
            case GROOM -> Groom.plan(c);
            default -> Lesson.plan(c);
        };
    }

    // ---- what more than one of them needs

    /** Blocks a second when it goes at its ease, and when it cannot wait. */
    static double easy(Doer d) { return d.body.easy("walk") * 1.15; }
    static double eager(Doer d) { return Math.max(d.body.easy("run") * (d.body.breed.figures.equals("krandal") ? .85 : .55), easy(d)); }
    /** From its middle to the end of its snout. */
    static double reach(Figure a, String move) { return -a.snout(move)[2]; }
    static double[] flat(double[] p) { return new double[]{p[0], p[2]}; }
    /** The room of one that lies there, but for what is right where the young one is to be. */
    static List<Land.Round> about(Figure a, Spot p, double[] to, double r) {
        return near(to, rounds(a, "lie", p.x(), p.z(), p.h(), r * a.scale));
    }
    /** No nearer than it is to be itself. */
    static List<Land.Round> near(double[] to, List<Land.Round> all) {
        return all.stream().filter(s -> Math.hypot(s.x() - to[0], s.z() - to[2]) > 1.5).map(s -> new Land.Round(s.x(), s.z(), Math.min(s.r(), Math.hypot(s.x() - to[0], s.z() - to[2]) - .35))).toList();
    }
    /** The same for one that stands. */
    static List<Land.Round> about(Cast c, double[] to, List<Land.Round> all) {
        double wings = c.a().stance(2)[0] + .5;
        return c.b().young() && !c.a().young() ? near(to, all.stream().map(s -> s.r() > 2 ? new Land.Round(s.x(), s.z(), Math.abs(wings)) : s).toList()) : all;
    }
    /** Where the grown one may stand for it: where it is if that will do, turned as it has to be, or else not far from there. */
    static List<Spot> places(Cast c, Worth worth) {
        double x = c.atA()[0], z = c.atA()[1];
        List<Spot> all = new ArrayList<>(seek(x, z, c.seed(), 14, 600, (px, pz, h) -> worth.of(px, pz, h) + Math.hypot(px - x, pz - z) * .3));
        for (int i = 0; i < 16; i++) {
            double h = c.atA()[2] + i * TAU / 16, cost = worth.of(x, z, h);
            if (cost < NO) all.add(new Spot(cost + Math.abs(wrap(h - c.atA()[2])) * .4 - 1, x, z, h));
        }
        all.sort(Comparator.comparingDouble(Spot::cost));
        return all;
    }
    /** One that stays where it is only turns there, and the young one comes when it has. */
    static Ways ways(Cast c, double[] a, double ha, double[] b, double hb, double wide) {
        if (Math.hypot(a[0] - c.atA()[0], a[2] - c.atA()[1]) > .05) return Ways.find(c, a, ha, b, hb, wide);
        List<double[]> two = c.way(c.b(), c.atB(), b, hb, about(c, b, rounds(c.a(), a[0], a[2], ha, wide)));
        return two == null ? null : new Ways(List.of(new double[]{a[0], a[2]}), a, ha, two, b, hb, 1, new boolean[2]);
    }
    /** Whether both get there with nothing of them in what stands about. */
    static boolean clear(Cast c, Ways w) {
        return WyvernCourtship.clear(c.land(), c.a(), c.atA(), w.one(), w.faces()) && WyvernCourtship.clear(c.land(), c.b(), c.atB(), w.two(), w.turns());
    }
    /** Comes running, as the young do. */
    static void runs(Doer d, List<double[]> way, double[] to, double h) {
        if (length(way) > d.body.length * 1.6) d.gait = "run";
        arrive(d, way, to, h, d.gait.equals("run") ? eager(d) : easy(d), 2.2);
        d.gait = "walk";
    }
    /** Over to a place and round to a way to face, foot by foot. */
    static void steps(Doer d, double x, double z, double h, double seconds) {
        double[] f = heading(d.heading(), 0);
        x -= d.x();
        z -= d.z();
        d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], h - d.heading(), seconds);
    }
    /** Up and down on the spot, for joy. */
    static void bounces(Doer d, int times) {
        for (int i = 0; i < times; i++) {
            d.lean(.09, 0, -.05 * d.body.scale * 2, 0, .06, 0, 0);
            d.pause(.12);
            d.hop(0, 0, .10 + .25 * d.body.scale, 0, .30);
        }
        d.upright(.2);
    }
    /** Small bites through its scales, without a tooth in them. */
    static void nibbles(Doer d, int times) {
        for (int i = 0; i < times; i++) {
            d.gape(.13, .07);
            d.nod(.05, .08);
            d.pause(.13);
            d.gape(0, .07);
            d.nod(-.03, .08);
            d.pause(.14);
        }
        d.nod(0, .2);
    }

    // ----

    private static final class Nest {
        /** Where the young one lies: by the frame of the other, where, and how it faces; {@code in}: between its neck and its wing. {@code waits}: where it comes to first. */
        private record By(double cost, Frame frame, boolean in, double[] at, double h, double[] waits, double faces) {}
        private static final class Cues { boolean lies, there, met, down, restless, calmed; }

        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<By> by = by(c, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 2);
                if (bed == null) continue;
                List<By> all = by(c, a, b, p.frame());
                for (By o : all.subList(0, Math.min(4, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.waits, o.faces, about(a, p, o.waits, 3));
                    if (way != null) return stage(c, p, bed, o, way);
                }
            }
            return null;
        }
        /** How wide the arm of its wing leaves the ground beside its neck, so far ahead; and where that arm ends. */
        private static double[] hand(Figure a) {
            double x = 0, z = 0;
            for (double[] p : a.hull("lie")) if (p[0] > x) x = p[0];
            for (double[] p : a.hull("lie")) if (p[0] > x * .8) z = Math.min(z, p[2]);
            return new double[]{x, z};
        }
        private static List<By> by(Cast c, Figure a, Figure b, Frame at) {
            Land land = c.land();
            List<By> out = new ArrayList<>();
            double[] hand = hand(a);
            double wide = b.wide("walk"), neck = a.neck2(), z = hand[1] * (hand[0] - neck > wide * 2.4 ? .74 : .92);
            double shoulder = a.breast(), arm = lerp(shoulder, hand[0], clamp((z - a.chest()) / (hand[1] - a.chest()), 0, 1)) - .10;
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                if (arm - neck > wide * 1.75) {
                    double[] q = f.at(-lerp(neck, arm, .44), 0, z), w = f.at(-(neck + arm) / 2 * .8, 0, -reach(a, "lie") - reach(b, "idle") * .92 - .1);
                    double h = f.heading(.06), faces = f.heading(Math.PI - .15), cost = fits(land, b, "idle", w, faces) + fits(land, b, "idle", w, h);
                    if (cost < NO) cost += fits(land, b, "lie", q[0], q[2], h, m < 0) + level(land, a, f.middle(), f.h(), b, q, h, 1, .6);
                    if (cost < NO) out.add(new By(cost, f, true, q, h, w, faces));
                }
                for (double turn : new double[]{-.25, -.5, -.05}) for (double back : new double[]{-.6, -1.4, -2.2, 0, -3}) {
                    double x = Figure.beside(a, "lie", b, "lie", turn, back, false) - .06, h = f.heading(turn);
                    double[] q = f.at(x, 0, back), n = b.neck("lie", 3), s = turned(turn, n), own = a.neck("lie", 1);
                    double far = Math.hypot(x + s[0] - own[0], back + s[2] - own[2]), most = Math.hypot(a.neck("lie", 1)[2] - a.head("lie")[2], a.head("lie")[1] - a.neck("lie", 1)[1]) + (reach(a, "lie") + a.head("lie")[2]) * .5;
                    double cost = 1 + Math.abs(far - most * .9) * 3 + fits(land, b, "lie", q[0], q[2], h, m < 0);
                    if (cost < NO) cost += fits(land, b, "idle", q, h) + level(land, a, f.middle(), f.h(), b, q, h, 1, .7);
                    if (cost < NO) out.add(new By(cost, f, false, q, h, q, h));
                }
            }
            // on the side it is on already
            out.replaceAll(o -> new By(o.cost + Math.hypot(o.waits[0] - c.atB()[0], o.waits[2] - c.atB()[1]) * .12, o.frame, o.in, o.at, o.h, o.waits, o.faces));
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }

        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Frame f = o.frame.high(seat(c.land(), c.a(), bed.x(), bed.z(), bed.h(), 1)[0]);
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            B.flip = f.m() < 0;
            A.flip = B.flip && c.lies();
            double low = B.body.over(4) + .04;
            // over its back, the way her neck comes round to it
            double[] over = f.way(o.in ? -.55 : -.85, -.16, -.75);
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.pause(.4);
                A.look(Aim.eyes(1), .9, .7);
                A.face("joy");
                A.wag(.12, .6, 2);
                A.until(() -> cue.there, 40);
                A.pause(.3);
                if (o.in) A.tip(Aim.bone(1, "head", 0, B.body.headWide() * 1.1 + .05, -B.body.headWide()), f.way(-.25, -.45, -1), .8);
                else A.tip(Aim.bone(1, "neck_3", B.body.neck2() * .8 * f.m(), B.body.over(3) * .7, 0), f.way(-.85, -.30, -.75), .8);
                A.pause(1.1);
                nibbles(A, 2);
                A.pause(.3);
                A.release(.7);
                A.wag(0, .8);
                cue.met = true;
                A.look(Aim.eyes(1), .9, .5);
                A.face("tame");
                A.until(() -> cue.down, 20);
                A.pause(.9);
                A.touch(Part.CHIN, Aim.bone(1, "neck_2", 0, B.body.over(2) + .08, 0), over, 0, 1.3);
                A.away(.8);
                A.pause(1.4);
                A.face("closed");
                A.until(() -> cue.restless, 12);
                A.pause(.5);
                A.face("tame");
                A.touch(Part.CHIN, Aim.bone(1, "neck_2", 0, B.body.over(2) + .30, 0), over, 0, .5);
                A.pause(.9);
                A.touch(Part.CHIN, Aim.bone(1, "neck_4", 0, low, 0), over, 0, .8);
                A.nod(.06, .3);
                A.pause(.7);
                cue.calmed = true;
                A.nod(0, .5);
                A.pause(.8);
                A.touch(Part.CHIN, Aim.bone(1, "neck_2", 0, B.body.over(2) + .08, 0), over, 0, 1.1);
                A.pause(.9);
                A.face("closed");
                A.pause(2.5);
            }, () -> {
                B.look(Aim.eyes(0), .8, .4);
                B.face("joy");
                B.until(() -> cue.lies, 60);
                B.pause(.3);
                runs(B, way, o.waits, o.faces);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .4);
                B.wag(.5, .3, 8);
                cue.there = true;
                bounces(B, 2);
                B.pause(.3);
                B.face("closed");
                B.lean(.5, 0, -.05 * B.body.scale, 0, -.05, 0, 0);
                B.until(() -> cue.met, 8);
                B.upright(.4);
                B.face("tame");
                B.wag(.2, .5, 4);
                if (o.in) {
                    B.away(.4);
                    // to where its tail is about to be, a quarter of a turn at a time
                    double[] from = {B.x(), B.z()}, before = mad(o.at, heading(o.h, 0), B.body.length * .55);
                    double left = wrap(o.h - B.heading());
                    left += left > 0 ? TAU : -TAU;
                    double begins = B.heading();
                    int count = (int) Math.ceil(Math.abs(left) / 1.4);
                    for (int i = 1; i <= count; i++) steps(B, lerp(from[0], before[0], i / (double) count), lerp(from[1], before[2], i / (double) count), begins + left * i / count, .42);
                    B.look(Aim.eyes(0), .5, .5);
                    steps(B, o.at[0], o.at[2], B.heading() + wrap(o.h - B.heading()), 1.3);
                } else {
                    B.over(0, 0, .3, .5);
                    B.over(0, 0, -.45, .6);
                    B.over(0, 0, .15, .4);
                }
                B.wag(0, .6);
                B.pause(.3);
                B.down(1.15);
                cue.down = true;
                B.pause(.3);
                B.nod(-.25, .4);
                B.gape(.6, .4);
                B.face("closed");
                B.pause(.9);
                B.gape(0, .25);
                B.nod(0, .4);
                B.away(.6);
                B.set("sleep", 1.2);
                B.pause(3.4);
                // it is not tired at all
                B.face("joy");
                B.set("lie", .6);
                B.look(Aim.eyes(0), .8, .5);
                B.wag(.35, .3, 7);
                cue.restless = true;
                B.until(() -> cue.calmed, 6);
                B.face("closed");
                B.wag(0, .8);
                B.away(.6);
                B.set("sleep", 1);
                B.pause(2);
            });
        }
    }

    // ----

    static final class Tail {
        /** Where the end of the tail lies at first, where it goes, and where it comes down again; and from where the young one goes for it: a place and how it faces. */
        record By(double cost, double[] first, double away, double[] waits, double h, double[] leaps, double[] next, double turns, double back) {}
        private static final class Cues { boolean lies, there, one, two, lost, found, has, ends; }

        /** The end of the tail when it is swung so far aside, as {@link Doer} bends it. */
        static double[] end(Figure a, Frame f, double bend) {
            double x = a.tail("lie", 1)[0], z = a.tail("lie", 1)[2], g = 0;
            int count = a.tails();
            for (int t = 2; t <= count; t++) {
                double[] p = a.tail("lie", t - 1), q = a.tail("lie", t);
                g += bend * (t - 1) / count * 2 / count;
                x += (q[0] - p[0]) * Math.cos(g) + (q[2] - p[2]) * Math.sin(g);
                z += (q[2] - p[2]) * Math.cos(g) - (q[0] - p[0]) * Math.sin(g);
            }
            return f.at(x, 0, z);
        }
        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                By by = by(c.land(), a, b, p.frame());
                return by == null ? NO : by.cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 2);
                By o = by(c.land(), a, b, p.frame());
                if (bed == null || o == null) continue;
                List<double[]> way = c.way(b, c.atB(), o.waits, o.h, about(a, p, o.waits, 2.4));
                if (way != null) return stage(c, p, bed, o, way);
            }
            return null;
        }
        static By by(Land land, Figure a, Figure b, Frame f) {
            By best = null;
            double nose = reach(b, "idle");
            double[] root = f.at(a.tail("lie", 1)[0], 0, a.tail("lie", 1)[2]);
            for (double from : new double[]{0, .45, -.45}) for (int s : new int[]{1, -1}) for (double off : new double[]{0, .5, -.5}) {
                double to = from + s * .95;
                double[] t0 = end(a, f, from), t1 = end(a, f, to), out = unit(of(t0[0] - root[0], 0, t0[2] - root[2]));
                double[] way = turned(off, out);
                double[] near = mad(t0, way, nose * .96), far = mad(t0, way, nose + .9 + b.length * .35), waits = mad(t0, way, nose + 1.8 + b.length * .5);
                double h = headingOf(-way[0], -way[2]);
                // from where it comes down, on to the end of the tail where that has gone
                double[] on = unit(of(t1[0] - near[0], 0, t1[2] - near[2])), next = mad(t1, on, -nose * .98);
                double turns = headingOf(on[0], on[2]), back = b.length * .16;
                double cost = Math.abs(from) + Math.abs(off) + fits(land, b, "idle", waits, h);
                if (cost < NO) cost += fits(land, b, "idle", far, h) + fits(land, b, "idle", near, h);
                if (cost < NO) cost += fits(land, b, "idle", next, turns) + fits(land, b, "idle", mad(next, on, -back), turns) + level(land, a, f.middle(), f.h(), b, near, h, 1, 1.4);
                for (int i = 1; i < 4 && cost < NO; i++) cost += fits(land, b, "idle", near, h + wrap(turns - h) * i / 4) * .3;
                // her tail and the young one on the same level, or it cannot get hold of it
                double[] mouth = mad(next, on, nose * .93 - back);
                if (cost < NO && !land.flat()) {
                    double low = 1e9, high = -1e9;
                    for (int i = 0; i <= 10; i++) {
                        double[] p = i < 6 ? mix(root, mouth, i / 5.0) : i < 9 ? mix(root, t1, (i - 5) / 3.0) : i == 9 ? mad(next, on, -back) : mad(mouth, on, .8);
                        double y = land.soft(p[0], p[2]);
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                    }
                    cost = high - low > .55 ? NO : cost + (high - low) * 3;
                }
                // round and round, there
                double[] there = mad(next, on, -back), end = b.tail("idle", b.tails());
                if (cost < NO && !land.flat() && land.room(there[0], there[2]) < Math.hypot(end[0], end[2]) + .4) cost = NO;
                for (int i = 1; i < 6 && cost < NO; i++) cost += fits(land, b, "idle", mad(next, on, -back), turns + i * TAU / 6) * .3;
                if (cost < NO && !land.flat()) for (int i = 0; i <= 4 && cost < NO; i++) {
                    double[] p = end(a, f, lerp(from, to + s * .25, i / 4.0));
                    if (land.room(p[0], p[2]) < .5) cost = NO;
                }
                if (cost < NO && (best == null || cost < best.cost)) best = new By(cost, new double[]{from}, to, waits, h, near, next, turns, back);
            }
            return best;
        }

        /** Down low, its hind end in the air and not still for a moment. */
        static void crouches(Doer d, double seconds) {
            double s = d.body.scale;
            d.lean(.35, 0, -.42 * s, .10 * s, -.16, 0, 0);
            d.wag(.55, .3, 9);
            for (int i = 0; i < seconds / .22; i++) {
                d.soft(Take.BODY + 4, (i % 2 == 0 ? .09 : -.09) * d.side, .12);
                d.pause(.22);
            }
        }
        /** Off, and down again with its nose on what it is after. */
        static void leaps(Doer d, double[] to, double h) {
            double[] f = heading(d.heading(), 0);
            double x = to[0] - d.x(), z = to[2] - d.z(), far = Math.hypot(x, z);
            d.lean(.12, 0, .10 * d.body.scale, 0, .22, 0, 0);
            d.pause(.08);
            d.lean(.22, 0, 0, 0, -.10, 0, 0);
            d.hop(x * f[0] + z * f[2], (z * f[0] - x * f[2]) * d.side, .18 + far * .16, wrap(h - d.heading()) * d.side, .34 + far * .07);
            d.wag(.1, .2);
        }

        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            A.still = B.still = true;
            Frame f = bed.frame();
            double first = o.first[0], s = Math.signum(o.away - first), nose = reach(B.body, "idle");
            String last = "tail_" + A.body.tails();
            double[] t0 = end(A.body, f, first), t1 = end(A.body, f, o.away);
            double low = Math.max(.22, B.body.snout("idle")[1] * .36);
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.swing(first, .8);
                A.pause(.5);
                A.set("lie_chin", 1);
                A.face("tame");
                cue.lies = true;
                A.pause(1);
                A.face("closed");
                // the end of it is never quite still
                A.wag(.07, .5, 2.4);
                A.until(() -> cue.one, 60);
                A.pause(.24);
                A.wag(0, .1);
                A.tail(.22, .12);
                A.swing(o.away, .20);
                A.pause(.35);
                A.tail(0, .3);
                A.face("tame");
                A.pause(.6);
                A.wag(.06, .5, 2.4);
                A.until(() -> cue.two, 30);
                A.pause(.26);
                A.wag(0, .1);
                A.tail(1.15, .20);
                A.pause(.55);
                A.swing(o.away + s * .25, .5);
                A.set("lie", .7);
                A.pause(.4);
                A.look(Aim.eyes(1), .9, .8);
                A.until(() -> cue.lost, 20);
                A.face("joy");
                A.pause(.8);
                A.swing(o.away, .8);
                A.pause(.4);
                A.tail(0, 1);
                A.hold(new Take.Hold(Aim.bone(1, "before", 0, low, -nose * .93), new Aim(-1, "tail", Part.TIP, 1, new double[3], new double[3])), 1.1);
                A.pause(1.3);
                cue.found = true;
                A.until(() -> cue.has, 20);
                A.pause(1.9);
                A.nod(.05, .4);
                A.pause(1);
                A.nod(0, .4);
                A.away(1);
                A.pause(.5);
                A.set("lie_chin", 1.2);
                A.face("closed");
                A.until(() -> cue.ends, 12);
                A.hold(null, 1.2);
                A.pause(1.2);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.3);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .4);
                B.face("wild");
                B.tilt(.25, .3);
                B.pause(.9);
                B.tilt(0, .3);
                arrive(B, way, o.waits, o.h, easy(B), 1.8);
                B.side = s > 0 ? 1 : -1;
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.lean(.5, 0, -.36 * B.body.scale, 0, -.05, 0, 0);
                B.pause(.5);
                double[] g = unit(of(t0[0] - B.x(), 0, t0[2] - B.z()));
                double far = Math.hypot(t0[0] - B.x(), t0[2] - B.z()) - nose - .5 - B.body.length * .25;
                if (far > .1) B.go(new double[]{B.x() + g[0] * far, B.z() + g[2] * far}, B.heading(), easy(B) * .45);
                crouches(B, 1.5);
                cue.one = true;
                leaps(B, o.leaps, o.h);
                B.upright(.25);
                B.look(Aim.at(t0[0], B.n[Take.Y], t0[2]), 1, .2);
                B.pause(.45);
                B.face("fear");
                B.tilt(-.3, .25);
                B.pause(.6);
                B.tilt(0, .2);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.face("wild");
                B.pause(.3);
                double turn = wrap(o.turns - B.heading());
                B.shift(0, 0, turn, .35 + Math.abs(turn) * .22);
                crouches(B, .9);
                cue.two = true;
                leaps(B, o.next, o.turns);
                B.upright(.25);
                B.look(Aim.at(t1[0], B.n[Take.Y], t1[2]), 1, .2);
                B.pause(.4);
                B.away(.3);
                B.over(-o.back, 0, 0, .35);
                B.set("hatch_chase", .2);
                for (int i = 0; i < 9; i++) B.over(0, 0, TAU * 2 / 9, .20);
                B.play("hatch_dizzy", .25, 1, .3, "idle", .4);
                cue.lost = true;
                B.look(Aim.eyes(0), 1, .4);
                B.tilt(.2, .4);
                B.until(() -> cue.found, 12);
                B.tilt(0, .3);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.face("joy");
                crouches(B, .5);
                B.upright(.3);
                B.gape(.45, .2);
                B.tip(Aim.bone(1, "before", 0, low, -nose * .93 + .10 * B.body.scale), B.toward(0, -.35), .32);
                B.pause(.4);
                B.gape(.10, .10);
                cue.has = true;
                B.wag(.6, .2, 10);
                for (int i = 0; i < 4; i++) {
                    B.lean(.14, 0, -.18 * B.body.scale, .22 * B.body.scale, .10, 0, i % 2 == 0 ? .10 : -.10);
                    B.pause(.24);
                    B.lean(.14, 0, -.10 * B.body.scale, 0, 0, 0, 0);
                    B.pause(.22);
                }
                B.upright(.4);
                B.wag(.25, .5, 5);
                B.pause(.5);
                B.down(1.2);
                B.face("tame");
                B.wag(.12, .6, 3);
                B.pause(1.6);
                B.face("closed");
                B.pause(1.6);
                cue.ends = true;
                B.gape(0, .5);
                B.release(1);
                B.pause(1.2);
            });
        }
    }

    // ----

    private static final class Groom {
        /** {@code away}: how far it gets before she has it back. */
        private record By(double cost, Frame frame, double[] at, double h, double away, double[] thanks) {}
        private static final class Cues { boolean stands, there, bored, off, back, still, done, thanks; }

        /** How far ahead of her the young one stands, across. */
        private static double ahead(Figure a, Figure b) { return reach(a, "idle") * .93 + b.breast() * .3; }
        private static By by(Land land, Figure a, Figure b, Frame at) {
            By best = null;
            double ahead = ahead(a, b), away = b.length * .30, face = Math.max(ahead, reach(a, "idle") * .90 + reach(b, "idle") * .86);
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                double h = f.heading(Math.PI / 2 + .12);
                double[] q = f.at(b.length * .10, 0, -ahead), go = heading(h, 0), thanks = f.at(0, 0, -face);
                double cost = fits(land, b, "idle", q, h);
                if (cost < NO) cost += fits(land, b, "idle", mad(q, go, away * .5), h) + fits(land, b, "idle", mad(q, go, away), h) + fits(land, b, "idle", thanks, f.h() + Math.PI) + level(land, a, f.middle(), f.h(), b, q, h, 0, 1) * 2.5;
                if (cost < NO && (best == null || cost < best.cost)) best = new By(cost, f, q, h, away, thanks);
            }
            return best;
        }
        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> spots = places(c,  (px, pz, h) -> {
                double own = fits(c.land(), a, "idle", px, pz, h, false);
                By by = own >= NO ? null : by(c.land(), a, b, frame(px, pz, h));
                return by == null ? NO : own + by.cost;
            });
            for (Spot s : spots.subList(0, Math.min(30, spots.size()))) {
                By o = by(c.land(), a, b, s.frame());
                Ways ways = ways(c, o.frame.middle(), s.h(), o.at, o.h, 2.2);
                if (ways != null && ways.after() != 0 && clear(c, ways)) return stage(c, o, ways);
            }
            return null;
        }
        /** Goes over a part of it with her snout. */
        private static void cleans(Doer d, Doer o, String bone, double up, double right, double[] way, double seconds, int bites) {
            d.touch(Part.TIP, Aim.bone(1, bone, right * o.side, up + .03, 0), way, 0, seconds);
            d.pause(seconds + .1);
            nibbles(d, bites);
        }
        private static Stage stage(Cast c, By o, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Frame f = o.frame;
            Figure b = B.body;
            double back = b.breast() + .02, small = b.scale;
            double[] down = f.way(.10, -.62, -1), along = f.way(.40, -.60, -.9), front = f.way(-.55, -.55, -.85);
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                A.side = f.m();
                A.look(Aim.eyes(1), 1, .5);
                cue.stands = true;
                A.until(() -> cue.there, 40);
                A.pause(.5);
                A.lean(.9, 0, -.55, 0, -.16, 0, 0);
                A.face("calm");
                cleans(A, B, "neck_4", b.over(4), 0, down, .9, 3);
                cleans(A, B, "neck_3", b.over(3), 0, down, .4, 3);
                cue.bored = true;
                cleans(A, B, "neck_2", b.over(2), 0, down, .4, 3);
                A.until(() -> cue.off, 6);
                A.pause(.25);
                A.face("tame");
                A.touch(Part.TIP, Aim.bone(1, "neck_1", 0, -.02, -b.breast() * 1.1 - .12), front, 0, .7);
                A.pause(.75);
                cue.back = true;
                A.pause(.9);
                A.face("calm");
                cleans(A, B, "chest", back, 0, along, .8, 4);
                cleans(A, B, "body", back * .9, 0, along, .5, 4);
                cue.still = true;
                cleans(A, B, "pelvis", back * .85, 0, along, .5, 3);
                cleans(A, B, "body", back * .9, 0, along, .5, 3);
                cleans(A, B, "neck_2", b.over(2), 0, down, .6, 3);
                cleans(A, B, "neck_4", b.over(4), 0, down, .5, 4);
                A.face("joy");
                A.touch(Part.TIP, Aim.bone(1, "head", 0, b.headWide() * 1.1 + .05, 0), down, 0, .6);
                A.pause(1);
                A.release(.7);
                A.look(Aim.eyes(1), .9, .5);
                cue.done = true;
                A.until(() -> cue.thanks, 8);
                // down to it
                A.away(.4);
                A.touch(Part.TIP, Aim.at(f.at(-b.headWide() * .8, B.n[Take.Y] - f.y() + b.snout("idle")[1] * 1.02 + .04, -reach(A.body, "idle") * .90)), f.way(-.10, -.55, -1), 0, .9);
                A.face("closed");
                A.pause(3.2);
                A.face("tame");
                A.upright(1);
                A.release(1);
                A.pause(1.2);
            }, () -> {
                ways.second(B);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .4);
                B.face("joy");
                B.wag(.4, .3, 7);
                cue.there = true;
                B.until(() -> cue.stands, 40);
                B.pause(.9);
                B.away(.6);
                B.face("tame");
                B.wag(.1, .5);
                // it is not for long
                B.until(() -> cue.bored, 20);
                B.face("fear");
                B.wag(.45, .2, 9);
                for (int i = 0; i < 3; i++) {
                    B.lean(.16, (i % 2 == 0 ? .12 : -.10) * small, -.10 * small, 0, 0, 0, (i % 2 == 0 ? .16 : -.14));
                    B.pause(.26);
                }
                B.upright(.3);
                double[] ahead = B.spot(9, 0, b.snout("idle")[1]);
                B.look(Aim.at(ahead), .9, .3);
                B.over(o.away, 0, 0, .7);
                cue.off = true;
                B.until(() -> cue.back, 6);
                B.lean(.2, 0, -.08 * small, .10 * small, .06, 0, 0);
                B.over(-o.away, 0, 0, .9);
                B.upright(.3);
                B.look(Aim.eyes(0), 1, .3);
                B.play("hatch_squeak", .25, 1.1, .3, "idle", .4);
                B.away(.5);
                B.wag(.2, .5, 6);
                B.until(() -> cue.still, 20);
                B.face("closed");
                B.wag(.16, .8, 2.2);
                B.lean(1.1, -.10 * small, -.22 * small, 0, -.05, 0, -.10);
                B.nod(.12, .9);
                B.pause(2);
                B.tilt(.22, .9);
                B.until(() -> cue.done, 20);
                B.tilt(0, .5);
                B.nod(0, .4);
                B.upright(.6);
                B.face("joy");
                B.pause(.3);
                // it turns to her
                steps(B, o.thanks[0], o.thanks[2], B.heading() + wrap(f.h() + Math.PI - B.heading()), 1.3);
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.5, .3, 7);
                cue.thanks = true;
                B.pause(.7);
                B.away(.4);
                B.touch(Part.CHEEK, Aim.part(0, Part.TIP, 1), B.toward(-.85, .12), 0, .8);
                B.pause(.8);
                B.face("closed");
                for (int i = 0; i < 2; i++) {
                    B.lean(.4, .06 * small, .05 * small, -.05 * small, .05, 0, 0);
                    B.pause(.5);
                    B.lean(.4, -.04 * small, 0, .05 * small, .02, 0, 0);
                    B.pause(.5);
                }
                B.upright(.5);
                B.release(.8);
                B.face("joy");
                B.pause(1);
            });
        }
    }

    // ----

    private static final class Lesson {
        private static final class Cues { int there; boolean shown, tried, roared, squeaked, more, last, near; }
        private record By(double cost, double[] at, boolean wings) {}

        private static By by(Land land, Figure a, Figure b, Frame f, boolean wings) {
            double far = reach(a, "idle") + reach(b, "idle") + .9 + b.length * .2, near = reach(a, "idle") * .90 + reach(b, "idle") * .8;
            double[] q = f.at(0, 0, -far), n = f.at(0, 0, -near);
            double h = f.h() + Math.PI, cost = fits(land, b, "idle", q, h);
            if (cost < NO) cost += fits(land, b, "idle", n, h) + level(land, a, f.middle(), f.h(), b, q, h, 0, 1.2);
            if (cost >= NO) return null;
            if (!land.flat() && wings) {
                double y = seat(land, a, f.x(), f.z(), f.h(), 0)[0], most = WyvernCourtship.spread(a);
                for (double u = 1; u <= most; u += .8) for (int side = -1; side <= 1; side += 2) for (double back : new double[]{-1.5, 0, 1.5}) {
                    double[] p = f.at(u * side, 0, back);
                    if (Math.abs(p[0]) > Land.HALF - 3 || Math.abs(p[2]) > Land.HALF - 3 || land.thing(p[0], p[2]) > 0 || land.top(p[0], p[2]) - y > 1) return null;
                }
            }
            return new By(cost, q, wings);
        }
        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            for (boolean wings : new boolean[]{true, false}) {
                List<Spot> spots = places(c,  (px, pz, h) -> {
                    double own = fits(c.land(), a, "idle", px, pz, h, false);
                    By by = own >= NO ? null : by(c.land(), a, b, frame(px, pz, h), wings);
                    return by == null ? NO : own + by.cost;
                });
                for (Spot s : spots.subList(0, Math.min(24, spots.size()))) {
                    By o = by(c.land(), a, b, s.frame(), wings);
                    Ways ways = ways(c, s.frame().middle(), s.h(), o.at, s.h() + Math.PI, 2.2);
                    if (ways != null && ways.after() != 0 && clear(c, ways)) return stage(c, s.frame(), o, ways);
                }
            }
            return null;
        }
        private static void opens(Doer d) {
            d.tail(.3, .6);
            d.lean(.3, 0, -.22, .12, -.06, 0, 0);
            d.pause(.3);
            d.set("threat_wings", .75, .55);
            d.upright(.5);
            d.pause(.8);
            for (int i = 0; i < 2; i++) {
                d.lean(.6, 0, .14, 0, .07, 0, 0);
                d.pause(.7);
                d.lean(.4, 0, -.12, 0, -.03, 0, 0);
                d.pause(.5);
            }
            d.upright(.5);
            d.set("idle", .9);
            d.tail(.05, .8);
            d.pause(.9);
        }
        private static Stage stage(Cast c, Frame f, By o, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Figure b = B.body;
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                cue.there++;
                A.look(Aim.eyes(1), 1, .4);
                A.until(() -> cue.there > 1, 40);
                A.pause(.6);
                if (o.wings) {
                    A.look(Aim.eyes(1), .6, .5);
                    opens(A);
                    cue.shown = true;
                    A.look(Aim.eyes(1), 1, .5);
                    A.until(() -> cue.tried, 20);
                    A.pause(.3);
                    A.tilt(.2, .4);
                    A.pause(.9);
                    A.tilt(0, .4);
                    A.pause(.5);
                }
                A.away(.4);
                A.play("roar", .4, 1, .3, "idle", .6);
                cue.roared = true;
                A.look(Aim.eyes(1), 1, .5);
                A.until(() -> cue.squeaked, 20);
                A.tilt(-.22, .4);
                A.pause(1);
                A.tilt(0, .4);
                A.face("joy");
                A.pause(.3);
                A.away(.4);
                A.play("roar_low", .4, 1, .3, "idle", .6);
                A.look(Aim.eyes(1), 1, .5);
                cue.more = true;
                A.until(() -> cue.last, 20);
                A.face("joy");
                A.wag(.18, .5, 2.4);
                A.pause(.5);
                A.nod(.12, .3);
                A.pause(.4);
                A.nod(0, .3);
                A.until(() -> cue.near, 12);
                A.away(.4);
                A.lean(.9, 0, -.25, 0, -.08, 0, 0);
                A.tip(Aim.bone(1, "head", 0, b.headWide() * 1.1 + .06, 0), A.toward(0, -1.1), .9);
                A.pause(1.1);
                A.face("closed");
                for (int i = 0; i < 2; i++) {
                    A.nod(.06, .3);
                    A.pause(.4);
                    A.nod(-.02, .3);
                    A.pause(.4);
                }
                A.nod(0, .3);
                A.pause(.8);
                A.face("tame");
                A.release(.9);
                A.upright(.9);
                A.wag(0, .8);
                A.pause(1);
            }, () -> {
                ways.second(B);
                cue.there++;
                B.look(Aim.eyes(0), 1, .4);
                B.face("joy");
                B.wag(.4, .3, 7);
                B.until(() -> cue.there > 1, 40);
                if (o.wings) {
                    B.until(() -> cue.shown, 20);
                    B.wag(.1, .4);
                    B.face("wild");
                    B.tilt(.28, .3);
                    B.pause(.7);
                    B.tilt(0, .3);
                    B.pause(.2);
                    B.away(.3);
                    B.play("hatch_flap", .25, 1, .3, "idle", .4);
                    cue.tried = true;
                    B.look(Aim.eyes(0), 1, .3);
                    B.face("fear");
                    B.pause(1.2);
                }
                B.until(() -> stageRoars(A), 12);
                // the wind of it
                B.pause(.55);
                B.face("fear");
                B.lean(.18, 0, -.26 * b.scale, .24 * b.scale, .10, 0, 0);
                B.wag(0, .2);
                B.until(() -> cue.roared, 8);
                B.upright(.5);
                B.pause(.4);
                B.face("joy");
                bounces(B, 1);
                B.away(.3);
                B.play("hatch_squeak", .25, 1, .3, "idle", .4);
                cue.squeaked = true;
                B.look(Aim.eyes(0), 1, .3);
                B.until(() -> cue.more, 12);
                B.pause(.3);
                B.face("wild");
                B.away(.3);
                B.lean(.8, 0, .12 * b.scale, .16 * b.scale, .16, 0, 0);
                B.nod(-.2, .7);
                B.pause(.9);
                B.lean(.14, 0, -.16 * b.scale, -.14 * b.scale, -.12, 0, 0);
                B.nod(.05, .15);
                B.face("anger");
                B.play("roar", .15, 1.35, .3, "idle", .4);
                cue.last = true;
                B.nod(0, .3);
                B.upright(.4);
                B.face("joy");
                B.look(Aim.eyes(0), 1, .3);
                B.pause(.3);
                bounces(B, 3);
                double near = reach(A.body, "idle") * .90 + reach(b, "idle") * .8;
                double[] n = f.at(0, 0, -near);
                B.go(flat(n), B.heading(), easy(B));
                B.wag(.55, .3, 9);
                cue.near = true;
                B.pause(1);
                B.away(.4);
                B.face("closed");
                B.lean(.4, 0, -.08 * b.scale, 0, 0, 0, 0);
                B.pause(2.6);
                B.upright(.4);
                B.face("joy");
                B.look(Aim.eyes(0), .9, .4);
                B.pause(.8);
            });
        }
        /** Whether it has begun to roar. */
        private static boolean stageRoars(Doer d) { return d.at("roar"); }
    }
}
