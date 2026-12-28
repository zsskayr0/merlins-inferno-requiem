package dev.zsskayr.merlins_inferno.client.ages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An animal as its ages see it: the rig of the model the mod has, which part of it grows out of what, and how much of
 * everything there is at each age. Written by merlins_inferno_docs/docs/mount_ages/v01/to_mod.py. Lengths are the
 * model's, 16 to a block, in the space GeckoLib draws in; it faces -z.
 */
final class AgeRig {
    /** What a cube is, when it does not simply grow with its bone. */
    record Cube(int bone, double[] mid, double[][] axes, String kind, double[] root, int along, boolean stiff, boolean keep, boolean eye) {}
    record Foot(int up, int low, int end, int[] all) {}

    final int count, wide, high;
    final String[] names;
    final int[] parent;
    final int[][] kids;
    final double[][] pivot, dir;
    final Cube[] cubes;
    /** Every face: which cube's, which side of it, and its four corners in the model and on the texture. */
    final int[] cube;
    final String sides;
    final double[] points;
    final float[] uvs;
    /** The corners of each bone, once each. */
    final int[][] of;
    final Foot[] feet;
    final int[] trunk, tail, head, neck;
    final int body, root, skull;
    final double lies, free, near, grown, length;
    final double freq, scarWide;
    /** It has hair, not a bare hide. */
    final boolean hair;
    final double[] born, scar;
    /** Two ends of a slash and how worn it is when it comes: seven numbers each. */
    final double[][] scars;

    private final double per;
    private final double[] days, clock, apart, female;
    private final String[] keys;
    private final double[][] values, slopes;
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<Long, Integer> faces = new HashMap<>();

    static AgeRig read(String species) {
        try (InputStream in = AgeRig.class.getResourceAsStream("/assets/merlins_inferno/ages/" + species + ".json")) {
            if (in == null) throw new IOException("not there");
            return new AgeRig(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(), species.equals("hyde"));
        } catch (IOException e) {
            throw new IllegalStateException("The ages of the " + species + " cannot be read", e);
        }
    }

    private AgeRig(JsonObject o, boolean hair) {
        this.hair = hair;
        wide = o.getAsJsonArray("size").get(0).getAsInt();
        high = o.getAsJsonArray("size").get(1).getAsInt();
        JsonArray bones = o.getAsJsonArray("bones");
        count = bones.size();
        names = new String[count];
        parent = new int[count];
        pivot = new double[count][];
        dir = new double[count][];
        for (int i = 0; i < count; i++) {
            JsonObject b = bones.get(i).getAsJsonObject();
            names[i] = b.get("name").getAsString();
            parent[i] = b.get("parent").getAsInt();
            pivot[i] = doubles(b.get("pivot"));
            dir[i] = doubles(b.get("dir"));
            index.put(names[i], i);
        }
        kids = new int[count][];
        for (int i = 0; i < count; i++) { int p = i; kids[i] = java.util.stream.IntStream.range(0, count).filter(j -> parent[j] == p).toArray(); }
        cubes = o.getAsJsonArray("cubes").asList().stream().map(e -> cube(e.getAsJsonObject())).toArray(Cube[]::new);
        cube = ints(o.get("cube"));
        sides = o.get("sides").getAsString();
        float[] p = floats(o.get("points").getAsString());
        points = new double[p.length];
        for (int i = 0; i < p.length; i++) points[i] = p[i];
        uvs = floats(o.get("uvs").getAsString());
        for (int q = 0; q < cube.length; q++) faces.put(face(cube[q], sides.charAt(q)), q);
        of = corners();
        body = bone("body");
        root = bone("root");
        skull = bone("head");
        feet = o.getAsJsonArray("feet").asList().stream().map(e -> foot(ints(e))).toArray(Foot[]::new);
        trunk = ints(o.get("trunk"));
        tail = ints(o.get("tail"));
        head = ints(o.get("head"));
        neck = ints(o.get("neck"));
        lies = o.get("lies").getAsDouble();
        free = o.get("free").getAsDouble();
        near = o.get("near").getAsDouble();
        grown = o.get("grown").getAsDouble();
        freq = o.get("freq").getAsDouble();
        born = doubles(o.get("born"));
        scar = doubles(o.get("scar"));
        scarWide = o.get("scarWide").getAsDouble();
        scars = o.getAsJsonArray("scars").asList().stream().map(AgeRig::doubles).toArray(double[][]::new);
        per = o.get("per").getAsDouble();
        days = doubles(o.get("days"));
        clock = Arrays.stream(days).map(this::clock).toArray();
        apart = doubles(o.get("apart"));
        JsonObject curve = o.getAsJsonObject("curve"), hers = o.getAsJsonObject("female");
        keys = curve.keySet().toArray(String[]::new);
        values = new double[keys.length][];
        slopes = new double[keys.length][];
        female = new double[keys.length];
        for (int k = 0; k < keys.length; k++) {
            values[k] = doubles(curve.get(keys[k]));
            slopes[k] = slopes(values[k]);
            female[k] = hers.has(keys[k]) ? hers.get(keys[k]).getAsDouble() : 1;
        }
        length = span(points);
    }

    private static Cube cube(JsonObject o) {
        double[] a = doubles(o.get("axes"));
        return new Cube(o.get("bone").getAsInt(), doubles(o.get("mid")), new double[][]{Arrays.copyOfRange(a, 0, 3), Arrays.copyOfRange(a, 3, 6), Arrays.copyOfRange(a, 6, 9)},
                o.has("kind") ? o.get("kind").getAsString() : null, o.has("root") ? doubles(o.get("root")) : null, o.has("along") ? o.get("along").getAsInt() : 0,
                o.has("stiff"), o.has("keep"), o.has("eye"));
    }
    private Foot foot(int[] f) {
        int[] all = {f[2]};
        for (int i = 0; i < all.length; i++) {
            int[] more = kids[all[i]], next = Arrays.copyOf(all, all.length + more.length);
            System.arraycopy(more, 0, next, all.length, more.length);
            all = next;
        }
        return new Foot(f[0], f[1], f[2], all);
    }
    private int[][] corners() {
        int[][] all = new int[count][];
        for (int b = 0; b < count; b++) {
            Map<String, Integer> once = new LinkedHashMap<>();
            for (int q = 0; q < cube.length; q++) if (cubes[cube[q]].bone == b) for (int v = q * 12; v < q * 12 + 12; v += 3)
                once.putIfAbsent(cube[q] + ":" + Math.round(points[v] * 1000) + ":" + Math.round(points[v + 1] * 1000) + ":" + Math.round(points[v + 2] * 1000), v);
            all[b] = once.values().stream().mapToInt(i -> i).toArray();
        }
        return all;
    }

    int bone(String name) { return index.getOrDefault(name, -1); }
    private static long face(int cube, char side) { return (long) cube << 8 | side; }
    /** Which face of the rig this side of a cube is, or -1. */
    int face(int cube, String side) { return faces.getOrDefault(face(cube, side.charAt(0)), -1); }

    /** Snout to tail, laid out as it was modelled. */
    double span(double[] p) {
        double a = 1e9, b = -1e9;
        for (int[] some : new int[][]{head, tail}) for (int i : some) for (int v : of[i]) { a = Math.min(a, p[v + 2]); b = Math.max(b, p[v + 2]); }
        return b - a;
    }

    // ---- its clock and its curves

    /** Growing is fast and then slow: a day counts for less the older it is. */
    double clock(double day) { return Math.log(1 + Math.max(0, day) / per); }
    double day(double clock) { return per * (Math.exp(clock) - 1); }
    double oldest() { return days[days.length - 1]; }
    double[] days() { return days.clone(); }
    /** How far apart the two sexes are at an age, 0 at birth and 1 when grown. */
    double apart(double day) { return Turn.ease((clock(day) - clock(apart[0])) / (clock(apart[1]) - clock(apart[0]))); }

    private double[] slopes(double[] y) {
        double[] m = new double[y.length];
        for (int i = 1; i < y.length - 1; i++) {
            double a = (y[i] - y[i - 1]) / (clock[i] - clock[i - 1]), b = (y[i + 1] - y[i]) / (clock[i + 1] - clock[i]);
            m[i] = a * b <= 0 ? 0 : 2 * a * b / (a + b);
        }
        return m;
    }
    /** How much of everything there is at an age. */
    Map<String, Double> stage(double day, boolean female) {
        double x = clock(day), w = female ? apart(day) : 0;
        int i = 0;
        while (i < clock.length - 2 && x > clock[i + 1]) i++;
        double h = clock[i + 1] - clock[i], t = Turn.clamp((x - clock[i]) / h, 0, 1), a = t * t, u = (1 - t) * (1 - t);
        Map<String, Double> stage = new HashMap<>();
        for (int k = 0; k < keys.length; k++) {
            double[] y = values[k], m = slopes[k];
            double v = (1 + 2 * t) * u * y[i] + t * u * h * m[i] + a * (3 - 2 * t) * y[i + 1] + a * (t - 1) * h * m[i + 1];
            stage.put(keys[k], v * Turn.lerp(1, this.female[k], w));
        }
        return stage;
    }

    private static double[] doubles(JsonElement e) { return e.getAsJsonArray().asList().stream().mapToDouble(JsonElement::getAsDouble).toArray(); }
    private static int[] ints(JsonElement e) { return e.getAsJsonArray().asList().stream().mapToInt(JsonElement::getAsInt).toArray(); }
    private static float[] floats(String text) {
        ByteBuffer bytes = ByteBuffer.wrap(Base64.getDecoder().decode(text)).order(ByteOrder.LITTLE_ENDIAN);
        float[] f = new float[bytes.remaining() / 4];
        bytes.asFloatBuffer().get(f);
        return f;
    }
}
