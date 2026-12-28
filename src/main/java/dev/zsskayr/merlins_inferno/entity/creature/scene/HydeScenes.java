package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Stage.HZ;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The four of them as two Hydes do them: with teeth that never close, and with a weight behind everything. */
final class HydeScenes {
    private HydeScenes() {}
    /** How wide a round nobody walks into is about one that stands. */
    private static final double ROOM = 1.6;

    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case PLAY -> Playing.plan(c);
            case SLEEP -> Sleeping.plan(c);
            case CONSOLE -> Consoling.plan(c);
            case ASK -> Asking.plan(c);
            case COURT -> HydeCourtship.plan(c);
            case NEST, TAIL, GROOM, LESSON -> YoungHydes.plan(scene, c);
            default -> Meetings.plan(scene, c);
        };
    }

    // ---- what they do in more than one of them

    private static double nose(Figure a, String move) { return -a.snout(move)[2]; }
    private static double nose(Figure a) { return nose(a, "idle"); }
    /** Foot by foot to a place, and turned to face so. */
    private static void steps(Doer d, double[] to, double h, double seconds) {
        double[] f = heading(d.heading(), 0);
        double x = to[0] - d.x(), z = to[2] - d.z();
        d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], wrap(h - d.heading()), seconds);
    }
    /** Its head goes down, its eyes close, and it is asleep. */
    private static void dozes(Doer d) {
        double all = d.seconds("doze_off");
        d.set("doze_off", .5);
        d.pause(all * .55);
        d.face("closed");
        d.pause(all * .45 - .3);
        d.set("sleep_chin", .7);
    }
    /** A long low call, its muzzle to the sky. */
    private static void calls(Doer d, double late) {
        d.pause(late);
        d.face("fear");
        d.nod(.62, .55);
        d.lean(.6, 0, .05, .05, .10, 0, 0);
        d.pause(.55);
        d.gape(.26, .35);
        d.face("howl");
        d.pause(1.5);
        d.nod(.74, .6);
        d.gape(.20, .5);
        d.pause(1);
        d.gape(0, .4);
        d.nod(0, .8);
        d.upright(.7);
        d.face("sad");
        d.pause(.8);
    }

    /** How the second lies so that its chin rests on the first one's shoulders: its place by it, how far it turns in, and where the chin goes and points. */
    /** How much higher a place on the first one's back is than on level ground, by how it lies there. */
    private static double tips(Figure a, double[] seat, Frame f, double right, double back) {
        double up = Math.tan(seat[2]) * right * f.m() - Math.tan(seat[1]) * (back - a.body());
        return up > 0 ? up : up * .5;
    }
    private record Tuck(double cost, double x, double back, double turn, double[] chin, double[] way) {
        static Tuck of(Figure a, String move, Figure b) {
            double[] j = b.neck("lie_watch", 1), c = b.chin("lie_watch");
            double y = a.neckHigh(move) + .05, z0 = a.neck(move, 1)[2], neck = Math.hypot(c[2] - j[2], c[1] - j[1]) * .97, rise = y - j[1], reach = Math.sqrt(Math.max(.1, neck * neck - rise * rise));
            Tuck best = null;
            for (double h = 0; h > -.61; h -= .12) for (int i = 0; i < 19; i++) {
                double back = i * .1, x = Figure.beside(a, move, b, "lie", h, back, false) + .06;
                double[] q = turned(h, of3(j[0], 0, j[2]));
                for (double t = 0; t < .46; t += .15) {
                    double over = -(x + q[0]) - t, at = back + q[2];
                    if (over > reach * .98) continue;
                    double z = at - Math.sqrt(reach * reach - over * over), off = Math.max(0, z0 + .05 - z) + Math.max(0, z - z0 - .55), cost = Math.atan2(over, at - z) + h + off * 2 - h * .2 + t * .5;
                    if (best == null || cost < best.cost) best = new Tuck(cost, x, back, h, of3(-t, y, z), of3(over, 0, z - at));
                }
            }
            return best != null ? best : new Tuck(0, Figure.beside(a, move, b, "lie", 0, 0, true), 0, 0, of3(-.45, y, z0 - .2), of3(1, 0, -1.35));
        }
        private static double[] of3(double x, double y, double z) { return new double[]{x, y, z}; }
    }
    /** Where the second lies by the first: the frame of that, where, and how it faces. */
    private record Beside(double cost, Frame frame, double[] at, double h) {}

    // ----

    private static final class Playing {
        /** What each tells the other by where it has got to. */
        private static final class Cues {
            int there;
            boolean off, nips, bites, near, met, free, up;
            double along;
        }
        private final Cast c;
        private final Land land;
        private final Figure a, b;
        /** From the middle of the one to that of the other as they face each other, how far their lines are apart, and the step that brings them breast to breast. */
        private final double deep, lane, step;
        /** How far the end of it is behind the first's middle in a run; and how far the second is behind to nip there, and to begin with. */
        private final double ends, need, far;
        /** How small they are against grown ones, and how much slower; and by that how fast they run and how far it takes them to come to a stand. */
        private final double small, quick, brake, slide, fast;
        /** Where the second takes the first by the neck as it lies on its side, seen from there, and how far off it stands for that. */
        private final double[] bites, bitesTo;
        private final double stands;
        private final Cues cue = new Cues();

        private Playing(Cast c) {
            this.c = c;
            land = c.land();
            a = c.a();
            b = c.b();
            boolean cubs = a.young() && b.young();
            small = cubs ? Math.min(a.scale, b.scale) : 1;
            quick = cubs ? Math.min(1, Math.min(a.easy("run"), b.easy("run")) * 1.2 / 9.6) : 1;
            brake = 1.9 * quick;
            slide = 3.4 * quick;
            fast = 9.6 * quick;
            double sa = nose(a), sb = nose(b);
            deep = sa + sb + .15;
            lane = (a.headWide() + b.headWide()) * .60;
            step = Math.max(.2, (deep - a.rears() - b.rears() - .05) / 2);
            ends = back(a, "run");
            need = ends + nose(b, "run") - .05;
            far = Math.max(deep + 1.4 * small, sb + back(a, "idle") + .5);
            // from above, or at its near edge if it is too high for that
            double y = b.snout("idle")[1], top = a.neckHigh("sleep_side"), x;
            boolean high = y > top + .62;
            x = high ? .20 : a.neckEdge("sleep_side") + .04;
            stands = high ? .30 : x + .10;
            bites = of(x, high ? top + .20 : Math.min(top * .75, y * .85), (a.neck("sleep_side", 1)[2] + a.head("sleep_side")[2]) / 2);
            bitesTo = of(-1, high ? -.45 : -.12, 0);
        }
        private static double back(Figure a, String move) {
            double most = 0;
            for (double[] p : a.print(move)) most = Math.max(most, p[1]);
            return most;
        }
        static Stage plan(Cast c) {
            Playing p = new Playing(c);
            Stage run = p.chase();
            return run != null ? run : p.wrestles();
        }

        /** Where they meet, the second in the middle of the frame and the first at a place before it; {@code lies}: the first as it lies there then, with the side on it that the other comes to; and where that is. */
        private record Ring(double cost, Frame frame, double[] first, Frame lies, double[] over, double h) {}
        private Ring ring(double x, double z, double h) {
            Ring best = null;
            for (int m : new int[]{1, -1}) {
                Frame f = new Frame(x, 0, z, h, m);
                double[] p = f.at(-lane, 0, -deep);
                double cost = fits(land, b, "idle", x, z, h, false) + fits(land, a, "idle", p, h + Math.PI);
                if (cost < NO) {
                    double high = Math.abs(seat(land, b, x, z, h, 0)[0] - seat(land, a, p[0], p[2], h + Math.PI, 0)[0]);
                    cost = high > .9 ? NO : cost + high * 2;
                }
                if (cost >= NO) continue;
                for (int side : new int[]{1, -1}) {
                    Frame n = new Frame(p[0], 0, p[2], h + Math.PI, side);
                    double[] q = n.at(stands + nose(b) * .94, 0, a.head("sleep_side")[2] + .12);
                    double g = n.heading(Math.PI / 2), all = cost + fits(land, a, "sleep_side", p[0], p[2], n.h(), side < 0);
                    if (all < NO) all += fits(land, b, "idle", q, g) + (side * m > 0 ? .4 : 0);
                    if (all < NO && (best == null || all < best.cost)) best = new Ring(all, f, p, n, q, g);
                }
            }
            return best;
        }

        // ---- with room to run

        private record Start(double cost, double u, double[] p, double[] q, double h) {}
        private record End(double cost, double u, Ring ring, double[] stop) {}
        private Stage chase() {
            Loop loop = Loop.find(land, Math.max(a.length, b.length) * 1.22, Math.max(a.wide("run"), b.wide("run")) + .15, c.seed());
            if (loop == null) return null;
            List<Start> starts = new ArrayList<>();
            for (double u = 0; u < loop.length; u += 1.4) {
                double[] p = loop.at(u), q = loop.at(u + far);
                double h = headingOf(q[0] - p[0], q[1] - p[1]), cost = fits(land, b, "idle", p[0], p[1], h, false) + fits(land, a, "idle", q[0], q[1], h + Math.PI, false);
                if (cost < NO) starts.add(new Start(cost + (Math.hypot(p[0] - c.atB()[0], p[1] - c.atB()[1]) + Math.hypot(q[0] - c.atA()[0], q[1] - c.atA()[1])) * .15, u, p, q, h));
            }
            starts.sort(Comparator.comparingDouble(Start::cost));
            for (Start s : starts.subList(0, Math.min(8, starts.size()))) {
                Ways ways = Ways.find(c, of(s.q[0], 0, s.q[1]), s.h + Math.PI, of(s.p[0], 0, s.p[1]), s.h, ROOM);
                End end = ways == null ? null : end(loop, s);
                if (end != null) return chase(loop, s, end, ways);
            }
            return null;
        }
        /** Where on the way round it is caught: a little more than one round on, with room to come to a stand and to wrestle there. */
        private End end(Loop loop, Start s) {
            End best = null;
            for (double u = s.u + loop.length * .9; u < s.u + loop.length * 1.8; u += .6) {
                double[] p = loop.at(u + brake), t = loop.at(u + need + slide), f = heading(p[2] + Math.PI, 0);
                Ring w = ring(p[0], p[1], p[2]);
                if (w == null) continue;
                double cost = w.cost + fits(land, a, "idle", w.first[0] - f[0] * 1.6 * small, w.first[2] - f[2] * 1.6 * small, p[2] + Math.PI, false) + fits(land, a, "idle", t[0], t[1], t[2], false)
                        + fits(land, a, "idle", t[0], t[1], t[2] + Math.PI, false) + Math.abs(u - s.u - loop.length * 1.2) * .08;
                if (cost < NO && (best == null || cost < best.cost)) best = new End(cost, u, w, p);
            }
            return best;
        }
        private Stage chase(Loop loop, Start s, End end, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            A.flip = end.ring.lies.m() < 0;
            double a0 = s.u + far, a1 = end.u + need;
            return new Stage(land, A, B, () -> {
                ways.first(A);
                ready(A, end.ring.frame.m());
                invite(A);
                A.look(Aim.eyes(1), .5, .3);
                double d = wrap(loop.at(a0)[2] - A.heading());
                A.shift(0, 0, d, .28 + Math.abs(d) * .26);
                cue.off = true;
                double u = a0, v = 2 * quick;
                cue.along = u;
                while (u < a1) {
                    v = Math.min(fast * lerp(1, .88, smooth((u - a0) / (a1 - a0))), v + 11 * quick / HZ);
                    u += v / HZ;
                    cue.along = u;
                    A.dash(loop, u, v);
                }
                cue.nips = true;
                A.face("fear");
                A.gape(.3, .1);
                A.lean(.13, 0, .18 * small, -.10 * small, .07, 0, 0);
                double caught = u, stop = a1 + slide;
                boolean low = false;
                while (stop - u > .03) {
                    v = Math.max(.5 * quick, Math.min(v, Math.sqrt(2 * 13 * quick * (stop - u))));
                    u = Math.min(stop, u + v / HZ);
                    A.dash(loop, u, v);
                    if (low || u - caught <= 1.2 * quick) continue;
                    low = true;
                    A.lean(.2, 0, -.10 * small, 0, -.03, 0, 0);
                }
                A.halts(.3);
                A.upright(.3);
                A.face("joy");
                A.gape(0, .3);
                A.look(Aim.eyes(1), .8, .3);
                A.pause(.15);
                // round to the other, and up to it from in front
                double h = end.stop[2] + Math.PI;
                double[] to = end.ring.first, f = heading(h, 0), before = {to[0] - f[0] * 1.6 * small, to[2] - f[2] * 1.6 * small, h};
                A.shift(0, 0, wrap(headingOf(before[0] - A.x(), before[1] - A.z()) - A.heading()), 1);
                A.look(Aim.eyes(1), .6, .6);
                A.go(new double[]{to[0], to[2]}, h, 2.8 * quick, 6 * quick, 3.4 * quick, List.of(before));
                cue.met = true;
                yields(A);
            }, () -> {
                ways.second(B);
                ready(B, end.ring.frame.m());
                invited(B);
                B.until(() -> cue.off, 20);
                B.pause(.05);
                B.face("keen");
                Aim tail = Aim.bone(0, "tail_" + a.tails(), 0, .06, ends - a.tail("run", a.tails())[2] - .1);
                B.look(tail, .7, .3);
                double u = s.u, v = 0;
                while (!cue.nips) {
                    double p = clamp((cue.along - a0) / (a1 - a0), 0, 1), hangs = Math.sin(Math.PI * Math.min(1, p * 1.25));
                    double gap = lerp(far, need, smooth(p)) + 1.7 * small * hangs * hangs, to = Math.max(u, cue.along - gap);
                    v = Math.min(13 * quick, v + clamp((to - u) * HZ - v, -16 * quick / HZ, 15 * quick / HZ));
                    u = Math.min(end.u, u + v / HZ);
                    if (p > .95 && !cue.bites) {
                        cue.bites = true;
                        B.tip(tail, B.toward(0, -.12), .18);
                        B.gape(.45, .1);
                    }
                    if (v > .1) B.dash(loop, u, v);
                    else B.pause(1.0 / HZ);
                }
                B.gape(.05, .06);
                double stop = end.u + brake;
                while (stop - u > .03) {
                    v = Math.max(.4 * quick, Math.min(v, Math.sqrt(2 * 17 * quick * (stop - u))));
                    u = Math.min(stop, u + v / HZ);
                    B.dash(loop, u, v);
                }
                B.halts(.35);
                B.release(.3);
                B.gape(0, .3);
                B.look(Aim.eyes(0), .7, .3);
                double d = wrap(end.stop[2] - B.heading());
                if (Math.abs(d) > .01) B.shift(0, 0, d, .4);
                for (int k : new int[]{1, -1}) {
                    B.lean(.15, .12 * k * small, -.16 * small, 0, -.08, .05 * k, 0);
                    B.pause(.4);
                }
                B.upright(.25);
                B.look(Aim.eyes(0), .6, .6);
                B.until(() -> cue.met, 20);
                pins(B, end.ring);
            });
        }

        // ---- and without

        private Stage wrestles() {
            double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
            List<Spot> spots = seek(x, z, c.seed(), 14, 360, (px, pz, h) -> {
                Ring w = ring(px, pz, h);
                return w == null ? NO : w.cost;
            });
            for (Spot p : spots.subList(0, Math.min(8, spots.size()))) {
                Ring w = ring(p.x(), p.z(), p.h());
                double turn = p.h() + Math.PI, back = 2 * small;
                double[] at = w.first;
                for (; back > 0; back -= .5 * small) {
                    double[] q = w.frame.at(-lane, 0, -deep - back);
                    if (fits(land, a, "idle", q, turn) >= NO || !land.clear(new double[]{q[0], q[2]}, new double[]{w.first[0], w.first[2]}, .9, List.of())) continue;
                    at = q;
                    break;
                }
                Ways ways = Ways.find(c, at, turn, p.frame().middle(), p.h(), ROOM);
                if (ways == null) continue;
                Doer A = c.first("idle"), B = c.second();
                A.flip = w.lies.m() < 0;
                boolean up = back > .1;
                return new Stage(land, A, B, () -> {
                    ways.first(A);
                    ready(A, w.frame.m());
                    invite(A);
                    A.look(Aim.eyes(1), .6, .5);
                    if (up) A.go(new double[]{w.first[0], w.first[2]}, turn, 2.6 * quick);
                    cue.met = true;
                    yields(A);
                }, () -> {
                    ways.second(B);
                    ready(B, w.frame.m());
                    invited(B);
                    B.until(() -> cue.met, 20);
                    pins(B, w);
                });
            }
            return null;
        }

        // ---- the parts of it that are the same however much room there is

        /** Both wait until each is where it begins. */
        private void ready(Doer d, int side) {
            cue.there++;
            d.look(Aim.eyes(1 - d.which), 1, .35);
            d.until(() -> cue.there > 1, 40);
            d.side = side;
        }
        /** Down on its elbows, and up again. */
        private void invite(Doer A) {
            A.look(Aim.eyes(1), 1, .35);
            A.pause(.8);
            A.face("joy");
            A.wag(.14, .4, 6);
            A.play("play_bow", .2);
            A.pause(.15);
        }
        private void invited(Doer B) {
            B.look(Aim.eyes(0), 1, .35);
            B.pause(1.2);
            B.face("keen");
            B.tilt(.32, .22);
            B.pause(.8);
            B.tilt(0, .22);
            B.face("joy");
            B.wag(.12, .4, 5);
            B.lean(.16, 0, -.20 * small, .04 * small, -.10, 0, 0);
            B.pause(.4);
            B.lean(.14, 0, .03 * small, 0, .02, 0, 0);
            B.pause(.25);
            B.upright(.2);
        }
        /** Up on their hind legs, breast to breast, paws on each other's shoulders, and jaws that never close. */
        private void grapple(Doer d, Doer o) {
            boolean leads = d.which == 0;
            d.away(.3);
            d.wag(0, .4);
            d.lean(.18, 0, -.20 * small, .10 * small, -.08, 0, 0);
            d.pause(leads ? .30 : .42);
            d.upright(.2);
            d.rear(1, .36);
            d.face("anger");
            d.look(Aim.eyes(o.which), .75, .4);
            d.pause(.38);
            d.gape(.34, .3);
            d.shift(step, 0, 0, .85);
            double w = .68 * o.body.headWide(), up = .02 + .1 * w, on = -.04 - .72 * Math.max(0, o.body.headWide() - .5);
            d.hold(new Take.Hold(Aim.bone(o.which, "spread_R", -w, up, on), Aim.bone(o.which, "spread_L", w, up, on)), .25);
            d.pause(.25);
            for (int k : new int[]{1, -1, 1}) {
                double push = leads ? k : -k;
                d.lean(.26, .07 * push * small, .02 * small, -.13 * push * small, -.04 * push, .06 * k, .07 * push);
                d.gape(push > 0 ? .42 : .16, .22);
                d.tilt(.22 * push, .25);
                d.pause(.62);
            }
            d.tilt(0, .3);
            d.upright(.3);
            d.gape(.1, .3);
            d.hold(null, .25);
            d.pause(.2);
            d.shift(-step, 0, 0, .85);
            d.away(.3);
            d.rear(0, .24);
            d.gape(0, .2);
            d.pause(.36);
            d.lean(.12, 0, -.20 * small, 0, -.05, 0, 0);
            d.pause(.22);
            d.upright(.25);
            d.face("joy");
        }
        /** The first one gives in: on its side, its throat shown. */
        private void yields(Doer A) {
            grapple(A, A.stage.b);
            A.look(Aim.eyes(1), .4, .4);
            A.pause(.2);
            A.down(1.6);
            A.away(.3);
            A.set("roll_side", .25, 1.25);
            A.pause(A.seconds("roll_side") / 1.25 - .15);
            A.set("sleep_side", .35);
            A.face("fear");
            A.until(() -> cue.free, 12);
            A.face("joy");
            A.pause(.3);
            A.set("side_rise", .3, 1.2);
            A.pause(A.seconds("side_rise") / 1.2 - .2);
            A.set("lie_rise", .25, 1.2);
            A.pause(A.seconds("lie_rise") / 1.2 - .1);
            A.set("idle", .4);
            cue.up = true;
            A.pause(.5);
            A.look(Aim.eyes(1), .9, .5);
            A.pause(1.4);
            A.away(.4);
            A.face("tame");
            A.play("shake_coat", 0);
        }
        /** The second one stands over it with its jaws round its neck, and lets it go. */
        private void pins(Doer B, Ring w) {
            grapple(B, B.stage.a);
            B.look(Aim.eyes(0), .6, .4);
            B.pause(1.3);
            Frame n = w.lies;
            double[] via = n.at(1.9 * small + b.headWide(), 0, -(nose(a) + .75 * small));
            B.go(new double[]{w.over[0], w.over[2]}, w.h, 2.6 * quick, 2.6 * quick / .55, 3 * quick, List.of(new double[]{via[0], via[2], n.heading(Math.PI * 1.04)}));
            Frame on = n.high(seat(land, a, n.x(), n.z(), n.h(), 1)[0]);
            B.away(.3);
            B.face("joy");
            B.lean(.35, 0, -.10 * small, -.10 * small, -.08, 0, 0);
            B.gape(.40, .3);
            B.tip(Aim.at(on.at(bites[0], bites[1], bites[2])), n.way(bitesTo[0], bitesTo[1], bitesTo[2]), .4);
            B.pause(.9);
            for (int k : new int[]{1, -1, 1}) {
                B.tilt(.13 * k, .16);
                B.gape(k > 0 ? .26 : .36, .16);
                B.pause(.34);
            }
            B.tilt(0, .2);
            B.pause(.4);
            B.gape(0, .3);
            B.release(.4);
            B.upright(.4);
            B.pause(.25);
            B.over(-small, 0, 0, 1);
            cue.free = true;
            B.play("shake_coat", 0);
            B.look(Aim.eyes(0), .7, .5);
            B.until(() -> cue.up, 8);
            B.pause(1.6);
            B.away(.6);
            B.face("tame");
        }
    }

    // ----

    private static final class Sleeping {
        private static final class Cues { boolean lies, there, down, near; }

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            Tuck k = Tuck.of(a, "sleep_chin", b);
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<Beside> by = by(land, a, b, p.frame(), k);
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            // it goes round once on its bed before it lies down, far enough out for its tail to clear the other
            double wide = b.wide("walk") + .2, out = Math.max(a.tail("idle", a.tails())[2], b.tail("idle", b.tails())[2]) * .72, r = 1.05;
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, ROOM);
                if (bed == null) continue;
                List<Beside> all = by(land, a, b, p.frame(), k);
                for (Beside o : all) {
                    Frame f = o.frame;
                    List<double[]> round = new ArrayList<>();
                    double[] from = f.at(k.x - out, 0, k.back + .5);
                    boolean free = land.room(from[0], from[2]) > wide && fits(land, b, "idle", from, f.h()) < NO;
                    for (int i = 1; i <= 3 && free; i++) {
                        double g = i * Math.PI / 2;
                        double[] q = f.at(k.x - out - r + Math.cos(g) * r, 0, k.back + .5 - Math.sin(g) * r);
                        round.add(new double[]{q[0], q[2], f.heading(g)});
                        free = land.room(q[0], q[2]) > wide;
                    }
                    List<Land.Round> shun = rounds(a, "lie", p.x(), p.z(), p.h(), 1.9);
                    List<double[]> way = free ? c.way(b, c.atB(), from, f.h(), shun) : null;
                    if (way != null) return side(c, p, bed, o, k, way, from, f.h(), round);
                    way = c.way(b, c.atB(), o.at, o.h, shun);
                    if (way != null) return side(c, p, bed, o, k, way, o.at, o.h, List.of());
                }
            }
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 14, 500, (px, pz, h) -> fits(land, a, "lie", px, pz, h, false))) {
                List<double[]> bed = toBed(c, p, ROOM);
                if (bed == null) continue;
                double h = p.h() + Math.PI;
                double[] at = p.frame().at(0, 0, -(nose(a, "lie_chin") + nose(b, "lie_chin") + .12));
                List<double[]> way = fits(land, b, "lie", at, h) >= NO ? null : c.way(b, c.atB(), at, h, rounds(a, "lie", p.x(), p.z(), p.h(), 1.8));
                if (way != null) return facing(c, p, bed, at, h, way);
            }
            return null;
        }
        private static List<Beside> by(Land land, Figure a, Figure b, Frame at, Tuck k) {
            List<Beside> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                double[] q = f.at(k.x, 0, k.back);
                double h = f.heading(k.turn), cost = fits(land, b, "lie", q[0], q[2], h, m > 0);
                if (cost < NO) cost += level(land, a, f.middle(), f.h(), b, q, h, 1, .35);
                if (cost < NO) out.add(new Beside(cost, f, q, h));
            }
            out.sort(Comparator.comparingDouble(Beside::cost));
            return out;
        }

        private static Stage side(Cast c, Spot bed, List<double[]> toBed, Beside o, Tuck k, List<double[]> way, double[] to, double h, List<double[]> round) {
            Figure a = c.a();
            double[] seat = seat(c.land(), a, bed.x(), bed.z(), bed.h(), 1);
            Frame f = o.frame.high(seat[0]);
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            A.flip = f.m() < 0;
            B.flip = !A.flip;
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                A.look(Aim.eyes(1), .15, .5);
                cue.lies = true;
                A.pause(1);
                A.look(Aim.eyes(1), .95, .6);
                A.face("joy");
                A.until(() -> cue.there, 40);
                A.tilt(.22 * A.side, .3);
                A.pause(.8);
                A.tilt(0, .3);
                A.face("tame");
                A.until(() -> cue.down, 16);
                A.pause(.2);
                A.away(.6);
                A.until(() -> cue.near, 6);
                dozes(A);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.4);
                arrive(B, way, to, h, 1.8);
                B.side = f.m();
                cue.there = true;
                B.face("joy");
                B.look(Aim.eyes(0), .9, .35);
                B.pause(.9);
                B.face("tame");
                if (!round.isEmpty()) {
                    B.away(.4);
                    double fast = B.body.pace("walk") * 1.25;
                    B.go(new double[]{o.at[0], o.at[2]}, o.h, fast, fast / .55, 1.8, round);
                }
                B.pause(.3);
                B.down(1);
                cue.down = true;
                B.look(Aim.eyes(0), .4, .5);
                B.pause(.5);
                B.away(.4);
                B.play("yawn_lie", .35, 1, .3, "lie", .4);
                cue.near = true;
                B.set("lie_watch", .9);
                B.pause(1.6);
                B.touch(Part.CHIN, Aim.at(f.at(k.chin[0], k.chin[1] + tips(a, seat, f, k.chin[0], k.chin[2]), k.chin[2])), f.way(k.way[0], k.way[1], k.way[2]), 0, 1);
                B.pause(1.3);
                B.face("closed");
                B.pause(4.6);
            });
        }
        private static Stage facing(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                cue.lies = true;
                A.look(Aim.eyes(1), .8, .7);
                A.face("joy");
                A.until(() -> cue.there, 40);
                A.pause(1);
                A.face("tame");
                A.away(.6);
                A.until(() -> cue.down, 10);
                dozes(A);
                A.pause(3);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.4);
                arrive(B, way, at, h, 1.6);
                cue.there = true;
                B.face("tame");
                B.pause(.4);
                B.down(1);
                B.away(.6);
                cue.down = true;
                B.pause(.8);
                dozes(B);
                B.pause(2);
            });
        }
    }

    // ----

    private static final class Consoling {
        /**
         * Where the second asks, where it stands with its head over the first one's neck, and where it lies then. {@code tall}: that neck is too high for it, and it
         * leans its head on the side of it.
         */
        private record By(double cost, Frame frame, double[] asks, double[] over, boolean tall, double turns, double[] at, double h) {}
        /** How much higher than its chin is the second one reaches with it, in blocks. */
        private static final double REACHES = .22;
        private static final class Cues { boolean lies, nudged, calls, laid; }

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            Tuck k = Tuck.of(a, "lie_chin", b);
            List<Spot> beds = Scene.beds(c, "lie_chin", p -> {
                List<By> by = by(land, a, b, p.frame(), k);
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, ROOM);
                if (bed == null) continue;
                for (By o : by(land, a, b, p.frame(), k)) {
                    List<double[]> way = c.way(b, c.atB(), o.asks, o.turns, rounds(a, "lie_chin", p.x(), p.z(), p.h(), 1.8));
                    if (way != null) return by(c, p, bed, o, k, way);
                }
            }
            double least = Math.max(nose(b), Math.max(nose(b, "lie"), nose(b, "sit")));
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 14, 500, (px, pz, h) -> fits(land, a, "lie_chin", px, pz, h, false))) {
                List<double[]> bed = toBed(c, p, ROOM);
                if (bed == null) continue;
                double h = p.h() + Math.PI;
                double[] at = p.frame().at(0, 0, -(nose(a, "lie_chin") + least + .06));
                List<double[]> way = fits(land, b, "idle", at, h) + fits(land, b, "lie", at, h) >= NO ? null : c.way(b, c.atB(), at, h, rounds(a, "lie_chin", p.x(), p.z(), p.h(), 1.7));
                if (way != null) return front(c, p, bed, at, h, way);
            }
            return null;
        }
        private static List<By> by(Land land, Figure a, Figure b, Frame at, Tuck k) {
            double far = nose(b), neck = (a.neck("lie_chin", 1)[2] + a.head("lie_chin")[2]) / 2;
            double[] cheek = a.cheek("lie_chin", -1);
            List<By> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                double[] q = f.at(cheek[0] - far - .04, 0, cheek[2]), n = f.at(Math.min(-far * .80, k.x - .35), 0, neck), e = f.at(k.x, 0, k.back);
                double turns = f.heading(-Math.PI / 2), h = f.heading(k.turn);
                double[] lies = seat(land, a, f.x(), f.z(), f.h(), 1), stands = seat(land, b, n[0], n[2], turns, 0), chin = b.chin("idle");
                boolean tall = lies[0] + a.neckHigh("lie_chin") + tips(a, lies, f, 0, neck) - stands[0] - chin[1] + Math.tan(stands[1]) * (chin[2] - b.body()) > REACHES;
                if (tall) n = f.at(-far - a.neckEdge("lie_chin") - .02, 0, neck);
                double cost = fits(land, b, "idle", q, turns) + fits(land, b, "idle", n, turns);
                if (cost < NO) cost += fits(land, b, "lie", e[0], e[2], h, m > 0) + level(land, a, f.middle(), f.h(), b, e, h, 1, .35);
                if (cost < NO) out.add(new By(cost, f, q, n, tall, turns, e, h));
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }
        private static void mourns(Cast c, Doer A, List<double[]> toBed, Spot bed) {
            A.face("sad");
            if (c.lies()) return;
            arrive(A, toBed, of(bed.x(), 0, bed.z()), bed.h(), A.body.pace("walk") * .85, 1.4);
            A.pause(.5);
            A.down(.8);
            A.set("lie_chin", 1);
            A.pause(1);
        }

        private static Stage by(Cast c, Spot bed, List<double[]> toBed, By o, Tuck k, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            double[] seat = seat(c.land(), a, bed.x(), bed.z(), bed.h(), 1);
            Frame f = o.frame.high(seat[0]);
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie_chin" : "idle"), B = c.second();
            A.flip = f.m() < 0;
            B.flip = !A.flip;
            double middle = (a.neck("lie_chin", 1)[2] + a.head("lie_chin")[2]) / 2;
            double[] over = o.tall ? f.at(-a.neckEdge("lie_chin"), (a.neck("lie_chin", 1)[1] + a.head("lie_chin")[1]) / 2 + .12 + tips(a, seat, f, -.4, middle), middle) : f.at(-.06, a.neckHigh("lie_chin") + .06 + Math.max(0, b.length - 5) * .06 + tips(a, seat, f, -.06, middle), middle);
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.until(() -> cue.nudged, 50);
                A.pause(.6);
                A.look(Aim.eyes(1), .35, .8);
                A.pause(1.6);
                A.away(1);
                A.until(() -> cue.calls, 24);
                A.pause(1.5);
                calls(A, .45);
                A.until(() -> cue.laid, 20);
                A.pause(1.9);
                A.face("closed");
                A.set("sleep_chin", 1.4);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .7, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                arrive(B, way, o.asks, o.turns, 1.4);
                B.side = f.m();
                B.away(.4);
                B.pause(.2);
                // it asks, and waits
                cue.nudged = true;
                B.lean(.45, 0, -.20, -.06, -.12, 0, 0);
                B.tip(Aim.part(0, Part.CHEEK, -1).up(f.way(-.05, .04, 0)), B.toward(0, -.42), .5);
                B.pause(1);
                nudges(B, .24, .42, -.12, .04, -.10, 0);
                B.pause(.7);
                B.release(.5);
                B.upright(.5);
                B.pause(.6);
                // its head goes over the other's neck, and stays there
                steps(B, o.over, B.heading(), 1.3);
                B.lean(.6, 0, -.10, -.22, -.05, 0, 0);
                if (o.tall) B.tip(Aim.at(over), f.way(1, -.35, 0), .7);
                else B.touch(Part.CHIN, Aim.at(over), f.way(1, -.12, 0), 0, .7);
                B.face("closed");
                B.pause(3.4);
                B.face("sad");
                B.release(.6);
                B.upright(.6);
                B.pause(.7);
                // a call for the one who fell, and the other joins it
                cue.calls = true;
                B.over(-.45, 0, 0, .7);
                calls(B, 0);
                B.pause(1.3);
                B.look(Aim.at(f.at(k.x * 2, 1.6, -4)), .6, .5);
                B.over(-.35, 0, .3, .8);
                steps(B, o.at, o.h, 2.2);
                B.away(.5);
                B.down(.85);
                B.pause(.4);
                cue.laid = true;
                B.set("lie_watch", .9);
                B.touch(Part.CHIN, Aim.at(f.at(k.chin[0], k.chin[1] + tips(a, seat, f, k.chin[0], k.chin[2]), k.chin[2])), f.way(k.way[0], k.way[1], k.way[2]), 0, 1.1);
                B.face("calm");
                B.pause(5.5);
            });
        }
        private static void nudges(Doer B, double seconds, double each, double... to) {
            for (double k : to) {
                B.nod(k, seconds);
                B.pause(each);
            }
        }
        private static Stage front(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Frame f = bed.frame();
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie_chin" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                cue.lies = true;
                A.until(() -> cue.nudged, 50);
                A.pause(.5);
                A.nod(.12, .6);
                A.pause(1.7);
                A.nod(0, .8);
                A.until(() -> cue.laid, 16);
                A.pause(1);
                A.face("closed");
                A.set("sleep_chin", 1.4);
                A.pause(2);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                arrive(B, way, at, h, 1.4);
                cue.nudged = true;
                B.lean(.45, 0, -.20, -.06, -.12, 0, 0);
                B.tip(Aim.part(0, Part.TIP, 1).up(f.way(0, .06, -.06)), B.toward(0, -.5), .5);
                B.pause(1);
                nudges(B, .28, .4, -.12, .04, -.08, 0);
                B.release(.6);
                B.upright(.5);
                B.pause(.7);
                B.down(.85);
                B.away(.6);
                B.set("lie_chin", 1);
                cue.laid = true;
                B.face("calm");
                B.pause(4.5);
            });
        }
    }

    // ----

    private static final class Asking {
        private record By(double cost, Frame frame, double[] at, double h) {}
        private static final class Cues { boolean cared, pushed, two; }
        /** How high a hand is held. */
        private static final double HAND = .98;

        /** The owner stands where they stand: it is up to the two to come to them. {@code h} of the frame is how the first faces them. */
        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double[] you = c.owner();
            if (you == null || land.room(you[0], you[1]) < .8) return null;
            double far = nose(a) + .55, reach = nose(b) + .55, straight = headingOf(you[0] - c.atA()[0], you[1] - c.atA()[1]), y = land.at(you[0], you[1]);
            List<Spot> first = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * TAU / 16, h = straight + turn, cost = fits(land, a, "idle", frame(you[0], you[1], h).at(0, 0, far), h);
                if (cost < NO) first.add(new Spot(cost + Math.abs(turn) * 1.5, you[0], you[1], h));
            }
            first.sort(Comparator.comparingDouble(Spot::cost));
            for (Spot s : first) {
                double[] me = s.frame().at(0, 0, far);
                List<double[]> to = c.way(a, c.atA(), me, s.h(), rounds(b, c.atB()[0], c.atB()[1], c.atB()[2], ROOM));
                if (to == null) continue;
                List<Land.Round> shun = rounds(a, me[0], me[2], s.h(), 1.7);
                List<By> all = new ArrayList<>();
                for (int m : new int[]{1, -1}) for (double t : new double[]{0, .2}) {
                    Frame f = new Frame(you[0], y, you[1], s.h(), m);
                    double[] q = f.at(-reach * Math.cos(t), 0, .12 - reach * Math.sin(t)), w = f.at(1.05, 0, far + .25);
                    double h = f.heading(Math.cos(t), Math.sin(t)), cost = fits(land, b, "idle", q, h) + fits(land, a, "idle", w, f.heading(.30));
                    if (cost < NO) all.add(new By(cost + t * 2, f, q, h));
                }
                all.sort(Comparator.comparingDouble(By::cost));
                for (By o : all) {
                    List<double[]> way = c.way(b, c.atB(), o.at, o.h, shun);
                    if (way != null) return shoves(c, o, me, far, to, way);
                }
                Frame f = new Frame(you[0], y, you[1], s.h(), 1);
                for (double t : new double[]{0, .45, -.45, .9, -.9}) {
                    double[] u = f.way(Math.sin(t), 0, Math.cos(t)), q = of(you[0] - u[0] * reach, 0, you[1] - u[2] * reach);
                    double h = headingOf(u[0], u[2]);
                    List<double[]> way = fits(land, b, "idle", q, h) >= NO ? null : c.way(b, c.atB(), q, h, shun);
                    if (way != null) return behind(c, f, me, to, q, h, way);
                }
            }
            return null;
        }
        /** The first with its head under their hand. */
        private static void cared(Doer A, Frame f, double[] me, List<double[]> way) {
            arrive(A, way, me, f.h(), 1.8);
            A.side = f.m();
            A.face("joy");
            A.lean(.4, 0, -.10, 0, -.06, 0, 0);
            A.tip(Aim.at(f.at(-.30, HAND, .52)), f.way(0, -.45, -1), .6);
        }
        private static void left(Doer B, Cues cue) {
            B.face("sad");
            B.look(Aim.eyes(0), .7, .4);
            B.until(() -> cue.cared, 40);
            B.pause(1);
            B.play("paw_ground", .2);
        }
        private static void rubs(Doer d) {
            for (int i = 0; i < 3; i++) {
                d.nod(.10, .3);
                d.pause(.65);
                d.nod(-.04, .3);
                d.pause(.6);
            }
            d.nod(0, .4);
        }
        private static void leaves(Doer d) {
            d.release(.8);
            d.upright(.6);
            d.face("tame");
        }

        private static Stage shoves(Cast c, By o, double[] me, double far, List<double[]> to, List<double[]> way) {
            Frame f = o.frame;
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.pushed, 40);
                // it is shouldered off its feet, and has its say about it
                A.face("anger");
                A.release(.3);
                A.lean(.2, .12, .02, .10, 0, 0, -.10);
                A.pause(.12);
                A.over(-.25, 1.05, .30, .8, true);
                A.upright(.35);
                A.look(Aim.eyes(1), .8, .25);
                A.pause(.25);
                A.play("snap", 0);
                A.play("head_toss", 0);
                A.look(Aim.at(f.at(6, 1.4, 2)), .6, .6);
                A.face("calm");
                A.pause(2);
                // and it comes back, to the other hand
                A.look(Aim.at(f.at(.3, 1.2, .3)), .8, .6);
                A.pause(.6);
                steps(A, f.at(.52, 0, far + .06), f.heading(.06), 1.2);
                cue.two = true;
                A.face("joy");
                A.lean(.5, 0, -.10, 0, -.06, 0, 0);
                A.tip(Aim.at(f.at(.46, HAND, .50)), f.way(-.08, -.45, -1), .6);
                A.pause(2.6);
                leaves(A);
            }, () -> {
                left(B, cue);
                B.look(Aim.at(f.at(0, 1.4, 0)), .8, .5);
                B.pause(.5);
                B.tilt(.26, .35);
                B.pause(.8);
                B.tilt(0, .35);
                B.face("anger");
                arrive(B, way, o.at, o.h, B.body.pace("walk") * 1.5, 3);
                B.side = f.m();
                // in between, with all of its weight
                B.away(.2);
                B.touch(Part.CHEEK, 1, Aim.part(0, Part.CHEEK, -1), B.toward(-.30, -.25), 0, 1, .3);
                B.pause(.25);
                cue.pushed = true;
                B.lean(.22, .16, -.04, -.22, -.03, -.10, -.12);
                B.pause(.9);
                B.face("joy");
                B.lean(.5, -.06, -.10, 0, -.06, 0, 0);
                B.tip(Aim.at(f.at(-.52, HAND, .16)), f.way(1, -.45, -.10), .5);
                B.pause(.8);
                B.lean(.5, -.14, -.10, -.14, -.06, .05, .07);
                B.tip(Aim.at(f.at(-.42, HAND, .10)), f.way(1, -.45, -.10), .5);
                rubs(B);
                B.until(() -> cue.two, 20);
                B.pause(2.6);
                leaves(B);
            });
        }
        private static Stage behind(Cast c, Frame f, double[] me, List<double[]> to, double[] at, double h, List<double[]> way) {
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            double[] u = heading(h, 0);
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.pushed, 40);
                A.release(.6);
                A.look(Aim.eyes(1), .6, .5);
                A.face("calm");
                A.pause(3.2);
                A.face("joy");
                A.tip(Aim.at(f.at(0, HAND, .52)), f.way(0, -.45, -1), .6);
                A.pause(3);
                leaves(A);
            }, () -> {
                left(B, cue);
                B.pause(.4);
                arrive(B, way, at, h, 2);
                B.lean(.4, 0, -.10, 0, -.06, 0, 0);
                B.tip(Aim.at(f.x() - u[0] * .30, f.y() + HAND, f.z() - u[2] * .30), B.toward(0, -.3), .5);
                B.pause(1);
                cue.pushed = true;
                B.face("joy");
                B.tip(Aim.at(f.x() - u[0] * .52, f.y() + HAND, f.z() - u[2] * .52), B.toward(0, -.45), .5);
                rubs(B);
                B.pause(1.5);
                leaves(B);
            });
        }
    }
}
