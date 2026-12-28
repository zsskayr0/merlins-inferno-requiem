package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalScenes.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Manner.rattles;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Scene.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import java.util.List;

/**
 * How two Krandals become a couple, most of it through the ground. The first says its note, and the other does not care; it claps its head down and says it again, stronger,
 * and now she answers. They come up jaw by jaw, she shows it her throat and it rubs its own jaw along that; then she lays her head over its snout, and the two of them go down
 * on their bellies like that and say the note together.
 */
final class KrandalCourtship {
    /** What each tells the other by where it has got to. */
    private static final class Cues {
        int there;
        boolean said, bored, again, answered, bared, rubbed, over, down;
        final int[] at = new int[2];
    }
    /** How far each stands back from where they meet to begin with, on a body of scale 1: with room for it, and with less and less. */
    private static final double[] OFF = {3.2, 1.7, .8};
    private final Cast c;
    private final Land land;
    private final Figure a, b;
    /** From one's middle to the other's with their jaws beside each other, and how far their lines are apart then. */
    private final double deep, lane;
    /** How much of that she comes over to its side, to lay her head on its snout. */
    private static final double OVER = .95;
    private final Cues cue = new Cues();

    private KrandalCourtship(Cast c) {
        this.c = c;
        land = c.land();
        a = c.a();
        b = c.b();
        deep = nose(a) + nose(b) - 1.75 * Math.min(a.scale, b.scale);
        lane = (a.headWide() + b.headWide()) * .76;
    }

    /** Where the second and the first are jaw by jaw, where the second goes from there with its head over the other's, and how far back each begins. */
    private record Floor(double cost, Frame frame, double[] first, double[] over, double off) {
        double[] back(int which) {
            double[] f = heading(faces(which), 0), p = which == 0 ? first : frame.middle();
            return of(p[0] - f[0] * off, 0, p[2] - f[2] * off);
        }
        double faces(int which) { return which == 0 ? frame.h() + Math.PI : frame.h(); }
    }

    static Stage plan(Cast c) {
        KrandalCourtship p = new KrandalCourtship(c);
        double x = (c.atA()[0] + c.atB()[0]) / 2, z = (c.atA()[1] + c.atB()[1]) / 2, less = Math.min(c.a().scale, c.b().scale);
        for (double off : OFF) {
            List<Spot> spots = seek(x, z, c.seed(), 16, 460, (px, pz, h) -> {
                Floor f = p.floor(px, pz, h, off * less);
                return f == null ? NO : f.cost;
            });
            for (Spot s : spots.subList(0, Math.min(12, spots.size()))) {
                Floor f = p.floor(s.x(), s.z(), s.h(), off * less);
                Ways ways = Ways.find(c, f.back(0), f.faces(0), f.back(1), f.faces(1), room(c.a().scale > c.b().scale ? c.a() : c.b()));
                if (ways != null) return p.stage(f, ways);
            }
        }
        return null;
    }
    private Floor floor(double x, double z, double h, double off) {
        Floor best = null;
        for (int m : new int[]{1, -1}) {
            Frame f = new Frame(x, 0, z, h, m);
            Floor r = new Floor(0, f, f.at(-lane, 0, -deep), f.at(-lane * OVER, 0, 0), off);
            double cost = fits(land, a, "lie", r.first, r.faces(0)) + fits(land, b, "lie", r.over, h) + fits(land, b, "idle", r.over, h);
            for (int i = 0; i < 2 && cost < NO; i++) {
                Figure who = i == 0 ? a : b;
                double[] at = i == 0 ? r.first : f.middle();
                cost += fits(land, who, "idle", at, r.faces(i)) + fits(land, who, "idle", r.back(i), r.faces(i));
            }
            if (cost < NO) cost += level(land, a, r.first, r.faces(0), b, r.over, h, 1, .6 * Math.max(1, Math.min(a.scale, b.scale)));
            if (cost < NO && (best == null || cost < best.cost)) best = new Floor(cost, f, r.first, r.over, off);
        }
        return best;
    }

    private Stage stage(Floor f, Ways ways) {
        Doer A = c.first("idle"), B = c.second();
        int m = f.frame.m();
        return new Stage(land, A, B, () -> {
            ways.first(A);
            ready(A, m);
            hums(A, 1.5, .8);
            cue.said = true;
            A.look(Aim.eyes(1), .8, .5);
            A.until(() -> cue.bored, 12);
            A.pause(.2);
            // she has not heard the half of it
            A.face("keen");
            slaps(A, 1);
            hums(A, 2.2, 1.25);
            cue.again = true;
            A.look(Aim.eyes(1), .9, .5);
            A.until(() -> cue.answered, 16);
            A.face("joy");
            A.pause(.4);
            meets(A, f);
            A.until(() -> cue.bared, 8);
            rubs(A, f);
            cue.rubbed = true;
            gives(A);
            A.until(() -> cue.over, 10);
            sinks(A);
        }, () -> {
            ways.second(B);
            ready(B, m);
            B.until(() -> cue.said, 20);
            bored(B);
            cue.bored = true;
            B.until(() -> cue.again, 20);
            B.look(Aim.eyes(0), 1, .5);
            B.face("keen");
            B.pause(.4);
            B.tilt(.16, .4);
            B.pause(.8);
            B.tilt(0, .4);
            B.pause(.1);
            hums(B, 1.5, .9);
            B.face("joy");
            cue.answered = true;
            B.pause(.2);
            meets(B, f);
            bares(B);
            B.until(() -> cue.rubbed, 20);
            lays(B, B.stage.a, f);
            cue.over = true;
            sinks(B);
        });
    }
    private void ready(Doer d, int side) {
        cue.there++;
        d.look(Aim.eyes(1 - d.which), .8, .5);
        d.until(() -> cue.there > 1, 40);
        d.side = side;
        d.pause(.6);
    }
    /** Both have come so far. */
    private void both(Doer d) {
        int mine = ++cue.at[d.which];
        d.until(() -> cue.at[1 - d.which] >= mine, 20);
    }

    /** Its head goes up, and comes down flat on the ground with its jaws shut. */
    private static void slaps(Doer d, double strong) {
        double k = d.body.scale;
        d.away(.3);
        d.nod(.34 * strong, .6);
        d.gape(.46, .6);
        d.lean(.6, 0, .10 * k, .14 * k, .09, 0, 0);
        d.tail(.3, .6);
        d.pause(.95);
        d.nod(-.15, .12);
        d.gape(0, .10);
        d.lean(.12, 0, -.24 * k, -.10 * k, -.05, 0, 0);
        d.pause(.14);
        d.cue(Cue.CLACK, .1);
        d.cue(Cue.THUD, .1);
        d.pause(.55);
        d.nod(0, .7);
        d.tail(0, .7);
        d.upright(.8);
        d.pause(.6);
    }
    /** She has heard it. She looks somewhere else, and shows how far her jaws go open when she yawns. */
    private void bored(Doer d) {
        d.pause(.5);
        d.face("calm");
        d.look(Aim.at(d.spot(7 * d.body.scale, 9 * d.body.scale, 1.4 * d.body.scale)), .7, 1);
        d.over(0, 0, -.42, 1.2);
        d.nod(.16, .8);
        d.gape(.62, .9);
        d.pause(1.2);
        d.gape(0, .5);
        d.nod(0, .7);
        d.pause(.4);
        d.over(0, 0, .42, 1.1);
    }
    /** Both clap their heads down, and come up to each other low and slow, with their tails shaking. */
    private void meets(Doer d, Floor f) {
        both(d);
        if (d.which == 1) d.pause(.35);
        slaps(d, .8);
        both(d);
        rattles(d, .9);
        d.look(Aim.eyes(1 - d.which), .5, .6);
        d.lean(.8, 0, -.12 * d.body.scale, 0, -.02, 0, 0);
        double[] to = d.which == 0 ? f.first : f.frame.middle();
        double fast = Math.min(a.pace("walk"), b.pace("walk")) * 1.05;
        d.away(1.4);
        d.go(new double[]{to[0], to[2]}, f.faces(d.which), fast);
        d.upright(.6);
        both(d);
    }
    /** Her snout goes up, and there is her throat. */
    private void bares(Doer d) {
        double k = d.body.scale;
        d.face("calm");
        d.lean(1, .04 * k, .14 * k, .05 * k, .08, 0, 0);
        d.nod(.26, 1.1);
        d.pause(.8);
        cue.bared = true;
        d.pause(.5);
        d.face("closed");
    }
    /** The side of its jaw along hers, from the tip of it to her neck, and back again. */
    private void rubs(Doer d, Floor f) {
        double k = b.scale;
        Aim cheek = Aim.part(1, Part.CHEEK, -1);
        d.face("calm");
        d.lean(.8, -.10 * a.scale, -.10 * a.scale, 0, -.02, 0, 0);
        d.touch(Part.CHEEK, -1, cheek.up(f.frame.way(0, -.10 * k, -.70 * k)), d.toward(.06, .06), 0, .85, .9);
        d.pause(1.1);
        d.face("closed");
        for (double on : new double[]{.35, -.55}) {
            d.touch(Part.CHEEK, -1, cheek.up(f.frame.way(0, -.06 * k, on * k)), d.toward(.06, on > 0 ? .12 : .02), on > 0 ? .10 : 0, .85, 1.3);
            d.lean(1.3, -.12 * a.scale, -.06 * a.scale, -on * .35 * k, -.01, 0, 0);
            d.pause(1.45);
        }
        d.release(.8);
        d.upright(.8);
        d.face("calm");
        d.pause(.5);
    }
    /** It makes itself low before her, for her head to go over its own. */
    private void gives(Doer d) {
        double k = d.body.scale;
        d.lean(.9, 0, -.20 * k, 0, -.05, 0, 0);
        d.nod(-.05, .8);
        d.pause(.4);
    }
    private static Aim snout(Doer o, double up) { return Aim.bone(o.which, "head", 0, up * o.body.scale, -1.45 * o.body.scale); }
    private void lays(Doer d, Doer o, Floor f) {
        double k = d.body.scale;
        d.face("calm");
        d.nod(0, .5);
        d.lean(.8, -.12 * k, .20 * k, .08 * k, .11, .06, 0);
        d.touch(Part.CHIN, snout(o, 1.15), d.toward(-.30, .12), 0, 1);
        d.pause(.9);
        // over to its side, with her head already above it
        double[] f0 = heading(d.heading(), 0);
        double x = f.over[0] - d.x(), z = f.over[2] - d.z();
        d.shift(x * f0[0] + z * f0[2], z * f0[0] - x * f0[2], wrap(f.frame.h() - d.heading()), 1.5);
        d.pause(.3);
        d.lean(.9, -.12 * k, .06 * k, -.05 * k, .01, .06, 0);
        d.touch(Part.CHIN, snout(o, .84), d.toward(-.36, -.02), 0, 1);
        d.pause(1.2);
    }
    /** Down on their bellies, both at once, and what they say then they say together. The one with its head on top keeps its chest up for that. */
    private void sinks(Doer d) {
        both(d);
        boolean over = d.which == 1;
        double k = d.body.scale, up = over ? .16 * k : -.04 * k, pitch = over ? .15 : -.03;
        d.lean(1.4, 0, up, 0, pitch, 0, 0);
        d.nod(over ? 0 : -.10, 1.2);
        d.down(.62);
        both(d);
        d.pause(.9);
        d.tail(.4, 1);
        d.pause(.5);
        d.cue(Cue.RUMBLE, 2.8);
        for (int i = 0; i < 28; i++) {
            double s = i % 2 == 0 ? 1 : -1;
            d.lean(.05, 0, up + .010 * s, 0, pitch, 0, .005 * s);
            d.pause(.1);
        }
        d.tail(0, 1.4);
        d.pause(.8);
        for (int i = 0; i < 2; i++) {
            if (i == (over ? 1 : 0)) d.face("closed");
            d.lean(.7, 0, up + .04 * k, 0, pitch, 0, 0);
            d.pause(.8);
            d.lean(.9, 0, up, 0, pitch, 0, 0);
            d.pause(.9);
        }
        d.pause(.8);
    }
}
