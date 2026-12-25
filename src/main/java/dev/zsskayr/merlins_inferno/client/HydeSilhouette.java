package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Vector3f;

/**
 * Every face of a Hyde and of what it wears, where one frame has them: a face is its four corners, the way it looks and its
 * place on the texture.
 */
final class HydeSilhouette {
    private static final int CORNERS = 12, NORMAL = CORNERS, UV = NORMAL + 3, CARD = UV + 8, FACE = CARD + 1;
    /** The middle of an eye on the coat, where both have the same texels. */
    static final float EYE_U = 96.8F / 256, EYE_V = 24F / 128;

    private float[] data;
    private int faces;
    /** Where its eyes are, if they were seen. */
    final List<Vector3f> eyes = new ArrayList<>(2);

    HydeSilhouette() { data = new float[FACE * 640]; }
    private HydeSilhouette(HydeSilhouette of, float x, float y, float z) {
        data = Arrays.copyOf(of.data, of.faces * FACE);
        faces = of.faces;
        for (int f = 0; f < faces; f++) for (int i = 0; i < CORNERS; i += 3) {
            data[f * FACE + i] -= x;
            data[f * FACE + i + 1] -= y;
            data[f * FACE + i + 2] -= z;
        }
    }

    int faces() { return faces; }
    void clear() {
        faces = 0;
        eyes.clear();
    }
    /** The same as told from another place. */
    HydeSilhouette from(float x, float y, float z) { return new HydeSilhouette(this, x, y, z); }

    /**
     * One more face. Only its {@code own} skin has eyes. A {@code card} is a flat piece with holes in it, which its fur is painted
     * on: as nothing but its rectangle is known here, it is no part of an outline.
     */
    void add(Vector3f[] corners, Vector3f normal, float[] uv, boolean own, boolean card) {
        if ((faces + 1) * FACE > data.length) data = Arrays.copyOf(data, data.length * 2);
        int o = faces++ * FACE;
        for (int i = 0; i < 4; i++) {
            data[o + i * 3] = corners[i].x;
            data[o + i * 3 + 1] = corners[i].y;
            data[o + i * 3 + 2] = corners[i].z;
        }
        float length = Math.max(1e-6F, normal.length());
        data[o + NORMAL] = normal.x / length;
        data[o + NORMAL + 1] = normal.y / length;
        data[o + NORMAL + 2] = normal.z / length;
        System.arraycopy(uv, 0, data, o + UV, 8);
        data[o + CARD] = card ? 1 : 0;
        if (!own) return;
        Vector3f eye = on(corners, uv, EYE_U, EYE_V);
        if (eye != null) eyes.add(eye);
    }

    /** Where on a face a place of the texture is, or null if it is not on it. */
    static Vector3f on(Vector3f[] p, float[] uv, float u, float v) {
        float au = uv[0] - uv[2], av = uv[1] - uv[3], bu = uv[4] - uv[2], bv = uv[5] - uv[3], area = au * bv - av * bu;
        if (Math.abs(area) < 1e-9F) return null;
        float du = u - uv[2], dv = v - uv[3], s = (du * bv - dv * bu) / area, t = (au * dv - av * du) / area;
        if (s < 0 || s > 1 || t < 0 || t > 1) return null;
        return new Vector3f(p[0]).sub(p[1]).mul(s).add(new Vector3f(p[2]).sub(p[1]).mul(t)).add(p[1]);
    }

    /** Any corner of it. */
    Vector3f corner(net.minecraft.util.RandomSource random) { return corner(random.nextInt(faces) * 4 + random.nextInt(4)); }
    Vector3f corner(int i) {
        int o = i / 4 * FACE + i % 4 * 3;
        return new Vector3f(data[o], data[o + 1], data[o + 2]);
    }
    /** Where fire stands on it: the corners along the top of its back and tail, and those all about its skull. */
    record Hearths(int[] back, int[] skull) {}
    /** Told from its own middle, with where it looks and the way to its right. */
    Hearths hearths(Vector3f ahead, Vector3f right, float size) {
        float bin = .2F * size;
        java.util.Map<Integer, Float> high = new java.util.HashMap<>();
        for (int i = 0; i < faces * 4; i++) {
            Vector3f c = corner(i);
            high.merge(Math.round(c.dot(ahead) / bin), c.y, Math::max);
        }
        var back = java.util.stream.IntStream.builder();
        var skull = java.util.stream.IntStream.builder();
        for (int i = 0; i < faces * 4; i++) {
            Vector3f c = corner(i);
            float at = c.dot(ahead), under = high.get(Math.round(at / bin)) - c.y;
            if (under < .16F * size && Math.abs(c.dot(right)) < .34F * size) back.add(i);
            if (at > 1.05F * size && under < .55F * size) skull.add(i);
        }
        return new Hearths(back.build().toArray(), skull.build().toArray());
    }

    interface Faces { void put(float[] corners, float[] uv); }

    /**
     * Its outline as it is seen from nought: of a body grown by {@code thick} all over only the faces that look away, which the body
     * itself hides but for an edge all round.
     */
    void outline(float thick, Faces out) {
        float[] c = new float[CORNERS], uv = new float[8];
        for (int f = 0; f < faces; f++) {
            int o = f * FACE;
            if (data[o + CARD] > 0) continue;
            for (int i = 0; i < 4; i++) {
                int at = o + i * 3;
                for (int k = 0; k < 3; k++) c[i * 3 + k] = data[at + k] + thick * data[o + NORMAL + k];
                // a corner goes outwards along both of the edges that end in it too
                for (int side = 1; side <= 3; side += 2) {
                    int other = o + (i + side) % 4 * 3;
                    float x = data[at] - data[other], y = data[at + 1] - data[other + 1], z = data[at + 2] - data[other + 2], l = (float) Math.sqrt(x * x + y * y + z * z);
                    if (l < 1e-5F) continue;
                    c[i * 3] += thick * x / l;
                    c[i * 3 + 1] += thick * y / l;
                    c[i * 3 + 2] += thick * z / l;
                }
            }
            if (facing(o, c) <= 0) continue;
            System.arraycopy(data, o + UV, uv, 0, 8);
            out.put(c, uv);
        }
    }
    /** The faces of it that look at nought, its cards among them if they are asked for, with all of it that much elsewhere and then {@code far} times as far off. */
    void seen(float x, float y, float z, float far, boolean cards, Faces out) {
        float[] c = new float[CORNERS], uv = new float[8];
        for (int f = 0; f < faces; f++) {
            int o = f * FACE;
            if (!cards && data[o + CARD] > 0) continue;
            for (int i = 0; i < CORNERS; i += 3) {
                c[i] = (data[o + i] + x) * far;
                c[i + 1] = (data[o + i + 1] + y) * far;
                c[i + 2] = (data[o + i + 2] + z) * far;
            }
            if (facing(o, c) >= 0) continue;
            System.arraycopy(data, o + UV, uv, 0, 8);
            out.put(c, uv);
        }
    }
    /** Less than nothing for a face that looks at nought. */
    private float facing(int o, float[] c) { return data[o + NORMAL] * c[0] + data[o + NORMAL + 1] * c[1] + data[o + NORMAL + 2] * c[2]; }

    /** Whether the corners go round against the clock as seen from nought, as shader packs need them to. */
    static boolean turned(float[] c) {
        float ax = c[6] - c[0], ay = c[7] - c[1], az = c[8] - c[2], bx = c[9] - c[3], by = c[10] - c[4], bz = c[11] - c[5];
        return (ay * bz - az * by) * c[0] + (az * bx - ax * bz) * c[1] + (ax * by - ay * bx) * c[2] < 0;
    }
}
