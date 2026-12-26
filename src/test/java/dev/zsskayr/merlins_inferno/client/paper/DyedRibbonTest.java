package dev.zsskayr.merlins_inferno.client.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DyedRibbonTest {
    @Test void onlyTheRedTakesTheColour() {
        // alpha, blue, green, red
        assertEquals(0xff34623e, DyedRibbon.dye(0xff1414a6, 0x3e6234));
        assertEquals(0xffc8e6f3, DyedRibbon.dye(0xffc8e6f3, 0x3e6234));
        assertEquals(0x001414a6, DyedRibbon.dye(0x001414a6, 0x3e6234));
    }
}
