package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalScenes.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Manner.rattles;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.YoungScenes.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import dev.zsskayr.merlins_inferno.entity.creature.scene.YoungScenes.Tail;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalMotion;
import java.util.ArrayList;
import java.util.List;

/** What a young Krandal does with its mother or its father, the first of the two: something very small with something that hardly moves. */
final class YoungKrandals {
    private YoungKrandals() {}
    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case NEST -> Nest.plan(c);
            case TAIL -> Swept.plan(c);
            case GROOM -> Bath.plan(c);
            default -> Note.plan(c);
        };
    }

    // ---- what more than one of them needs

    /** From a joint of its back to the top of its plates there. */
    private static double back(Figure a) { return a.breast() * .62; }
    private static boolean hatchling(Doer d) { return d.body.days < KrandalMotion.HATCHLING; }
    /** Over on its back and round again, in the dust. */
    private static void rolls(Doer d) {
        d.play(hatchling(d) ? "hatch_roll" : "juv_roll", .3, 1, .2, "idle", .4);
    }
    /** All that comes out of it. */
    private static void squeaks(Doer d) {
        d.play(hatchling(d) ? "hatch_squeak" : "juv_roar", .3, 1, .3, "idle", .4);
    }
    /** From side to side, until the dust is off. */
    private static void shakes(Doer d) {
        double k = d.body.scale;
        for (int i = 0; i < 8; i++) {
            double s = i % 2 == 0 ? 1 : -1, w = 1 - i / 10.0;
            d.lean(.06, .06 * k * s * w, .02 * k, 0, 0, .05 * s * w, .16 * s * w);
            d.wag(.3, .1, 24);
            d.pause(.11);
        }
        d.upright(.3);
        d.wag(0, .3);
    }
    /** Over a part of it and back again with the side of her snout. */
    private static void rubs(Doer d, String bone, double up, double from, double to, double[] way, double seconds, int times) {
        d.touch(Part.TIP, Aim.bone(1, bone, 0, up, from), way, 0, seconds);
        d.pause(seconds + .15);
        for (int i = 0; i < times; i++) {
            d.touch(Part.TIP, Aim.bone(1, bone, 0, up, to), way, .10, .55);
            d.pause(.6);
            d.touch(Part.TIP, Aim.bone(1, bone, 0, up, from), way, -.10, .55);
            d.pause(.6);
        }
    }

    // ----

    /** Up over its mother's snout, between her eyes and onto her back; its father has too many spikes there, and it lies down between his legs. */
    private static final class Nest {
        private static final class Cues { boolean lies, there, ready, on, by, down; }
        /** The top of her along her middle, from her snout to her hips: how far back from her middle and how high, to one of her size. */
        private static final double[][] RIDGE = {{-5.6, 1.15}, {-4.9, 1.12}, {-4.3, 1.32}, {-4, 1.45}, {-3.7, 1.53}, {-3.1, 1.50}, {-2.6, 1.53}, {-2.2, 1.67}, {-1.3, 1.62}, {-.4, 1.57}, {2, 1.51}};
        private static double ridge(double back) {
            for (int i = 1; i < RIDGE.length; i++) if (back < RIDGE[i][0] || i == RIDGE.length - 1)
                return lerp(RIDGE[i - 1][1], RIDGE[i][1], clamp((back - RIDGE[i - 1][0]) / (RIDGE[i][0] - RIDGE[i - 1][0]), 0, 1));
            return 0;
        }

        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            if (a.female && b.length < a.length * .42) {
                double far = reach(a, "lie") + reach(b, "idle") + .25;
                List<Spot> beds = Scene.beds(c, "lie", p -> {
                    double[] q = p.frame().at(0, 0, -far);
                    double cost = fits(c.land(), b, "idle", q, p.h() + Math.PI);
                    return cost >= NO ? NO : cost + level(c.land(), a, p.frame().middle(), p.h(), b, q, p.h() + Math.PI, 1, .8);
                });
                for (Spot p : beds) {
                    double[] q = p.frame().at(0, 0, -far);
                    if (fits(c.land(), b, "idle", q, p.h() + Math.PI) >= NO) continue;
                    List<double[]> bed = toBed(c, p, room(a) * .8);
                    List<double[]> way = bed == null ? null : c.way(b, c.atB(), q, p.h() + Math.PI, about(a, p, q, 2.2));
                    if (way != null) return stage(c, p, bed, q, way);
                }
            }
            return Sleeping.plan(c);
        }
        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, double[] at, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            Figure a = A.body, b = B.body;
            double s = a.scale, k = b.scale, half = (b.stance(0)[2] - b.stance(2)[2]) / 2;
            // its feet on her snout, and later its own snout behind her eyes
            double first = -reach(a, "lie") + half + .22 * s, last = -2.95 * s + reach(b, "lie");
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.pause(.5);
                A.gape(.40, 1.4);
                A.face("calm");
                cue.lies = true;
                A.until(() -> cue.there, 60);
                A.look(Aim.eyes(1), .5, .8);
                A.pause(.6);
                // her jaws come together, and she does not move any more
                A.gape(0, 1.3);
                A.face("tame");
                A.away(.9);
                A.pause(1.2);
                A.face("joy");
                cue.ready = true;
                A.until(() -> cue.on, 20);
                A.lean(.12, 0, -.03 * s, 0, 0, 0, 0);
                A.pause(.15);
                A.upright(.4);
                A.face("one_right");
                A.pause(1.2);
                A.face("tame");
                A.until(() -> cue.by, 40);
                A.face("one_left");
                A.pause(1);
                A.face("calm");
                A.until(() -> cue.down, 30);
                A.pause(1.4);
                // so low that it is only felt
                A.cue(Cue.RUMBLE, 2.2);
                A.pause(2.4);
                A.face("one_right");
                breathes(A, .03 * s);
                A.face("closed");
                breathes(A, .03 * s);
                breathes(A, .03 * s);
                A.pause(1);
            }, () -> {
                B.look(Aim.eyes(0), .7, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.4);
                runs(B, way, at, bed.h() + Math.PI);
                B.look(Aim.eyes(0), 1, .4);
                B.wag(.3, .3, 7);
                B.cue(Cue.CHIRP, .1);
                cue.there = true;
                B.until(() -> cue.ready, 20);
                B.away(.4);
                B.wag(0, .4);
                // not high enough
                B.lean(.35, 0, -.05 * k, .25 * k, -.05, 0, 0);
                B.pause(.4);
                B.lean(.2, 0, .32 * k, -.20 * k, .34, 0, 0);
                B.nod(.2, .2);
                B.pause(.35);
                for (int i = 0; i < 3; i++) {
                    B.lean(.12, .05 * k * (i % 2 == 0 ? 1 : -1), .26 * k, -.20 * k, .30, 0, .06 * (i % 2 == 0 ? 1 : -1));
                    B.pause(.16);
                }
                B.lean(.25, 0, -.04 * k, .10 * k, -.03, 0, 0);
                B.nod(0, .3);
                B.pause(.5);
                B.upright(.3);
                B.over(-.12 * b.length, 0, 0, .6);
                B.tilt(.2, .3);
                B.pause(.6);
                B.tilt(0, .2);
                B.lean(.4, 0, -.08 * k, .45 * k, .06, 0, 0);
                B.wag(.4, .2, 12);
                B.pause(.7);
                B.wag(0, .2);
                B.lean(.2, 0, 0, 0, .22, 0, 0);
                double[] n = turned(-bed.h(), of(B.x() - bed.x(), 0, B.z() - bed.z()));
                B.mounts(A, ridge(first / s) * s, first - n[2], .16 * b.length, .52);
                cue.on = true;
                B.cue(Cue.THUD, .1);
                B.lean(.12, 0, -.12 * k, 0, -.05, 0, 0);
                B.pause(.25);
                B.upright(.4);
                B.pause(.4);
                double middle = -3.5 * s, fast = easy(B) * 1.2;
                B.over(middle - first, u -> ridge((first + u) / s) * s, fast);
                // it looks her in the eye
                cue.by = true;
                B.look(Aim.bone(0, "head", .55 * s, .2 * s, -.4 * s), 1, .5);
                B.pause(1.5);
                B.away(.5);
                B.over(last - middle, u -> ridge((middle + u) / s) * s, fast);
                // round, so that its nose is where hers is
                for (int i = 0; i < 4; i++) B.over(0, 0, Math.PI / 4, .55);
                B.pause(.3);
                B.lean(.3, 0, 0, 0, 0, .12, 0);
                B.pause(.35);
                B.lean(.3, 0, 0, 0, 0, -.12, 0);
                B.pause(.35);
                B.upright(.3);
                B.down(1);
                cue.down = true;
                B.nod(-.06, .8);
                B.face("closed");
                B.pause(1.8);
                B.face("one_left");
                breathes(B, .05 * k);
                B.face("closed");
                breathes(B, .05 * k);
                breathes(B, .05 * k);
                breathes(B, .05 * k);
                B.pause(1);
            });
        }
    }

    // ----

    /** It has her tail, and then the tail has it. */
    private static final class Swept {
        private static final class Cues { boolean lies, one, two, lost, found, has, sweeps, ends; double bend; }

        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                Tail.By by = Tail.by(c.land(), a, b, p.frame());
                return by == null ? NO : by.cost();
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, room(a) * .8);
                Tail.By o = Tail.by(c.land(), a, b, p.frame());
                if (bed == null || o == null) continue;
                List<double[]> way = c.way(b, c.atB(), o.waits(), o.h(), about(a, p, o.waits(), 2.2));
                if (way != null) return stage(c, p, bed, o, way);
            }
            return null;
        }
        /** Where one that has hold of the end of the tail is when that has swung somewhere else: with it as it was. x, z, heading. */
        private static double[] along(Figure a, Frame f, double was, double now, double[] at) {
            double[] root = f.at(a.tail("lie", 1)[0], 0, a.tail("lie", 1)[2]), t0 = Tail.end(a, f, was), t1 = Tail.end(a, f, now);
            double turn = wrap(headingOf(t1[0] - root[0], t1[2] - root[2]) - headingOf(t0[0] - root[0], t0[2] - root[2]));
            double[] q = turned(turn, of(at[0] - t0[0], 0, at[1] - t0[2]));
            return of(t1[0] + q[0], t1[2] + q[2], at[2] + turn);
        }
        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, Tail.By o, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            A.still = B.still = true;
            Frame f = bed.frame();
            Figure a = A.body, b = B.body;
            Land land = c.land();
            double first = o.first()[0], s = Math.signum(o.away() - first), nose = reach(b, "idle"), k = b.scale;
            String last = "tail_0" + Math.min(9, a.tails());
            double[] t0 = Tail.end(a, f, first), t1 = Tail.end(a, f, o.away());
            double low = Math.max(.16, b.snout("idle")[1] * .8), slow = o.away() < 0 ? 1 : -1;
            Aim before = Aim.bone(1, "before", 0, low, -nose * .93);
            // as far back as there is room for it
            double[] on = unit(of(t1[0] - o.next()[0], 0, t1[2] - o.next()[2])), has = of(o.next()[0] - on[0] * o.back(), o.next()[2] - on[2] * o.back(), o.turns());
            double far = 0;
            for (double u = .1; u < 1.05; u += .1) {
                double[] q = along(a, f, o.away(), o.away() + slow * u, has);
                if (fits(land, b, "idle", q[0], q[1], q[2], false) >= NO) break;
                far = u;
            }
            double sweep = far < .35 ? 0 : slow * far;
            return new Stage(land, A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.swing(first, 1);
                A.pause(.5);
                A.gape(.40, 1.4);
                A.face("calm");
                cue.lies = true;
                A.pause(1);
                A.wag(.04, .5, 2);
                A.until(() -> cue.one, 90);
                A.pause(.3);
                A.wag(0, .1);
                A.swing(o.away(), .35);
                A.pause(.5);
                A.gape(0, 1);
                A.face("one_" + (s > 0 ? "right" : "left"));
                A.pause(.5);
                A.wag(.04, .5, 2);
                A.until(() -> cue.two, 40);
                A.pause(.24);
                A.wag(0, .1);
                A.tail(.55, .25);
                A.pause(.9);
                A.face("tame");
                A.look(Aim.eyes(1), .8, 1);
                A.until(() -> cue.lost, 20);
                A.pause(.5);
                A.tail(0, 1);
                A.hold(new Take.Hold(before, new Aim(-1, "tail", Part.TIP, 1, new double[3], new double[3])), 1.1);
                A.pause(1.4);
                cue.found = true;
                A.until(() -> cue.has, 20);
                A.pause(1.4);
                A.away(1);
                A.face("joy");
                if (sweep != 0) {
                    cue.sweeps = true;
                    double most = Math.abs(sweep), there = 1.6 + most * 1.5;
                    for (int go = 0; go < 2; go++) {
                        double from = go == 0 ? 0 : sweep, to = go == 0 ? sweep : 0;
                        int count = (int) (there * Stage.HZ);
                        for (int i = 1; i <= count; i++) {
                            cue.bend = lerp(from, to, smooth(i / (double) count));
                            A.swing(o.away() + cue.bend, .2);
                            A.pause(1.0 / Stage.HZ);
                        }
                        A.pause(.5);
                    }
                    cue.sweeps = false;
                } else A.pause(1.5);
                A.face("calm");
                A.until(() -> cue.ends, 14);
                A.hold(null, 1.2);
                breathes(A, .03 * a.scale);
            }, () -> {
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.3);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .5);
                B.pause(.8);
                runs(B, way, o.waits(), o.h());
                B.side = s > 0 ? 1 : -1;
                // a log, with an eye
                B.look(Aim.bone(0, last, 0, 0, 0), .8, .4);
                B.down(1.2);
                B.face("one_" + (s > 0 ? "right" : "left"));
                B.pause(1.6);
                B.face("keen");
                B.set("idle", .4);
                B.pause(.4);
                double[] g = unit(of(t0[0] - B.x(), 0, t0[2] - B.z()));
                double way0 = Math.hypot(t0[0] - B.x(), t0[2] - B.z()) - nose - .5 - b.length * .25;
                if (way0 > .1) B.go(new double[]{B.x() + g[0] * way0, B.z() + g[2] * way0}, B.heading(), easy(B) * .6);
                B.lean(.5, 0, -.25 * k, .25 * k, -.04, 0, 0);
                B.pause(.7);
                cue.one = true;
                snaps(B, o.leaps(), o.h());
                B.look(Aim.at(t0[0], B.n[Take.Y], t0[2]), 1, .2);
                B.pause(.6);
                B.face("fear");
                B.tilt(-.25, .3);
                B.pause(.6);
                B.tilt(0, .2);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .4);
                B.face("keen");
                double turn = wrap(o.turns() - B.heading());
                B.shift(0, 0, turn, .5 + Math.abs(turn) * .4);
                B.lean(.4, 0, -.25 * k, .25 * k, -.04, 0, 0);
                B.pause(.7);
                cue.two = true;
                snaps(B, o.next(), o.turns());
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .4);
                B.pause(.6);
                B.face("sad");
                B.over(-o.back(), 0, 0, .5);
                cue.lost = true;
                B.cue(Cue.WHINE, .1);
                B.pause(.5);
                B.until(() -> cue.found, 14);
                B.face("keen");
                B.lean(.2, 0, -.10 * k, .12 * k, 0, 0, 0);
                B.pause(.4);
                B.gape(.6, .2);
                B.pause(.2);
                B.tip(Aim.bone(1, "before", 0, low, -nose * .93 + .10 * k), B.toward(0, -.10), .25);
                B.pause(.22);
                B.gape(.12, .06);
                B.cue(Cue.CLACK, .1);
                cue.has = true;
                B.away(.3);
                B.upright(.4);
                B.face("joy");
                B.wag(.35, .3, 9);
                for (int i = 0; i < 4; i++) {
                    B.tilt(i % 2 == 0 ? .16 : -.16, .16);
                    B.lean(.16, (i % 2 == 0 ? .06 : -.06) * k, -.10 * k, .12 * k, 0, i % 2 == 0 ? .08 : -.08, 0);
                    B.pause(.24);
                }
                B.tilt(0, .2);
                if (sweep != 0) {
                    B.until(() -> cue.sweeps, 8);
                    // it does not let go
                    B.face("fear");
                    B.lean(.4, 0, -.20 * k, .20 * k, 0, 0, 0);
                    double[] own = {B.x(), B.z(), B.heading()};
                    while (cue.sweeps) {
                        double[] q = along(a, f, o.away(), o.away() + cue.bend, own);
                        B.n[Take.X] = q[0];
                        B.n[Take.Z] = q[1];
                        B.n[Take.H] = own[2] + wrap(q[2] - own[2]);
                        B.pause(1.0 / Stage.HZ);
                    }
                    B.face("joy");
                    B.wag(.4, .2, 11);
                    B.pause(.8);
                } else B.pause(2);
                B.upright(.4);
                B.wag(.1, .6, 4);
                B.down(1.1);
                B.pause(.6);
                B.face("closed");
                B.pause(1.8);
                cue.ends = true;
                B.gape(0, .5);
                B.release(1);
                B.pause(1.4);
            });
        }
        /** Off with its jaws open, and shut on it: or on nothing. */
        private static void snaps(Doer d, double[] to, double h) {
            double[] f = heading(d.heading(), 0);
            double x = to[0] - d.x(), z = to[2] - d.z(), far = Math.hypot(x, z);
            d.gape(.75, .14);
            d.lean(.14, 0, .06 * d.body.scale, -.10 * d.body.scale, .08, 0, 0);
            d.pause(.10);
            d.hop(x * f[0] + z * f[2], (z * f[0] - x * f[2]) * d.side, .05 + far * .05, wrap(h - d.heading()) * d.side, .30 + far * .09);
            d.gape(0, .05);
            d.cue(Cue.CLACK, .1);
            d.upright(.3);
            d.pause(.15);
        }
    }

    // ----

    private static final class Bath {
        /** {@code away}: how far it gets before she has it back. */
        private record By(double cost, Frame frame, double[] at, double h, double away, double[] thanks) {}
        private static final class Cues { boolean stands, there, bored, off, held, back, rolls, rolled, done, thanks; }

        private static By by(Land land, Figure a, Figure b, Frame at) {
            By best = null;
            double ahead = reach(a, "idle") * .95 + b.breast() * .3, away = b.length * .26, face = Math.max(ahead, reach(a, "idle") * .95 + reach(b, "idle") * .84);
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                double h = f.heading(Math.PI / 2 + .12);
                double[] q = f.at(b.length * .06, 0, -ahead), go = heading(h, 0), thanks = f.at(0, 0, -face);
                double cost = fits(land, b, "idle", q, h);
                if (cost < NO) cost += fits(land, b, "idle", mad(q, go, away * .5), h) + fits(land, b, "idle", mad(q, go, away), h) + fits(land, b, "idle", thanks, f.h() + Math.PI) + level(land, a, f.middle(), f.h(), b, q, h, 0, .9) * 2.5;
                if (cost < NO && (best == null || cost < best.cost)) best = new By(cost, f, q, h, away, thanks);
            }
            return best;
        }
        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> spots = places(c, (px, pz, h) -> {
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
        private static Stage stage(Cast c, By o, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Frame f = o.frame;
            Figure b = B.body;
            double k = b.scale, s = A.body.scale, top = back(b) + .03, half = b.breast();
            double[] down = f.way(.05, -.35, -1), along = f.way(.22, -.35, -1), front = f.way(-.30, -.30, -1);
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                A.side = f.m();
                // the head of a giant would come down on it
                A.look(Aim.eyes(1), s > 1.5 ? .4 : .9, .7);
                cue.stands = true;
                A.until(() -> cue.there, 60);
                A.pause(.6);
                A.lean(1.1, 0, -.22 * s, 0, -.06, 0, 0);
                A.away(.8);
                A.face("calm");
                A.cue(Cue.SNIFF, .8);
                rubs(A, "neck", top, 0, -.4 * k, down, 1.1, 1);
                A.cue(Cue.SNORT, .1);
                cue.bored = true;
                rubs(A, "body", top, -.5 * k, .5 * k, along, .7, 1);
                A.until(() -> cue.off, 8);
                A.pause(.3);
                A.face("tame");
                // the whole of her jaw on it, but not the weight of it
                A.touch(Part.TIP, Aim.bone(1, "body", 0, top + .10 * k, .6 * k), front, 0, .7);
                A.pause(.7);
                cue.held = true;
                A.touch(Part.TIP, Aim.bone(1, "body", 0, top - .02, .6 * k), front, 0, .4);
                A.pause(1.6);
                cue.back = true;
                A.pause(1.1);
                A.face("calm");
                rubs(A, "body", top, -.6 * k, .8 * k, along, .8, 2);
                rubs(A, "pelvis", top * .9, -.3 * k, .8 * k, along, .6, 1);
                // out of its way
                A.touch(Part.TIP, Aim.bone(1, "body", 0, top + 1.2 * half + .30, .2 * k), down, 0, .8);
                A.pause(.7);
                cue.rolls = true;
                A.look(Aim.eyes(1), .5, .5);
                A.face("joy");
                A.until(() -> cue.rolled, 14);
                A.release(1);
                A.look(Aim.eyes(1), .9, .6);
                A.pause(.4);
                cue.done = true;
                A.until(() -> cue.thanks, 14);
                A.away(.5);
                A.touch(Part.TIP, Aim.at(f.at(0, B.n[Take.Y] - f.y() + b.snout("idle")[1] + .24 * k + .06, -reach(A.body, "idle") * .95)), f.way(0, -.25, -1), 0, 1);
                A.face("closed");
                A.pause(1.2);
                A.cue(Cue.RUMBLE, 1.4);
                A.pause(2);
                A.face("tame");
                A.release(1.1);
                A.upright(1.1);
                A.pause(1.2);
            }, () -> {
                ways.second(B);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .4);
                B.wag(.25, .3, 6);
                B.cue(Cue.CHIRP, .1);
                cue.there = true;
                B.until(() -> cue.stands, 60);
                B.pause(1);
                B.away(.6);
                B.face("closed");
                B.wag(0, .5);
                B.until(() -> cue.bored, 20);
                B.face("fear");
                B.wag(.4, .2, 11);
                for (int i = 0; i < 5; i++) {
                    B.lean(.14, (i % 2 == 0 ? .14 : -.12) * k, -.06 * k, 0, 0, i % 2 == 0 ? .10 : -.08, i % 2 == 0 ? .08 : -.08);
                    B.pause(.22);
                }
                B.upright(.3);
                B.over(o.away, 0, 0, 1.1);
                cue.off = true;
                B.until(() -> cue.held, 8);
                B.lean(.25, 0, -.18 * k, 0, 0, 0, 0);
                B.cue(Cue.WHINE, .1);
                // its legs go on, and it does not
                for (int i = 0; i < 4 && !cue.back; i++) {
                    B.over(.02 * b.length, 0, 0, .22);
                    B.over(-.02 * b.length, 0, 0, .22);
                }
                B.until(() -> cue.back, 8);
                B.over(-o.away, 0, 0, 1.2);
                B.upright(.4);
                B.gape(.3, .3);
                B.pause(.3);
                clacks(B, .4);
                B.wag(.1, .5, 4);
                B.face("closed");
                B.lean(1, 0, -.14 * k, 0, 0, 0, 0);
                B.until(() -> cue.rolls, 30);
                B.face("joy");
                B.upright(.3);
                B.pause(.2);
                rolls(B);
                cue.rolled = true;
                shakes(B);
                B.until(() -> cue.done, 10);
                double turn = wrap(f.h() + Math.PI - B.heading());
                steps(B, o.thanks[0], o.thanks[2], B.heading() + turn, 1.5);
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.3, .3, 7);
                B.cue(Cue.CHIRP, .1);
                cue.thanks = true;
                B.pause(.9);
                B.away(.4);
                B.nod(.12, .6);
                B.pause(.8);
                B.face("closed");
                for (int i = 0; i < 2; i++) {
                    B.lean(.5, .10 * k, .05 * k, -.10 * k, .05, 0, .06);
                    B.pause(.6);
                    B.lean(.5, -.10 * k, 0, 0, .02, 0, -.06);
                    B.pause(.6);
                }
                B.upright(.5);
                B.nod(0, .5);
                B.wag(0, .5);
                B.face("tame");
                B.pause(1.6);
            });
        }
    }

    // ----

    /** The note that is too low to hear, and what the dust does then. */
    private static final class Note {
        private static final class Cues { int there; boolean shown, tried, clapped, more, both, near; }

        private static double far(Figure a, Figure b) { return reach(a, "idle") + reach(b, "idle") + .5 + b.length * .2; }
        private static double near(Figure a, Figure b) { return reach(a, "idle") * .93 + reach(b, "idle") * .82; }
        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> spots = places(c, (px, pz, h) -> {
                double own = fits(c.land(), a, "idle", px, pz, h, false);
                if (own >= NO) return NO;
                Frame f = frame(px, pz, h);
                double[] q = f.at(0, 0, -far(a, b));
                own += fits(c.land(), b, "idle", q, h + Math.PI) + fits(c.land(), b, "idle", f.at(0, 0, -near(a, b)), h + Math.PI);
                return own >= NO ? NO : own + level(c.land(), a, f.middle(), h, b, q, h + Math.PI, 0, 1.1);
            });
            for (Spot s : spots.subList(0, Math.min(24, spots.size()))) {
                Ways ways = ways(c, s.frame().middle(), s.h(), s.frame().at(0, 0, -far(a, b)), s.h() + Math.PI, 2.2);
                if (ways != null && ways.after() != 0 && clear(c, ways)) return stage(c, s.frame(), ways);
            }
            return null;
        }
        private static Stage stage(Cast c, Frame f, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Figure a = A.body, b = B.body;
            double k = b.scale, s = a.scale;
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                cue.there++;
                A.look(Aim.eyes(1), .9, .6);
                A.until(() -> cue.there > 1, 60);
                A.pause(.7);
                hums(A, 2, 1);
                cue.shown = true;
                A.look(Aim.eyes(1), .9, .6);
                A.until(() -> cue.tried, 20);
                A.tilt(.12, .5);
                A.pause(1);
                A.tilt(0, .5);
                A.pause(.3);
                // it begins with the jaws: up, and down on the ground
                A.away(.4);
                A.gape(.45, .6);
                A.nod(.14, .7);
                A.pause(.8);
                A.lean(.22, 0, -.26 * s, 0, -.07, 0, 0);
                A.nod(-.12, .18);
                A.gape(0, .12);
                A.pause(.16);
                A.cue(Cue.CLACK, .1);
                A.cue(Cue.THUD, .1);
                A.pause(.5);
                A.nod(0, .8);
                A.upright(.9);
                A.pause(.6);
                hums(A, 1.6, 1);
                cue.more = true;
                A.look(Aim.eyes(1), .9, .6);
                A.until(() -> cue.clapped, 20);
                A.face("joy");
                A.pause(1);
                A.away(.4);
                cue.both = true;
                hums(A, 3, 1);
                A.face("joy");
                A.look(Aim.eyes(1), .9, .6);
                rattles(A, 1.2);
                A.until(() -> cue.near, 20);
                A.away(.5);
                A.lean(1, 0, -.20 * s, 0, -.05, 0, 0);
                A.touch(Part.TIP, Aim.bone(1, "head", 0, .30 * k + .10 + b.headWide() * .5, 0), A.toward(0, -.30), 0, 1);
                A.face("closed");
                A.pause(3);
                A.face("tame");
                A.release(1.1);
                A.upright(1.1);
                A.pause(1.2);
            }, () -> {
                ways.second(B);
                cue.there++;
                B.look(Aim.eyes(0), 1, .4);
                B.wag(.25, .3, 6);
                B.until(() -> A.n[Take.TAIL_UP] > .3, 60);
                // it comes up through the ground
                B.pause(.5);
                B.wag(0, .2);
                B.face("fear");
                B.lean(.3, 0, -.12 * k, .10 * k, 0, 0, 0);
                for (int i = 0; i < 12; i++) {
                    B.lean(.05, .03 * k * (i % 2 == 0 ? 1 : -1), -.12 * k + (i % 2 == 0 ? .05 : 0) * k, .10 * k, 0, 0, .03 * (i % 2 == 0 ? 1 : -1));
                    B.pause(.11);
                }
                B.until(() -> cue.shown, 12);
                B.upright(.4);
                B.face("keen");
                B.tilt(.24, .35);
                B.pause(.8);
                B.tilt(0, .3);
                B.away(.3);
                squeaks(B);
                cue.tried = true;
                B.look(Aim.eyes(0), 1, .4);
                B.face("tame");
                B.until(() -> cue.more, 20);
                B.pause(.4);
                B.away(.3);
                B.face("keen");
                B.gape(.6, .4);
                B.nod(.16, .4);
                B.lean(.4, 0, .06 * k, .08 * k, .08, 0, 0);
                B.pause(.6);
                B.lean(.14, 0, -.18 * k, 0, -.06, 0, 0);
                B.nod(-.10, .12);
                B.gape(0, .08);
                B.pause(.12);
                B.cue(Cue.CLACK, .1);
                B.pause(.4);
                B.nod(0, .4);
                B.upright(.4);
                cue.clapped = true;
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.3, .3, 8);
                B.until(() -> cue.both, 12);
                B.pause(.5);
                B.wag(0, .3);
                hums(B, 2.2, 1);
                // that was it
                B.face("joy");
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.4, .3, 10);
                bounces(B, 2);
                double[] n = f.at(0, 0, -near(a, b));
                B.go(new double[]{n[0], n[2]}, B.heading(), easy(B) * 1.2);
                B.wag(.2, .5, 5);
                cue.near = true;
                B.pause(1);
                B.away(.4);
                B.face("closed");
                B.lean(.5, 0, -.08 * k, 0, 0, 0, 0);
                B.pause(2.4);
                B.upright(.4);
                B.wag(0, .4);
                B.face("tame");
                B.look(Aim.eyes(0), .8, .4);
                B.pause(1);
            });
        }
    }
}
