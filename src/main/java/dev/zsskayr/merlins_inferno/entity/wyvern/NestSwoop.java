package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.world.phys.Vec3;

/** Down out of the air on one thing, jaws first, and up again: on what it hunts, on an egg that lies about, and on whoever runs off with one. */
final class NestSwoop implements WyvernStoop {
    /** So near to somebody its jaws have to close to have them: closer than in a fight, so that they can throw themselves aside. */
    static double narrow(WyvernSpecies kind) { return kind.steady() ? 3.4 : 2.6; } // the great one carries its head higher
    /** Seconds before it is there from which it holds to the way they were going then. */
    private static final double HOLDS = .6;
    /** Seconds its jaws take to close. */
    private static final double SHUTS = .35;
    /** Blocks more than its jaws reach that it has to have before it. */
    private static final double ROOM = 8;
    static final double HIGH = 14, PACE = 18;
    private static final double BREATH = 14;

    /** Where it throws itself, free of the game: at them, until it is so near that it cannot turn any more. */
    static final class Aim {
        private double[] at, going;
        private double since;
        private boolean on;
        void off() {
            at = null;
            on = false;
        }
        /** Whether it may throw itself down from there: with them before its nose, and room enough to bring its jaws to them. */
        boolean ready(FlightSim sim, double[] who, double reach) {
            double[] to = Vec.of(who[0] - sim.p[0], 0, who[2] - sim.p[2]), nose = sim.axes()[2];
            return WyvernHunt.stoops(sim, who) && (on || on(to, nose, reach));
        }
        private boolean on(double[] to, double[] nose, double reach) {
            double far = Vec.len(to);
            return on = far > reach + ROOM && (nose[0] * to[0] + nose[2] * to[2]) > .8 * far * Math.hypot(nose[0], nose[2]);
        }
        /** Up to where it can: too near to them it goes on over them first. */
        static FlightInput up(FlightSim sim, double[] who, double reach, WyvernWings.Ground ground) {
            double[] nose = sim.axes()[2], to = Vec.of(who[0] - sim.p[0], 0, who[2] - sim.p[2]);
            if (Vec.len(to) > reach + ROOM) return WyvernWings.crosses(sim, Vec.of(who[0], who[1] + HIGH, who[2]), PACE, ground);
            double[] on = Vec.mad(sim.p, Vec.heading(Vec.yawOf(nose), 0), 40);
            return WyvernWings.crosses(sim, Vec.of(on[0], who[1] + HIGH, on[2]), PACE, ground);
        }
        boolean held() { return at != null; }
        /** Where they will be, {@code late} seconds after {@code now}, and how fast; {@code reach}: how far its jaws are before its core. */
        double[][] at(FlightSim sim, double[] who, double[] goes, double reach, double now, double late, boolean runs) {
            if (runs && at == null && FlightCatch.takes(Math.hypot(who[0] - sim.p[0], who[2] - sim.p[2]) - reach) < HOLDS) {
                at = who;
                going = goes;
                since = now;
            }
            // to where they will be by the time it is there, or would have been
            return at == null ? new double[][]{Vec.mad(who, goes, late), goes} : new double[][]{Vec.mad(at, going, now - since + late), going};
        }
        /** Whether its jaws are to begin to close now, to be shut as it is there. */
        static boolean shuts(FlightSim sim, double[] who, double low, double coreUp, double reach) {
            return FlightCatch.takes(Vec.len(Vec.mad(WyvernHunt.core(sim, who, low, coreUp, reach), sim.p, -1))) < SHUTS;
        }
    }

    private final WyvernEntity mob;
    private final Aim aim = new Aim();
    private Vec3 at, going = Vec3.ZERO;
    private boolean runs;
    private int bitten, marked, misses;

    NestSwoop(WyvernEntity mob) { this.mob = mob; }

    /** What it is after this tick; {@code going} in blocks a second; {@code runs}: it may be thrown off by a turn at the last moment. */
    void mark(Vec3 at, Vec3 going, boolean runs) {
        if (mob.tickCount - marked > 1) aim.off();
        this.at = at;
        this.going = going;
        this.runs = runs;
        marked = mob.tickCount;
    }
    void off() { at = null; }
    void anew() {
        misses = 0;
        off();
    }
    /** How often it came down on it for nothing. */
    int misses() { return misses; }
    boolean climbs() { return WyvernHunt.climbs(bitten); }
    void tick() {
        if (bitten > 0) bitten--;
        if (climbs()) aim.off();
    }

    /** From here on it stoops: WyvernFlight has it from there, by the moment. */
    boolean now() {
        FlightSim sim = mob.flight().sim;
        return at != null && mob.tickCount - marked <= 1 && !climbs() && sim.stamina > BREATH && aim.ready(sim, Vec.of(at.x, at.y, at.z), reach())
                && (aim.held() || FlightRoom.open(mob.level(), mob, mob.core(), at.add(0, mob.coreUp() + .5, 0)));
    }
    /** Up to it, and up again out of a bite. */
    FlightInput fly(FlightSim sim, WyvernWings.Ground ground) {
        double[] to = Vec.of(at.x, at.y, at.z);
        if (climbs()) return WyvernHunt.over(sim, to, true, mob.wallAhead(.9));
        return Aim.up(sim, to, reach(), ground);
    }
    private double reach() { return (mob.kind().neckAhead() + mob.kind().reach()) * mob.getScale(); }
    @Override public void stoop(FlightSim sim, double late, double low, double dt) {
        double reach = reach();
        double[][] to = aim.at(sim, Vec.of(at.x, at.y, at.z), Vec.of(going.x, 0, going.z), reach, mob.tickCount * .05, late, runs);
        WyvernHunt.stoop(sim, to[0], to[1], low, mob.coreUp(), mob.kind(), mob.getScale(), dt);
        if (bitten > 0 || !Aim.shuts(sim, to[0], low, mob.coreUp(), reach)) return;
        mob.flight().bite();
        bitten = WyvernHunt.BITES;
        misses++;
    }
}
