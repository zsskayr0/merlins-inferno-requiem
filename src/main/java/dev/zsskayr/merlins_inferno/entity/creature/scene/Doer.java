package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Place.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Stage.HZ;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Take.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * One of the two in a scene: what its part may tell it to do. It goes where it is told on its own feet, leans, looks and brings its head
 * to things, each on a soft spring, while its body lies to the ground under it and its tail goes round what stands there. Headings are
 * radians, 0 to -Z and to the left of that; ahead, aside and up are in blocks.
 */
final class Doer {
    /** A move over whatever it was at before. */
    private static final class Move {
        final String clip;
        final double fade;
        double time, share, rate;
        Move(String clip, double time, double share, double fade, double rate) {
            this.clip = clip;
            this.time = time;
            this.share = share;
            this.fade = fade;
            this.rate = rate;
        }
    }
    /** Something new that it is going over to. */
    private static final class Next<T> {
        final T what;
        final double time;
        double share;
        Next(T what, double share, double time) {
            this.what = what;
            this.share = share;
            this.time = time;
        }
    }

    final Figure body;
    final Land land;
    final int which;
    /** 1, or -1 where left is right: all that it is told is then done the other way round. {@code flip}: and its moves are seen in a mirror. */
    int side = 1;
    boolean flip;
    /** Its tail does not make way for the other one. */
    boolean still;
    /** What else its tail makes way for. */
    List<Land.Round> shuns = List.of();
    Stage stage;
    Stage.Part part;

    private final double heavy;

    final double[] n = new double[COUNT];
    private final double[] goal = new double[COUNT], time = new double[COUNT], speed = new double[COUNT];
    private final boolean[] going = new boolean[COUNT];
    private final List<Move> moves = new ArrayList<>();
    private final List<Next<Aim>> looks = new ArrayList<>(), heads = new ArrayList<>();
    private final List<Next<Bit>> bits = new ArrayList<>();
    private final List<Next<Hold>> holds = new ArrayList<>();
    private final List<Next<String>> faces = new ArrayList<>();
    /** What it goes somewhere in. */
    String gait = "walk";
    /** Where it swings its tail to of its own will, or not a number; and in how long. */
    private double swings = Double.NaN, swift = .32;
    /** How fast it goes, in blocks a second, and how fast its tail beats. */
    private double pace, beats = 3, phase, wag;
    private boolean seated;
    /** How high the ground has it, and how far over that it is in a leap. */
    private double rests, lift;
    /** Whom it is on instead of the ground, how high over where that one is, and how much of it is there already. */
    private Doer under;
    private double high, up;
    /** How it swims; null where there is ground. */
    final Swim swim;

    Doer(Figure body, Land land, int which, double[] at, String move) {
        this.body = body;
        heavy = body.breed.heavy(body.scale);
        this.land = land;
        this.which = which;
        n[X] = at[0];
        n[Z] = at[1];
        n[H] = at[2];
        n[DIR + 2] = -1;
        moves.add(new Move(move, which * 2, 1, 1, 1));
        looks.add(new Next<>(Aim.at(0, 0, 0), 1, 1));
        heads.add(new Next<>(Aim.at(0, 0, 0), 1, 1));
        bits.add(new Next<>(new Bit(Aim.Part.TIP, 1), 1, 1));
        faces.add(new Next<>("tame", 1, 1));
        phase = which * 2;
        swim = land.lava ? new Swim(this) : null;
    }

    // ---- what its part tells it

    void pause(double seconds) { part.pause(seconds); }
    void until(BooleanSupplier is, double most) { part.until(is, most); }
    /** From now on there is something to be heard or felt of it. */
    void cue(Cue what, double seconds) { stage.cue(what, which, seconds); }

    /** Goes over to another move, in so many seconds, at so much of its speed. */
    void set(String clip, double fade, double rate) { moves.add(new Move(clip, 0, 0, fade, rate)); }
    void set(String clip, double fade) { set(clip, fade, 1); }
    double seconds(String clip) { return body.breed.seconds(clip); }
    void soft(int channel, double to, double seconds) {
        if (!going[channel]) speed[channel] = 0;
        going[channel] = true;
        goal[channel] = to;
        time[channel] = seconds;
    }
    /** Its body over its feet: aside, up, back, and turned about each of the three, in radians. */
    void lean(double seconds, double... by) { for (int i = 0; i < 6; i++) soft(BODY + i, i == 0 || i > 3 ? by[i] * side : by[i], seconds); }
    void upright(double seconds) { lean(seconds, 0, 0, 0, 0, 0, 0); }
    void look(Aim at, double share, double seconds) {
        turnTo(looks, at, n[LOOK] < .01, Math.max(.25, seconds * 1.6));
        soft(LOOK, share, seconds);
    }
    void away(double seconds) { soft(LOOK, 0, seconds); }
    private static <T> void turnTo(List<Next<T>> all, T to, boolean afresh, double seconds) {
        if (afresh) all.clear();
        all.add(new Next<>(to, all.isEmpty() ? 1 : 0, seconds));
    }
    /** Brings a part of its head to something, looking along {@code way}, turned about that by {@code roll}. */
    void touch(Aim.Part part, double cheek, Aim at, double[] way, double roll, double share, double seconds) {
        boolean afresh = n[HEAD] < .01;
        Bit bit = new Bit(part, part == Aim.Part.CHEEK ? cheek * side : 1);
        double[] d = unit(way);
        roll *= side;
        if (afresh) for (int i = 0; i < 4; i++) {
            going[DIR + i] = false;
            n[DIR + i] = i < 3 ? d[i] : roll;
        } else for (int i = 0; i < 4; i++) soft(DIR + i, i < 3 ? d[i] : roll, seconds);
        turnTo(heads, side < 0 ? at.mirrored() : at, afresh, Math.max(.3, seconds * 1.6));
        if (afresh || !bits.getLast().what.equals(bit)) turnTo(bits, bit, afresh, Math.max(.3, seconds * 1.6));
        soft(HEAD, share, seconds);
    }
    void touch(Aim.Part part, Aim at, double[] way, double roll, double seconds) { touch(part, -1, at, way, roll, 1, seconds); }
    void tip(Aim at, double[] way, double seconds) { touch(Aim.Part.TIP, 1, at, way, 0, 1, seconds); }
    void release(double seconds) { soft(HEAD, 0, seconds); }
    void face(String to) {
        if (faces.getLast().what.equals(to)) return;
        while (faces.size() > 1) faces.removeFirst();
        faces.add(new Next<>(to, 0, .35));
    }
    void nod(double to, double seconds) { soft(NOD, to, seconds); }
    /** What it nods of its own will. */
    double nods() { return nods; }
    private double nods;
    void tilt(double to, double seconds) { soft(TILT, to, seconds); }
    void gape(double to, double seconds) { soft(GAPE, to, seconds); }
    void wag(double much, double seconds) { soft(WAG, much, seconds); }
    void wag(double much, double seconds, double fast) {
        wag(much, seconds);
        beats = fast;
    }
    void tail(double up, double seconds) { soft(TAIL_UP, up, seconds); }
    /** Swings its tail to one side and holds it there, however the ground lies: radians, its right first. */
    void swing(double to, double seconds) {
        swings = to;
        swift = seconds;
    }
    void hangs() { swings = Double.NaN; }
    /** Whether it is at a move now. */
    boolean at(String clip) { return moves.getLast().clip.equals(clip); }
    void rear(double up, double seconds) { soft(REAR, up, seconds); }
    /** Lays its paws on something, the right one first; with null it takes them off again. */
    void hold(Hold on, double seconds) {
        if (on != null) {
            holds.clear();
            holds.add(new Next<>(on, 1, 1));
        }
        soft(GRIP, on == null ? 0 : 1, seconds);
    }
    double x() { return n[X]; }
    double z() { return n[Z]; }
    double heading() { return n[H]; }
    /** A way to face: so far to its left of where it does, and up. */
    double[] toward(double turn, double up) {
        double[] f = Vec.heading(n[H] + turn * side, 0);
        return of(f[0], up, f[2]);
    }
    /** A place so far ahead of it, to its right and over its feet. */
    double[] spot(double ahead, double right, double up) {
        double[] f = Vec.heading(n[H], 0);
        right *= side;
        return of(n[X] + f[0] * ahead - f[2] * right, n[Y] + up, n[Z] + f[2] * ahead + f[0] * right);
    }

    /** Walks along a line of places (x, z, heading) to the last of them; its feet take the pace it goes at. */
    void go(double[] to, double heading, double fast, double starts, double brakes, List<double[]> via) {
        List<double[]> stops = new ArrayList<>();
        stops.add(of(n[X], n[Z], n[H]));
        stops.addAll(via);
        stops.add(of(to[0], to[1], heading));
        Line line = Line.through(stops);
        double own = body.pace(gait), along = 0, all = line.length;
        if (!moves.getLast().clip.equals(gait)) set(gait, .35, .2);
        Move step = moves.getLast();
        if (pace < .01) pace = 0;
        while (all - along > .015) {
            pace = Math.min(Math.min(pace + starts / HZ, fast), Math.max(.12, Math.sqrt(2 * brakes * Math.max(0, all - along))));
            along = Math.min(all, along + pace / HZ);
            step.rate = pace / own;
            double[] p = line.at(along), a = line.at(along - .25), b = line.at(along + .25);
            n[X] = p[0];
            n[Z] = p[1];
            n[H] += clamp(wrap(headingOf(b[0] - a[0], b[1] - a[1]) - n[H]) * .25, -2.8 / HZ / heavy, 2.8 / HZ / heavy);
            part.pause();
        }
        n[X] = to[0];
        n[Z] = to[1];
        pace = 0;
        set("idle", .45);
        double left = wrap(heading - n[H]), from = n[H];
        if (Math.abs(left) > .002) {
            int count = Math.max(12, (int) Math.ceil(Math.abs(left) / 2 * HZ * heavy));
            for (int i = 1; i <= count; i++) {
                n[H] = from + left * smooth(i / (double) count);
                part.pause();
            }
        }
    }
    void go(double[] to, double heading, double fast) { go(to, heading, fast, fast / .55, fast / .6, List.of()); }
    /** Follows a way that was found for it, and turns to the start of it where it stands if that is far round. */
    void stroll(List<double[]> way, double heading, double fast, double brakes) {
        double d = Line.turns(new double[]{n[X], n[Z]}, n[H], way);
        if (d != 0) shift(0, 0, d, .55 + Math.abs(d) * .5);
        go(way.getLast(), heading, fast, fast / .55, brakes, Line.stops(way));
    }
    void stroll(List<double[]> way, double heading, double brakes) { stroll(way, heading, body.pace("walk"), brakes); }
    /** Moves over by so much and turns by so much, foot by foot: each stays where it is until it is lifted. */
    void shift(double ahead, double right, double turn, double seconds) { shift(ahead, right, turn, seconds, false); }
    private void shift(double ahead, double right, double turn, double seconds, boolean sharp) {
        seconds *= heavy;
        double[] f = Vec.heading(n[H], 0);
        double x0 = n[X], z0 = n[Z], h0 = n[H], x1 = x0 + f[0] * ahead - f[2] * right, z1 = z0 + f[2] * ahead + f[0] * right, h1 = h0 + turn, far = 0;
        double[][] was = feet(x0, z0, h0), goes = feet(x1, z1, h1);
        for (int i = 0; i < 4; i++) far = Math.max(far, len(mad(was[i], goes[i], -1)));
        int steps = Math.max(1, (int) Math.ceil(far / (body.length * .16)));
        double count = seconds * HZ;
        for (int c = 1; c <= count; c++) {
            double t = c / count, e = sharp ? 1 - Math.pow(1 - t, 2.2) : smooth(t);
            n[X] = lerp(x0, x1, e);
            n[Z] = lerp(z0, z1, e);
            n[H] = lerp(h0, h1, e);
            double[][] now = feet(n[X], n[Z], n[H]);
            for (int i = 0; i < 4; i++) {
                double y = t * steps * 2 - PAIRS[i], k = Math.max(0, Math.floor(y / 2)), g = y < 0 ? 0 : clamp(y - k * 2, 0, 1);
                double done = Math.min(1, (k + smooth(g)) / steps), lifted = Math.sin(g * Math.PI);
                n[FEET + i * 4] = lerp(was[i][0], goes[i][0], done) - now[i][0];
                n[FEET + i * 4 + 1] = g > 0 && g < 1 ? lifted * Math.min(.5, .12 + far / steps * .22) : 0;
                n[FEET + i * 4 + 2] = lerp(was[i][2], goes[i][2], done) - now[i][2];
                n[FEET + i * 4 + 3] = lifted;
            }
            part.pause();
        }
        n[X] = x1;
        n[Z] = z1;
        n[H] = h1;
        Arrays.fill(n, FEET, FEET + 16, 0);
    }
    /** Leaps, all four feet off the ground: so far ahead and to its right, so high, and turning by so much. */
    void hop(double ahead, double right, double up, double turn, double seconds) {
        double[] f = Vec.heading(n[H], 0);
        double x0 = n[X], z0 = n[Z], h0 = n[H], x1 = x0 + f[0] * ahead - f[2] * right * side, z1 = z0 + f[2] * ahead + f[0] * right * side;
        int count = (int) Math.max(4, seconds * HZ);
        for (int c = 1; c <= count; c++) {
            double t = c / (double) count;
            n[X] = lerp(x0, x1, t);
            n[Z] = lerp(z0, z1, t);
            n[H] = h0 + turn * side * smooth(t);
            lift = up * 4 * t * (1 - t);
            part.pause();
        }
        lift = 0;
        if (!land.flat()) for (int i = 0; i < 4; i++) n[FEET + i * 4 + 1] = 0;
    }
    /** Leaps onto the other one, so far ahead and onto what is so high there. */
    void mounts(Doer on, double high, double ahead, double over, double seconds) {
        double[] f = Vec.heading(n[H], 0);
        double x0 = n[X], z0 = n[Z];
        int count = (int) Math.max(4, seconds * HZ);
        under = on;
        this.high = high;
        for (int c = 1; c <= count; c++) {
            double t = c / (double) count;
            n[X] = x0 + f[0] * ahead * t;
            n[Z] = z0 + f[2] * ahead * t;
            up = smooth(clamp(t * 1.25, 0, 1));
            lift = over * 4 * t * (1 - t);
            part.pause();
        }
        lift = 0;
    }
    /** Walks straight ahead over it. {@code high}: what is under it after so many blocks; its body follows that from one pair of feet to the other. */
    void over(double ahead, java.util.function.DoubleUnaryOperator high, double fast) {
        double[] f = Vec.heading(n[H], 0);
        double x0 = n[X], z0 = n[Z], own = body.pace(gait), half = (body.stance(0)[2] - body.stance(2)[2]) / 2, along = 0;
        set(gait, .35, .2);
        Move step = moves.getLast();
        while (ahead - along > .01) {
            pace = Math.min(Math.min(pace + fast / .55 / HZ, fast), Math.max(.08, Math.sqrt(2 * fast / .6 * (ahead - along))));
            along = Math.min(ahead, along + pace / HZ);
            step.rate = pace / own;
            n[X] = x0 + f[0] * along;
            n[Z] = z0 + f[2] * along;
            double before = high.applyAsDouble(along + half), after = high.applyAsDouble(along - half);
            this.high += ((before + after) / 2 - this.high) * Math.min(1, 8.0 / HZ);
            soft(BODY + 3, Math.atan2(before - after, half * 2), .3);
            part.pause();
        }
        pace = 0;
        set("idle", .45);
        soft(BODY + 3, 0, .4);
    }
    /** Which feet step first: a pair of them across. */
    private static final int[] PAIRS = {0, 1, 1, 0};
    private double[][] feet(double x, double z, double h) {
        double[][] out = new double[4][];
        for (int i = 0; i < 4; i++) {
            double[] p = turned(h, body.stance(i));
            out[i] = of(p[0] + x, p[1], p[2] + z);
        }
        return out;
    }
    /** As {@link #shift}, the other way round where all is mirrored. */
    void over(double ahead, double right, double turn, double seconds, boolean sharp) { shift(ahead, right * side, turn * side, seconds, sharp); }
    void over(double ahead, double right, double turn, double seconds) { over(ahead, right, turn, seconds, false); }
    /** One step of a run round a loop, so far along it and at this pace. */
    void dash(Loop loop, double along, double fast) {
        double[] p = loop.at(along);
        double was = n[H];
        if (!moves.getLast().clip.equals("run")) set("run", .28, .4);
        n[X] = p[0];
        n[Z] = p[1];
        n[H] += clamp(wrap(p[2] - n[H]) * .16, -3.8 / HZ / heavy, 3.8 / HZ / heavy);
        pace = fast;
        moves.getLast().rate = fast / body.pace("run");
        soft(BODY + 5, clamp(wrap(n[H] - was) * HZ * fast * .036, -.27, .27), .25);
        part.pause();
    }
    void halts(double fade) {
        pace = 0;
        set("idle", fade);
        soft(BODY + 5, 0, .3);
    }
    void play(String clip, double fade, double rate, double early, String then, double rest) {
        set(clip, fade, rate);
        pause(seconds(clip) / rate - early);
        set(then, rest);
    }
    void play(String clip, double early) { play(clip, .35, 1, early, "idle", .4); }
    void down(double rate) {
        pace = 0;
        String sits = body.breed.sits();
        if (sits != null) {
            set(sits, .35, rate);
            pause(seconds(sits) / rate - .2);
        }
        play("lie_down", sits == null ? .35 : .3, rate, .15, "lie", .5);
    }
    void down() { down(.8); }

    // ---- and what goes on by itself

    /** Those of its numbers that say how much of something there is. */
    private static final java.util.BitSet SHARES = java.util.BitSet.valueOf(new long[]{1L << LOOK | 1L << HEAD | 1L << GRIP});

    void tick(double dt, Doer other) {
        for (Move m : moves) {
            m.time += dt * m.rate;
            if (m.share < 1) m.share = Math.min(1, m.share + dt / m.fade);
        }
        int over = moves.size() - 1;
        while (over > 0 && moves.get(over).share < 1) over--;
        moves.subList(0, over).clear();

        if (swim != null) {
            springs(dt);
            swim.tick(dt);
            phase += dt * beats;
            n[WAG] = wag * Math.sin(phase) + swim.bend;
            return;
        }
        double lies = 0;
        for (Move m : moves) lies = lerp(lies, Breed.lies(m.clip) ? 1 : 0, smooth(m.share));
        double[] seat = seat(land, body, n[X], n[Z], n[H], lies);
        double soon = seated ? Math.min(1, dt * (pace > 4 ? 9 : 7)) : 1;
        seated = true;
        rests += (seat[0] - rests) * soon;
        n[Y] = rests + lift;
        if (!land.flat() && lift > 0) for (int i = 0; i < 4; i++) n[FEET + i * 4 + 1] = lift;
        if (under != null) sits(seat);
        n[PIT] += (seat[1] - n[PIT]) * soon;
        n[ROL] += (seat[2] - n[ROL]) * soon;

        springs(dt);
        phase += dt * beats;
        round(dt, other);
        n[GOES] += (clamp(pace, 0, 1) - n[GOES]) * Math.min(1, dt * 6);
        n[QUICK] += (clamp(Math.max(pace - 3, whips - 1) / 3, 0, 1) - n[QUICK]) * Math.min(1, dt * 5);
        n[WAG] = wag * Math.sin(phase) + bend;
    }
    /** How fast the move it is at goes. */
    void rate(double rate) { moves.getLast().rate = rate; }
    /** All that comes to where it is to be on a spring, and all that takes the place of what was before. */
    private void springs(double dt) {
        double sways = n[WAG];
        n[WAG] = wag;
        if (swim != null) n[NOD] = nods;
        for (int c = BODY; c < COUNT; c++) if (going[c]) {
            double w = 2 / Math.max(.04, time[c]), e = n[c] - goal[c], j = (speed[c] + w * e) * dt, q = 1 / (1 + w * dt + .48 * w * w * dt * dt + .235 * Math.pow(w * dt, 3));
            speed[c] = (speed[c] - w * j) * q;
            n[c] = clamp(goal[c] + (e + j) * q, SHARES.get(c) ? 0 : -20, SHARES.get(c) ? 1 : 20);
        }
        wag = n[WAG];
        nods = n[NOD];
        n[WAG] = sways;
        come(looks, dt);
        come(heads, dt);
        come(bits, dt);
        come(faces, dt);
    }
    /** Where the other one has it: it goes up and down with that, and lies as that slopes. */
    private void sits(double[] seat) {
        double[] its = under.n, at = turned(-its[H], of(n[X] - its[X], 0, n[Z] - its[Z]));
        double right = Math.tan(its[ROL]), back = -Math.tan(its[PIT]);
        n[Y] = lerp(rests, its[Y] + its[BODY + 1] + high + right * at[0] + back * (at[2] - under.body.body()), up) + lift;
        double[] slope = turned(its[H] - n[H], of(right, 0, back));
        seat[1] = lerp(seat[1], Math.atan(-slope[2]), up);
        seat[2] = lerp(seat[2], Math.atan(slope[0]), up);
        if (land.flat()) return;
        double s = Math.sin(n[H]), c = Math.cos(n[H]);
        for (int i = 0; i < 4; i++) {
            double[] p = body.stance(i);
            double on = n[Y] + slope[0] * p[0] + slope[2] * (p[2] - body.body());
            n[FEET + i * 4 + 1] = lerp(lift, on - land.tread(n[X] + c * p[0] + s * p[2], n[Z] - s * p[0] + c * p[2], n[H]), up) + n[FEET + i * 4 + 3] * .08 * body.length / 3;
        }
    }
    private static <T> void come(List<Next<T>> all, double dt) {
        Next<T> last = all.getLast();
        if (last.share < 1) last.share = Math.min(1, last.share + dt / last.time);
        if (last.share >= 1) while (all.size() > 1) all.removeFirst();
    }

    /** How its tail is bent round what is there: as it is, as it is to be, and what the turns it takes do to it. */
    private double bend, bent, bends, swerve, was = Double.NaN, whips;
    private int beat;
    private void round(double dt, Doer other) {
        double turn = Double.isNaN(was) ? 0 : wrap(n[H] - was) / dt;
        was = n[H];
        whips = Math.abs(turn) * body.length * .4;
        swerve += ((pace > 1 ? clamp(-turn / pace * body.length * .55, -1.1, 1.1) : 0) - swerve) * Math.min(1, dt * 5);
        if (++beat % 4 == 1) {
            List<Land.Round> others = !still && pace < 4 && other.pace < 4 ? rounds(other.body, other.n[X], other.n[Z], other.n[H], 1.5) : List.of();
            String move = body.breed.moves.contains(moves.getLast().clip) ? moves.getLast().clip : "idle";
            int count = body.tails();
            double[][] joints = new double[count][];
            for (int t = 0; t < count; t++) {
                joints[t] = body.tail(move, t + 1);
                if (flip) joints[t][0] = -joints[t][0];
            }
            double best = 1e9, s = Math.sin(n[H]), c = Math.cos(n[H]), to = bent;
            for (int i = -8; i <= 8; i++) {
                double b = i * .22, cost = (b - swerve) * (b - swerve) * .3 + (b - bent) * (b - bent) * .3, g = 0, x = joints[0][0], y = joints[0][2];
                for (int t = 1; t < count; t++) {
                    g += b * t / count * 2 / count;
                    double u = joints[t][0] - joints[t - 1][0], v = joints[t][2] - joints[t - 1][2];
                    x += u * Math.cos(g) + v * Math.sin(g);
                    y += v * Math.cos(g) - u * Math.sin(g);
                    double wx = n[X] + c * x + s * y, wz = n[Z] - s * x + c * y;
                    if (!land.flat()) {
                        double near = Math.max(0, 1.1 - land.room(wx, wz));
                        cost += near * near * 6;
                    }
                    for (Land.Round q : shuns) {
                        double near = Math.max(0, 1.3 - Math.hypot(wx - q.x(), wz - q.z()));
                        cost += near * near * 8;
                    }
                    for (Land.Round q : others) {
                        double near = Math.max(0, 2.6 - Math.hypot(wx - q.x(), wz - q.z()));
                        cost += near * near * 1.5;
                    }
                }
                if (cost < best) {
                    best = cost;
                    to = b;
                }
            }
            bent = Double.isNaN(swings) ? to : swings;
            if (beat == 1) bend = bent;
        }
        double w = 2 / (Double.isNaN(swings) ? .32 : swift), e = bend - bent, j = (bends + w * e) * dt, q = 1 / (1 + w * dt + .48 * w * w * dt * dt);
        bends = (bends - w * j) * q;
        bend = bent + (e + j) * q;
    }

    void keep(Role role, List<float[]> all) {
        int frame = all.size();
        role.frame(all, n);
        for (Move m : moves) role.strand(role.moves(), m, m.clip, frame, m.share, m.time, true);
        for (Next<Aim> l : looks) role.strand(role.looks(), l, l.what, frame, l.share, 0, false);
        for (Next<Aim> h : heads) role.strand(role.heads(), h, h.what, frame, h.share, 0, false);
        for (Next<Bit> b : bits) role.strand(role.bits(), b, b.what, frame, b.share, 0, false);
        for (Next<Hold> h : holds) role.strand(role.holds(), h, h.what, frame, h.share, 0, false);
        for (Next<String> f : faces) role.strand(role.faces(), f, f.what, frame, f.share, 0, false);
    }
}
