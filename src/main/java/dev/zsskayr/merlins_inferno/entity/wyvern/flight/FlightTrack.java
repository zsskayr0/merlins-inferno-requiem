package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import java.util.ArrayDeque;
import java.util.function.Consumer;

/**
 * The drawing side's copy of a flight: the server's moments, played back a tick and a half late on a clock of its own, so
 * that packets arriving in bursts never show. A clock that falls behind or runs ahead is eased back, not jumped. When the
 * server falls silent the flight goes on as it was, and is led over to what is told once it speaks again.
 */
public final class FlightTrack {
    private static final double TICK = .05, DELAY = .075, LOST = .6, GUESS = 1.5, EASE = .16, ENDS = .03, SETTLES = .5, PACES = 3, FAR = 40;
    private static final int PATIENCE = 30, HITCH = 4;
    private final ArrayDeque<FlightState> states = new ArrayDeque<>();
    private FlightState was, now;
    /** The moment it goes on from by guess, as told; and how far what is shown is from what was told since, and how fast that changes. */
    private FlightState guess;
    private double[] off = {0, 0, 0}, slips = {0, 0, 0}, turned = {0, 0, 0, 1};
    /** The clock, and the last moment told of: one that arrives after the clock has guessed past it still happened. */
    private double clock, heard, drift;
    /** How much of a second is told of in a second: less from a server that cannot keep up. */
    private double pace = 1, latest = Double.NaN;
    /** How fast it turns, as last told, radians a second; and what it was guessed on with. */
    private double bend, guessed;
    private int silent, astray;

    public void receive(FlightState s) {
        FlightState last = states.peekLast();
        if (last != null && s.time <= last.time) {
            if (s.time > last.time - 1) return;
            clear();
        }
        double dt = last == null ? 1 : s.time - last.time;
        bend = dt > .5 || Math.hypot(s.v[0], s.v[2]) < 8 || Math.hypot(last.v[0], last.v[2]) < 8 ? 0
                : bend + (Vec.clamp(Vec.wrap(Vec.yawOf(s.v) - Vec.yawOf(last.v)) / dt, -1.2, 1.2) - bend) * .4;
        states.add(s);
        silent = 0;
    }
    public void clear() {
        states.clear();
        was = now = guess = null;
        off = Vec.of(0, 0, 0);
        slips = Vec.of(0, 0, 0);
        turned = new double[]{0, 0, 0, 1};
        drift = bend = astray = 0;
        pace = 1;
        latest = Double.NaN;
    }
    public boolean ready() { return !states.isEmpty(); }
    public FlightState now() { return now; }
    /** The latest moment told of, which is not played yet; null with none. */
    public FlightState last() { return states.peekLast(); }
    /** Between the last tick and this one. */
    public FlightState at(double partial) { return was == null ? now : FlightState.between(was, now, partial); }
    /** Everything heard has been played, and is shown where it was told. */
    public boolean played() { return states.isEmpty() || clock >= states.getLast().time - 1e-6 && Vec.len(off) == 0 || silent > 12; }

    /** One tick of playing. {@code more}: the flight goes on, and a late moment is worth guessing at. */
    public void tick(boolean more, Consumer<FlightState> passed) {
        if (states.isEmpty()) return;
        silent++;
        FlightState last = states.getLast();
        // one that only held its breath is not slow: neither that nor what it makes up for it counts
        if (!Double.isNaN(latest) && silent <= HITCH && last.time - latest < HITCH * TICK) pace += ((last.time - latest) / TICK - pace) * (1 - Math.exp(-TICK / PACES));
        latest = last.time;
        double goes = Vec.clamp(pace, .3, 1.05);
        double target = last.time - (more ? DELAY : 0) + (silent - 1) * TICK * goes;
        if (now == null) {
            clock = states.getFirst().time;
            heard = clock - 1e-6;
        } else {
            // a server that held its breath makes up for the time by itself: only what stays off is put right
            double wrong = target - clock;
            drift += (wrong - drift) * (1 - Math.exp(-TICK / SETTLES));
            astray = Math.abs(wrong) > LOST ? astray + 1 : 0;
            if (astray > PATIENCE || Math.abs(wrong) > GUESS * 2) {
                clock = target;
                guess = null;
                drift = astray = 0;
            } else clock += TICK * (goes + Vec.clamp(drift * 2, -.3, .3));
        }
        clock = Math.min(clock, last.time + (more ? GUESS : 0));
        for (FlightState s : states) if (s.time > heard && s.time <= clock) {
            heard = s.time;
            passed.accept(s);
        }
        FlightState a = null, b = null;
        for (FlightState s : states) {
            if (s.time > clock) {
                b = s;
                break;
            }
            a = s;
        }
        was = now;
        now = a == null ? b : b == null ? clock > a.time ? a.later(clock - a.time, bend) : a : FlightState.between(a, b, (clock - a.time) / (b.time - a.time));
        if (guess != null && guess != a) { // it went on by guess, and now more is told: from the one to the other without a jump
            FlightState shown = guess.later(clock - guess.time, guessed);
            off = Vec.mad(off, Vec.mad(shown.p, now.p, -1), 1);
            slips = Vec.mad(slips, Vec.mad(shown.v, now.v, -1), 1);
            turned = Vec.qunit(Vec.qmul(Vec.qmul(turned, shown.q), new double[]{-now.q[0], -now.q[1], -now.q[2], now.q[3]}));
            guess = null;
        }
        if (b == null && a != null && clock > a.time + TICK) {
            guess = a;
            guessed = bend;
        }
        settle(more ? EASE : ENDS);
        if (was == null) was = now;
        while (states.size() > 1 && states.peekFirst() != a && states.peekFirst() != last && states.peekFirst().time <= heard) states.removeFirst();
    }
    /** What is shown comes over to what was told, like something on a spring. */
    private void settle(double ease) {
        if (Vec.len(off) < 1e-3 && Vec.len(slips) < 1e-2 && Math.abs(turned[3]) > 1 - 1e-7 || Vec.len(off) > FAR) {
            off = Vec.of(0, 0, 0);
            slips = Vec.of(0, 0, 0);
            turned = new double[]{0, 0, 0, 1};
            return;
        }
        now = now.shifted(off, slips, turned);
        double k = 1 / ease, fade = Math.exp(-k * TICK);
        double[] on = Vec.mad(slips, off, k);
        off = Vec.scale(Vec.mad(off, on, TICK), fade);
        slips = Vec.scale(Vec.mad(slips, on, -k * TICK), fade);
        turned = Vec.slerp(turned, new double[]{0, 0, 0, 1}, 1 - fade);
    }
}
