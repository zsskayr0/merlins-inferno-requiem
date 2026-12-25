package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Manners;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightMind;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WyvernMannersTest {
    @Test void itKnowsWhenItWasHeeded() {
        assertTrue(WyvernManners.heeded(100, 1.1, 90, .2), "they turned to it");
        assertTrue(WyvernManners.heeded(100, .2, 50, .2), "they went on to it");
        assertFalse(WyvernManners.heeded(100, .2, 90, .2), "they were going that way already");
        assertFalse(WyvernManners.heeded(100, 1.1, 90, 1), "they flew on");
        assertFalse(WyvernManners.heeded(100, 1.1, 130, .2), "it is behind them");
    }
    /** Every gesture it is asked for by name is there in every species. */
    @Test void everyKindHasTheGestures() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            for (String name : new String[]{"rider_worry", "rider_left", "rider_right", "rider_glance", "rider_nudge"}) assertNotNull(kind.library.gesture(name));
            for (String pool : new String[]{"air_joy", "air_roar", "roar"}) assertFalse(kind.library.pool(pool).isEmpty());
        }
    }
    /** An hour of idle moments in the air: a cautious one looks back at its rider far more than an aggressive one, and so on. */
    @Test void itsOwnMindIsItsOwn() {
        Map<Personality, Map<String, Integer>> all = new HashMap<>();
        for (Personality p : Personality.values()) {
            Random random = new Random(7);
            FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, random::nextDouble);
            Map<String, Integer> seen = new HashMap<>();
            var library = WyvernSpecies.SOLSTICE.library;
            FlightMind mind = new FlightMind(sim, library, random::nextDouble, name -> {
                for (String pool : new String[]{"rider", "scenery", "checkup", "joy", "small"}) if (library.pool("air_" + pool).contains(name)) seen.merge(pool, 1, Integer::sum);
            });
            mind.nature = Manners.of(p).nature;
            sim.calm = 9;
            sim.speed = 30;
            for (int i = 0; i < 72000; i++) mind.tick(.05);
            System.out.printf(Locale.ROOT, "an hour in the air, %s: %s%n", p, new java.util.TreeMap<>(seen));
            all.put(p, seen);
        }
        assertTrue(all.get(Personality.CAUTIOUS).get("rider") > 2 * all.get(Personality.AGGRESSIVE).get("rider"));
        assertTrue(all.get(Personality.CURIOUS).get("scenery") > all.get(Personality.CAUTIOUS).get("scenery"));
        assertTrue(all.get(Personality.BOLD).get("joy") > 1.5 * all.get(Personality.CALM).get("joy"));
    }
    /** A roll of its own with somebody on its back: it comes out of it upright, and about where it was going. */
    @Test void aRollKeepsToItsWay() {
        for (FlightFigure figure : new FlightFigure[]{FlightFigure.ROLL_SNAP, FlightFigure.ROLL_BARREL, FlightFigure.ROLL_CORKSCREW, FlightFigure.ROLL_LAZY})
            for (var species : new FlightSpecies[]{FlightSpecies.SOLSTICE, FlightSpecies.TEMPEST, FlightSpecies.BOREAL, FlightSpecies.VERDANT}) {
                FlightSim sim = new FlightSim(species, new Random(3)::nextDouble);
                sim.guided = true;
                sim.leap(Vec.of(0, 150, 0), 0, 30, 0);
                var in = new dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput(0, 0, true, false, false, false, 0, 0);
                for (int i = 0; i < 600; i++) sim.step(in, 1 / 60.0);
                double high = sim.p[1], low = 1e9;
                assertTrue(sim.perform(figure, 1), figure + " " + species);
                for (int i = 0; i < 360; i++) {
                    sim.step(in, 1 / 60.0);
                    low = Math.min(low, sim.p[1]);
                }
                System.out.printf(Locale.ROOT, "%s %s sinks %.1f m%n", species.hashCode() == 0 ? "" : figure, figure.id(), high - low);
                assertNull(sim.figure());
                assertTrue(sim.axes()[1][1] > .85, figure + " ends upright");
                assertTrue(high - low < 14, figure + " sinks " + (high - low));
            }
    }
}
