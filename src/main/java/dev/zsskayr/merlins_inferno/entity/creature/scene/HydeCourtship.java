package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.ArrayList;
import java.util.List;

/**
 * How two Hydes become a couple. The first scrapes the ground and stands up to all of its height; when it comes nearer the other snaps at the air before it. It goes
 * down on its belly, as small as it can be, and now she comes to it. They lean on each other, neck by neck, and walk off side by side.
 * Where there is no way for the two of them they leave out the walk, and where there is little room they begin nearer to each other.
 */
final class HydeCourtship {
    /** What each tells the other by where it has got to. */
    private static final class Cues {
        int there;
        boolean shown, near, snapped, low, nudged, up;
        final int[] at = new int[2];
    }
    private enum Room { WALK, FACING, CLOSE }
    /** Blocks between their noses to begin with, how far the first comes nearer and goes back again, and how far they walk. */
    private static final double GAP = 3.3, CLOSE = 1.4, COMES = 1.0, BACK = .55, WALK = 8;
    private final Cast c;
    private final Land land;
    private final Figure a, b;
    /** How far apart their lines are face to face and side by side; and from the middle of one to that of the other: nose to nose, brow to brow, neck by neck, and to turn away from there. */
    private final double lane, abreast, nosed, near, deep, apart;
    private final Cues cue = new Cues();

    private HydeCourtship(Cast c) {
        this.c = c;
        land = c.land();
        a = c.a();
        b = c.b();
        double sa = nose(a, "idle"), sb = nose(b, "idle");
        lane = Math.max(a.headWide() + b.neckEdge("idle"), b.headWide() + a.neckEdge("idle")) - .10;
        abreast = a.wide("walk") + b.wide("walk") + .06;
        nosed = nose(a, "lie_chin") + sb + .10;
        near = (sa + sb) * .91;
        deep = (sa + sb) * .69;
        apart = sa + sb + .35;
    }
    private static double nose(Figure who, String move) { return -who.snout(move)[2]; }

    /** The place of the second, that of the first before it, and to which side they walk off: 1 to the second one's right. */
    private record Floor(double cost, Frame frame, double[] first, Room room, int off) {}
    private double far(Room room) { return nose(a, "idle") + nose(b, "idle") + (room == Room.CLOSE ? CLOSE : GAP); }
    private static double comes(Room room) { return room == Room.CLOSE ? .35 : COMES; }
    private static double back(Room room) { return room == Room.CLOSE ? .35 : BACK; }

    static Stage plan(Cast c) {
        HydeCourtship p = new HydeCourtship(c);
        double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2;
        for (Room room : Room.values()) {
            List<Spot> spots = seek(x, z, c.seed(), 15, 600, (px, pz, h) -> {
                Floor f = p.floor(px, pz, h, room);
                return f == null ? NO : f.cost;
            });
            for (Spot s : spots.subList(0, Math.min(10, spots.size()))) {
                Floor f = p.floor(s.x(), s.z(), s.h(), room);
                Ways ways = Ways.find(c, f.first, s.h() + Math.PI, f.frame.middle(), s.h(), 1.6);
                if (ways != null && WyvernCourtship.clear(c.land(), c.a(), c.atA(), ways.one(), ways.faces()) && WyvernCourtship.clear(c.land(), c.b(), c.atB(), ways.two(), ways.turns())) return p.stage(f, ways);
            }
        }
        return null;
    }
    private Floor floor(double x, double z, double h, Room room) {
        double far = far(room), lies = far - comes(room) + back(room);
        Floor best = null;
        for (int m : new int[]{1, -1}) {
            Frame f = new Frame(x, 0, z, h, m);
            double[] p = f.at(-lane, 0, -far), low = f.at(-lane, 0, -lies);
            double cost = fits(land, b, "idle", f.middle(), h) + fits(land, a, "idle", p, h + Math.PI);
            if (cost < NO) cost += fits(land, a, "lie_chin", low, h + Math.PI) + fits(land, b, "idle", f.at(0, 0, nosed - lies), h) + level(land, a, low, h + Math.PI, b, f.at(0, 0, nosed - lies), h, 0, .6);
            if (cost >= NO) continue;
            if (room != Room.WALK) {
                if (best == null || cost < best.cost) best = new Floor(cost, f, p, room, 1);
                continue;
            }
            for (int off : new int[]{1, -1}) {
                double all = cost;
                for (int i = 0; i <= 6 && all < NO; i++) {
                    double[] q = along(f, lies, off, 0, i / 6.0), r = along(f, lies, off, 1, i / 6.0);
                    all += (fits(land, a, "idle", q[0], q[1], q[2], false) + fits(land, b, "idle", r[0], r[1], r[2], false)) * .5;
                }
                if (all < NO) {
                    double[] q = along(f, lies, off, 0, 1), r = along(f, lies, off, 1, 1);
                    all += level(land, a, of(q[0], 0, q[1]), q[2], b, of(r[0], 0, r[1]), r[2], 0, .6);
                }
                if (all < NO && (best == null || all < best.cost)) best = new Floor(all, f, p, room, off);
            }
        }
        return best;
    }
    /** Where the second and the first stand, backward from the second one's place, when they have let go of each other. */
    private double[] stands(double lies) {
        double middle = -lies + deep / 2 + (nosed - deep) * .5;
        return new double[]{middle - apart / 2, middle + apart / 2};
    }
    /** So much of the walk of one of them: from where it stands up to the other, and on at its side. x, z, heading. */
    private double[] along(Frame f, double lies, int off, int which, double share) {
        double[] from = stands(lies);
        double middle = (from[0] + from[1]) / 2, right = which == 0 ? -lane : 0, mine = which == 0 ? -.5 : .5, t = clamp(share / .55, 0, 1);
        double[] q = f.at(lerp(right, off * WALK - lane / 2, share), 0, lerp(from[which], middle + abreast * mine, smooth(t)));
        double bend = share <= 0 || share >= .55 ? 0 : 6 * t * (1 - t) / .55 * (middle + abreast * mine - from[which]) / WALK;
        return of(q[0], q[2], f.heading(off, bend));
    }

    private Stage stage(Floor f, Ways ways) {
        Doer A = c.first("idle"), B = c.second();
        int m = f.frame.m();
        double far = far(f.room), lies = far - comes(f.room) + back(f.room);
        return new Stage(land, A, B, () -> {
            ways.first(A);
            ready(A, m);
            shows(A);
            cue.shown = true;
            A.pause(1.5);
            // it takes that for a yes
            A.look(Aim.eyes(1), 1, .4);
            A.go(ahead(A, comes(f.room)), A.heading(), 1.1);
            cue.near = true;
            A.until(() -> cue.snapped, 10);
            shrinks(A, back(f.room));
            cue.low = true;
            begs(A);
            A.until(() -> cue.nudged, 30);
            A.face("joy");
            A.wag(.22, .4, 5);
            A.pause(.5);
            A.set("lie_rise", .3, .95);
            A.pause(A.seconds("lie_rise") / .95 - .15);
            A.set("idle", .4);
            cue.up = true;
            A.look(Aim.eyes(1), .9, .4);
            leans(A, B);
            if (f.room == Room.WALK) walks(A, f, lies);
            else parts(A);
        }, () -> {
            ways.second(B);
            ready(B, m);
            wonders(B);
            B.until(() -> cue.near, 20);
            snaps(B);
            B.until(() -> cue.low, 20);
            // not a threat any more: she makes up her mind, and it is she who comes
            B.pause(1.4);
            B.face("keen");
            B.look(Aim.eyes(0), 1, .6);
            B.tilt(.24, .4);
            B.pause(1.1);
            B.tilt(0, .4);
            B.pause(.5);
            B.go(ahead(B, lies - nosed), B.heading(), B.body.pace("walk") * .8);
            sniffs(B);
            cue.nudged = true;
            B.until(() -> cue.up, 10);
            leans(B, A);
            if (f.room == Room.WALK) walks(B, f, lies);
            else parts(B);
        });
    }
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
    private static double[] ahead(Doer d, double far) {
        double[] p = d.spot(far, 0, 0);
        return new double[]{p[0], p[2]};
    }

    // ---- what the first does

    /** It scrapes the ground and tosses its head, and then it stands up. */
    private void shows(Doer A) {
        A.face("keen");
        A.look(Aim.eyes(1), .5, .5);
        A.play("paw_ground", .35, 1, .3, "head_toss", .3);
        A.pause(A.seconds("head_toss") - .25);
        A.set("idle", .35);
        A.pause(.25);
        A.lean(.3, 0, -.22, .10, -.08, 0, 0);
        A.pause(.4);
        A.upright(.4);
        A.look(Aim.eyes(1), .8, .5);
        A.rear(1, .55);
        A.tail(.2, .6);
        A.pause(.8);
        for (int k : new int[]{1, -1}) {
            A.lean(.6, .06 * k, 0, 0, .05, .14 * k, .06 * k);
            A.pause(.75);
        }
        A.lean(.3, 0, .03, 0, .02, 0, 0);
        A.pause(.2);
        A.rear(0, .26);
        A.pause(.28);
        A.cue(Cue.THUD, .3);
        A.lean(.12, 0, -.24, 0, -.06, 0, 0);
        A.tail(0, .6);
        A.pause(.26);
        A.upright(.35);
        A.face("joy");
        A.pause(.4);
    }
    /** A step back, and down on its belly. */
    private void shrinks(Doer A, double back) {
        A.face("fear");
        A.lean(.14, 0, -.12, .16, .05, 0, 0);
        A.pause(.22);
        A.shift(-back, 0, 0, .8);
        A.upright(.5);
        A.pause(.5);
        A.look(Aim.eyes(1), .6, .5);
        A.down(1);
        A.set("lie_chin", .9);
        A.away(.7);
        A.pause(.9);
    }
    /** Its chin on the ground, it looks up at her, and creeps the least bit from side to side. */
    private void begs(Doer A) {
        A.face("sad");
        A.wag(.16, .5, 3.4);
        for (int k : new int[]{1, -1}) {
            A.lean(.5, .04 * k, 0, 0, 0, .05 * k, .03 * k);
            A.pause(.8);
        }
        A.lean(.6, 0, 0, 0, 0, 0, 0);
    }

    // ---- what the second does

    private void wonders(Doer B) {
        B.pause(1.2);
        B.tilt(.26, .35);
        B.pause(1.2);
        B.tilt(0, .35);
        B.until(() -> cue.shown, 30);
        B.face("calm");
        B.away(.4);
        B.play("sniff_air", .35, 1.5, .3, "idle", .4);
    }
    /** Not so fast: her teeth close on the air before its nose, and she turns her shoulder to it. */
    private void snaps(Doer B) {
        B.face("anger");
        B.look(Aim.eyes(0), .8, .25);
        B.lean(.2, 0, -.10, .10, -.05, 0, 0);
        B.pause(.3);
        B.away(.2);
        B.lean(.12, 0, -.06, -.16, -.08, 0, 0);
        B.set("snap", .12);
        B.pause(.3);
        cue.snapped = true;
        B.cue(Cue.CLACK, .2);
        B.pause(B.seconds("snap") - .5);
        B.set("idle", .35);
        B.upright(.4);
        B.look(Aim.eyes(0), .7, .3);
        B.pause(.7);
        B.face("calm");
        double[] p = B.spot(5, 6, B.body.snout("idle")[1] * .95);
        B.look(Aim.at(p), .8, .8);
        B.over(0, .1, -.42, 1.1);
        B.pause(.9);
        B.look(Aim.eyes(0), .5, .8);
        B.pause(.4);
        B.over(0, -.1, .42, 1.1);
    }
    /** She smells its brow, breathes out over it, and puts her nose under its cheek: get up. */
    private void sniffs(Doer B) {
        B.away(.4);
        B.lean(.6, 0, -.26, -.04, -.14, 0, 0);
        double turn = Math.atan2(lane, nosed) * .8;
        B.tip(Aim.part(0, Part.BROW, 1).up(of(0, .10, 0)), B.toward(turn, -.9), .7);
        B.pause(.9);
        for (double k : new double[]{-.05, .04, -.06, .03, -.04, 0}) {
            B.nod(k, .10);
            B.pause(.19);
        }
        B.face("tame");
        B.pause(.7);
        B.tip(Aim.part(0, Part.CHEEK, -1).up(of(0, .02, 0)), B.toward(turn * .6, -.55), .5);
        B.pause(.6);
        for (int i = 0; i < 2; i++) {
            B.nod(-.16, .22);
            B.pause(.34);
            B.nod(.02, .22);
            B.pause(.30);
        }
        B.nod(0, .3);
        B.face("joy");
        B.release(.5);
        B.upright(.6);
        B.pause(.3);
    }

    // ---- and what they do together

    private double[] between(Doer d, Doer o, double y) {
        double mine = nose(d.body, "idle"), its = nose(o.body, "idle"), t = mine / (mine + its);
        return of(lerp(d.x(), o.x(), t), lerp(d.n[Take.Y] + d.body.snout("idle")[1], o.n[Take.Y] + o.body.snout("idle")[1], .5) * y, lerp(d.z(), o.z(), t));
    }
    /** Brow to brow, and then on until each has its cheek on the other's neck. */
    private void leans(Doer d, Doer o) {
        both(d);
        if (d.which == 1) d.go(ahead(d, nosed - near), d.heading(), .7);
        d.pause(.2);
        both(d);
        double turn = Math.atan2(lane, near) * .9;
        d.away(.5);
        d.touch(Part.BROW, Aim.at(between(d, o, .92)), d.toward(turn, -.7), 0, .8);
        d.pause(.9);
        d.face("closed");
        d.pause(1.5);
        both(d);
        d.face("tame");
        d.release(.7);
        d.pause(.4);
        d.go(ahead(d, (near - deep) * .5), d.heading(), .7);
        both(d);
        // the breath goes out of them
        d.touch(Part.CHEEK, -1, Aim.bone(o.which, "neck", -o.body.neckEdge("idle") * .75, .05, 0), d.toward(.16, .02), .10, 1, .9);
        d.lean(.8, -.12, -.04, 0, -.02, 0, -.04);
        d.pause(.9);
        d.face("closed");
        if (d.which == 0) d.cue(Cue.MURMUR, .1);
        d.pause(1.1);
        if (d.which == 1) d.cue(Cue.MURMUR, .1);
        for (int k : new int[]{1, -1, 1}) {
            boolean up = d.which == 0 == k > 0;
            d.touch(Part.CHEEK, -1, Aim.bone(o.which, "neck", -o.body.neckEdge("idle") * .75, up ? .14 : -.04, 0), d.toward(.16, up ? .10 : -.08), up ? .16 : .04, 1, .7);
            d.pause(.95);
        }
        d.lean(1.1, -.14, -.10, 0, -.03, 0, -.05);
        d.pause(2.2);
        both(d);
        d.face("joy");
        d.release(.7);
        d.upright(.7);
        d.pause(.5);
        d.shift(-(apart - deep) * .5, 0, 0, 1.3);
        both(d);
    }
    private void parts(Doer d) {
        d.look(Aim.eyes(1 - d.which), .9, .5);
        d.wag(.16, .5, 4);
        d.pause(1.4);
        if (d.which == 0) {
            d.away(.4);
            d.play("shake_coat", 0);
        } else d.pause(1.6);
        d.away(.6);
        d.face("tame");
        d.wag(0, .8);
    }
    /** Off to the same side, up to each other until their shoulders touch, and on. */
    private void walks(Doer d, Floor f, double lies) {
        d.look(Aim.eyes(1 - d.which), .8, .5);
        d.pause(.5);
        both(d);
        double[] at = along(f.frame, lies, f.off, d.which, 0), end = along(f.frame, lies, f.off, d.which, 1);
        double turn = wrap(at[2] - d.heading());
        d.away(.6);
        // side by side their tails do not meet
        d.still = true;
        d.shift(0, 0, turn, .5 + Math.abs(turn) * .75);
        both(d);
        List<double[]> via = new ArrayList<>();
        for (int i = 1; i < 6; i++) via.add(along(f.frame, lies, f.off, d.which, i / 6.0));
        double slow = Math.min(a.pace("walk"), b.pace("walk")), mine = Math.abs(way(f, lies, d.which)), its = Math.abs(way(f, lies, 1 - d.which)), fast = slow * mine / Math.max(mine, its);
        d.look(Aim.eyes(1 - d.which), .35, 1);
        d.wag(.14, .8, 3);
        d.go(new double[]{end[0], end[1]}, end[2], fast, fast / .7, fast / .8, via);
        both(d);
        // which side of it the other is on: 1 its right
        int by = d.which == 0 ? f.off : -f.off;
        Doer o = d.which == 0 ? d.stage.b : d.stage.a;
        double reach = Math.min(nose(a, "idle"), nose(b, "idle"));
        double[] tip = d.spot(reach * .86, by * d.body.wide("walk"), d.body.snout("idle")[1]);
        d.away(.5);
        d.lean(.8, .05 * by, 0, 0, 0, 0, .03 * by);
        d.touch(Part.BROW, Aim.at(of(tip[0], lerp(tip[1], o.n[Take.Y] + o.body.snout("idle")[1], .5) * .97, tip[2])), d.toward(-.75 * by, -.35), 0, 1);
        d.pause(1.1);
        d.face("closed");
        d.pause(2.6);
        both(d);
        d.face("tame");
        d.release(.8);
        d.upright(.8);
        d.pause(.6);
        d.look(Aim.eyes(1 - d.which), .7, .5);
        d.pause(1);
        d.away(.7);
        d.wag(0, .8);
    }
    private double way(Floor f, double lies, int which) {
        double[] p = along(f.frame, lies, f.off, which, 0), q = along(f.frame, lies, f.off, which, 1);
        return Math.hypot(q[0] - p[0], q[1] - p[1]);
    }
}
