package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Wyvern flight: a body with mass and wings that push air. Blocks and seconds; body axes forward -Z, up +Y, right +X.
 * Ported line by line from the approved prototype (docs: wyvern/solstice/model/v05/source/flight.js), which
 * FlightEngineTest holds it to. The server owns it; the skeleton that answers to it is {@link FlightBody}.
 */
public final class FlightSim {
    public enum Event { BEAT, FIGURE_END, BLACKOUT, WAKE, SCRAPE, TOUCH, BOOM, SUBSONIC }
    public record Happening(Event event, double strength) {}
    /** The height of the ground under a point. */
    public interface Ground { double at(double x, double z); }

    public final FlightSpecies k;
    private final DoubleSupplier random;
    public Ground ground = (x, z) -> -1e9;
    public FlightAir wind = FlightAir.FAIR;
    public double[] p = {0, 90, 0}, v = {0, 0, -20}, q = {0, 0, 0, 1}, w = {0, 0, 0};
    public double t, stamina, capacity, awake = 1, blackout, g = 1, speed = 20, hover, buffet, fatigue, strain, calm, phase, power;
    /** Out of breath and still willing: it goes on, and {@link #owed} is what somebody has to pay for it. */
    public boolean driven;
    /** Stamina it would have spent and did not have, since last taken. */
    public double owed;
    /** What breath costs this one, all told and while it climbs or hangs: 1 as the species is. */
    public double thrift = 1, climbing = 1;
    /** How fast it goes by its wings for the company it has, 1 being as ever. */
    public double spirit = 1;
    /** In its rider's hands a small turn hardly tips it, and only a hard one lays it right over. */
    public boolean gentle;
    /** Breath it gets back a second while it only glides, slow; and the share of it it needs back before it flies on once it had none. */
    public double recovery;
    private static final double REVIVED = .06;
    private boolean winded;
    private double jolt;
    /** Whoever flies it minds the ground and the walls (FlightRoom): it has no floor of its own. */
    public boolean guided;
    /** How far it was lifted over a step since last taken, for whoever draws it to ease in. */
    public double hop;
    /** Followed, not flown: whether the one it follows is in a figure. */
    private boolean acting;
    public boolean supersonic;
    /** The charge in it, none, a shower's or a thunderstorm's, with which a bolt goes further. */
    public int storm;
    /** Faster than this it does not go by its wings, whatever it is asked: for whoever flies it with less room than it needs. */
    public double most = Double.MAX_VALUE;
    /** How hard it throws its wings open against the air to come to a stop, 0 to 1: for one that comes down by itself. */
    public double flare;
    /** What a bolt throws it to and no further, for one that goes with somebody. */
    public double throwsTo = Double.MAX_VALUE;
    private boolean beating = true;
    private double burst, stumble;
    /** Seconds the push of a bolt lasts, and those it takes to draw the breath first. */
    public static final double PUSH = 4, DRAW = .3;
    /** How fast it has been turning, a moment behind; how far it is asked to a side; what is left of a bolt. */
    private double turning, slide, rush;
    /** How far past its sprint it has gathered way, 0 to 1: a great one takes its time over it, and loses it as it brakes or turns hard. */
    private double gathered;
    /** What it goes at now if it is driven. */
    public double driven() { return k.driven(gathered); }
    /** Thrown aside: how far in blocks, over how many seconds, and how long until the next. */
    public static final double ASIDE = 8, THROW = .34, AGAIN = 1.5;
    private double dodge, rest;
    private double[] aside = {0, 0, 0};
    /** Slow flight: how fast it is let go ahead, in blocks a second. */
    private double pace = 15;
    public final Spring amp = new Spring(1.1, .9, .5), tuck = new Spring(1.5, .72), swept = new Spring(.9, .9), cup = new Spring(1.7, .6),
            gFelt = new Spring(3.2, .55, 1), surge = new Spring(1.6, .5);
    public final List<Happening> events = new ArrayList<>();
    private Figure figure;
    /** Set when the same side also draws it; the server flies without one. */
    public FlightBody body;
    private double beat, gazeYaw, gazePitch, spin;
    private boolean going;

    private static final class Figure {
        FlightFigure f;
        double dir, t, done;
        int i;
        boolean end;
    }

    public FlightSim(FlightSpecies species, DoubleSupplier random) {
        k = species;
        this.random = random;
        stamina = capacity = species.stamina();
    }

    /** Nothing left, or not yet enough of it back, and no more to give: it can only glide. */
    public boolean spent() { return (stamina <= 0 || winded) && !driven; }
    /** Gliding at its ease and slow: neither driven nor asked to fly on. */
    private boolean resting(double climb) { return !going && hover < .5 && climb < .25 && figure == null && !acting && rush <= 0 && blackout <= 0; }

    /** The share of its breath that comes back while it glides at this speed. */
    private double eased(double speed) { return 1 - smooth((speed - k.easy()) / (k.work() - k.easy())); }
    /** The share that is coming back now, as it flies. */
    public double easing() { return easing(axes()[2][1]); }
    private double easing(double climb) { return recovery > 0 && resting(climb) ? spent() ? 1 : eased(speed) : 0; } // with nothing left it is going down, and not slowly

    public FlightFigure figure() { return figure == null ? null : figure.f; }
    public void drop() { figure = null; }
    public double[][] axes() { return new double[][]{qrot(q, of(1, 0, 0)), qrot(q, of(0, 1, 0)), qrot(q, of(0, 0, -1))}; }
    private void emit(Event event, double strength) { events.add(new Happening(event, strength)); }

    /** Starts a figure if there is room for it. {@code dir} 1 is towards its right. */
    public boolean perform(FlightFigure f, int dir) {
        if (figure != null || hover > .5 || blackout > 0 || f.room > 0 && p[1] - ground.at(p[0], p[2]) < f.room) return false;
        figure = new Figure();
        figure.f = f;
        figure.dir = dir;
        return true;
    }

    /** Fast enough, a breath of fire throws it forward through the barrier: a moment to draw it, and then the push. */
    public boolean bolt() { return bolt(false); }
    /** {@code along}: with somebody who throws themselves on, at whatever speed they were going. */
    public boolean bolt(boolean along) {
        if (!k.bolts() || speed < (along ? k.stall() + 3 : k.ready()) || supersonic && !k.swings() && !along || hover > .3 || figure != null || blackout > 0 || rush > 0) return false;
        rush = PUSH + DRAW;
        return true;
    }
    public boolean bolting() { return rush > 0; }

    /** A snap roll that throws it aside. {@code dir} 1 is towards its right. False when it cannot, or not yet. */
    public boolean dodge(int dir) {
        if (!k.swings() || rest > 0 || hover > .4 || figure != null || blackout > 0) return false;
        double[] f = axes()[2], across = cross(f, of(0, 1, 0));
        double wide = len(across);
        aside = wide > .02 ? scale(across, dir / wide) : scale(axes()[0], dir);
        dodge = THROW;
        rest = AGAIN;
        perform(FlightFigure.ROLL_SNAP, dir);
        return true;
    }
    public boolean dodging() { return dodge > 0; }

    public void step(FlightInput input, double dt) {
        for (double left = dt; left > 1e-6; ) {
            double h = Math.min(left, 1 / 90.0);
            tick(input, h);
            left -= h;
        }
    }

    private static double lag(double a, double b, double tau, double dt) { return a + (b - a) * (1 - Math.exp(-dt / tau)); }

    /** How far off the view it heads while it slides to a side. */
    public double aside() { return slide * .3; }
    /** How much of the wind carries it: its wings feel it all, but it flies where it points. */
    private static final double DRIFT = .15;
    /** How hard it keeps from skidding: its way comes round with its nose. */
    private static final double KEEL = 8, HARD = 1.35;
    /** How much it leans for a turn, radians a second. */
    private double leans(double turn) { return gentle ? lerp(.22, .6, smooth((Math.abs(turn) - .2) / 1.2)) : .6; }

    private void tick(FlightInput input, double dt) {
        t += dt;
        double[][] axes = axes();
        double[] r = axes[0], u = axes[1], f = axes[2];
        if (blackout > 0) { // the rider is out: the animal levels off by itself
            blackout -= dt;
            input = FlightInput.glide(Math.atan2(-f[0], -f[2]));
            if (blackout <= 0) {
                awake = .5;
                emit(Event.WAKE, 0);
            }
        }
        gazeYaw = input.yaw();
        gazePitch = input.pitch();
        if (k.steady()) wind = FlightAir.STILL;
        double[] air = wind.at(p, t), va = mad(v, air, -DRIFT);
        double along = dot(va, f), V = len(va);
        speed = V;
        boolean spent = spent();
        double tired = fatigue;
        boolean sprint = input.sprint() && !spent, dive = input.dive(), go = input.go() || sprint || dive;
        going = go;
        rest = Math.max(0, rest - dt);
        if (rush > 0) rush = input.brake() || blackout > 0 ? 0 : Math.max(0, rush - dt);
        boolean thrown = rush > 0 && rush < PUSH;
        // nothing asked of it and nothing against it: it glides on, and beats just enough never to stop
        boolean coasting = !go && !input.brake() && !spent && hover < .5;
        // slow, it is handled with care, a few blocks a second any way; kept going ahead it gathers way until it is flying
        pace = hover < .5 ? 15 : go && !input.brake() ? Math.min(15, pace + (sprint ? 16 : 5) * dt) : 5;
        double slow = 1 - smooth((V - 6.5 - 18 * flare) / 8.5);
        hover += (((go || coasting) && !input.brake() ? slow * lerp(1, .55, smooth((pace - 8) / 5)) : slow) - hover) * (1 - Math.exp(-dt * 5));
        double hov = hover;

        // ---- where it wants to point, and how hard it may turn
        double[] gaze = FlightBody.lookAt(input.yaw(), input.pitch(), go, hov);
        // held to a side it slides off that way, the view kept where it is
        slide += (input.side() * (1 - hov) - slide) * (1 - Math.exp(-dt / .3));
        // it is led round by a point never far to its side: one behind it would be reached over the top
        double nose = Math.atan2(-f[0], -f[2]), side = lerp(Math.PI, 1, smooth(Math.hypot(f[0], f[2]) * 2));
        double led = nose + clamp(wrap(input.yaw() - aside() - nose), -side, side);
        double[] aim = FlightBody.lookAt(led, input.pitch(), go, hov);
        double facing = clamp(dot(aim, f), -1, 1), off = Math.acos(facing);
        double[] toward = unit(mad(aim, f, -facing));
        double maxTurn = Math.min(3, k.pull() * HARD * 9.81 / Math.max(V, 13)) * lerp(1, .82, tuck.x) * (1 - .3 * tired);
        double rate = off < 1e-4 ? 0 : Math.min(maxTurn, off * 3);
        double[] axis = off < 1e-4 ? of(0, 0, 0) : unit(cross(f, toward));
        // it leans by the turn it is really making, a moment behind it: a glance aside is only a glance, a long turn lays it over.
        // Up and down never roll it, so it pushes over into a dive the right way up and the rider floats instead of being flipped.
        double[] level = cross(f, of(0, 1, 0));
        double flat = len(level);
        double[] hr = flat > .02 ? scale(level, 1 / flat) : r, ku = cross(hr, f);
        turning += ((figure != null ? 0 : dot(r, ku) * w[0] + dot(u, ku) * w[1]) - turning) * (1 - Math.exp(-dt / .4));
        double lean = clamp(clamp(Math.atan(leans(turning) * Math.min(V, 34) * turning / k.gravity()), -1, 1) * (1 - hov) - slide * .2, -1.1, 1.1);
        double[] want = mad(scale(ku, Math.cos(lean)), hr, -Math.sin(lean));
        double tilt = Math.atan2(-dot(want, r), dot(want, u)); // positive lifts its right side
        double wx = dot(axis, r) * rate, wy = dot(axis, u) * rate * lerp(.9, 1, hov);
        double wz = clamp(tilt * 3.2, -3.1, 3.1) * smooth(flat * 3) * (1 - .25 * tired);
        double tuckTo = dive ? 1 : thrown && rush > PUSH - .9 ? .75 : 0, cupTo = 0;
        boolean coast = false, held = false;

        // ---- a figure takes the reins
        Figure F = figure;
        if (F != null) {
            FlightFigure.Stage s = F.f.stages.get(F.i);
            double turn = clamp(V, 16, 60), T = s.seconds > 0 ? s.seconds : s.arc > 0 ? s.arc * TAU * turn / (k.pull() * 9.81 * .92) : s.most;
            F.t += dt;
            double x = F.t / T, bell = x < 1 ? 6 * x * (1 - x) / T : 0;
            if (s.arc > 0) {
                F.done += dt / T;
                double e = Math.min(Math.min(1, F.t * 3), (1 - F.done) * 9 + .12);
                wx = TAU * s.pitch / T * e / .94;
                wy = 0;
                wz = 0;
                F.end = F.done >= 1;
            } else {
                wx = TAU * s.pitch * bell + s.pull * Math.sin(Math.PI * Math.min(1, x));
                wy = -TAU * s.yaw * F.dir * bell;
                wz = -TAU * s.roll * F.dir * bell;
                F.end = s.stall ? speed < 9 || F.t > s.most : x >= 1;
            }
            if (s.hold) {
                wz = clamp((u[1] - .02) * 5, -2, 2) * -F.dir;
                wx = clamp(-f[1] * 2, -1, 1) * -F.dir * .3;
            }
            if (s.belly) wx = -.1;
            held = true;
            coast = s.coast;
            tuckTo = Math.max(tuckTo, Double.isNaN(s.tuck) ? F.f.tuck : s.tuck);
            go = go || !coast;
            if (F.end) {
                F.i++;
                F.t = 0;
                F.done = 0;
                F.end = false;
                if (F.i >= F.f.stages.size()) {
                    figure = null;
                    strain = Math.max(strain, .7);
                    emit(Event.FIGURE_END, 0);
                }
            }
        }
        // the body does not turn at once: it has to be swung round
        // leaning over does not lean the turn over with it, or every turn would end nose down
        double roll = held ? 0 : w[2] * dt, cr = Math.cos(roll), sr = Math.sin(roll);
        double[] was = of(w[0] * cr + w[1] * sr, w[1] * cr - w[0] * sr, w[2]);
        w = of(lag(was[0], wx, held ? .05 : .16 + V * .0018, dt), lag(was[1], wy, held ? .05 : .23, dt), lag(was[2], wz, held ? .045 : .17, dt));
        double wl = len(w);
        q = qunit(qmul(q, qaxis(wl == 0 ? of(1, 0, 0) : unit(w), wl * dt)));
        axes = axes();
        r = axes[0];
        u = axes[1];
        f = axes[2];

        // ---- wings: how open, how hard they beat
        if (k.bulk() != null) {
            double hard = Math.hypot(w[0], w[1]) * V / (k.pull() * 9.81);
            boolean on = sprint && !input.brake() && hov < .3 && V > k.driven(gathered) * .95;
            gathered = clamp(gathered + dt * (hard > .45 ? -hard / 4 : on ? 1 / k.bulk().build() : sprint || dive ? 0 : -.2), 0, 1);
            if (input.brake() || hov > .5) gathered = Math.max(0, gathered - dt / 1.5);
        }
        double target = Math.min(most, spirit * (sprint || thrown ? k.driven(gathered) : go ? k.cruise() : coasting ? k.glide() : 0)), climb = Math.max(0, f[1]);
        double wanted = hov > .5 ? .85 + .15 * Math.max(0, input.lift()) : dive || coast || spent || !go && (!coasting || V > target + 1) ? 0
                : clamp((target - V) / 7 + (sprint ? .55 : .3) + climb * 1.1, 0, 1);
        if (input.brake() && hov < .5) {
            cupTo = 1;
            wanted = .25 * smooth((16 - V) / 8);
        }
        if (F != null && F.f.tuck > .5) wanted = 0;
        power = lag(power, wanted, .22, dt);
        // at its speed it only gives a few slow beats and then hangs on its wings a good while; it works them without a rest to gain speed or height
        boolean easy = hov < .4 && V > target - (sprint ? 2.5 : 4) && climb < .25 && !thrown;
        if (easy) {
            if (burst <= 0) {
                beating = !beating;
                burst = beating ? 2.2 + random.getAsDouble() * 1.6 : (3.4 + random.getAsDouble() * 3.4) * (1 - .4 * tired);
            }
            burst -= dt;
        } else {
            beating = power > .03;
            burst = 1;
        }
        beat = beating && power > .02 ? 1 : 0;
        if (stumble > 0) stumble -= dt;
        else if (beat > 0 && tired > .55 && random.getAsDouble() < dt * .5 * tired) stumble = .35;
        amp.step(beat * lerp(.52, 1, power) * (1 - .3 * tired) * (stumble > 0 ? .35 : 1), dt);
        double hz = lerp(lerp(.62, .95, power), .74, hov) * (1 - .16 * tired) * (k.bulk() == null ? 1 : k.bulk().beat()) * k.beat(), old = phase;
        phase = (phase + hz * dt) % 1;
        if (phase < old && beat > 0) emit(Event.BEAT, power);
        double pulse = phase < FlightBody.DOWN ? Math.sin(Math.PI * phase / FlightBody.DOWN) * Math.PI / 2 / FlightBody.DOWN : 0;
        double thrustShare = pulse * clamp(amp.x, 0, 1.2);
        tuck.step(clamp(tuckTo + (supersonic && !input.brake() && !k.passes() ? .35 * (1 - tuckTo) : 0), 0, 1), dt, tuckTo > tuck.x ? 1.25 : .9);
        swept.step(smooth((k.drawn(V) - k.sweep()[0]) / (k.sweep()[1] - k.sweep()[0])) * (1 - cupTo), dt);
        cup.step(cupTo * smooth((V - 5) / 10) + (F != null && F.f == FlightFigure.STALL_TURN && F.i == 1 ? .5 : 0), dt);
        double drawn = clamp(tuck.x, 0, 1.08), spread = FlightBody.spread(drawn, swept.x);

        // ---- forces
        double[] slip = mad(va, f, -along);
        double grip = (1.0 + .05 * V) * (.4 + .6 * spread) * (1 - hov);
        double[] lift = scale(slip, -grip), way = unit(va);
        if (figure == null) {
            double[] across = cross(f, of(0, 1, 0));
            double wide = len(across);
            across = wide > .02 ? scale(across, 1 / wide) : r;
            lift = mad(lift, across, -dot(slip, across) * KEEL * (1 - hov));
        }
        lift = mad(lift, way, -dot(lift, way) * (coasting ? .93 : .86) * (1 - hov)); // a wing bends the path and keeps most of the speed
        double cap = k.pull() * 9.81 * (figure != null ? 1.3 : 1.3 * HARD), L = len(lift);
        if (L > cap) lift = scale(lift, cap / L);
        double carry = Math.min(1, Math.pow(V / k.stall(), 2) * (.22 + .78 * spread)) * (1 - .62 * Math.min(1, drawn)) * (1 - hov)
                * (.15 + .85 * clamp(u[1] * (figure != null ? 1.15 : 2), 0, 1));
        lift = mad(lift, mad(of(0, 1, 0), f, -f[1]), k.gravity() * carry);
        // the air holds it back past its dive, but for the way a charged bolt opens
        double far = Math.min(k.bolt(storm), throwsTo), let = storm > 0 && thrown ? lerp(k.dive(), Math.max(k.dive(), far), smooth(rush / 1.2)) : k.bulk() == null ? k.dive() : Math.max(k.dive(), k.driven(gathered) * 1.02);
        double wave = 2.3328 / (k.barrier() * k.barrier()) * Math.exp(-Math.pow((V - k.barrier()) / 2.2, 2)) + (V > let ? .0007 * (V - let) : 0);
        double hung = easy && beat == 0 && V < target + 1 && (go || coasting) && !dive && !coast ? sprint ? .15 : .4 : 1; // on still wings it keeps its way
        double cd = lerp(k.dragOpen(), k.dragTucked(), Math.min(1, drawn)) * hung + .021 * clamp(cup.x, 0, 1) + wave + .00045 * Math.min(1, L / 40);
        double[] push = mad(of(0, 0, 0), va, -cd * V * (1 - .6 * hov));
        double pull = cd * target * target * 1.02 + (F != null ? F.f.boost : 0) + clamp(target - V, 0, 12) * (easy ? 1.6 : .62 * (k.bulk() == null ? 1 : heft(V, target, sprint, climb)));
        if (beat > 0 && hov < .9) push = mad(push, f, pull * thrustShare * (1 - hov) * (1 - .35 * tired));
        if (dive && !spent && f[1] < -.25) push = mad(push, f, k.plunge()); // it throws itself down, it does not just fall
        if (thrown) push = mad(push, f, clamp((far - V) * (k.swings() ? 12 : 4), 0, k.swings() ? 90 : 60) * smooth(rush / 1.2) * (1 - hov));
        if (hov > .02) {
            double c = Math.cos(input.yaw()), s = Math.sin(input.yaw()), fw = input.back() ? -6 : input.brake() ? 0 : go ? pace : 0, sd = input.side() * 7;
            double[] goal = of(-s * fw + c * sd, input.lift() * 6 + (go ? clamp(input.pitch(), -.6, .6) * 6 : 0) - (spent ? 3 : 0), -c * fw - s * sd);
            double[] a = scale(mad(goal, v, -1), 1.7 + 1.3 * flare);
            double m = len(a), most = 13 + 9 * flare;
            if (m > most) a = scale(a, most / m);
            a[1] += k.gravity() * (.72 + .28 * pulse);
            push = mad(push, a, hov);
        }
        double[] felt = mad(lift, push, 1);
        g = dot(felt, u) / k.gravity();
        double[] acc = mad(felt, of(0, -k.gravity(), 0), 1);
        v = mad(v, acc, dt);
        p = mad(p, v, dt);
        if (dodge > 0) {
            double from = 1 - dodge / THROW, to = 1 - Math.max(0, dodge - dt) / THROW;
            p = mad(p, aside, ASIDE * (smooth(to) - smooth(from)));
            dodge = Math.max(0, dodge - dt);
        }
        gFelt.step(g, dt);
        surge.step(dot(acc, f), dt);

        // ---- the ground
        double floor = ground.at(p[0], p[2]) + 2.3;
        if (!guided && p[1] < floor) {
            double hit = -v[1];
            p[1] = floor;
            v[1] = Math.max(Math.abs(v[1]) * .35, 2);
            if (hit > 9) scrape(hit);
            else if (V < 13) emit(Event.TOUCH, hit);
        }

        // ---- the barrier
        double rough = smooth((k.drawn(V) - 45) / 8) * (supersonic ? .28 : 1);
        buffet = lag(buffet, rough, .25, dt);
        if (!supersonic && V > k.barrier()) {
            supersonic = true;
            emit(Event.BOOM, V);
            kick(1);
        } else if (supersonic && V < k.barrier() - 6) {
            supersonic = false;
            emit(Event.SUBSONIC, 0);
            kick(.35);
        }

        // ---- breath and wakefulness
        spend(dt, f[1]);
        double over = gFelt.x - 3, under = -.9 - gFelt.x;
        if (blackout <= 0) {
            awake = clamp(awake + dt * (over > 0 ? -over * .17 : under > 0 ? -under * .3 : .15), 0, 1);
            if (awake <= 0) {
                blackout = 2.6;
                figure = null;
                emit(Event.BLACKOUT, 0);
            }
        }
        strain = Math.max(Math.max(strain - dt * .12, clamp((Math.abs(gFelt.x - 1) - 1) / 2.6, 0, 1)), buffet * .8);
        calm = strain < .45 && F == null && off < .35 && hov < .4 ? calm + dt : 0;
        spin = -(w[2] - was[2]) / dt;
        double[] blown = mad(v, air, -1);
        if (body != null) body.step(dt, new FlightBody.Moment(state(), len(blown), blown, dot(blown, f), r, u, f, gaze, air), k, wind);
    }

    /** The share of its strength a great one puts into gathering way: a sprint takes it a few seconds, its cruise {@code reach}. */
    private double heft(double V, double target, boolean sprint, double climb) {
        return sprint || V < k.glide() ? 1 : lerp(HEFT / k.bulk().reach() * (1 + 1.4 * smooth((V - target + 9) / 9)), 1, smooth(climb * 2.5));
    }
    private static final double HEFT = 5;

    private void spend(double dt, double climb) {
        double cost = dt * (hover > .5 ? k.thirst().hover() : beat > 0 ? lerp(k.thirst().easy(), k.thirst().hard(), smooth((power - .35) / .5)) * k.pressed(speed) : 0) * thrift * (hover > .5 || climb > .2 ? climbing : 1) * (supersonic ? k.past() : 1);
        if (cost > stamina) owed += cost - stamina;
        double back = recovery * dt * easing(climb);
        stamina = clamp(stamina - cost + back, 0, capacity);
        winded = stamina <= 0 || winded && stamina < capacity * REVIVED;
        fatigue = lag(fatigue, smooth((.42 - stamina / capacity) / .42), 1.2, dt);
    }

    /** Takes over a moment flown elsewhere: the body as it is told, its breath and its moods by its own count. */
    public void follow(FlightState s) {
        double dt = clamp(s.time - t, 0, .5);
        t = s.time;
        p = s.p.clone();
        v = s.v.clone();
        q = s.q.clone();
        w = s.w.clone();
        spin = s.spin;
        speed = len(v);
        hover = s.hover;
        tuck.rest(s.tuck);
        swept.rest(s.swept);
        cup.rest(s.cup);
        amp.rest(s.amp);
        gFelt.rest(s.g);
        surge.rest(s.surge);
        power = s.power;
        phase = s.phase;
        buffet = s.buffet;
        awake = s.awake;
        gazeYaw = s.gazeYaw;
        gazePitch = s.gazePitch;
        going = s.has(FlightState.GO);
        beat = s.has(FlightState.BEAT) ? 1 : 0;
        supersonic = s.has(FlightState.SUPERSONIC);
        acting = s.has(FlightState.FIGURE);
        rush = s.has(FlightState.BOLT) ? Math.max(rush - dt, .1) : 0;
        dodge = s.has(FlightState.DODGE) ? Math.max(dodge - dt, .05) : 0;
        rest = Math.max(0, rest - dt);
        blackout = s.has(FlightState.BLACKOUT) ? Math.max(blackout, .1) : 0;
        figure = null;
        spend(dt, s.forward()[1]);
        strain = Math.max(Math.max(strain - dt * .12, clamp((Math.abs(s.g - 1) - 1) / 2.6, 0, 1)), buffet * .8);
        calm = strain < .45 && !acting && hover < .4 ? calm + dt : 0;
    }

    /** Something hard was met at this many blocks a second: it loses its figure and part of its way. */
    public void scrape(double hit) {
        v = scale(v, .72);
        figure = null;
        rush = 0;
        emit(Event.SCRAPE, hit);
        kick(hit * .05);
    }
    /** How hard it was jolted since last asked, for whoever draws it. */
    public double jolt() {
        double j = jolt;
        jolt = 0;
        return j;
    }
    private void kick(double strength) {
        jolt += strength;
        if (body != null) body.kick(strength);
    }

    /** Springs into the air on this heading, wings high for the first stroke, with the way it already had: fast enough, it is flying at once. */
    public void leap(double[] at, double yaw, double ahead, double up) {
        p = at.clone();
        v = scale(heading(yaw, 0), ahead);
        v[1] = up;
        q = qaxis(of(0, 1, 0), yaw);
        w = of(1.6 * Math.atan2(up, Math.max(ahead, 1)), 0, 0); // it noses up out of the spring, from how it stood
        hover = 1 - smooth((len(v) - 6.5) / 8.5);
        phase = 0;
        power = 1;
        beating = true;
        burst = 1;
        acting = false;
        pace = 15;
        amp.rest(1);
        tuck.rest(0);
        cup.rest(0);
        swept.rest(0);
        gFelt.rest(1);
        surge.rest(0);
        speed = len(v);
        buffet = blackout = turning = slide = rush = dodge = rest = gathered = 0;
        supersonic = false;
        figure = null;
    }

    /** What the drawing side is told of this moment. */
    public FlightState state() {
        FlightState s = new FlightState();
        s.time = t;
        s.p = p;
        s.v = v;
        s.q = q;
        s.w = w;
        s.spin = spin;
        s.hover = hover;
        s.tuck = tuck.x;
        s.swept = swept.x;
        s.cup = cup.x;
        s.amp = amp.x;
        s.power = power;
        s.phase = phase;
        s.g = gFelt.x;
        s.surge = surge.x;
        s.buffet = buffet;
        s.fatigue = fatigue;
        s.awake = awake;
        s.gazeYaw = gazeYaw;
        s.gazePitch = gazePitch;
        s.flags = (supersonic ? FlightState.SUPERSONIC : 0) | (figure != null || acting ? FlightState.FIGURE : 0)
                | (blackout > 0 ? FlightState.BLACKOUT : 0) | (beat > 0 ? FlightState.BEAT : 0) | (going ? FlightState.GO : 0) | (rush > 0 ? FlightState.BOLT : 0) | (dodge > 0 ? FlightState.DODGE : 0);
        return s;
    }
}
