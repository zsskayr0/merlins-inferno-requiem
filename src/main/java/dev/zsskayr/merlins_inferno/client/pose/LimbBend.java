package dev.zsskayr.merlins_inferno.client.pose;

import java.util.ArrayList;
import java.util.List;

/**
 * Bends one textured quad of a limb at its elbow or knee. A limb is a box running along y, centred on z = 0; the bend turns
 * everything past the joint about the x axis. The two halves are cut on the mitre that splits the angle, so their edges meet
 * with no gap and no overlap, whatever the cube's size or inflation. A vertex is {@code x, y, z, u, v}.
 */
public final class LimbBend {
    private LimbBend() {}

    /**
     * The part of {@code quad} on one side of the joint, already turned if it is the far side.
     *
     * @param joint the joint's height, in the same units as the quad
     * @param bend  radians about x
     * @param down  +1 if y grows towards the hand or foot (model parts), -1 if it shrinks (GeckoLib)
     * @return the polygon, empty if the quad is all on the other side
     */
    public static List<float[]> half(float[][] quad, float joint, float bend, float down, boolean far) {
        float slope = (float) Math.tan(bend / 2);
        List<float[]> kept = new ArrayList<>(6);
        for (int i = 0; i < quad.length; i++) {
            float[] a = quad[i], b = quad[(i + 1) % quad.length];
            float sideA = side(a, joint, slope, down, far), sideB = side(b, joint, slope, down, far);
            if (sideA >= 0) kept.add(a.clone());
            if (sideA >= 0 != sideB >= 0) {
                float t = sideA / (sideA - sideB);
                float[] cut = new float[5];
                for (int k = 0; k < 5; k++) cut[k] = a[k] + (b[k] - a[k]) * t;
                kept.add(cut);
            }
        }
        if (kept.size() < 3) return List.of();
        if (far) {
            float cos = (float) Math.cos(bend), sin = (float) Math.sin(bend);
            for (float[] vertex : kept) {
                float y = vertex[1] - joint, z = vertex[2];
                vertex[1] = joint + y * cos - z * sin;
                vertex[2] = y * sin + z * cos;
            }
        }
        return kept;
    }

    /** Positive on the side that is kept. */
    private static float side(float[] vertex, float joint, float slope, float down, boolean far) {
        return far ? down * (vertex[1] - joint - slope * vertex[2]) : -down * (vertex[1] - joint + slope * vertex[2]);
    }

    /** Takes a polygon of three to six corners as quads, which is all a vertex buffer of quads can hold. */
    public static void quads(List<float[]> polygon, java.util.function.Consumer<float[]> vertex) {
        for (int i = 1; i + 1 < polygon.size(); i += 2) {
            vertex.accept(polygon.get(0));
            vertex.accept(polygon.get(i));
            vertex.accept(polygon.get(i + 1));
            vertex.accept(polygon.get(Math.min(i + 2, polygon.size() - 1)));
        }
    }
}
