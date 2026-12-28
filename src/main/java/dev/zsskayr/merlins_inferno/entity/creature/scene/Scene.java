package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Stage.HZ;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What two of them do together. Each finds its place on the land first and does as much of it as there is room for; where there is none
 * for any of it, there is no scene. The first of the two is the one it is about: it starts the game, lies there, mourns or is being cared
 * for, and the other comes to it.
 */
public enum Scene {
    /** One runs, the other after it, round whatever is in the way; then neck by neck, and friends again. */
    PLAY(false),
    /** One lies there, and the other lies down against its side and lays its head over it. */
    SLEEP(true),
    /** One is in mourning. Its friend asks, and lies down with it. */
    CONSOLE(true),
    /** One has all of its owner's time, and the other shoves its head in between. */
    ASK(false),
    /** A young one comes to its mother, or its father, and sleeps between a wing and the neck. */
    NEST(true),
    /** It is after the end of its mother's tail. */
    TAIL(false),
    /** It is to hold still, and be clean. */
    GROOM(false),
    /** How to open a pair of wings, and how to roar. */
    LESSON(false),
    /** Two that have just become a couple: he shows himself, she answers, and they come up to each other. */
    COURT(false),
    /** One that has its owner to itself sees a new one come up to them, and gets in between: that far and no further. */
    GUARD(false),
    /** The same, but the new one does not take it: brow against brow, until one of them gives way. */
    DISPUTE(false),
    /** One has never seen the like of the other: it goes all the way round it, and has its nose in everything. */
    CIRCLE(false),
    /** One would rather see the new one from behind its owner first. */
    HIDE(false),
    /** Two that are at ease with others go up to each other. */
    GREET(false),
    /** In the lava: a small one swims at its mother's side, or its father's, in the wave that she makes. */
    SWIM(false),
    /** It is carried on her back. */
    RIDE(false),
    /** How to get out of the lava, and back in. */
    LEAP(false),
    /** It sleeps by her cheek, with her curled round it. */
    BED(true),
    /** One touches the other and is off, and then the other way round. */
    TAG(false),
    /** Two that know each other well go round together, over and under each other. */
    ROAM(false),
    /** They sleep side by side, and the lava takes them where it will. */
    DRIFT(true);

    private final boolean stays;
    Scene(boolean stays) { this.stays = stays; }
    /** Whether they stay as they are when it is over, until something ends it. */
    public boolean stays() { return stays; }
    /** Whether the first of them may do it from where it lies already. */
    boolean lying() { return !lava() && (stays || this == TAIL); }

    /**
     * Whom it is played with and where: each at a place of the land (x, z, heading). {@code lies}: the first already lies there, and does not get up
     * for it. {@code owner}: where their owner stands, or null. In the lava also how high over the surface each has its feet.
     */
    public record Cast(Land land, Figure a, Figure b, double[] atA, double[] atB, boolean lies, double[] owner, double seed, boolean careful) {
        public Cast(Land land, Figure a, Figure b, double[] atA, double[] atB, boolean lies, double[] owner, double seed) { this(land, a, b, atA, atB, lies, owner, seed, true); }
        Cast careless() { return new Cast(land, a, b, atA, atB, lies, owner, seed, false); }
        List<double[]> way(Figure who, double[] from, double[] to, double h, List<Land.Round> shun) { return Place.way(land, who, from, to, h, shun, owner, careful, girth(who)); }
        /** How near the middle of one may come to that of the other: as the larger and the smaller of them have it together. */
        private double girth(Figure who) {
            if (!mixed() && Math.max(a.scale, b.scale) < Math.min(a.scale, b.scale) * 1.5) return who.breed.girth(who.scale);
            Figure other = who == a ? b : a;
            // the legs of a Krandal stand out from it
            return (who.breed.girth(who.scale) + other.breed.girth(other.scale) * (other.breed.figures.equals("krandal") ? 1.35 : 1)) / 2;
        }
        /** Whether they are not of one kind. */
        boolean mixed() { return !a.breed.figures.equals(b.breed.figures); }
        double between() { return Math.hypot(atA[0] - atB[0], atA[1] - atB[1]); }
        Doer first(String move) { return new Doer(a, land, 0, atA, move); }
        Doer second() { return new Doer(b, land, 1, atB, "idle"); }
    }
    /** Finds a place for it and plays it through. Takes a while: never on the game's own thread. Null when there is no place for it. */
    public Take take(Cast cast) {
        if (lava()) return LavaScenes.take(this, cast);
        Stage stage = plan(cast);
        return stage == null ? null : stage.play(stays);
    }

    /** With all of them out of each other's way, or as nearly so as goes. */
    Stage plan(Cast cast) {
        Stage stage = planned(cast);
        return stage != null || cast.mixed() ? stage : planned(cast.careless());
    }
    /** What a young one does with its mother or its father. */
    public boolean nursery() { return ordinal() > ASK.ordinal() && ordinal() < COURT.ordinal() || lava() && ordinal() < TAG.ordinal(); }
    /** What Krandals do in the lava, and nowhere else. */
    public boolean lava() { return ordinal() > GREET.ordinal(); }
    /** What two do that have never met before, about the owner of the first. */
    public boolean meets() { return ordinal() > COURT.ordinal() && !lava(); }
    private Stage planned(Cast c) { return meets() ? Meetings.plan(this, c) : c.mixed() ? MixedScenes.plan(this, c) : c.a.breed.plan(this, c); }

    // ---- what more than one of them needs

    /** Gets one along a way that was found for it, and has it face as it is to. */
    static void arrive(Doer d, List<double[]> way, double[] to, double h, double fast, double brakes) {
        if (way.size() > 1) {
            d.stroll(way, h, fast, brakes);
            return;
        }
        double[] f = heading(d.heading(), 0);
        double x = to[0] - d.x(), z = to[2] - d.z(), far = Math.hypot(x, z), turn = wrap(h - d.heading());
        if (far > .05 || Math.abs(turn) > .03) d.shift(x * f[0] + z * f[2], z * f[0] - x * f[2], turn, .5 + far * .5 + Math.abs(turn) * .4);
    }
    static void arrive(Doer d, List<double[]> way, double[] to, double h, double brakes) { arrive(d, way, to, h, d.body.young() ? d.body.easy("walk") * 1.35 : d.body.pace("walk") * d.body.breed.brisk(), brakes); }

    /** How both get to where they begin: at once if they keep well clear of each other, or else one after the other. {@code after}: which of them waits, or -1. */
    record Ways(List<double[]> one, double[] toOne, double faces, List<double[]> two, double[] toTwo, double turns, int after, boolean[] there) {
        /** {@code wide}: how wide a round nobody walks into is about each of them. */
        static Ways find(Cast c, double[] a, double ha, double[] b, double hb, double wide) {
            for (int after = 1; after >= 0; after--) {
                List<double[]> one = c.way(c.a, c.atA, a, ha, after == 1 ? rounds(c.b, c.atB[0], c.atB[1], c.atB[2], wide) : rounds(c.b, b[0], b[2], hb, wide));
                if (one == null) continue;
                List<double[]> two = c.way(c.b, c.atB, b, hb, YoungScenes.about(c, b, after == 1 ? rounds(c.a, a[0], a[2], ha, wide) : rounds(c.a, c.atA[0], c.atA[1], c.atA[2], wide)));
                if (two != null) return new Ways(one, a, ha, two, b, hb, apart(one, two, (c.a.length + c.b.length) * .5) ? -1 : after, new boolean[2]);
            }
            return null;
        }
        void first(Doer A) {
            A.look(Aim.eyes(1), .6, .4);
            A.pause(.6);
            goes(A, one, toOne, faces);
        }
        void second(Doer B) {
            B.look(Aim.eyes(0), .8, .4);
            B.pause(.9);
            goes(B, two, toTwo, turns);
        }
        private void goes(Doer d, List<double[]> way, double[] to, double h) {
            if (after == d.which) d.until(() -> there[1 - d.which], 40);
            arrive(d, way, to, h, 1.8);
            there[d.which] = true;
        }
    }

    /** Where the first of them lies: where it already does, or the best place near it with room for the other. */
    static List<Spot> beds(Cast c, String move, java.util.function.ToDoubleFunction<Spot> other) {
        if (c.lies) return List.of(new Spot(0, c.atA[0], c.atA[1], c.atA[2]));
        Worth worth = (x, z, h) -> {
            double own = fits(c.land, c.a, move, x, z, h, false);
            return own >= NO ? NO : own + other.applyAsDouble(new Spot(0, x, z, h));
        };
        double here = worth.of(c.atA[0], c.atA[1], c.atA[2]);
        List<Spot> all = new ArrayList<>(seek(c.atA[0], c.atA[1], c.seed, 14, 700, worth));
        if (here < NO) all.addFirst(new Spot(here, c.atA[0], c.atA[1], c.atA[2]));
        return all.subList(0, Math.min(6, all.size()));
    }
    /** The first of them on its way to its bed, and down. */
    static List<double[]> toBed(Cast c, Spot p, double wide) {
        return c.lies ? List.of(new double[]{p.x(), p.z()}) : c.way(c.a, c.atA, of(p.x(), 0, p.z()), p.h(), rounds(c.b, c.atB[0], c.atB[1], c.atB[2], wide));
    }
    static void beds(Cast c, Doer A, List<double[]> way, Spot p) {
        if (c.lies) return;
        A.look(Aim.eyes(1), .5, .5);
        A.pause(.8);
        A.away(.6);
        arrive(A, way, of(p.x(), 0, p.z()), p.h(), 1.6);
        A.pause(.4);
        A.down();
        A.pause(.4);
    }
}
