package dev.zsskayr.merlins_inferno.entity.creature.scene;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a scene has to know of a body to find a place for it, in blocks at its own size. A server has no models: these measures were
 * taken from them at a few ages, and what is between two ages lies between their measures. A test sees to it that they still agree.
 */
public final class Figure {
    /** Blocks between two places of a print. */
    public static final double GRAIN = .7;

    /**
     * All of it in the model's units. {@code joints}: by move, then those of the neck, the head, the end of its snout, the pelvis and the tail. {@code sides}: see
     * {@link Side}; {@code hulls}: the outline of its body without its neck and its tail, in a few layers. {@code heads}: by move, how high its neck is and how far
     * it goes to a side, its chin and each of its cheeks. {@code rears}: how far its breast is ahead of its middle when it stands on its hind legs. What a breed has no use for is empty.
     */
    public record Measures(double[][] stance, double[] trunk, double headWide, double[] thick, double[] over, double[] wide, double leg, double rears, Map<String, double[][]> joints, Map<String, double[][]> prints,
            Map<String, Side> sides, Map<String, double[][]> hulls, Map<String, double[][]> heads) {}
    /**
     * How far a body goes to one side, by how far along it and how high: lengthwise in slices of {@link #ALONG} and up in {@link #UP}, in blocks.
     * It is that of one measured where it lies, or of one that is to lie next to it, turned and set back as that one will be.
     */
    public record Side(int[] keys, double[] far) {
        public static final double ALONG = .35, UP = .5;
    }
    public static final String FIRST = "lie", SECOND = "lie beside", THIRD = "idle beside";

    private static final Map<String, Map<String, Measures>> ALL = new ConcurrentHashMap<>();

    public final Breed breed;
    public final boolean female;
    public final double days, scale, length;
    /** Blocks to a unit of the model. */
    public final double k;
    private final Measures low, high, near;
    private final double share;
    private final int necks;
    private final Map<String, double[][]> prints = new HashMap<>();

    public Figure(Breed breed, boolean female, double days) {
        this.breed = breed;
        this.female = female;
        this.days = days;
        scale = breed.size(female, days);
        length = breed.length() * scale;
        k = scale / 16;
        int[] at = breed.days;
        int i = 0;
        while (i < at.length - 2 && days > at[i + 1]) i++;
        share = Vec.clamp((breed.clock(days) - breed.clock(at[i])) / (breed.clock(at[i + 1]) - breed.clock(at[i])), 0, 1);
        Map<String, Measures> all = ALL.computeIfAbsent(breed.figures, Figure::read);
        necks = breed.neck.length;
        low = all.get(key(breed, female, at[i]));
        high = all.get(key(breed, female, at[i + 1]));
        near = share < .5 ? low : high;
    }
    public static String key(Breed breed, boolean female, int days) { return breed.id() + (female ? "_female_" : "_male_") + days; }

    private double mix(double a, double b) { return (a + (b - a) * share) * k; }
    private double[] mix(double[] a, double[] b) { return Vec.scale(Vec.mix(a, b, share), k); }

    /** Where it has its feet and the hands of its wings, right before left. */
    public double[] stance(int i) { return mix(low.stance[i], high.stance[i]); }
    /** How far back from its middle its body, its chest and its pelvis turn. */
    double body() { return mix(low.trunk[0], high.trunk[0]); }
    double chest() { return mix(low.trunk[1], high.trunk[1]); }
    /** Where its belly begins and ends. */
    double fore() { return chest() - breed.inset(); }
    double aft() { return pelvis() + breed.inset(); }
    double pelvis() { return mix(low.trunk[2], high.trunk[2]); }
    double headWide() { return mix(low.headWide, high.headWide); }
    /** Half as wide as the first or the second joint of its neck is, or its chest. */
    double neck1() { return mix(low.thick[0], high.thick[0]); }
    double neck2() { return mix(low.thick[1], high.thick[1]); }
    double breast() { return mix(low.thick[2], high.thick[2]); }
    /** From a joint of its neck, from 1 on, to the top of it there. */
    double over(int neck) { return mix(low.over[neck - 1], high.over[neck - 1]); }
    /** Half as wide as it gets in a gait, wings and all. */
    double wide(String gait) {
        int i = gait.equals("run") ? 1 : 0;
        return mix(low.wide[i], high.wide[i]);
    }
    private double[] joint(String move, int i) { return mix(low.joints.get(move)[i], high.joints.get(move)[i]); }
    /** A joint of its neck, from 1 on, as a move begins. */
    double[] neck(String move, int i) { return joint(move, i - 1); }
    double[] head(String move) { return joint(move, necks); }
    double[] snout(String move) { return joint(move, necks + 1); }
    double[] hips(String move) { return joint(move, necks + 2); }
    double[] tail(String move, int i) { return joint(move, necks + 2 + i); }
    int tails() { return low.joints.get("idle").length - necks - 3; }

    /** Every place it is over as a move begins, and how low it hangs there: x, z, y. */
    double[][] print(String move) {
        return prints.computeIfAbsent(move, m -> {
            double[][] from = near.prints.get(m), out = new double[from.length][];
            for (int i = 0; i < out.length; i++) out[i] = Vec.scale(from[i], k);
            return out;
        });
    }
    private double[] heads(String move, int i) { return mix(low.heads.get(move)[i], high.heads.get(move)[i]); }
    /** How high the top of its neck is in a move, and how far it goes to a side there. */
    double neckHigh(String move) { return heads(move, 0)[1]; }
    double neckEdge(String move) { return heads(move, 0)[0]; }
    double[] chin(String move) { return heads(move, 1); }
    /** The cheek on the side that {@code side} says: 1 its right, -1 its left. */
    double[] cheek(String move, int side) { return heads(move, side > 0 ? 2 : 3); }
    /** How far ahead of its middle its breast comes when it stands on its hind legs. */
    double rears() { return mix(low.rears, high.rears); }
    /** Blocks a second at the pace a gait is drawn for. */
    double pace(String gait) { return breed.pace(gait, days) * scale * (low.leg + (high.leg - low.leg) * share); }

    /** Blocks a second when it takes its time over a gait. */
    double easy(String gait) { return pace(gait) * breed.often(gait, days); }
    /** One that is still with its parents. */
    boolean young() { return days < breed.leaves(); }

    /** How far from the middle of the first the second's is when they lie, or lie and stand, side by side and just touch. */
    static double beside(Figure a, Figure b, boolean stands) {
        Side one = a.near.sides.get(FIRST), two = b.near.sides.get(stands ? THIRD : SECOND);
        Map<Integer, Double> far = new HashMap<>();
        for (int i = 0; i < two.keys.length; i++) far.put(two.keys[i], two.far[i]);
        double most = 0;
        for (int i = 0; i < one.keys.length; i++) for (int n = -1000; n <= 1000; n += 1000) {
            Double other = far.get(one.keys[i] + n);
            if (other != null) most = Math.max(most, one.far[i] * a.k + other * b.k);
        }
        return most;
    }

    /**
     * The same for any two moves that have an outline, the second turned by {@code turn} and set back by {@code back}: how far to the first's left its middle is.
     * {@code loose}: with a hand's breadth between them lengthwise.
     */
    static double beside(Figure a, String move, Figure b, String other, double turn, double back, boolean loose) {
        Map<Integer, Double> far = new HashMap<>();
        double s = Math.sin(turn), c = Math.cos(turn), most = 0;
        for (double[] p : b.near.hulls.get(other)) far.merge(cell(back + (c * p[2] - s * p[0]) * b.k, p[1] * b.k), (c * p[0] + s * p[2]) * b.k, Math::max);
        for (double[] p : a.near.hulls.get(move)) for (int n = loose ? -1000 : 0; n <= (loose ? 1000 : 0); n += 1000) {
            Double it = far.get(cell(p[2] * a.k, p[1] * a.k) + n);
            if (it != null) most = Math.max(most, it - p[0] * a.k);
        }
        return -most;
    }
    /** The outline of its body in a move, without its neck and its tail. */
    double[][] hull(String move) {
        double[][] from = near.hulls.get(move), out = new double[from.length][];
        for (int i = 0; i < out.length; i++) out[i] = Vec.scale(from[i], k);
        return out;
    }
    private static int cell(double along, double up) { return (int) Math.floor(along / Side.ALONG) * 1000 + (int) Math.floor(up / Side.UP); }

    // ---- as they are kept

    private static Map<String, Measures> read(String of) {
        try (var in = new InputStreamReader(Objects.requireNonNull(Figure.class.getResourceAsStream("/data/merlins_inferno/" + of + "/figures.json")), StandardCharsets.UTF_8)) {
            Map<String, Measures> out = new HashMap<>();
            for (var e : new Gson().fromJson(in, JsonObject.class).entrySet()) out.put(e.getKey(), read(e.getValue().getAsJsonObject()));
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    private static Measures read(JsonObject o) {
        Map<String, double[][]> joints = tables(o, "joints"), prints = tables(o, "prints");
        Map<String, Side> sides = new HashMap<>();
        if (o.has("sides")) for (var e : o.getAsJsonObject("sides").entrySet()) {
            double[] v = row(e.getValue(), 1);
            int[] keys = new int[v.length / 2];
            double[] far = new double[keys.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = (int) v[i * 2];
                far[i] = v[i * 2 + 1] / 10;
            }
            sides.put(e.getKey(), new Side(keys, far));
        }
        return new Measures(triples(o.get("stance")), row(o.get("trunk"), 10), o.get("head").getAsInt() / 10.0, row(o.get("thick"), 10), row(o.get("over"), 10), row(o.get("wide"), 10), o.get("leg").getAsDouble(),
                o.has("rears") ? o.get("rears").getAsInt() / 10.0 : 0, joints, prints, sides, tables(o, "hulls"), tables(o, "heads"));
    }
    private static Map<String, double[][]> tables(JsonObject o, String name) {
        Map<String, double[][]> out = new HashMap<>();
        if (o.has(name)) for (var e : o.getAsJsonObject(name).entrySet()) out.put(e.getKey(), triples(e.getValue()));
        return out;
    }
    private static double[] row(JsonElement of, double to) {
        JsonArray a = of.getAsJsonArray();
        double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsInt() / to;
        return out;
    }
    private static double[][] triples(JsonElement of) {
        double[] v = row(of, 10);
        double[][] out = new double[v.length / 3][];
        for (int i = 0; i < out.length; i++) out[i] = new double[]{v[i * 3], v[i * 3 + 1], v[i * 3 + 2]};
        return out;
    }
    /** As {@link #read} has it: tenths of the model's units. */
    public static JsonObject write(Measures m) {
        JsonObject o = new JsonObject();
        o.add("stance", tenths(m.stance));
        o.add("trunk", tenths(m.trunk));
        o.addProperty("head", Math.round(m.headWide * 10));
        o.add("thick", tenths(m.thick));
        o.add("over", tenths(m.over));
        o.add("wide", tenths(m.wide));
        o.addProperty("leg", Math.round(m.leg * 1000) / 1000.0);
        if (m.rears != 0) o.addProperty("rears", Math.round(m.rears * 10));
        tables(o, "joints", m.joints);
        tables(o, "prints", m.prints);
        tables(o, "hulls", m.hulls);
        tables(o, "heads", m.heads);
        if (m.sides.isEmpty()) return o;
        JsonObject sides = new JsonObject();
        for (String side : List.of(FIRST, SECOND, THIRD)) {
            JsonArray a = new JsonArray();
            Side s = m.sides.get(side);
            for (int i = 0; i < s.keys.length; i++) {
                a.add(s.keys[i]);
                a.add(Math.round(s.far[i] * 10));
            }
            sides.add(side, a);
        }
        o.add("sides", sides);
        return o;
    }
    private static void tables(JsonObject to, String name, Map<String, double[][]> all) {
        if (all.isEmpty()) return;
        JsonObject out = new JsonObject();
        all.keySet().stream().sorted().forEach(move -> out.add(move, tenths(all.get(move))));
        to.add(name, out);
    }
    private static JsonArray tenths(double[]... rows) {
        JsonArray a = new JsonArray();
        for (double[] row : rows) for (double v : row) a.add(Math.round(v * 10));
        return a;
    }
}
