package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHome;
import org.junit.jupiter.api.Test;

class HomeSlipTest {
    @Test void everyMarkIsUnderTheMouseThatPicksIt() {
        for (int mark = 0; mark < WyvernHome.MARKS; mark++) {
            assertEquals(mark, HomeSlip.mark(HomeSlip.knob(mark) + .5));
            assertTrue(HomeSlip.over(HomeSlip.SCALE, HomeSlip.knob(mark), 21));
        }
        assertEquals(0, HomeSlip.mark(-50));
        assertEquals(WyvernHome.MARKS - 1, HomeSlip.mark(500));
    }
    @Test void itsPartsAreOnThePaperAndApart() {
        int[][] all = {HomeSlip.HOUSE, HomeSlip.SET, HomeSlip.SCALE};
        for (int[] a : all) {
            assertTrue(a[0] >= 0 && a[1] >= 0 && a[0] + a[2] <= HomeSlip.W && a[1] + a[3] <= HomeSlip.H);
            for (int[] b : all) assertTrue(a == b || a[0] + a[2] <= b[0] || b[0] + b[2] <= a[0] || a[1] + a[3] <= b[1] || b[1] + b[3] <= a[1]);
        }
    }
}
