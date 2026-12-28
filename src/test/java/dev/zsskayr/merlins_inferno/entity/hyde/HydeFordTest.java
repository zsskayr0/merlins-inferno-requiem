package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import org.junit.jupiter.api.Test;

/** Its fire carries it over water: it catches for it, and does not go out half way. */
class HydeFordTest {
    /** Open land with a lake from the one x to the other, and a dry islet of three blocks in the middle of it. */
    private record Lake(int from, int to) implements HydeRoute.Land {
        @Override public double stand(int x, int z, double from) { return 0; }
        @Override public double ledge(int x, int z, int dx, int dz, double from) { return Double.NaN; }
        @Override public double toll(int x, int z, double y) { return 1; }
        @Override public boolean known(int x, int z) { return true; }
        @Override public boolean wet(int x, int z, double y) { return x >= from && x <= to && Math.abs(x - (from + to) / 2) > 1; }
    }
    /** Runs the trip and says over how many blocks of water it was not alight, or too slow to be borne. */
    private static int sinks(Lake lake, double goal, double breath, double loses) {
        var trip = new HydeJourney(lake, goal, 0);
        double x = 0, speed = 0;
        boolean lit = false;
        int sinks = 0;
        for (int i = 0; i < 1500 && trip.stage() != HydeJourney.Stage.THERE; i++) {
            boolean over = lake.wet((int) Math.round(x), 0, 0);
            var reins = trip.steer(new HydeJourney.Body(x, 0, 0, -90, speed, true, false, false, 0, breath, false, HydeLocomotion.SPRINT_SPEED,
                    HydeLocomotion.SPRINT_SPEED * HydeLocomotion.LOW_BOOST, over && lit), false);
            lit = reins.lit();
            speed += Math.clamp(reins.pace() - speed, -.09, .05);
            x += speed;
            if (lit) breath -= loses;
            if (lake.wet((int) Math.round(x), 0, 0) && (!lit || speed < HydeSkim.SLOWEST)) sinks++;
        }
        assertEquals(HydeJourney.Stage.THERE, trip.stage(), "stopped at " + x);
        return sinks;
    }
    @Test void aTripBurnsOnUntilItIsAcross() {
        assertEquals(0, sinks(new Lake(120, 320), 500, .3, .002));
    }
    @Test void itCatchesFireForWaterOnAShortWayToo() {
        assertEquals(0, sinks(new Lake(35, 50), 75, .6, .001));
    }
    private static HydeRoute.Point at(double x, double z) { return new HydeRoute.Point(x, 0, z, false); }
    @Test void aWaySlantwiseOverTheBlocksIsStraight() {
        var stairs = java.util.List.of(at(2, 1), at(3, 1), at(4, 2), at(5, 2), at(6, 3), at(7, 3), at(8, 4), at(40, 20));
        assertTrue(HydeJourney.smooth(stairs, 0, 0, 0).size() <= 2, "" + HydeJourney.smooth(stairs, 0, 0, 0));
        assertTrue(HydeJourney.bend(stairs, 0, 200, 100, 0, 0, HydeJourney.yaw(2, 1), HydeJourney.yaw(2, 1), true, false) > HydeLocomotion.SPRINT_SPEED);
        // a corner stays one, and so does the foot of a wall
        assertEquals(2, HydeJourney.smooth(java.util.List.of(at(10, 0), at(10, 10)), 0, 0, 0).size());
        var wall = java.util.List.of(at(3, 0), at(5, 0), new HydeRoute.Point(6, 5, 0, true), at(12, 0));
        assertEquals(3, HydeJourney.smooth(wall, 0, 0, 0).size());
    }
    @Test void atASprintAWayBeginsWhereItWillBe() {
        var on = HydeJourney.onward(new Lake(900, 900), java.util.List.of(), 0, 0, 0, 0, -90, HydeLocomotion.SPRINT_SPEED);
        assertEquals(1, on.size());
        assertTrue(on.getFirst().x() > HydeLocomotion.SPRINT_SPEED * 2);
        assertTrue(HydeJourney.onward(new Lake(900, 900), java.util.List.of(), 0, 0, 0, 0, -90, .2).isEmpty());
    }
    /** Held where it stands, with the server heard or not. */
    private static HydeJourney.Stage held(boolean heard) {
        var trip = new HydeJourney(new Lake(900, 900), 500, 0);
        for (int i = 0; i < 1200; i++) {
            if (!heard) trip.unheard();
            trip.steer(new HydeJourney.Body(0, 0, 0, -90, 0, true, false, false, 0, 1, false, HydeLocomotion.SPRINT_SPEED), false);
        }
        return trip.stage();
    }
    @Test void aServerThatHangsIsNoWall() {
        assertEquals(HydeJourney.Stage.LOST, held(true));
        assertEquals(HydeJourney.Stage.GOES, held(false));
    }
    @Test void itSeesTheWaterAheadAndNotTheOneBehind() {
        var lake = new Lake(20, 30);
        assertTrue(HydeJourney.crosses(lake, 0, 0, 0, -90, 25));
        assertFalse(HydeJourney.crosses(lake, 0, 0, 0, -90, 15));
        assertFalse(HydeJourney.crosses(lake, 0, 0, 0, 90, 60));
    }
    @Test void aCruiseCatchesItsBreathOnTheOtherSide() {
        var cruise = new HydeCruise(Gait.SPRINT);
        cruise.lit(true);
        assertEquals(Gait.SPRINT, cruise.tick(.5, false, false));
        for (double breath : new double[]{.35, .2, .04}) {
            assertEquals(Gait.SPRINT, cruise.tick(breath, false, true));
            assertTrue(cruise.burns());
        }
        cruise.tick(.2, false, false);
        assertFalse(cruise.burns());
        // it has the breath for the next one, though not all of it
        cruise.tick(.5, false, false);
        assertFalse(cruise.burns());
        cruise.tick(.5, false, true);
        assertTrue(cruise.burns());
    }
}
