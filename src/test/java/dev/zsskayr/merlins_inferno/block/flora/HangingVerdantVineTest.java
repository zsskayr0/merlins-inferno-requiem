package dev.zsskayr.merlins_inferno.block.flora;

import dev.zsskayr.merlins_inferno.block.flora.HangingVerdantVineBlock.Part;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HangingVerdantVineTest {
    /** A cut vine must not hand out a coil at once: its new end is bare until it grows. */
    @Test
    void onlyAnEndCarriesTheCoil() {
        for (Part part : Part.values()) assertEquals(Part.BODY, part.after(true));
        assertEquals(Part.PICKED, Part.BODY.after(false));
        assertEquals(Part.PICKED, Part.PICKED.after(false));
        assertEquals(Part.READY, Part.READY.after(false));
    }
}
