package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Stage.HZ;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The four of them as two wyverns do them. */
final class WyvernScenes {
    private WyvernScenes() {}
    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case PLAY -> Playing.plan(c);
            case SLEEP -> Sleeping.plan(c);
            case CONSOLE -> Consoling.plan(c);
            case ASK -> Asking.plan(c);
            case COURT -> WyvernCourtship.plan(c);
            case NEST, TAIL, GROOM, LESSON -> YoungScenes.plan(scene, c);
            default -> Meetings.plan(scene, c);
        };
    }

    /** How far apart two lines have to be for two to go along them neck by neck. */
    static double lanes(Figure a, Figure b) {
        return Math.max((a.neck2() + b.neck2()) * 1.05, Math.max(a.headWide() + b.neck1(), b.headWide() + a.neck1())) + .12;
    }

    // ----

    private static final class Playing {
        /** What each tells the other by where it has got to. */
        private static final class Cues {
            int there;
            boolean off, bites, nips, near, met;
            double along, needs;
        }
        private final Cast c;
        private final Land land;
        private final Figure a, b;
        /** From the middle of the one to that of the other neck by neck, and how far their lines are apart. */
        private final double deep, lane;
        /** How far the end of it is behind the first's middle in a run; and how far the second is behind to nip there, and to begin with. */
        private final double ends, need, far;
        private static final double BRAKE = 2.6, SLIDE = 4.6, FAST = 8.8;
        private final Cues cue = new Cues();

        private Playing(Cast c) {
            this.c = c;
            land = c.land();
            a = c.a();
            b = c.b();
            double sa = -a.snout("idle")[2], sb = -b.snout("idle")[2];
            deep = sa * .86 - b.neck("idle", 3)[2];
            lane = lanes(a, b);
            ends = back(a, "run");
            need = ends - b.snout("run")[2] - .05;
            far = Math.max(sa + sb + 1.8, sb + back(a, "idle") + .5);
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

        /** Where the first is when they wrestle with the second at a place. */
        private record Ring(double cost, Frame frame, double[] first) {}
        private Ring ring(double x, double z, double h) {
            Ring best = null;
            for (int m : new int[]{1, -1}) {
                Frame f = new Frame(x, 0, z, h, m);
                double[] p = f.at(-lane, 0, -deep);
                double cost = fits(land, b, "idle", x, z, h, false) + fits(land, a, "idle", p, h + Math.PI);
                if (cost >= NO) continue;
                double high = Math.abs(seat(land, b, x, z, h, 0)[0] - seat(land, a, p[0], p[2], h + Math.PI, 0)[0]);
                if (high <= .9 && (best == null || cost + high * 2 < best.cost)) best = new Ring(cost + high * 2, f, p);
            }
            return best;
        }

        // ---- with room to run

        private record Start(double cost, double u, double[] p, double[] q, double h) {}
        private record End(double cost, double u, Ring ring, double[] stop) {}
        private Stage chase() {
            Loop loop = Loop.find(land, Math.max(a.length, b.length), Math.max(a.wide("run"), b.wide("run")) + .15, c.seed());
            if (loop == null) return null;
            List<Start> starts = new ArrayList<>();
            for (double u = 0; u < loop.length; u += 1.4) {
                double[] p = loop.at(u), q = loop.at(u + far);
                double h = headingOf(q[0] - p[0], q[1] - p[1]), cost = fits(land, b, "idle", p[0], p[1], h, false) + fits(land, a, "idle", q[0], q[1], h + Math.PI, false);
                if (cost < NO) starts.add(new Start(cost + (Math.hypot(p[0] - c.atB()[0], p[1] - c.atB()[1]) + Math.hypot(q[0] - c.atA()[0], q[1] - c.atA()[1])) * .15, u, p, q, h));
            }
            starts.sort(Comparator.comparingDouble(Start::cost));
            for (Start s : starts.subList(0, Math.min(8, starts.size()))) {
                double[] q = of(s.q[0], 0, s.q[1]), p = of(s.p[0], 0, s.p[1]);
                Ways ways = Ways.find(c, q, s.h + Math.PI, p, s.h, 2.4);
                End end = ways == null ? null : end(loop, s);
                if (end != null) return chase(loop, s, end, ways);
            }
            return null;
        }
        /** Where on the way round it is caught: about one round on, with room to come to a stand and to wrestle there. */
        private End end(Loop loop, Start s) {
            End best = null;
            for (double u = s.u + loop.length * .72; u < s.u + loop.length * 1.5; u += .7) {
                double[] p = loop.at(u + BRAKE), t = loop.at(u + need + SLIDE), f = heading(p[2] + Math.PI, 0);
                Ring w = ring(p[0], p[1], p[2]);
                if (w == null) continue;
                double cost = w.cost + fits(land, a, "idle", w.first[0] - f[0] * 2.6, w.first[2] - f[2] * 2.6, p[2] + Math.PI, false) + fits(land, a, "idle", t[0], t[1], t[2], false)
                        + fits(land, a, "idle", t[0], t[1], t[2] + Math.PI, false) + Math.abs(u - s.u - loop.length) * .08;
                if (cost < NO && (best == null || cost < best.cost)) best = new End(cost, u, w, p);
            }
            return best;
        }
        private Stage chase(Loop loop, Start s, End end, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            double a0 = s.u + far, a1 = end.u + need;
            return new Stage(land, A, B, () -> {
                ways.first(A);
                ready(A, end.ring.frame.m());
                invite(A, B);
                A.wag(.15, .4);
                A.tail(.3, .3);
                A.look(Aim.eyes(1), .5, .3);
                double d = wrap(loop.at(a0)[2] - A.heading());
                A.shift(0, 0, d, .3 + Math.abs(d) * .3);
                cue.off = true;
                double u = a0, v = 2;
                cue.along = u;
                while (u < a1) {
                    v = Math.min(FAST * lerp(1, .88, smooth((u - a0) / (a1 - a0))), v + 9.0 / HZ);
                    u += v / HZ;
                    cue.along = u;
                    A.dash(loop, u, v);
                }
                cue.nips = true;
                A.face("fear");
                A.gape(.35, .1);
                A.tail(.9, .12);
                A.lean(.13, 0, .4, -.15, .08, 0, 0);
                double caught = u, stop = a1 + SLIDE;
                while (stop - u > .03) {
                    v = Math.max(.5, Math.min(v, Math.sqrt(2 * 9 * (stop - u))));
                    u = Math.min(stop, u + v / HZ);
                    A.dash(loop, u, v);
                    if (u - caught > 1.6) A.upright(.16);
                }
                A.halts(.3);
                A.face("joy");
                A.gape(0, .3);
                A.look(Aim.eyes(1), .8, .3);
                A.pause(.15);
                // round to the other, and up to it from in front
                double[] to = end.ring.first, f = heading(end.stop[2] + Math.PI, 0), before = {to[0] - f[0] * 2.6, to[2] - f[2] * 2.6, end.stop[2] + Math.PI};
                A.shift(0, 0, wrap(headingOf(before[0] - A.x(), before[1] - A.z()) - A.heading()), 1.25);
                A.look(Aim.eyes(1), .45, .6);
                A.go(new double[]{to[0], to[2]}, end.stop[2] + Math.PI, 2.8, 6, 3, List.of(before));
                cue.met = true;
                friends(A, B);
            }, () -> {
                ways.second(B);
                ready(B, end.ring.frame.m());
                invited(B);
                B.until(() -> cue.off, 20);
                B.pause(.05);
                Aim tail = Aim.bone(0, "tail_" + (a.tails() - 1), 0, .10, ends - a.tail("run", a.tails() - 1)[2] - .05);
                B.look(tail, .7, .3);
                double u = s.u, v = 0;
                while (!cue.nips) {
                    double p = clamp((cue.along - a0) / (a1 - a0), 0, 1), hangs = Math.sin(Math.PI * Math.min(1, p * 1.25));
                    double gap = lerp(far, need, smooth(p)) + 2.4 * hangs * hangs, to = Math.max(u, cue.along - gap);
                    v = Math.min(12, v + clamp((to - u) * HZ - v, -14.0 / HZ, 13.0 / HZ));
                    u = Math.min(end.u, u + v / HZ);
                    if (p > .93 && !cue.bites) {
                        cue.bites = true;
                        B.tip(tail, B.toward(0, -.12), .2);
                        B.gape(.5, .12);
                    }
                    if (v > .1) B.dash(loop, u, v);
                    else B.pause(1.0 / HZ);
                }
                B.gape(.05, .06);
                double stop = end.u + BRAKE;
                while (stop - u > .03) {
                    v = Math.max(.4, Math.min(v, Math.sqrt(2 * 13 * (stop - u))));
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
                    B.lean(.15, .15 * k, -.34, 0, -.13, .05 * k, 0);
                    B.pause(.4);
                }
                B.upright(.25);
                B.look(Aim.eyes(0), .45, .6);
                B.until(() -> cue.met, 20);
                joins(B, A);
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
                double turn = p.h() + Math.PI, back = 3;
                double[] at = w.first;
                for (; back > 0; back -= .5) {
                    double[] q = w.frame.at(-lane, 0, -deep - back);
                    if (fits(land, a, "idle", q, turn) >= NO || !land.clear(new double[]{q[0], q[2]}, new double[]{w.first[0], w.first[2]}, 1.2, List.of())) continue;
                    at = q;
                    break;
                }
                Ways ways = Ways.find(c, at, turn, p.frame().middle(), p.h(), 2.4);
                if (ways == null) continue;
                Doer A = c.first("idle"), B = c.second();
                boolean up = back > .1;
                return new Stage(land, A, B, () -> {
                    ways.first(A);
                    ready(A, w.frame.m());
                    invite(A, B);
                    A.away(.5); // their heads are about to pass each other
                    cue.near = true;
                    if (up) A.go(new double[]{w.first[0], w.first[2]}, turn, 2.4);
                    cue.met = true;
                    friends(A, B);
                }, () -> {
                    ways.second(B);
                    ready(B, w.frame.m());
                    invited(B);
                    B.until(() -> cue.near, 20);
                    B.away(.5);
                    B.until(() -> cue.met, 20);
                    joins(B, A);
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
        private void invite(Doer A, Doer B) {
            A.look(Aim.eyes(1), 1, .35);
            A.wag(.25, .5);
            A.pause(.9);
            A.face("joy");
            A.wag(.8, .3, 9);
            A.tail(.55, .3);
            A.lean(.3, 0, -.30, .15, -.17, 0, 0);
            A.pause(.75);
            for (int k : new int[]{1, -1, 1}) {
                A.lean(.11, .22 * k, -.42, .1, -.20, .07 * k, 0);
                A.pause(.24);
            }
            A.lean(.14, 0, .05, -.1, .05, 0, 0);
            A.pause(.35);
            A.upright(.2);
            A.pause(.6);
        }
        private void invited(Doer B) {
            B.look(Aim.eyes(0), 1, .35);
            B.pause(1.3);
            B.tilt(.34, .25);
            B.pause(.7);
            B.tilt(0, .25);
            B.face("joy");
            B.wag(.6, .3, 8);
            B.lean(.16, 0, -.34, 0, -.11, 0, 0);
            B.pause(.4);
            B.lean(.14, 0, .05, 0, .03, 0, 0);
            B.pause(.25);
            B.upright(.2);
        }
        private void friends(Doer A, Doer B) {
            A.wag(.5, .4, 7);
            wrestle(A, B, true, false, true);
            A.face("tame");
            A.wag(.3, .6, 4);
            cheeks(A, B);
            A.pause(.2);
            double[] p = A.spot(-1.3, .2, 0);
            if (fits(land, a, "idle", p, A.heading()) >= NO) {
                A.pause(1);
                return;
            }
            A.over(-1.3, .2, 0, 1.2);
            A.look(Aim.eyes(1), .6, .5);
            A.play("shake_body", 0);
            A.away(.8);
            A.wag(0, .8);
        }
        private void joins(Doer B, Doer A) {
            B.wag(.5, .4, 6.4);
            wrestle(B, A, false, true, false);
            B.face("tame");
            B.wag(.3, .6, 4);
            cheeks(B, A);
            B.pause(.3);
            B.look(Aim.eyes(0), .6, .6);
            B.pause(2);
            B.away(.8);
            B.wag(0, .8);
        }
        /** Neck by neck, each on its own side of the line between them: one goes over the other's neck while that one is down, lifts off, and they change about. */
        private void wrestle(Doer d, Doer o, boolean... over) {
            double[] n = d.body.snout("idle");
            double f = -n[2], gap = o.n[Take.Y] - d.n[Take.Y], up = Math.max(0, gap), down = Math.min(0, gap);
            double big = Math.max(0, d.body.head("idle")[2] - n[2] - (o.body.neck("idle", 2)[2] - o.body.head("idle")[2]));
            double high = Math.max(n[1] * 1.12, Math.min(n[1] * 1.45, o.body.neck("idle", 2)[1] + o.body.over(2) + .45)) + up;
            double low = Math.min(.90, (deep + o.body.neck("idle", 1)[2] - .35) / f);
            boolean first = true;
            d.away(.3);
            for (boolean mine : over) {
                if (mine) {
                    if (first) d.pause(.4);
                    d.tip(Aim.at(d.spot(f * .92, .10, high)), d.toward(0, .10), .3);
                    d.lean(.3, .06, .08, .1, .06, 0, 0);
                    d.pause(.45);
                    d.touch(Part.CHIN, Aim.bone(o.which, "neck_2", 0, o.body.over(2) + .08 + big * .22, -big * .6), d.toward(.30, -.22 * Math.max(.2, 1 - big * .5)), 0, .38);
                    d.lean(.35, -.10, .10, -.22, -.03, .04, .05);
                    d.pause(.5);
                    for (int k : new int[]{1, -1}) {
                        d.lean(.2, -.10 - .12 * k, .02, -.24, -.06, .04, .05 * k);
                        d.pause(.32);
                    }
                    d.tip(Aim.at(d.spot(f * .90, .16, high)), d.toward(0, .05), .32);
                    d.lean(.3, .08, .05, .05, .04, 0, 0);
                    d.pause(.41);
                } else {
                    d.tip(Aim.at(d.spot(f * low, .22, n[1] * .42 + down)), d.toward(-.12, -.16), .34);
                    d.lean(.3, .05, -.24, .06, -.05, 0, -.03);
                    d.pause(first ? 1.35 : .95);
                    for (int k : new int[]{1, -1}) {
                        d.lean(.2, .05 + .14 * k, -.28, .02, -.05, 0, -.05 * k);
                        d.pause(.32);
                    }
                    d.lean(.3, .05, -.16, .05, -.02, 0, 0);
                    d.pause(.41);
                }
                first = false;
            }
        }
        /** Cheek to cheek, just touching, and a slow rub along it. */
        private void cheeks(Doer d, Doer o) {
            double[] mine = d.body.snout("idle"), its = o.body.snout("idle");
            double f = -mine[2], g = -its[2], y = (mine[1] + its[1] + o.n[Take.Y] - d.n[Take.Y]) / 2;
            double near = -Math.max(0, (lane - d.body.headWide() - o.body.headWide()) / 2) - d.body.headWide() * .95;
            d.upright(.5);
            d.release(.4);
            d.pause(.35);
            d.touch(Part.CHEEK, Aim.at(d.spot(deep * f / (f + g) * .97, near, y)), d.toward(.04, -.10), .10, .6);
            d.pause(1);
            for (double u : new double[]{.13, -.10, .06}) {
                d.touch(Part.CHEEK, Aim.at(d.spot(deep * f / (f + g) * .97 + u, near, y)), d.toward(.04, -.10 - u * .8), .10 + u * .4, .4);
                d.pause(.6);
            }
            d.pause(.5);
            d.release(.7);
            d.pause(.3);
        }
    }

    // ----

    private static final class Sleeping {
        /** Where the second lies by the first: the frame of that, where, how it faces, and how far back it is. */
        private record By(double cost, Frame frame, double[] at, double h, double back) {}
        private static final class Cues { boolean lies, there, down; }

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double x = Math.min(-Figure.beside(a, b, false) - .04, -Figure.beside(a, b, true) + .10);
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<By> by = by(land, a, b, p.frame(), x);
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 2);
                if (bed == null) continue;
                List<By> all = by(land, a, b, p.frame(), x);
                for (By o : all.subList(0, Math.min(3, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.at, o.h, rounds(a, "lie", p.x(), p.z(), p.h(), 3.3));
                    if (way != null) return side(c, p, bed, o, way, x);
                }
            }
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 14, 500, (px, pz, h) -> fits(land, a, "lie", px, pz, h, false))) {
                List<double[]> bed = toBed(c, p, 2);
                if (bed == null) continue;
                double h = p.h() + Math.PI;
                double[] at = p.frame().at(0, 0, a.snout("lie_chin")[2] + b.snout("lie_chin")[2] - .10);
                List<double[]> way = fits(land, b, "lie", at, h) >= NO ? null : c.way(b, c.atB(), at, h, rounds(a, "lie", p.x(), p.z(), p.h(), 3));
                if (way != null) return nose(c, p, bed, at, h, way);
            }
            return null;
        }
        private static List<By> by(Land land, Figure a, Figure b, Frame at, double x) {
            List<By> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) for (double back : new double[]{0, .9, -.8, 1.8}) {
                Frame f = at.side(m);
                double[] q = f.at(x, 0, -.2 + back);
                double h = f.heading(-.22), cost = fits(land, b, "lie", q[0], q[2], h, m < 0);
                if (cost < NO) cost += level(land, a, f.middle(), f.h(), b, q, h, 1, .7);
                if (cost < NO) out.add(new By(cost + Math.abs(back) * .8, f, q, h, back));
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }

        private static Stage side(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way, double x) {
            Frame f = o.frame.high(seat(c.land(), c.a(), bed.x(), bed.z(), bed.h(), 1)[0]);
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            boolean near = Math.abs(o.back) < 1;
            Cues cue = new Cues();
            B.flip = f.m() < 0;
            A.flip = B.flip && c.lies();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                A.look(Aim.eyes(1), .15, .5);
                cue.lies = true;
                A.pause(1);
                A.look(Aim.eyes(1), .95, .7);
                A.face("joy");
                A.wag(.14, .5);
                A.until(() -> cue.there, 40);
                if (near) A.tip(Aim.at(f.at(x * .5, 1.45, A.body.snout("lie")[2] * .82)), f.way(x * .5, -.25, -2.4), .5);
                A.pause(2.1);
                A.release(.6);
                A.face("tame");
                A.wag(0, .8);
                A.until(() -> cue.down, 6);
                A.pause(.1);
                A.away(.7);
                A.set("fall_asleep", .5);
                A.pause(A.seconds("fall_asleep") * .8);
                A.face("closed");
                A.set("sleep", .9);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.4);
                arrive(B, way, o.at, o.h, 1.6);
                B.side = f.m();
                cue.there = true;
                B.face("joy");
                if (near) B.touch(Part.CHEEK, Aim.part(0, Part.CHEEK, 1), f.way(x * .36, -.25, -2.4), 0, .5);
                else B.look(Aim.eyes(0), .9, .4);
                B.pause(1.1);
                B.nod(.1, .25);
                B.pause(.4);
                B.nod(0, .3);
                B.pause(.5);
                B.release(.6);
                B.pause(.4);
                B.down();
                cue.down = true;
                B.face("tame");
                B.look(Aim.eyes(0), .45, .5);
                B.pause(.6);
                B.nod(.30, .5);
                B.gape(.62, .45);
                B.face("closed");
                B.pause(1);
                B.gape(0, .3);
                B.nod(0, .5);
                B.face("tame");
                B.pause(.5);
                B.set("lie_chin", .9);
                B.away(.8);
                B.pause(.7);
                int last = A.body.breed.neck.length;
                if (near) B.touch(Part.CHIN, Aim.bone(0, "neck_" + last, 0, A.body.over(last) + .10, 0), f.way(.55, -.12, -.80), -.10, 1);
                B.pause(1.2);
                B.face("closed");
                B.set("sleep_chin", 1.2);
            });
        }
        private static Stage nose(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                cue.lies = true;
                A.look(Aim.eyes(1), .8, .7);
                A.face("joy");
                A.wag(.14, .5);
                A.until(() -> cue.there, 40);
                A.pause(1);
                A.face("tame");
                A.wag(0, .8);
                A.away(.6);
                A.set("lie_chin", 1);
                A.until(() -> cue.down, 8);
                A.face("closed");
                A.set("sleep_chin", 1.4);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.4);
                arrive(B, way, at, h, 1.6);
                cue.there = true;
                B.face("tame");
                B.pause(.4);
                B.down();
                B.away(.6);
                B.set("lie_chin", .9);
                B.pause(1);
                cue.down = true;
                B.face("closed");
                B.set("sleep_chin", 1.3);
            });
        }
    }

    // ----

    private static final class Consoling {
        /** Where the second asks and where it lies then, each a place and how it faces there. */
        private record By(double cost, Frame frame, double[] asks, double turns, double[] at, double h) {}
        private static final class Cues { boolean lies, nudged, laid; }
        private static final double SLOW = .8;

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "sad_lie", p -> {
                List<By> by = by(land, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 2);
                if (bed == null) continue;
                List<By> all = by(land, a, b, p.frame());
                for (By o : all.subList(0, Math.min(3, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.asks, o.turns, rounds(a, "sad_lie", p.x(), p.z(), p.h(), 3));
                    if (way != null) return by(c, p, bed, o, way);
                }
            }
            double off = Math.min(a.snout("sad_lie")[2], a.snout("lie_chin")[2]) - .08, least = 0;
            for (String move : List.of("idle", "lie", "lie_chin", "sleep_chin")) least = Math.min(least, b.snout(move)[2]);
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 14, 500, (px, pz, h) -> fits(land, a, "sad_lie", px, pz, h, false))) {
                List<double[]> bed = toBed(c, p, 2);
                if (bed == null) continue;
                double h = p.h() + Math.PI;
                double[] at = p.frame().at(0, 0, off + least);
                List<double[]> way = fits(land, b, "idle", at, h) + fits(land, b, "lie", at, h) >= NO ? null : c.way(b, c.atB(), at, h, rounds(a, "sad_lie", p.x(), p.z(), p.h(), 2.6));
                if (way != null) return front(c, p, bed, at, h, way);
            }
            return null;
        }
        /** How far back the middle of the second is from that of the first where it lies by its neck. */
        private static double back(Figure a, Figure b) {
            return -Math.max(-a.neck("sad_lie", 1)[2] - b.snout("lie")[2] * .82, -a.snout("lie_chin")[2] + .1 - b.neck("lie", 1)[2]);
        }
        /** First it stands before its cheek, and then it lies beside its neck, facing the other way. */
        private static List<By> by(Land land, Figure a, Figure b, Frame at) {
            double far = -b.snout("idle")[2], x = -(Math.max(lanes(a, b), a.headWide() + b.breast()) + .06), z = back(a, b);
            double[] head = a.head("sad_lie");
            double cx = head[0] - a.headWide() - .06, cz = (head[2] + a.snout("sad_lie")[2]) / 2;
            List<By> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) for (double t : new double[]{.68, .40, .95}) {
                Frame f = at.side(m);
                double[] q = f.at(cx - Math.sin(t) * far * .90, 0, cz - Math.cos(t) * far * .90), e = f.at(x, 0, z);
                double turns = f.heading(Math.sin(t), Math.cos(t)), h = f.heading(Math.PI + .05), cost = fits(land, b, "idle", q, turns) + fits(land, b, "lie", e, h);
                if (cost < NO) cost += level(land, a, f.middle(), f.h(), b, e, h, 1, .55);
                if (cost < NO) out.add(new By(cost + Math.abs(t - .68), f, q, turns, e, h));
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }
        private static void mourns(Cast c, Doer A, List<double[]> toBed, Spot bed) {
            A.face("sad");
            if (c.lies()) return;
            arrive(A, toBed, of(bed.x(), 0, bed.z()), bed.h(), A.body.pace("walk") * SLOW, 1.4);
            A.pause(.5);
            A.down(.7);
            A.set("sad_lie", 1);
            A.pause(1);
        }

        private static Stage by(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Frame f = o.frame;
            Figure a = c.a(), b = c.b();
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "sad_lie" : "idle"), B = c.second();
            // the joint of its neck that the other's chin comes to
            double chin = back(a, b) - b.snout("lie")[2] * .80;
            int joint = 1;
            for (int i = 2; i <= 4; i++) if (Math.abs(a.neck("lie_chin", i)[2] - chin) < Math.abs(a.neck("lie_chin", joint)[2] - chin)) joint = i;
            int rests = joint;
            B.flip = f.m() < 0;
            A.flip = B.flip && c.lies();
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.until(() -> cue.nudged, 50);
                A.pause(.45);
                A.look(Aim.eyes(1), .5, .8);
                A.nod(-.06, .6);
                A.pause(1.7);
                A.nod(0, .8);
                A.away(.9);
                A.set("lie_chin", 1.1);
                A.until(() -> cue.laid, 20);
                A.pause(.6);
                A.touch(Part.CHEEK, -1, Aim.bone(1, "neck_1", -b.neck1() * .95, -.05, 0), A.toward(.14, -.05), -.08, .8, 1.3);
                A.pause(1.6);
                A.lean(.9, 0, .06, 0, 0, 0, 0);
                A.pause(1.1);
                A.upright(.7);
                A.face("closed");
                A.set("sleep_chin", 1.6);
            }, () -> {
                double slow = b.pace("walk") * SLOW;
                B.face("sad");
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                arrive(B, way, o.asks, o.turns, slow, 1.4);
                B.side = f.m();
                B.pause(.4);
                cue.nudged = true;
                B.tip(Aim.part(0, Part.CHEEK, -1).up(f.way(-.08, .02, -.06)), B.toward(0, -.34), .6);
                B.pause(.9);
                B.nod(-.14, .22);
                B.pause(.35);
                B.nod(.04, .3);
                B.pause(.5);
                B.nod(-.10, .22);
                B.pause(.35);
                B.nod(0, .4);
                B.pause(.8);
                B.release(.7);
                B.look(Aim.eyes(0), .6, .5);
                B.pause(.8);
                B.look(Aim.eyes(0), .25, .6);
                B.go(new double[]{o.at[0], o.at[2]}, o.h, b.pace("walk") * .6, b.pace("walk") * .6 / .55, 1.4, List.of());
                B.away(.5);
                B.pause(.2);
                double falls = B.seconds("lie_down") / .7;
                B.set("lie_down", .4, .7);
                B.pause(falls * .6);
                B.face("tame");
                B.touch(Part.CHIN, Aim.bone(0, "neck_" + rests, -.05, a.over(rests) + .17, 0), B.toward(.30, -.14), -.06, 1.2);
                B.pause(falls * .4 - .15);
                B.set("lie", .5);
                cue.laid = true;
                B.pause(2);
                B.wag(.10, 1, 1.3);
                B.pause(3.2);
                B.face("calm");
                B.wag(0, 1.5);
            });
        }
        private static Stage front(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Frame f = bed.frame();
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "sad_lie" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                mourns(c, A, toBed, bed);
                cue.lies = true;
                A.until(() -> cue.nudged, 50);
                A.pause(.5);
                A.nod(-.10, .6);
                A.pause(1.7);
                A.nod(0, .8);
                A.set("lie_chin", 1.1);
                A.until(() -> cue.laid, 20);
                A.pause(1);
                A.face("closed");
                A.set("sleep_chin", 1.6);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                arrive(B, way, at, h, B.body.pace("walk") * SLOW, 1.4);
                cue.nudged = true;
                B.tip(Aim.part(0, Part.TIP, 1).up(f.way(0, .02, -.06)), B.toward(0, -.4), .6);
                B.pause(1);
                for (double k : new double[]{-.12, .04, -.08, 0}) {
                    B.nod(k, .28);
                    B.pause(.4);
                }
                B.release(.7);
                B.pause(.7);
                B.down(.7);
                B.away(.6);
                B.set("lie_chin", 1);
                cue.laid = true;
                B.pause(1.6);
                B.face("calm");
            });
        }
    }

    // ----

    private static final class Asking {
        private record By(double cost, Frame frame, double[] at, double h) {}
        private static final class Cues { boolean cared, pushed, two; }

        /** The owner stands where they stand: it is up to the two to come to them. {@code h} of the frame is how the first faces them. */
        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double[] you = c.owner();
            if (you == null || land.room(you[0], you[1]) < .8) return null;
            double far = -a.snout("idle")[2] + .62, reach = -b.snout("idle")[2] + .60, straight = headingOf(you[0] - c.atA()[0], you[1] - c.atA()[1]), y = land.at(you[0], you[1]);
            List<Spot> first = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * TAU / 16, h = straight + turn;
                double[] p = frame(you[0], you[1], h).at(0, 0, far);
                double cost = fits(land, a, "idle", p, h);
                if (cost < NO) first.add(new Spot(cost + Math.abs(turn) * 1.5, you[0], you[1], h));
            }
            first.sort(Comparator.comparingDouble(Spot::cost));
            for (Spot s : first) {
                double[] me = s.frame().at(0, 0, far);
                List<double[]> to = c.way(a, c.atA(), me, s.h(), rounds(b, c.atB()[0], c.atB()[1], c.atB()[2], 2.4));
                if (to == null) continue;
                List<Land.Round> shun = rounds(a, me[0], me[2], s.h(), 2.6);
                List<By> all = new ArrayList<>();
                for (int m : new int[]{1, -1}) for (double t : new double[]{0, .22, -.2}) {
                    Frame f = new Frame(you[0], y, you[1], s.h(), m);
                    double[] q = f.at(-(reach + .25) * Math.cos(t), 0, -.10 - (reach + .25) * Math.sin(t)), w = f.at(.75, 0, far + .55);
                    double h = f.heading(Math.cos(t), Math.sin(t)), cost = fits(land, b, "idle", q, h) + fits(land, a, "idle", w, f.heading(-.16));
                    if (cost < NO) all.add(new By(cost + Math.abs(t) * 2, f, q, h));
                }
                all.sort(Comparator.comparingDouble(By::cost));
                for (By o : all) {
                    List<double[]> way = c.way(b, c.atB(), o.at, o.h, shun);
                    if (way != null) return shoves(c, o, me, to, way);
                }
                Frame f = new Frame(you[0], y, you[1], s.h(), 1);
                for (double t : new double[]{0, .45, -.45, .9, -.9}) {
                    double[] u = f.way(Math.sin(t), 0, Math.cos(t)), q = of(you[0] - u[0] * (reach + .1), 0, you[1] - u[2] * (reach + .1));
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
            A.tip(Aim.at(f.at(-.30, 1.22, .78)), f.way(0, -.42, -1), .6);
            A.wag(.22, .4, 3.4);
        }
        private static void rubs(Doer B, int times) {
            for (int i = 0; i < times; i++) {
                B.nod(-.12, .3);
                B.pause(.6);
                B.nod(.03, .3);
                B.pause(.55);
            }
            B.nod(0, .4);
        }

        private static Stage shoves(Cast c, By o, double[] me, List<double[]> to, List<double[]> way) {
            Frame f = o.frame;
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.pushed, 40);
                // its head is shoved off the hand
                A.face("fear");
                A.release(.35);
                A.lean(.3, .16, 0, .22, 0, -.06, -.05);
                A.pause(.25);
                A.over(-.55, .75, -.16, .95, true);
                A.upright(.4);
                A.look(Aim.eyes(1), .8, .3);
                A.face("anger");
                A.pause(.5);
                A.set("snort_ground", .35);
                A.pause(A.seconds("snort_ground") * .9);
                A.set("idle", .5);
                A.look(Aim.at(f.at(9, 1.4, -3)), .6, .6);
                A.face("calm");
                A.pause(2.4);
                // and it comes back, from the other side
                A.look(Aim.at(f.at(.3, 1.3, .3)), .8, .6);
                A.pause(.7);
                A.over(.62, -.15, .26, 1.1);
                cue.two = true;
                A.face("joy");
                A.tip(Aim.at(f.at(.36, 1.18, .98)), f.way(-.10, -.42, -1), .6);
                A.wag(.2, .5);
                A.pause(2.2);
                rubs(A, 2);
                A.release(.8);
                A.wag(0, .8);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .7, .4);
                B.until(() -> cue.cared, 40);
                B.pause(1);
                B.play("greet_call", .2);
                B.pause(.2);
                B.look(Aim.at(f.at(0, 1.4, 0)), .8, .5);
                B.pause(.7);
                B.tilt(.22, .4);
                B.pause(.8);
                B.tilt(0, .4);
                arrive(B, way, o.at, o.h, 2);
                B.side = f.m();
                B.face("calm");
                B.touch(Part.CHEEK, 1, Aim.part(0, Part.CHEEK, -1), B.toward(-.25, -.10), 0, 1, .4);
                B.pause(.4);
                cue.pushed = true;
                B.lean(.3, .10, -.10, -.35, -.03, 0, -.05);
                B.touch(Part.TIP, Aim.at(f.at(-.10, 1.25, .84)), f.way(1, -.20, .40), .1, .4);
                B.pause(1.2);
                B.upright(.5);
                B.tip(Aim.at(f.at(-.90, 1.18, .02)), B.toward(0, -.42), .5);
                B.pause(.7);
                B.face("joy");
                B.wag(.7, .4, 7);
                rubs(B, 4);
                B.wag(.3, .6, 4);
                B.until(() -> cue.two, 20);
                B.pause(2.5);
                B.release(.8);
                B.wag(0, .8);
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
                A.wag(0, .5);
                A.pause(3.2);
                A.face("joy");
                A.tip(Aim.at(f.at(0, 1.18, .86)), f.way(0, -.42, -1), .6);
                A.pause(3);
                A.release(.8);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .7, .4);
                B.until(() -> cue.cared, 40);
                B.pause(1);
                B.play("greet_call", .2);
                B.pause(.8);
                arrive(B, way, at, h, 2);
                B.tip(Aim.at(f.x() - u[0] * .42, f.y() + 1.18, f.z() - u[2] * .42), B.toward(0, -.3), .5);
                B.pause(1);
                cue.pushed = true;
                B.face("joy");
                B.tip(Aim.at(f.x() - u[0] * .86, f.y() + 1.18, f.z() - u[2] * .86), B.toward(0, -.42), .5);
                B.wag(.7, .4, 6);
                rubs(B, 3);
                B.pause(2);
                B.release(.8);
                B.wag(0, .8);
            });
        }
    }
}
