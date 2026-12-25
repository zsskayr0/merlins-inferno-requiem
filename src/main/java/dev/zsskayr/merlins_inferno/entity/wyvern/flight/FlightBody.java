package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.WyvernPose.*;

/**
 * Everything the skeleton does because of the flight: loads bend the wings, turns swing the tail, the gaze leads the neck.
 * A set of springs stepped by whoever draws it, from the moments {@link FlightSim} went through.
 */
public final class FlightBody {
    /** The share of a wing beat spent going down. */
    static final double DOWN = .55;
    /**
     * A wing gliding, at speed, in a dive and braking: flap, sweep, twist, elbow, wrist, close, fore, hand, tip and spread.
     * {@code folds} is how much its elbow and wrist give on an upstroke, against the first of them.
     */
    public record Wings(double[] open, double[] swept, double[] tuck, double[] cup, double folds) {}
    /** Fast, it folds its arms. */
    public static final Wings FOLDING = new Wings(new double[]{-2, 0, 0, 6, 5, .03, -1, 2, 5, 0}, new double[]{-4, 17, 0, 40, 42, .46, 2, 2, 3, 0},
            new double[]{-23, 57, 5, 106, 55, 1.06, 12, 7, 1, 0}, new double[]{9, -10, 25, 2, 0, -.04, 5, 9, 15, 0}, 1);
    /** Fast, the whole wing swings back from the shoulder, straight, and the digits close up on its hind edge. */
    public static final Wings SWINGING = new Wings(new double[]{-1, 0, 0, 1, 1, 0, 0, 1, 3, 0}, new double[]{-3, 29, 0, 2, 2, 0, 0, 1, 1, 1},
            new double[]{-6, 45, 0, 4, 4, 0, 1, 1, 0, 1.5}, new double[]{9, -7, 24, 0, 0, 0, 4, 7, 12, 0}, .45);
    /** Four broad wings, which only draw in a little at speed: folded in a dive, the lower pair under the upper one. */
    public static final Wings BROAD = new Wings(new double[]{1, 0, 0, 4, 4, .02, 0, 1, 3, 0}, new double[]{-2, 15, 0, 24, 26, .24, 1, 2, 2, .3},
            new double[]{-14, 47, 4, 92, 58, .98, 8, 5, 1, 0}, new double[]{6, -6, 22, 2, 0, -.03, 4, 7, 12, 0}, .8);
    private static final double[] SHARE = {.22, .22, .2, .18, .18}, LANCE = {-.4, -.1, .2, .25, .1};

    /** The state, and what follows from it: airspeed, the air's way past the body, its axes, where it looks and the wind there. */
    public record Moment(FlightState s, double V, double[] va, double along, double[] r, double[] u, double[] f, double[] gaze, double[] air) {
        public static Moment of(FlightState s, FlightAir wind, FlightSpecies k) { return of(s, k.steady() ? FlightAir.STILL : wind); }
        public static Moment of(FlightState s, FlightAir wind) {
            double[] air = wind.at(s.p, s.time), va = mad(s.v, air, -1), f = s.forward();
            return new Moment(s, len(va), va, dot(va, f), s.right(), s.up(), f, lookAt(s.gazeYaw, s.gazePitch, s.has(FlightState.GO), s.hover), air);
        }
    }

    /** Where it wants to point: the rider's gaze, which in slow flight only asks for an upright body. */
    static double[] lookAt(double yaw, double pitch, boolean go, double hover) {
        return heading(yaw, lerp(clamp(pitch, -1.45, 1.4), clamp(.62 - (go ? .42 : 0) + pitch * .15, 0, .8), hover));
    }

    private static final class Wing {
        double load = 1, gust;
        final Spring flap = new Spring(3.0, .42), fore = new Spring(2.6, .36), hand = new Spring(2.2, .32), tip = new Spring(1.75, .28),
                twist = new Spring(2.6, .6), sweep = new Spring(1.5, .55), fold = new Spring(1.8, .6);
    }
    private final Wing[] wing = {new Wing(), new Wing()};
    private final Spring[] tailYaw = new Spring[7], tailPitch = new Spring[7];
    private final Spring neckYaw = new Spring(2.0, .7), neckPitch = new Spring(2.2, .62), headRoll = new Spring(2.1, .6), sag = new Spring(2.2, .42),
            spine = new Spring(2.0, .5), spineYaw = new Spring(1.8, .5), heave = new Spring(3.4, .6), legs = new Spring(1.5, .38),
            legSide = new Spring(1.3, .34), jaw = new Spring(4, .8, 4), vane = new Spring(2.4, .6, .75), hood = new Spring(2.2, .55, .06);
    /** It cuts with its wings: out of the dive's tuck, as far as at speed. */
    public boolean cutting;
    private double cut;
    private WyvernPose pose = new WyvernPose();
    /** How far four wings are opened into an X, and the upper pair's last strokes, which the lower one goes through after it. */
    private final Spring cross = new Spring(.9, .8);
    private static final int KEPT = 64;
    private final double[][][] strokes = new double[KEPT][][];
    private final double[] when = new double[KEPT];
    private double clock;
    private int newest = -1;
    /** Seconds the lower pair is behind the upper one, beating its way and hanging in the air. */
    private static final double BEHIND = .06, HANGING = .11;

    public FlightBody() {
        for (int i = 0; i < 7; i++) {
            tailYaw[i] = new Spring(2.5 - .2 * i, .34);
            tailPitch[i] = new Spring(2.7 - .2 * i, .36);
        }
    }

    public WyvernPose pose() { return pose; }
    /** What a wing carries, 1 being the body's own weight; 0 is the right wing. */
    public double load(int side) { return wing[side].load; }

    static double spread(double tuck, double swept) { return 1 - .82 * Math.min(1, tuck) - .16 * clamp(swept, 0, 1); }
    private static double soft(double x, double m) { return m * Math.tanh(x / m); }

    /** A blow through the whole body: the barrier, the ground. */
    public void kick(double k) {
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? 1 : -1;
            wing[i].hand.kick(150 * k);
            wing[i].tip.kick(280 * k * (1 + .3 * s));
            wing[i].fore.kick(60 * k);
        }
        for (int i = 0; i < 7; i++) tailPitch[i].kick((60 + 25 * i) * k * (i % 2 == 1 ? 1 : -1));
        sag.kick(90 * k);
        legs.kick(260 * k);
    }

    public void step(double dt, Moment c, FlightSpecies k, FlightAir wind) {
        FlightState s = c.s;
        double[] r = c.r, u = c.u, f = c.f, va = c.va, gaze = c.gaze, w = s.w;
        cut += ((cutting ? 1 : 0) - cut) * (1 - Math.exp(-dt * 11));
        if (k.steady()) wind = FlightAir.STILL;
        double V = c.V, t = s.time, hov = s.hover, tuck = clamp(s.tuck, 0, 1.08) * (1 - .9 * cut), spread = spread(tuck, s.swept);
        double q = clamp(Math.pow(k.drawn(V) / 40, 2), 0, 2.4), airy = clamp(V / 16, .25, 1);
        double alpha = clamp(Math.atan2(-dot(va, u), Math.max(4, c.along)), -.9, .9), beta = clamp(Math.atan2(dot(va, r), Math.max(4, c.along)), -.9, .9);
        double n = s.g, stroke = s.phase, amp = s.amp;
        double fall = stroke < DOWN ? .5 + .5 * Math.cos(Math.PI * stroke / DOWN) : .5 - .5 * Math.cos(Math.PI * (stroke - DOWN) / (1 - DOWN));
        double rise = stroke < DOWN ? 0 : Math.pow(Math.max(0, Math.sin(Math.PI * Math.pow((stroke - DOWN) / (1 - DOWN), .9))), 1.2);
        double press = stroke < DOWN ? Math.sin(Math.PI * stroke / DOWN) : 0;
        double top = lerp(15, 34, hov) + 5 * s.power * (1 - hov), low = lerp(-19, -30, hov) - 9 * s.power * (1 - hov);
        WyvernPose o = new WyvernPose();
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? 1 : -1;
            Wing g = wing[i];
            double[] tipAt = mad(s.p, r, side * k.halfSpan() * spread), here = wind.at(tipAt, t);
            double bump = dot(mad(here, c.air, -1), u) * airy * .16 + dot(here, u) * .05 * airy;
            g.gust += (bump - g.gust) * (1 - Math.exp(-dt * 9));
            double inner = clamp(-w[2] * side * .16, -.5, .5); // the wing that goes down is the one that lets go of the air
            g.load = n * (hov > .5 ? .6 : 1) + g.gust + inner + clamp(s.spin * side * .012, -.5, .5);
            double e = clamp(g.load - 1, -2.4, 3.4) * spread, hold = 1 - .85 * Math.min(1, tuck);
            double flut = q * hold * (.55 + 1.7 * s.buffet), hum = Math.sin(t * 71 + side) * .5 + Math.sin(t * 97 + 2.1 * side) * .5;
            double slowHum = Math.sin(t * 23 + side * 1.3) * .6 + Math.sin(t * 37 - side) * .4;
            double lean = w[2] * side * 3.2, turnIn = clamp(-r[1] * side, -1, 1); // banked: the lower wing draws in, the upper one reaches
            double b = beta * side, a = amp * hold;
            double[] base = new double[10], OPEN = k.wings().open, SWEPT = k.wings().swept, TUCK = k.wings().tuck, CUP = k.wings().cup;
            for (int j = 0; j < 10; j++) {
                double x = OPEN[j] + (SWEPT[j] - OPEN[j]) * clamp(s.swept, 0, 1.05);
                x += (CUP[j] - x) * clamp(s.cup, 0, 1.1);
                base[j] = x + (TUCK[j] - x) * clamp(tuck, 0, 1.06);
            }
            double[] z = o.wing[i];
            z[FLAP] = base[FLAP] * (1 - a * .4) + g.flap.step(e * 3.4 - lean * .6 * hold, dt) + a * (low + (top - low) * fall);
            z[FORE] = base[FORE] + soft(g.fore.step(e * 4.2 + a * wave(stroke, .03, 7) + slowHum * flut * .35, dt), 15);
            z[HAND] = base[HAND] + soft(g.hand.step(e * 5.4 + a * wave(stroke, .10, 10) + slowHum * flut * .8, dt), 20);
            z[TIP] = base[TIP] + soft(g.tip.step(e * 8 + a * wave(stroke, .17, 15) + slowHum * flut * 1.5, dt), 27) + hum * flut * 1.1;
            z[TWIST] = base[TWIST] + g.twist.step(-a * press * 9 + a * rise * 11 + w[2] * side * 4.6 * hold + clamp(-w[0] * -4, -8, 12) * hold, dt);
            double drawn = clamp(turnIn, 0, 1) * hold * (1 - hov) * clamp((n - 1) * .5, 0, 1);
            z[SWEEP] = base[SWEEP] + g.sweep.step((b * 14 + 5 * a * Math.sin(TAU * (stroke + .02)) * -(1 + hov) + 7 * drawn) * hold
                    + clamp(s.surge * .14, -4, 5) * hold, dt);
            double fold = g.fold.step(a * rise * lerp(.85, 1.1, hov) + .42 * drawn + clamp(b, 0, .6) * .4 * hold, dt) * k.wings().folds;
            z[ELBOW] = base[ELBOW] + 32 * fold;
            z[WRIST] = base[WRIST] + 42 * fold;
            z[CLOSE] = clamp(base[CLOSE] + .5 * fold - .05 * clamp(e, 0, 2) * hold + hum * flut * .012, -.08, 1.12);
            z[SPREAD] = base[9];
            z[CLAW] = lerp(-28, 10, smooth(tuck));
        }
        if (k.steady()) {
            o.cross = clamp(cross.step(clamp(Math.max(.9 * hov, 1.1 * s.cup) + .16 * clamp(n - 1.4, 0, 2), 0, 1) * (1 - Math.min(1, tuck)), dt), 0, 1.05);
            clock += dt;
            newest = (newest + 1) % KEPT;
            strokes[newest] = o.wing;
            when[newest] = clock;
            o.under = before(clock - lerp(BEHIND, HANGING, hov));
        }
        // neck looks first, the body follows; the head stays level while everything else rolls
        double lx = dot(gaze, r), ly = dot(gaze, u), lz = dot(gaze, f), side = clamp(Math.atan2(-lx, Math.max(.15, lz)), -1.25, 1.25);
        double nod = clamp(Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)), -1, 1);
        double bank = Math.atan2(-r[1], u[1]) * smooth((1 - Math.abs(f[1])) * 5), free = 1 - .7 * Math.min(1, tuck);
        double ny = neckYaw.step(side * free * 57.3, dt), np = neckPitch.step(nod * free * 57.3 * (1 - hov * .4), dt);
        double hr = headRoll.step(clamp(bank, -1.4, 1.4) * 57.3 * .62 * free, dt);
        double bow = sag.step(-(n - 1) * 2.4 * (1 - .5 * tuck) - clamp(s.surge, -14, 14) * .10 + amp * (1 - tuck) * wave(stroke, .12, 1.8), dt);
        spine.step(clamp(w[0], -1.5, 1.5) * 6.5 + amp * wave(stroke, .03, 1.8), dt);
        spineYaw.step(clamp(w[1], -1.2, 1.2) * 6 + side * 3, dt);
        heave.step(-amp * Math.cos(TAU * (stroke - .02)) * (1 - tuck) * lerp(2.6, 5, hov), dt);
        double tired = s.fatigue, pant = Math.sin(t * TAU * lerp(.5, 1.15, tired)), shake = s.buffet;
        // the tail is a weather vane on seven hinges
        double py = -w[1] * 5.0 - clamp(w[2], -5, 5) * .9 - beta * 9 * airy, pp = -w[0] * 5.0 - alpha * 6 * airy, straight = 1 - .55 * Math.min(1, tuck);
        for (int i = 0; i < 7; i++) {
            double g = .7 + .13 * i;
            double yaw = tailYaw[i].step((py * g + Math.sin(t * 1.7 - i * .55) * (.8 + .35 * i) * (1 - .7 * tuck)) * straight, dt);
            double pitch = tailPitch[i].step((pp * g - amp * wave(stroke, .18 + .075 * i, .9 + .3 * i) + hov * -2.6 + tired * 1.6 + (n - 1) * .9) * straight, dt);
            py = lerp(py, tailYaw[i].x, .55);
            pp = lerp(pp, tailPitch[i].x, .5);
            double h = shake * Math.sin(t * 61 - i * 1.1) * (.4 + .22 * i);
            o.ty[i] = soft(yaw, 24) + h;
            o.tp[i] = soft(pitch, 21) + h * .6;
        }
        // the fins on its tail and its neck shut as it dives, and open to turn and to brake; a hood stays shut until it hangs in the air or brakes
        if (k.hooded()) o.vane = hood.step((.05 + .30 * hov + .85 * Math.max(0, s.cup) + .10 * Math.min(3, Math.abs(n - 1))) * (1 - Math.min(1, tuck)), dt);
        else o.vane = clamp(vane.step(clamp(.72 + .3 * hov + .5 * s.cup + .14 * Math.abs(n - 1) + .25 * Math.abs(w[1]), 0, 1) * (1 - .95 * Math.min(1, tuck)), dt), 0, 1);
        double leg = legs.step((n - 1) * 5 + clamp(-s.surge, -12, 16) * 1.5 + hov * 14 + s.cup * 26 - tuck * 11 + amp * wave(stroke, .2, 3), dt);
        double swing = legSide.step(clamp(w[1] * 7 + beta * 14, -16, 16), dt);
        jaw.step(3 + tired * (9 + 5 * pant) + (s.buffet > .4 && !s.has(FlightState.SUPERSONIC) ? 4 : 0), dt);
        o.pos[0] = jolt(t, 83, 0, shake) * .35;
        o.pos[1] = heave.x + jolt(t, 91, 1, shake) * .4;
        o.rot[0] = amp * wave(stroke, .12, 1.2) + jolt(t, 77, 2, shake) * .5;
        o.rot[2] = jolt(t, 69, 3, shake) * .7;
        o.chest[0] = spine.x * .5;
        o.chest[1] = spineYaw.x * .5;
        o.pelvis[0] = -spine.x * .8;
        o.pelvis[1] = -spineYaw.x * .7;
        o.nf = lerp(1, .55, hov);
        for (int i = 0; i < 5; i++) {
            o.np[i] = np * SHARE[i] * .42 + bow * (1.1 - .12 * i) - hov * 6.5 - tired * (2.2 - .3 * i) * (1 + .25 * pant) + tuck * LANCE[i] * 4;
            o.ny[i] = ny * SHARE[i] * .62;
            o.nr[i] = hr * SHARE[i] * .3;
        }
        o.head[0] = 5 + np * .8 + w[0] * 2 - tired * 7 + jolt(t, 88, 4, shake) * .5;
        o.head[1] = ny * .95;
        o.head[2] = hr + jolt(t, 74, 5, shake) * .6;
        o.headw = lerp(.96, .82, clamp(Math.abs(n - 1) / 4, 0, 1));
        o.jaw = Math.max(0, jaw.x);
        o.tf = lerp(1, .6, hov);
        o.tuck = lerp(1, .45, hov);
        o.leg[0] = leg;
        o.leg[1] = clamp(leg * -.25, -10, 6) - tuck * 5;
        o.leg[2] = clamp(leg * .3, -8, 14) - tuck * 16;
        o.leg[3] = swing;
        if (k.hooded()) {
            o.leg[0] += 27 * Math.min(1, tuck);
            o.leg[2] += 13 * Math.min(1, tuck);
        }
        pose = o;
    }
    /** The upper wings as they were then. */
    private double[][] before(double then) {
        int i = newest, back = 0;
        while (++back < KEPT && strokes[(newest - back + KEPT) % KEPT] != null && when[i] > then) i = (newest - back + KEPT) % KEPT;
        int next = i == newest ? i : (i + 1) % KEPT;
        double part = next == i ? 0 : clamp((then - when[i]) / Math.max(1e-6, when[next] - when[i]), 0, 1);
        double[][] a = strokes[i], b = strokes[next], o = new double[2][];
        for (int side = 0; side < 2; side++) o[side] = mix(a[side], b[side], part);
        return o;
    }
    private static double wave(double stroke, double late, double size) { return Math.sin(TAU * (stroke - late)) * size; }
    private static double jolt(double t, double a, double b, double shake) { return Math.sin(t * a + b) * shake; }
}
