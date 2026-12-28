package dev.zsskayr.merlins_inferno.client.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggShape;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class EggModelTest {
    @Test void isTheSizeOfItsShapeAndFacesOutward() {
        for (WyvernSpecies species : WyvernSpecies.values()) {
            float[] m = EggModel.of(species).mesh();
            int[][] boxes = EggShape.BOXES.get(species);
            for (int i = 0; i < m.length; i += 8) {
                assertTrue(Math.abs(m[i]) <= boxes[0][2] / 32F + .03F && Math.abs(m[i + 2]) <= boxes[0][2] / 32F + .03F && m[i + 1] >= -.06F && m[i + 1] <= boxes[2][1] / 16F + .01F, species + " at " + m[i] + " " + m[i + 1] + " " + m[i + 2]);
                assertTrue(m[i + 3] >= 0 && m[i + 3] <= 1 && m[i + 4] >= 0 && m[i + 4] <= 1);
            }
            for (int q = 0; q < m.length; q += 32) {
                float ax = m[q + 8] - m[q], ay = m[q + 9] - m[q + 1], az = m[q + 10] - m[q + 2], bx = m[q + 24] - m[q], by = m[q + 25] - m[q + 1], bz = m[q + 26] - m[q + 2];
                float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                assertTrue(nx * m[q + 5] + ny * m[q + 6] + nz * m[q + 7] >= -1e-7, species + " inside out");
            }
        }
    }
    @Test void isPaintedTheSameEachTimeAndNoTwoSeedsAlike() {
        for (WyvernSpecies species : WyvernSpecies.values()) {
            EggModel model = EggModel.of(species);
            WyvernCoat coat = WyvernCoat.of(species);
            assertTrue(Arrays.deepEquals(model.paint(coat, 3), model.paint(coat, 3)));
            assertFalse(Arrays.deepEquals(model.paint(coat, 3), model.paint(coat, 4)));
        }
    }
}
