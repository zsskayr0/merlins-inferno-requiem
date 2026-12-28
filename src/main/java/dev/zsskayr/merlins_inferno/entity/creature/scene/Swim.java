package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Take.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.function.BooleanSupplier;

/**
 * How one of the two goes through lava in a scene. It is told a course, which says every moment how fast and which way it would like to go, and
 * its body answers as a swimming one does: it goes where its nose points, turns no faster than its size lets it, leans into it, and leaves the
 * lava only in a leap. Slowly it also drifts sideways, the way a floating body is paddled over. The surface is at 0; all else is in blocks and seconds.
 */
final class Swim {
    /** What it would like: the velocity, and for one that hardly moves where it is to face, or not a number. */
    interface Course { void steer(double[] wish); }

    private final Doer d;
    private final double[] n;
    /** Its size to the drawn one, its length, and how high its feet are when it floats. */
    final double k, length, line;
    private final boolean tad;
    double x, y, z, h, a, bank, pace, turn, tilt;
    private double vx, vy, vz, px, py, pz;
    private double faces = Double.NaN;
    private Course course = w -> {};
    private final double[] wish = new double[3];
    /** How much quicker than usual it turns and gathers pace. */
    double nimble = 1;
    /** It is out of the lava, and how hard it is pulled back. */
    boolean air;
    private double falls = 15;
    /** How far it is turned about its own length, and tipped, of its own will. */
    private final double[] spin = new double[3], tip = new double[3];
    /** How its tail is bent by the way it goes. */
    double bend;
    private double curl, acts, clock, stills = 1, hangs;
    private boolean sleeps;
    /** One it swims round rather than through, and how fast that takes it aside. */
    Swim shuns;
    private double sideX, sideZ;

    Swim(Doer d) {
        this.d = d;
        n = d.n;
        k = d.body.scale;
        length = d.body.length;
        tad = KrandalAge.tadpole(d.body.days);
        line = -(tad ? 1.02 : KrandalTuning.FLOAT_DEPTH - .12) * k;
        x = n[X];
        y = line;
        z = n[Z];
        h = n[H];
        clock = d.which * 1.7;
        n[Y] = y;
    }

    // ---- what it is told

    void course(Course to) {
        course = to;
        faces = Double.NaN;
    }
    /** Stays about where it is, facing some way. */
    void rests(double facing) {
        double x0 = x, z0 = z;
        course = w -> {
            w[0] = (x0 - x) * .5;
            w[1] = (line - deep - y) * 1.5;
            w[2] = (z0 - z) * .5;
        };
        faces = facing;
    }
    void rests() { rests(h); }
    /** The same at a place it is all but at. */
    void rests(double tx, double tz, double facing) {
        rests(facing);
        course = w -> {
            w[0] = clamp((tx - x) * .9, -.12 * length, .12 * length);
            w[1] = (line - deep - y) * 1.5;
            w[2] = clamp((tz - z) * .9, -.12 * length, .12 * length);
        };
    }
    /** Where it is as it begins: its feet so high over the surface. */
    void from(double at) { n[Y] = y = Math.min(at, line); }
    /** From wherever it is up to the surface at a place, no faster than that. */
    void comes(double tx, double tz, double fast) {
        faces = Double.NaN;
        course = w -> {
            double ex = tx - x, ey = line - y, ez = tz - z, far = Math.sqrt(ex * ex + ey * ey + ez * ez), v = Math.min(fast, far * .9 + .1);
            if (far < .05) return;
            w[0] = ex / far * v;
            w[1] = Math.min(ey / far * v, ey * 1.4);
            w[2] = ez / far * v;
        };
    }
    /** How deep under where it floats it goes from now on, and how fast it gets there. */
    void deep(double to, double fast) {
        deepens = to;
        sinks = fast;
    }
    double deepNow() { return deep; }
    private double deep, deepens, sinks = 1;
    /** To a place at the surface or so deep under it, no faster than that, and slower as it gets there. */
    void to(double tx, double tz, double fast) {
        faces = Double.NaN;
        course = w -> {
            double ex = tx - x, ez = tz - z, far = Math.hypot(ex, ez), v = Math.min(fast, far * .9 + .1);
            w[0] = far < .05 ? 0 : ex / far * v;
            w[2] = far < .05 ? 0 : ez / far * v;
            w[1] = (line - deep - y) * 1.4;
        };
    }
    double far(double tx, double tz) { return Math.hypot(tx - x, tz - z); }
    /** The same, and waits until it is there. {@code near}: that is close enough. */
    void goes(double tx, double tz, double fast, double near, double most) {
        to(tx, tz, fast);
        d.until(() -> far(tx, tz) < near, most);
    }
    /** Round a place, to its left with 1 and to its right with -1, so deep under the surface. */
    void round(double cx, double cz, double wide, int way, double fast) {
        faces = Double.NaN;
        course = w -> {
            double at = Math.atan2(z - cz, x - cx) - way * Math.min(.9, fast * .45 / wide + .15), ex = cx + Math.cos(at) * wide - x, ez = cz + Math.sin(at) * wide - z, l = Math.max(.01, Math.hypot(ex, ez));
            w[0] = ex / l * fast;
            w[2] = ez / l * fast;
            w[1] = (line - deep - y) * 1.4;
        };
    }
    /** What of a place by the other one is asked for each moment: so far ahead of its middle, to its right, and under where it would float itself. */
    interface Slot { double[] at(); }
    private static final double BACK = .9;
    /** Keeps to a place by the other one, however that one goes: at its pace and facing as it does, once it is there. */
    void keeps(Swim o, double fast, Slot slot) {
        double[] was = new double[3];
        boolean[] any = {false};
        course = w -> {
            double[] s = slot.at(), f = Vec.heading(o.h, 0);
            double gx = o.x + f[0] * s[0] - f[2] * s[1], gz = o.z + f[2] * s[0] + f[0] * s[1], gy = line - s[2];
            double[] own = {any[0] ? (gx - was[0]) * Stage.HZ : 0, any[0] ? (gy - was[1]) * Stage.HZ : 0, any[0] ? (gz - was[2]) * Stage.HZ : 0};
            was[0] = gx;
            was[1] = gy;
            was[2] = gz;
            any[0] = true;
            double ex = gx - x, ez = gz - z, far = Math.hypot(ex, ez), more = Math.min(fast, far * 1.5);
            double ox = own[0], oz = own[2], l = Math.hypot(ox, oz), back = -(ex * f[0] + ez * f[2]);
            // one so long does not go round for a place it is only just past: it lets itself be caught up with
            if (!tad && back > 0 && back < length * .6 && far - back < length * .3 && Math.abs(wrap(h - o.h)) < .9) more = Math.min(more, BACK);
            if (l > fast) {
                ox *= fast / l;
                oz *= fast / l;
            }
            w[0] = ox + (far < .01 ? 0 : ex / far * more);
            w[2] = oz + (far < .01 ? 0 : ez / far * more);
            w[1] = clamp(own[1], -3, 3) + (gy - y) * 2.2;
            faces = far < length * .8 ? o.h + (s.length > 3 ? s[3] : 0) : Double.NaN;
        };
    }
    /** Lies on the other one: its belly so high over that one's feet and so far ahead of its middle, and goes as that one goes, tipped as it is. */
    void rides(Swim o, double ahead, double high) {
        hangs = 0;
        course = null;
        on = o;
        this.ahead = ahead;
        this.high = high;
    }
    private Swim on;
    private double ahead, high;
    boolean riding() { return on != null; }
    void off() {
        on = null;
        rests();
    }
    /** How high the place it would ride at is now. */
    static double over(Swim o, double ahead, double high) { return o.y + MIDDLE * o.k + (high - MIDDLE * o.k) * Math.cos(o.a) + ahead * Math.sin(o.a); }

    /** Out of the lava: gathers pace downward first, then up and over: so high, so far, falling so hard. Waits until it is back in. */
    void leaps(double high, double far, double falls, double dips, double fast) {
        double facing = h;
        double[] f = Vec.heading(facing, 0);
        faces = Double.NaN;
        nimble *= 1.7;
        course = w -> {
            w[0] = f[0] * fast * .8;
            w[1] = -fast * .75;
            w[2] = f[2] * fast * .8;
        };
        d.until(() -> y < line - dips, 3);
        double up = Math.sqrt(2 * falls * high), over = far / (2 * up / falls), v = Math.hypot(up, over), rise = Math.atan2(up, over);
        course = w -> {
            w[0] = f[0] * over * 1.02;
            w[1] = up;
            w[2] = f[2] * over * 1.02;
            pace += (v - pace) * .05;
        };
        d.until(() -> y > line - .25 * k && a > rise * .55, 3);
        nimble /= 1.7;
        this.falls = falls;
        air = true;
        vx = f[0] * over;
        vz = f[2] * over;
        vy = up;
        d.cue(Cue.SNORT, .4);
        d.until(() -> !air, 5);
        d.cue(Cue.THUD, .3);
        // what it brought along takes it on ahead, and up again
        course = w -> {
            w[0] = f[0] * over * .5;
            w[1] = (line - y) * 1.6;
            w[2] = f[2] * over * .5;
        };
    }
    /** Once or more about its own length, to its left with a positive one. */
    void rolls(double turns, double seconds) {
        double from = spin[0], to = from + turns * TAU;
        int count = (int) Math.round(seconds * Stage.HZ);
        for (int i = 1; i <= count; i++) {
            spin[0] = from + (to - from) * smooth(i / (double) count);
            spin[1] = spin[0];
            d.pause(1.0 / Stage.HZ);
        }
        spin[0] = spin[1] = 0;
    }
    /** Leans over to a side, or puts its nose up, and stays so. */
    void leans(double to, double seconds) {
        spin[1] = to;
        spin[2] = seconds;
    }
    void tips(double to, double seconds) {
        tip[1] = to;
        tip[2] = seconds;
    }
    /** Bends its tail round to a side, its right with a positive one, and keeps it there. */
    void curls(double to) { curl = to; }
    /** Something it does once in place of swimming, for so long. */
    void does(String clip, double fade, double rate) {
        d.set(clip, fade, rate);
        acts = clock + d.seconds(clip) / rate - fade;
    }
    void sleeps(boolean is) { sleeps = is; }
    void until(BooleanSupplier is, double most) { d.until(is, most); }

    // ---- and what its body makes of it

    private static double ease(double[] s, double dt) { return s[0] += (s[1] - s[0]) * Math.min(1, dt * 3 / Math.max(.05, s[2])); }

    void tick(double dt) {
        clock += dt;
        deep += clamp(deepens - deep, -sinks * dt, sinks * dt);
        double was = h, wasA = a;
        if (on != null) sits(dt);
        else if (air) flies(dt);
        else swims(dt);
        if (shuns != null) shuns(dt);
        double turns = wrap(h - was) / dt, tilts = (a - wasA) / dt, v = Math.max(pace, length * .35);
        turn += (turns - turn) * Math.min(1, dt * 6);
        tilt += (tilts - tilt) * Math.min(1, dt * 7);
        double leans = clamp(turn * Math.min(1, pace / length) * .42, -.6, .6);
        bank += (leans - bank) * Math.min(1, dt * 3.5);
        // its tail comes after it, along the way it took
        double back = length * .5, to = clamp(-turn * back / v, -1.5, 1.5) * clamp(pace / (length * .15), 0, 1) + curl;
        bend += (to - bend) * Math.min(1, dt * (curl != 0 ? 1.1 : 4));
        double up = clamp(tilt * back / v, -1, 1) * (air ? 1.15 : .8);
        // a grown one keeps its eyes out as it goes along the surface
        if (!tad) n[NOD] = d.nods() + (raised += ((air || y < line - .5 * k ? 0 : pace > length * .06 ? .17 : .05) - raised) * Math.min(1, dt * 2.5));
        n[TAIL_UP] += (up + tails - n[TAIL_UP]) * Math.min(1, dt * 7);

        double depth = line - y, near = clamp(1 - depth / (1.2 * k + .3), 0, 1) * (air || on != null ? 0 : 1);
        stills += ((pace < length * .1 ? 1 : .35) - stills) * Math.min(1, dt * 1.5);
        double much = near * stills * (.025 + .045 * Math.sqrt(k)), s = Math.sin(clock0() * 1.25 + x * .12 + z * .09), c = Math.cos(clock0() * 1.05 + x * .1 - z * .12);
        n[X] = x;
        n[Y] = y + s * much;
        n[Z] = z;
        n[H] = h;
        n[PIT] = a + ease(tip, dt) + c * much * .22;
        n[ROL] = bank + ease(spin, dt) + s * c * much * .3;
        clips();
    }
    /** The clock both have, for what lifts both. */
    private double clock0() { return clock - d.which * 1.7; }
    private double tails, raised;
    /** Holds its tail up, or down. */
    void tails(double up) { tails = up; }

    /** Gives way to the side when the two bodies would be in one another. */
    private void shuns(double dt) {
        Swim o = shuns;
        double[] f = Vec.heading(h, 0), g = Vec.heading(o.h, 0);
        double least = (length + o.length) * .5 * room, tall = (length + o.length) * .07, near = 9e9, ex = 0, ez = 0;
        for (double i = -.4; i < .45; i += .08) for (double j = -.4; j < .45; j += .08) {
            double qx = x + f[0] * i * length - o.x - g[0] * j * o.length, qz = z + f[2] * i * length - o.z - g[2] * j * o.length, qy = (y + Math.sin(a) * i * length - o.y - Math.sin(o.a) * j * o.length) / tall * least * .7;
            double q = Math.sqrt(qx * qx + qz * qz + qy * qy);
            if (q < near) {
                near = q;
                ex = qx;
                ez = qz;
            }
        }
        double push = clamp((least - near) / least * 2.2, 0, 1) * length * yields, l = Math.hypot(ex, ez);
        if (l < .3) {
            ex = -f[2];
            ez = f[0];
            l = 1;
        }
        double soft = Math.min(1, dt * 6);
        sideX += (ex / l * push - sideX) * soft;
        sideZ += (ez / l * push - sideZ) * soft;
        x += sideX * dt;
        z += sideZ * dt;
    }
    /** How far apart the middles of two bodies stay, of their length, and how many of its own lengths a second it gives way at. */
    double room = ROOM, yields = YIELDS;
    static final double ROOM = .25, YIELDS = .34;

    private void swims(double dt) {
        wish[0] = wish[1] = wish[2] = 0;
        course.steer(wish);
        double flat = Math.hypot(wish[0], wish[2]), w = len(wish), least = Math.min(1.1, length * .16), goes = smooth((flat - least) / (least * 1.4));
        if (w > flat * 2.2 && w > least * 2) goes = 1;
        double way = flat < .02 ? h : Math.atan2(-wish[0], -wish[2]);
        double wants = Double.isNaN(faces) ? (goes > 0 || flat > .25 ? way : h) : h + wrap(faces - h) * (1 - goes) + wrap(way - h) * goes;
        double most = nimble * 4.4 / Math.sqrt(length), swift = Math.min(1, dt * nimble * 13 / Math.sqrt(length + 1));
        rate += (clamp(wrap(wants - h) * 2.6 * nimble, -most, most) - rate) * swift;
        h += rate * dt;
        double lift = goes * Math.atan2(wish[1], Math.max(flat, .3)), depth = line - y;
        lift = clamp(lift, -1.2, 1.25);
        rises += (clamp((lift - a) * 3 * nimble, -most, most) - rises) * swift;
        a += rises * dt;
        double off = Math.cos(clamp(wrap(way - h), -1.5, 1.5)), v = goes * w * Math.max(.3, off), gains = nimble * (length * .28 + 1.2);
        pace += clamp(v - pace, -gains * 1.1 * dt, gains * dt);
        double[] f = Vec.heading(h, a);
        double soft = Math.min(1, dt * 2.6);
        px += (wish[0] * (1 - goes) - px) * soft;
        py += (wish[1] * (goes < .99 ? 1 - goes : 0) - py) * soft;
        pz += (wish[2] * (1 - goes) - pz) * soft;
        x += (f[0] * pace + px) * dt;
        z += (f[2] * pace + pz) * dt;
        double up = f[1] * pace + py;
        // the surface holds it back, gently
        if (up > 0 && depth < up * .3 && !bursts()) up = Math.max(0, depth) / .3;
        y += up * dt;
        if (y > line && !bursts()) y = line;
    }
    private double rate, rises;
    /** On its way out of the lava. */
    private boolean bursts() { return wish[1] > length * .3 && a > .2; }

    private void flies(double dt) {
        vy -= falls * dt;
        x += vx * dt;
        y += vy * dt;
        z += vz * dt;
        double to = Math.atan2(vy, Math.hypot(vx, vz));
        rises = (to - a) * 7;
        a += rises * dt;
        pace = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (y > line || vy > 0) return;
        air = false;
        rises *= .3;
        pace *= .62;
        px = py = pz = 0;
    }
    /** On the other one's back: it slips to its place there and stays. */
    private void sits(double dt) {
        hangs = Math.min(1, hangs + dt / .9);
        double[] f = Vec.heading(on.h, on.a);
        double by = Math.min(1, dt * lerp(2.5, 14, hangs)), mid = MIDDLE * on.k, up = high - mid;
        double c = Math.cos(on.a), s = Math.sin(on.a), lean = on.n[ROL], side = up * Math.sin(lean) * -1;
        double[] flat = Vec.heading(on.h, 0);
        double tx = on.n[X] + f[0] * ahead - flat[0] * s * up - flat[2] * side, tz = on.n[Z] + f[2] * ahead - flat[2] * s * up + flat[0] * side, ty = on.n[Y] + mid + ahead * s + up * c * Math.cos(lean);
        x += (tx - x) * by;
        y += (ty - y) * by;
        z += (tz - z) * by;
        h += wrap(on.h - h) * by * .6;
        a += (on.a - a) * by * .7;
        spin[1] = lean * .8;
        spin[2] = .3;
        pace = 0;
    }
    /** How high over its feet the middle of its body is, about which it tips; of one of the drawn size. */
    private static final double MIDDLE = 1.17;

    /** The move that goes with its pace, unless it is at something. */
    private void clips() {
        if (clock < acts) return;
        String to;
        double rate = 1;
        if (sleeps) to = tad ? "tad_sleep" : "surface_idle";
        else if (tad) {
            double easy = 11.52 * k / 1.45, hard = 16.72 * k / .9;
            if (on != null || pace < easy * .3 && !air) to = "tad_idle";
            else if (pace < easy * 1.7 || d.at("tad_swim") && pace < easy * 2.1) {
                to = "tad_swim";
                rate = clamp(pace / easy, .7, 2.1);
            } else {
                to = "tad_dart";
                rate = clamp(pace / hard, .8, 2.3);
            }
        } else if (pace < length * .06 && !air) to = line - y > .9 * k ? "submerged_idle" : "surface_idle";
        else if (pace < length * .62 || d.at("swim_slow") && pace < length * .75) {
            to = "swim_slow";
            rate = clamp(pace / 5.4, .65, 1.6);
        } else {
            to = pace < length * 1.5 ? "swim" : "swim_fast";
            rate = clamp(pace / (to.equals("swim") ? 16 : 32), .7, 1.4);
        }
        if (!d.at(to)) d.set(to, d.at("surface_idle") || to.endsWith("idle") ? .7 : .35, rate);
        else d.rate(rate);
    }
}
