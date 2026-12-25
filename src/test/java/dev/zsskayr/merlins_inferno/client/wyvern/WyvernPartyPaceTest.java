package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip.Band;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip.Mate;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import java.util.List;
import org.junit.jupiter.api.Test;

/** They cruise at what the slowest of them can; one that is on the ground holds nobody up in the air. */
class WyvernPartyPaceTest {
    private static Mate one(FlightSpecies kind, boolean flying, double far) { return new Mate(kind, flying, far, 1); }

    @Test void theSlowestSetsTheCruise() {
        var tempests = Band.of(List.of(one(FlightSpecies.TEMPEST, true, 17), one(FlightSpecies.TEMPEST, true, 18)), true);
        assertEquals(FlightSpecies.TEMPEST.cruise(), tempests.cruise());
        assertNull(tempests.great());
        var mixed = Band.of(List.of(one(FlightSpecies.TEMPEST, true, 17), one(FlightSpecies.BOREAL, true, 400)), true);
        assertEquals(FlightSpecies.BOREAL.cruise(), mixed.cruise());
        assertEquals(FlightSpecies.TEMPEST.sprint(), mixed.sprint(), "in the end the Boreal goes faster than that");
        assertSame(FlightSpecies.BOREAL, mixed.great());
        assertEquals(400, mixed.strung());
    }
    @Test void nobodyWaitsInTheAirForOneOnTheGround() {
        var mates = List.of(one(FlightSpecies.BOREAL, false, 30));
        assertEquals(Double.MAX_VALUE, Band.of(mates, true).cruise());
        assertEquals(FlightSpecies.BOREAL.cruise(), Band.of(mates, false).cruise(), "a trip counts on its coming along");
        assertEquals(Double.MAX_VALUE, Band.of(List.of(), true).cruise());
    }
}
