package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggBirth;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WyvernBirthTest {
    /** Where the server lays it in its egg is measured on the models: whoever changes a model or its sleep has to measure again. */
    @Test void liesInTheMiddleOfItsEgg() throws Exception {
        for (WyvernSpecies s : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) {
            WyvernModel adult;
            try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/merlins_inferno/wyvern/" + s.id() + (female ? "_female" : "_male") + ".json"), StandardCharsets.UTF_8)) { adult = new WyvernModel(in); }
            WyvernModel young = new WyvernModel(adult, new WyvernShape(s, 0));
            double[][] placed = young.place(young.fit(WyvernAnimator.born(adult, s, 0, 1), 1));
            double[] low = {9e9, 9e9}, high = {-9e9, -9e9};
            for (int q = 0; q < young.owner.length; q++) for (int i = q * 12; i < q * 12 + 12; i += 3) {
                double[] p = WyvernModel.at(placed[young.owner[q]], young.points[i], young.points[i + 1], young.points[i + 2]);
                for (int k = 0; k < 2; k++) {
                    low[k] = Math.min(low[k], p[k * 2]);
                    high[k] = Math.max(high[k], p[k * 2]);
                }
            }
            double[] lies = EggBirth.lying(s, female);
            assertEquals(-((low[1] + high[1]) / 2 + 3) / 16, lies[0], .03, s + " ahead");
            assertEquals((low[0] + high[0]) / 32, lies[1], .03, s + " aside");
            assertEquals(young.leg(), lies[2], .02, s + " leg");
        }
    }
}
