package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.YoungScenes.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import dev.zsskayr.merlins_inferno.entity.creature.scene.YoungScenes.Tail;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What a cub does with its mother or its father, the first of the two: as wolves have it, and with the weight of a bear. */
final class YoungHydes {
    private YoungHydes() {}
    static Stage plan(Scene scene, Cast c) {
        return switch (scene) {
            case NEST -> Nest.plan(c);
            case TAIL -> Pull.plan(c);
            case GROOM -> Bath.plan(c);
            default -> Howl.plan(c);
        };
    }

    // ---- what more than one of them needs

    /** From a joint of its back, and of its neck, to the top of its coat there. */
    private static double back(Figure a) { return a.breast() * 1.25; }
    private static double nape(Figure a) { return a.breast() * 1.55; }
    /** Long strokes with its tongue. */
    private static void licks(Doer d, int times) {
        for (int i = 0; i < times; i++) {
            d.gape(.12, .10);
            d.nod(-.05, .12);
            d.pause(.12);
            d.nod(.13, .24);
            d.pause(.24);
            d.gape(.04, .12);
            d.pause(.10);
        }
        d.gape(0, .15);
        d.nod(0, .2);
    }
    /** Along the ground with its feet where they are under it: something pulls it. */
    private static void slides(Doer d, double ahead, double seconds) {
        double[] f = heading(d.heading(), 0);
        double x = d.x(), z = d.z();
        int count = (int) Math.ceil(seconds * Stage.HZ);
        for (int i = 1; i <= count; i++) {
            double e = smooth(i / (double) count) * ahead;
            d.n[Take.X] = x + f[0] * e;
            d.n[Take.Z] = z + f[2] * e;
            d.pause(1.0 / Stage.HZ);
        }
    }
    private static void sits(Doer d) {
        d.set("sit_down", .3, .9);
        d.pause(d.seconds("sit_down") / .9 - .2);
        d.set("sit", .4);
        d.pause(.2);
    }

    // ----

    private static final class Nest {
        private record By(double cost, Frame frame, double[] at, double h) {}
        private static final class Cues { boolean lies, there, met, down, restless, calmed; }

        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                List<By> by = by(c, a, b, p.frame());
                return by.isEmpty() ? NO : by.getFirst().cost;
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 1.6);
                if (bed == null) continue;
                List<By> all = by(c, a, b, p.frame());
                for (By o : all.subList(0, Math.min(4, all.size()))) {
                    List<double[]> way = c.way(b, c.atB(), o.at, o.h, about(a, p, o.at, 2));
                    if (way != null) return stage(c, p, bed, o, way);
                }
            }
            return null;
        }
        /** Against her side, its back to her, as far ahead as she can lay her chin over it. */
        private static List<By> by(Cast c, Figure a, Figure b, Frame at) {
            Land land = c.land();
            List<By> out = new ArrayList<>();
            double[] own = a.neck("lie", 1);
            double most = Math.hypot(a.chin("lie")[2] - own[2], a.chin("lie")[1] - own[1]);
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                for (double turn : new double[]{-.15, .15, -.45, .45}) for (double ahead = .2; ahead < 1.9; ahead += .2) {
                    double back = -ahead * a.scale, x = Figure.beside(a, "lie", b, "lie", turn, back, false) - .05, h = f.heading(turn);
                    double[] q = f.at(x, 0, back), n = turned(turn, b.neck("lie", 1));
                    double right = -(x + n[0] - own[0]), before = -(back + n[2] - own[2]), cost = Math.abs(Math.hypot(right, before) - most * .84) * 3 + Math.max(0, Math.atan2(right, before) - 1.05) * 4 + Math.abs(turn);
                    cost += fits(land, b, "lie", q[0], q[2], h, m > 0);
                    if (cost < NO) cost += fits(land, b, "idle", q, h) + fits(land, b, "idle", f.at(x - b.length * .20, 0, back), h) * .5 + level(land, a, f.middle(), f.h(), b, q, h, 1, .5) + Math.hypot(q[0] - c.atB()[0], q[2] - c.atB()[1]) * .12;
                    if (cost < NO) out.add(new By(cost, f, q, h));
                }
            }
            out.sort(Comparator.comparingDouble(By::cost));
            return out;
        }

        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, By o, List<double[]> way) {
            Frame f = o.frame.high(seat(c.land(), c.a(), bed.x(), bed.z(), bed.h(), 1)[0]);
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            // its nose and its tail to the outside
            B.flip = f.m() > 0;
            A.flip = f.m() < 0 && c.lies();
            Figure b = B.body;
            double high = nape(b);
            double[] over = f.way(-.95, -.14, -.70);
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.side = f.m();
                cue.lies = true;
                A.pause(.4);
                A.look(Aim.eyes(1), .95, .6);
                A.face("joy");
                A.wag(.14, .5, 4);
                A.until(() -> cue.there, 40);
                A.set("lie_watch", .7);
                A.pause(.4);
                A.cue(Cue.SNIFF, .6);
                A.tip(Aim.bone(1, "head", 0, b.headWide() * .9 + .05, 0), f.way(-.75, -.5, -.6), .7);
                A.pause(.9);
                licks(A, 3);
                A.release(.6);
                A.wag(0, .6);
                cue.met = true;
                A.face("tame");
                A.look(Aim.eyes(1), .9, .5);
                A.until(() -> cue.down, 24);
                A.pause(.9);
                A.set("lie", .9);
                A.cue(Cue.MURMUR, 1);
                A.touch(Part.CHIN, Aim.bone(1, "neck", 0, high + .05, 0), over, 0, 1.2);
                A.away(.8);
                A.pause(1.6);
                A.face("closed");
                A.until(() -> cue.restless, 14);
                A.pause(.5);
                // one eye, and the weight of her head
                A.face(f.m() > 0 ? "one_left" : "one_right");
                A.touch(Part.CHIN, Aim.bone(1, "neck", 0, high + .24, 0), over, 0, .45);
                A.pause(.8);
                A.touch(Part.CHIN, Aim.bone(1, "neck", 0, high, 0), over, 0, .5);
                A.nod(.06, .3);
                A.pause(.7);
                A.nod(0, .4);
                cue.calmed = true;
                A.pause(.5);
                A.lean(.8, 0, .05, 0, 0, 0, 0);
                A.pause(.9);
                A.lean(1.1, 0, -.02, 0, 0, 0, 0);
                A.cue(Cue.SNORT, .1);
                A.pause(.8);
                A.set("lie_chin", 1.2);
                A.face("closed");
                A.pause(3);
            }, () -> {
                B.look(Aim.eyes(0), .8, .4);
                B.face("joy");
                B.until(() -> cue.lies, 60);
                B.pause(.3);
                runs(B, way, o.at, o.h);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.55, .3, 11);
                B.cue(Cue.CHIRP, .1);
                cue.there = true;
                bounces(B, 2);
                B.pause(.2);
                B.away(.4);
                B.face("closed");
                B.lean(.5, 0, -.07 * b.scale, 0, -.06, 0, 0);
                B.until(() -> cue.met, 10);
                B.upright(.4);
                B.face("tame");
                B.wag(.2, .5, 5);
                B.away(.3);
                // round and round on its bed first
                double begins = B.heading(), left = wrap(o.h - begins) + TAU * 2 * (f.m() > 0 ? 1 : -1), r = b.length * .06, off = b.length * .20;
                double[] mid = f.way(-off, 0, 0);
                int count = 9;
                B.nod(-.2, .4);
                for (int i = 1; i <= count; i++) {
                    double g = i * TAU / 3, k = i < count ? r : 0;
                    steps(B, o.at[0] + (i < count ? mid[0] : 0) + Math.cos(g) * k, o.at[2] + (i < count ? mid[2] : 0) + Math.sin(g) * k, begins + left * i / count, i > 1 && i < count ? .36 : .6);
                }
                B.nod(0, .4);
                B.wag(0, .6);
                B.pause(.2);
                B.down(1.35);
                cue.down = true;
                B.pause(.2);
                B.play("yawn_lie", .3, 1.15, .3, "lie", .4);
                B.face("closed");
                B.set("sleep_curl", 1.1);
                B.pause(3.6);
                // it is not tired at all
                B.face("joy");
                B.set("lie", .5);
                B.look(Aim.eyes(0), .8, .4);
                B.wag(.4, .3, 10);
                B.cue(Cue.WHINE, .1);
                cue.restless = true;
                B.until(() -> cue.calmed, 6);
                B.face("closed");
                B.wag(0, .8);
                B.away(.6);
                B.set("sleep_curl", 1.1);
                B.pause(3);
            });
        }
    }

    // ----

    /** The tail: who has it, and who gets it. */
    private static final class Pull {
        private static final class Cues { boolean lies, one, two, lost, found, has, pulls, ends; }

        static Stage plan(Cast c) {
            Figure a = c.a(), b = c.b();
            List<Spot> beds = Scene.beds(c, "lie", p -> {
                Tail.By by = Tail.by(c.land(), a, b, p.frame());
                return by == null ? NO : by.cost();
            });
            for (Spot p : beds) {
                List<double[]> bed = toBed(c, p, 1.6);
                Tail.By o = Tail.by(c.land(), a, b, p.frame());
                if (bed == null || o == null) continue;
                List<double[]> way = c.way(b, c.atB(), o.waits(), o.h(), about(a, p, o.waits(), 1.9));
                if (way != null) return stage(c, p, bed, o, way);
            }
            return null;
        }
        private static Stage stage(Cast c, Spot bed, List<double[]> toBed, Tail.By o, List<double[]> way) {
            Doer A = c.first(c.lies() ? "lie" : "idle"), B = c.second();
            Cues cue = new Cues();
            A.still = B.still = true;
            Frame f = bed.frame();
            Figure b = B.body;
            double first = o.first()[0], s = Math.signum(o.away() - first), nose = reach(b, "idle"), k = b.scale;
            String last = "tail_" + A.body.tails();
            double[] t0 = Tail.end(A.body, f, first), t1 = Tail.end(A.body, f, o.away());
            double low = Math.max(.14, b.snout("idle")[1] * .55);
            Aim before = Aim.bone(1, "before", 0, low, -nose * .93);
            return new Stage(c.land(), A, B, () -> {
                Scene.beds(c, A, toBed, bed);
                A.swing(first, .8);
                A.pause(.5);
                A.set("lie_chin", 1);
                A.face("tame");
                cue.lies = true;
                A.pause(1);
                A.face("closed");
                A.wag(.09, .5, 3);
                A.until(() -> cue.one, 60);
                A.pause(.22);
                A.wag(0, .1);
                A.tail(.22, .12);
                A.swing(o.away(), .20);
                A.pause(.35);
                A.tail(0, .3);
                A.face("one_" + (s > 0 ? "right" : "left"));
                A.pause(.6);
                A.wag(.08, .5, 3);
                A.until(() -> cue.two, 30);
                A.pause(.24);
                A.wag(0, .1);
                A.tail(1.05, .20);
                A.pause(.55);
                A.swing(o.away() + s * .25, .5);
                A.set("lie_watch", .7);
                A.pause(.3);
                A.look(Aim.eyes(1), .9, .8);
                A.until(() -> cue.lost, 20);
                A.face("joy");
                A.pause(.7);
                A.swing(o.away(), .8);
                A.pause(.4);
                A.tail(0, 1);
                A.hold(new Take.Hold(before, new Aim(-1, "tail", Part.TIP, 1, new double[3], new double[3])), 1.1);
                A.pause(1.3);
                cue.found = true;
                A.until(() -> cue.has, 20);
                A.pause(1.5);
                // it goes where the tail goes
                for (int i = 0; i < 2; i++) {
                    A.face("joy");
                    A.lean(.25, 0, 0, -.10, .02, 0, 0);
                    cue.pulls = true;
                    A.pause(.9);
                    A.upright(.6);
                    A.pause(1.5);
                }
                A.nod(.06, .4);
                A.pause(.8);
                A.nod(0, .4);
                A.cue(Cue.SNORT, .1);
                A.away(1);
                A.pause(.3);
                A.set("lie_chin", 1.2);
                A.face("closed");
                A.until(() -> cue.ends, 14);
                A.hold(null, 1.2);
                A.pause(1.2);
            }, () -> {
                B.look(Aim.eyes(0), .6, .4);
                B.until(() -> cue.lies, 60);
                B.pause(.3);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .35);
                B.face("keen");
                B.tilt(.32, .25);
                B.pause(.8);
                B.tilt(0, .25);
                arrive(B, way, o.waits(), o.h(), easy(B), 1.8);
                B.side = s > 0 ? 1 : -1;
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.lean(.5, 0, -.32 * k, 0, -.05, 0, 0);
                B.pause(.5);
                double[] g = unit(of(t0[0] - B.x(), 0, t0[2] - B.z()));
                double far = Math.hypot(t0[0] - B.x(), t0[2] - B.z()) - nose - .5 - b.length * .25;
                if (far > .1) B.go(new double[]{B.x() + g[0] * far, B.z() + g[2] * far}, B.heading(), easy(B) * .5);
                B.play("play_bow", .25, 1.2, .5, "idle", .25);
                Tail.crouches(B, .7);
                cue.one = true;
                Tail.leaps(B, o.leaps(), o.h());
                B.cue(Cue.CLACK, .1);
                B.upright(.25);
                B.look(Aim.at(t0[0], B.n[Take.Y], t0[2]), 1, .2);
                B.pause(.4);
                B.face("fear");
                B.tilt(-.34, .25);
                B.pause(.6);
                B.tilt(0, .2);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.face("keen");
                B.pause(.3);
                double turn = wrap(o.turns() - B.heading());
                B.shift(0, 0, turn, .35 + Math.abs(turn) * .22);
                Tail.crouches(B, .9);
                cue.two = true;
                Tail.leaps(B, o.next(), o.turns());
                B.upright(.25);
                B.look(Aim.at(t1[0], B.n[Take.Y], t1[2]), 1, .2);
                B.pause(.4);
                B.away(.3);
                // there is another one, and nearer
                B.over(-o.back(), 0, 0, .35);
                B.play("baby_chase", .2, 1, .15, "baby_dizzy", .2);
                B.pause(B.seconds("baby_dizzy") - .3);
                B.set("idle", .4);
                cue.lost = true;
                B.look(Aim.eyes(0), 1, .4);
                B.tilt(.25, .4);
                B.cue(Cue.WHINE, .1);
                B.until(() -> cue.found, 12);
                B.tilt(0, .3);
                B.look(Aim.bone(0, last, 0, 0, 0), 1, .3);
                B.face("joy");
                Tail.crouches(B, .5);
                B.upright(.3);
                B.gape(.45, .2);
                B.tip(Aim.bone(1, "before", 0, low, -nose * .93 + .10 * k), B.toward(0, -.35), .32);
                B.pause(.4);
                B.gape(.12, .10);
                cue.has = true;
                B.away(.3);
                B.face("anger");
                B.cue(Cue.GROWL, .1);
                B.wag(.6, .2, 12);
                for (int pull = 0; pull < 3; pull++) {
                    // back on its haunches, and its head from side to side
                    B.lean(.2, 0, -.16 * k, .30 * k, .12, 0, 0);
                    B.over(-.10 * b.length, 0, 0, .5);
                    for (int i = 0; i < 5; i++) {
                        B.tilt(i % 2 == 0 ? .22 : -.22, .10);
                        B.lean(.12, (i % 2 == 0 ? .05 : -.05) * k, -.16 * k, .28 * k, .12, i % 2 == 0 ? .10 : -.10, 0);
                        B.pause(.17);
                    }
                    B.tilt(0, .15);
                    if (pull == 2) break;
                    B.until(() -> cue.pulls, 6);
                    cue.pulls = false;
                    B.lean(.2, 0, -.22 * k, .38 * k, .16, 0, 0);
                    slides(B, .10 * b.length, .55);
                    B.pause(.2);
                }
                B.upright(.4);
                B.wag(.3, .5, 6);
                B.pause(.4);
                B.down(1.3);
                B.face("joy");
                B.wag(.15, .6, 4);
                for (int i = 0; i < 4; i++) {
                    B.gape(.20, .14);
                    B.pause(.2);
                    B.gape(.06, .14);
                    B.pause(.22);
                }
                B.face("closed");
                B.pause(1.8);
                cue.ends = true;
                B.gape(0, .5);
                B.release(1);
                B.pause(1.2);
            });
        }
    }

    // ----

    private static final class Bath {
        /** {@code away}: how far it gets before she has it back. */
        private record By(double cost, Frame frame, double[] at, double h, double away, double[] thanks) {}
        private static final class Cues { boolean stands, there, bored, off, held, back, down, done, thanks; }

        private static By by(Land land, Figure a, Figure b, Frame at) {
            By best = null;
            double ahead = reach(a, "sit") * .90 + b.breast() * .3, away = b.length * .28, face = Math.max(ahead, reach(a, "sit") * .86 + reach(b, "idle") * .80);
            for (int m : new int[]{1, -1}) {
                Frame f = at.side(m);
                double h = f.heading(Math.PI / 2 + .10);
                double[] q = f.at(b.length * .10, 0, -ahead), go = heading(h, 0), thanks = f.at(0, 0, -face);
                double cost = fits(land, b, "idle", q, h) + fits(land, b, "sleep_side", q[0], q[2], h, m < 0);
                if (cost < NO) cost += fits(land, b, "idle", mad(q, go, away * .5), h) + fits(land, b, "idle", mad(q, go, away), h) + fits(land, b, "idle", thanks, f.h() + Math.PI) + level(land, a, f.middle(), f.h(), b, q, h, 0, .7) * 2.5;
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
                Ways ways = ways(c, o.frame.middle(), s.h(), o.at, o.h, 1.7);
                if (ways != null && ways.after() != 0 && clear(c, ways)) return stage(c, o, ways);
            }
            return null;
        }
        private static void washes(Doer d, String bone, double up, double right, double[] way, double seconds, int times) {
            d.touch(Part.TIP, Aim.bone(1, bone, right, up + .03, 0), way, 0, seconds);
            d.pause(seconds + .1);
            licks(d, times);
        }
        private static Stage stage(Cast c, By o, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Frame f = o.frame;
            // its belly to her when it is on its side
            B.flip = f.m() < 0;
            Figure b = B.body;
            double back = back(b), k = b.scale;
            double[] down = f.way(.05, -.70, -1), along = f.way(.35, -.65, -.9), front = f.way(-.55, -.55, -.85);
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                A.side = f.m();
                A.look(Aim.eyes(1), 1, .5);
                A.pause(.2);
                sits(A);
                cue.stands = true;
                A.until(() -> cue.there, 40);
                A.pause(.5);
                A.lean(.9, 0, -.12, -.08, -.16, 0, 0);
                A.face("calm");
                A.away(.6);
                washes(A, "head", b.headWide() * .8, 0, down, .8, 3);
                washes(A, "neck", nape(b), 0, down, .4, 3);
                cue.bored = true;
                washes(A, "body", back, 0, along, .4, 2);
                A.until(() -> cue.off, 6);
                A.pause(.2);
                // that far and no further
                A.face("tame");
                A.touch(Part.CHIN, Aim.bone(1, "body", 0, back + .05, 0), front, 0, .45);
                A.pause(.5);
                cue.held = true;
                A.touch(Part.CHIN, Aim.bone(1, "body", 0, back - .02, 0), front, 0, .3);
                A.cue(Cue.GROWL, .1);
                A.pause(1);
                A.touch(Part.TIP, Aim.bone(1, "neck", 0, .02, -b.neck1() - .10), front, 0, .6);
                A.pause(.6);
                cue.back = true;
                A.pause(1);
                A.face("calm");
                washes(A, "neck", nape(b), 0, down, .7, 3);
                A.until(() -> cue.down, 14);
                A.lean(.8, 0, -.22, -.14, -.24, 0, 0);
                washes(A, "body", .02, -b.breast() - .02, down, .9, 5);
                washes(A, "pelvis", .02, -b.breast() - .02, along, .5, 3);
                washes(A, "body", .02, -b.breast() - .02, down, .5, 3);
                A.face("joy");
                A.lean(.8, 0, -.12, -.08, -.16, 0, 0);
                A.release(.7);
                A.look(Aim.eyes(1), .9, .5);
                cue.done = true;
                A.until(() -> cue.thanks, 14);
                A.away(.4);
                A.touch(Part.TIP, Aim.at(f.at(-b.headWide() * .5, B.n[Take.Y] - f.y() + b.snout("idle")[1] + .18, -reach(A.body, "sit") * .88)), f.way(-.10, -.55, -1), 0, .9);
                A.face("closed");
                A.pause(2.8);
                A.face("tame");
                A.release(1);
                A.upright(1);
                A.pause(1.2);
            }, () -> {
                ways.second(B);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .4);
                B.face("joy");
                B.wag(.5, .3, 10);
                cue.there = true;
                B.until(() -> cue.stands, 40);
                B.pause(.9);
                B.away(.6);
                B.face("closed");
                B.wag(.1, .5);
                B.until(() -> cue.bored, 20);
                B.face("fear");
                B.wag(.45, .2, 10);
                for (int i = 0; i < 4; i++) {
                    B.lean(.14, (i % 2 == 0 ? .10 : -.08) * k, -.10 * k, 0, 0, 0, i % 2 == 0 ? .14 : -.12);
                    B.pause(.22);
                }
                B.upright(.3);
                B.look(Aim.at(B.spot(9, 0, b.snout("idle")[1])), .9, .3);
                B.over(o.away, 0, 0, .8);
                cue.off = true;
                // its legs go on, and it does not
                B.until(() -> cue.held, 6);
                B.lean(.25, 0, -.20 * k, 0, 0, 0, 0);
                B.cue(Cue.WHINE, .1);
                for (int i = 0; i < 3 && !cue.back; i++) {
                    B.over(.03 * b.length, 0, 0, .22);
                    B.over(-.03 * b.length, 0, 0, .22);
                }
                B.until(() -> cue.back, 6);
                B.lean(.2, 0, -.08 * k, .08 * k, .06, 0, 0);
                B.over(-o.away, 0, 0, .9);
                B.upright(.3);
                B.look(Aim.eyes(0), 1, .3);
                B.pause(.8);
                B.away(.5);
                B.face("tame");
                B.wag(.2, .5, 6);
                B.pause(.5);
                // then it might as well be all of it
                B.down(1.35);
                B.set("roll_side", .25, 1.05);
                B.pause(B.seconds("roll_side") / 1.05 - .15);
                B.set("sleep_side", .4);
                B.face("closed");
                cue.down = true;
                B.pause(1);
                for (int i = 0; i < 6 && !cue.done; i++) {
                    B.lean(.3, 0, .03 * k, 0, .04, 0, i % 2 == 0 ? .10 : -.08);
                    B.wag(i % 2 == 0 ? .3 : .1, .4, 7);
                    B.pause(.7);
                }
                B.upright(.4);
                B.until(() -> cue.done, 20);
                B.face("joy");
                B.set("side_rise", .3, 1.25);
                B.pause(B.seconds("side_rise") / 1.25 - .2);
                B.set("lie_rise", .25, 1.25);
                B.pause(B.seconds("lie_rise") / 1.25 - .1);
                B.set("idle", .4);
                B.pause(.2);
                B.play("shake_coat", .25, 1.1, .2, "idle", .4);
                steps(B, o.thanks[0], o.thanks[2], B.heading() + wrap(f.h() + Math.PI - B.heading()), 1.2);
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.55, .3, 10);
                cue.thanks = true;
                B.pause(.7);
                B.away(.4);
                B.touch(Part.CHEEK, Aim.part(0, Part.TIP, 1), B.toward(-.85, .12), 0, .8);
                B.pause(.8);
                B.face("closed");
                for (int i = 0; i < 2; i++) {
                    B.lean(.4, .06 * k, .05 * k, -.05 * k, .05, 0, 0);
                    B.pause(.5);
                    B.lean(.4, -.04 * k, 0, .05 * k, .02, 0, 0);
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

    /** Its muzzle to the sky, for the first time. */
    private static final class Howl {
        private static final class Cues { int there; boolean shown, tried, more, last, both, near; }
        private record By(double cost, Frame frame, double[] at, double h) {}

        /** At her side, a little ahead, and turned a little to her. */
        private static By by(Land land, Figure a, Figure b, Frame at) {
            By best = null;
            for (int m : new int[]{1, -1}) for (double turn : new double[]{-.45, -.8}) {
                Frame f = at.side(m);
                double[] q = f.at(-(a.wide("walk") + b.wide("walk") + .55), 0, -a.length * .10);
                double h = f.heading(turn), cost = Math.abs(turn) * .3 + fits(land, b, "idle", q, h);
                if (cost < NO) cost += level(land, a, f.middle(), f.h(), b, q, h, 0, .9);
                if (cost < NO && (best == null || cost < best.cost)) best = new By(cost, f, q, h);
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
            for (Spot s : spots.subList(0, Math.min(24, spots.size()))) {
                By o = by(c.land(), a, b, s.frame());
                Ways ways = ways(c, o.frame.middle(), s.h(), o.at, o.h, 1.7);
                if (ways != null && ways.after() != 0 && clear(c, ways)) return stage(c, o, ways);
            }
            return null;
        }
        /** So long, its head going further back the longer it is. */
        private static void howls(Doer d, double seconds, double high) {
            d.away(.4);
            d.face("fear");
            d.nod(-.10, .35);
            d.pause(.35);
            d.nod(.62 * high, .6);
            d.lean(.6, 0, .05 * d.body.scale, .05 * d.body.scale, .12, 0, 0);
            d.pause(.55);
            d.gape(.26, .3);
            d.face("howl");
            d.pause(seconds * .55);
            d.nod(.78 * high, .7);
            d.gape(.20, .5);
            d.pause(seconds * .45);
            d.gape(0, .4);
            d.nod(0, .8);
            d.upright(.7);
            d.face("tame");
            d.pause(.6);
        }
        private static Stage stage(Cast c, By o, Ways ways) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Figure b = B.body;
            Frame f = o.frame;
            return new Stage(c.land(), A, B, () -> {
                ways.first(A);
                A.side = f.m();
                sits(A);
                cue.there++;
                A.look(Aim.eyes(1), 1, .4);
                A.until(() -> cue.there > 1, 40);
                A.pause(.8);
                howls(A, 2.4, 1);
                cue.shown = true;
                A.look(Aim.eyes(1), 1, .5);
                A.until(() -> cue.tried, 20);
                A.face("joy");
                A.tilt(.24 * f.m(), .35);
                A.pause(1);
                A.tilt(0, .35);
                A.pause(.4);
                howls(A, 2, 1);
                cue.more = true;
                A.look(Aim.eyes(1), 1, .5);
                A.until(() -> cue.last, 20);
                A.face("joy");
                A.wag(.2, .5, 4);
                A.pause(.9);
                A.wag(0, .5);
                A.away(.4);
                cue.both = true;
                howls(A, 3.4, 1.05);
                A.look(Aim.eyes(1), .95, .5);
                A.face("joy");
                A.until(() -> cue.near, 12);
                A.away(.4);
                A.lean(.8, 0, -.06, 0, -.06, 0, 0);
                A.tip(Aim.bone(1, "head", 0, b.headWide() * .85 + .05, 0), f.way(-.7, -.8, -.6), .8);
                A.pause(1);
                A.face("closed");
                A.cue(Cue.MURMUR, 1);
                licks(A, 4);
                A.pause(.5);
                A.face("tame");
                A.release(.8);
                A.upright(.8);
                A.pause(1);
            }, () -> {
                ways.second(B);
                B.side = f.m();
                B.look(Aim.eyes(0), 1, .4);
                B.face("joy");
                B.wag(.45, .3, 10);
                B.pause(.3);
                sits(B);
                cue.there++;
                B.until(() -> A.n[Take.NOD] > .3, 30);
                B.wag(.1, .3);
                B.face("fear");
                B.tilt(-.30, .35);
                B.pause(1.2);
                B.tilt(.26, .4);
                B.pause(1.1);
                B.tilt(0, .3);
                B.until(() -> cue.shown, 12);
                B.face("joy");
                B.pause(.5);
                B.away(.3);
                B.play("baby_howl", .3, 1, .3, "idle", .4);
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.5, .3, 11);
                cue.tried = true;
                B.pause(.5);
                sits(B);
                B.until(() -> cue.more, 20);
                B.pause(.3);
                B.away(.3);
                // more breath this time
                B.lean(.7, 0, .06 * b.scale, .10 * b.scale, .10, 0, 0);
                B.pause(.8);
                howls(B, 1.1, .8);
                cue.last = true;
                B.face("joy");
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.55, .3, 12);
                B.until(() -> cue.both, 10);
                B.pause(.7);
                B.wag(0, .4);
                howls(B, 2.5, 1.05);
                B.face("joy");
                B.look(Aim.eyes(0), 1, .3);
                B.wag(.55, .3, 12);
                B.pause(.3);
                B.set("idle", .4);
                B.pause(.3);
                bounces(B, 2);
                // up to her chest
                double[] near = f.at(-(A.body.breast() + b.breast() + .16), 0, -reach(A.body, "sit") * .72);
                double turn = wrap(f.heading(-.15) - B.heading());
                steps(B, near[0], near[2], B.heading() + turn, 1.1);
                B.away(.4);
                B.face("closed");
                cue.near = true;
                B.lean(.5, .05 * b.scale, -.04 * b.scale, 0, .03, 0, .08);
                B.pause(3);
                B.upright(.4);
                B.face("joy");
                B.look(Aim.eyes(0), .9, .4);
                B.pause(1);
            });
        }
    }
}
