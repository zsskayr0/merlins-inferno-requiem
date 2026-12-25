package dev.zsskayr.merlins_inferno.item;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The wings held open. */
class WingsCruiseTest {
    private static final double SERAPH = .9945, TATTERED = .992, ANY = Double.MAX_VALUE;
    private double fell;
    private Vec3 fly(Vec3 going, int ticks, float yaw, double glide, double along) {
        fell = 0;
        for (int i = 0; i < ticks; i++) {
            going = WingsCruise.fly(going, new Vec3(0, -9, 0), yaw, glide, along);
            fell -= going.y;
        }
        return going;
    }
    private static double fast(Vec3 going) { return going.length() * 20; }

    @Test void eachPairHasItsCruise() {
        assertEquals(49, WingsCruise.cruise(SERAPH) * 20, 1);
        assertEquals(34, WingsCruise.cruise(TATTERED) * 20, 1);
    }
    @Test void itKeepsItsHeightAndItsSpeed() {
        var going = fly(new Vec3(0, 0, 1.5), 1200, 0, TATTERED, ANY);
        assertEquals(30, fast(going), 1e-6);
        assertEquals(0, fell, 1e-9);
    }
    @Test void outOfADiveItComesLevelAndLosesWhatItHadTooMuch() {
        var going = fly(new Vec3(0, -2, 2), 20, 0, SERAPH, ANY);
        assertTrue(fast(going) > 49 && fast(going) < 57 && Math.abs(going.y) < .1, going + "");
        assertTrue(fell > 5 && fell < 14, "it does not stop in its tracks: " + fell);
        assertEquals(WingsCruise.cruise(SERAPH) * 20, fast(fly(going, 200, 0, SERAPH, ANY)), 1e-6);
    }
    @Test void aBoostDoesNotLastForEver() { assertEquals(49, fast(fly(new Vec3(0, 0, 3.55), 100, 0, SERAPH, ANY)), 1); }
    @Test void itGoesNoFasterThanThoseAlongCruise() { assertEquals(42.75, fast(fly(new Vec3(0, 0, 2.45), 200, 0, SERAPH, 42.75 / 20)), 1e-6); }
    @Test void itTurnsWithTheViewTheNearerWay() {
        var going = fly(new Vec3(-.01, 0, -1.7), 100, -170, TATTERED, ANY); // from a little past south by the north
        assertEquals(-170, Math.toDegrees(Math.atan2(-going.x, going.z)), 1);
        assertEquals(34, fast(going), 1);
        var next = WingsCruise.fly(new Vec3(0, 0, 1.7), Vec3.ZERO, 90, TATTERED, ANY);
        assertTrue(next.x < 0 && Math.toDegrees(Math.atan2(-next.x, next.z)) <= 4.001, "" + next);
    }
    @Test void tooSlowItFalls() {
        assertEquals(-9, WingsCruise.fly(new Vec3(0, 0, .25), new Vec3(0, -9, 0), 0, SERAPH, ANY).y);
        assertEquals(-9, WingsCruise.fly(Vec3.ZERO, new Vec3(0, -9, 0), 0, SERAPH, ANY).y);
    }
}
