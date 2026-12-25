package dev.zsskayr.merlins_inferno.event;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.event.WingsLeapHandler.Leap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Leaving a mount in the air with wings on. */
class WingsLeapTest {
    @Test void highUpTheyOpenAtOnceAndAreLeftAloneThen() {
        var leap = new Leap(Vec3.ZERO);
        assertTrue(leap.opens(false, false, () -> true));
        for (int i = 0; i < 3; i++) assertFalse(leap.opens(false, true, () -> fail()));
        assertTrue(leap.over());
    }
    @Test void theyGoTheWayTheMountWent() {
        var cruise = new Vec3(0, -.2, -2.45); // 49 m/s
        assertEquals(cruise, new Leap(cruise).going);
        var bolt = new Leap(new Vec3(3, 0, -4.2)).going; // 103 m/s: as fast as can be told, and the same way
        assertEquals(WingsLeapHandler.MOST, bolt.length(), 1e-9);
        assertEquals(3 / -4.2, bolt.x / bolt.z, 1e-9);
    }
    @Test void theyAreGivenTheWayOnceMoreAndNoMore() {
        var leap = new Leap(Vec3.ZERO);
        leap.opens(false, false, () -> true);
        assertFalse(leap.again());
        leap.opens(false, true, () -> fail());
        assertTrue(leap.again());
        leap.opens(false, true, () -> fail());
        assertFalse(leap.again());
    }
    @Test void aGlideThatDoesNotHoldIsBegunAgain() {
        var leap = new Leap(Vec3.ZERO);
        assertTrue(leap.opens(false, false, () -> true));
        assertFalse(leap.opens(false, true, () -> fail()));
        assertTrue(leap.opens(false, false, () -> fail()));
        int more = 0;
        while (!leap.over()) if (leap.opens(false, false, () -> fail())) more++;
        assertTrue(more < 10); // no wings, or they cannot: it is not tried for ever
    }
    @Test void nearTheGroundOrInAnotherSaddleTheyStayShut() {
        var low = new Leap(Vec3.ZERO);
        assertFalse(low.opens(false, false, () -> false));
        assertTrue(low.over());
        var seated = new Leap(Vec3.ZERO);
        assertFalse(seated.opens(true, false, () -> fail()));
        assertTrue(seated.over());
    }
}
