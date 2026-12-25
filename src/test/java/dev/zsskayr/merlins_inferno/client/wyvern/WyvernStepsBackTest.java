package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Its walk, played the other way for steps back. */
class WyvernStepsBackTest {
    @Test void itsLegsGoTheWayItDoes() {
        assertEquals(.75, WyvernAnimator.rate(.75));
        assertEquals(-.75, WyvernAnimator.rate(-.75));
        assertEquals(-.45, WyvernAnimator.rate(-.1));
        assertEquals(2.2, WyvernAnimator.rate(9));
    }
    @Test void theClipGoesRoundBothWays() {
        assertEquals(.9, WyvernAnimator.round(-.3, 1.2), 1e-9);
        assertEquals(.3, WyvernAnimator.round(1.5, 1.2), 1e-9);
        assertTrue(WyvernAnimator.round(-1e-18, 1.2) <= 1.2);
    }
}
