package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import net.minecraft.network.FriendlyByteBuf;

/**
 * A moment of flight: all that the skeleton (FlightBody) and the drawing need to know, sent once a tick by the server and
 * blended between ticks by whoever draws it.
 */
public final class FlightState {
    public static final int SUPERSONIC = 1, FIGURE = 2, BLACKOUT = 4, BEAT = 8, GO = 16, BOLT = 32, DODGE = 64;
    public double time;
    public double[] p = {0, 0, 0}, v = {0, 0, -1}, q = {0, 0, 0, 1}, w = {0, 0, 0};
    /** How fast its roll is changing, which the wings feel before anything else. */
    public double spin;
    public double hover, tuck, swept, cup, amp, power, phase, g = 1, surge, buffet, fatigue, awake = 1;
    public double gazeYaw, gazePitch;
    public int flags;
    /** What happened in this moment, a bit for each FlightSim.Event, and how hard the body was jolted. Told once, never blended. */
    public int happened;
    public double jolt;

    /** Nothing in it that is not a number, or could not be. */
    public boolean sane() {
        double all = time + spin + hover + tuck + swept + cup + amp + power + phase + g + surge + buffet + fatigue + awake + gazeYaw + gazePitch + jolt;
        for (double[] part : new double[][]{p, v, q, w}) for (double c : part) all += c;
        return Double.isFinite(all) && Vec.len(v) < 160 && Math.abs(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3] - 1) < .01;
    }
    public boolean has(int flag) { return (flags & flag) != 0; }

    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(time);
        for (double c : p) buf.writeDouble(c);
        for (double[] part : new double[][]{v, q, w}) for (double c : part) buf.writeFloat((float) c);
        for (double c : new double[]{spin, hover, tuck, swept, cup, amp, power, phase, g, surge, buffet, fatigue, awake, gazeYaw, gazePitch})
            buf.writeFloat((float) c);
        buf.writeByte(flags);
        buf.writeByte(happened);
        buf.writeFloat((float) jolt);
    }
    public static FlightState read(FriendlyByteBuf buf) {
        FlightState s = new FlightState();
        s.time = buf.readDouble();
        for (int i = 0; i < 3; i++) s.p[i] = buf.readDouble();
        for (double[] part : new double[][]{s.v, s.q, s.w}) for (int i = 0; i < part.length; i++) part[i] = buf.readFloat();
        s.spin = buf.readFloat(); s.hover = buf.readFloat(); s.tuck = buf.readFloat(); s.swept = buf.readFloat(); s.cup = buf.readFloat();
        s.amp = buf.readFloat(); s.power = buf.readFloat(); s.phase = buf.readFloat(); s.g = buf.readFloat(); s.surge = buf.readFloat();
        s.buffet = buf.readFloat(); s.fatigue = buf.readFloat(); s.awake = buf.readFloat(); s.gazeYaw = buf.readFloat(); s.gazePitch = buf.readFloat();
        s.flags = buf.readByte();
        s.happened = buf.readUnsignedByte();
        s.jolt = buf.readFloat();
        return s;
    }

    /** Between two moments. The place follows its speed at both ends, so the path stays a curve between ticks. */
    public static FlightState between(FlightState a, FlightState b, double t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        FlightState s = new FlightState();
        s.time = Vec.lerp(a.time, b.time, t);
        double h = b.time - a.time, t2 = t * t, t3 = t2 * t;
        for (int i = 0; i < 3; i++) s.p[i] = (2 * t3 - 3 * t2 + 1) * a.p[i] + (t3 - 2 * t2 + t) * h * a.v[i] + (3 * t2 - 2 * t3) * b.p[i] + (t3 - t2) * h * b.v[i];
        s.v = Vec.mix(a.v, b.v, t);
        s.q = Vec.slerp(a.q, b.q, t);
        s.w = Vec.mix(a.w, b.w, t);
        s.spin = Vec.lerp(a.spin, b.spin, t);
        s.hover = Vec.lerp(a.hover, b.hover, t);
        s.tuck = Vec.lerp(a.tuck, b.tuck, t);
        s.swept = Vec.lerp(a.swept, b.swept, t);
        s.cup = Vec.lerp(a.cup, b.cup, t);
        s.amp = Vec.lerp(a.amp, b.amp, t);
        s.power = Vec.lerp(a.power, b.power, t);
        double on = b.phase - a.phase;
        s.phase = (a.phase + (on < -.5 ? on + 1 : on) * t) % 1;
        s.g = Vec.lerp(a.g, b.g, t);
        s.surge = Vec.lerp(a.surge, b.surge, t);
        s.buffet = Vec.lerp(a.buffet, b.buffet, t);
        s.fatigue = Vec.lerp(a.fatigue, b.fatigue, t);
        s.awake = Vec.lerp(a.awake, b.awake, t);
        s.gazeYaw = a.gazeYaw + Vec.wrap(b.gazeYaw - a.gazeYaw) * t;
        s.gazePitch = Vec.lerp(a.gazePitch, b.gazePitch, t);
        s.flags = b.flags;
        return s;
    }

    /** The same moment carried on, turning at this many radians a second as it goes, for when the next one is late. */
    FlightState later(double dt, double bend) {
        FlightState s = copy();
        s.time += dt;
        double by = bend * dt, along = Math.abs(by) < 1e-4 ? dt : Math.sin(by) / bend, across = Math.abs(by) < 1e-4 ? 0 : (1 - Math.cos(by)) / bend;
        s.p = Vec.of(p[0] + v[0] * along + v[2] * across, p[1] + v[1] * dt, p[2] + v[2] * along - v[0] * across);
        double[] round = Vec.qaxis(new double[]{0, 1, 0}, by);
        s.v = Vec.qrot(round, v);
        s.q = Vec.qunit(Vec.qmul(round, q));
        s.phase = (phase + dt * 1.1) % 1;
        return s;
    }
    /** The same moment shown somewhere else: this far off, going so much faster, and turned. */
    FlightState shifted(double[] off, double[] faster, double[] turn) {
        FlightState s = copy();
        s.p = Vec.mad(p, off, 1);
        s.v = Vec.mad(v, faster, 1);
        s.q = Vec.qunit(Vec.qmul(turn, q));
        return s;
    }
    /** The same moment with its rider's eyes where they are now, not where the server last heard of them. */
    public FlightState looking(double yaw) {
        FlightState s = copy();
        s.gazeYaw = yaw;
        return s;
    }
    private FlightState copy() {
        FlightState s = new FlightState();
        s.time = time; s.p = p; s.v = v; s.q = q; s.w = w; s.spin = spin; s.hover = hover; s.tuck = tuck; s.swept = swept; s.cup = cup;
        s.amp = amp; s.power = power; s.phase = phase; s.g = g; s.surge = surge; s.buffet = buffet; s.fatigue = fatigue; s.awake = awake;
        s.gazeYaw = gazeYaw; s.gazePitch = gazePitch; s.flags = flags;
        return s;
    }

    public double[] right() { return Vec.qrot(q, new double[]{1, 0, 0}); }
    public double[] up() { return Vec.qrot(q, new double[]{0, 1, 0}); }
    public double[] forward() { return Vec.qrot(q, new double[]{0, 0, -1}); }
}
