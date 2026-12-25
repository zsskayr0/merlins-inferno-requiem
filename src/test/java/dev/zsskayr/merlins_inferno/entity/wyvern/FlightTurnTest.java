package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightTurn;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The side keys take it all the way round, and leave it straight when let go of. */
class FlightTurnTest {
    private static final double DT = 1 / 60.0;

    @ParameterizedTest @EnumSource(WyvernSpecies.class)
    void turnsForAsLongAsTheyAreHeld(WyvernSpecies kind) {
        for (int side : new int[]{-1, 1}) {
            FlightSim sim = new FlightSim(kind.flight, () -> .5);
            sim.p = Vec.of(0, 200, 0);
            double aim = 0;
            for (int i = 0; i < 300; i++) sim.step(new FlightInput(0, 0, true, false, false, false, 0, 0), DT);
            FlightTurn keys = new FlightTurn();
            double was = Vec.yawOf(sim.axes()[2]), round = 0, half = 0;
            for (int i = 0; i < 1200 && half == 0; i++) {
                aim = keys.step(aim, Vec.yawOf(sim.axes()[2]), side, DT);
                sim.step(new FlightInput(aim, 0, true, false, false, false, 0, 0), DT);
                double now = Vec.yawOf(sim.axes()[2]);
                round -= Vec.wrap(now - was) * side;
                was = now;
                if (round >= Math.PI) half = i * DT;
            }
            double done = round;
            for (int i = 0; i < 180; i++) {
                aim = keys.step(aim, Vec.yawOf(sim.axes()[2]), 0, DT);
                sim.step(new FlightInput(aim, 0, true, false, false, false, 0, 0), DT);
                double now = Vec.yawOf(sim.axes()[2]);
                round -= Vec.wrap(now - was) * side;
                was = now;
            }
            System.out.printf("TURN %s %d half %.1f s at %.0f m/s, on after %.0f deg%n", kind, side, half, Vec.len(sim.v), Math.toDegrees(round - done));
            assertTrue(half > 0 && half < 6, kind + " took " + half + " s for half a turn");
            assertTrue(Math.abs(round - done) < Math.toRadians(30), kind + " went on for " + Math.toDegrees(round - done));
        }
    }
}
