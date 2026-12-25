package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

/** A rider's flight outruns the land, and a server held up by making it. */
class WyvernAheadTest {
    /** What a thunderstorm throws the Tempest to, blocks a second. */
    private static final double STORM = 527 / 3.6;

    @Test void aServerHeldUpDoesNotPullItsRiderBack() {
        for (double pause = .05; pause < 5; pause += .05) assertTrue(STORM * pause < WyvernFlight.within(0, Math.round(pause * 1000)), pause + " s");
        // and none that hears nothing for a while either
        for (int silent = 0; silent < 12; silent++) assertTrue(STORM * .05 * (silent + 2) < WyvernFlight.within(silent, 0));
    }
    @Test void aFlightCannotSimplyBeSomewhereElse() {
        assertTrue(WyvernFlight.within(0, 50) < 40);
        assertTrue(WyvernFlight.within(1, 50) < 40);
    }
    @Test void itsMixinsAreListedOnce() throws Exception {
        try (var in = new InputStreamReader(WyvernAheadTest.class.getResourceAsStream("/merlins_inferno.mixins.json"))) {
            var all = JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("mixins");
            var names = new HashSet<String>();
            for (var each : all) assertTrue(names.add(each.getAsString()), each.getAsString());
            assertTrue(names.contains("RiddenWyvernTrackingMixin") && names.contains("WyvernRiderTickMixin"));
        }
    }
}
