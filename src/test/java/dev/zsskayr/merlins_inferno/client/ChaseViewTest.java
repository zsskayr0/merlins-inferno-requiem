package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.HydeChaseCamera.Next.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The chase views stay on when what they follow changes. */
class ChaseViewTest {
    @Test void theyGoFromTheWingsToTheSaddleAndBack() {
        assertEquals(PASS_ON, HydeChaseCamera.next(true, true, false, true, 0));
        assertEquals(KEEP, HydeChaseCamera.next(true, true, true, true, 0));
    }
    @Test void aFallBetweenTheTwoDoesNotEndThem() {
        assertEquals(WAIT, HydeChaseCamera.next(true, false, false, true, 1));
        assertEquals(WAIT, HydeChaseCamera.next(true, false, true, true, HydeChaseCamera.BETWEEN - 1));
        assertEquals(RESTORE, HydeChaseCamera.next(true, false, true, true, HydeChaseCamera.BETWEEN));
    }
    @Test void onTheGroundOrDeadTheViewBeforeThemComesBack() {
        assertEquals(RESTORE, HydeChaseCamera.next(true, false, false, false, 1));
        assertEquals(RESTORE, HydeChaseCamera.next(false, true, true, true, 0));
    }
}
