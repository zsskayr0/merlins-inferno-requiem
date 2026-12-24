package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.ages.Turn.*;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * What a texture needs to know of the body to grow old on it: where on the body every texel lies, and so in what order
 * its colours come and go, which scar crosses it and when, and when the edge of a fin or an ear gives way there. Where
 * faces share their place on the coat's texture each is given one of its own first. Worked out once for each animal.
 */
final class AgeHide {
    final AgeRig rig;
    final int wide, high;
    /** For each texel of the aged skin: which of the coat's it is (-1 none), and whether it is as it always was: eyes, teeth, mouth. */
    final int[] from;
    final boolean[] keep;
    /** How early it changes, about 0 to 1; how worn it is when its scar comes; and when it is gone. Over 1 is never. */
    final float[] noise, scarred, torn;
    /** For each face its place: how much of the new texture a texel of the coat is, and where it starts, each way. Null where they are the coat's own. */
    private final float[][] places;

    AgeHide(AgeRig rig, int[][] wear, boolean shares) {
        this.rig = rig;
        int faces = rig.cube.length;
        int[][] box = new int[faces][], at = new int[faces][];
        for (int q = 0; q < faces; q++) { box[q] = box(q); at[q] = new int[]{box[q][0], box[q][1]}; }
        int w = rig.wide, h = rig.high;
        if (shares) {
            // Shelves, the tallest first, with a texel of its own round each so that none is seen on its neighbour.
            w *= 2;
            int x = 0, y = 0, shelf = 0;
            for (int q : IntStream.range(0, faces).boxed().sorted(Comparator.<Integer>comparingInt(i -> box[i][1] - box[i][3]).thenComparing(i -> i)).toList()) {
                int dx = box[q][2] - box[q][0] + 2, dy = box[q][3] - box[q][1] + 2;
                if (x + dx > w) { x = 0; y += shelf; shelf = 0; }
                at[q] = new int[]{x + 1, y + 1};
                x += dx;
                shelf = Math.max(shelf, dy);
            }
            h = Integer.highestOneBit(Math.max(1, y + shelf - 1)) * 2;
        }
        wide = w;
        high = h;
        places = shares ? new float[faces][] : null;
        from = new int[w * h];
        keep = new boolean[w * h];
        noise = new float[w * h];
        scarred = new float[w * h];
        torn = new float[w * h];
        Arrays.fill(from, -1);
        Arrays.fill(scarred, 2);
        Arrays.fill(torn, 2);
        boolean worn = wear.length == rig.high && wear[0].length == rig.wide;
        for (int q = 0; q < faces; q++) {
            int[] b = box[q];
            if (shares) places[q] = new float[]{rig.wide / (float) w, (at[q][0] - b[0]) / (float) w, rig.high / (float) h, (at[q][1] - b[1]) / (float) h};
            lay(q, b, at[q], shares ? 1 : 0, worn ? wear : null);
        }
    }

    float[] place(int face) { return places == null ? null : places[face]; }

    private int[] box(int q) {
        double x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9;
        for (int k = q * 8; k < q * 8 + 8; k += 2) {
            x0 = Math.min(x0, rig.uvs[k] * rig.wide); x1 = Math.max(x1, rig.uvs[k] * rig.wide);
            y0 = Math.min(y0, rig.uvs[k + 1] * rig.high); y1 = Math.max(y1, rig.uvs[k + 1] * rig.high);
        }
        int x = (int) Math.floor(x0 + .01), y = (int) Math.floor(y0 + .01);
        return new int[]{x, y, Math.max(x + 1, (int) Math.ceil(x1 - .01)), Math.max(y + 1, (int) Math.ceil(y1 - .01))};
    }

    /** Tells every texel of a face where on the body it is. */
    private void lay(int q, int[] box, int[] at, int round, int[][] wear) {
        int o = q * 12, k = q * 8;
        double[] p = rig.points;
        double u0 = rig.uvs[k] * rig.wide, v0 = rig.uvs[k + 1] * rig.high, au = rig.uvs[k + 2] * rig.wide - u0, av = rig.uvs[k + 3] * rig.high - v0,
                bu = rig.uvs[k + 6] * rig.wide - u0, bv = rig.uvs[k + 7] * rig.high - v0, det = au * bv - av * bu;
        boolean left = p[o] + p[o + 3] + p[o + 6] + p[o + 9] <= .004, kept = rig.cubes[rig.cube[q]].keep();
        double[] r = new double[3];
        for (int y = box[1] - round; y < box[3] + round; y++) for (int x = box[0] - round; x < box[2] + round; x++) {
            int tx = at[0] + x - box[0], ty = at[1] + y - box[1];
            if (tx < 0 || ty < 0 || tx >= wide || ty >= high) continue;
            int cx = Math.clamp(x, box[0], box[2] - 1), cy = Math.clamp(y, box[1], box[3] - 1), i = ty * wide + tx;
            if (cx >= rig.wide || cy >= rig.high) continue;
            double u = cx + .5 - u0, v = cy + .5 - v0, a = Math.abs(det) < 1e-9 ? .5 : (u * bv - v * bu) / det, b = Math.abs(det) < 1e-9 ? .5 : (v * au - u * av) / det;
            for (int c = 0; c < 3; c++) r[c] = p[o + c] + (p[o + 3 + c] - p[o + c]) * a + (p[o + 9 + c] - p[o + c]) * b;
            from[i] = cy * rig.wide + cx;
            keep[i] = kept;
            noise[i] = (float) (.65 * noise(r, rig.freq, 3) + .35 * noise(r, rig.freq * 2.9, 0));
            if (wear != null) {
                int gone = wear[cy][cx] >> (left ? 8 : 16) & 255;
                if (gone < 251) torn[i] = gone / 255F;
            }
            for (double[] s : rig.scars) {
                double[] line = {s[4] - s[0], s[5] - s[1], s[6] - s[2]}, off = {r[0] - s[0], r[1] - s[1], r[2] - s[2]};
                double along = clamp(dot(off, line) / dot(line, line), 0, 1);
                if (length(sub(off, scale(line, along))) < rig.scarWide * (1 - .6 * Math.abs(along * 2 - 1))) scarred[i] = Math.min(scarred[i], (float) s[3]);
            }
        }
    }

    private static double noise(double[] p, double freq, double off) {
        double x = p[0] * freq + off, y = p[1] * freq + off, z = p[2] * freq + off, X = Math.floor(x), Y = Math.floor(y), Z = Math.floor(z), a = x - X, b = y - Y, c = z - Z;
        a = a * a * (3 - 2 * a);
        b = b * b * (3 - 2 * b);
        c = c * c * (3 - 2 * c);
        return lerp(lerp(lerp(hash(X, Y, Z), hash(X + 1, Y, Z), a), lerp(hash(X, Y + 1, Z), hash(X + 1, Y + 1, Z), a), b),
                lerp(lerp(hash(X, Y, Z + 1), hash(X + 1, Y, Z + 1), a), lerp(hash(X, Y + 1, Z + 1), hash(X + 1, Y + 1, Z + 1), a), b), c);
    }
    private static double hash(double x, double y, double z) {
        double h = Math.sin(x * 12.9898 + y * 78.233 + z * 37.719) * 43758.5453;
        return h - Math.floor(h);
    }
}
