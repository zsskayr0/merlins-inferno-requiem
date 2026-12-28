package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WyvernTackTest {
    @Test void theLoadGrowsWithItAndIsLargerOnABoreal() {
        double[] days = {49, 50, 119, 120, 299, 300, 1200};
        int[] rows = {0, 2, 2, 3, 3, 4, 4};
        for (int i = 0; i < days.length; i++) for (WyvernSpecies kind : WyvernSpecies.values())
            assertEquals(rows[i] == 0 ? 0 : rows[i] + (kind == WyvernSpecies.BOREAL ? 2 : 0), WyvernTack.rows(kind, days[i]), kind + " at " + days[i]);
    }
    @Test void aFullLoadCostsAllButTheBorealALittleSpeed() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            assertEquals(1, WyvernTack.pace(kind, 0));
            assertEquals(kind == WyvernSpecies.BOREAL ? 1 : .94, WyvernTack.pace(kind, 1), 1e-9);
            assertEquals(WyvernTack.pace(kind, 1), WyvernTack.pace(kind, 3), 1e-9);
        }
    }
    @Test void whatItDoesInsteadWithARiderIsThereAndIsLeftAlone() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (int c = 0; c < kind.library.clips(); c++) {
            String as = WyvernOnFoot.withRider(kind.library.clip(c).name(), kind.steady());
            assertNotNull(kind.library.clip(as));
            assertEquals(as, WyvernOnFoot.withRider(as, kind.steady()), "one swap does not lead to another");
        }
    }
}
