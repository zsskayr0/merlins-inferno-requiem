package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class EggPageTest {
    @Test void theTimeLeftIsWhatTheEggReallyTakes() {
        assertEquals(60, EggPage.minutes(0, 1));
        assertEquals(48, EggPage.minutes(0, EggPlaces.nested(1)));
        assertEquals(24, EggPage.minutes(EggData.HATCHES / 2, EggPlaces.nested(1)));
        assertEquals(1, EggPage.minutes(EggData.HATCHES - 1, 1), "a begun minute counts");
        assertEquals(0, EggPage.minutes(EggData.HATCHES, 1));
        assertEquals(0, EggPage.minutes(0, 0), "one that waits has no time left to tell");
    }
    @Test void theDayIsOneOfThree() {
        assertEquals(1, page(0, EggPage.State.WARMS).day());
        assertEquals(2, page(1.5F, EggPage.State.WARMS).day());
        assertEquals(3, page(3, EggPage.State.READY).day());
    }
    @Test void onlyWhatKeepsItBackIsStalled() {
        assertFalse(EggPage.State.WARMS.stalled() || EggPage.State.READY.stalled());
        assertTrue(EggPage.State.UNFINISHED.stalled() && EggPage.State.OTHER_KIND.stalled() && EggPage.State.FULL.stalled());
    }
    private static EggPage page(float days, EggPage.State state) { return new EggPage(days, 0, state, List.of(), "", true); }
}
