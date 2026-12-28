package dev.zsskayr.merlins_inferno.client.wyvern;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which faces of a body are drawn: those that look towards the eye, and far away only the ones its picture there is made of. The few that are
 * seen from behind as well, as petals are, and the ones for far away were worked out for each body beforehand, by
 * merlins_inferno_docs/docs/wyvern/drawing/v01/source/lists.py.
 */
final class WyvernSeen {
    /** So few pixels to a block and it is far away: 96 blocks off, in a window 1080 high. */
    static final double FAR = 8;
    /** So near, in blocks for one of size 1, the eye may be inside of it, and all of it is drawn. */
    static final double NEAR = 6;
    /** The eye may be this far, in blocks, from where the view begins: it bobs with every step. */
    private static final double BOBS = .2;

    /** By face: seen from both sides, and part of the body far away. */
    record Lists(boolean[] both, boolean[] far) {}
    private record Read(int faces, int[] both, int[] far) {}
    private static final Map<String, Optional<Lists>> ALL = new ConcurrentHashMap<>();
    private WyvernSeen() {}

    /** The lists of a body that has so many faces; null when there are none, or they were chosen for another: then all of it is drawn. */
    static Lists of(String body, int count) {
        Lists lists = ALL.computeIfAbsent(body, WyvernSeen::read).orElse(null);
        return lists == null || lists.both.length != count ? null : lists;
    }
    private static Optional<Lists> read(String body) {
        try (var in = WyvernSeen.class.getResourceAsStream("/assets/merlins_inferno/seen/" + body + ".json")) {
            if (in == null) return Optional.empty();
            Read r = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Read.class);
            return Optional.of(new Lists(marked(r.faces, r.both), marked(r.faces, r.far)));
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("What is seen of the {} cannot be read: it is drawn whole", body, e);
            return Optional.empty();
        }
    }
    private static boolean[] marked(int count, int[] some) {
        boolean[] out = new boolean[count];
        for (int q : some) out[q] = true;
        return out;
    }

    /**
     * Marks in {@code here} what is drawn of a body whose bones the view has at {@code placed}, by rows, and lists it in {@code kept}; how many
     * those are. {@code size}: how large it is, 1 being as it was drawn.
     */
    static int choose(WyvernModel model, Lists lists, boolean far, float[][] placed, double size, boolean[] here, int[] kept) {
        double[] eyes = new double[placed.length * 3];
        for (int b = 0; b < model.names.length; b++) eye(placed[b], eyes, b * 3);
        float[] planes = model.planes();
        double slack = -BOBS * 16 / size;
        int many = 0;
        for (int q = 0; q < model.owner.length; q++) {
            boolean seen = !far || lists.far[q];
            if (seen && !model.thin[q] && !lists.both[q]) {
                int e = model.owner[q] * 3, p = q * 4;
                // not less than, so that a bone that has shrunk to nothing, whose eye is nowhere, is kept
                seen = !(planes[p] * eyes[e] + planes[p + 1] * eyes[e + 1] + planes[p + 2] * eyes[e + 2] - planes[p + 3] < slack);
            }
            here[q] = seen;
            if (seen) kept[many++] = q;
        }
        return many;
    }
    /** Where the eye is for a bone, in the model's units: what the view has at nought. */
    private static void eye(float[] m, double[] out, int o) {
        double a = m[0], b = m[1], c = m[2], d = m[4], e = m[5], f = m[6], g = m[8], h = m[9], i = m[10], x = -m[3], y = -m[7], z = -m[11];
        double ei = e * i - f * h, fg = f * g - d * i, dh = d * h - e * g, det = a * ei + b * fg + c * dh;
        out[o] = (ei * x + (c * h - b * i) * y + (b * f - c * e) * z) / det;
        out[o + 1] = (fg * x + (a * i - c * g) * y + (c * d - a * f) * z) / det;
        out[o + 2] = (dh * x + (b * g - a * h) * y + (a * e - b * d) * z) / det;
    }
}
