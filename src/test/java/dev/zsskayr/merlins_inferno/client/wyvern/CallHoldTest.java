package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.wyvern.CallHold.Told;
import org.junit.jupiter.api.Test;

class CallHoldTest {
    private final CallHold key = new CallHold(10);

    @Test void aTapIsToldAsItIsLetGo() {
        for (int i = 0; i < 4; i++) assertEquals(Told.NOTHING, key.tick(i == 0, true, true));
        assertEquals(Told.TAP, key.tick(false, false, true));
        assertEquals(Told.NOTHING, key.tick(false, false, true));
    }
    @Test void aTapWithinOneTickCountsToo() { assertEquals(Told.TAP, key.tick(true, false, true)); }
    @Test void aHoldIsToldOnceAndIsNoTap() {
        for (int i = 1; i < 10; i++) assertEquals(Told.NOTHING, key.tick(true, true, true));
        assertEquals(Told.HOLD, key.tick(true, true, true));
        for (int i = 0; i < 30; i++) assertEquals(Told.NOTHING, key.tick(true, true, true));
        assertEquals(Told.NOTHING, key.tick(false, false, true));
        assertEquals(Told.TAP, key.tick(true, false, true));
    }
    @Test void aKeyUsedInAMenuDoesNothingAfterIt() {
        key.tick(true, true, false);
        assertEquals(Told.NOTHING, key.tick(false, true, true));
        assertEquals(Told.NOTHING, key.tick(false, false, true));
    }
}
