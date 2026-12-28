package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import org.junit.jupiter.api.Test;

/** A small turn of the mouse stays a small thing, for the animal and for whoever rides it. */
class WyvernTurnTest {
    /** The most it leans, in degrees, on its way round by that many. */
    private static double leans(FlightSpecies species, double degrees) {
        FlightSim sim = new FlightSim(species, () -> .5);
        sim.gentle = true;
        sim.p = new double[]{0, 300, 0};
        sim.v = new double[]{0, 0, -40};
        double most = 0;
        for (int i = 0; i < 240; i++) {
            sim.step(new FlightInput(i < 60 ? 0 : -Math.toRadians(degrees), 0, true, false, false, false, 0, 0), 1 / 60.0);
            double[] r = sim.axes()[0], u = sim.axes()[1];
            most = Math.max(most, Math.abs(Math.toDegrees(Math.atan2(-r[1], u[1]))));
        }
        return most;
    }
    @Test void aSmallTurnHardlyTipsItAndAHardOneLaysItOver() {
        for (FlightSpecies species : new FlightSpecies[]{FlightSpecies.TEMPEST, FlightSpecies.SOLSTICE, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) {
            assertTrue(leans(species, 8) < 8, species + " leans " + leans(species, 8));
            assertTrue(leans(species, 100) > 40, species + " leans " + leans(species, 100));
        }
    }
    @Test void theMouseLeadsItByThatShareWhateverItsSetting() {
        for (double setting : new double[]{0, .25, .5, 1}) {
            double was = Math.pow(setting * .6 + .2, 3), is = Math.pow(WyvernView.eased(setting, .65) * .6 + .2, 3);
            assertEquals(.65, is / was, 1e-6);
        }
    }
}
