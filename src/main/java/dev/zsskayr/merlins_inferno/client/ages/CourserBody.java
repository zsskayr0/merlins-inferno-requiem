package dev.zsskayr.merlins_inferno.client.ages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.scene.Body;
import dev.zsskayr.merlins_inferno.client.scene.Skeleton;
import dev.zsskayr.merlins_inferno.entity.courser.CourserAge;
import dev.zsskayr.merlins_inferno.entity.courser.CourserClip;
import dev.zsskayr.merlins_inferno.entity.creature.scene.CourserBreed;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/** A Courser of some age and sex as a scene has it: the body and the clips it is drawn with. The four breeds differ only in what grows out of them, which takes up no room. */
public final class CourserBody extends Body {
    private static final Build BUILD = new Build(new String[]{"neck_1", "neck_2", "neck_3", "neck_4"}, "tail_1", new String[]{"foot_R", "foot_L", "hand_R", "hand_L"},
            new String[][][]{{{"thigh_R", "shin_R"}, {"shin_R", "hock_R"}}, {{"thigh_L", "shin_L"}, {"shin_L", "hock_L"}}, {}, {}}, new int[]{3, 3, 0, 0}, .40, .80, new double[]{0, .16, .20, .24, .40},
            far -> far < 1.1 ? far : Math.max(.25, 1.1 - (far - 1.1) * .55), -.9, null,
            "(tail|foot|hock|shin|thigh|upper_arm|elbow|forearm|wrist|hand|fingers|claws|antlers).*", "head|jaw|neck_[234]", "head|jaw|neck_[34]", "(head|jaw|antlers|ear|foot|hock|hand|fingers|claws).*");
    private static final String GROWS = "antlers", SOFT = "(antlers|ear|pupil|lid|tail_fan|under_|saddle_).*";
    private static final String AT = "/assets/merlins_inferno/";

    /** The bones and the skin of one of the bodies. */
    private record Shape(Bones bones, double[][] rests, float[] points, int[] owner) {}
    private static final Map<String, Shape> SHAPES = new ConcurrentHashMap<>();
    /** The clips of each of the five sets, by the names of the bones they turn. */
    private static final Map<Integer, Map<String, Clip>> CLIPS = new ConcurrentHashMap<>();

    private final int set;
    private final Shape shape;
    private final Map<String, Clip> clips;
    private final int[] twins;

    private CourserBody(Shape shape, int set) {
        super(shape.bones, shape.points, shape.owner, matching(shape, GROWS), matching(shape, SOFT), BUILD);
        this.shape = shape;
        this.set = set;
        clips = CLIPS.computeIfAbsent(set, CourserBody::clips);
        twins = IntStream.range(0, shape.bones.names.length).map(i -> {
            String n = shape.bones.names[i];
            Integer twin = shape.bones.by.get(n.endsWith("_L") ? n.substring(0, n.length() - 1) + "R" : n.endsWith("_R") ? n.substring(0, n.length() - 1) + "L" : n);
            return twin == null ? i : twin;
        }).toArray();
    }
    public static CourserBody of(double days, boolean female) {
        return new CourserBody(SHAPES.computeIfAbsent((female ? "female_" : "male_") + CourserAge.Stage.of(days).body, CourserBody::shape), CourserClip.set(days, female));
    }
    private static boolean[] matching(Shape shape, String what) {
        boolean[] of = new boolean[shape.bones.names.length], out = new boolean[shape.owner.length];
        for (int i = 0; i < of.length; i++) of[i] = shape.bones.names[i].matches(what);
        for (int q = 0; q < out.length; q++) out[q] = of[shape.owner[q]];
        return out;
    }

    private static final class Bones extends Skeleton {
        private final Map<String, Integer> by = new HashMap<>();
        Bones(List<JsonObject> all) {
            names = all.stream().map(b -> b.get("name").getAsString()).toArray(String[]::new);
            for (int i = 0; i < names.length; i++) by.put(names[i], i);
            parent = all.stream().mapToInt(b -> b.has("parent") ? by.get(b.get("parent").getAsString()) : -1).toArray();
            // a file has its left and its right the other way round from what is drawn
            pivot = all.stream().map(b -> three(b.getAsJsonArray("pivot"))).map(p -> new double[]{-p[0], p[1], p[2]}).toArray(double[][]::new);
        }
        @Override public int bone(String name) {
            Integer b = by.get(name);
            if (b == null) throw new IllegalArgumentException("No bone " + name);
            return b;
        }
        @Override public boolean jointed(String name) { return by.containsKey(name); }
    }

    // ---- the files

    private static JsonObject read(String file) {
        try (var in = new InputStreamReader(Objects.requireNonNull(CourserBody.class.getResourceAsStream(AT + file), file), StandardCharsets.UTF_8)) { return JsonParser.parseReader(in).getAsJsonObject(); }
        catch (IOException e) { throw new IllegalStateException(file + " cannot be read", e); }
    }
    private static final int[][] FACES = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
    private static Shape shape(String body) {
        var all = new ArrayList<JsonObject>();
        for (JsonElement e : read("geo/courser/spring_" + body + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) all.add(e.getAsJsonObject());
        Bones bones = new Bones(all);
        double[][] rests = new double[all.size()][];
        var points = new ArrayList<double[]>();
        var owner = new ArrayList<Integer>();
        for (int b = 0; b < rests.length; b++) {
            JsonObject bone = all.get(b);
            rests[b] = bone.has("rotation") ? three(bone.getAsJsonArray("rotation")) : NONE;
            if (bone.has("cubes")) for (JsonElement e : bone.getAsJsonArray("cubes")) {
                JsonObject cube = e.getAsJsonObject();
                double[] from = three(cube.getAsJsonArray("origin")), size = three(cube.getAsJsonArray("size"));
                double grown = cube.has("inflate") ? cube.get("inflate").getAsDouble() : 0;
                double[] r = cube.has("rotation") ? three(cube.getAsJsonArray("rotation")) : NONE, p = cube.has("pivot") ? three(cube.getAsJsonArray("pivot")) : NONE;
                double[] turn = Turn.of(-Math.toRadians(r[0]), -Math.toRadians(r[1]), Math.toRadians(r[2]));
                double[][] corners = new double[8][];
                for (int i = 0; i < 8; i++) {
                    double x = -((i & 1) == 0 ? from[0] - grown : from[0] + size[0] + grown) + p[0], y = ((i & 2) == 0 ? from[1] - grown : from[1] + size[1] + grown) - p[1],
                            z = ((i & 4) == 0 ? from[2] - grown : from[2] + size[2] + grown) - p[2];
                    corners[i] = new double[]{turn[0] * x + turn[1] * y + turn[2] * z - p[0], turn[3] * x + turn[4] * y + turn[5] * z + p[1], turn[6] * x + turn[7] * y + turn[8] * z + p[2]};
                }
                for (int[] face : FACES) {
                    for (int c : face) points.add(corners[c]);
                    owner.add(b);
                }
            }
        }
        float[] flat = new float[points.size() * 3];
        for (int i = 0; i < flat.length; i++) flat[i] = (float) points.get(i / 3)[i % 3];
        return new Shape(bones, rests, flat, owner.stream().mapToInt(i -> i).toArray());
    }
    private static double[] three(JsonArray a) { return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()}; }
    private static final double[] NONE = new double[3];

    private record Keys(double[] times, double[][] at) {
        double[] at(double t) {
            if (times.length < 2 || t <= times[0]) return at[0];
            int i = 0;
            while (i < times.length - 2 && t >= times[i + 1]) i++;
            return Turn.mix(at[i], at[i + 1], Turn.clamp((t - times[i]) / (times[i + 1] - times[i]), 0, 1));
        }
        static Keys of(JsonElement of) {
            if (of == null) return null;
            if (of.isJsonArray()) return new Keys(new double[1], new double[][]{three(of.getAsJsonArray())});
            var all = of.getAsJsonObject().entrySet().stream().sorted(Comparator.comparingDouble(e -> Double.parseDouble(e.getKey()))).toList();
            return new Keys(all.stream().mapToDouble(e -> Double.parseDouble(e.getKey())).toArray(), all.stream().map(e -> three(e.getValue().getAsJsonArray())).toArray(double[][]::new));
        }
    }
    private record Moved(Keys turns, Keys shifts) {}
    private record Clip(double seconds, boolean loops, Map<String, Moved> bones) {}
    private static final Moved STILL = new Moved(null, null);

    private static Map<String, Clip> clips(int set) {
        Map<String, Clip> out = new HashMap<>();
        for (var e : read("animations/courser_" + new String[]{"male", "female", "baby", "child", "teen"}[set] + ".animation.json").getAsJsonObject("animations").entrySet()) {
            JsonObject clip = e.getValue().getAsJsonObject();
            Map<String, Moved> bones = new HashMap<>();
            for (var b : clip.getAsJsonObject("bones").entrySet()) bones.put(b.getKey(), new Moved(Keys.of(b.getValue().getAsJsonObject().get("rotation")), Keys.of(b.getValue().getAsJsonObject().get("position"))));
            out.put(e.getKey().substring("animation.courser.".length()), new Clip(clip.get("animation_length").getAsDouble(), clip.has("loop") && clip.get("loop").getAsString().equals("true"), bones));
        }
        return out;
    }

    @Override public double[][] move(String of, double time, boolean flip) {
        CourserClip name = CourserBreed.clip(of, set);
        Clip clip = Objects.requireNonNull(clips.get(name.id()), name.id());
        // a scene is timed by the grown males'
        time *= clip.seconds / CourserBreed.clip(of, 0).seconds(0);
        double t = clip.loops ? (time % clip.seconds + clip.seconds) % clip.seconds : Turn.clamp(time, 0, clip.seconds);
        double[][] L = new double[shape.rests.length][12];
        for (int i = 0; i < L.length; i++) {
            Moved moved = clip.bones.getOrDefault(shape.bones.names[i], STILL);
            double[] r = moved.turns == null ? NONE : moved.turns.at(t), p = moved.shifts == null ? NONE : moved.shifts.at(t), rest = shape.rests[i];
            System.arraycopy(Turn.of(-Math.toRadians(r[0] + rest[0]), -Math.toRadians(r[1] + rest[1]), Math.toRadians(r[2] + rest[2])), 0, L[i], 0, 9);
            L[i][9] = -p[0];
            L[i][10] = p[1];
            L[i][11] = p[2];
        }
        return flip ? mirrored(L) : L;
    }
    private double[][] mirrored(double[][] L) {
        double[][] out = new double[L.length][];
        for (int i = 0; i < out.length; i++) {
            double[] m = L[twins[i]];
            out[i] = new double[]{m[0], -m[1], -m[2], -m[3], m[4], m[5], -m[6], m[7], m[8], -m[9], m[10], m[11]};
        }
        return out;
    }
}
