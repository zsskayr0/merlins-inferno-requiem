package dev.zsskayr.merlins_inferno.client.wyvern;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import java.io.Reader;
import java.util.Arrays;
import java.util.Base64;

/**
 * What one body wears: the two saddles of its kind and its load, cut once for each age from Adult on, since a saddle is as large on
 * any of them. What lies on the hide goes with it, as the adult's body has it; what stands on that is told in blocks from a place on
 * the back. It is made by the docs' equipment/v04/source/to_mod.py.
 */
public final class WyvernGear {
    private static final double HIDE = 200, FIRM = 16000;
    private static final int LIES = 255;
    private static final double[] DAYS = Arrays.stream(WyvernAge.Stage.values()).mapToDouble(s -> s.fromDay).filter(d -> d >= WyvernAge.ADULT).toArray();

    /**
     * Where one sits: a place on a bone, how the saddle is turned there (3x3, by rows: right, up, to the tail), and in blocks along it
     * the rider's hips and hands, the way a leg goes, the right one, and how far they lean forward, in degrees.
     */
    public record Seat(int bone, double[] at, double[] turn, double[] hip, double[] hand, double[] leg, double lean) {}
    private record Cut(double[] points, int[] owner, int[] anchor, double[][] anchors, Seat[][] seats) {}

    /** By name: the saddle for one, the great one, and the load as it grows. */
    private final java.util.List<String> parts;
    private final int[] part;
    private final float[] uvs;
    private final boolean[] lamp;
    private final Cut[] cuts;

    public WyvernGear(Reader reader, WyvernModel body) {
        JsonObject json = new Gson().fromJson(reader, JsonObject.class);
        parts = json.getAsJsonArray("parts").asList().stream().map(e -> e.getAsString()).toList();
        part = bytes(json, "part");
        int n = part.length;
        var raw = raw(json, "uvs").asFloatBuffer();
        uvs = new float[n * 8];
        raw.get(uvs);
        lamp = new boolean[n];
        for (var e : json.getAsJsonArray("lamp")) lamp[e.getAsInt()] = true;
        JsonArray ages = json.getAsJsonArray("ages");
        if (ages.size() != DAYS.length) throw new IllegalArgumentException("one for each age from Adult on");
        cuts = new Cut[DAYS.length];
        for (int c = 0; c < cuts.length; c++) {
            JsonObject a = ages.get(c).getAsJsonObject();
            int[] anchor = bytes(a, "anchor");
            var shorts = raw(a, "points").asShortBuffer();
            double[] points = new double[n * 12];
            for (int i = 0; i < points.length; i++) points[i] = shorts.get(i) / (anchor[i / 12] == LIES ? HIDE : FIRM);
            JsonArray places = a.getAsJsonArray("anchors"), seats = a.getAsJsonArray("seats");
            double[][] anchors = new double[places.size()][];
            for (int i = 0; i < anchors.length; i++) anchors[i] = numbers(places.get(i).getAsJsonArray());
            Seat[][] all = new Seat[2][];
            for (int s = 0; s < 2; s++) {
                JsonArray list = seats.get(s).getAsJsonArray();
                all[s] = new Seat[list.size()];
                for (int i = 0; i < all[s].length; i++) {
                    JsonObject o = list.get(i).getAsJsonObject();
                    all[s][i] = new Seat(body.bone(o.get("bone").getAsString()), numbers(o.getAsJsonArray("at")), numbers(o.getAsJsonArray("turn")), numbers(o.getAsJsonArray("hip")),
                            numbers(o.getAsJsonArray("hand")), numbers(o.getAsJsonArray("leg")), o.get("lean").getAsDouble());
                }
            }
            cuts[c] = new Cut(points, bytes(a, "owner"), anchor, anchors, all);
        }
    }
    private static java.nio.ByteBuffer raw(JsonObject json, String key) {
        return java.nio.ByteBuffer.wrap(Base64.getDecoder().decode(json.get(key).getAsString())).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    }
    private static int[] bytes(JsonObject json, String key) {
        byte[] raw = raw(json, key).array();
        int[] out = new int[raw.length];
        for (int i = 0; i < out.length; i++) out[i] = raw[i] & 255;
        return out;
    }
    private static double[] numbers(JsonArray a) {
        double[] o = new double[a.size()];
        for (int i = 0; i < o.length; i++) o[i] = a.get(i).getAsDouble();
        return o;
    }

    /** What is on it, on a body of one age and one size: ready to be hung on its bones like the body itself. */
    public static final class Worn {
        final WyvernModel model;
        final double scale;
        final boolean great, packed;
        /** As the model's own points are; between two ages it is both cuts, the second of them by {@code share}. */
        final float[] points, next, uvs;
        final int[] owner, nextOwner;
        final boolean[] lamp;
        final float share;
        public final Seat[] seats;

        private Worn(WyvernGear gear, WyvernModel model, double days, double scale, boolean great, boolean packed) {
            this.model = model;
            this.scale = scale;
            this.great = great;
            this.packed = packed;
            int load = packed ? WyvernAge.packs(days) : 0, c = 0;
            while (c < DAYS.length - 2 && days >= DAYS[c + 1]) c++;
            share = (float) Math.clamp((WyvernAge.along(days) - WyvernAge.along(DAYS[c])) / (WyvernAge.along(DAYS[c + 1]) - WyvernAge.along(DAYS[c])), 0, 1);
            int[] which = java.util.stream.IntStream.range(0, gear.part.length).filter(q -> {
                String name = gear.parts.get(gear.part[q]);
                return name.equals(great ? "great" : "saddle") || name.startsWith("cargo") && name.charAt(5) - '0' <= load;
            }).toArray();
            Cut a = gear.cuts[c], b = gear.cuts[c + 1];
            points = new float[which.length * 12];
            next = new float[points.length];
            uvs = new float[which.length * 8];
            owner = new int[which.length];
            nextOwner = new int[which.length];
            lamp = new boolean[which.length];
            for (int i = 0; i < which.length; i++) {
                int q = which[i];
                owner[i] = lay(a, q, points, i);
                nextOwner[i] = lay(b, q, next, i);
                lamp[i] = gear.lamp[q];
                System.arraycopy(gear.uvs, q * 8, uvs, i * 8, 8);
            }
            Seat[] from = a.seats[great ? 1 : 0], to = b.seats[great ? 1 : 0];
            seats = new Seat[from.length];
            for (int i = 0; i < seats.length; i++) seats[i] = between(from[i], to[i]);
        }
        private int lay(Cut cut, int q, float[] out, int i) {
            int bone = cut.owner[q];
            double[] base = cut.anchor[q] == LIES ? null : model.grown(bone, cut.anchors[cut.anchor[q]]);
            for (int v = 0; v < 4; v++) {
                int at = q * 12 + v * 3, o = i * 12 + v * 3;
                double x = cut.points[at], y = cut.points[at + 1], z = cut.points[at + 2], k = 16 / scale;
                double[] p = base == null ? model.grown(bone, x, y, z) : new double[]{base[0] + x * k, base[1] + y * k, base[2] + z * k};
                for (int c = 0; c < 3; c++) out[o + c] = (float) p[c];
            }
            return bone;
        }
        private Seat between(Seat a, Seat b) {
            double[] one = model.grown(a.bone, a.at), two = model.grown(b.bone, b.at), p = WyvernModel.toQ(a.turn), q = WyvernModel.toQ(b.turn);
            double[] turn = mix(p, q), leg = mix(a.leg, b.leg);
            return new Seat(a.bone, mix(one, two), WyvernModel.fromQ(unit(turn)), a.hip, a.hand, unit(leg), a.lean);
        }
        private double[] mix(double[] a, double[] b) {
            double[] o = new double[a.length];
            for (int i = 0; i < o.length; i++) o[i] = a[i] + (b[i] - a[i]) * share;
            return o;
        }
        private static double[] unit(double[] v) {
            double l = 0;
            for (double x : v) l += x * x;
            l = Math.sqrt(l);
            for (int i = 0; i < v.length; i++) v[i] /= l;
            return v;
        }
        boolean still(WyvernModel model, double scale, boolean great, boolean packed) {
            return this.model == model && this.great == great && this.packed == packed && Math.abs(this.scale / scale - 1) < .004;
        }
    }
    public Worn on(WyvernModel model, double days, double scale, boolean great, boolean packed) { return new Worn(this, model, days, scale, great, packed); }
}
