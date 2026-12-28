package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Manner.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Stage.HZ;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The four of them as two do them that are not of one kind: each speaks as its own do, and the other makes something of it. */
final class MixedScenes {
    private MixedScenes() {}

    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case PLAY -> of(c.a()) == KRANDAL || of(c.b()) == KRANDAL ? Teasing.plan(c) : Racing.plan(c);
            case SLEEP -> Sleeping.plan(c);
            case CONSOLE -> Consoling.plan(c);
            case ASK -> Asking.plan(c);
            case COURT -> null;
            case NEST, TAIL, GROOM, LESSON -> null;
            default -> Meetings.plan(scene, c);
        };
    }

    // ---- what they do in more than one of them

    private static double nose(Figure a, String move) { return -a.snout(move)[2]; }
    private static double nose(Figure a) { return nose(a, "idle"); }
    private static List<Land.Round> about(Figure a, String move, double[] at, double h) { return rounds(a, move, at[0], at[2], h, room(a)); }
    private static double[] flat(double[] at) { return of(at[0], 0, at[1]); }
    /** Foot by foot to a place, and turned to face so. */
    private static void steps(Doer d, double[] to, double h, double seconds) {
        double[] f = heading(d.heading(), 0);
        double x = to[0] - d.x(), z = to[2] - d.z();
        d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], wrap(h - d.heading()), seconds);
    }
    /** Along a way without dawdling: the further it is the brisker it goes, up to {@code most} times its walk. */
    private static void comes(Doer d, List<double[]> way, double[] to, double h, double least, double most, double brakes) {
        double walk = d.body.pace("walk"), far = Place.length(way) + (way.size() > 1 ? 0 : Math.hypot(to[0] - d.x(), to[2] - d.z()));
        arrive(d, way, to, h, clamp(far / 6.5, walk * least, walk * most), brakes);
    }
    /** How long it takes over so many steps aside and so much of a turn. */
    private static double slow(Doer d, double[] to, double h) { return .5 + Math.hypot(to[0] - d.x(), to[2] - d.z()) / Math.max(1, d.body.scale) * .32 + Math.abs(wrap(h - d.heading())) * .55; }
    /** Where it is with the end of its snout at a place, coming to it that way. */
    private static double[] behind(double[] tip, double[] way, double far) { return of(tip[0] - way[0] * far, 0, tip[2] - way[2] * far); }

    /** Whether all of two bodies keep clear of each other from above, but for {@code snout} blocks of the second from the end of its snout back. */
    private static boolean clear(Figure a, String move, Frame f, Figure b, String other, double[] at, double h, double snout, double least) {
        double s = Math.sin(h), c = Math.cos(h), end = b.snout(other)[2] + snout;
        double[][] own = a.print(move);
        for (double[] p : b.print(other)) {
            if (p[1] < end) continue;
            double[] q = turned(-f.h(), of(at[0] + c * p[0] + s * p[1] - f.x(), 0, at[2] - s * p[0] + c * p[1] - f.z()));
            for (double[] o : own) if (Math.abs(o[0] - q[0]) < least && Math.abs(o[1] - q[2]) < least) return false;
        }
        return true;
    }

    // ---- two that are quick

    private static final class Racing {
        private static final class Cues {
            int there, met, hops;
            boolean off, nips, bites;
            double along;
        }
        private final Cast c;
        private final Land land;
        private final Figure a, b;
        /** From the middle of the one to that of the other snout to snout; how far the end of the first is behind its middle in a run; and how far behind it the second is to nip there, and to begin with. */
        private final double deep, ends, need, far, brake, slide, fast;
        private final Cues cue = new Cues();

        private Racing(Cast c) {
            this.c = c;
            land = c.land();
            a = c.a();
            b = c.b();
            deep = nose(a) + nose(b) + .4;
            ends = back(a, "run");
            need = ends + nose(b, "run") - (of(a) == HYDE ? .6 : .1);
            far = Math.max(deep + 1.4, nose(b) + back(a, "idle") + .5);
            brake = of(b) == HYDE ? 1.9 : 2.6;
            slide = of(a) == HYDE ? 3.4 : 4.6;
            fast = 9;
        }
        private static double back(Figure a, String move) {
            double most = 0;
            for (double[] p : a.print(move)) most = Math.max(most, p[1]);
            return most;
        }
        static Stage plan(Cast c) {
            Racing r = new Racing(c);
            Stage run = r.race();
            return run != null ? run : r.dares();
        }
        /** What it costs them to stand snout to snout, the second at a place, with room to hop aside. */
        private double ring(double x, double z, double h) {
            Frame f = frame(x, z, h);
            double cost = 0;
            for (double side : new double[]{0, .8, -.8}) {
                double[] p = f.at(side, 0, 0), q = f.at(side, 0, -deep);
                cost += fits(land, b, "idle", p, h) + fits(land, a, "idle", q, h + Math.PI);
                if (cost >= NO) return NO;
            }
            double high = Math.abs(seat(land, b, x, z, h, 0)[0] - seat(land, a, f.at(0, 0, -deep)[0], f.at(0, 0, -deep)[2], h + Math.PI, 0)[0]);
            return high > .9 ? NO : cost + high * 2;
        }

        private record Start(double cost, double u, double[] p, double[] q, double h) {}
        private record End(double cost, double u, Frame at, double[] first) {}
        private Stage race() {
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
                Ways ways = Ways.find(c, flat(s.q), s.h + Math.PI, flat(s.p), s.h, Math.max(room(a), room(b)));
                End end = ways == null ? null : end(loop, s);
                if (end != null) return race(loop, s, end, ways);
            }
            return null;
        }
        private End end(Loop loop, Start s) {
            End best = null;
            for (double u = s.u + loop.length * .72; u < s.u + loop.length * 1.6; u += .7) {
                double[] p = loop.at(u + brake), t = loop.at(u + need + slide);
                double cost = ring(p[0], p[1], p[2]);
                if (cost >= NO) continue;
                Frame f = frame(p[0], p[1], p[2]);
                double[] q = f.at(0, 0, -deep), r = f.at(0, 0, -deep - 2);
                cost += fits(land, a, "idle", r, p[2] + Math.PI) + fits(land, a, "idle", t[0], t[1], t[2], false) + fits(land, a, "idle", t[0], t[1], t[2] + Math.PI, false) + Math.abs(u - s.u - loop.length * 1.05) * .08;
                if (cost < NO && (best == null || cost < best.cost)) best = new End(cost, u, f, q);
            }
            return best;
        }
        private Stage race(Loop loop, Start s, End end, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            double a0 = s.u + far, a1 = end.u + need, h = end.at.h();
            return new Stage(land, A, B, () -> {
                ways.first(A);
                ready(A);
                of(a).invites(A);
                A.look(Aim.eyes(1), .5, .3);
                double d = wrap(loop.at(a0)[2] - A.heading());
                A.shift(0, 0, d, .3 + Math.abs(d) * .3);
                cue.off = true;
                double u = a0, v = 2;
                cue.along = u;
                while (u < a1) {
                    v = Math.min(fast * lerp(1, .88, smooth((u - a0) / (a1 - a0))), v + 9.0 / HZ);
                    u += v / HZ;
                    cue.along = u;
                    A.dash(loop, u, v);
                }
                cue.nips = true;
                A.face("fear");
                A.gape(.3, .1);
                A.lean(.13, 0, .15, -.12, .07, 0, 0);
                double stop = a1 + slide;
                boolean low = false;
                while (stop - u > .03) {
                    v = Math.max(.5, Math.min(v, Math.sqrt(2 * 10 * (stop - u))));
                    u = Math.min(stop, u + v / HZ);
                    A.dash(loop, u, v);
                    if (low || u - a1 < 1.3) continue;
                    low = true;
                    A.upright(.2);
                }
                A.halts(.3);
                A.face("joy");
                A.gape(0, .3);
                A.look(Aim.eyes(1), .8, .3);
                A.pause(.15);
                double[] f = heading(h + Math.PI, 0), before = {end.first[0] - f[0] * 2, end.first[2] - f[2] * 2, h + Math.PI};
                A.shift(0, 0, wrap(headingOf(before[0] - A.x(), before[1] - A.z()) - A.heading()), 1.1);
                A.look(Aim.eyes(1), .6, .6);
                A.go(new double[]{end.first[0], end.first[2]}, h + Math.PI, 2.8, 6, 3, List.of(before));
                dances(A);
            }, () -> {
                ways.second(B);
                ready(B);
                asked(B);
                B.until(() -> cue.off, 20);
                B.pause(.05);
                B.face(of(b) == HYDE ? "keen" : "joy");
                Aim tail = Aim.bone(0, "tail_" + (a.tails() - 1), 0, .10, ends - a.tail("run", a.tails() - 1)[2] - .05);
                B.look(tail, .7, .3);
                double u = s.u, v = 0;
                while (!cue.nips) {
                    double p = clamp((cue.along - a0) / (a1 - a0), 0, 1), hangs = Math.sin(Math.PI * Math.min(1, p * 1.25));
                    double gap = lerp(far, need, smooth(p)) + 2 * hangs * hangs, to = Math.max(u, cue.along - gap);
                    v = Math.min(12.5, v + clamp((to - u) * HZ - v, -15.0 / HZ, 14.0 / HZ));
                    u = Math.min(end.u, u + v / HZ);
                    if (p > .94 && !cue.bites) {
                        cue.bites = true;
                        B.tip(tail, B.toward(0, -.12), .2);
                        B.gape(.45, .1);
                    }
                    if (v > .1) B.dash(loop, u, v);
                    else B.pause(1.0 / HZ);
                }
                B.gape(.05, .06);
                double stop = end.u + brake;
                while (stop - u > .03) {
                    v = Math.max(.4, Math.min(v, Math.sqrt(2 * 15 * (stop - u))));
                    u = Math.min(stop, u + v / HZ);
                    B.dash(loop, u, v);
                }
                B.halts(.35);
                B.release(.3);
                B.gape(0, .3);
                B.look(Aim.eyes(0), .7, .3);
                double d = wrap(h - B.heading());
                if (Math.abs(d) > .01) B.shift(0, 0, d, .4);
                B.lean(.15, 0, -.16, 0, -.06, 0, 0);
                B.pause(.4);
                B.upright(.25);
                dances(B);
            });
        }

        /** With no room to run. */
        private Stage dares() {
            double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
            for (Spot p : some(seek(x, z, c.seed(), 14, 360, this::ring), 10)) {
                double[] at = p.frame().at(0, 0, -deep);
                Ways ways = Ways.find(c, at, p.h() + Math.PI, p.frame().middle(), p.h(), Math.max(room(a), room(b)));
                if (ways == null) continue;
                Doer A = c.first("idle"), B = c.second();
                return new Stage(land, A, B, () -> {
                    ways.first(A);
                    ready(A);
                    of(a).invites(A);
                    dances(A);
                }, () -> {
                    ways.second(B);
                    ready(B);
                    asked(B);
                    dances(B);
                });
            }
            return null;
        }

        private void ready(Doer d) {
            cue.there++;
            d.look(Aim.eyes(1 - d.which), 1, .35);
            d.until(() -> cue.there > 1, 40);
            d.pause(d.which == 0 ? .8 : 0);
        }
        /** It has never seen that before, and still. */
        private void asked(Doer B) {
            B.pause(1.7);
            B.tilt(.32, .25);
            B.pause(.8);
            B.tilt(-.18, .3);
            B.pause(.5);
            B.tilt(0, .25);
            B.face("joy");
            B.wag(of(b) == HYDE ? .12 : .5, .3, 7);
        }
        /** Snout to snout: what the one does the other does too, and then they touch. */
        private void dances(Doer d) {
            boolean leads = d.which == 0;
            Doer o = leads ? d.stage.b : d.stage.a;
            cue.met++;
            d.look(Aim.eyes(o.which), .8, .3);
            d.until(() -> cue.met > 1, 30);
            if (leads) d.pause(.2);
            of(d.body).invites(d);
            cue.hops++;
            d.until(() -> cue.hops > 1, 8);
            double[] by = {.75, -1.5, 1.5};
            for (int i = 0; i < 3; i++) {
                int k = i % 2 == 0 ? 1 : -1;
                if (!leads) d.pause(.12);
                d.lean(.12, 0, -.12, 0, -.04, 0, .06 * k * (leads ? 1 : -1));
                d.shift(0, by[i] * (leads ? 1 : -1), 0, i == 0 ? .34 : .46);
                d.upright(.15);
                d.pause(leads ? .34 : .22);
            }
            // back to the middle
            d.shift(0, -.75 * (leads ? 1 : -1), 0, .6);
            cue.met++;
            d.until(() -> cue.met > 3, 6);
            d.face("tame");
            double[] mine = d.body.snout("idle"), its = o.body.snout("idle"), f = heading(d.heading(), 0);
            double y = (mine[1] + d.n[Take.Y] + its[1] + o.n[Take.Y]) / 2, up = clamp(y - mine[1] - d.n[Take.Y], -.6, .6);
            d.lean(.6, 0, clamp(up * .3, -.15, .1), -.12, 0, 0, 0);
            d.tip(Aim.at(d.x() + f[0] * (nose(d.body) + .17), y, d.z() + f[2] * (nose(d.body) + .17)), d.toward(0, clamp(up * .25, -.2, .2)), .7);
            d.pause(1.1);
            d.nod(.06, .4);
            d.pause(.5);
            d.nod(-.04, .4);
            d.pause(.5);
            d.nod(0, .3);
            d.release(.7);
            d.upright(.6);
            d.wag(.2, .5, 4);
            d.pause(leads ? .7 : 1.6);
            if (leads) {
                d.over(-1, 0, 0, .9);
                of(d.body).shakes(d);
            }
            d.wag(0, .8);
            d.away(.7);
            d.pause(leads ? .4 : 2);
        }
    }
    private static List<Spot> some(List<Spot> all, int most) { return all.subList(0, Math.min(most, all.size())); }

    // ---- one that is quick and one that is not

    private static final class Teasing {
        private static final class Cues { boolean lies, nipped, near, snapped, again; }
        /** Where the slow one lies; where the quick one is at its tail; and where before its snout. {@code tail} is null where there is no room to come to that. */
        private record Den(double cost, Frame log, double[] tail, double turns, double[] front, double h) {}
        private static final double LEAPS = 2.3;
        private final Cast c;
        private final Land land;
        private final Figure log, quick;
        private final double[] atLog, atQuick;
        private final int is;
        private final Cues cue = new Cues();

        private Teasing(Cast c) {
            this.c = c;
            land = c.land();
            boolean first = of(c.a()) == KRANDAL;
            log = first ? c.a() : c.b();
            quick = first ? c.b() : c.a();
            atLog = first ? c.atA() : c.atB();
            atQuick = first ? c.atB() : c.atA();
            is = first ? 0 : 1;
        }
        static Stage plan(Cast c) {
            Teasing t = new Teasing(c);
            for (boolean all : new boolean[]{true, false}) {
                Stage s = t.find(all);
                if (s != null) return s;
            }
            return null;
        }
        private Stage find(boolean tails) {
            List<Den> all = new ArrayList<>();
            for (Spot s : seek(atLog[0], atLog[1], c.seed(), 14, 420, (x, z, h) -> fits(land, log, "lie", x, z, h, false))) for (int m : new int[]{1, -1}) {
                Frame f = s.frame().side(m);
                double[] front = null, tail = null;
                double h = 0, turns = 0, cost = s.cost() + Math.abs(wrap(s.h() - atLog[2])) * .4;
                for (double t : new double[]{.3, .12, .5, 0}) {
                    double[] u = f.way(-Math.sin(t), 0, Math.cos(t)), at = behind(f.at(Math.sin(t) * 1.15, 0, -nose(log, "lie") - 1.15), u, nose(quick)), off = behind(at, u, LEAPS);
                    h = headingOf(u[0], u[2]);
                    double here = fits(land, quick, "idle", at, h) + fits(land, quick, "idle", off, h);
                    if (here >= NO) continue;
                    cost += here;
                    front = at;
                    break;
                }
                if (front == null) continue;
                if (tails) {
                    double[] end = log.tail("lie", log.tails());
                    for (double t : new double[]{.2, .5, -.1}) {
                        double[] u = f.way(-Math.cos(t), 0, -Math.sin(t)), at = behind(f.at(end[0] * m + .5, 0, end[2]), u, nose(quick)), off = behind(at, u, 1.8);
                        turns = headingOf(u[0], u[2]);
                        double here = fits(land, quick, "idle", at, turns) + fits(land, quick, "idle", off, turns);
                        if (here >= NO || !clear(log, "lie", f, quick, "idle", at, turns, .6, .5)) continue;
                        cost += here;
                        tail = at;
                        break;
                    }
                    if (tail == null) continue;
                    cost += Math.hypot(tail[0] - atQuick[0], tail[2] - atQuick[1]) * .12;
                }
                all.add(new Den(cost, f, tail, turns, front, h));
            }
            all.sort(Comparator.comparingDouble(Den::cost));
            for (Den d : all.subList(0, Math.min(14, all.size()))) {
                List<double[]> bed = c.way(log, atLog, d.log.middle(), d.log.h(), about(quick, "idle", flat(atQuick), atQuick[2]));
                if (bed == null) continue;
                List<Land.Round> shun = about(log, "lie", d.log.middle(), d.log.h());
                double[] f = d.tail == null ? null : heading(d.turns, 0), off = f == null ? null : new double[]{d.tail[0] - f[0] * 1.8, d.tail[2] - f[2] * 1.8, d.turns};
                List<double[]> to = f == null ? null : c.way(quick, atQuick, d.tail, d.turns, shun);
                if (f != null && to == null) continue;
                List<double[]> round = c.way(quick, off == null ? atQuick : off, d.front, d.h, shun);
                if (round != null) return teases(d, bed, to, round);
            }
            return null;
        }
        private Stage teases(Den d, List<double[]> bed, List<double[]> to, List<double[]> round) {
            Doer A = c.first("idle"), B = c.second();
            Runnable slow = () -> log(is == 0 ? A : B, d, bed, to != null), fast = () -> quick(is == 0 ? B : A, d, to, round);
            return new Stage(land, A, B, is == 0 ? slow : fast, is == 0 ? fast : slow);
        }
        private void log(Doer K, Den d, List<double[]> bed, boolean tails) {
            int it = 1 - is;
            double k = log.scale;
            K.look(Aim.eyes(it), .6, .5);
            K.pause(.7);
            comes(K, bed, d.log.middle(), d.log.h(), 1, 2.2, 1.7);
            K.away(.5);
            K.down(.9);
            K.face("closed");
            K.pause(.4);
            cue.lies = true;
            if (tails) {
                K.still = true;
                K.until(() -> cue.nipped, 60);
                K.pause(.12);
                K.still = false;
                K.tail(.7, .14);
                K.pause(.24);
                K.tail(-.1, .1);
                K.cue(Cue.THUD, .1);
                K.pause(.3);
                K.tail(0, .4);
                K.face(d.log.m() > 0 ? "one_left" : "one_right");
                K.pause(1.6);
                K.face("closed");
            }
            K.until(() -> cue.near, 60);
            K.pause(.9);
            K.face("keen");
            K.lean(.3, 0, 0, .16 * k, 0, 0, 0);
            K.pause(.35);
            K.gape(.80, .13);
            K.nod(.10, .13);
            K.lean(.16, 0, .06 * k, -.46 * k, .02, 0, 0);
            cue.snapped = true;
            K.pause(.26);
            K.gape(0, .06);
            K.nod(-.03, .1);
            K.cue(Cue.CLACK, .1);
            K.cue(Cue.THUD, .1);
            K.pause(.5);
            K.lean(.8, 0, 0, 0, 0, 0, 0);
            K.face("joy");
            K.look(Aim.eyes(it), .5, .5);
            K.pause(.8);
            claps(K, .4);
            claps(K, .3);
            K.nod(0, .3);
            rattles(K, 1.8);
            K.until(() -> cue.again, 20);
            K.away(.5);
            K.face("calm");
            K.nod(.05, .5);
            K.pause(.7);
            K.nod(0, .6);
            K.pause(1);
            K.face("closed");
            breathes(K);
            K.pause(1.4);
        }
        private void quick(Doer Q, Den d, List<double[]> to, List<double[]> round) {
            double pace = quick.pace("walk");
            Q.look(Aim.eyes(is), .7, .4);
            Q.until(() -> cue.lies, 60);
            Q.pause(.5);
            Q.tilt(.25, .3);
            Q.pause(.6);
            Q.tilt(0, .3);
            if (to != null) {
                Q.face(of(quick) == HYDE ? "keen" : "joy");
                Q.lean(.6, 0, -.16, 0, -.03, 0, 0);
                comes(Q, to, d.tail, d.turns, .8, 2.1, 1.3);
                Aim tail = Aim.bone(is, "tail_" + log.tails(), 0, .15, .2);
                Q.pause(.3);
                Q.tip(tail, Q.toward(0, -.25), .45);
                Q.gape(.34, .3);
                Q.pause(.5);
                Q.gape(.04, .07);
                Q.pause(.1);
                cue.nipped = true;
                Q.release(.2);
                Q.gape(0, .2);
                Q.lean(.12, 0, -.05, .15, .05, 0, 0);
                Q.over(-1.8, 0, 0, .5, true);
                Q.upright(.3);
                Q.look(Aim.eyes(is), .9, .25);
                Q.pause(1.7);
                Q.tilt(.28, .3);
                Q.pause(.7);
                Q.tilt(0, .3);
            }
            Q.lean(.6, 0, -.12, 0, 0, 0, 0);
            comes(Q, round, d.front, d.h, .9, 2.1, 1.4);
            Q.away(.3);
            Q.lean(.7, 0, -.22, -.10, -.08, 0, 0);
            Q.tip(Aim.part(is, Part.TIP, 1).up(of(0, .25, 0)), Q.toward(0, -.3), .7);
            cue.near = true;
            Q.until(() -> cue.snapped, 8);
            // it was ready for that all along
            Q.face("fear");
            Q.release(.16);
            Q.lean(.12, 0, 0, .25, .10, 0, 0);
            Q.nod(.2, .15);
            Q.over(-LEAPS, 0, 0, .46, true);
            Q.nod(0, .3);
            Q.upright(.3);
            Q.look(Aim.eyes(is), .9, .3);
            Q.pause(.6);
            of(quick).invites(Q);
            Q.pause(1.4);
            double[] u = heading(d.h, 0);
            double on = 1.15 - .30;
            Q.go(new double[]{d.front[0] + u[0] * on, d.front[2] + u[2] * on}, d.h, pace * .9);
            Q.lean(.7, 0, -.16, 0, -.07, 0, 0);
            Q.away(.4);
            Q.tip(Aim.part(is, Part.TIP, 1).up(of(-u[0] * .10, .12, -u[2] * .10)), Q.toward(0, -.35), .8);
            Q.face("tame");
            Q.pause(1);
            cue.again = true;
            Q.nod(-.06, .4);
            Q.pause(.5);
            Q.nod(.03, .4);
            Q.pause(.5);
            Q.nod(0, .3);
            Q.release(.7);
            Q.upright(.6);
            Q.pause(.5);
            Q.over(-1.1, 0, 0, .9);
            of(quick).shakes(Q);
            Q.away(.6);
            Q.pause(.6);
        }
    }

    // ----

    private static final class Sleeping {
        private static final class Cues { boolean lies, there, down, near, laid; }
        /** Where the second stands beside the first, and where it lies then, against it. {@code rests}: where the head of one goes, on the other or against it, in the frame of the first; {@code way}: how that lies there. */
        private record By(double cost, Frame frame, double[] stands, double[] at, double h, double x, double back) {}
        /** Something to lay a head on: by the first or by the second, a place in the frame of the first and how the head points. */
        private record Pillow(double[] at, double[] way, Part part) {}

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
                for (By o : all.subList(0, Math.min(6, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.stands, o.h, about(a, "lie", p.frame().middle(), p.h()));
                    if (way != null) return side(c, p, bed, o, way);
                }
            }
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 15, 400, (px, pz, h) -> fits(land, a, "lie", px, pz, h, false))) for (double t : new double[]{Math.PI, 2.5, -2.5, 2, -2}) {
                double h = p.h() + t;
                double[] u = heading(h, 0), at = behind(p.frame().at(Math.sin(t) * .4, 0, -nose(a, "lie") - .3), u, nose(b, "lie"));
                if (fits(land, b, "lie", at, h) + fits(land, b, "idle", at, h) >= NO || !clear(a, "lie", p.frame(), b, "lie", at, h, .5, .6)) continue;
                List<double[]> bed = toBed(c, p, room(b)), way = bed == null ? null : c.way(b, c.atB(), at, h, about(a, "lie", p.frame().middle(), p.h()));
                if (way != null) return facing(c, p, bed, at, h, way);
            }
            return null;
        }
        /** How far back the second is so that its breast comes to the first one's belly, or the other way round where it is the longer one. */
        private static List<By> by(Land land, Figure a, Figure b, Frame at) {
            List<By> out = new ArrayList<>();
            double even = b.length < a.length ? (a.fore() + a.aft()) * .5 - b.fore() * .4 : (a.fore() + a.aft()) * .5 - (b.fore() + b.aft()) * .5;
            for (double turn : new double[]{-.10, 0, -.22}) for (double by : new double[]{0, .8, -.8, 1.6, -1.6}) {
                double back = even + by, x = Figure.beside(a, "lie", b, "lie", turn, back, true) - .05;
                if (x > -1) continue;
                for (int m : new int[]{1, -1}) {
                    Frame f = at.side(m);
                    double[] q = f.at(x, 0, back), s = f.at(x - 1.3, 0, back + .3);
                    double h = f.heading(turn), cost = fits(land, b, "lie", q[0], q[2], h, m < 0) + fits(land, b, "idle", s, h);
                    if (cost < NO) cost += level(land, a, f.middle(), f.h(), b, q, h, 1, .7 * Math.max(1, Math.min(a.scale, b.scale)));
                    if (cost < NO) out.add(new By(cost + Math.abs(by) * .4 + Math.abs(turn + .1), f, s, q, h, x, back));
                }
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }

        /**
         * The one with a neck lays it over the other; one with a short one leans its head on the other's side. {@code own}: whose head, and where that one is in the frame of
         * the first; {@code on}: the other. Null when there is nothing within its reach.
         */
        private static Pillow pillow(Figure own, double ox, double oz, double turn, Figure on, double px, double pz, double tilt, double up) {
            Manner is = of(own);
            if (is == KRANDAL) return null;
            double[] root = turned(turn, own.neck("lie", 1)), head = turned(turn, own.chin("lie"));
            double rx = root[0] + ox, rz = root[2] + oz, long_ = Math.hypot(own.chin("lie")[2] - own.neck("lie", 1)[2], own.chin("lie")[1] - own.neck("lie", 1)[1]);
            double[] f = heading(turn, 0);
            Pillow best = null;
            double least = 1e9;
            double[][] skin = outline(on, px, pz, tilt);
            for (double[] p : skin) {
                double y = p[1] + up, dx = p[0] - rx, dz = p[2] - rz, far = Math.hypot(dx, dz), rise = y - root[1];
                double goes = Math.acos(clamp((dx * f[0] + dz * f[2]) / Math.max(1e-6, far), -1, 1)), reach = Math.hypot(far, rise);
                if (is == WYVERN) {
                    // only where there is nothing of it higher just beside that
                    if (goes > 1.55 || reach > long_ * .94 || reach < long_ * .62 || rise > long_ * .5) continue;
                    boolean top = true;
                    for (double[] q : skin) if (Math.hypot(q[0] - p[0], q[2] - p[2]) < .5 && q[1] > p[1] + .12) { top = false; break; }
                    if (!top) continue;
                    double cost = goes * 1.2 + Math.abs(reach / long_ - .82) * 2 + Math.abs(rise) * .25;
                    if (cost >= least) continue;
                    least = cost;
                    best = new Pillow(of(p[0], y + .10, p[2]), of(dx / far, -.10, dz / far), Part.CHIN);
                } else {
                    double cost = Math.abs(y - head[1] - .15) * 1.5 + Math.abs(p[2] - (head[2] + oz)) + goes * .3;
                    if (goes > .9 || Math.abs(y - head[1]) > .7 || Math.abs(p[2] - (head[2] + oz)) > .8 || cost >= least) continue;
                    double side = Math.signum(head[0] + ox - p[0]);
                    least = cost;
                    best = new Pillow(of(p[0] + side * .05, Math.max(head[1] + .1, y), p[2]), of(f[0] - side * .25, -.10, f[2]), Part.CHEEK);
                }
            }
            return best;
        }
        /** Where one with a long neck lays its chin on the ground close by the other's head; null when it cannot. All in the frame of the first. */
        private static Pillow near(Figure own, double ox, double oz, double turn, Figure on, double px, double pz, double tilt) {
            double[] root = turned(turn, own.neck("lie", 1)), snout = turned(tilt, on.snout("lie")), head = turned(tilt, on.head("lie")), f = heading(turn, 0), g = heading(tilt, 0);
            double rx = root[0] + ox, rz = root[2] + oz, long_ = Math.hypot(own.chin("lie")[2] - own.neck("lie", 1)[2], own.chin("lie")[1] - own.neck("lie", 1)[1]), wide = own.headWide() + .3, side = Math.signum(ox - px);
            double[][] skin = outline(on, px, pz, tilt), limbs = own.print("lie");
            Pillow best = null;
            double least = 1e9;
            for (double u = -1.5; u <= 2.5; u += .25) for (double v = 0; v <= 4; v += .25) {
                double x = px + lerp(head[0], snout[0], .5) + g[0] * u + side * v, z = pz + lerp(head[2], snout[2], .5) + g[2] * u, dx = x - rx, dz = z - rz, far = Math.hypot(dx, dz), goes = Math.acos(clamp((dx * f[0] + dz * f[2]) / Math.max(1e-6, far), -1, 1));
                if (far < long_ * .72 || far > long_ * .95 || goes > 1.1 || goes < .12) continue;
                boolean free = true;
                double hx = px + head[0], hz = pz + head[2], sx = px + snout[0] - hx, sz = pz + snout[2] - hz;
                for (double k = .55; k <= 1.25 && free; k += .1) {
                    double qx = rx + dx * k, qz = rz + dz * k, t = clamp(((qx - hx) * sx + (qz - hz) * sz) / (sx * sx + sz * sz), 0, 1);
                    free = Math.hypot(qx - hx - sx * t, qz - hz - sz * t) > wide + on.headWide();
                    for (double[] q : skin) if (free && Math.hypot(q[0] - qx, q[2] - qz) < wide) free = false;
                    // nor on its own hands
                    for (double[] o : limbs) if (free && Math.abs(o[0]) > wide * 1.4) {
                        double[] q = turned(turn, of(o[0], 0, o[1]));
                        if (Math.hypot(q[0] + ox - qx, q[2] + oz - qz) < wide) free = false;
                    }
                }
                double cost = Math.hypot(x - hx - sx, z - hz - sz) + Math.abs(goes - .5) * .5;
                if (!free || cost >= least) continue;
                least = cost;
                best = new Pillow(of(x, own.chin("sleep_chin")[1], z), of(dx / far, -.04, dz / far), Part.CHIN);
            }
            return best;
        }
        /** How it lies there from outside, in the frame of the first. */
        private static double[][] outline(Figure a, double x, double z, double turn) {
            double[][] from = a.hull("lie"), out = new double[from.length][];
            for (int i = 0; i < out.length; i++) {
                double[] p = turned(turn, from[i]);
                out[i] = of(p[0] + x, p[1], p[2] + z);
            }
            return out;
        }
        private static void lays(Doer d, Frame f, Pillow p, double seconds) {
            if (p == null) return;
            // the cheek that is on the side of the other one
            d.touch(p.part, d.which == 1 ? 1 : -1, Aim.at(f.at(p.at[0], p.at[1], p.at[2])), f.way(p.way[0], p.way[1], p.way[2]), 0, 1, seconds);
        }

        private static Stage side(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double own = seat(land, a, bed.x(), bed.z(), bed.h(), 1)[0], its = seat(land, b, o.at[0], o.at[2], o.h, 1)[0], turn = wrap(o.h - o.frame.h()) * o.frame.m();
            Frame f = o.frame.high(own);
            boolean neck = of(a) == WYVERN;
            Pillow second = pillow(b, o.x, o.back, turn, a, 0, 0, 0, own - its), first = neck ? pillow(a, 0, 0, 0, b, o.x, o.back, turn, its - own) : null;
            if (second != null) second = new Pillow(of(second.at[0], second.at[1] + its - own, second.at[2]), second.way, second.part);
            // the necks of both never go over each other
            Pillow mine = first, other = first != null && second != null && second.part == Part.CHIN ? null : second;
            // with nothing to lie on, at least head by head
            Pillow nearA = neck && mine == null ? near(a, 0, 0, 0, b, o.x, o.back, turn) : null, nearB = of(b) == WYVERN && other == null && mine == null ? near(b, o.x, o.back, turn, a, 0, 0, 0) : null;
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            return new Stage(land, A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.look(Aim.eyes(1), .2, .6);
                A.pause(1);
                A.look(Aim.eyes(1), .8, .7);
                A.until(() -> cue.there, 60);
                A.face("joy");
                A.pause(.9);
                A.face("tame");
                A.until(() -> cue.down, 20);
                A.away(.8);
                A.until(() -> cue.laid, 20);
                if (mine != null) {
                    lays(A, f, mine, 1.4);
                    A.pause(1.8);
                    A.face("closed");
                    breathes(A);
                    A.pause(2.5);
                    return;
                }
                if (nearA != null) {
                    lays(A, f, nearA, 1.5);
                    A.pause(1.7);
                    A.face("closed");
                    breathes(A);
                    A.pause(2.6);
                    return;
                }
                of(a).dozes(A);
                A.pause(3);
            }, () -> {
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                comes(B, way, o.stands, o.h, 1, 2.1, 1.6);
                B.side = f.m();
                cue.there = true;
                B.look(Aim.eyes(0), .8, .4);
                B.pause(1.2);
                B.away(.5);
                // up against it, foot by foot, and down
                steps(B, o.at, o.h, slow(B, o.at, o.h));
                B.down(.8);
                cue.down = true;
                if (of(b) == HYDE) B.play("yawn_lie", .35, 1, .3, "lie", .4);
                else {
                    B.nod(.18, .5);
                    B.gape(of(b) == KRANDAL ? .5 : .45, .5);
                    B.pause(1);
                    B.gape(0, .4);
                    B.nod(0, .5);
                    B.pause(.5);
                }
                if (other != null) {
                    lays(B, f, other, 1.2);
                    B.pause(1.4);
                    cue.laid = true;
                    B.face("closed");
                    breathes(B);
                    B.pause(3.6);
                    return;
                }
                cue.laid = true;
                if (nearB != null) {
                    lays(B, f, nearB, 1.5);
                    B.pause(1.7);
                    B.face("closed");
                    breathes(B);
                    B.pause(2.6);
                    return;
                }
                of(b).dozes(B);
                if (of(b) == KRANDAL) {
                    B.face(f.m() > 0 ? "one_left" : "one_right");
                    breathes(B);
                }
                B.pause(3);
            });
        }
        private static Stage facing(Cast c, Spot bed, List<double[]> toBed, double[] at, double h, List<double[]> way) {
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                cue.lies = true;
                A.look(Aim.eyes(1), .8, .7);
                A.until(() -> cue.there, 60);
                A.face("joy");
                A.pause(1);
                A.face("tame");
                A.away(.6);
                A.until(() -> cue.down, 20);
                of(c.a()).dozes(A);
                A.pause(3);
            }, () -> {
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.8);
                comes(B, way, at, h, 1, 2.1, 1.5);
                cue.there = true;
                B.pause(.6);
                B.down(.8);
                B.away(.6);
                cue.down = true;
                B.pause(.8);
                of(c.b()).dozes(B);
                B.pause(2.4);
            });
        }
    }

    // ----

    private static final class Consoling {
        private static final class Cues { boolean lies, asked, calls, answered, laid; }
        /** Where the second stands with its snout at the other's cheek, and where it lies then, close to it. */
        private record By(double cost, Frame frame, double[] asks, double turns, double[] at, double h) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            String grief = of(a).grief;
            List<Spot> beds = Scene.beds(c, grief, p -> {
                List<By> by = by(land, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, room(b));
                if (bed == null) continue;
                List<By> all = by(land, a, b, p.frame());
                for (By o : all.subList(0, Math.min(6, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.asks, o.turns, about(a, grief, p.frame().middle(), p.h()));
                    if (way != null) return by(c, p, bed, o, way);
                }
            }
            // before it, where there is no room beside it
            for (Spot p : c.lies() ? beds : seek(c.atA()[0], c.atA()[1], c.seed(), 16, 500, (px, pz, h) -> fits(land, a, grief, px, pz, h, false))) for (double t : new double[]{Math.PI, 2.6, -2.6, 2.1, -2.1}) {
                double h = p.h() + t;
                double[] at = behind(p.frame().at(Math.sin(t) * .5, 0, -nose(a, grief) - .3), heading(h, 0), Math.max(nose(b), nose(b, "lie")));
                if (fits(land, b, "idle", at, h) + fits(land, b, "lie", at, h) >= NO || !clear(a, grief, p.frame(), b, "lie", at, h, .4, .6)) continue;
                List<double[]> bed = toBed(c, p, room(b)), way = bed == null ? null : c.way(b, c.atB(), at, h, about(a, grief, p.frame().middle(), p.h()));
                if (way != null) return by(c, p, bed, new By(0, p.frame().side(t > 0 ? 1 : -1), at, h, at, h), way);
            }
            return null;
        }
        private static List<By> by(Land land, Figure a, Figure b, Frame at) {
            String grief = of(a).grief;
            double[] snout = a.snout(grief), head = a.head(grief);
            double edge = Math.max(a.cheek(grief, 1)[0], -a.cheek(grief, -1)[0]);
            List<By> out = new ArrayList<>();
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                for (double turn : new double[]{.8, 1.05, 1.3, 1.6, .6}) for (double on : new double[]{.55, .9, .2}) {
                    double[] q = snug(a, grief, f, b, "lie", turn, edge, lerp(head[2], snout[2], on));
                    if (q == null || fits(land, b, "lie", q, q[1]) >= NO) continue;
                    for (double w : new double[]{turn + .4, turn + .2, turn}) {
                        double[] s = snug(a, grief, f, b, "idle", w, edge, lerp(head[2], snout[2], .6));
                        if (s == null || fits(land, b, "idle", s, s[1]) >= NO) continue;
                        double cost = fits(land, b, "lie", q, q[1]) + level(land, a, f.middle(), f.h(), b, q, q[1], 1, .7 * Math.max(1, Math.min(a.scale, b.scale)));
                        if (cost < NO) out.add(new By(cost + turn * .8 + Math.abs(on - .55), f, s, s[1], q, q[1]));
                        break;
                    }
                }
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }
        /** Where it is with its snout as near to the other's head as goes, {@code turn} round from the way that faces, so far back; and in the middle of that how it faces then. */
        private static double[] snug(Figure a, String grief, Frame f, Figure b, String move, double turn, double edge, double back) {
            double[] u = f.way(-Math.sin(turn), 0, -Math.cos(turn));
            double h = headingOf(u[0], u[2]), far = nose(b, move);
            for (double off = .15; off < 2; off += .2) {
                double[] q = behind(f.at(edge + off, 0, back), u, far);
                q[1] = h;
                if (clear(a, grief, f, b, move, q, h, .3, .6)) return q;
            }
            return null;
        }

        private static Stage by(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Manner first = of(a), second = of(b);
            Frame f = o.frame.high(seat(c.land(), a, bed.x(), bed.z(), bed.h(), 1)[0]);
            Cues cue = new Cues();
            Doer A = c.first(c.lies() ? first.grief : "idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                A.face("sad");
                if (!c.lies()) {
                    arrive(A, toBed, of(bed.x(), 0, bed.z()), bed.h(), a.pace("walk") * .85, 1.4);
                    A.pause(.5);
                    first.mourns(A);
                }
                A.side = f.m();
                cue.lies = true;
                A.until(() -> cue.asked, 60);
                A.pause(.7);
                A.look(Aim.eyes(1), .3, .9);
                A.pause(1.8);
                A.away(1);
                A.until(() -> cue.calls, 30);
                A.pause(3.4);
                first.calls(A, .6);
                cue.answered = true;
                A.until(() -> cue.laid, 30);
                A.pause(1.6);
                A.face("closed");
                if (first == WYVERN) A.set("lie_chin", 1.4);
                breathes(A);
                breathes(A);
                A.pause(2);
            }, () -> {
                B.face("sad");
                B.look(Aim.eyes(0), .6, .5);
                B.until(() -> cue.lies, 60);
                B.pause(.9);
                B.lean(.8, 0, -.12 * Math.max(1, b.scale * .8), 0, -.04, 0, 0);
                comes(B, way, o.asks, o.turns, second == KRANDAL ? 1.3 : .85, second == KRANDAL ? 2.2 : 1.5, 1.3);
                B.side = f.m();
                B.away(.5);
                B.pause(.3);
                cue.asked = true;
                second.asks(B, 0, f, a.scale);
                B.pause(.4);
                cue.calls = true;
                second.calls(B, 1);
                B.until(() -> cue.answered, 16);
                B.pause(.4);
                steps(B, o.at, o.h, slow(B, o.at, o.h));
                B.down(.75);
                cue.laid = true;
                if (second == WYVERN) B.touch(Part.CHIN, 1, Aim.part(0, Part.CHEEK, 1).up(f.way(.35, -.1, .1)), B.toward(0, -.12), 0, .7, 1.2);
                else B.set("lie_watch", 1);
                B.look(Aim.eyes(0), .35, .8);
                B.face("calm");
                breathes(B);
                breathes(B);
                B.pause(3);
            });
        }
    }

    // ----

    private static final class Asking {
        private static final class Cues { boolean cared, pushed, off, two; }
        /** Where the second pushes in and where it ends, at their hand; and where the first goes to: aside, and then to their other hand. */
        private record By(double cost, Frame frame, double[] asks, double[] at, double h, double[] off, double[] back, double turns) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double[] you = c.owner();
            if (you == null || land.room(you[0], you[1]) < .8) return null;
            double far = nose(a) + of(a).off, reach = nose(b) + of(b).off, straight = headingOf(you[0] - c.atA()[0], you[1] - c.atA()[1]), y = land.at(you[0], you[1]);
            List<Spot> first = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * TAU / 16, h = straight + turn, cost = fits(land, a, "idle", frame(you[0], you[1], h).at(0, 0, far), h);
                if (cost < NO) first.add(new Spot(cost + Math.abs(turn) * 1.5, you[0], you[1], h));
            }
            first.sort(Comparator.comparingDouble(Spot::cost));
            for (boolean pushes : new boolean[]{true, false}) for (Spot s : first) {
                double[] me = s.frame().at(0, 0, far);
                List<double[]> to = c.way(a, c.atA(), me, s.h(), about(b, "idle", flat(c.atB()), c.atB()[2]));
                if (to == null) continue;
                List<Land.Round> shun = about(a, "idle", me, s.h());
                if (!pushes) {
                    Frame f = new Frame(you[0], y, you[1], s.h(), 1);
                    for (double t : new double[]{0, .5, -.5, 1, -1, 1.4, -1.4}) {
                        double[] u = f.way(Math.sin(t), 0, Math.cos(t)), q = behind(of(you[0], 0, you[1]), u, reach + .1);
                        double h = headingOf(u[0], u[2]);
                        List<double[]> way = fits(land, b, "idle", q, h) >= NO || !clear(a, "idle", new Frame(me[0], 0, me[2], s.h(), 1), b, "idle", q, h, 0, .6) ? null : c.way(b, c.atB(), q, h, shun);
                        if (way != null) return round(c, f, me, to, q, h, way);
                    }
                    continue;
                }
                List<By> all = new ArrayList<>();
                for (int m : new int[]{1, -1}) for (double t : new double[]{.15, .4, -.15, -.4, -.65}) {
                    // it comes from the first one's left, a little from behind it: t is how much
                    Frame f = new Frame(you[0], y, you[1], s.h(), m);
                    double[] u = f.way(Math.cos(t), 0, -Math.sin(t)), at = f.at(-Math.cos(t) * reach, 0, Math.sin(t) * reach);
                    double h = headingOf(u[0], u[2]), n = nose(b), on = of(a).off + (nose(a) + a.head("idle")[2]) * .5;
                    double[] asks = null;
                    for (double by = .15; by < 1.3 && asks == null; by += .25) {
                        double[] q = f.at(-a.headWide() - by - Math.cos(t) * n, 0, on + Math.sin(t) * n);
                        if (clear(a, "idle", new Frame(me[0], 0, me[2], s.h(), 1), b, "idle", q, h, .5, .6)) asks = q;
                    }
                    if (asks == null) continue;
                    double[] off = f.at(1 + b.headWide() + a.headWide() * .6, 0, far + .9);
                    for (double w : new double[]{.62, .85, 1.1, 1.35, 1.6}) {
                        double[] v = f.way(-Math.sin(w), 0, -Math.cos(w)), back = of(you[0] - v[0] * far, 0, you[1] - v[2] * far);
                        double turns = headingOf(v[0], v[2]), cost = fits(land, b, "idle", at, h) + fits(land, b, "idle", asks, h) + fits(land, a, "idle", off, f.heading(-.12)) + fits(land, a, "idle", back, turns);
                        if (cost >= NO || !clear(a, "idle", new Frame(back[0], 0, back[2], turns, 1), b, "idle", at, h, .3, .6)) continue;
                        all.add(new By(cost + Math.abs(t - .15) + w * .3, f, asks, at, h, off, back, turns));
                        break;
                    }
                }
                all.sort(Comparator.comparingDouble(By::cost));
                // where there is no walking right up to it, it stops short of it and steps in
                for (double back : new double[]{0, 1, 2, 3}) for (By o : all.subList(0, Math.min(8, all.size()))) {
                    double[] stop = behind(o.asks, heading(o.h, 0), back);
                    List<double[]> way = back > 0 && fits(land, b, "idle", stop, o.h) >= NO ? null : c.way(b, c.atB(), stop, o.h, shun);
                    if (way != null) return shoves(c, o, me, to, way, stop);
                }
            }
            return null;
        }
        private static void cared(Doer A, Frame f, double[] me, List<double[]> to) {
            comes(A, to, me, f.h(), 1, 2.2, 1.7);
            A.side = f.m();
            of(A.body).under(A, f, heading(f.h(), 0), .3 * f.m());
        }
        private static void wants(Doer B, Cues cue, Frame f) {
            B.face("sad");
            B.look(Aim.eyes(0), .7, .5);
            B.until(() -> cue.cared, 60);
            B.pause(1.2);
            of(B.body).left(B);
            B.look(Aim.at(f.at(0, 1.4, 0)), .8, .5);
            B.pause(.6);
            B.tilt(.22, .35);
            B.pause(.7);
            B.tilt(0, .35);
        }

        private static Stage shoves(Cast c, By o, double[] me, List<double[]> to, List<double[]> way, double[] stop) {
            Figure a = c.a(), b = c.b();
            Frame f = o.frame;
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            boolean small = b.length < a.length * .8;
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.pushed, 60);
                A.face("fear");
                A.release(.35);
                A.wag(0, .4);
                A.lean(.3, .12, .02, .10, .02, 0, -.05);
                A.pause(.15);
                double h = f.heading(-.12);
                steps(A, o.off, h, of(a) == KRANDAL ? .75 : .95);
                A.upright(.4);
                cue.off = true;
                A.look(Aim.eyes(1), .8, .3);
                A.pause(.3);
                of(a).minds(A);
                A.look(Aim.at(f.at(5, 1.4, 1)), .6, .6);
                A.pause(1.3);
                A.look(Aim.at(f.at(.4, 1.2, .3)), .8, .6);
                A.pause(.6);
                A.away(.6);
                steps(A, o.back, o.turns, slow(A, o.back, o.turns));
                of(a).under(A, f, heading(o.turns, 0), .1 * f.m());
                cue.two = true;
                A.pause(1);
                of(a).likes(A, 2);
                of(a).leaves(A);
            }, () -> {
                wants(B, cue, f);
                comes(B, way, stop, o.h, 1, 2.2, 1.8);
                B.side = f.m();
                B.away(.4);
                if (Math.hypot(stop[0] - o.asks[0], stop[2] - o.asks[2]) > .1) steps(B, o.asks, o.h, slow(B, o.asks, o.h));
                B.touch(Part.TIP, 1, Aim.part(0, Part.CHEEK, -1), B.toward(0, -.12), 0, of(b) == KRANDAL ? .4 : .9, .45);
                B.lean(.4, 0, -.08, -.10, -.03, 0, 0);
                B.pause(.5);
                cue.pushed = true;
                B.cue(Cue.THUD, .1);
                B.pause(.35);
                B.release(.5);
                B.upright(.5);
                steps(B, o.at, o.h, of(b) == KRANDAL ? .8 : 1.1);
                B.until(() -> cue.off, 10);
                of(b).under(B, f, heading(o.h, 0), -.1 * f.m());
                B.pause(.9);
                of(b).likes(B, 3);
                B.until(() -> cue.two, 30);
                B.pause(2);
                of(b).leaves(B);
            });
        }
        private static Stage round(Cast c, Frame f, double[] me, List<double[]> to, double[] at, double h, List<double[]> way) {
            Figure a = c.a(), b = c.b();
            Cues cue = new Cues();
            Doer A = c.first("idle"), B = c.second();
            return new Stage(c.land(), A, B, () -> {
                cared(A, f, me, to);
                cue.cared = true;
                A.until(() -> cue.pushed, 60);
                A.release(.6);
                A.upright(.5);
                A.look(Aim.eyes(1), .5, .5);
                A.pause(.4);
                of(a).minds(A);
                A.pause(.6);
                A.away(.6);
                of(a).under(A, f, heading(f.h(), 0), 0);
                A.pause(.8);
                of(a).likes(A, 2);
                of(a).leaves(A);
            }, () -> {
                wants(B, cue, f);
                comes(B, way, at, h, 1, 2.2, 1.7);
                B.away(.4);
                cue.pushed = true;
                of(b).under(B, f, heading(h, 0), 0);
                B.pause(1);
                of(b).likes(B, 3);
                B.pause(1.5);
                of(b).leaves(B);
            });
        }
    }
}
