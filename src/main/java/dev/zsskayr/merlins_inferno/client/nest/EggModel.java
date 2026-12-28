package dev.zsskayr.merlins_inferno.client.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernPaint;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggData;
import dev.zsskayr.merlins_inferno.nest.EggShape;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * A wyvern's egg: the three boxes of its shape clad in scales that overlap and point down, and flat plates fitted over the
 * steps and the crown. The scales are the same for every egg of a kind; the colours are painted for each, one region of the
 * wyvern inside to a scale. After the drawing in merlins_inferno_docs/docs/wyvern/egg/v06/source/scales.py.
 */
final class EggModel {
    /** Texels of one scale's place on the texture; its last column is the colour of its edges. */
    private static final int WIDE = 8, TALL = 6, ACROSS = 128 / WIDE;
    private static final double LIFT = .75, THICK = .55, STAND = .95;
    private static final double[][][] SIDES = {{{0, 0, 1}, {1, 0, 0}}, {{1, 0, 0}, {0, 0, -1}}, {{0, 0, -1}, {-1, 0, 0}}, {{-1, 0, 0}, {0, 0, 1}}};
    private static final Map<WyvernSpecies, EggModel> KNOWN = new EnumMap<>(WyvernSpecies.class);

    /** What is painted on one scale: where it is on the egg, how many rows and columns, and how light it is; flat ones are the crown's. */
    private record Scale(double turn, double up, int rows, int columns, double tone, boolean flat) {}

    private final int[][] boxes;
    private final double high;
    private final List<Scale> scales = new ArrayList<>();
    /** Eight numbers to a corner: place, texel and normal. */
    private final List<float[]> corners = new ArrayList<>();
    /** The scale each face belongs to; 0 the shell under them. */
    private final List<Integer> owners = new ArrayList<>();
    private int laid;
    private final float[] mesh;
    private final int height;

    static synchronized EggModel of(WyvernSpecies species) { return KNOWN.computeIfAbsent(species, EggModel::new); }

    static void render(WyvernSpecies species, EggData data, PoseStack pose, MultiBufferSource buffers, int light) {
        EggModel model = of(species);
        VertexConsumer to = buffers.getBuffer(RenderType.entityCutout(model.skin(species, data)));
        PoseStack.Pose at = pose.last();
        float[] m = model.mesh;
        for (int i = 0; i < m.length; i += 8) to.addVertex(at, m[i], m[i + 1], m[i + 2]).setColor(-1).setUv(m[i + 3], m[i + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, m[i + 5], m[i + 6], m[i + 7]);
    }
    ResourceLocation skin(WyvernSpecies species, EggData data) {
        WyvernCoat coat = data.colours(species);
        return WyvernPaint.painted("egg/" + species.id() + "/" + coat.look() + "/" + Integer.toHexString(data.seed()), () -> paint(coat, data.seed()));
    }

    private EggModel(WyvernSpecies species) {
        boxes = EggShape.BOXES.get(species);
        high = boxes[2][1];
        scales.add(new Scale(0, .5, 1, 1, -1.5, true)); // the shell under them, in the first place on the texture
        double wide = boxes[0][2];
        for (int[] b : boxes) shell(b[2] / 2.0 - .05, b[0], b[1]);
        int[] w = boxes[0], m = boxes[1], c = boxes[2];
        int[][] layers = {{c[0], m[0], c[2]}, {m[0], w[0], m[2]}, {w[0], w[1], w[2]}, {w[1], m[1], m[2]}, {m[1], c[1], c[2]}};
        int n = 0;
        for (int l = 0; l < layers.length; l++) {
            double span = layers[l][2], from = layers[l][0], tall = layers[l][1] - from;
            int rows = Math.max(1, (int) Math.round(tall / 2.6)), columns = span == 6 ? 2 : (int) Math.round(span == 14 ? 4 : Math.floor(span / 4));
            double pitch = tall / rows, each = span / columns;
            for (int k = 0; k < rows; k++) {
                n++;
                boolean first = k == 0 && l == 0;
                double low = from + k * pitch - (first ? 0 : LIFT), length = pitch + 1.1 - (first ? LIFT : 0), root = low + length;
                // those that end under the plates of a step have no point, or a sliver of it would show there
                boolean pointed = k > 0 || l < 3;
                for (double[][] side : SIDES) {
                    int count = n % 2 == 1 ? columns : columns + 1;
                    for (int i = 0; i < count; i++) {
                        boolean half = n % 2 == 0 && (i == 0 || i == columns);
                        double x = n % 2 == 1 ? -span / 2 + i * each : i == 0 ? -span / 2 : -span / 2 + each / 2 + (i - 1) * each, width = half ? each / 2 : each;
                        if (i == 0) {
                            x -= .6;
                            width += .6;
                        }
                        if (i == count - 1) width += .6;
                        double[] at = add(add(times(side[0], span / 2 - .35), times(side[1], x + width / 2)), new double[]{0, root, 0});
                        plate(at, side[1], side[0], width * .97, length, Math.atan2(at[0], at[2]), Math.min(1, (root - length / 2) / high), pointed);
                    }
                }
            }
        }
        flat(w[2] / 2.0 + .3, m[2] / 2.0 - .6, w[1] - .1, .35, 2, -.5);
        flat(m[2] / 2.0 + .3, c[2] / 2.0 - .6, m[1] - .1, .35, 2, -.3);
        double half = c[2] / 2.0, inner = Math.max(1.4, half * .42);
        flat(half + .35, inner - .4, high - .1, .5, half > 3 ? 2 : 1, 0);
        flat(inner + .45, 0, high + .4, .5, 1, .35);
        height = Math.max(32, (int) Math.ceil(scales.size() / (double) ACROSS) * TALL);
        // the points stand out, so the whole is drawn in to the size of its shape
        double in = wide / (wide + 2 * STAND) / 16, down = high / (high + .9) / 16;
        mesh = new float[corners.size() * 8];
        for (int i = 0; i < corners.size(); i++) {
            float[] v = corners.get(i);
            float[] scaled = {(float) (v[0] * in), (float) (v[1] * down), (float) (v[2] * in), v[3] / 128, v[4] / height, v[5], v[6], v[7]};
            System.arraycopy(scaled, 0, mesh, i * 8, 8);
        }
        corners.clear();
        pieces = pieces();
    }

    // ---- scale by scale, for when it opens

    /** A scale, or a side of the shell under them: its faces, by their first corner, and where it lies. {@code out} is away from the egg, {@code across} along its side. */
    record Piece(int no, int[] faces, boolean shell, boolean flat, double[] middle, double turn, double far, double[] out, double[] across, double low, double up) {}
    private final List<Piece> pieces;
    List<Piece> pieces() {
        if (pieces != null) return pieces;
        Map<Integer, List<Integer>> of = new java.util.LinkedHashMap<>();
        double top = 0;
        for (int q = 0; q < owners.size(); q++) {
            int key = owners.get(q) == 0 ? -1 - q * 4 : owners.get(q); // the shell's faces each by themselves
            of.computeIfAbsent(key, k -> new ArrayList<>()).add(q * 4);
            for (int j = 0; j < 4; j++) top = Math.max(top, mesh[(q * 4 + j) * 8 + 1]);
        }
        List<Piece> all = new ArrayList<>();
        for (var one : of.entrySet()) {
            double[] c = new double[3];
            double low = 9, tall = -9, n = one.getValue().size() * 4;
            for (int q : one.getValue()) for (int i = q * 8; i < q * 8 + 32; i += 8) {
                low = Math.min(low, mesh[i + 1]);
                tall = Math.max(tall, mesh[i + 1]);
                for (int k = 0; k < 3; k++) c[k] += mesh[i + k] / n;
            }
            boolean shell = one.getKey() < 0;
            double turn = shell && Math.abs(mesh[one.getValue().getFirst() * 8 + 6]) > .5 ? 0 : Math.atan2(c[0], c[2]), side = Math.round(turn / (Math.PI / 2)) * Math.PI / 2;
            all.add(new Piece(Math.abs(one.getKey()), one.getValue().stream().mapToInt(i -> i).toArray(), shell, !shell && tall - low < .06, c, turn, Math.hypot(c[0], c[2]),
                    new double[]{Math.sin(side), 0, Math.cos(side)}, new double[]{Math.cos(side), 0, -Math.sin(side)}, low, c[1] / top));
        }
        return all;
    }

    // ---- the shape

    private void shell(double a, double y0, double y1) {
        for (double[][] s : SIDES) {
            double[] o = add(times(s[0], a), times(s[1], -a)), p = add(times(s[0], a), times(s[1], a));
            quad(new double[][]{{o[0], y0, o[2]}, {p[0], y0, p[2]}, {p[0], y1, p[2]}, {o[0], y1, o[2]}}, s[0], edge(0));
        }
        quad(new double[][]{{-a, y0, -a}, {a, y0, -a}, {a, y0, a}, {-a, y0, a}}, new double[]{0, -1, 0}, edge(0));
        quad(new double[][]{{-a, y1, -a}, {a, y1, -a}, {a, y1, a}, {-a, y1, a}}, new double[]{0, 1, 0}, edge(0));
    }
    /** One scale hanging from the middle of its root: x across it and out of the egg; it stands off at its point. */
    private void plate(double[] root, double[] x, double[] out, double width, double length, double turn, double up, boolean pointed) {
        int no = scales.size(), rows = Math.clamp((int) Math.round(length), 2, TALL);
        scales.add(new Scale(turn, up, rows, 4, 0, false));
        laid = no;
        double[] along = add(new double[]{0, -length, 0}, times(out, LIFT));
        double far = Math.sqrt(dot(along, along)), narrow = far * (rows - 1) / rows;
        along = times(along, 1 / far);
        double[] face = cross(x, along);
        if (dot(face, out) < 0) face = times(face, -1);
        double u = no % ACROSS * WIDE, v = no / ACROSS * TALL;
        if (!pointed) {
            slab(root, x, along, face, width / 2, 0, far, new double[]{u, v, u + 4, v + rows - 1}, no);
            return;
        }
        slab(root, x, along, face, width / 2, 0, narrow, new double[]{u, v, u + 4, v + rows - 1}, no);
        slab(root, x, along, face, width / 4, narrow, far, new double[]{u + 1, v + rows - 1, u + 3, v + rows}, no);
        for (int s = -1; s <= 1; s += 2) step(root, x, along, face, s < 0 ? -width / 2 : width / 4, s < 0 ? -width / 4 : width / 2, narrow, no);
        step(root, x, along, face, -width / 4, width / 4, far, no);
    }
    private void slab(double[] root, double[] x, double[] along, double[] face, double half, double from, double to, double[] on, int no) {
        double[][] p = {at(root, x, along, face, -half, from, THICK), at(root, x, along, face, half, from, THICK), at(root, x, along, face, half, to, THICK), at(root, x, along, face, -half, to, THICK)};
        quad(p, face, new double[]{on[0], on[1], on[2], on[1], on[2], on[3], on[0], on[3]});
        for (int s = -1; s <= 1; s += 2) quad(new double[][]{at(root, x, along, face, s * half, from, 0), at(root, x, along, face, s * half, from, THICK), at(root, x, along, face, s * half, to, THICK), at(root, x, along, face, s * half, to, 0)}, times(x, s), edge(no));
    }
    private void step(double[] root, double[] x, double[] along, double[] face, double from, double to, double far, int no) {
        quad(new double[][]{at(root, x, along, face, from, far, 0), at(root, x, along, face, to, far, 0), at(root, x, along, face, to, far, THICK), at(root, x, along, face, from, far, THICK)}, along, edge(no));
    }
    private static double[] at(double[] root, double[] x, double[] along, double[] face, double across, double down, double off) {
        return add(add(add(root, times(x, across)), times(along, down)), times(face, off));
    }
    /** Plates laid flat round a square hole, pinwheel fashion, so that none lies over another. */
    private void flat(double out, double in, double y, double thick, int columns, double tone) {
        double deep = out - in, wide = in > 0 ? 2 * out - deep : out;
        int rows = Math.clamp((int) Math.round(deep / 1.1), 2, TALL);
        for (double[][] side : SIDES) for (int c = 0; c < columns; c++) {
            double a = -out + wide * c / columns, b = -out + wide * (c + 1) / columns;
            double[] n = side[0], x = side[1], mid = add(times(n, out - deep / 2), times(x, (a + b) / 2));
            int no = scales.size(), across = Math.clamp((int) Math.round((b - a) / 1.1), 2, WIDE - 1);
            scales.add(new Scale(Math.atan2(mid[0], mid[2]), Math.min(1, y / high), rows, across, tone, true));
            laid = no;
            double u = no % ACROSS * WIDE, v = no / ACROSS * TALL, gap = .06;
            double[][] p = {add(times(n, in), times(x, a + gap)), add(times(n, in), times(x, b - gap)), add(times(n, out), times(x, b - gap)), add(times(n, out), times(x, a + gap))};
            for (double[] one : p) one[1] = y + thick;
            quad(p, new double[]{0, 1, 0}, new double[]{u, v, u + across, v, u + across, v + rows, u, v + rows});
            double[][] e = {add(times(n, out), times(x, a)), add(times(n, out), times(x, b)), add(times(n, out), times(x, b)), add(times(n, out), times(x, a))};
            e[0][1] = e[1][1] = y - .2;
            e[2][1] = e[3][1] = y + thick;
            quad(e, n, edge(no));
        }
    }
    private static double[] edge(int no) {
        double u = no % ACROSS * WIDE + WIDE - .5, v = no / ACROSS * TALL + .5;
        return new double[]{u, v, u, v, u, v, u, v};
    }
    /** Its corners always go round the way it faces, or a shader pack draws it dark. */
    private void quad(double[][] p, double[] normal, double[] uv) {
        boolean back = dot(cross(add(p[1], times(p[0], -1)), add(p[3], times(p[0], -1))), normal) < 0;
        owners.add(laid);
        for (int i = 0; i < 4; i++) {
            int j = back ? 3 - i : i;
            corners.add(new float[]{(float) p[j][0], (float) p[j][1], (float) p[j][2], (float) uv[j * 2], (float) uv[j * 2 + 1], (float) normal[0], (float) normal[1], (float) normal[2]});
        }
    }
    private static double[] add(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    private static double[] times(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }

    // ---- the colours

    /** ARGB by row. */
    int[][] paint(WyvernCoat coat, int seed) {
        Random all = new Random(seed);
        double[] p = new double[8];
        for (int i = 0; i < 8; i++) p[i] = all.nextDouble() * 2 * Math.PI;
        int waves = 2 + all.nextInt(2);
        double tilt = (.7 + .7 * all.nextDouble()) * (all.nextBoolean() ? 1 : -1);
        double[][][] tones = new double[Part.values().length][][];
        for (Part part : WyvernCoat.parts(coat.species)) tones[part.ordinal()] = tones(coat.shown(part).colour(part));
        double[] eyes = rgb(coat.shown(Part.EYES).colour(Part.EYES));
        int[][] out = new int[height][128];
        for (int no = 0; no < scales.size(); no++) {
            Scale s = scales.get(no);
            Random r = new Random(seed * 31L + no * 7919L);
            double[][] tab = table(tones, s, p, waves, tilt, r.nextDouble() * .32 - .16);
            double jitter = r.nextDouble() * .6 - .3, worn = r.nextDouble();
            boolean lit = !s.flat && Math.sin(2 * s.turn + 3 * s.up + p[7]) > .72 && s.up > .25;
            int u = no % ACROSS * WIDE, v = no / ACROSS * TALL;
            for (int y = 0; y < s.rows; y++) for (int x = 0; x < s.columns; x++) {
                double g = s.rows == 1 ? 0 : y / (double) (s.rows - 1), f = s.flat ? 2.5 + 2.2 * g + jitter + s.tone + (x < s.columns / 2 ? .2 : -.25)
                        : 2 + 3 * Math.pow(g, 1.2) + jitter + .7 * (s.up - .45) + (y == s.rows - 1 ? 0 : x < 2 ? .35 : -.3);
                double[] c = pick(tab, f);
                if (!s.flat && y == s.rows - 1) c = lit ? mix(c, eyes, .7) : worn < .28 ? mix(c, pick(tones[Part.HORN.ordinal()], 4.3), .6) : c;
                out[v + y][u + x] = argb(c);
            }
            double[] edge = no == 0 ? mix(tones[Part.BODY.ordinal()][0], new double[3], .25) : pick(tab, s.flat ? 3 + jitter + s.tone : 3.6 + jitter);
            for (int y = 0; y < TALL; y++) out[v + y][u + WIDE - 1] = argb(edge);
        }
        return out;
    }
    /** Whose colour a scale has: the belly's low down, a Tempest's tail on top, the marks in a band round it, the wings in patches. */
    private static double[][] table(double[][][] tones, Scale s, double[] p, int waves, double tilt, double j) {
        double t = s.turn, y = s.up;
        double wave = .5 * Math.sin(waves * t + tilt * 4 * y + p[0]) + .3 * Math.sin(t - 7 * y + p[1]) + .3 * Math.sin(3 * t + 5 * y + p[2]) + j;
        double[][] body = tones[Part.BODY.ordinal()], wings = tones[Part.MEMBRANE.ordinal()], tail = tones[Part.TAIL.ordinal()];
        if (tail != null && y > .8 + j * .3) return tail;
        if (y < .2 + .06 * Math.sin(2 * t + p[5]) + j * .3) return tones[Part.BELLY.ordinal()];
        if (Math.abs(Math.sin(t + tilt * 3.2 * y + p[3])) < .17 + j * .2) return tones[Part.MARKS.ordinal()];
        if (wave > .42) return wings;
        if (wave <= .24) return body;
        double[][] between = new double[8][];
        for (int i = 0; i < 8; i++) between[i] = mix(wings[i], body[i], .5);
        return between;
    }
    private static final double[] STEPS = {.40, .55, .72, .90, 1.08, 1.29, 1.52, 1.76}, LIGHT = {255, 240, 210}, WARM = {14, 13, 11}, COOL = {1, 1, 5};
    /** Eight tones of a colour: cool and dull in the dark, warm and worn in the light. */
    private static double[][] tones(int colour) {
        double[] c = rgb(colour);
        double mean = (c[0] + c[1] + c[2]) / 3;
        double[][] out = new double[8][3];
        for (int i = 0; i < 8; i++) for (int k = 0; k < 3; k++) {
            double f = STEPS[i], t = (c[k] * .88 + mean * .12) * f;
            t = f < 1 ? t * (.97 + .03 * f) + COOL[k] * (1 - f) : t + (LIGHT[k] - t) * (f - 1) * .16 + WARM[k] * (f - 1);
            out[i][k] = Math.clamp(t, 0, 250);
        }
        return out;
    }
    private static double[] pick(double[][] table, double f) { return table[(int) Math.clamp(Math.round(f), 0, 7)]; }
    private static double[] mix(double[] a, double[] b, double much) {
        return new double[]{a[0] + (b[0] - a[0]) * much, a[1] + (b[1] - a[1]) * much, a[2] + (b[2] - a[2]) * much};
    }
    private static double[] rgb(int c) { return new double[]{c >> 16 & 255, c >> 8 & 255, c & 255}; }
    private static int argb(double[] c) { return 0xff000000 | (int) (c[0] + .5) << 16 | (int) (c[1] + .5) << 8 | (int) (c[2] + .5); }

    float[] mesh() { return mesh; }
    int scales() { return scales.size(); }
}
