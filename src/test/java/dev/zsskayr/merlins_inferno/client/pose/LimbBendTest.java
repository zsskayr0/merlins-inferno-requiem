package dev.zsskayr.merlins_inferno.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LimbBendTest {
    private static final float ELBOW = 4, BEND = -0.95F;

    /** A side face of an arm: x fixed, from the shoulder (-2) to the hand (10), front (-2) to back (+2). */
    private static float[][] side(float down) {
        float top = down > 0 ? -2 : 22 - (-2), bottom = down > 0 ? 10 : 22 - 10;
        return new float[][] {{1, top, -2, 0, 0}, {1, top, 2, 1, 0}, {1, bottom, 2, 1, 1}, {1, bottom, -2, 0, 1}};
    }

    @Test
    void bothHalvesMeetAlongTheWholeCut() {
        for (float down : new float[] {1, -1}) {
            float joint = down > 0 ? ELBOW : 22 - ELBOW;
            float bend = down * BEND;
            List<float[]> near = LimbBend.half(side(down), joint, bend, down, false);
            List<float[]> far = LimbBend.half(side(down), joint, bend, down, true);
            float slope = (float) Math.tan(bend / 2);
            for (float z : new float[] {-2, 2}) {
                float u = z < 0 ? 0 : 1;
                // the cut's corners: on the near half as they lie, on the far half once turned
                float[] upper = at(near, u, joint - slope * z);
                assertTrue(far.stream().anyMatch(v -> Math.abs(v[1] - upper[1]) < 1e-4 && Math.abs(v[2] - upper[2]) < 1e-4),
                        "gap at z=" + z + " down=" + down);
            }
        }
    }

    @Test
    void theForearmSwingsForward() {
        List<float[]> far = LimbBend.half(side(1), ELBOW, BEND, 1, true);
        float handZ = (float) far.stream().mapToDouble(v -> v[2]).min().orElseThrow();
        assertTrue(handZ < -4, "the hand should end up in front of the elbow, was " + handZ);
    }

    @Test
    void aFaceOnOneSideStaysThere() {
        float[][] shoulderCap = {{-3, -2, -2, 0, 0}, {1, -2, -2, 1, 0}, {1, -2, 2, 1, 1}, {-3, -2, 2, 0, 1}};
        assertEquals(4, LimbBend.half(shoulderCap, ELBOW, BEND, 1, false).size());
        assertTrue(LimbBend.half(shoulderCap, ELBOW, BEND, 1, true).isEmpty());
    }

    @Test
    void anOddPolygonBecomesWholeQuads() {
        List<float[]> five = List.of(new float[5], new float[5], new float[5], new float[5], new float[5]);
        int[] corners = {0};
        LimbBend.quads(five, vertex -> corners[0]++);
        assertEquals(8, corners[0]);
    }

    private static float[] at(List<float[]> polygon, float u, float y) {
        return polygon.stream().filter(v -> Math.abs(v[3] - u) < 1e-4 && Math.abs(v[1] - y) < 1e-4).findFirst().orElseThrow();
    }
}
