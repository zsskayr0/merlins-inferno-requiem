package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim.Part;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;

/** How each kind of animal says a thing in its own way, to one that would say it in another. */
enum Manner {
    /** With its neck, its wings and its tail. */
    WYVERN("sad_lie", .62, 1.18, .78, 2.4),
    /** With its weight, its paws and its voice. */
    HYDE("lie_chin", .55, .98, .52, 1.6),
    /** With its jaws and the end of its tail, and through the ground. */
    KRANDAL("lie", .75, 0, 0, 2.2);

    /** What it lies in when it grieves. */
    final String grief;
    /** How far from its owner it stops with its snout, and how high and how far from them it holds that to be stroked. */
    final double off, hand, out;
    private final double room;
    Manner(String grief, double off, double hand, double out, double room) {
        this.grief = grief;
        this.off = off;
        this.hand = hand;
        this.out = out;
        this.room = room;
    }
    static Manner of(Figure a) {
        return switch (a.breed.figures) {
            case "hyde" -> HYDE;
            case "krandal" -> KRANDAL;
            default -> WYVERN;
        };
    }
    /** How wide a round nobody walks into is about it. */
    static double room(Figure a) { return of(a).room * (of(a) == KRANDAL ? a.scale : 1); }

    // ---- what each of them does

    /** Come on, then. */
    void invites(Doer d) {
        d.face("joy");
        switch (this) {
            case WYVERN -> {
                d.wag(.8, .3, 9);
                d.tail(.55, .3);
                d.lean(.3, 0, -.30, .15, -.17, 0, 0);
                d.pause(.75);
                for (int k : new int[]{1, -1}) {
                    d.lean(.11, .22 * k, -.42, .1, -.20, .07 * k, 0);
                    d.pause(.24);
                }
                d.lean(.14, 0, .05, -.1, .05, 0, 0);
                d.pause(.3);
                d.upright(.2);
                d.pause(.2);
                d.wag(.3, .6, 6);
                d.tail(0, .6);
            }
            case HYDE -> {
                d.wag(.14, .4, 6);
                d.play("play_bow", .2);
                d.pause(.1);
            }
            case KRANDAL -> {
                d.nod(.14, .5);
                d.gape(.6, .5);
                d.pause(.8);
                claps(d, .6);
                d.nod(0, .4);
                rattles(d, 1.2);
            }
        }
    }
    /** That was mine. */
    void minds(Doer d) {
        d.face("anger");
        switch (this) {
            case WYVERN -> {
                d.pause(.3);
                d.set("snort_ground", .35);
                d.pause(d.seconds("snort_ground") * .9);
                d.set("idle", .5);
            }
            case HYDE -> {
                d.play("snap", 0);
                d.play("head_toss", 0);
            }
            case KRANDAL -> {
                claps(d, .62);
                claps(d, .5);
                rattles(d, 1.2);
            }
        }
        d.face("calm");
    }
    /** For one who is not there any more; {@code much}: 1, or less for a faint one. */
    void calls(Doer d, double much) {
        d.away(.4);
        switch (this) {
            case WYVERN -> {
                d.nod(.34 * much, .6);
                d.lean(.6, 0, .04, .04, .05 * much, 0, 0);
                d.pause(.6);
                d.gape(.20 * much, .4);
                d.cue(Cue.CALL, 1.8);
                d.pause(1.1);
                d.nod(.44 * much, .6);
                d.gape(.12 * much, .6);
                d.pause(.9);
            }
            case HYDE -> {
                d.nod(.62 * much, .55);
                d.lean(.6, 0, .05, .05, .10 * much, 0, 0);
                d.pause(.55);
                d.gape(.26 * much, .35);
                d.face("howl");
                d.cue(Cue.CALL, 2.4);
                d.pause(1.5);
                d.nod(.74 * much, .6);
                d.gape(.20 * much, .5);
                d.pause(1);
                d.face("sad");
            }
            case KRANDAL -> {
                d.nod(.20 * much, .7);
                d.lean(.8, 0, -.03, 0, .06 * much, 0, 0);
                d.tail(.7 * much, .8);
                d.pause(.8);
                double seconds = 1.2 + 1.2 * much;
                d.cue(Cue.RUMBLE, seconds);
                for (double t = 0; t < seconds; t += .1) {
                    double k = t % .2 < .1 ? 1 : -1;
                    d.lean(.05, .006 * k, -.03 + .012 * k * much, 0, .06 * much, 0, .006 * k * much);
                    d.pause(.1);
                }
                d.tail(0, 1);
            }
        }
        d.gape(0, .4);
        d.nod(0, .8);
        d.upright(.8);
        d.pause(.8);
    }
    /** Its eyes shut and its head goes down, where it lies. */
    void dozes(Doer d) {
        switch (this) {
            case WYVERN -> {
                d.set("lie_chin", 1.1);
                d.pause(1);
                d.face("closed");
                d.set("sleep_chin", 1.3);
                d.pause(1);
            }
            case HYDE -> {
                double all = d.seconds("doze_off");
                d.set("doze_off", .5);
                d.pause(all * .55);
                d.face("closed");
                d.pause(all * .45 - .3);
                d.set("sleep_chin", .7);
            }
            case KRANDAL -> {
                d.gape(0, 1.4);
                d.pause(1);
                d.face("closed");
                breathes(d);
            }
        }
    }
    /** It gets hold of itself again after something. */
    void shakes(Doer d) {
        switch (this) {
            case WYVERN -> d.play("shake_body", 0);
            case HYDE -> d.play("shake_coat", 0);
            case KRANDAL -> rattles(d, 1.4);
        }
    }
    /** Down in grief. */
    void mourns(Doer d) {
        d.down(.75);
        if (this == WYVERN) d.set("sad_lie", 1);
        if (this == HYDE) d.set("lie_chin", 1);
        if (this == KRANDAL) d.tail(-.2, .6);
        d.pause(1);
    }
    /** What it asks another with, once its snout is at that one's cheek on its {@code side}. {@code f}: the frame of that one. */
    void asks(Doer d, int which, Frame f, double k) {
        switch (this) {
            case WYVERN -> {
                d.touch(Part.CHEEK, 1, Aim.part(which, Part.CHEEK, 1).up(f.way(.10, .04, -.2 * k)), d.toward(-.10, -.16), 0, .9, .8);
                d.pause(1);
                for (double u : new double[]{.14, -.06, .1}) {
                    d.touch(Part.CHEEK, 1, Aim.part(which, Part.CHEEK, 1).up(f.way(.10, .04, u - .2 * k)), d.toward(-.10, -.16 - u), .05 + u * .3, .9, .45);
                    d.pause(.65);
                }
            }
            case HYDE -> {
                d.lean(.45, 0, -.16, -.04, -.10, 0, 0);
                d.tip(Aim.part(which, Part.CHEEK, 1).up(f.way(.10, .04, 0)), d.toward(0, -.36), .5);
                d.pause(1);
                for (double n : new double[]{-.12, .04, -.10, 0}) {
                    d.nod(n, .24);
                    d.pause(.42);
                }
            }
            case KRANDAL -> {
                d.lean(.6, 0, -.14 * d.body.scale, 0, -.04, 0, 0);
                d.touch(Part.CHEEK, 1, Aim.part(which, Part.CHEEK, 1).up(f.way(.14, .02, -.3 * k)), d.toward(-.08, -.08), 0, .7, 1);
                d.pause(1.3);
                for (double n : new double[]{.06, -.03, 0}) {
                    d.nod(n, .5);
                    d.pause(.55);
                }
            }
        }
        d.release(.7);
        d.upright(.6);
        d.pause(.6);
    }

    // ---- with its owner

    /** Its head to their hand, {@code f} being where they stand and how the one before them faces; {@code side}: to which of their hands it comes, 1 the right one of that frame. */
    void under(Doer d, Frame f, double[] way, double turn) {
        d.face("joy");
        if (this == KRANDAL) {
            double k = d.body.scale;
            d.release(.6);
            d.nod(-.05, .5);
            d.lean(.7, 0, -.30 * k, 0, -.07, 0, 0);
            return;
        }
        if (this == HYDE) d.lean(.5, 0, -.10, 0, -.06, 0, 0);
        else d.wag(.22, .4, 3.4);
        // on the line that it stands on, a little to the side
        double x = way[0] * Math.cos(turn) + way[2] * Math.sin(turn), z = way[2] * Math.cos(turn) - way[0] * Math.sin(turn);
        d.tip(Aim.at(f.x() - x * out, f.y() + hand, f.z() - z * out), Vec.of(way[0], -.43, way[2]), .6);
    }
    void likes(Doer d, int times) {
        for (int i = 0; i < times; i++) {
            if (this == KRANDAL) {
                d.tilt(.07, .4);
                d.pause(.7);
                d.tilt(-.03, .4);
                d.pause(.7);
            } else {
                d.nod(-.10, .3);
                d.pause(.62);
                d.nod(.04, .3);
                d.pause(.58);
            }
        }
        d.tilt(0, .4);
        if (this != KRANDAL) d.nod(0, .4);
    }
    void leaves(Doer d) {
        d.release(.8);
        d.upright(.8);
        d.nod(0, .6);
        d.wag(0, .8);
        d.face("tame");
        d.pause(.6);
    }
    /** Nobody looks at it. */
    void left(Doer d) {
        switch (this) {
            case WYVERN -> d.play("greet_call", .2);
            case HYDE -> d.play("paw_ground", .2);
            case KRANDAL -> claps(d, .45);
        }
    }

    static void claps(Doer d, double wide) {
        d.gape(wide, .22);
        d.pause(.30);
        d.gape(0, .06);
        d.cue(Cue.CLACK, .1);
        d.pause(.18);
    }
    static void rattles(Doer d, double seconds) {
        d.tail(.5, .3);
        d.wag(.10, .3, 26);
        d.cue(Cue.RATTLE, seconds);
        d.pause(seconds);
        d.wag(0, .4);
        d.tail(0, .6);
    }
    static void breathes(Doer d) {
        double k = d.body.scale;
        d.lean(.5, 0, .05 * k, 0, 0, 0, 0);
        d.pause(.8);
        d.lean(.7, 0, -.02, 0, 0, 0, 0);
        d.pause(.7);
    }
}
