package dev.zsskayr.merlins_inferno.client.wyvern;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.WyvernPose;
import java.io.Reader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One body: its bones, its mesh, its keyframes and the wing skin that is stretched over the fingers anew every frame.
 * Units are the model's own, 16 to a block, front -Z, its right +X. A bone's local transform is twelve numbers, a 3x3
 * turn and how far its pivot has gone; a placed one is a 3x4 matrix. Ported from the approved prototype's rig.js.
 */
public final class WyvernModel {
    private static final double D = Math.PI / 180;
    private static final double[] I3 = {1, 0, 0, 0, 1, 0, 0, 0, 1}, CLOSE_A = {58, 36, 16, -4}, CLOSE_B = {-14, 0, 4, 6};

    public final String[] names;
    public final int[] parent;
    public final double[][] pivot;
    private final double[][] rest;
    private final double unit;
    /** Per quad: twelve coordinates, eight of its texture's, and the bone it hangs from. */
    public final float[] points, uvs;
    public final int[] owner;
    private final Map<Integer, Integer> ends = new HashMap<>();
    /** Where in {@link #points} the point of a bone's own that is furthest from where it turns begins. */
    public int farthest(int bone) {
        return ends.computeIfAbsent(bone, b -> {
            double most = -1;
            int out = 0;
            for (int q = 0; q < owner.length; q++) if (owner[q] == b) for (int p = q * 12; p < q * 12 + 12; p += 3) {
                double x = points[p] - pivot[b][0], y = points[p + 1] - pivot[b][1], z = points[p + 2] - pivot[b][2], far = x * x + y * y + z * z;
                if (far <= most) continue;
                most = far;
                out = p;
            }
            return out;
        });
    }
    /** Whether a quad is wing skin, lit on whichever side is seen. */
    public final boolean[] thin;
    private final Skin[] skins;
    private final double[][] air;
    private final Map<String, Track[]> clips = new HashMap<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final int body, chest, pelvis, head, jaw;
    private final int[] neck = new int[5], tail;
    /** The upper pair of one that has four wings, from the arm on as in {@link #limbs}; null for the others. */
    private final int[][] tops;
    /** thigh, shin, ankle, foot, wing arm, forearm, hand, claws, fingers, then 1a 1b 2a 2b 3a 3b 4a 4b; right side first. */
    private final int[][] limbs = new int[2][17];
    /** The bones an expression moves. */
    public final int[] face;
    private final boolean[] lid;
    /** How far each digit turns forward as a wing that swings goes back; and the fins that fold, by bone, as they are shut. */
    private final double[] spread;
    private final double[][] vanes;
    private static final double STANDING = .4;
    /** The hood of one that has it, or null. */
    private final Hood hood;

    /**
     * Petals on a ring behind the head. Shut they lie back along the neck, open the ring goes with the head. How far open it is hangs on
     * {@code drive}, a bone of its own that nothing else sees, as the keyframes have it: ten of the prototype's units up is open.
     * {@code axis} is the way the ring looks at rest, {@code at} its middle and {@code nape} a place back along the neck, both from the last
     * joint of it. A petal has its turn when shut and its order, from 0 for the first that opens to 1 for the last, which is {@code stagger}
     * behind it; shut it is of {@code scale}.
     */
    private record Hood(int bone, int drive, double[] axis, double[] at, double[] nape, double stagger, double[] scale, int[] petals, double[][] shut, double[][] open, double[] order) {}

    /** A flat piece of skin: the joints its corners sit on, where they are at rest, and how to fit it to them. */
    private record Skin(int bone, boolean two, int[] joints, double[][] at, double[][] inverse, double[] across, double[] from, double longer, double thick) {
        Skin(int bone, boolean two, int[] joints, double[][] at, double[][] inverse, double[] across) { this(bone, two, joints, at, inverse, across, at[0], 1, 1); }
    }
    private record Channel(float[] times, float[] values) {
        void at(double t, double[] out, int o) {
            int n = times.length, i;
            if (t >= times[n - 1]) i = n - 1;
            else if (t <= times[0]) i = 0;
            else {
                i = Arrays.binarySearch(times, (float) t);
                if (i < 0) i = -i - 2;
            }
            if (i == n - 1 || t <= times[0]) {
                for (int a = 0; a < 3; a++) out[o + a] = values[i * 3 + a];
                return;
            }
            double u = (t - times[i]) / (times[i + 1] - times[i]);
            for (int a = 0; a < 3; a++) out[o + a] = values[i * 3 + a] + u * (values[i * 3 + 3 + a] - values[i * 3 + a]);
        }
    }
    private record Track(Channel r, Channel p, Channel s) {}

    // ---- of another age: the adult's own body with every bone longer or shorter, thicker or thinner, laid out at the adult's length

    /** The adult this is another age of; itself for an adult. Whatever moves it is the adult's, and is made to fit by {@link #fit}. */
    public final WyvernModel adult;
    /** What grows out of it, horn, spine or tooth: where from, as the last of the four whether it is a tooth, and its quads. */
    private final double[][] roots;
    private final int[][] grown;
    /** Two ends each, and between them how worn it is when it gets it: scars. */
    final double[][] scars;
    /** By bone: how thick and how long against the adult's, and the way it goes from its joint. */
    private final double[][] sizes, ways;
    private final double ratio, foot, palm, leg, brow, eyes;
    /** How high the adult has its feet and the hands of its wings standing; and the corners of its trunk and its head, to see what of it lies. */
    private final double[] stands;
    private final int[] trunk, skull, brush;
    /** Its texture's coordinates when each half of it has a side of its own. */
    private float[] halves;

    public WyvernModel(Reader reader) {
        JsonObject json = new Gson().fromJson(reader, JsonObject.class);
        unit = json.get("unit").getAsDouble();
        JsonArray bones = json.getAsJsonArray("bones");
        int n = bones.size();
        names = new String[n];
        parent = new int[n];
        pivot = new double[n][];
        rest = new double[n][];
        for (int i = 0; i < n; i++) {
            JsonArray b = bones.get(i).getAsJsonArray();
            names[i] = b.get(0).getAsString();
            index.put(names[i], i);
            parent[i] = b.get(1).getAsInt();
            pivot[i] = doubles(b.get(2).getAsJsonArray());
            rest[i] = doubles(b.get(3).getAsJsonArray());
        }
        points = floats(json.getAsJsonArray("points"));
        uvs = floats(json.getAsJsonArray("uvs"));
        owner = ints(json.getAsJsonArray("owner"));
        thin = new boolean[owner.length];
        for (int i = 0; i < owner.length; i++) thin[i] = names[owner[i]].startsWith("skin");
        JsonArray list = json.getAsJsonArray("skins");
        skins = new Skin[list.size()];
        for (int i = 0; i < skins.length; i++) {
            JsonObject s = list.get(i).getAsJsonObject();
            double[][] flat = rows(s.getAsJsonArray("s"));
            double[] across = new double[flat.length];
            for (int j = 0; j < flat.length; j++) across[j] = flat[j][1];
            skins[i] = new Skin(s.get("b").getAsInt(), s.get("two").getAsBoolean(), ints(s.getAsJsonArray("k")),
                    rows(s.getAsJsonArray("p")), rows(s.getAsJsonArray("inv")), across);
        }
        air = new double[n][];
        for (var e : json.getAsJsonObject("air").entrySet()) if (index.containsKey(e.getKey())) {
            JsonArray a = e.getValue().getAsJsonArray();
            air[index.get(e.getKey())] = a.get(0).isJsonArray() ? flat(a) : doubles(a);
        }
        for (var e : json.getAsJsonObject("clips").entrySet()) {
            Track[] tracks = new Track[n];
            for (var b : e.getValue().getAsJsonObject().entrySet()) {
                JsonObject c = b.getValue().getAsJsonObject();
                tracks[Integer.parseInt(b.getKey())] = new Track(channel(c, "r"), channel(c, "p"), channel(c, "s"));
            }
            clips.put(e.getKey(), tracks);
        }
        spread = json.has("spread") ? doubles(json.getAsJsonArray("spread")) : new double[4];
        vanes = new double[n][];
        if (json.has("vanes")) for (var e : json.getAsJsonObject("vanes").entrySet()) vanes[Integer.parseInt(e.getKey())] = doubles(e.getValue().getAsJsonArray());
        JsonObject h = json.has("hood") ? json.getAsJsonObject("hood") : null;
        if (h == null) hood = null;
        else {
            var petals = h.getAsJsonObject("petals").entrySet();
            int k = petals.size(), i = 0;
            hood = new Hood(h.get("bone").getAsInt(), h.get("drive").getAsInt(), unit(doubles(h.getAsJsonArray("axis"))), doubles(h.getAsJsonArray("at")), doubles(h.getAsJsonArray("nape")),
                    h.get("stagger").getAsDouble(), doubles(h.getAsJsonArray("scale")), new int[k], new double[k][], new double[k][], new double[k]);
            for (var e : petals) {
                JsonArray a = e.getValue().getAsJsonArray();
                hood.petals[i] = Integer.parseInt(e.getKey());
                hood.shut[i] = doubles(a.get(0).getAsJsonArray());
                hood.open[i] = euler(rest[hood.petals[i]]);
                hood.order[i++] = a.get(1).getAsDouble();
            }
        }
        body = bone("body");
        chest = bone("chest");
        pelvis = bone("pelvis");
        head = bone("head");
        jaw = bone("jaw");
        for (int i = 0; i < 5; i++) neck[i] = bone("neck_" + (i + 1));
        int joints = 0;
        while (index.containsKey("tail_" + (joints + 1))) joints++;
        tail = new int[joints];
        for (int i = 0; i < joints; i++) tail[i] = bone("tail_" + (i + 1));
        String[] limb = {"thigh", "shin", "ankle", "foot", "wing_arm", "wing_forearm", "wing_hand", "wing_claws", "fingers",
                "finger_1a", "finger_1b", "finger_2a", "finger_2b", "finger_3a", "finger_3b", "finger_4a", "finger_4b"};
        for (int s = 0; s < 2; s++) for (int i = 0; i < limb.length; i++) limbs[s][i] = bone(limb[i] + (s == 0 ? "_R" : "_L"));
        tops = index.containsKey("top_arm_R") ? new int[2][13] : null;
        if (tops != null) for (int s = 0; s < 2; s++) for (int i = 0; i < 13; i++) tops[s][i] = bone("top_" + limb[i + 4].replace("wing_", "") + (s == 0 ? "_R" : "_L"));
        face = java.util.stream.IntStream.range(0, n).filter(i -> names[i].matches("(eye|pupil|lid|brow).*")).toArray();
        lid = new boolean[n];
        for (int i : face) lid[i] = names[i].startsWith("lid");

        adult = this;
        JsonArray grows = json.has("grows") ? json.getAsJsonArray("grows") : new JsonArray();
        roots = new double[grows.size()][];
        grown = new int[grows.size()][];
        boolean[] out = new boolean[owner.length];
        for (int i = 0; i < roots.length; i++) {
            JsonArray g = grows.get(i).getAsJsonArray();
            grown[i] = ints(g.remove(4).getAsJsonArray());
            roots[i] = doubles(g);
            for (int q : grown[i]) out[q] = true;
        }
        scars = json.has("scars") ? rows(json.getAsJsonArray("scars")) : new double[0][];
        sizes = null;
        ratio = foot = palm = leg = brow = eyes = 1;
        trunk = corners(q -> !out[q] && names[owner[q]].matches("chest|body|pelvis|tail_[12]|neck_1"));
        skull = corners(q -> owner[q] == head || owner[q] == jaw);
        brush = corners(q -> names[owner[q]].startsWith("tail"));
        ways = new double[n][];
        for (int i = 0; i < n; i++) ways[i] = way(i);
        stands = new double[4];
        double[][] m = bones(clip("idle", 0));
        for (int i = 0; i < 4; i++) {
            int b = bone(HOLDS[i]);
            stands[i] = i < 2 ? pivot[b][1] : at(m[b], pivot[b][0], pivot[b][1], pivot[b][2])[1];
        }
    }
    private int[] corners(java.util.function.IntPredicate of) {
        return java.util.stream.IntStream.range(0, owner.length).filter(of).flatMap(q -> java.util.stream.IntStream.of(q * 12, q * 12 + 3, q * 12 + 6, q * 12 + 9)).toArray();
    }
    /** From its joint towards the next one, or to the end of what hangs on it. */
    private double[] way(int bone) {
        String name = names[bone], side = name.matches(".*_[RL]") ? name.substring(name.length() - 2) : "", stem = name.substring(0, name.length() - side.length());
        double[] back = {0, 0, 1}, to = null;
        if (stem.matches("(neck|tail)_\\d+")) {
            int next = Integer.parseInt(stem.substring(5)) + 1;
            Integer b = index.get(stem.substring(0, 5) + next);
            if (b == null && stem.equals("neck_5")) b = head;
            if (b != null) to = pivot[b];
        } else if (NEXT.containsKey(stem)) to = pivot[bone(NEXT.get(stem) + side)];
        else if (stem.matches(".*finger_\\da")) to = pivot[bone(stem.substring(0, stem.length() - 1) + "b" + side)];
        else if (stem.matches(".*finger_\\db")) {
            double far = -1;
            for (int i = 0; i < points.length; i += 3) if (owner[i / 12] == bone) {
                double[] p = {points[i], points[i + 1], points[i + 2]}, d = minus(p, pivot[bone]);
                if (dot(d, d) <= far) continue;
                far = dot(d, d);
                to = p;
            }
        }
        return to == null ? back : unit(minus(to, pivot[bone]));
    }
    private static final Map<String, String> NEXT = Map.of("thigh", "shin", "shin", "ankle", "ankle", "foot", "wing_arm", "wing_forearm", "wing_forearm", "wing_hand", "top_arm", "top_forearm", "top_forearm", "top_hand");

    /** This adult's body at another age. */
    WyvernModel(WyvernModel adult, WyvernShape shape) {
        this.adult = adult;
        names = adult.names;
        parent = adult.parent;
        rest = adult.rest;
        unit = adult.unit;
        uvs = adult.uvs;
        owner = adult.owner;
        thin = adult.thin;
        air = adult.air;
        clips.putAll(adult.clips);
        index.putAll(adult.index);
        body = adult.body;
        chest = adult.chest;
        pelvis = adult.pelvis;
        head = adult.head;
        jaw = adult.jaw;
        System.arraycopy(adult.neck, 0, neck, 0, 5);
        tail = adult.tail;
        tops = adult.tops;
        for (int s = 0; s < 2; s++) limbs[s] = adult.limbs[s];
        face = adult.face;
        lid = adult.lid;
        spread = adult.spread;
        vanes = adult.vanes;
        hood = adult.hood;
        roots = adult.roots;
        grown = adult.grown;
        scars = adult.scars;
        ways = adult.ways;
        stands = adult.stands;
        trunk = adult.trunk;
        skull = adult.skull;
        brush = adult.brush;

        int n = names.length;
        sizes = new double[n][];
        pivot = new double[n][];
        for (int i = 0; i < n; i++) {
            sizes[i] = shape.bone(names[i], tail.length);
            pivot[i] = parent[i] < 0 ? adult.pivot[i].clone() : gone(parent[i], adult.pivot[i]);
        }
        double[][] from = new double[owner.length][];
        for (int i = 0; i < roots.length; i++) for (int q : grown[i]) from[q] = roots[i];
        points = adult.points.clone();
        double eye = adult.pivot[bone("eye_R")][2] - 1.5, near = 1e9, far = -1e9, nearO = 1e9, farO = -1e9;
        for (int q = 0; q < owner.length; q++) {
            if (thin[q]) continue;
            String name = names[owner[q]];
            boolean spine = name.matches("(head|jaw|tail).*") && from[q] == null;
            double out = from[q] == null ? 1 : shape.get(from[q][3] > 0 ? WyvernShape.Of.TOOTH : name.matches("(horns|head|jaw|brow).*") ? WyvernShape.Of.HORN : WyvernShape.Of.SPINE);
            for (int i = q * 12; i < q * 12 + 12; i += 3) {
                double[] p = {points[i], points[i + 1], points[i + 2]};
                if (from[q] != null) for (int a = 0; a < 3; a++) p[a] = from[q][a] + (p[a] - from[q][a]) * out;
                if ((owner[q] == head || owner[q] == jaw) && p[2] < eye) p[2] = eye + (p[2] - eye) * shape.get(WyvernShape.Of.SNOUT);
                double[] to = gone(owner[q], p);
                if (spine) {
                    near = Math.min(near, to[2]);
                    far = Math.max(far, to[2]);
                    nearO = Math.min(nearO, points[i + 2]);
                    farO = Math.max(farO, points[i + 2]);
                }
                for (int a = 0; a < 3; a++) points[i + a] = (float) to[a];
            }
        }
        ratio = (farO - nearO) / (far - near);
        for (int q = 0; q < owner.length; q++) if (!thin[q]) for (int i = q * 12; i < q * 12 + 12; i++) points[i] *= (float) ratio;
        for (double[] p : pivot) for (int a = 0; a < 3; a++) p[a] *= ratio;
        skins = new Skin[adult.skins.length];
        for (int i = 0; i < skins.length; i++) {
            Skin k = adult.skins[i];
            double[][] at = new double[k.at.length][];
            for (int j = 0; j < at.length; j++) at[j] = grown(k.joints[j], k.at[j]);
            double[] now = less(at[1], at[0]), was = less(k.at[1], k.at[0]);
            skins[i] = new Skin(k.bone, k.two, k.joints, at, k.inverse, k.across, k.from, Math.sqrt(dot(now, now) / dot(was, was)), shape.get(WyvernShape.Of.FINGER_WIDE) * ratio);
        }
        foot = shape.get(WyvernShape.Of.FOOT) * ratio;
        palm = (shape.get(WyvernShape.Of.FOOT) + shape.get(WyvernShape.Of.ARM_WIDE)) / 2 * ratio;
        leg = shape.get(WyvernShape.Of.LEG) * ratio;
        brow = shape.get(WyvernShape.Of.HEAD) * ratio;
        eyes = shape.get(WyvernShape.Of.EYE);
    }
    /** Where a point of the adult that goes with this bone has got to, before the whole is brought to the adult's length. */
    private double[] gone(int bone, double[] p) {
        double[] v = minus(p, adult.pivot[bone]), d = ways[bone], at = pivot[bone], o = new double[3];
        double along = (sizes[bone][1] - sizes[bone][0]) * dot(v, d);
        for (int i = 0; i < 3; i++) o[i] = at[i] + v[i] * sizes[bone][0] + d[i] * along;
        return o;
    }
    /** Where a point of the adult that goes with this bone is on this one, both at rest. */
    public double[] grown(int bone, double... p) {
        if (adult == this) return p;
        double[] v = minus(p, adult.pivot[bone]), d = ways[bone], o = new double[3];
        double along = (sizes[bone][1] - sizes[bone][0]) * dot(v, d);
        for (int i = 0; i < 3; i++) o[i] = pivot[bone][i] + (v[i] * sizes[bone][0] + d[i] * along) * ratio;
        return o;
    }
    /** How long a stride of its is against an adult's of its size. */
    public double leg() { return leg; }
    /** Whether its eyes are too large for lids that shut as an adult's do. */
    boolean wideEyed() { return eyes > 1; }
    /** Its texture's coordinates on one with the right half of it on the left and the left on the right. */
    float[] halves() {
        if (adult != this) return adult.halves();
        if (halves == null) {
            halves = uvs.clone();
            for (int q = 0; q < owner.length; q++) for (int i = q * 8; i < q * 8 + 8; i += 2) halves[i] = uvs[i] / 2 + (left(q) ? .5F : 0);
        }
        return halves;
    }
    boolean left(int q) { return adult.points[q * 12] + adult.points[q * 12 + 3] + adult.points[q * 12 + 6] + adult.points[q * 12 + 9] < 0; }

    /**
     * An adult's pose on this body: its moves are as long as it is, and as far as it is standing ({@code firm}, 0 to 1) its feet and
     * the hands of its wings are on the ground, and what lies on it lies on it. In the air it turns about the same place.
     */
    public double[][] fit(double[][] full, double firm) {
        if (adult == this) return full;
        double[][] L = new double[full.length][];
        for (int i = 0; i < L.length; i++) {
            double[] l = full[i];
            double k = hood != null && i == hood.drive ? 1 : i == body ? leg : sizes[i][0] * ratio;
            L[i] = l[9] == 0 && l[10] == 0 && l[11] == 0 ? l : local(l, l[9] * k, l[10] * k, l[11] * k);
        }
        double[] b = L[body], over = minus(adult.pivot[body], pivot[body]), up = local(b, b[9], b[10] + over[1], b[11] + over[2]);
        if (firm <= 0) {
            L[body] = up;
            return L;
        }
        double[][] G = L.clone();
        G[body] = local(b, b[9], b[10], b[11] + over[2]);
        ground(full, G);
        if (firm >= 1) return G;
        L[body] = up;
        for (int i = 0; i < L.length; i++) if (G[i] != L[i]) L[i] = local(slerp(L[i], G[i], firm), L[i][9] + (G[i][9] - L[i][9]) * firm, L[i][10] + (G[i][10] - L[i][10]) * firm, L[i][11] + (G[i][11] - L[i][11]) * firm);
        return L;
    }
    private void ground(double[][] full, double[][] L) {
        double[][] A = adult.bones(full), m = bones(L);
        double[] stood = new double[4], want = new double[4];
        for (int i = 0; i < 4; i++) {
            int e = bone(HOLDS[i]);
            stood[i] = height(adult, A, e);
            want[i] = stands[i] * (i < 2 ? foot : palm) + (stood[i] - stands[i]) * leg;
        }
        double feet = (want[0] - height(this, m, bone(HOLDS[0])) + want[1] - height(this, m, bone(HOLDS[1]))) / 2;
        double lay = lowest(adult.points, A, trunk), lies = lowest(points, m, trunk), lying = WyvernShape.smooth((5 - lay) / 3.5);
        L[body] = local(L[body], L[body][9], L[body][10] + feet + (lay * .8 * ratio - lies - feet) * lying, L[body][11]);
        for (int i = 0; i < 4; i++) {
            double off = i < 2 ? 0 : WyvernShape.smooth((stood[i] - stands[i] - 14) / 14); // a hand it has raised stays where it is
            double by = (want[i] - joint(L, bone(HOLDS[i]))[1]) * (1 - off);
            if (Math.abs(by) > .01) hold(L, i, new double[]{0, by, 0});
        }
        rest(A, L);
        trail(A, L);
    }
    /** A thicker and longer tail is still carried clear of the ground, where the adult's is. */
    private void trail(double[][] A, double[][] L) {
        double least = Math.min(0, lowest(adult.points, A, brush)) - .1;
        for (int k = 0; k < 3; k++) {
            double[][] m = bones(L);
            double low = 1e9;
            int at = 0;
            for (int i : brush) {
                double[] t = m[owner[i / 12]];
                double y = t[4] * points[i] + t[5] * points[i + 1] + t[6] * points[i + 2] + t[7];
                if (y >= low) continue;
                low = y;
                at = owner[i / 12];
            }
            if (low >= least) return;
            double[] from = joint(L, tail[0]), to = joint(L, at);
            double angle = Math.min(.25, (least - low) / Math.max(8, Math.hypot(to[0] - from[0], to[2] - from[2])));
            for (int i = 0; i < 3; i++) tip(L, names[tail[i]], angle / 2);
        }
    }
    /** A head that lies on the ground lies on it at any size: the neck gives, and the head stays as it was. */
    private void rest(double[][] A, double[][] L) {
        if (height(adult, A, head) > adult.pivot[head][1] + 8) return;
        double lay = lowest(adult.points, A, skull);
        if (lay > 7) return;
        for (int k = 0; k < 4; k++) {
            double d = Math.max(0, lay) * brow * WyvernShape.smooth((7 - lay) / 4) - lowest(points, bones(L), skull), up = d > 0 ? d : d * WyvernShape.smooth((4 - lay) / 3);
            if (Math.abs(up) < .05) return;
            double[] lies = turned(L, head), a = joint(L, neck[0]), e = minus(joint(L, head), a), side = unit(new double[]{e[2], 0, -e[0]});
            double angle = Math.clamp(up / Math.max(6, Math.hypot(e[0], e[2])), -.5, .5);
            for (int i = 0; i < 2; i++) swing(L, neck[i], about(side, -angle * .55));
            L[head] = local(mul(transpose(turned(L, parent[head])), lies), L[head][9], L[head][10], L[head][11]);
        }
    }
    private static double height(WyvernModel model, double[][] m, int bone) {
        double[] t = m[bone], p = model.pivot[bone];
        return t[4] * p[0] + t[5] * p[1] + t[6] * p[2] + t[7];
    }
    private double lowest(float[] points, double[][] m, int[] corners) {
        double low = 1e9;
        for (int i : corners) {
            double[] t = m[owner[i / 12]];
            low = Math.min(low, t[4] * points[i] + t[5] * points[i + 1] + t[6] * points[i + 2] + t[7]);
        }
        return low;
    }

    private static Channel channel(JsonObject c, String key) {
        if (!c.has(key)) return null;
        JsonArray a = c.getAsJsonArray(key);
        return new Channel(floats(a.get(0).getAsJsonArray()), floats(a.get(1).getAsJsonArray()));
    }
    private static double[] doubles(JsonArray a) {
        double[] o = new double[a.size()];
        for (int i = 0; i < o.length; i++) o[i] = a.get(i).getAsDouble();
        return o;
    }
    private static float[] floats(JsonArray a) {
        float[] o = new float[a.size()];
        for (int i = 0; i < o.length; i++) o[i] = a.get(i).getAsFloat();
        return o;
    }
    private static int[] ints(JsonArray a) {
        int[] o = new int[a.size()];
        for (int i = 0; i < o.length; i++) o[i] = a.get(i).getAsInt();
        return o;
    }
    private static double[][] rows(JsonArray a) {
        double[][] o = new double[a.size()][];
        for (int i = 0; i < o.length; i++) o[i] = doubles(a.get(i).getAsJsonArray());
        return o;
    }
    private static double[] flat(JsonArray a) { return Arrays.stream(rows(a)).flatMapToDouble(Arrays::stream).toArray(); }

    public int bone(String name) { return Objects.requireNonNull(index.get(name), name); }
    public boolean jointed(String bone) { return index.containsKey(bone); }
    public boolean has(String clip) { return clips.containsKey(clip); }

    // ---- turns

    private static double[] mul(double[] a, double[] b) {
        double[] o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
        return o;
    }
    private static double[] transpose(double[] a) { return new double[]{a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8]}; }
    /** Rz * Ry * Rx, in degrees. */
    static double[] euler(double x, double y, double z) {
        double a = Math.sin(x * D), A = Math.cos(x * D), b = Math.sin(y * D), B = Math.cos(y * D), c = Math.sin(z * D), C = Math.cos(z * D);
        return new double[]{C * B, C * b * a - c * A, C * b * A + c * a, c * B, c * b * a + C * A, c * b * A - C * a, -b, B * a, B * A};
    }
    private static double[] euler(double[] v) { return euler(v[0], v[1], v[2]); }
    static double[] toQ(double[] m) {
        double t = m[0] + m[4] + m[8], s;
        if (t > 0) {
            s = Math.sqrt(t + 1) * 2;
            return new double[]{(m[7] - m[5]) / s, (m[2] - m[6]) / s, (m[3] - m[1]) / s, s / 4};
        }
        if (m[0] > m[4] && m[0] > m[8]) {
            s = Math.sqrt(1 + m[0] - m[4] - m[8]) * 2;
            return new double[]{s / 4, (m[1] + m[3]) / s, (m[2] + m[6]) / s, (m[7] - m[5]) / s};
        }
        if (m[4] > m[8]) {
            s = Math.sqrt(1 + m[4] - m[0] - m[8]) * 2;
            return new double[]{(m[1] + m[3]) / s, s / 4, (m[5] + m[7]) / s, (m[2] - m[6]) / s};
        }
        s = Math.sqrt(1 + m[8] - m[0] - m[4]) * 2;
        return new double[]{(m[2] + m[6]) / s, (m[5] + m[7]) / s, s / 4, (m[3] - m[1]) / s};
    }
    static double[] fromQ(double[] q) {
        double x = q[0], y = q[1], z = q[2], w = q[3];
        return new double[]{1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w), 2 * (x * y + z * w), 1 - 2 * (x * x + z * z),
                2 * (y * z - x * w), 2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)};
    }
    private static double[] slerp(double[] A, double[] B, double t) {
        if (t <= 0) return A;
        if (t >= 1) return B;
        double[] a = toQ(A), b = toQ(B), o = new double[4];
        double d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3], sign = d < 0 ? -1 : 1;
        d *= sign;
        if (d > .99999) return B;
        double h = Math.acos(d), s = Math.sin(h), u = Math.sin((1 - t) * h) / s, v = Math.sin(t * h) / s * sign;
        for (int i = 0; i < 4; i++) o[i] = a[i] * u + b[i] * v;
        return fromQ(o);
    }
    private static double[] local(double[] turn, double x, double y, double z) {
        double[] o = Arrays.copyOf(turn, 12);
        o[9] = x;
        o[10] = y;
        o[11] = z;
        return o;
    }

    // ---- poses

    /** Every bone's local transform for a flying body. */
    public double[][] pose(WyvernPose p) {
        double[][] L = new double[names.length][];
        double[] b = euler(p.rot), c = euler(p.chest);
        L[body] = local(b, p.pos[0] * unit, p.pos[1] * unit, p.pos[2] * unit);
        L[chest] = local(c, 0, 0, 0);
        L[pelvis] = local(euler(p.pelvis), 0, 0, 0);
        double[] W = mul(b, c);
        for (int i = 0; i < 5; i++) {
            double[] l = mul(slerp(I3, air[neck[i]], p.nf), euler(p.np[i], p.ny[i], p.nr[i]));
            L[neck[i]] = local(l, 0, 0, 0);
            W = mul(W, l);
        }
        double[] h = mul(transpose(W), euler(p.head));
        L[head] = local(p.headw < 1 ? slerp(I3, h, p.headw) : h, 0, 0, 0);
        L[jaw] = local(euler(-p.jaw, 0, 0), 0, 0, 0);
        int split = tail.length / 7; // a longer tail bends by the same seven, each over as many joints
        for (int i = 0; i < tail.length; i++) L[tail[i]] = local(mul(slerp(I3, air[tail[i]], p.tf), euler(p.tp[i / split] / split, p.ty[i / split] / split, 0)), 0, 0, 0);
        for (int s = 0; s < 2; s++) {
            int q = s == 0 ? 1 : -1;
            int[] limb = limbs[s];
            for (int i = 0; i < 4; i++) {
                double[] l = slerp(I3, air[limb[i]], p.tuck);
                if (i < 3) l = mul(l, euler(p.leg[i] + p.legs[s][i], 0, 0));
                if (i == 0 && p.leg[3] != 0) l = mul(euler(0, p.leg[3], 0), l);
                L[limb[i]] = local(l, 0, 0, 0);
            }
            wing(L, limb, 4, q, tops == null ? p.wing[s] : p.under[s], LOWER, tops == null ? 0 : p.cross, true);
            if (tops != null) wing(L, tops[s], 0, q, p.wing[s], UPPER, p.cross, false);
        }
        for (int i = 0; i < L.length; i++) if (L[i] == null) L[i] = local(euler(rest[i]), 0, 0, 0);
        fins(L, p.vane);
        if (hood != null) L[hood.drive] = local(I3, 0, 10 * unit * p.vane, 0);
        return L;
    }
    /** What each pair of four adds to its stroke to open the X: flap, sweep and spread. */
    private static final double[] UPPER = {30, -7, .25}, LOWER = {-23, -13, .55};
    /** One wing; {@code at} is where its arm is among the bones given, {@code hand} whether it has one to stand on. */
    private void wing(double[][] L, int[] limb, int at, int q, double[] g, double[] apart, double cross, boolean hand) {
        double[] C = air[limb[at + 4]] == null ? I3 : air[limb[at + 4]];
        double flap = g[WyvernPose.FLAP] + apart[0] * cross, sweep = g[WyvernPose.SWEEP] + apart[1] * cross, wide = g[WyvernPose.SPREAD] + apart[2] * cross;
        L[limb[at]] = local(mul(mul(euler(0, 0, q * flap), euler(0, -q * sweep, 0)), euler(g[WyvernPose.TWIST], 0, 0)), 0, 0, 0);
        L[limb[at + 1]] = local(euler(0, q * g[WyvernPose.ELBOW], q * g[WyvernPose.FORE]), 0, 0, 0);
        L[limb[at + 2]] = local(euler(0, -q * g[WyvernPose.WRIST], q * g[WyvernPose.HAND]), 0, 0, 0);
        L[limb[at + 3]] = local(euler(hand ? g[WyvernPose.CLAW] : 0, 0, 0), 0, 0, 0);
        L[limb[at + 4]] = local(C, 0, 0, 0);
        for (int i = 0; i < 4; i++) {
            L[limb[at + 5 + i * 2]] = local(mul(transpose(C), euler(0, -q * (g[WyvernPose.CLOSE] * CLOSE_A[i] - wide * spread[i]), 0)), 0, 0, 0);
            L[limb[at + 6 + i * 2]] = local(euler(0, -q * g[WyvernPose.CLOSE] * CLOSE_B[i], q * g[WyvernPose.TIP]), 0, 0, 0);
        }
    }
    private void fins(double[][] L, double open) {
        for (int i = 0; i < L.length; i++) if (vanes[i] != null) L[i] = local(slerp(vanes[i], I3, open), 0, 0, 0);
    }

    /** Some bones part of the way to where another pose has them. */
    static void near(double[][] L, double[][] other, double t, int... bones) {
        for (int b : bones) L[b] = blend(new double[][]{L[b]}, new double[][]{other[b]}, t)[0];
    }
    boolean hooded() { return hood != null; }
    /** How far open its hood is asked to be: 0 lies along the neck, 1 is all of it. */
    double hood(double[][] L) { return L[hood.drive][10] / (10 * unit); }
    void hood(double[][] L, double open) {
        L[hood.drive] = L[hood.drive].clone();
        L[hood.drive][10] = open * 10 * unit;
    }
    /** The hood, as far open as its own bone says and wherever the neck and the head have got to. */
    private void unfold(double[][] L) {
        Hood H = hood;
        double[] n = L[neck[4]], back = new double[3];
        double open = L[H.drive][10] / (10 * unit);
        for (int i = 0; i < 3; i++) back[i] = H.at[i] - n[i] * H.nape[0] - n[3 + i] * H.nape[1] - n[6 + i] * H.nape[2];
        double[] to = unit(back), a = cross(H.axis, to);
        double l = Math.sqrt(dot(a, a));
        double[] along = l < 1e-6 ? I3 : about(unit(a), Math.atan2(l, dot(H.axis, to)));
        L[H.bone] = local(slerp(along, L[head], Math.clamp(open, 0, 1)), 0, 0, 0);
        for (int p = 0; p < H.petals.length; p++) {
            double x = Math.clamp(open * (1 + H.stagger) - H.stagger * H.order[p], -.05, 1.12);
            double[] m = beyond(H.shut[p], H.open[p], x);
            for (int i = 0; i < 9; i++) m[i] *= H.scale[i % 3] + (1 - H.scale[i % 3]) * x;
            L[H.petals[p]] = local(m, 0, 0, 0);
        }
    }
    /** As {@link #slerp}, and on past either end. */
    private static double[] beyond(double[] a, double[] b, double t) {
        double[] by = toQ(mul(b, transpose(a)));
        double s = Math.sqrt(by[0] * by[0] + by[1] * by[1] + by[2] * by[2]);
        if (s < 1e-6) return b.clone();
        return mul(about(new double[]{by[0] / s, by[1] / s, by[2] / s}, 2 * Math.atan2(by[3] < 0 ? -s : s, Math.abs(by[3])) * t), a);
    }

    /** Every bone's local transform at a moment of a clip. */
    public double[][] clip(String name, double t) {
        Track[] tracks = Objects.requireNonNull(clips.get(name), name);
        double[][] L = new double[names.length][];
        double[] v = new double[9];
        for (int i = 0; i < L.length; i++) L[i] = local(i, sample(tracks[i], t, v));
        fins(L, STANDING);
        return L;
    }
    private static double[] sample(Track track, double t, double[] v) {
        Arrays.fill(v, 0, 6, 0);
        Arrays.fill(v, 6, 9, 1);
        if (track != null) {
            if (track.r != null) track.r.at(t, v, 0);
            if (track.p != null) track.p.at(t, v, 3);
            if (track.s != null) track.s.at(t, v, 6);
        }
        return v;
    }
    /** Turn, shift and size as the keyframes give them, on top of the bone at rest. */
    private double[] local(int bone, double[] v) {
        double[] m = euler(v[0] + rest[bone][0], v[1] + rest[bone][1], v[2] + rest[bone][2]);
        for (int i = 0; i < 9; i++) m[i] *= v[6 + i % 3];
        return local(m, v[3], v[4], v[5]);
    }

    /** An expression, as the keyframes of the bones in {@link #face}. */
    public double[][] expression(String name) {
        Track[] tracks = Objects.requireNonNull(clips.get("face_" + name), name);
        double[][] out = new double[face.length][];
        for (int i = 0; i < face.length; i++) out[i] = sample(tracks[face[i]], 0, new double[9]);
        return out;
    }
    /** Eases one expression towards another. */
    public static void towards(double[][] now, double[][] goal, double t) {
        for (int i = 0; i < now.length; i++) for (int c = 0; c < 9; c++) {
            double d = goal[i][c] - now[i][c];
            if (c < 3) d -= 360 * Math.rint(d / 360);
            now[i][c] += t * d;
        }
    }
    /** Puts an expression on a pose; {@code shut} closes the lids over it, 0 to 1. */
    public void wear(double[][] L, double[][] now, double[][] closed, double shut) {
        double[] v = new double[9];
        for (int i = 0; i < face.length; i++) {
            for (int c = 0; c < 9; c++) v[c] = now[i][c] + (lid[face[i]] ? shut * (closed[i][c] - now[i][c]) : 0);
            L[face[i]] = local(face[i], v);
        }
    }
    /** Its eyes drawn in as the lids close over them, for one whose are large. */
    void narrow(double[][] L, double shut) {
        for (int b : face) if (names[b].matches("(eye|pupil).*")) {
            double[] l = L[b] = L[b].clone();
            for (int i = 0; i < 9; i++) l[i] *= 1 - .22 * shut;
        }
    }

    public static double[][] blend(double[][] a, double[][] b, double t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        double[][] o = new double[a.length][];
        for (int i = 0; i < o.length; i++) o[i] = local(slerp(a[i], b[i], t), a[i][9] + (b[i][9] - a[i][9]) * t,
                a[i][10] + (b[i][10] - a[i][10]) * t, a[i][11] + (b[i][11] - a[i][11]) * t);
        return o;
    }

    /** Walking under whatever the neck and the head are at: the rest of the body takes the step, by this share. */
    public double[][] stepping(double[][] act, double[][] step, double share) {
        double[][] o = blend(act, step, share).clone();
        for (int i = 0; i < o.length; i++) if (ofNeck(i)) o[i] = act[i];
        return o;
    }
    boolean ofNeck(int bone) {
        for (int b = bone, root = bone("neck_1"); b >= 0; b = parent[b]) if (b == root) return true;
        return false;
    }

    /** How much of a turn each joint from the neck's root to the head takes, of what is left when it is its go. The last takes the rest. */
    private static final double[] BEND = {.17, .2, .25, .33, .5, 1};
    private double[] turned(double[][] L, int bone) {
        double[] m = I3;
        for (int b = bone; b >= 0; b = parent[b]) m = mul(L[b], m);
        return m;
    }
    /** Which way it would blow: between its upper jaw and its lower one, in the model's space. */
    double[] blown(double[][] L) {
        double[] h = turned(L, head), j = turned(L, jaw);
        return unit(new double[]{-h[2] - j[2], -h[5] - j[5], -h[8] - j[8]});
    }
    /** Bends the neck until it would blow this way. {@code share} of the way there, for easing in and out. */
    public void aim(double[][] L, double[] way, double share) {
        double[] from = blown(L), axis = cross(from, way);
        double s = Math.sqrt(dot(axis, axis)), angle = Math.atan2(s, dot(from, way)) * share;
        if (s < 1e-5 || angle < 1e-4) return;
        double[] goal = apply(about(unit(axis), angle), from);
        for (int i = 0; i < 6; i++) {
            int b = i < 5 ? neck[i] : head;
            double[] now = blown(L), a = cross(now, goal);
            double l = Math.sqrt(dot(a, a));
            if (l < 1e-6) return;
            // a turn in the model's space, taken into the joint's own
            double[] over = turned(L, parent[b]), t = mul(mul(transpose(over), about(unit(a), Math.atan2(l, dot(now, goal)) * BEND[i])), over);
            L[b] = local(mul(t, L[b]), L[b][9], L[b][10], L[b][11]);
        }
    }
    /** Leans the head to a side and lets the jaw hang, in radians, over whatever they were doing. */
    void express(double[][] L, double lean, double open) {
        if (lean != 0) L[head] = local(mul(L[head], euler(0, 0, Math.toDegrees(lean))), L[head][9], L[head][10], L[head][11]);
        if (open != 0) L[jaw] = local(mul(L[jaw], euler(-Math.toDegrees(open), 0, 0)), L[jaw][9], L[jaw][10], L[jaw][11]);
    }
    private static double[] about(double[] axis, double angle) {
        double k = Math.sin(angle / 2);
        return fromQ(new double[]{axis[0] * k, axis[1] * k, axis[2] * k, Math.cos(angle / 2)});
    }
    private static double[] apply(double[] m, double[] v) {
        return new double[]{m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
    }

    // ---- placing

    /** Every bone's 3x4 matrix in the model's space, the wing skin stretched over its fingers included. */
    public double[][] place(double[][] L) {
        if (hood != null) unfold(L);
        double[][] m = bones(L);
        for (Skin k : skins) stretch(m, k);
        return m;
    }
    private double[][] bones(double[][] L) {
        double[][] m = new double[L.length][];
        for (int i = 0; i < L.length; i++) {
            double[] own = own(L, i);
            m[i] = parent[i] < 0 ? own : compose(m[parent[i]], own);
        }
        return m;
    }
    private double[] own(double[][] L, int i) {
        double[] l = L[i], p = pivot[i];
        return new double[]{l[0], l[1], l[2], p[0] + l[9] - l[0] * p[0] - l[1] * p[1] - l[2] * p[2],
                    l[3], l[4], l[5], p[1] + l[10] - l[3] * p[0] - l[4] * p[1] - l[5] * p[2],
                l[6], l[7], l[8], p[2] + l[11] - l[6] * p[0] - l[7] * p[1] - l[8] * p[2]};
    }
    /** Where a joint is with the body posed so. */
    public double[] joint(double[][] L, int bone) {
        double[] m = own(L, bone);
        for (int b = parent[bone]; b >= 0; b = parent[b]) m = compose(own(L, b), m);
        return at(m, pivot[bone][0], pivot[bone][1], pivot[bone][2]);
    }

    // ---- standing on uneven ground

    /** Its four holds on the ground, right before left: the feet, and the hands of the wings. */
    public static final String[] HOLDS = {"foot_R", "foot_L", "wing_hand_R", "wing_hand_L"};

    /** Moves one hold by this much, the limb bending as it already does and the foot kept lying as it was. */
    public void hold(double[][] L, int which, double[] by) {
        String side = which % 2 == 0 ? "_R" : "_L";
        int end = bone(HOLDS[which]);
        double[] lies = turned(L, end), at = joint(L, end), goal = {at[0] + by[0], at[1] + by[1], at[2] + by[2]};
        if (which > 1) reach(L, bone("wing_arm" + side), bone("wing_forearm" + side), end, goal);
        else for (int i = 0; i < 3; i++) { // a leg has one joint more than it takes: the hip and the knee first, the ankle for the rest
            reach(L, bone("thigh" + side), bone("shin" + side), end, goal);
            reach(L, bone("shin" + side), bone("ankle" + side), end, goal);
        }
        L[end] = local(mul(transpose(turned(L, parent[end])), lies), L[end][9], L[end][10], L[end][11]);
    }
    private void reach(double[][] L, int upper, int lower, int end, double[] goal) {
        double[] a = joint(L, upper), b = joint(L, lower), c = joint(L, end), up = minus(a, b), down = minus(c, b), n = cross(up, down);
        double one = Math.sqrt(dot(up, up)), two = Math.sqrt(dot(down, down)), flat = Math.sqrt(dot(n, n));
        if (flat < 1e-6) return;
        double[] way = minus(goal, a);
        double far = Math.clamp(Math.sqrt(dot(way, way)), Math.abs(one - two) * 1.05 + .01, (one + two) * .99);
        double open = Math.acos(Math.clamp((one * one + two * two - far * far) / (2 * one * two), -1, 1)) - Math.atan2(flat, dot(up, down));
        swing(L, lower, about(unit(n), open));
        double[] now = minus(joint(L, end), a), axis = cross(now, way);
        double s = Math.sqrt(dot(axis, axis));
        if (s > 1e-6) swing(L, upper, about(unit(axis), Math.atan2(s, dot(now, way))));
    }
    /** Turns a joint by a turn given in the model's space. */
    private void swing(double[][] L, int bone, double[] turn) {
        double[] over = turned(L, parent[bone]);
        L[bone] = local(mul(mul(mul(transpose(over), turn), over), L[bone]), L[bone][9], L[bone][10], L[bone][11]);
    }
    private static double[] minus(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    /** Tips a joint of the neck or the tail; positive lifts what is behind it and lowers what is ahead. */
    public void tip(double[][] L, String bone, double angle) {
        int b = bone(bone);
        L[b] = local(mul(about(new double[]{1, 0, 0}, -angle), L[b]), L[b][9], L[b][10], L[b][11]);
    }
    private static double[] compose(double[] a, double[] b) {
        double[] o = new double[12];
        for (int r = 0; r < 12; r += 4) {
            for (int c = 0; c < 4; c++) o[r + c] = a[r] * b[c] + a[r + 1] * b[4 + c] + a[r + 2] * b[8 + c];
            o[r + 3] += a[r + 3];
        }
        return o;
    }
    public static double[] at(double[] m, double x, double y, double z) {
        return new double[]{m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
    }
    private static void stretch(double[][] m, Skin k) {
        int n = k.at.length;
        double[][] d = new double[n][];
        for (int i = 0; i < n; i++) d[i] = at(m[k.joints[i]], k.at[i][0], k.at[i][1], k.at[i][2]);
        double[] o = d[0], X, Y, Z;
        if (k.two) {
            X = new double[3];
            Y = new double[3];
            for (int j = 1; j < n; j++) for (int i = 0; i < 3; i++) {
                X[i] += (d[j][i] - o[i]) * k.inverse[j - 1][0];
                Y[i] += (d[j][i] - o[i]) * k.inverse[j - 1][1];
            }
            Z = unit(cross(X, Y));
        } else {
            X = unit(less(d[1], o));
            double[] side = new double[3];
            for (int j = 2; j < n; j++) {
                double[] f = less(d[j], o);
                double e = dot(f, X);
                for (int i = 0; i < 3; i++) side[i] += f[i] - X[i] * e;
            }
            Z = unit(cross(X, side));
            Y = cross(Z, X);
            double a = 0, b = 0;
            for (int j = 2; j < n; j++) {
                a += dot(less(d[j], o), Y) * k.across[j];
                b += k.across[j] * k.across[j];
            }
            for (int i = 0; i < 3; i++) {
                Y[i] *= a / b;
                X[i] *= k.longer;
            }
        }
        double[] p = k.from, out = new double[12];
        for (int i = 0; i < 3; i++) {
            out[i * 4] = X[i];
            out[i * 4 + 1] = Y[i];
            out[i * 4 + 2] = Z[i] * k.thick;
            out[i * 4 + 3] = o[i] - X[i] * p[0] - Y[i] * p[1] - Z[i] * k.thick * p[2];
        }
        m[k.bone] = out;
    }
    private static double[] less(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
    private static double[] unit(double[] a) {
        double l = Math.sqrt(dot(a, a));
        if (l == 0) l = 1;
        return new double[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
