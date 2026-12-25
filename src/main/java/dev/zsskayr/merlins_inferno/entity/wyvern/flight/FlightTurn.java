package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** The side keys on the wing: held, they turn it as looking there does, for as long as they are held. Let go of, it straightens out. */
public final class FlightTurn {
    /** How far ahead of its nose the keys lead it, enough for the hardest turn it can make; how fast they get there, a second; and how long letting go takes. */
    private static final double LEAD = 1, QUICK = 5, EASE = .12, OVER = .6;
    private double since = OVER;

    /** Where it is asked to go, in engine radians, given where that was and where its nose points. {@code side} 1 is to its right. */
    public double step(double aim, double nose, double side, double dt) {
        double off = Vec.wrap(aim - nose);
        if (side != 0) {
            since = 0;
            double left = LEAD + off * side; // still to go; past it already, the mouse leads harder than the keys would
            return left > 0 ? aim - side * Math.min(left, QUICK * dt) : aim;
        }
        if (since >= OVER) return aim;
        since += dt;
        return aim - off * (1 - Math.exp(-dt / EASE));
    }
    public void end() { since = OVER; }
}
