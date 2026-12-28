package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.world.phys.Vec3;

/** Two that are a couple and let wander: when the one goes up for a while, the other often goes up after it, and they fly side by side until one of them has had enough. */
final class WyvernPair {
    /** Blocks from which it goes up after the other, and those between them at which it lets it go. */
    private static final double WITHIN = 48, LOSES = 130;
    /** How often it goes along, and the share of its breath it needs to begin with, and to stay. */
    private static final double OFTEN = .65, FRESH = .5, TIRED = .2;
    private static final int LOOKS = 20;

    private final WyvernEntity mob;
    private WyvernEntity with;
    /** It has made up its mind about the flight the other is on. */
    private boolean asked;

    WyvernPair(WyvernEntity mob) { this.mob = mob; }
    boolean on() { return with != null; }
    void stop() { with = null; }

    /** {@code free}: nothing else wants it. */
    void tick(boolean free) {
        if (with != null && !(free && with.isAlive() && !with.isRemoved() && with.flying() && with.behaviour().soars() && mob.behaviour().order() == Order.WANDER
                && mob.distanceToSqr(with) < LOSES * LOSES && breath() > TIRED)) ends();
        if (with != null || (mob.tickCount + mob.getId()) % LOOKS != 0 || !mob.owned() || mob.behaviour().order() != Order.WANDER) return;
        if (!(mob.company.partner(WITHIN) instanceof WyvernEntity mate) || !mate.flying()) {
            asked = false;
            return;
        }
        if (asked || !free || !mate.behaviour().soars() || mate.behaviour().pair().on() || breath() < FRESH || !mob.flying() && !mob.canTakeWing()) return;
        asked = true;
        if (mob.getRandom().nextDouble() > OFTEN) return;
        with = mate;
    }
    private double breath() { return mob.flight().sim.stamina / mob.flight().sim.capacity; }
    private void ends() {
        WyvernEntity was = with;
        with = null;
        if (mob.flying()) mob.behaviour().bound(new Vec3(was.getX(), was.floorUnder(was.getX(), was.getZ()), was.getZ()), 0); // down where the other comes down
    }
    FlightInput fly(FlightSim sim) {
        FlightSim lead = with.flight().sim;
        double pace = Math.max(12, Math.hypot(lead.v[0], lead.v[2]));
        double[] at = place(sim.p, lead.p, lead.v, (mob.bodyLength() + with.bodyLength()) * .6);
        return WyvernWings.keeps(sim, at, Vec.mad(at, lead.v, 1), pace, mob::floorUnder);
    }
    /** Beside the other, {@code off} from it, on the side it is on already, so that they never cross; and where the two have come too near, away from it and over it. */
    static double[] place(double[] own, double[] p, double[] v, double off) {
        double x = own[0] - p[0], z = own[2] - p[2];
        double[] at = beside(p, v, x * -v[2] + z * v[0] < 0 ? -off : off);
        double l = Math.max(1e-6, Math.hypot(x, z)), near = off * .85 - l;
        return near <= 0 ? at : Vec.of(at[0] + x / l * near * 1.5, at[1] + near * .8, at[2] + z / l * near * 1.5);
    }
    /** So far to the right of one that goes that way, and a little behind. */
    static double[] beside(double[] p, double[] v, double off) {
        double l = Math.hypot(v[0], v[2]);
        if (l < 1e-6) return Vec.of(p[0] + off, p[1], p[2]);
        double x = v[0] / l, z = v[2] / l;
        return Vec.of(p[0] - z * off - x * 1.5, p[1] + .5, p[2] + x * off - z * 1.5);
    }
}
