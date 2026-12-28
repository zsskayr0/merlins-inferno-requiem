package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.scene.Skeleton.blend;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.scene.Body;
import dev.zsskayr.merlins_inferno.client.scene.Skeleton;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.HydeBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalBreed;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * A Hyde or a Krandal of some age as a scene has it. Its clips are the ones it is drawn with; on any body but the grown male's each is set down on it
 * once, so many times a second of it, and what lies between two of those is between them.
 */
public final class AgedBody extends Body {
    /**
     * How a creature is put together for a scene. {@code softCubes} and {@code softBones}: what of it takes up no room. {@code breed}: says which clip one of an age has for a move, and how
     * it goes; {@code broad}: see {@link Body#broad}.
     */
    record Kind(String name, Build build, String softCubes, String softBones, Breed breed, double broad) {}
    static final Kind HYDE = new Kind("hyde", new Build(new String[]{"neck"}, "tail", new String[]{"foot_L", "foot_R", "hand_L", "hand_R"},
            new String[][][]{{{"hind_L", "shin_L"}}, {{"hind_R", "shin_R"}}, {{"front_L", "forearm_L"}}, {{"front_R", "forearm_R"}}}, new int[]{1, 1, 1, 1}, .56, .86, new double[]{.46, .54},
            far -> Math.min(Math.min(far, 1.4), 1.4 * (Math.PI - far) / .6), -1.3, "pelvis", "(tail|foot|hock|shin|hind|hand).*", "head|jaw|neck", "head|jaw", "(head|jaw|foot|hock|hand).*"), "mane|claw|fan", "(patagium|ear).*", HydeBreed.HYDE, 1.6);
    static final Kind KRANDAL = new Kind("krandal", new Build(new String[]{"neck", "nape"}, "tail_01", new String[]{"foot_L", "foot_R", "hand_L", "hand_R"},
            new String[][][]{{{"thigh_L", "shin_L"}}, {{"thigh_R", "shin_R"}}, {{"upper_arm_L", "forearm_L"}}, {{"upper_arm_R", "forearm_R"}}}, new int[]{1, 1, 1, 1}, .42, .55, new double[]{.36, .30, .34},
            far -> Math.min(Math.min(far, .95), .95 * (Math.PI - far) / .6), -.6, null, "(tail|foot|hock|shin|hind|hand|fore|fin).*", "head|jaw|nape|neck", "head|jaw|nape", "(head|jaw|operculum|foot|hock|hand|fore|hind).*"),
            "claw|tooth|tusk|scute|brow", "(operculum|fin_).*", KrandalBreed.KRANDAL, 2.7);
    private static final int EACH = 20;
    private static final Map<String, Map<String, Clip>> CLIPS = new ConcurrentHashMap<>();

    /** Null for the grown male's, which is the model itself. */
    private final AgeBody body;
    private final Kind kind;
    private final AgeRig rig;
    private final double days;
    private final Map<String, Clip> clips;
    private final Map<String, double[][][]> set = new ConcurrentHashMap<>();
    private final int[] twins;

    AgedBody(Kind kind, AgeRig rig, AgeBody body, double days) {
        super(new Bones(rig, body == null ? rig.pivot : body.pivot), floats(body == null ? rig.points : body.points), IntStream.of(rig.cube).map(c -> rig.cubes[c].bone()).toArray(), new boolean[rig.cube.length], soft(kind, rig), kind.build);
        this.kind = kind;
        this.rig = rig;
        this.body = body;
        this.days = days;
        clips = CLIPS.computeIfAbsent(kind.name, of -> read(of, rig));
        twins = IntStream.range(0, rig.count).map(i -> {
            String n = rig.names[i];
            int twin = rig.bone(n.endsWith("_L") ? n.substring(0, n.length() - 1) + "R" : n.endsWith("_R") ? n.substring(0, n.length() - 1) + "L" : n);
            return twin < 0 ? i : twin;
        }).toArray();
    }
    static AgedBody of(Kind kind, AgeForm form, AgeRig rig, double day, boolean female) {
        int step = MountAges.step(rig, day);
        return new AgedBody(kind, rig, step == 0 && !female ? null : new AgeBody(rig, form, MountAges.day(rig, step), female), day);
    }

    private static final class Bones extends Skeleton {
        private final AgeRig rig;
        Bones(AgeRig rig, double[][] pivot) {
            this.rig = rig;
            names = rig.names;
            parent = rig.parent;
            this.pivot = pivot;
        }
        @Override public int bone(String name) {
            int b = find(name);
            if (b < 0) throw new IllegalArgumentException("No bone " + name);
            return b;
        }
        @Override public boolean jointed(String name) { return find(name) >= 0; }
        /** Some have the joints of their tail numbered with two figures. */
        private int find(String name) {
            int b = rig.bone(name);
            return b < 0 && name.startsWith("tail_") ? rig.bone("tail_0" + name.substring(5)) : b;
        }
    }
    private static float[] floats(double[] of) {
        float[] out = new float[of.length];
        for (int i = 0; i < out.length; i++) out[i] = (float) of[i];
        return out;
    }
    /** Its mane, its claws and its tuft, its ears and the skin between its legs. */
    private static boolean[] soft(Kind kind, AgeRig rig) {
        boolean[] out = new boolean[rig.cube.length];
        for (int q = 0; q < out.length; q++) {
            AgeRig.Cube cube = rig.cubes[rig.cube[q]];
            out[q] = cube.kind() != null && cube.kind().matches(kind.softCubes) || rig.names[cube.bone()].matches(kind.softBones);
        }
        return out;
    }

    // ---- its clips

    private record Keys(double[] times, double[][] at) {
        double[] at(double t) {
            int i = 0;
            while (i < times.length - 2 && t >= times[i + 1]) i++;
            if (times.length < 2 || t <= times[0]) return at[0];
            return Turn.mix(at[i], at[i + 1], Turn.clamp((t - times[i]) / (times[i + 1] - times[i]), 0, 1));
        }
    }
    private record Clip(double seconds, boolean loop, Keys[] turns, Keys[] shifts) {
        double[][] at(double t) {
            double[][] out = new double[turns.length][12];
            for (int i = 0; i < out.length; i++) {
                double[] r = turns[i] == null ? NONE : turns[i].at(t), p = shifts[i] == null ? NONE : shifts[i].at(t);
                System.arraycopy(Turn.of(-Math.toRadians(r[0]), -Math.toRadians(r[1]), Math.toRadians(r[2])), 0, out[i], 0, 9);
                out[i][9] = -p[0];
                out[i][10] = p[1];
                out[i][11] = p[2];
            }
            return out;
        }
    }
    private static final double[] NONE = new double[3];

    private static Map<String, Clip> read(String name, AgeRig rig) {
        Map<String, Clip> out = new ConcurrentHashMap<>();
        read(name, "", rig, out);
        read(name, "_young", rig, out);
        return out;
    }
    private static void read(String name, String whose, AgeRig rig, Map<String, Clip> out) {
        try (var in = new InputStreamReader(Objects.requireNonNull(AgedBody.class.getResourceAsStream("/assets/merlins_inferno/animations/" + name + whose + ".animation.json")), StandardCharsets.UTF_8)) {
            JsonObject all = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("animations");
            String before = "animation." + name + ".";
            for (var e : all.entrySet()) {
                JsonObject clip = e.getValue().getAsJsonObject(), bones = clip.getAsJsonObject("bones");
                Keys[] turns = new Keys[rig.count], shifts = new Keys[rig.count];
                if (bones != null) for (int i = 0; i < rig.count; i++) if (bones.has(rig.names[i])) {
                    turns[i] = keys(bones.getAsJsonObject(rig.names[i]).get("rotation"));
                    shifts[i] = keys(bones.getAsJsonObject(rig.names[i]).get("position"));
                }
                JsonElement loop = clip.get("loop");
                out.put(e.getKey().substring(before.length()), new Clip(clip.get("animation_length").getAsDouble(), loop != null && loop.getAsString().equals("true"), turns, shifts));
            }
        } catch (IOException e) {
            throw new IllegalStateException("The clips of the " + name + " cannot be read", e);
        }
    }
    private static Keys keys(JsonElement of) {
        if (of == null) return null;
        if (of.isJsonArray()) return new Keys(new double[1], new double[][]{three(of.getAsJsonArray())});
        var all = of.getAsJsonObject().entrySet().stream().sorted(java.util.Comparator.comparingDouble(e -> Double.parseDouble(e.getKey()))).toList();
        return new Keys(all.stream().mapToDouble(e -> Double.parseDouble(e.getKey())).toArray(), all.stream().map(e -> three(e.getValue().getAsJsonArray())).toArray(double[][]::new));
    }
    private static double[] three(JsonArray a) { return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()}; }

    /** The ears of a newborn hang. */
    @Override public double flop() { return body == null ? 0 : body.flop; }
    @Override public double broad() { return kind.broad; }
    @Override public double[][] move(String of, double time, boolean flip) {
        String name = kind.breed.plays(of, days);
        Breed.Gait own = kind.breed.gait(of, days);
        // as many strides of its own as the grown ones have taken by then
        if (own != null) time = time / kind.breed.seconds(of) / own.strides() * own.seconds();
        Clip clip = Objects.requireNonNull(clips.get(name), name);
        double t = clip.loop ? (time % clip.seconds + clip.seconds) % clip.seconds : Turn.clamp(time, 0, clip.seconds);
        double[][] L;
        if (body == null) L = clip.at(t);
        else {
            boolean afloat = kind == KRANDAL && afloat(name);
            double[][][] all = set.computeIfAbsent(name, n -> {
                int n0 = Math.max(2, (int) Math.round(clip.seconds * EACH));
                double[][][] out = new double[n0 + 1][][];
                for (int i = 0; i <= n0; i++) out[i] = stands(clip.at(Math.min(clip.seconds * i / n0, clip.loop ? clip.seconds * .99999 : clip.seconds)), afloat);
                return out;
            });
            double x = t / clip.seconds * (all.length - 1);
            int i = Math.min(all.length - 2, (int) x);
            L = blend(all[i], all[i + 1], x - i);
        }
        return flip ? mirrored(L) : L;
    }
    /** Whether it has nothing under its feet in a move: it swims. */
    private static boolean afloat(String name) {
        KrandalClip clip = KrandalClip.valueOf(name.toUpperCase(java.util.Locale.ROOT));
        return clip.group == KrandalClip.Group.LAVA || clip.group == KrandalClip.Group.CROSSING || name.startsWith("tad_") || name.endsWith("_swim") || name.startsWith("death_roll") || name.endsWith("_roll") || name.equals("swim_bite");
    }
    private double[][] stands(double[][] pose, boolean afloat) {
        AgeStand stand = AgeStand.of(body, pose, afloat ? 1 : 0);
        double[][] out = new double[pose.length][];
        for (int i = 0; i < out.length; i++) out[i] = stand.bone(i);
        return out;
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
