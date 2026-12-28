package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.ArrayList;
import java.util.List;

/**
 * How two of one species become a couple. The first bows to the other and opens its wings, as its species does; she looks away, looks again, and
 * answers it with her own. They go round each other, open their wings together, and then come up brow to brow, and one of them grooms the other's neck.
 * Where there is no room to go round they stay face to face for all of it, and where there is none for their wings they bow and come up to each other.
 */
final class WyvernCourtship {
    /** What each tells the other by where it has got to. */
    private static final class Cues {
        int there;
        boolean shown, turned, answered, round, met;
        final int[] at = new int[2];
    }
    /** Blocks between their snouts while they show themselves, and height that is in the way of a wing. */
    private static final double GAP = 3.4, CLOSE = 1.5, LOW = 1;
    private final Cast c;
    private final Land land;
    private final Figure a, b;
    /** How far apart their lines are; from the middle of one to that of the other when they show themselves, brow to brow, and neck by neck. */
    private final double lane, near, deep, reach;
    private final Cues cue = new Cues();

    private WyvernCourtship(Cast c) {
        this.c = c;
        land = c.land();
        a = c.a();
        b = c.b();
        double sa = -a.snout("idle")[2], sb = -b.snout("idle")[2];
        lane = WyvernScenes.lanes(a, b);
        reach = sa + sb;
        near = reach * .93;
        deep = sa * .86 - b.neck("idle", 3)[2];
    }

    /** How much of it there is room for. */
    private enum Room { ROUND, FACING, CLOSE }
    private double far(Room room) { return reach + (room == Room.CLOSE ? CLOSE : GAP); }
    /** The place of the second, and that of the first before it, with how much of the scene there is room for. */
    private record Floor(double cost, Frame frame, double[] first, Room room) {}

    static Stage plan(Cast c) {
        WyvernCourtship p = new WyvernCourtship(c);
        double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
        for (Room room : Room.values()) {
            List<Spot> spots = seek(x, z, c.seed(), 16, room == Room.ROUND ? 500 : 700, (px, pz, h) -> {
                Floor f = p.floor(px, pz, h, room);
                return f == null ? NO : f.cost;
            });
            for (Spot s : spots.subList(0, Math.min(10, spots.size()))) {
                Floor f = p.floor(s.x(), s.z(), s.h(), room);
                Ways ways = Ways.find(c, f.first, s.h() + Math.PI, f.frame.middle(), s.h(), 2.4);
                if (ways != null && clear(c.land(), c.a(), c.atA(), ways.one(), ways.faces()) && clear(c.land(), c.b(), c.atB(), ways.two(), ways.turns())) return p.stage(f, ways);
            }
        }
        return null;
    }
    /** Whether nothing of it, wings and tail and all, goes through what stands along a way, as it turns to it and out of it too. */
    static boolean clear(Land land, Figure who, double[] from, List<double[]> way, double h) {
        if (land.flat()) return true;
        double turn = way.size() > 1 ? Line.turns(from, from[2], way) : 0, faces = from[2] + turn;
        double[] end = {from[0], from[1]};
        for (int i = 0; i <= 5; i++) if (touches(land, who, from[0], from[1], from[2] + turn * i / 5)) return false;
        if (way.size() > 1) {
            List<double[]> stops = new ArrayList<>(Line.stops(way));
            stops.addFirst(of(from[0], from[1], faces));
            stops.add(of(way.getLast()[0], way.getLast()[1], h));
            Line line = Line.through(stops);
            for (double u = 0; u < line.length; u += .7) {
                double[] p = line.at(u), q = line.at(u - .25), r = line.at(u + .25);
                faces = headingOf(r[0] - q[0], r[1] - q[1]);
                if (touches(land, who, p[0], p[1], faces)) return false;
            }
            end = way.getLast();
        }
        double left = wrap(h - faces);
        for (int i = 1; i <= 4; i++) if (touches(land, who, end[0], end[1], faces + left * i / 4)) return false;
        return true;
    }
    private static boolean touches(Land land, Figure who, double x, double z, double h) {
        double s = Math.sin(h), c = Math.cos(h);
        for (double[] p : who.print("idle")) if (land.thing(x + c * p[0] + s * p[1], z - s * p[0] + c * p[1]) > 0) return true;
        return false;
    }
    private Floor floor(double x, double z, double h, Room room) {
        double far = far(room);
        boolean wings = room != Room.CLOSE;
        Floor best = null;
        for (int m : new int[]{1, -1}) {
            Frame f = new Frame(x, 0, z, h, m);
            double[] p = f.at(-lane, 0, -far);
            double cost = shows(b, f.middle(), h, wings) + shows(a, p, h + Math.PI, wings);
            if (cost < NO) cost += fits(land, a, "idle", ahead(p, h + Math.PI, (far - deep) * .55), h + Math.PI) + fits(land, b, "idle", ahead(f.middle(), h, (far - deep) * .45), h)
                    + level(land, a, p, h + Math.PI, b, f.middle(), h, 0, 1.2);
            if (cost < NO && room == Room.ROUND) {
                // each where the other was, and all of the way there
                cost += shows(a, f.middle(), h, true) + shows(b, p, h + Math.PI, true);
                for (int i = 0; i <= 6 && cost < NO; i++) {
                    double[] q = along(p, f.middle(), m, i / 6.0), r = along(f.middle(), p, m, i / 6.0);
                    cost += (fits(land, a, "idle", q[0], q[1], q[2], false) + fits(land, b, "idle", r[0], r[1], r[2], false)) * .4;
                }
            }
            if (cost < NO && (best == null || cost < best.cost)) best = new Floor(cost, f, p, room);
        }
        return best;
    }
    private static double[] ahead(double[] p, double h, double far) {
        double[] f = heading(h, 0);
        return of(p[0] + f[0] * far, p[1], p[2] + f[2] * far);
    }
    /** How far to a side its open wings go, in parts of its length. */
    static double spread(Figure who) {
        return who.breed instanceof WyvernBreed w ? switch (w.kind) {
            case SOLSTICE -> SPREADS[0];
            case TEMPEST -> SPREADS[1];
            case BOREAL -> SPREADS[2];
            case VERDANT -> SPREADS[3];
        } * who.length : 0;
    }
    private static final double[] SPREADS = {.54, .76, .28, .40};
    /** What it costs to stand there and to turn a little, and with {@code wings} to open them. */
    private double shows(Figure who, double[] p, double h, boolean wings) {
        double cost = fits(land, who, "idle", p, h);
        if (cost < NO && !land.flat()) cost += (fits(land, who, "idle", p, h + .2) + fits(land, who, "idle", p, h - .2)) * .2;
        if (cost >= NO || land.flat() || !wings) return cost;
        double y = seat(land, who, p[0], p[2], h, 0)[0], most = spread(who);
        Frame f = frame(p[0], p[2], h);
        for (double u = 1; u <= most; u += .8) for (int side = -1; side <= 1; side += 2) for (double back : new double[]{-1.5, 0, 1.5}) {
            double[] q = f.at(u * side, 0, back);
            if (Math.abs(q[0]) > Land.HALF - 3 || Math.abs(q[2]) > Land.HALF - 3 || land.thing(q[0], q[2]) > 0 || land.top(q[0], q[2]) - y > LOW) return NO;
        }
        return cost;
    }
    /** So much of the way from one place to the other, half round between them with the other one on its left, or with {@code m} -1 on its right: x, z, heading. */
    private static double[] along(double[] from, double[] to, int m, double share) {
        double x = (from[0] + to[0]) / 2, z = (from[2] + to[2]) / 2;
        double[] q = turned(share * Math.PI * m, of(from[0] - x, 0, from[2] - z));
        return of(x + q[0], z + q[2], headingOf(-q[0], -q[2]) - m * Math.PI / 2);
    }

    private Stage stage(Floor f, Ways ways) {
        Doer A = c.first("idle"), B = c.second();
        int m = f.frame.m();
        double hb = f.frame.h(), ha = hb + Math.PI, slow = Math.min(a.pace("walk"), b.pace("walk")) * 1.15;
        double far = far(f.room);
        if (f.room == Room.CLOSE) return new Stage(land, A, B, () -> {
            ways.first(A);
            ready(A, m);
            bow(A);
            cue.shown = true;
            A.look(Aim.eyes(1), 1, .4);
            A.until(() -> cue.answered, 30);
            ends(A, B, far, slow, .55);
        }, () -> {
            ways.second(B);
            ready(B, m);
            B.until(() -> cue.shown, 30);
            wonders(B);
            bow(B);
            cue.answered = true;
            ends(B, A, far, slow, .45);
        });
        return new Stage(land, A, B, () -> {
            ways.first(A);
            ready(A, m);
            bow(A);
            opens(A);
            cue.shown = true;
            shows(A, 1);
            folds(A);
            A.look(Aim.eyes(1), 1, .4);
            A.until(() -> cue.turned, 20);
            A.pause(.3);
            pleads(A);
            A.until(() -> cue.answered, 30);
            A.pause(.3);
            if (f.room == Room.ROUND) round(A, f.first, f.frame.middle(), m, ha + Math.PI, slow);
            meets(A);
            opens(A);
            together(A, 0);
            folds(A);
            ends(A, B, far, slow, .55);
        }, () -> {
            ways.second(B);
            ready(B, m);
            B.until(() -> cue.shown, 30);
            wonders(B);
            aside(B);
            cue.turned = true;
            B.pause(1);
            // out of the corner of her eye, and then in earnest
            B.look(Aim.eyes(0), .55, .8);
            B.pause(1.1);
            B.face("joy");
            B.look(Aim.eyes(0), 1, .5);
            B.wag(.3, .6, 3);
            B.pause(.6);
            bow(B);
            cue.answered = true;
            B.pause(.3);
            if (f.room == Room.ROUND) round(B, f.frame.middle(), f.first, m, hb + Math.PI, slow);
            meets(B);
            opens(B);
            together(B, 1);
            folds(B);
            ends(B, A, far, slow, .45);
        });
    }
    /** Up to each other, brow to brow, and neck by neck; {@code share}: how much of the way is this one's. */
    private void ends(Doer d, Doer o, double far, double slow, double share) {
        comes(d, (far - near) * share, slow * .7);
        brows(d, o);
        d.go(steps(d, (near - deep) * share), d.heading(), slow * .45);
        if (d.which == 0) groomed(d, o);
        else grooms(d, o);
    }
    private static void wonders(Doer d) {
        d.pause(.3);
        d.tilt(.26, .4);
        d.pause(1);
        d.tilt(0, .4);
        d.pause(.7);
    }
    private static WyvernSpecies kind(Doer d) { return ((WyvernBreed) d.body.breed).kind; }
    private void ready(Doer d, int side) {
        cue.there++;
        d.look(Aim.eyes(1 - d.which), 1, .4);
        d.until(() -> cue.there > 1, 40);
        d.side = side;
        d.pause(.6);
    }
    /** Both have come so far. */
    private void both(Doer d) {
        int mine = ++cue.at[d.which];
        d.until(() -> cue.at[1 - d.which] >= mine, 20);
    }
    private static double[] steps(Doer d, double far) {
        double[] p = d.spot(far, 0, 0);
        return new double[]{p[0], p[2]};
    }

    // ---- what one of them does for the other

    private void bow(Doer d) {
        boolean large = kind(d) == WyvernSpecies.SOLSTICE || kind(d) == WyvernSpecies.BOREAL;
        d.face("joy");
        d.wag(.22, .6, large ? 2 : 3.4);
        d.play("greet_bow", .5, large ? 1 : 1.15, .3, "idle", .5);
        d.pause(.2);
    }
    /** Up, and its wings with it. */
    private void opens(Doer d) {
        d.look(Aim.eyes(1 - d.which), .7, .6);
        d.tail(.35, .6);
        d.lean(.3, 0, -.22, .12, -.06, 0, 0);
        d.pause(.3);
        d.set("threat_wings", .75, switch (kind(d)) {
            case SOLSTICE -> .6;
            case BOREAL -> .5;
            case TEMPEST -> 1;
            case VERDANT -> .7;
        });
        d.face("joy");
        d.upright(.5);
        d.pause(.8);
    }
    private void folds(Doer d) {
        d.upright(.5);
        d.set("idle", .9);
        d.tail(.1, .8);
        d.pause(1);
    }
    /** What a species shows with its wings open; {@code k} is the side it begins on. */
    private void shows(Doer d, int k) {
        switch (kind(d)) {
            case SOLSTICE -> { // as large as it is: one wing to the light, then the other
                d.nod(-.14, .8);
                for (int s : new int[]{k, -k}) {
                    d.lean(.9, .14 * s, .06, 0, .05, .20 * s, .13 * s);
                    d.pause(1.15);
                }
                d.lean(.7, 0, .10, 0, .07, 0, 0);
                d.nod(0, .7);
                d.pause(.8);
            }
            case BOREAL -> { // slow, and with all its weight: it lifts, and lets itself down
                for (int i = 0; i < 2; i++) {
                    d.lean(.9, 0, .16, 0, .07, .10 * (i == 0 ? k : -k), 0);
                    d.nod(-.12, .8);
                    d.pause(1.1);
                    d.lean(.45, 0, -.14, 0, -.05, 0, 0);
                    d.nod(.10, .5);
                    if (i == 1) d.cue(Cue.RUMBLE, .9);
                    d.pause(.7);
                }
                d.nod(0, .5);
            }
            case TEMPEST -> { // quick and light: little leaps from side to side
                d.wag(.5, .3, 7);
                for (int s : new int[]{k, -k, k, -k}) {
                    d.lean(.13, .30 * s, .16, 0, .05, 0, .11 * s);
                    d.pause(.26);
                    d.lean(.11, .30 * s, -.16, 0, -.04, 0, .05 * s);
                    d.pause(.24);
                }
                d.wag(.25, .5, 4);
            }
            case VERDANT -> { // it weaves, low, its hood wide open
                double y = d.body.snout("idle")[1], f = -d.body.snout("idle")[2];
                d.wag(.34, .6, 2.6);
                for (int s : new int[]{k, -k, k}) {
                    d.tip(Aim.at(d.spot(f * .93, .85 * s, y * (s == k ? .82 : 1))), d.toward(-.10 * s, -.06), .75);
                    d.lean(.75, .10 * s, -.10, 0, -.02, 0, .06 * s);
                    d.pause(.95);
                }
                d.release(.7);
                d.pause(.3);
            }
        }
    }
    /** She looks elsewhere, as if there were nothing to see. */
    private void aside(Doer d) {
        d.face("calm");
        double[] p = d.spot(6, 9, d.body.snout("idle")[1] * .9);
        d.look(Aim.at(p), .85, .9);
        d.over(0, .25, -.16, .9);
        d.nod(-.08, .5);
        d.pause(.4);
    }
    /** It is not to be put off: down low, and a soft call. */
    private void pleads(Doer d) {
        d.lean(.5, 0, -.32, .10, -.10, 0, 0);
        d.nod(-.10, .5);
        d.wag(.3, .5, 4);
        d.pause(.5);
        d.set("greet_call", .4);
        d.pause(d.seconds("greet_call") - .4);
        d.set("idle", .5);
        d.nod(0, .5);
        d.upright(.6);
        d.pause(.4);
    }
    /** Half round each other, eye to eye, each to where the other was. */
    private void round(Doer d, double[] from, double[] to, int m, double faces, double fast) {
        both(d);
        d.look(Aim.eyes(1 - d.which), 1, .5);
        d.tail(.3, .5);
        d.wag(.16, .5, 2.6);
        double[] at = of(d.x(), 0, d.z());
        double turn = wrap(along(at, to, m, 0)[2] - d.heading());
        d.shift(0, 0, turn, .5 + Math.abs(turn) * .5);
        both(d);
        List<double[]> via = new ArrayList<>();
        for (int i = 1; i < 6; i++) via.add(along(at, to, m, i / 6.0));
        double[] end = along(at, to, m, 1);
        d.lean(.6, 0, 0, 0, 0, 0, .05);
        d.go(new double[]{to[0], to[2]}, end[2], fast, fast / .7, fast / .9, via);
        d.upright(.4);
        double left = wrap(faces - d.heading());
        d.shift(0, 0, left, .4 + Math.abs(left) * .5);
        cue.round = true;
    }
    private void meets(Doer d) {
        both(d);
        d.look(Aim.eyes(1 - d.which), 1, .4);
        d.pause(.35);
    }
    /** Both at once, the one as the other's image. */
    private void together(Doer d, int which) {
        both(d);
        shows(d, 1);
        both(d);
    }
    private void comes(Doer d, double far, double fast) {
        both(d);
        d.look(Aim.eyes(1 - d.which), .6, .5);
        d.wag(.12, .8, 2);
        d.tail(0, .8);
        d.go(steps(d, far), d.heading(), fast);
        both(d);
    }
    private double[] between(Doer d, Doer o, double share, double y) {
        double mine = -d.body.snout("idle")[2], its = -o.body.snout("idle")[2], t = mine / (mine + its) * share;
        return of(lerp(d.x(), o.x(), t), lerp(d.n[Take.Y] + d.body.snout("idle")[1], o.n[Take.Y] + o.body.snout("idle")[1], .5) * y, lerp(d.z(), o.z(), t));
    }
    /** Brow against brow, their eyes shut. */
    private void brows(Doer d, Doer o) {
        d.away(.5);
        double turn = Math.atan2(lane, near) * .9;
        d.touch(Part.BROW, Aim.at(between(d, o, 1, .86)), d.toward(turn, -.75), 0, .9);
        d.pause(1);
        d.face("closed");
        d.pause(1.2);
        // they breathe, and rub a little
        d.lean(1, 0, .05, 0, .02, 0, 0);
        for (int k : new int[]{1, -1}) {
            d.touch(Part.BROW, Aim.at(between(d, o, 1, .86 + .05 * (d.which == 0 ? k : -k))), d.toward(turn, -.75 + .10 * k), .12 * k, .8);
            d.pause(.9);
        }
        d.upright(.8);
        d.pause(.5);
        d.face("tame");
        d.release(.7);
        d.pause(.5);
        both(d);
    }
    /** She goes along his neck with the tip of her snout, a scale at a time. */
    private void grooms(Doer d, Doer o) {
        both(d);
        double big = Math.max(0, d.body.headWide() - o.body.headWide());
        d.face("calm");
        for (int i : new int[]{4, 3, 2}) {
            d.touch(Part.TIP, Aim.bone(o.which, "neck_" + i, o.body.neck1() * -.55 * d.side, o.body.over(i) + .06, 0), d.toward(.55, -.35), 0, .55);
            d.pause(.55);
            for (int k = 0; k < 3; k++) {
                d.gape(.14, .07);
                d.nod(.05, .08);
                d.pause(.13);
                d.gape(0, .07);
                d.nod(-.03, .08);
                d.pause(.14);
            }
        }
        d.nod(0, .3);
        d.face("closed");
        d.touch(Part.CHIN, Aim.bone(o.which, "neck_3", 0, o.body.over(3) + .10 + big * .8, 0), d.toward(.30, -.14), 0, 1);
        d.pause(2.4);
        d.face("tame");
        parts(d);
    }
    /** Out from under each other's necks, a step back, and one more look. */
    private void parts(Doer d) {
        both(d);
        d.release(.9);
        d.away(.6);
        d.pause(.5);
        double back = (deep - near) * .5 - .3;
        double[] p = d.spot(back, 0, 0);
        if (fits(land, d.body, "idle", p, d.heading()) < NO) d.over(back, 0, 0, 1.2);
        d.look(Aim.eyes(1 - d.which), .9, .5);
        d.pause(1.6);
        d.away(.8);
        d.wag(0, .8);
    }
    private void groomed(Doer d, Doer o) {
        both(d);
        // out of the way of her head, and low enough for it
        double big = Math.max(0, o.body.headWide() - d.body.headWide());
        d.tip(Aim.at(d.spot(-d.body.snout("idle")[2] * .93, .10 + big * 1.6, d.body.snout("idle")[1] * (.72 - big * .3))), d.toward(-.06, -.12), .8);
        d.lean(.8, 0, -.14, 0, -.03, 0, 0);
        d.pause(1.2);
        d.face("closed");
        d.pause(2.6);
        d.tilt(.10, .8);
        d.pause(1.3);
        d.tilt(0, .8);
        d.pause(.8);
        d.lean(1.2, 0, -.20, 0, -.03, 0, .03);
        d.pause(1.6);
        d.face("tame");
        d.upright(1);
        parts(d);
    }
}
