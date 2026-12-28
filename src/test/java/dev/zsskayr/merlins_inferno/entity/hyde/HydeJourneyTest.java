package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeJourney.Stage;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;

/** Hydes sent over made-up land, on the legs they have under a rider. */
class HydeJourneyTest {
    /** Flat land with blocks {@code high} high where {@code solid} says, and water where {@code wet} does. */
    private record Flat(BiPredicate<Integer, Integer> solid, double high, BiPredicate<Integer, Integer> wet) implements HydeRoute.Land {
        private boolean blocked(double x, double z, double half) {
            for (int bx = (int) Math.floor(x - half); bx <= Math.floor(x + half); bx++) for (int bz = (int) Math.floor(z - half); bz <= Math.floor(z + half); bz++)
                if (solid.test(bx, bz)) return true;
            return false;
        }
        @Override public double stand(int x, int z, double from) {
            double floor = blocked(x, z, .66) ? high : 0;
            return floor > from + 1.05 ? Double.NaN : floor;
        }
        @Override public double ledge(int x, int z, int dx, int dz, double from) { return high <= 24 && blocked(x, z, .66) && !blocked(x - dx, z - dz, .66) ? high : Double.NaN; }
        @Override public double toll(int x, int z, double y) { return wet.test(x, z) ? 4 : 1; }
        @Override public boolean known(int x, int z) { return true; }
    }
    private static final class Run {
        double x, z, vx, vz, most, water;
        float yaw;
        int ticks, hits;
        Stage stage;
        double breath = 1;
    }
    private static Run go(Flat land, double gx, double gz, int most) {
        var trip = new HydeJourney(land, gx, gz);
        var r = new Run();
        double sprint = HydeLocomotion.SPRINT_SPEED;
        for (; r.ticks < most; r.ticks++) {
            double speed = Math.hypot(r.vx, r.vz);
            var reins = trip.steer(new HydeJourney.Body(r.x, 0, r.z, r.yaw, speed, true, false, false, 0, r.breath, false, sprint), false);
            r.stage = trip.stage();
            if (r.stage == Stage.THERE && speed < .05 || r.stage == Stage.LOST) break;
            var s = HydeJourney.Stride.of(reins.pace(), speed, sprint);
            var next = HydeLocomotion.step(new HydeLocomotion.Motion(r.vx, 0, r.vz, r.yaw, HydeMovementState.RUN, false, 0),
                    new HydeLocomotion.Intent(s.forward(), 0, reins.yaw(), s.sprint(), false, s.brake(), false, false, s.run()), true, 1, 1);
            r.vx = next.x();
            r.vz = next.z();
            r.yaw = next.yaw();
            // walls stop the one way, and let it slide along the other
            if (land.blocked(r.x + r.vx, r.z, .66)) { r.vx = 0; r.hits++; }
            if (land.blocked(r.x + r.vx, r.z + r.vz, .66)) { r.vz = 0; r.hits++; }
            r.x += r.vx;
            r.z += r.vz;
            if (land.wet.test((int) Math.round(r.x), (int) Math.round(r.z))) r.water++;
            r.most = Math.max(r.most, Math.hypot(r.vx, r.vz));
            r.breath = Math.clamp(r.breath + (s.sprint() ? -.0005 : .00075), 0, 1);
        }
        return r;
    }
    private static void there(Run r, double x, double z) {
        assertEquals(Stage.THERE, r.stage, "at " + r.x + ", " + r.z + " after " + r.ticks);
        assertTrue(Math.hypot(r.x - x, r.z - z) < HydeJourney.NEARLY, r.x + ", " + r.z);
    }
    private static final BiPredicate<Integer, Integer> NONE = (x, z) -> false;

    @Test void sprintsOverOpenLandAndStopsAtThePlace() {
        var r = go(new Flat(NONE, 0, NONE), 700, 260, 4000);
        there(r, 700, 260);
        assertTrue(r.most > HydeLocomotion.SPRINT_SPEED * .95, "" + r.most);
        assertTrue(r.ticks < 747 / HydeLocomotion.RUN_SPEED, "no faster than a run: " + r.ticks);
        assertTrue(Math.hypot(r.x - 700, r.z - 260) < 5);
    }
    @Test void goesRoundAWallTooHighToClimb() {
        there(go(new Flat((x, z) -> x == 30 && Math.abs(z) < 18, 99, NONE), 80, 0, 3000), 80, 0);
    }
    @Test void getsOutOfAYard() {
        there(go(new Flat((x, z) -> x == 20 && Math.abs(z) <= 20 || Math.abs(z) == 20 && x > -8 && x <= 20, 99, NONE), 90, 0, 4000), 90, 0);
    }
    @Test void windsThroughAWood() {
        BiPredicate<Integer, Integer> trees = (x, z) -> x > 6 && x < 200 && Math.floorMod(x * 7349 + z * 9151 + x * z * 31, 23) == 0;
        var r = go(new Flat(trees, 99, NONE), 240, 60, 4000);
        there(r, 240, 60);
        assertTrue(r.hits < r.ticks / 10, r.hits + " of " + r.ticks);
    }
    @Test void goesThroughAGapOfTwo() {
        there(go(new Flat((x, z) -> x == 25 && z != 9 && z != 10, 99, NONE), 60, 0, 3000), 60, 0);
    }
    @Test void goesRoundAPondAndSwimsAcrossARiver() {
        assertTrue(go(new Flat(NONE, 0, (x, z) -> Math.hypot(x - 40, z) < 9), 90, 0, 3000).water < 5); // no more than a wet foot at its edge
        there(go(new Flat(NONE, 0, (x, z) -> x > 30 && x < 40), 90, 0, 3000), 90, 0);
    }
    @Test void climbsWhereThatIsTheShorterWay() {
        var land = new Flat((x, z) -> x >= 20, 6, NONE);
        var way = HydeRoute.find(land, 0, 0, 0, 60, 0);
        assertTrue(way.stream().anyMatch(HydeRoute.Point::climbs));
        assertTrue(HydeRoute.find(new Flat((x, z) -> x == 20 && Math.abs(z) < 3, 12, NONE), 0, 0, 0, 60, 0).stream().noneMatch(HydeRoute.Point::climbs));
    }
    @Test void aPlaceShutInIsGivenUp() {
        var r = go(new Flat((x, z) -> Math.max(Math.abs(x), Math.abs(z)) == 6, 99, NONE), 90, 0, 20_000);
        assertEquals(Stage.LOST, r.stage);
    }
    @Test void anOrdinaryCruiseMindsWhatIsAhead() {
        assertEquals(Double.MAX_VALUE, HydeJourney.minds(new Flat(NONE, 0, NONE), 0, 0, 0, -90));
        var wall = new Flat((x, z) -> x >= 10, 99, NONE);
        assertTrue(HydeJourney.minds(wall, 0, 0, 0, -90) < HydeLocomotion.SPRINT_SPEED);
        assertTrue(HydeJourney.minds(wall, 7, 0, 0, -90) < HydeJourney.minds(wall, 0, 0, 0, -90));
        assertTrue(HydeJourney.minds(new Flat((x, z) -> x >= 10, 5, NONE), 7, 0, 0, -90) >= HydeLocomotion.RUN_SPEED);
    }
}
