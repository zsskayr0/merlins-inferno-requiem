package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Manner.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * How two of an owner's meet for the first time, of whatever kinds they are. The first is the one that makes something of it, by what it is like; the second
 * is the one that is met, on its way to their owner.
 */
final class Meetings {
    private Meetings() {}

    static Stage plan(Scene scene, Cast given) {
        double[] you = given.owner();
        if (you == null || given.land().room(you[0], you[1]) < .8) return null;
        Cast c = new Cast(given.land(), given.a(), given.b(), given.atA(), given.atB(), false, new double[]{you[0], you[1], 1}, given.seed(), given.careful());
        return switch (scene) {
            case GUARD -> Guarding.plan(c, false);
            case DISPUTE -> Guarding.plan(c, true);
            case CIRCLE -> Circling.plan(c);
            case HIDE -> Hiding.plan(c);
            case GREET -> Greeting.plan(c);
            default -> null;
        };
    }

    /**
     * The first of them in which nobody walks over their owner and the two keep out of each other, or the one in which they do so least. Each is played
     * through to know: null when all of them walk over their owner.
     */
    private static Stage first(Cast c, List<Supplier<Stage>> all) {
        Supplier<Stage> best = null;
        int least = Integer.MAX_VALUE;
        for (Supplier<Stage> one : all) {
            Take take = one.get().play(false);
            int on = take == null ? -1 : over(c, take);
            if (on < 0) continue;
            int n = on * 4 + into(c, take);
            if (n >= least) continue;
            least = n;
            best = one;
            if (n == 0) break;
        }
        return best == null ? null : best.get();
    }
    /** How much their tails sweep over their owner; less than none if one walks right over them. */
    private static int over(Cast c, Take take) {
        int n = 0;
        for (int i = 0; i < 2; i++) {
            Figure who = i == 0 ? c.a() : c.b();
            double[][] all = who.print("idle");
            // where it stands on them to begin with, it has yet to step off
            double tail = who.hips("idle")[2] + .6;
            boolean off = false;
            for (int f = 0; f < take.frames; f += 4) {
                boolean on = false;
                double[] q = turned(-take.number(i, Take.H, f), of(c.owner()[0] - take.number(i, Take.X, f), 0, c.owner()[1] - take.number(i, Take.Z, f)));
                for (double[] p : all) if (p[2] < 1.9 && Math.abs(p[0] - q[0]) < .5 && Math.abs(p[1] - q[2]) < .5) {
                    if (p[1] < tail) on = true;
                    else n++;
                }
                if (on && (off || f > 160)) return -1;
                off |= !on;
            }
        }
        return n;
    }
    /** How much the two stand in each other, all through it; their snouts may meet. */
    private static int into(Cast c, Take take) {
        List<double[]> a = rump(c.a()), b = rump(c.b());
        double far = (c.a().length + c.b().length) * .75;
        int n = 0;
        for (int f = 0; f < take.frames; f += 4) {
            double dx = take.number(0, Take.X, f) - take.number(1, Take.X, f), dz = take.number(0, Take.Z, f) - take.number(1, Take.Z, f);
            if (dx * dx + dz * dz > far * far) continue;
            double h = take.number(0, Take.H, f) - take.number(1, Take.H, f), s = Math.sin(h), k = Math.cos(h);
            double[] to = turned(-take.number(1, Take.H, f), of(dx, 0, dz));
            for (double[] p : a) {
                double x = to[0] + k * p[0] + s * p[1], z = to[2] - s * p[0] + k * p[1];
                for (double[] q : b) if (Math.abs(q[0] - x) < .4 && Math.abs(q[1] - z) < .4) n++;
            }
        }
        return n;
    }
    private static List<double[]> rump(Figure a) { return java.util.Arrays.stream(a.print("idle")).filter(p -> p[1] > .9 - nose(a)).toList(); }
    private static Stage stage(Cast c, Doer a, Doer b, Runnable first, Runnable second) {
        a.shuns = b.shuns = List.of(new Land.Round(c.owner()[0], c.owner()[1], .3));
        return new Stage(c.land(), a, b, first, second);
    }

    // ---- what more than one of them needs

    private static double nose(Figure a) { return -a.snout("idle")[2]; }
    private static double[] flat(double[] at) { return of(at[0], 0, at[1]); }
    private static List<Land.Round> about(Figure a, double[] at, double h) { return rounds(a, "idle", at[0], at[2], h, room(a)); }
    private static double[] behind(double[] tip, double h, double far) {
        double[] f = heading(h, 0);
        return of(tip[0] - f[0] * far, 0, tip[2] - f[2] * far);
    }
    private static void steps(Doer d, double[] to, double h, double seconds) {
        double[] f = heading(d.heading(), 0);
        double x = to[0] - d.x(), z = to[2] - d.z();
        d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], wrap(h - d.heading()), seconds);
    }
    /** Along a way without dawdling: the further it is the brisker it goes, up to {@code most} times its walk. */
    private static void comes(Doer d, List<double[]> way, double[] to, double h, double least, double most, double brakes) {
        double walk = d.body.pace("walk"), far = Place.length(way) + (way.size() > 1 ? 0 : Math.hypot(to[0] - d.x(), to[2] - d.z()));
        arrive(d, way, to, h, clamp(far / 5, walk * least, walk * most), brakes);
    }
    /** Straight on or back, and as it was. */
    private static void moves(Doer d, double ahead, double seconds) { d.shift(ahead, 0, 0, seconds); }
    /** How low the head of the one has to come, and how high that of the other, for them to be brow to brow or snout to snout: what is right for both. */
    private static double between(Doer d, Doer o) {
        double a = d.body.snout("idle")[1] + d.n[Take.Y], b = o.body.snout("idle")[1] + o.n[Take.Y];
        // a long neck goes down further than a short one comes up
        double low = Math.min(a, b), high = Math.max(a, b);
        return low + Math.min((high - low) * .3, .5);
    }
    private static double large(Figure a) { return clamp(a.length / 8, .6, 2); }

    // ---- what each of them says, in its own way

    /** All ears. */
    private static void eager(Doer d) { d.face(of(d.body) == WYVERN ? "wild" : "keen"); }
    /** Something new is coming. */
    private static void notices(Doer d) {
        int it = 1 - d.which;
        d.look(Aim.eyes(it), 1, .3);
        eager(d);
        d.nod(.12, .3);
        d.lean(.3, 0, .10, .06, .05, 0, 0);
        d.pause(.6);
        d.nod(0, .4);
        d.upright(.4);
    }
    /** As large and as dangerous as it can look. It stays so until it {@link #settles}. */
    private static void bristles(Doer d) {
        d.face("anger");
        switch (of(d.body)) {
            case WYVERN -> d.set("threat_wings", .45);
            case HYDE -> d.set("guard", .3);
            case KRANDAL -> {
                d.set("threat", .4);
                d.tail(.5, .4);
            }
        }
        d.cue(Cue.GROWL, 1.6);
    }
    private static void settles(Doer d) {
        d.set("idle", .7);
        d.tail(0, .8);
        d.upright(.7);
        d.gape(0, .4);
        d.face("calm");
    }
    /** Teeth, on the air before the other one's nose. */
    private static void warns(Doer d) {
        double k = large(d.body);
        d.cue(Cue.GROWL, .5);
        d.lean(.16, 0, .05, .14 * k, .04, 0, 0);
        d.gape(.5, .16);
        d.pause(.22);
        d.lean(.10, 0, -.10, -.34 * k, -.07, 0, 0);
        d.pause(.12);
        d.gape(0, .06);
        d.cue(Cue.CLACK, .1);
        d.pause(.24);
        d.lean(.4, 0, 0, 0, 0, 0, 0);
        d.pause(.35);
    }
    /** Back out of reach of that. */
    private static void flinches(Doer d, double back) {
        d.face("fear");
        d.lean(.12, 0, .04, .22, .07, 0, 0);
        d.nod(.12, .14);
        moves(d, -back, .55);
        d.upright(.4);
        d.nod(0, .4);
    }
    /** As low as it goes on its feet. */
    private static double crouch(Doer d) { return of(d.body) == KRANDAL ? .18 * d.body.scale : of(d.body) == HYDE ? .42 * d.body.scale : .50 * large(d.body); }
    /** It means no harm: small, and its eyes elsewhere. */
    private static void appeases(Doer d) {
        d.face("sad");
        d.look(Aim.at(d.spot(nose(d.body) + 1.2, 1.5, .1)), .95, .6);
        double low = crouch(d);
        d.lean(.8, 0, -low, .05, -.10, 0, 0);
        d.nod(-.22, .7);
        d.tail(-.2, .6);
        d.cue(Cue.WHINE, 1.1);
        d.pause(1.1);
    }
    private static void rises(Doer d) {
        d.upright(.8);
        d.nod(0, .7);
        d.tail(0, .8);
        d.face("tame");
    }
    /** What is that? */
    private static void wonders(Doer d, int side) {
        eager(d);
        d.tilt(.30 * side, .28);
        d.cue(Cue.CHIRP, .5);
        d.pause(.7);
        d.tilt(-.20 * side, .32);
        d.pause(.5);
        d.tilt(0, .3);
    }
    /** Its nose goes over something, up and down and along it. {@code way}: how it comes to that; {@code by}: how far to either side it goes. */
    private static void sniffs(Doer d, double[] at, double[] way, double by, int times) {
        double[] f = heading(d.heading(), 0);
        d.cue(Cue.SNIFF, .5 * times + .4);
        for (int i = 0; i < times; i++) {
            double s = (i % 2 == 0 ? 1 : -1) * by, y = (i % 3 - 1) * .12;
            d.tip(Aim.at(at[0] - f[2] * s, at[1] + y, at[2] + f[0] * s), way, i == 0 ? .5 : .32);
            d.pause(i == 0 ? .75 : .45);
            d.nod(-.05, .12);
            d.pause(.12);
            d.nod(0, .12);
        }
    }
    /** That will do, then: a breath out through its nose. */
    private static void snorts(Doer d) {
        d.cue(Cue.SNORT, .4);
        d.nod(.10, .14);
        d.pause(.18);
        d.nod(-.08, .14);
        d.pause(.25);
        d.nod(0, .3);
    }
    /** Hello. */
    private static void hails(Doer d) {
        d.face("joy");
        switch (of(d.body)) {
            case WYVERN -> d.play("greet_bow", .4, 1.15, .3, "idle", .5);
            case HYDE -> d.play("greet", .2);
            case KRANDAL -> {
                d.nod(.14, .5);
                d.cue(Cue.RUMBLE, 1);
                d.pause(1);
                d.nod(-.06, .5);
                rattles(d, .8);
                d.nod(0, .4);
            }
        }
    }
    private static void roars(Doer d) {
        d.face("anger");
        String clip = of(d.body) == WYVERN ? "roar_low" : "roar";
        d.set(clip, .3, 1.1);
        d.pause(.6);
        d.cue(Cue.ROAR, 1.2);
        d.pause(d.seconds(clip) / 1.1 - .75);
        d.set("idle", .5);
    }
    /** Snout to snout with the other, who does the same: {@code far} is how much of the way between their snouts is this one's. */
    private static void noses(Doer d, Doer o, double seconds) {
        double[] f = heading(d.heading(), 0), g = heading(o.heading(), 0);
        double y = between(d, o), mine = nose(d.body), its = nose(o.body);
        double[] p = of(d.x() + f[0] * mine, y, d.z() + f[2] * mine), q = of(o.x() + g[0] * its, y, o.z() + g[2] * its), m = mix(p, q, .5);
        double down = d.body.snout("idle")[1] + d.n[Take.Y] - y;
        d.lean(.6, 0, clamp(-down * .25, -.4, .1), -.10, clamp(-down * .04, -.08, .02), 0, 0);
        d.tip(Aim.at(m[0] - f[0] * .06, y, m[2] - f[2] * .06), d.toward(0, clamp(-down * .22, -.45, .2)), .7);
        d.cue(Cue.SNIFF, seconds * .6);
        d.pause(seconds * .5);
        d.nod(.05, .35);
        d.pause(seconds * .25);
        d.nod(-.03, .35);
        d.pause(seconds * .25);
        d.nod(0, .3);
        d.release(.6);
        d.upright(.6);
    }

    // ---- one that does not let the other come any nearer

    private static final class Guarding {
        private static final class Cues { boolean comes, set, warned, low, sniffed; int bristles, met, pushes; boolean over; }
        /** Where the first stands with their owner behind it, and the second before it. */
        private record Line(double cost, Frame at, double[] halt, Ways ways) {}
        private final Cast c;
        private final Figure a, b;
        /** Blocks between their snouts when the first says stop; how far the second then backs off; and how near each other brow to brow. */
        private final double gap, back, press;
        private final boolean fights, wins;
        private final Cues cue = new Cues();

        private Guarding(Cast c, boolean fights) {
            this.c = c;
            this.fights = fights;
            a = c.a();
            b = c.b();
            double k = (large(a) + large(b)) / 2;
            gap = 1.6 + 1.3 * k;
            back = .7 + .5 * k;
            press = (of(a) == HYDE && of(b) == HYDE ? -.28 : -.42) * (a.headWide() + b.headWide());
            // who is there for its owner has more to lose; only one that weighs much more gets the better of it
            wins = b.length < a.length * 1.6;
        }
        static Stage plan(Cast c, boolean fights) {
            Guarding g = new Guarding(c, fights);
            return first(c, g.find());
        }
        private double from() { return nose(a) + gap + nose(b); }
        private List<Supplier<Stage>> find() {
            Land land = c.land();
            double[] you = c.owner();
            double to = headingOf(c.atB()[0] - you[0], c.atB()[1] - you[1]), off = a.hips("idle")[2] + (of(a) == WYVERN ? 2.6 * large(a) : .9) + (fights && !wins ? 1 + .8 * (large(a) + large(b)) / 2 : 0), side = a.wide("walk") * .45 + 1.1; // behind its wings, when they open
            List<Line> all = new ArrayList<>();
            for (int i = 0; i < 21; i++) for (int m : new int[]{1, -1}) for (double more : new double[]{0, 1.2, 2.4}) for (double out : new double[]{0, .9}) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * .3, h = to + turn;
                double[] w = new Frame(0, 0, 0, h, m).way(side + out, 0, off + more);
                Frame f = new Frame(you[0] - w[0], 0, you[1] - w[2], h, m);
                double[] halt = f.at(0, 0, -from()), away = f.at(0, 0, -from() - back - (fights ? 2 : 0));
                double cost = fits(land, a, "idle", f.middle(), h) + fits(land, b, "idle", halt, h + Math.PI) + fits(land, b, "idle", away, h + Math.PI);
                if (cost < NO && fights) cost += fits(land, a, "idle", f.at(0, 0, -gap / 2), h) + fits(land, b, "idle", f.at(0, 0, -from() + gap / 2), h + Math.PI)
                        + 3 * level(land, a, f.middle(), h, b, halt, h + Math.PI, 0, 1.2);
                if (cost < NO) all.add(new Line(cost + Math.abs(turn) * 1.4 + more * .3 + out * .3 + Math.hypot(f.x() - c.atA()[0], f.z() - c.atA()[1]) * .06, f, halt, null));
            }
            all.sort(Comparator.comparingDouble(Line::cost));
            List<Supplier<Stage>> out = new ArrayList<>();
            for (Line l : all.subList(0, Math.min(120, all.size()))) {
                if (out.size() == 24) break;
                Ways w = Ways.find(c, l.at.middle(), l.at.h(), l.halt, l.at.h() + Math.PI, Math.max(room(a), room(b)));
                if (w != null) out.add(() -> stage(new Line(l.cost, l.at, l.halt, w)));
            }
            return out;
        }

        private Stage stage(Line l) {
            Doer A = c.first("idle"), B = c.second();
            double h = l.at.h();
            double[] you = of(c.owner()[0], c.land().at(c.owner()[0], c.owner()[1]) + 1.5, c.owner()[1]);
            return Meetings.stage(c, A, B, () -> {
                A.side = l.at.m();
                A.pause(.5);
                notices(A);
                // whoever is in the other's way lets it by
                if (l.ways.after() == 0) A.until(() -> cue.comes, 40);
                comes(A, l.ways.one(), l.at.middle(), h, 1.4, 2.8, 4);
                A.look(Aim.eyes(1), 1, .25);
                bristles(A);
                cue.set = true;
                A.until(() -> cue.comes, 40);
                A.pause(1.1);
                if (fights) fights(A, B);
                else {
                    A.set("idle", .2);
                    warns(A);
                    cue.warned = true;
                    warns(A);
                    bristles(A);
                    A.until(() -> cue.low, 12);
                    A.pause(1.1);
                    settles(A);
                    A.pause(.6);
                    // well then: who are you?
                    double[] p = l.at.at(0, 0, -back * .9);
                    A.go(new double[]{p[0], p[2]}, h, A.body.pace("walk"));
                    double[] f = heading(B.heading(), 0), nape = of(B.x() + f[0] * nose(b) * .82, B.body.head("idle")[1] + B.n[Take.Y] - .1, B.z() + f[2] * nose(b) * .82);
                    double[] mine = A.spot(nose(a), 0, 0);
                    double[] on = heading(h, 0);
                    double far = (nape[0] - mine[0]) * on[0] + (nape[2] - mine[2]) * on[2] - .9 - b.headWide();
                    if (far > .3) moves(A, far * .8, .6 + far * .25);
                    double y = Math.min(nape[1], between(A, B) + .3);
                    double[] own = A.spot(nose(a) + .15, 0, 0);
                    A.lean(.5, 0, -.12, -.10, -.03, 0, 0);
                    sniffs(A, of(own[0], y, own[2]), A.toward(0, -.18), .18 * large(b), 4);
                    A.release(.5);
                    A.upright(.5);
                    snorts(A);
                    cue.sniffed = true;
                }
                A.look(Aim.at(you), .9, .6);
                A.face("calm");
                A.pause(1.3);
                A.look(Aim.eyes(1), .7, .6);
                A.pause(1.2);
                A.away(.7);
                A.face("tame");
                A.pause(.8);
            }, () -> {
                B.pause(.2);
                B.look(Aim.at(you), .7, .5);
                if (l.ways.after() == 1) B.until(() -> cue.set, 40);
                comes(B, l.ways.two(), l.halt, h + Math.PI, 1, 2, 2.4);
                cue.comes = true;
                B.look(Aim.eyes(0), 1, .25);
                if (fights) {
                    B.until(() -> cue.set, 40);
                    fights(B, A);
                    return;
                }
                B.until(() -> cue.warned, 40);
                flinches(B, back);
                B.pause(.3);
                appeases(B);
                cue.low = true;
                B.until(() -> cue.sniffed, 30);
                B.pause(.4);
                rises(B);
                B.look(Aim.eyes(0), .8, .6);
                B.pause(1);
                of(b).shakes(B);
                B.pause(1);
            });
        }

        private void met(Doer d) {
            int all = (cue.met++ / 2 + 1) * 2;
            d.until(() -> cue.met >= all, 15);
        }
        /** Neither has any mind to be the one that looks away. */
        private void fights(Doer d, Doer o) {
            boolean first = d.which == 0, wins = this.wins == first;
            if (!first) {
                d.pause(.4);
                bristles(d);
            }
            d.pause(first ? 1.9 : 1.5);
            // each snaps, and the other throws its head back from it
            for (int i = 0; i < 2; i++) {
                if ((i == 0) == first) {
                    d.set("idle", .2);
                    warns(d);
                    bristles(d);
                } else {
                    d.pause(.3);
                    d.lean(.12, 0, .05, .20, .06, 0, 0);
                    d.nod(.14, .12);
                    d.pause(.45);
                    d.lean(.3, 0, 0, 0, 0, 0, 0);
                    d.nod(0, .3);
                    d.pause(.3);
                }
                met(d);
            }
            // brow against brow, and all their weight behind it
            d.set("idle", .25);
            d.tail(.2, .4);
            double y = between(d, o), h = first ? d.heading() : o.heading(), k = large(d.body);
            double[] f = heading(h, 0), at = first ? d.spot(nose(a) + gap / 2, 0, 0) : o.spot(nose(a) + gap / 2, 0, 0);
            double down = d.body.snout("idle")[1] + d.n[Take.Y] - y;
            met(d);
            moves(d, gap / 2 - press / 2, .75);
            d.away(.2);
            double shoved = 0;
            for (int i = 0; i < 4; i++) {
                double push = i % 2 == 0 == first ? 1 : -1;
                if (i == 3) push = wins ? 1.6 : -1.6;
                if (i == 0) push *= .6;
                double to = .26 * push * (first ? 1 : -1);
                double[] mid = of(at[0] + f[0] * (shoved + to), y, at[2] + f[2] * (shoved + to));
                d.lean(.30, 0, clamp(-down * .25, -.45, .05) - .05, -.20 * push * k, -.05 - .02 * push, -.05 * push, 0);
                d.touch(Part.BROW, Aim.at(mid), d.toward(0, -.45), .12 * (i % 2 == 0 ? 1 : -1), .3);
                if (push > 0) {
                    d.cue(Cue.THUD, .1);
                    d.cue(Cue.GROWL, .7);
                }
                d.pause(.75);
                met(d);
            }
            d.release(.35);
            if (wins) {
                d.upright(.4);
                d.look(Aim.eyes(o.which), 1, .3);
                moves(d, .5 * k, .6);
                roars(d);
                cue.over = true;
                if (first) {
                    d.pause(.4);
                    // and back to where its owner is
                    moves(d, -gap / 2 - press * .5 - .5 * k + .2, 1.3);
                    settles(d);
                } else {
                    d.pause(1.2);
                    settles(d);
                    d.pause(2);
                }
            } else {
                flinches(d, gap / 2 + .8 * k);
                d.look(Aim.eyes(o.which), .8, .3);
                appeases(d);
                d.until(() -> cue.over, 10);
                d.pause(.8);
                d.over(-.3, .4, 1.0, 1.3);
                d.look(Aim.at(d.spot(6, 0, .5)), .6, .5);
                d.pause(1.3);
                rises(d);
                snorts(d);
                d.look(Aim.eyes(o.which), .7, .6);
                d.pause(1.4);
            }
        }
    }

    // ---- one that has to know all about the other

    private static final class Circling {
        private static final class Cues { boolean begins, tail, front, done; }
        private record Stop(double[] at, double h, double[] nose) {}
        private record Round(double cost, Frame it, List<Stop> stops) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            List<Round> all = new ArrayList<>();
            double n = nose(a), before = -nose(b) * .30;
            double[] end = b.tail("idle", b.tails()), hips = b.hips("idle");
            for (Spot s : seek(c.atB()[0], c.atB()[1], c.seed(), 9, 260, (x, z, h) -> fits(land, b, "idle", x, z, h, false) + Math.abs(wrap(h - headingOf(c.atA()[0] - x, c.atA()[1] - z))) * .8)) for (int m : new int[]{1, -1}) {
                Frame f = s.frame().side(m);
                // its shoulder, the end of its tail, its other flank, and its face
                List<Stop> stops = new ArrayList<>();
                double cost = s.cost();
                double[][] noses = {{edge(b, before) + .5, before, Math.PI / 2 - .35}, {edge(b, end[2] * .9) + (of(b) == WYVERN ? 2.3 : 1.3), end[2] * .9, Math.PI / 2 + .3}, {-edge(b, hips[2]) - .6, hips[2], -Math.PI / 2 - .3}, {0, -nose(b) - .55, Math.PI}};
                for (double[] q : noses) {
                    Stop best = null;
                    for (double t : new double[]{0, .3, -.3, .6}) {
                        // which way it is heading when its nose comes to that: nose inward
                        double h = f.heading(q[2] + (q[2] == Math.PI ? t * .8 : t));
                        double[] tip = f.at(q[0], 0, q[1]), at = behind(tip, h, n);
                        double here = fits(land, a, "idle", at, h) + Math.abs(t);
                        if (here >= NO || !clear(b, f, a, at, h)) continue;
                        cost += here;
                        best = new Stop(at, h, tip);
                        break;
                    }
                    if (best == null && (stops.isEmpty() || stops.size() == 3)) break;
                    if (best == null) cost += 6; // without that, then
                    stops.add(best);
                }
                if (stops.size() == 4) all.add(new Round(cost + Math.hypot(stops.getFirst().at[0] - c.atA()[0], stops.getFirst().at[2] - c.atA()[1]) * .12, f, stops));
            }
            all.sort(Comparator.comparingDouble(Round::cost));
            List<Supplier<Stage>> out = new ArrayList<>();
            for (Round r : all.subList(0, Math.min(16, all.size()))) {
                List<double[]> to = c.way(b, c.atB(), r.it.middle(), r.it.h(), about(a, flat(c.atA()), c.atA()[2]));
                if (to == null) continue;
                List<Land.Round> shun = new ArrayList<>(about(b, r.it.middle(), r.it.h()));
                // a tail that ends in fins is as wide there as anywhere
                double[] fins = r.it.at(0, 0, end[2] - .3);
                if (of(b) == WYVERN) shun.add(new Land.Round(fins[0], fins[2], room(b)));
                List<Leg> legs = new ArrayList<>();
                double[] from = c.atA();
                for (Stop s : r.stops) {
                    Leg leg = null;
                    // where there is no walking right up to it, it stops short of it and steps in
                    if (s != null) for (double short_ : new double[]{.7, 1.4, 2.2, 3}) {
                        double[] g = behind(s.at, s.h, short_);
                        List<double[]> way = fits(land, a, "idle", g, s.h) >= NO ? null : c.way(a, from, g, s.h, shun);
                        if (way == null) continue;
                        leg = new Leg(way, g, short_);
                        from = new double[]{g[0], g[2], s.h};
                        break;
                    }
                    if (leg == null && (legs.isEmpty() || legs.size() == 3)) break;
                    legs.add(leg);
                }
                if (legs.size() == 4) out.add(() -> stage(c, r, to, legs));
            }
            return first(c, out);
        }
        /** To so far short of a stop. */
        private record Leg(List<double[]> way, double[] to, double left) {}
        /** How far it goes to its side there, wings and all. */
        private static double edge(Figure b, double back) {
            double most = 0;
            for (double[] p : b.print("idle")) if (Math.abs(p[1] - back) < .7) most = Math.max(most, Math.abs(p[0]));
            return most;
        }
        private static boolean clear(Figure b, Frame f, Figure a, double[] at, double h) {
            double s = Math.sin(h), k = Math.cos(h), end = a.snout("idle")[2] + .5;
            for (double[] p : a.print("idle")) {
                if (p[1] < end) continue;
                double[] q = turned(-f.h(), of(at[0] + k * p[0] + s * p[1] - f.x(), 0, at[2] - s * p[0] + k * p[1] - f.z()));
                for (double[] o : b.print("idle")) if (Math.abs(o[0] - q[0]) < .55 && Math.abs(o[1] - q[2]) < .55) return false;
            }
            return true;
        }

        private static Stage stage(Cast c, Round r, List<double[]> to, List<Leg> legs) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            int m = r.it.m();
            double brisk = of(c.a()) == KRANDAL ? 1.4 : 1.1;
            return Meetings.stage(c, A, B, () -> {
                A.side = m;
                notices(A);
                wonders(A, 1);
                A.until(() -> cue.begins, 40);
                A.look(Aim.eyes(1), .9, .4);
                for (int i = 0; i < 4; i++) {
                    Stop s = r.stops.get(i);
                    if (legs.get(i) == null) {
                        if (i == 1) cue.tail = true;
                        continue;
                    }
                    A.look(Aim.eyes(1), .8, .5);
                    Leg leg = legs.get(i);
                    comes(A, leg.way, leg.to, s.h, brisk * 1.8, brisk * 3.3, 3.6);
                    A.wag(.18, .5, 5);
                    moves(A, leg.left, .35 + leg.left * .3);
                    if (i == 3) break;
                    A.away(.3);
                    double y = i == 1 ? B.body.tail("idle", B.body.tails())[1] : B.body.body() * 0 + B.body.head("idle")[1] * .62;
                    y = clamp(y, .5, A.body.snout("idle")[1] + .4) + A.n[Take.Y];
                    double[] f = A.toward(0, 0);
                    A.lean(.4, 0, clamp((y - A.body.snout("idle")[1] - A.n[Take.Y]) * .2, -.3, .1), -.06, -.03, 0, 0);
                    sniffs(A, of(s.nose[0] + f[0] * .1, y, s.nose[2] + f[2] * .1), A.toward(0, i == 1 ? -.4 : -.15), .22, i == 0 ? 4 : 3);
                    if (i == 1) {
                        // it moves!
                        cue.tail = true;
                        A.pause(.25);
                        A.face("fear");
                        A.cue(Cue.CHIRP, .3);
                    }
                    A.release(.25);
                    A.upright(.3);
                    moves(A, -leg.left, (i == 1 ? .3 : .5) + leg.left * .2);
                    eager(A);
                    if (i == 0) wonders(A, -1);
                }
                cue.front = true;
                A.look(Aim.eyes(1), .8, .3);
                A.pause(.4);
                noses(A, B, 2.2);
                A.face("joy");
                moves(A, -1, .8);
                hails(A);
                cue.done = true;
                A.wag(0, .8);
                A.away(.7);
                A.face("tame");
                A.pause(1);
            }, () -> {
                B.look(Aim.eyes(0), .7, .5);
                B.pause(.5);
                comes(B, to, r.it.middle(), r.it.h(), 1, 1.8, 2);
                B.look(Aim.eyes(0), .9, .4);
                cue.begins = true;
                B.still = true;
                B.until(() -> cue.tail, 60);
                // only a twitch where it ends in broad fins
                B.wag(of(c.b()) == WYVERN ? .04 : .22, .12, 10);
                if (of(c.b()) != WYVERN) B.tail(.3, .15);
                B.look(Aim.eyes(0), 1, .3);
                B.pause(.7);
                B.wag(0, .4);
                B.tail(0, .6);
                B.cue(Cue.SNORT, .4);
                B.until(() -> cue.front, 60);
                B.still = false;
                B.look(Aim.eyes(0), .8, .4);
                B.pause(.4);
                noses(B, A, 2.2);
                B.face("joy");
                B.until(() -> cue.done, 12);
                snorts(B);
                B.away(.7);
                B.face("tame");
                B.pause(.8);
            });
        }
    }

    // ---- one that would rather not

    private static final class Hiding {
        private static final class Cues { boolean hid, there, soft, dared, out; }
        private record Place2(double cost, Frame you, double[] hides, double hh, double[] comes, double hb) {}

        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double[] you = c.owner();
            double to = headingOf(c.atB()[0] - you[0], c.atB()[1] - you[1]), n = nose(a), k = nose(b);
            List<Place2> all = new ArrayList<>();
            for (int i = 0; i < 21; i++) for (int m : new int[]{1, -1}) {
                double turn = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * .3;
                Frame f = new Frame(you[0], land.at(you[0], you[1]), you[1], to + turn, m);
                // its snout behind their back, and out past them on one side when it dares to
                double hh = f.heading(-.12), hb = f.heading(Math.PI + .10);
                double[] hides = behind(f.at(.35, 0, 1.3), hh, n), dares = behind(f.at(past(a, b), 0, -.35), hh, n), stop = behind(f.at(past(a, b) - .2, 0, -2.6 - .5 * large(b)), hb, k);
                double cost = fits(land, a, "idle", hides, hh) + fits(land, a, "idle", dares, hh) + fits(land, b, "idle", stop, hb);
                if (cost < NO) all.add(new Place2(cost + Math.abs(turn) * 1.2, f, hides, hh, stop, hb));
            }
            all.sort(Comparator.comparingDouble(Place2::cost));
            List<Supplier<Stage>> out = new ArrayList<>();
            for (Place2 p : all) {
                if (out.size() == 12) break;
                List<double[]> one = c.way(a, c.atA(), p.hides, p.hh, about(b, flat(c.atB()), c.atB()[2])), two = one == null ? null : c.way(b, c.atB(), p.comes, p.hb, about(a, p.hides, p.hh));
                if (two != null) out.add(() -> stage(c, p, one, two));
            }
            return first(c, out);
        }
        /** How far to their side the two meet. */
        private static double past(Figure a, Figure b) {
            double most = Math.max(a.headWide(), b.headWide());
            // what of it comes up beside them
            for (double[] p : a.print("idle")) if (p[1] < 1.7 - nose(a) && p[2] < 1.9) most = Math.max(most, Math.abs(p[0]));
            return .58 + most;
        }
        private static Stage stage(Cast c, Place2 p, List<double[]> one, List<double[]> two) {
            Doer A = c.first("idle"), B = c.second();
            Cues cue = new Cues();
            Figure a = c.a(), b = c.b();
            double low = crouch(A), high = clamp(a.snout("idle")[1] - .3, .5, 1.45);
            double[] back = p.you.at(.30, high * .9, .75), out = p.you.at(past(a, b) + .15, high, .30);
            return Meetings.stage(c, A, B, () -> {
                A.side = p.you.m();
                notices(A);
                A.face("fear");
                A.cue(Cue.WHINE, .8);
                moves(A, -.5, .5);
                comes(A, one, p.hides, p.hh, 1.6, 2.8, 3.4);
                A.lean(.5, 0, -low, .08, -.05, 0, 0);
                A.tail(-.25, .5);
                A.tip(Aim.at(back), heading(p.hh, -.10), .6);
                cue.hid = true;
                A.pause(.8);
                // out past them for a look, and back again
                for (int i = 0; i < 2; i++) {
                    A.tip(Aim.at(out), heading(p.hh, -.02), .45);
                    A.lean(.45, .18, -low * .9, -.06, -.03, 0, 0);
                    A.pause(i == 0 ? 1.3 : 1.6);
                    A.tip(Aim.at(back), heading(p.hh, -.10), .16);
                    A.lean(.16, 0, -low * 1.1, .10, -.05, 0, 0);
                    A.cue(Cue.WHINE, .5);
                    A.pause(i == 0 ? 1 : .5);
                }
                A.until(() -> cue.soft, 40);
                A.pause(.4);
                eager(A);
                A.tip(Aim.at(out), heading(p.hh, -.02), .6);
                A.pause(.4);
                A.tilt(.24, .35);
                A.pause(.7);
                A.tilt(0, .35);
                // as far as its neck goes, and not a step further
                double[] f = p.you.at(past(a, b), 0, -.35);
                A.release(.8);
                A.look(Aim.eyes(1), .8, .5);
                steps(A, behind(f, p.hh, nose(a) + .5), p.hh, 1.2);
                A.nod(0, .4);
                double y = between(A, B);
                double[] tip = A.spot(nose(a) + .45, 0, 0);
                sniffs(A, of(tip[0], y, tip[2]), A.toward(0, -.15), .15, 3);
                A.face("fear");
                A.release(.18);
                A.lean(.16, 0, -low, .24, .02, 0, 0);
                A.pause(.9);
                eager(A);
                A.upright(.7);
                steps(A, behind(f, p.hh, nose(a)), p.hh, .8);
                cue.dared = true;
                A.look(Aim.eyes(1), .8, .4);
                A.pause(.3);
                noses(A, B, 2.2);
                A.face("joy");
                A.tail(.1, .6);
                A.wag(.22, .5, 5);
                A.cue(Cue.CHIRP, .5);
                A.pause(.6);
                // back beside them, clear of them with its head turned
                steps(A, behind(f, p.hh, nose(a) + 1.3), p.hh, 1);
                A.look(Aim.at(p.you.at(0, 1.5, 0)), .6, .5);
                A.pause(1.2);
                A.wag(0, .7);
                A.away(.7);
                A.face("tame");
                A.pause(.8);
            }, () -> {
                B.look(Aim.at(p.you.at(0, 1.5, 0)), .8, .5);
                B.until(() -> cue.hid, 40);
                comes(B, two, p.comes, p.hb, 1, 2, 2);
                B.side = p.you.m();
                B.look(Aim.eyes(0), .9, .4);
                B.pause(.6);
                wonders(B, 1);
                // it makes itself small, and waits
                B.face("calm");
                B.lean(.8, 0, of(b) == KRANDAL ? -.12 * b.scale : -.24, 0, -.06, 0, 0);
                B.nod(-.14, .7);
                B.cue(Cue.MURMUR, 1.4);
                B.pause(1.4);
                cue.soft = true;
                B.until(() -> cue.dared, 40);
                double[] f = heading(p.hh, 0), at = p.you.at(past(a, b), 0, -.35), tip = B.spot(nose(b), 0, 0);
                double far = Math.hypot(at[0] - tip[0], at[2] - tip[2]) - .3;
                if (far > .2) moves(B, far, .5 + far * .4);
                noses(B, A, 2.2);
                B.face("joy");
                B.pause(.6);
                snorts(B);
                B.look(Aim.at(p.you.at(0, 1.5, 0)), .8, .5);
                B.pause(1.4);
                B.away(.7);
                B.face("tame");
                B.pause(.6);
            });
        }
    }

    // ---- two that are at ease

    private static final class Greeting {
        static Stage plan(Cast c) {
            Land land = c.land();
            Figure a = c.a(), b = c.b();
            double far = nose(a) + nose(b) + 3, x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
            double line = headingOf(c.atA()[0] - c.atB()[0], c.atA()[1] - c.atB()[1]);
            double[] you = c.owner();
            // the second at a place, the first before it, and neither over their owner
            List<Spot> all = seek(x, z, c.seed(), 13, 520, (px, pz, h) -> {
                Frame f = frame(px, pz, h);
                double[] p = f.at(0, 0, -far);
                for (double t = -a.length * .5; t < far + b.length * .5; t += 1) {
                    double[] q = f.at(0, 0, b.length * .5 - t);
                    if (Math.hypot(q[0] - you[0], q[2] - you[1]) < 2.2) return NO;
                }
                return fits(land, b, "idle", px, pz, h, false) + fits(land, a, "idle", p, h + Math.PI) + fits(land, a, "idle", f.at(0, 0, -far + 1.4), h + Math.PI)
                        + level(land, a, p, h + Math.PI, b, f.middle(), h, 0, 1.2) + Math.abs(wrap(h - line)) * .7;
            });
            List<Supplier<Stage>> out = new ArrayList<>();
            for (Spot s : all.subList(0, Math.min(40, all.size()))) {
                if (out.size() == 12) break;
                double[] p = s.frame().at(0, 0, -far);
                Ways w = Ways.find(c, p, s.h() + Math.PI, s.frame().middle(), s.h(), Math.max(room(a), room(b)));
                if (w != null) out.add(() -> stage(c, w));
            }
            return first(c, out);
        }
        private static Stage stage(Cast c, Ways w) {
            Doer A = c.first("idle"), B = c.second();
            int[] met = {0};
            double[] you = of(c.owner()[0], c.land().at(c.owner()[0], c.owner()[1]) + 1.5, c.owner()[1]);
            return Meetings.stage(c, A, B, () -> does(A, B, w, met, you), () -> does(B, A, w, met, you));
        }
        private static void does(Doer d, Doer o, Ways w, int[] met, double[] you) {
            boolean first = d.which == 0;
            if (first) {
                notices(d);
                w.first(d);
            } else w.second(d);
            both(d, met, 2);
            d.look(Aim.eyes(o.which), .9, .4);
            d.pause(first ? .2 : 1.1);
            hails(d);
            both(d, met, 4);
            d.look(Aim.eyes(o.which), .8, .3);
            moves(d, 1.32, 1.4);
            both(d, met, 6);
            d.face("calm");
            noses(d, o, 2.6);
            if (first) {
                d.cue(Cue.MURMUR, 1);
                d.pause(.4);
            } else d.pause(.7);
            snorts(d);
            moves(d, -.9, .9);
            d.look(Aim.at(you), .8, .5);
            d.face("joy");
            d.wag(.2, .5, 4);
            d.pause(1.5);
            d.wag(0, .7);
            d.away(.7);
            d.face("tame");
            d.pause(.8);
        }
        private static void both(Doer d, int[] met, int all) {
            met[0]++;
            d.until(() -> met[0] >= all, 40);
        }
    }
}
