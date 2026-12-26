package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HeatScaleTest {
    @Test void itsTopFollowsTheFuel() {
        assertEquals(1900, HeatScale.of(1680).high());
        assertEquals(2800, HeatScale.of(2600).high());
        assertEquals(3500, HeatScale.of(3500).high());
        assertEquals(4000, HeatScale.of(4000).high());
        assertEquals(200, HeatScale.of(1680).jump());
        assertEquals(400, HeatScale.of(2600).jump());
    }

    @Test void heatRisesFromFootToTop() {
        for (int most : new int[]{1680, 2600, 3500}) {
            HeatScale scale = HeatScale.of(most);
            assertEquals(0, scale.at(-50));
            assertEquals(.14, scale.at(HeatScale.WORKED), 1e-9);
            assertEquals(1, scale.at(scale.high() + 500));
            double last = -1;
            for (int v = HeatScale.LOW; v <= scale.high(); v += 25) {
                assertTrue(scale.at(v) > last);
                last = scale.at(v);
                assertEquals(v, scale.heat(last), 1e-6);
            }
        }
    }
}
