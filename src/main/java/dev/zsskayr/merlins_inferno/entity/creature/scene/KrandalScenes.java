package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Manner.rattles;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The four of them as two Krandals do them: slow, low to the ground and heavy, all of it with the jaws and the tail, and quick only when they snap. */
final class KrandalScenes {
    private KrandalScenes() {}

    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case PLAY -> Playing.plan(c);
            case SLEEP -> Sleeping.plan(c);
            case CONSOLE -> Consoling.plan(c);
            case ASK -> Asking.plan(c);
            case COURT -> KrandalCourtship.plan(c);
            case NEST, TAIL, GROOM, LESSON -> YoungKrandals.plan(scene, c);
            default -> Meetings.plan(scene, c);
        };
    }

    // ---- what they do in more than one of them

    static double nose(Figure a, String move) { return -a.snout(move)[2]; }
    static double nose(Figure a) { return nose(a, "idle"); }
    /** How wide a round nobody walks into is about one of them. */
    static double room(Figure a) { return 2.2 * a.scale; }
    private static List<Land.Round> about(Figure a, String move, double[] at, double h) { return rounds(a, move, at[0], at[2], h, room(a)); }
    /** Foot by foot to a place, and turned to face so. */
    private static void steps(Doer d, double[] to, double h, double seconds) {
        double[] f = heading(d.heading(), 0);
        double x = to[0] - d.x(), z = to[2] - d.z();
        d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], wrap(h - d.heading()), seconds);
    }
    /** How long it takes over so many steps aside and so much of a turn. */
    private static double slow(Doer d, double[] to, double h) { return (.5 + Math.hypot(to[0] - d.x(), to[2] - d.z()) / d.body.scale * .32 + Math.abs(wrap(h - d.heading())) * .7) * .8; }

    /** Whether all of two bodies keep clear of each other, but for the heads and what they are brought to: {@code snout} blocks of the second from its snout back do not count. */
    private static boolean clear(Figure a, String move, Frame f, Figure b, String other, double[] at, double h, double snout) { return clear(a, move, f, b, other, at, h, snout, .75); }
    private static boolean clear(Figure a, String move, Frame f, Figure b, String other, double[] at, double h, double snout, double least) {
        double s = Math.sin(h), c = Math.cos(h), end = b.snout(other)[2] + snout;
        double[][] own = a.print(move);
        for (double[] p : b.print(other)) {
            if (p[1] < end) continue;
            double wx = at[0] + c * p[0] + s * p[1], wz = at[2] - s * p[0] + c * p[1];
            double[] q = turned(-f.h(), of(wx - f.x(), 0, wz - f.z()));
            for (double[] o : own) if (Math.abs(o[0] - q[0]) < least && Math.abs(o[1] - q[2]) < least) return false;
        }
        return true;
    }

    /** Its jaws shut with a clap. */
    static void clacks(Doer d, double wide) {
        d.gape(wide, .22);
        d.pause(.30);
        d.gape(0, .06);
        d.cue(Cue.CLACK, .1);
        d.pause(.16);
    }
    /** A note too low to hear: head and tail go up, all of it trembles, and the dust jumps off the ground round it. */
    static void hums(Doer d, double seconds, double strong) {
        d.away(.4);
        d.nod(.20 * strong, .7);
        d.lean(.8, 0, -.03, 0, .06 * strong, 0, 0);
        d.tail(.7 * strong, .8);
        d.pause(.8);
        d.cue(Cue.RUMBLE, seconds);
        for (double t = 0; t < seconds; t += .1) {
            double k = t % .2 < .1 ? 1 : -1;
            d.lean(.05, .006 * k, -.03 + .012 * k * strong, 0, .06 * strong, 0, .006 * k * strong);
            d.pause(.1);
        }
        d.nod(0, .9);
        d.tail(0, 1);
        d.upright(.9);
        d.pause(.7);
    }
    static void breathes(Doer d, double deep) {
        d.lean(.5, 0, deep, 0, 0, 0, 0);
        d.pause(.8);
        d.lean(.7, 0, -.02, 0, 0, 0, 0);
        d.pause(.7);
    }

    // ----

    private static final class Playing {
        private static final class Cues {
            int there, set, pushes;
            boolean lies, goes, snapped, down, free;
        }
        private final Cast c;
        private final Land land;
        private final Figure a, b;
        /** From one's middle to the other's with their jaws beside each other, how far their lines are apart then, and how far they back off before. */
        private final double deep, lane, off;
        /** Whether the second one wins: the heavier of the two, and the second where they weigh much the same. */
        private final boolean second;
        private final Cues cue = new Cues();

        private Playing(Cast c) {
            this.c = c;
            land = c.land();
            a = c.a();
            b = c.b();
            double less = Math.min(a.scale, b.scale);
            deep = nose(a) + nose(b) - 1.75 * less;
            lane = (a.headWide() + b.headWide()) * .86;
            off = 2.3 * less;
            second = b.scale > a.scale * .85;
        }
        static Stage plan(Cast c) {
            Playing p = new Playing(c);
            Stage all = p.ambush();
            return all != null ? all : p.spars();
        }

        /** Where they stand jaw by jaw: the middle of it, and each one's place with its nose to the other; {@code m}: on which side of its own line each has the other. */
        private record Ring(double cost, double[] first, double[] second, double h, int m) {
            /** So far back from there. */
            double[] back(int which, double by) {
                double[] f = heading(which == 0 ? h + Math.PI : h, 0), p = which == 0 ? first : second;
                return of(p[0] - f[0] * by, 0, p[2] - f[2] * by);
            }
            double faces(int which) { return which == 0 ? h + Math.PI : h; }
        }
        /** The second one at a place facing {@code h}, the first before it. */
        private Ring ring(double x, double z, double h) {
            Ring best = null;
            for (int m : new int[]{1, -1}) {
                Frame f = new Frame(x, 0, z, h, m);
                Ring r = new Ring(0, f.at(-lane, 0, -deep), f.middle(), h, m);
                double cost = 0;
                for (int i = 0; i < 2 && cost < NO; i++) for (double d : new double[]{0, off}) cost += fits(land, i == 0 ? a : b, "idle", r.back(i, d), r.faces(i));
                // the loser goes off sideways
                Figure l = second ? a : b;
                double[] q = aside(r);
                if (cost < NO) cost += fits(land, l, "idle", q, r.faces(second ? 0 : 1));
                if (cost < NO) {
                    double high = Math.abs(seat(land, b, r.second[0], r.second[2], h, 0)[0] - seat(land, a, r.first[0], r.first[2], h, 0)[0]);
                    cost = high > .9 * Math.max(1, Math.min(a.scale, b.scale)) ? NO : cost + high;
                }
                if (cost < NO && (best == null || cost < best.cost)) best = new Ring(cost, r.first, r.second, h, m);
            }
            return best;
        }
        /** Where the one that lost goes to: back, and away from the other. */
        private double[] aside(Ring r) {
            int l = second ? 0 : 1;
            Figure who = second ? a : b;
            Frame n = new Frame(r.back(l, off * .8)[0], 0, r.back(l, off * .8)[2], r.faces(l), r.m);
            return n.at(1.1 * who.scale, 0, 0);
        }

        // ---- with room to walk by

        /** {@code side}: the first walks from that side of the second's nose to the other. */
        private record Trap(double cost, double[] lies, double h, int side, double[] from, double[] to, double goes, Ring ring) {}
        private Stage ambush() {
            double leap = 2.5 * b.scale, gap = Math.max(a.wide("walk"), a.headWide()) + .45, na = nose(a), nb = nose(b), end = a.tail("idle", a.tails())[2];
            // it is far enough on for its tail to be just out from between the jaws
            double on = end + .75 * b.scale, start = na + 1.2 * a.scale;
            double x0 = (c.atA()[0] + c.atB()[0]) / 2, z0 = (c.atA()[1] + c.atB()[1]) / 2;
            List<Trap> all = new ArrayList<>();
            for (Spot s : seek(x0, z0, c.seed(), 16, 420, (x, z, h) -> fits(land, b, "lie", x, z, h, false))) for (int side : new int[]{1, -1}) {
                Frame f = new Frame(s.x(), 0, s.z(), s.h(), side);
                double[] from = f.at(-start, 0, -(nb + gap)), to = f.at(on, 0, -(nb + gap));
                double goes = f.heading(1, 0), cost = s.cost() + (Math.hypot(from[0] - c.atA()[0], from[2] - c.atA()[1]) + Math.abs(wrap(headingOf(from[0] - c.atA()[0], from[2] - c.atA()[1]) - goes)) * 3
                        + Math.hypot(s.x() - c.atB()[0], s.z() - c.atB()[1]) + Math.abs(wrap(s.h() - c.atB()[2])) * 2) * .16;
                for (double u = 0; u <= 1 && cost < NO; u += .25) cost += fits(land, a, "idle", of(lerp(from[0], to[0], u), 0, lerp(from[2], to[2], u)), goes) * .4;
                double[] at = f.at(0, 0, -leap);
                if (cost < NO) cost += fits(land, b, "idle", at, s.h());
                if (cost >= NO) continue;
                // where they face each other: the first about where it is, the second as far before it
                double d = headingOf(to[0] - at[0], to[2] - at[2]);
                Ring best = null;
                for (double t : new double[]{0, .25, -.25}) {
                    double[] g = heading(d + t, 0);
                    Ring r = ring(to[0] - g[0] * (deep + off * .2), to[2] - g[2] * (deep + off * .2), d + t);
                    if (r != null && (best == null || r.cost + Math.abs(t) < best.cost)) best = new Ring(r.cost + Math.abs(t), r.first, r.second, r.h, r.m);
                }
                if (best != null) all.add(new Trap(cost + best.cost, f.middle(), s.h(), side, from, to, goes, best));
            }
            all.sort(Comparator.comparingDouble(Trap::cost));
            for (Trap t : all.subList(0, Math.min(10, all.size()))) {
                List<double[]> bed = c.way(b, c.atB(), t.lies, t.h, about(a, "idle", of(c.atA()[0], 0, c.atA()[1]), c.atA()[2]));
                if (bed == null) continue;
                List<double[]> way = c.way(a, c.atA(), t.from, t.goes, about(b, "lie", t.lies, t.h));
                if (way != null) return ambush(t, bed, way, leap);
            }
            return null;
        }
        private Stage ambush(Trap t, List<double[]> bed, List<double[]> way, double leap) {
            Doer A = c.first("idle"), B = c.second();
            double[] f = heading(t.goes, 0), n = heading(t.h, 0);
            return new Stage(land, A, B, () -> {
                A.look(Aim.eyes(1), .5, .6);
                A.until(() -> cue.lies, 60);
                A.away(.6);
                arrive(A, way, t.from, t.goes, 1.6);
                cue.goes = true;
                double fast = a.pace("walk") * 1.35;
                // its eyes go over there, and it walks on
                A.look(Aim.eyes(1), .5, .6);
                A.look(Aim.at(t.to[0] + f[0] * 30, 2, t.to[2] + f[2] * 30), .4, 1.6);
                A.go(new double[]{t.to[0], t.to[2]}, t.goes, fast, fast / .8, fast / .9, List.of());
                A.until(() -> cue.snapped, 10);
                // it felt that
                A.face("anger");
                A.tail(.8, .15);
                A.over(.9 * a.scale, 0, 0, .28, true);
                A.tail(0, .5);
                A.look(Aim.eyes(1), 1, .3);
                A.gape(.35, .4);
                double[] to = t.ring.back(0, off);
                steps(A, to, t.ring.h + Math.PI, slow(A, to, t.ring.h + Math.PI) * .62);
                spars(A, t.ring);
            }, () -> {
                B.look(Aim.eyes(0), .8, .4);
                B.pause(.7);
                arrive(B, bed, t.lies, t.h, 1.8);
                B.look(Aim.eyes(0), .6, .4);
                B.down(.9);
                B.away(.5);
                B.pause(.4);
                B.face("one_" + (t.side > 0 ? "right" : "left"));
                cue.lies = true;
                B.until(() -> cue.goes, 60);
                B.face("closed");
                Doer it = B.stage.a;
                double far = a.length * .30, near = 1.15 * a.scale;
                B.until(() -> (t.to[0] - it.x()) * f[0] + (t.to[2] - it.z()) * f[2] < far, 40);
                B.face("keen");
                B.look(Aim.bone(0, "tail_6", 0, 0, 0), .5, .3);
                B.lean(.3, 0, 0, .30 * b.scale, 0, 0, 0);
                B.until(() -> (t.to[0] - it.x()) * f[0] + (t.to[2] - it.z()) * f[2] < near, 20);
                B.set("idle", .3);
                B.gape(.80, .16);
                B.lean(.2, 0, -.05, -.25 * b.scale, .05, 0, 0);
                double[] q = of(t.lies[0] + n[0] * leap, 0, t.lies[2] + n[2] * leap);
                double go = .42 / 2.1 / Math.sqrt(b.scale);
                B.over(leap, 0, 0, go * 1.5, true);
                B.gape(0, .06);
                B.cue(Cue.CLACK, .1);
                B.cue(Cue.THUD, .1);
                B.upright(.3);
                B.pause(.25);
                cue.snapped = true;
                B.face("joy");
                B.look(Aim.eyes(0), .9, .4);
                B.pause(.5);
                double[] to = t.ring.back(1, off);
                steps(B, to, t.ring.h, slow(B, to, t.ring.h) * .9);
                spars(B, t.ring);
            });
        }

        // ---- and without

        private Stage spars() {
            double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
            List<Spot> spots = seek(x, z, c.seed(), 16, 420, (px, pz, h) -> {
                Ring r = ring(px, pz, h);
                return r == null ? NO : r.cost;
            });
            for (Spot p : spots.subList(0, Math.min(10, spots.size()))) {
                Ring r = ring(p.x(), p.z(), p.h());
                Ways ways = Ways.find(c, r.back(0, off), r.faces(0), r.back(1, off), r.h, room(a.scale > b.scale ? a : b));
                if (ways == null) continue;
                Doer A = c.first("idle"), B = c.second();
                return new Stage(land, A, B, () -> {
                    ways.first(A);
                    spars(A, r);
                }, () -> {
                    ways.second(B);
                    spars(B, r);
                });
            }
            return null;
        }

        // ---- the parts of it that are the same however much room there is

        private void spars(Doer d, Ring r) {
            boolean leads = d.which == 0, wins = second != leads;
            Doer o = leads ? d.stage.b : d.stage.a;
            d.side = r.m;
            double k = d.body.scale;
            cue.there++;
            d.release(.3);
            d.look(Aim.eyes(o.which), .7, .5);
            d.until(() -> cue.there > 1, 40);
            // each shows how far its own goes open
            d.pause(leads ? .1 : .7);
            d.face("anger");
            d.lean(.5, 0, .10 * k, .12 * k, .10, 0, 0);
            d.nod(.30, .6);
            d.gape(.85, .6);
            d.pause(leads ? 2.1 : 1.5);
            d.away(.4);
            d.nod(.04, .5);
            d.gape(.42, .5);
            d.upright(.5);
            cue.set++;
            d.until(() -> cue.set > 1, 10);
            // jaw by jaw, and all their weight behind it
            double[] at = leads ? r.first : r.second;
            steps(d, at, r.faces(d.which), .85 / Math.max(.8, Math.sqrt(k)) * 1.1);
            for (int i = 0; i < 3; i++) {
                double push = (i % 2 == 0) == leads ? 1 : -1;
                if (i == 2) push = wins ? 1 : -.8;
                // to the side where the other one is
                d.lean(.34, -.30 * k * push, .02, -.18 * k * push, .03 * push, -.10 * push, -.05 * push);
                d.gape(push > 0 ? .62 : .30, .28);
                d.tilt(.16 * push, .3);
                d.nod(push > 0 ? .10 : -.06, .3);
                if (push > 0) d.cue(Cue.THUD, .1);
                d.pause(.95);
            }
            d.tilt(0, .3);
            d.gape(.1, .3);
            if (wins) pins(d, o);
            else yields(d, o, r);
        }
        /** Its jaw over the other's snout, and that goes to the ground. */
        private void pins(Doer d, Doer o) {
            double k = d.body.scale, q = o.body.scale;
            d.face("keen");
            d.nod(0, .3);
            d.lean(.6, -.12 * k, .22 * k, .1 * k, .13, .06, 0);
            d.touch(Part.CHIN, Aim.bone(o.which, "head", 0, .72 * q, -1.45 * q), d.toward(-.42, .10), 0, .8);
            d.pause(1.1);
            cue.down = true;
            d.lean(.6, -.12 * k, .05 * k, -.1 * k, 0, .06, 0);
            d.touch(Part.CHIN, Aim.bone(o.which, "head", 0, .55 * q, -1.45 * q), d.toward(-.42, -.10), 0, .7);
            d.cue(Cue.THUD, .1);
            d.pause(1.9);
            d.lean(.6, 0, .20 * k, .15 * k, .12, 0, 0);
            d.touch(Part.CHIN, Aim.bone(o.which, "head", 0, .95 * q, -1.35 * q), d.toward(-.2, .20), 0, .6);
            d.pause(.6);
            cue.free = true;
            d.release(.7);
            d.upright(.7);
            d.face("joy");
            d.pause(1.2);
            d.look(Aim.eyes(o.which), .8, .5);
            clacks(d, .5);
            clacks(d, .4);
            d.pause(.3);
            rattles(d, 1.6);
            d.face("tame");
            d.pause(1);
        }
        private void yields(Doer d, Doer o, Ring r) {
            double k = d.body.scale;
            d.upright(.5);
            d.nod(-.04, .5);
            d.lean(.6, 0, -.16 * k, 0, -.05, 0, 0);
            d.until(() -> cue.down, 6);
            d.gape(0, .3);
            d.face("fear");
            d.lean(.5, 0, -.30 * k, -.05 * k, -.07, 0, 0);
            d.nod(-.10, .4);
            d.until(() -> cue.free, 8);
            // out from under it, sideways
            d.face("joy");
            double[] to = aside(r);
            steps(d, to, d.heading(), .85);
            d.upright(.4);
            d.nod(0, .4);
            for (int i = 0; i < 7; i++) {
                double s = i % 2 == 0 ? 1 : -1, w = 1 - i / 9.0;
                d.lean(.07, .05 * k * s * w, .02, 0, 0, .04 * s * w, .13 * s * w);
                d.wag(.2, .1, 20);
                d.pause(.13);
            }
            d.upright(.3);
            d.wag(0, .3);
            d.look(Aim.eyes(o.which), .9, .5);
            d.pause(.5);
            clacks(d, .4);
            d.pause(.2);
            rattles(d, 1.8);
            d.face("tame");
            d.pause(.8);
        }
    }

    // ----

    static final class Sleeping {
        private static final class Cues { boolean lies, there, up, down, laid; }
        /** Where the second lies with its throat over the first one's tail: over which joint of it, where, and how it faces. */
        private record Over(double cost, Frame frame, double[] chin, double[] way, double[] at, double h) {}
        /** How far one that lies there lifts its chin. */
        private static double lifts(Figure b) { return 1.35 * b.scale; }

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<Over> by = by(land, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Cast how : c.careful() ? new Cast[]{c, c.careless()} : new Cast[]{c}) for (Spot p : beds) {
                List<double[]> bed = toBed(how, p, room(b));
                if (bed == null) continue;
                List<Over> all = by(land, a, b, p.frame());
                for (Over o : all.subList(0, Math.min(5, all.size()))) {
                    // straight in, from as far back as it is long to its hips
                    List<double[]> way = how.way(b, c.atB(), o.at, o.h, about(a, "lie", p.frame().middle(), p.h()));
                    if (way != null) return side(c, p, bed, o, way);
                }
            }
            List<Spot> wide = c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 16, 300, (px, pz, h) -> fits(land, a, "lie", px, pz, h, false));
            // one that is too small for that goes in between its legs
            double half = 0;
            for (double[] q : a.print("lie")) if (Math.abs(q[1]) < .6 * a.scale) half = Math.max(half, Math.abs(q[0]));
            if (b.scale < a.scale * .8) for (Spot p : wide.subList(0, Math.min(40, wide.size()))) for (int m : new int[]{1, -1}) for (double t : new double[]{0, .25, -.25}) for (double on : new double[]{-.1, .3, -.5}) {
                Frame f = p.frame().side(m);
                double[] u = f.way(-Math.cos(t), 0, -Math.sin(t)), tip = f.at(half + .35, 0, on * a.scale), at = of(tip[0] - u[0] * nose(b, "lie"), 0, tip[2] - u[2] * nose(b, "lie"));
                double h = headingOf(u[0], u[2]);
                if (fits(land, b, "lie", at, h) + fits(land, b, "idle", at, h) >= NO || !clear(a, "lie", f, b, "lie", at, h, 1.6 * b.scale, .6)) continue;
                List<double[]> bed = toBed(c, p, room(b)), way = bed == null ? null : c.way(b, c.atB(), at, h, about(a, "lie", p.frame().middle(), p.h()));
                if (way != null) return facing(c, p, bed, at, h, way, true);
            }
            for (Spot p : wide) {
                for (double t : new double[]{Math.PI, 2.4, -2.4, 1.9, -1.9}) {
                    double[] tip = p.frame().at(Math.sin(t) * .5, 0, -(nose(a, "lie") + .35)), f = heading(p.h() + t, 0), at = of(tip[0] - f[0] * nose(b, "lie"), 0, tip[2] - f[2] * nose(b, "lie"));
                    double h = p.h() + t;
                    if (fits(land, b, "lie", at, h) >= NO || !clear(a, "lie", p.frame(), b, "lie", at, h, .8 * b.scale)) continue;
                    List<double[]> bed = toBed(c, p, room(b)), way = bed == null ? null : c.way(b, c.atB(), at, h, about(a, "lie", p.frame().middle(), p.h()));
                    if (way != null) return facing(c, p, bed, at, h, way, false);
                }
            }
            return null;
        }
        private static List<Over> by(Land land, Figure a, Figure b, Frame at) {
            List<Over> out = new ArrayList<>();
            double[] chin = b.chin("lie");
            double far = -chin[2];
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                for (int i = 4; i <= Math.min(7, a.tails()); i++) {
                    double[] t = a.tail("lie", i);
                    double x = t[0] * m;
                    double[] seat = seat(land, a, f.x(), f.z(), f.h(), 1), on = f.at(x, 0, t[2]);
                    // as it slopes, or on the ground under it
                    double top = Math.max(seat[0] + t[1] + Math.tan(seat[2]) * t[0] - Math.tan(seat[1]) * (t[2] - a.body()), land.at(on[0], on[2]) + .45 * a.scale) + .66 * a.scale;
                    for (double turn : new double[]{-.15, 0, .15, .3, .45, .6, .8}) {
                        // its back is further back than its head, so that its feet are clear of the first one's
                        double[] u = f.way(-Math.cos(turn), 0, -Math.sin(turn)), p = f.at(x - .15 * b.scale, 0, t[2]), q = of(p[0] - u[0] * far * .97, 0, p[2] - u[2] * far * .97);
                        double h = headingOf(u[0], u[2]), cost = fits(land, b, "lie", q, h) + fits(land, b, "idle", q, h);
                        if (cost >= NO) continue;
                        double[] its = seat(land, b, q[0], q[2], h, 1);
                        double up = top - its[0] - chin[1] + Math.tan(its[1]) * (chin[2] - b.body());
                        if (up > lifts(b) || up < -.1 || !clear(a, "lie", f, b, "lie", q, h, nose(b, "lie") - 1.75 * b.scale, .55)) continue;
                        cost += level(land, a, f.middle(), f.h(), b, q, h, 1, .6 * Math.max(1, Math.min(a.scale, b.scale)));
                        if (cost < NO) out.add(new Over(cost + Math.abs(turn - .3) * .5 + Math.abs(i - 5.6) * .3 + up * .2, f, of(x - .15 * b.scale, top + .08, t[2]), of(-Math.cos(turn), .10, -Math.sin(turn)), q, h));
                    }
                }
            }
            out.sort(Comparator.comparingDouble(Over::cost));
            return out;
        }
        /** It lies in the warmth with its jaws open. */
        private static void basks(Doer A) {
            A.pause(.5);
            A.gape(.42, 1.4);
            A.face("calm");
            A.pause(2);
        }

        private static Stage side(Cast c, Spot bed, List<double[]> toBed, Over o, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Frame f = o.frame;
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                basks(A);
                A.until(() -> cue.there, 60);
                A.look(Aim.eyes(1), .35, .8);
                // it had made way with its tail, and brings it back under the other's chin
                A.until(() -> cue.up, 10);
                A.still = true;
                A.pause(1);
                A.until(() -> cue.down, 20);
                A.away(.9);
                A.until(() -> cue.laid, 12);
                // its jaws come together, slowly
                A.gape(0, 1.6);
                A.pause(1.4);
                A.face("closed");
                A.pause(.8);
                breathes(A, .04 * a.scale);
                breathes(A, .04 * a.scale);
                A.pause(2);
            }, () -> {
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(1.2);
                arrive(B, way, o.at, o.h, 1.5);
                cue.there = true;
                B.side = f.m();
                // it looks it over, and lets itself down
                B.away(.5);
                B.lean(.5, 0, .16 * b.scale, 0, .10, 0, 0);
                B.touch(Part.CHIN, Aim.at(f.at(o.chin[0], o.chin[1] + .45 * b.scale, o.chin[2])), f.way(o.way[0], .15, o.way[2]), 0, .8);
                B.pause(.9);
                cue.up = true;
                B.pause(.9);
                B.down(.8);
                B.upright(.7);
                cue.down = true;
                B.touch(Part.CHIN, Aim.at(f.at(o.chin[0], o.chin[1], o.chin[2])), f.way(o.way[0], o.way[1], o.way[2]), 0, 1.2);
                B.pause(1.6);
                cue.laid = true;
                B.face("calm");
                breathes(B, .05 * b.scale);
                // one eye stays open, on the side where there is nobody
                B.face(f.m() > 0 ? "one_right" : "one_left");
                breathes(B, .04 * b.scale);
                breathes(B, .04 * b.scale);
                B.pause(2.4);
            });
        }
        private static Stage facing(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way, boolean tucked) {
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                cue.lies = true;
                basks(A);
                A.until(() -> cue.down, 60);
                A.gape(0, 1.6);
                A.pause(1.6);
                A.face("closed");
                breathes(A, .04 * c.a().scale);
                breathes(A, .04 * c.a().scale);
                A.pause(1.5);
            }, () -> {
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(1.2);
                arrive(B, way, at, h, 1.4);
                B.pause(.4);
                B.away(.6);
                B.down(.8);
                cue.down = true;
                B.pause(1.4);
                B.face("one_right");
                breathes(B, .04 * c.b().scale);
                breathes(B, .04 * c.b().scale);
                B.pause(2);
            });
        }
    }

    // ----

    private static final class Consoling {
        private static final class Cues { boolean lies, rubbed, hums, answered, laid; }
        /** Where the second stands with its snout at the other's cheek, where it goes on to along its jaw, and where it lies then, close to it. */
        private record By(double cost, Frame frame, double[] asks, double[] along, double turns, double[] at, double h) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<By> by = by(land, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, room(b));
                if (bed == null) continue;
                List<By> all = by(land, a, b, p.frame());
                for (By o : all.subList(0, Math.min(5, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.asks, o.turns, about(a, "lie", p.frame().middle(), p.h()));
                    if (way != null) return by(c, p, bed, o, way);
                }
            }
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 16, 500, (px, pz, h) -> fits(land, a, "lie", px, pz, h, false))) {
                double h = p.h() + Math.PI;
                double[] at = p.frame().at(0, 0, -(nose(a, "lie") + nose(b) + .12));
                if (fits(land, b, "idle", at, h) + fits(land, b, "lie", at, h) >= NO) continue;
                List<double[]> bed = toBed(c, p, room(b)), way = bed == null ? null : c.way(b, c.atB(), at, h, about(a, "lie", p.frame().middle(), p.h()));
                if (way != null) return front(c, p, bed, at, h, way);
            }
            return null;
        }
        private static List<By> by(Land land, Figure a, Figure b, Frame at) {
            double[] snout = a.snout("lie"), head = a.head("lie");
            double edge = Math.max(a.cheek("lie", 1)[0], -a.cheek("lie", -1)[0]) * .80, k = b.scale;
            List<By> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                // how much it faces the way the other does, and how far along its head: the more, the closer they lie
                for (double turn : new double[]{.7, .9, 1.1, 1.3, 1.5}) for (double on : new double[]{.6, .85, 1.1}) {
                    double[] q = snug(a, f, b, "lie", turn, edge, lerp(head[2], snout[2], on), k);
                    if (q == null || fits(land, b, "lie", q, q[1]) >= NO) continue;
                    // it asks a little further round to the front
                    for (double w : new double[]{turn + .45, turn + .2, turn}) {
                        double[] s = snug(a, f, b, "idle", w, edge, lerp(head[2], snout[2], .95), k), l = snug(a, f, b, "idle", w, edge, lerp(head[2], snout[2], .35), k);
                        if (l == null) l = s;
                        if (s == null || fits(land, b, "idle", s, s[1]) + fits(land, b, "idle", l, l[1]) >= NO) continue;
                        double cost = fits(land, b, "lie", q, q[1]) + level(land, a, f.middle(), f.h(), b, q, q[1], 1, .6 * Math.max(1, Math.min(a.scale, b.scale)));
                        if (cost < NO) out.add(new By(cost + turn * .8 + Math.abs(on - .85) + (l == s ? .5 : 0), f, s, l, s[1], q, q[1]));
                        break;
                    }
                }
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }
        /** Where it is with its snout as near to the other's head as goes, {@code turn} round from the way that faces, so far back; and in the middle of that how it faces then. */
        private static double[] snug(Figure a, Frame f, Figure b, String move, double turn, double edge, double back, double k) {
            double[] u = f.way(-Math.sin(turn), 0, -Math.cos(turn));
            double h = headingOf(u[0], u[2]), far = nose(b, move);
            for (double off = .1; off < 1.3; off += .2) {
                double[] tip = f.at(edge * .8 + off * k, 0, back), q = of(tip[0] - u[0] * far, h, tip[2] - u[2] * far);
                if (clear(a, "lie", f, b, move, q, h, .35 * k, .6)) return q;
            }
            return null;
        }
        private static void mourns(Cast c, Doer A, List<double[]> toBed, Spot bed) {
            A.face("sad");
            A.tail(-.2, .6);
            if (c.lies()) return;
            arrive(A, toBed, of(bed.x(), 0, bed.z()), bed.h(), A.body.pace("walk") * .9, 1.4);
            A.pause(.5);
            A.down(.7);
            A.pause(.8);
        }

        private static Stage by(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Frame f = o.frame.high(seat(c.land(), a, bed.x(), bed.z(), bed.h(), 1)[0]);
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            double y = Math.min(a.cheek("lie", 1)[1], b.snout("idle")[1]);
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.until(() -> cue.rubbed, 60);
                A.pause(.7);
                A.look(Aim.eyes(1), .22, .9);
                A.pause(1.8);
                A.away(1);
                A.until(() -> cue.hums, 30);
                A.pause(4.2);
                hums(A, 1.5, .55);
                cue.answered = true;
                A.until(() -> cue.laid, 24);
                A.pause(2.2);
                A.face("closed");
                breathes(A, .06 * a.scale);
                breathes(A, .04 * a.scale);
                A.pause(2);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.9);
                B.lean(.8, 0, -.12 * b.scale, 0, -.04, 0, 0);
                arrive(B, way, o.asks, o.turns, b.pace("walk") * 1.15, 1.3);
                B.side = f.m();
                B.away(.5);
                B.pause(.3);
                // the side of its snout along the other's jaw, from the tip of it to the neck
                cue.rubbed = true;
                double[] cheek = a.cheek("lie", f.m());
                B.touch(Part.CHEEK, 1, Aim.part(0, Part.CHEEK, 1).up(f.way(.10, .02, -.9 * a.scale)), B.toward(-.10, -.10), 0, .8, .8);
                B.pause(1);
                B.touch(Part.CHEEK, 1, Aim.part(0, Part.CHEEK, 1).up(f.way(.16, .10, .25 * a.scale)), B.toward(-.12, -.04), 0, .8, 1.5);
                steps(B, o.along, o.turns, 1.2);
                B.nod(.08, .5);
                B.pause(.6);
                B.nod(-.03, .5);
                B.pause(.5);
                B.nod(0, .4);
                B.release(.8);
                B.upright(.8);
                B.pause(.9);
                // what it says is said through the ground
                cue.hums = true;
                hums(B, 2.6, 1);
                B.until(() -> cue.answered, 14);
                B.pause(.4);
                steps(B, o.at, o.h, slow(B, o.at, o.h));
                B.down(.75);
                B.touch(Part.CHEEK, 1, Aim.part(0, Part.CHEEK, 1).up(f.way(.14, .02, .1 * a.scale)), B.toward(-.05, -.04), 0, .55, 1.2);
                cue.laid = true;
                B.pause(1);
                B.set("lie_watch", 1);
                B.face("calm");
                breathes(B, .05 * b.scale);
                breathes(B, .04 * b.scale);
                B.pause(3);
            });
        }
        private static Stage front(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                cue.lies = true;
                A.until(() -> cue.hums, 60);
                A.pause(4.2);
                hums(A, 1.5, .55);
                cue.answered = true;
                A.until(() -> cue.laid, 24);
                A.pause(1.4);
                A.face("closed");
                breathes(A, .05 * a.scale);
                breathes(A, .04 * a.scale);
                A.pause(1.5);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.9);
                arrive(B, way, at, h, b.pace("walk") * 1.15, 1.3);
                B.away(.5);
                B.lean(.6, 0, -.14 * b.scale, 0, -.05, 0, 0);
                B.pause(1);
                B.nod(.06, .5);
                B.pause(.6);
                B.nod(0, .5);
                B.upright(.6);
                B.pause(.6);
                cue.hums = true;
                hums(B, 2.6, 1);
                B.until(() -> cue.answered, 14);
                B.down(.75);
                cue.laid = true;
                B.set("lie_watch", 1);
                B.face("calm");
                breathes(B, .05 * b.scale);
                breathes(B, .04 * b.scale);
                B.pause(2);
            });
        }
    }

    // ----

    private static final class Asking {
        private static final class Cues { boolean cared, under, off, two; }
        /** Where the second comes in from the side, where it ends with its chin on the ground, and where the first goes to: aside, and then back to their other hand. */
        private record By(double cost, Frame frame, double[] asks, double[] under, double[] at, double h, double[] back, double turns) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double[] you = c.owner();
            if (you == null || land.room(you[0], you[1]) < .8) return null;
            double far = nose(a) + .75, reach = nose(b) + .80, straight = headingOf(you[0] - c.atA()[0], you[1] - c.atA()[1]), y = land.at(you[0], you[1]);
            List<Spot> first = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * TAU / 16, h = straight + turn, cost = fits(land, a, "idle", frame(you[0], you[1], h).at(0, 0, far), h);
                if (cost < NO) first.add(new Spot(cost + Math.abs(turn) * 1.5, you[0], you[1], h));
            }
            first.sort(Comparator.comparingDouble(Spot::cost));
            for (int turn = 0; turn < 2; turn++) for (Spot s : first) {
                double[] me = s.frame().at(0, 0, far);
                List<double[]> to = c.way(a, c.atA(), me, s.h(), about(b, "idle", of(c.atB()[0], 0, c.atB()[1]), c.atB()[2]));
                if (to == null) continue;
                List<Land.Round> shun = about(a, "idle", me, s.h());
                List<By> all = new ArrayList<>();
                if (turn == 0) for (int m : new int[]{1, -1}) for (double t : new double[]{.10, .35, .60, -.15}) {
                    // it comes from the first one's left, a little from behind it: t is how much
                    Frame f = new Frame(you[0], y, you[1], s.h(), m);
                    double[] u = f.way(Math.cos(t), 0, -Math.sin(t)), at = f.at(-Math.cos(t) * reach, 0, Math.sin(t) * reach);
                    double h = headingOf(u[0], u[2]), n = nose(b), k = b.scale, on = far - nose(a) + .95 * a.scale;
                    // first beside the other's snout, then with its own across under that
                    double[] asks = f.at(-a.headWide() - .3 - Math.cos(t) * n, 0, on + Math.sin(t) * n), under = f.at(.25 * a.scale - Math.cos(t) * n, 0, on + Math.sin(t) * n);
                    double[] off = f.at(1.5 * a.scale, 0, far + 1.7 * b.scale);
                    double[] v = f.way(-Math.sin(.62), 0, -Math.cos(.62)), hand = f.at(.95, 0, .35), back = of(hand[0] - v[0] * nose(a), 0, hand[2] - v[2] * nose(a));
                    double turns = headingOf(v[0], v[2]);
                    double cost = fits(land, b, "idle", at, h) + fits(land, b, "idle", asks, h) + fits(land, a, "idle", off, f.heading(-.12)) + fits(land, a, "idle", back, turns);
                    if (cost < NO && clear(a, "idle", new Frame(back[0], 0, back[2], turns, 1), b, "idle", at, h, 1.3 * k, .6) && clear(a, "idle", new Frame(me[0], 0, me[2], s.h(), 1), b, "idle", asks, h, 1.3 * k, .6)) all.add(new By(cost + t, f, asks, under, at, h, back, turns));
                }
                all.sort(Comparator.comparingDouble(By::cost));
                for (By o : all) {
                    List<double[]> way = c.way(b, c.atB(), o.asks, o.h, shun);
                    if (way != null) return lifts(c, o, me, to, way);
                }
                if (turn == 0) continue;
                Frame f = new Frame(you[0], y, you[1], s.h(), 1);
                for (double t : new double[]{0, .4, -.4, .8, -.8, 1.2, -1.2}) {
                    double[] u = f.way(Math.sin(t), 0, Math.cos(t)), q = of(you[0] - u[0] * (reach + .1), 0, you[1] - u[2] * (reach + .1));
                    double h = headingOf(u[0], u[2]);
                    List<double[]> way = fits(land, b, "idle", q, h) >= NO || !clear(a, "idle", new Frame(me[0], 0, me[2], s.h(), 1), b, "idle", q, h, 0) ? null : c.way(b, c.atB(), q, h, shun);
                    if (way != null) return behind(c, f, me, to, q, h, way);
                }
            }
            return null;
        }
        /** The first with its snout to their hand. */
        private static void cared(Doer A, Frame f, double[] me, List<double[]> way) {
            arrive(A, way, me, f.h(), 1.6);
            A.side = f.m();
            A.face("joy");
            A.lean(.6, 0, -.14 * A.body.scale, 0, -.05, 0, 0);
            A.nod(-.04, .5);
        }
        private static void left(Doer B, Cues cue) {
            B.face("sad");
            B.look(Aim.eyes(0), .6, .5);
            B.until(() -> cue.cared, 60);
            B.pause(1.4);
        }
        /** Its chin on the ground, and a hand on its snout. */
        private static void lays(Doer d) {
            double k = d.body.scale;
            d.release(.6);
            d.nod(-.05, .5);
            d.lean(.7, 0, -.30 * k, 0, -.07, 0, 0);
            d.face("joy");
        }
        private static void likes(Doer d) {
            for (int i = 0; i < 3; i++) {
                d.tilt(.07, .4);
                d.pause(.7);
                d.tilt(-.03, .4);
                d.pause(.7);
            }
            d.tilt(0, .4);
        }
        private static void leaves(Doer d) {
            d.upright(.9);
            d.nod(0, .7);
            d.face("tame");
            d.pause(.6);
        }

        private static Stage lifts(Cast c, By o, double[] me, List<double[]> to, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Frame f = o.frame;
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.under, 60);
                // up it goes, whether it likes it or not
                A.face("fear");
                A.lean(.45, .06 * a.scale, .20 * a.scale, .10 * a.scale, .17, 0, .05);
                A.nod(.36, .4);
                A.gape(.12, .4);
                A.pause(1.5);
                A.nod(.5, .4);
                A.over(-1.7 * b.scale, 1.5 * a.scale, -.12, .95);
                A.gape(0, .3);
                A.nod(0, .5);
                A.upright(.5);
                cue.off = true;
                A.face("anger");
                A.look(Aim.eyes(1), .7, .4);
                A.pause(.5);
                clacks(A, .62);
                A.pause(.15);
                clacks(A, .5);
                rattles(A, 1.3);
                A.pause(.4);
                A.face("calm");
                A.look(Aim.at(f.at(.5, 1.2, 0)), .8, .6);
                A.pause(.7);
                A.away(.7);
                steps(A, o.back, o.turns, slow(A, o.back, o.turns));
                lays(A);
                cue.two = true;
                likes(A);
                leaves(A);
            }, () -> {
                left(B, cue);
                B.look(Aim.at(f.at(0, 1.4, 0)), .8, .5);
                B.pause(1.1);
                arrive(B, way, o.asks, o.h, 1.8);
                B.side = f.m();
                B.away(.4);
                // its flat snout goes in under the other's
                B.nod(-.06, .4);
                B.lean(.5, 0, -.34 * b.scale, 0, -.06, 0, 0);
                B.pause(.7);
                double k = b.scale;
                cue.under = true;
                B.pause(.15);
                steps(B, o.under, o.h, .55);
                B.nod(.16, .5);
                B.lean(.5, 0, -.10 * k, -.1 * k, .05, 0, 0);
                B.cue(Cue.THUD, .1);
                B.pause(.7);
                steps(B, o.at, o.h, .75);
                B.until(() -> cue.off, 10);
                lays(B);
                B.pause(1);
                likes(B);
                B.until(() -> cue.two, 30);
                B.pause(1.6);
                leaves(B);
            });
        }
        private static Stage behind(Cast c, Frame f, double[] me, List<double[]> to, double[] at, double h, List<double[]> way) {
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.off, 60);
                A.look(Aim.eyes(1), .4, .6);
                A.face("anger");
                clacks(A, .4);
                A.pause(.6);
                A.away(.6);
                lays(A);
                likes(A);
                leaves(A);
            }, () -> {
                left(B, cue);
                arrive(B, way, at, h, 1.6);
                B.away(.4);
                cue.off = true;
                lays(B);
                B.pause(1);
                likes(B);
                B.pause(1.5);
                leaves(B);
            });
        }
    }
}
