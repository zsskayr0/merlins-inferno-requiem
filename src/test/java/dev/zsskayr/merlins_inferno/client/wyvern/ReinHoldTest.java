package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ReinHoldTest {
    @Test void onlyAKeyHeldLongEnoughCounts() {
        var hold = new ReinHold();
        assertEquals(10, ReinHold.TICKS);
        // brushes, however many
        for (int n = 0; n < 6; n++) {
            for (int i = 0; i < 9; i++) assertFalse(hold.held(4));
            assertFalse(hold.held(0));
            assertEquals(-1, hold.progress());
        }
        for (int i = 0; i < 9; i++) assertFalse(hold.held(4));
        assertEquals(.9F, hold.progress(), 1e-6);
        assertTrue(hold.held(4));
        assertEquals(1, hold.progress());
    }
    @Test void oneAfterAnotherIsNotOneHeld() {
        var hold = new ReinHold();
        for (int n = 0; n < 6; n++) for (int i = 0; i < 6; i++) assertFalse(hold.held(n % 2 == 0 ? 8 : 16));
        // another coming down meanwhile takes nothing from the one that is held
        hold.end();
        for (int i = 0; i < 9; i++) assertFalse(hold.held(i % 2 == 0 ? 16 : 16 | 8));
        assertTrue(hold.held(16));
    }
}
