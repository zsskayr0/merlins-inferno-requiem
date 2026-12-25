package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge.Stage;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class WyvernAgeTest {
    private static final List<DoubleUnaryOperator> ALL = List.of(WyvernAge::size, WyvernAge::health, WyvernAge::bite, WyvernAge::hide, WyvernAge::stamina, WyvernAge::wings,
            WyvernAge::turn, WyvernAge::flame, WyvernAge::voice, WyvernAge::goes, WyvernAge::legs, WyvernAge::back, WyvernAge::quick);

    @Test void anAdultIsWhatItsKindIs() {
        for (var of : ALL) assertEquals(1, of.applyAsDouble(WyvernAge.ADULT), 1e-9);
        assertEquals(2, WyvernAge.gait(WyvernAge.ADULT));
        assertEquals(1, WyvernAge.poise(WyvernAge.ADULT));
    }
    @Test void itGrowsAllItsLifeWithoutAJump() {
        double size = 0, health = 0, bite = 0;
        for (double x = 0; x <= WyvernAge.along(WyvernAge.OLDEST); x += .01) {
            double d = WyvernAge.days(x);
            assertTrue(WyvernAge.size(d) > size - 1e-9 && WyvernAge.health(d) > health - 1e-9 && WyvernAge.bite(d) > bite - 1e-9, "shrinks at " + d);
            if (x > 0) for (var of : ALL) assertEquals(of.applyAsDouble(WyvernAge.days(x - .01)), of.applyAsDouble(d), .02, "jumps at " + d);
            size = WyvernAge.size(d);
            health = WyvernAge.health(d);
            bite = WyvernAge.bite(d);
        }
        assertEquals(.125, WyvernAge.size(0), 1e-9);
        assertEquals(2.21, WyvernAge.size(WyvernAge.OLDEST), 1e-9);
        assertEquals(2.21, WyvernAge.size(99_999), 1e-9);
    }
    @Test void whatItCanDoComesWithItsAge() {
        assertFalse(WyvernAge.leaps(4.9));
        assertTrue(WyvernAge.leaps(5) && !WyvernAge.flies(5));
        assertTrue(WyvernAge.flies(15) && !WyvernAge.leaps(15) && !WyvernAge.fights(15));
        assertTrue(WyvernAge.fights(30) && !WyvernAge.grown(30));
        assertEquals(0, WyvernAge.holds(14.9));
        assertEquals(30, WyvernAge.holds(15), "1.5 s");
        assertTrue(WyvernAge.holds(30) > 45 && WyvernAge.holds(30) < 80, "ticks at 30 days: " + WyvernAge.holds(30));
        assertEquals(Integer.MAX_VALUE, WyvernAge.holds(50));
    }
    @Test void aYoungOneIsNotThrownByItsBreath() {
        for (FlightSpecies k : List.of(FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.VERDANT)) {
            assertFalse(k.aged(.8, .5, 1.1, 1.2, false).bolts());
            FlightSpecies grown = k.aged(1, 1, 1, 1, true);
            assertTrue(grown.bolts());
            assertEquals(k.sprint(), grown.sprint());
            assertEquals(k.of(1.1, 1, 1).sprint(), grown.of(1.1, 1, 1).sprint());
        }
        assertFalse(FlightSpecies.BOREAL.aged(1, 1, 1, 1, true).bolts());
    }
    @Test void stagesAreNamed() {
        assertEquals(Stage.HATCHLING, Stage.of(0));
        assertEquals(Stage.YOUNG_ADULT, Stage.of(49.99));
        assertEquals(Stage.ADULT, Stage.of(50));
        assertEquals(Stage.ANCIENT, Stage.of(1200));
        assertEquals("wyvern_age.merlins_inferno.very_old", Stage.VERY_OLD.translationKey());
    }
    @Test void thoseMetInTheWildAreGrown() {
        var random = RandomSource.create(7);
        int young = 0;
        for (int i = 0; i < 2000; i++) {
            double days = WyvernAge.met(random) / (double) WyvernAge.DAY;
            assertTrue(days >= WyvernAge.ADULT && days <= 240);
            if (days < 120) young++;
        }
        assertTrue(young > 1200, young + " of 2000");
    }
    /** The clips of the young that move it say so, for every kind. */
    @Test void theYoungHaveTheirMoves() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            for (String clip : List.of("hatch_idle", "hatch_walk", "hatch_run", "hatch_play", "hatch_look", "hatch_sleep", "hatch_dizzy", "hatch_squeak", "hatch_flap", "juv_walk", "juv_run"))
                assertTrue(kind.library.clip(clip).seconds() > 0, kind + " " + clip);
            assertEquals(200, kind.library.clip("hatch_chase").spin());
            assertNotNull(kind.library.clip("hatch_trip").go());
            var leap = kind.library.clip("juv_leap");
            var down = kind.library.clip("juv_land");
            assertEquals(0, leap.up()[0], .5);
            assertEquals(leap.up()[leap.up().length - 1], down.up()[0], 1, kind + ": the leap ends where the landing begins");
            assertEquals(0, down.up()[down.up().length - 1], .5);
            assertTrue(kind.library.clip("juv_land").index() < 256);
        }
    }
}
