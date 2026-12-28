package dev.zsskayr.merlins_inferno.client.scene;

import dev.zsskayr.merlins_inferno.client.ages.CourserBodies;
import dev.zsskayr.merlins_inferno.client.ages.HydeBodies;
import dev.zsskayr.merlins_inferno.client.ages.KrandalBodies;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernBodies;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernBody;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Aim;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Figure;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Land;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import dev.zsskayr.merlins_inferno.entity.creature.scene.WyvernBreed;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntPredicate;

/** Takes what a scene has to know of a body from its model. */
final class Figures {
    static final Land FLAT = new Land(0, 0, 0, new float[Land.SIDE * Land.SIDE], new float[Land.SIDE * Land.SIDE]);

    interface Bodies { Body of(boolean female, double days); }
    interface Legs { double of(boolean female, double days); }
    /**
     * Where the bodies of a breed come from and how they are measured. {@code thicks}: the bones that say how thick its neck and its breast are; {@code trunk}: the bones its body, its
     * chest and its hips turn at, and how far from there each is taken; {@code neck}: what is measured as its neck; {@code sides}: whether its own kind lies in against its sides, which are then measured in every way they lie.
     */
    record Kind(Bodies bodies, Legs legs, String[] thicks, String[] trunk, double[] off, String neck, boolean rears, boolean sides) {}
    private static final Map<String, Kind> KINDS = Map.of("hyde", new Kind(HydeBodies::body, HydeBodies::leg, new String[]{"neck", "neck", "body"}, new String[]{"body", "neck", "tail"}, new double[]{0, -2, -1}, "neck", true, false),
            "krandal", new Kind(KrandalBodies::body, KrandalBodies::leg, new String[]{"neck", "nape", "body"}, new String[]{"body", "neck", "tail_01"}, new double[]{0, 2, -3}, "neck|nape", false, false),
            "courser", new Kind(CourserBodies::body, CourserBodies::leg, new String[]{"neck_1", "neck_2", "chest"}, new String[]{"body", "chest", "pelvis"}, new double[3], "neck_.*", false, true));
    private static Kind kind(Breed breed) {
        return breed instanceof WyvernBreed w ? new Kind((female, days) -> WyvernBodies.body(w.kind, female, days), (female, days) -> WyvernBodies.leg(w.kind, female, days), new String[]{"neck_1", "neck_2", "chest"},
                new String[]{"body", "chest", "pelvis"}, new double[3], "neck_.*", false, true) : KINDS.get(breed.id());
    }
    static Actor actor(Breed breed, boolean female, double days) { return new Actor(kind(breed).bodies.of(female, days), breed.size(female, days), breed.length()); }
    static Take.Moment still(double x, double z, double heading, String move, double time) {
        Take.Moment s = new Take.Moment(false);
        s.n[Take.X] = x;
        s.n[Take.Z] = z;
        s.n[Take.H] = heading;
        s.moves.add(new Take.Laid<>(move, 1, time));
        return s;
    }
    static double[][] posed(Actor a, Take.Moment s) {
        double[][] L = a.stance(s, FLAT, null).L();
        a.afloat(L, s, FLAT);
        return a.of instanceof WyvernBody w ? w.body.place(L) : a.model.bones(L); // the skins of a wyvern are stretched between its bones
    }
    private interface Each { void at(int bone, double[] p); }
    private static void each(Actor a, double[][] placed, Each each) { each(a, placed, q -> true, each); }
    private static void each(Actor a, double[][] placed, IntPredicate which, Each each) {
        Body m = a.of;
        for (int q = 0; q < m.owner.length; q++) if (which.test(q)) for (int i = q * 12; i < q * 12 + 12; i += 3) each.at(m.owner[q], Skeleton.at(placed[m.owner[q]], m.points[i], m.points[i + 1], m.points[i + 2]));
    }

    static Figure.Measures measure(Breed breed, boolean female, double days) {
        Actor a = actor(breed, female, days);
        Skeleton m = a.model;
        Body o = a.of;
        Kind kind = kind(breed);
        boolean heavy = !kind.sides;
        String[] thicks = kind.thicks;
        double[] trunk = new double[3], thick = new double[3], over = new double[breed.neck.length], wide = new double[2];
        for (int i = 0; i < 3; i++) trunk[i] = m.pivot[m.bone(kind.trunk[i])][2] + kind.off[i];
        for (int q = 0; q < o.owner.length; q++) if (heavy ? !o.soft[q] : !o.grows[q]) for (int i = q * 12; i < q * 12 + 12; i += 3) {
            for (int t = 0; t < 3; t++) if (o.owner[q] == m.bone(thicks[t])) thick[t] = Math.max(thick[t], Math.abs(o.points[i]));
            for (int n = 0; n < over.length; n++) if (o.owner[q] == m.bone(breed.neck[n]) && Math.abs(o.points[i]) < 1.6) over[n] = Math.max(over[n], o.points[i + 1] - m.pivot[o.owner[q]][1]);
        }
        Map<String, double[][]> joints = new HashMap<>(), prints = new HashMap<>(), hulls = new HashMap<>(), heads = new HashMap<>();
        Map<String, Figure.Side> sides = new HashMap<>();
        int necks = breed.neck.length;
        for (String move : breed.moves) {
            double[][] at = posed(a, still(0, 0, 0, move, 0)), out = new double[necks + 3 + tails(m)][];
            for (int i = 0; i < necks; i++) out[i] = joint(m, at, breed.neck[i]);
            out[necks] = joint(m, at, "head");
            out[necks + 1] = a.snout(at);
            out[necks + 2] = joint(m, at, "pelvis");
            for (int i = necks + 3; i < out.length; i++) out[i] = joint(m, at, i == necks + 3 && !m.jointed("tail_1") ? "tail" : "tail_" + (i - necks - 2));
            joints.put(move, out);
            heads.put(move, heads(a, at, kind.neck));
            if (breed.hulls.contains(move)) hulls.put(move, hull(a, at));
            if (!breed.prints.contains(move)) continue;
            double g = Figure.GRAIN / a.k;
            Map<Integer, double[]> cells = new TreeMap<>();
            each(a, at, (b, p) -> {
                int x = (int) Math.round(p[0] / g), z = (int) Math.round(p[2] / g);
                cells.merge(z * 1000 + x, new double[]{x * g, z * g, p[1]}, (u, v) -> u[2] <= v[2] ? u : v);
            });
            prints.put(move, cells.values().toArray(double[][]::new));
        }
        double hips = joints.get("idle")[necks + 2][2] + 1 / a.k;
        String[] gaits = {"walk", "run"};
        for (int g = 0; g < 2; g++) for (int i = 0; i < 6; i++) {
            int gait = g;
            each(a, posed(a, still(0, 0, 0, gaits[g], breed.seconds(gaits[g]) * i / 6)), (b, p) -> { if (p[2] < hips) wide[gait] = Math.max(wide[gait], Math.abs(p[0])); });
        }
        double rears = 0;
        if (kind.rears) {
            Take.Moment up = still(0, 0, 0, "idle", 0);
            up.n[Take.REAR] = 1;
            double[] front = new double[1];
            each(a, posed(a, up), q -> !o.soft[q] && m.names[o.owner[q]].matches("body|neck"), (b, p) -> front[0] = Math.min(front[0], p[2]));
            rears = -front[0];
        } else if (!heavy) {
            sides.put(Figure.FIRST, side(a, still(0, 0, 0, "lie", 0), -1));
            sides.put(Figure.SECOND, side(a, still(0, -.2, -.22, "lie", 0), 1));
            sides.put(Figure.THIRD, side(a, still(0, -.2, -.22, "idle", 0), 1));
        }
        return new Figure.Measures(a.stands, trunk, a.headWide, thick, over, wide, kind.legs.of(female, days), rears, joints, prints, sides, hulls, heads);
    }
    /** How far its neck and head go to a side and how high its neck is; its chin; and its cheeks. */
    static double[][] heads(Actor a, double[][] at, String necks) {
        double[] neck = new double[3];
        each(a, at, q -> !a.of.soft[q], (b, p) -> {
            if (a.model.names[b].matches("head|" + necks)) neck[0] = Math.max(neck[0], p[0]);
            if (a.model.names[b].matches(necks)) neck[1] = Math.max(neck[1], p[1]);
        });
        return new double[][]{neck, a.part(at, Aim.Part.CHIN, 1), a.part(at, Aim.Part.CHEEK, 1), a.part(at, Aim.Part.CHEEK, -1)};
    }
    /** The furthest of it to either side, cell by cell along it and up. */
    static double[][] hull(Actor a, double[][] at) {
        TreeMap<Integer, double[][]> cells = new TreeMap<>();
        each(a, at, q -> !a.of.soft[q], (b, p) -> {
            if (a.model.names[b].matches("(neck|nape|head|jaw|operculum|tail|fin_|ear).*")) return;
            double[][] far = cells.computeIfAbsent((int) Math.floor(p[2] / 2) * 1000 + (int) Math.floor(p[1] / 2), c -> new double[][]{p, p});
            if (p[0] < far[0][0]) far[0] = p;
            if (p[0] > far[1][0]) far[1] = p;
        });
        return cells.values().stream().flatMap(java.util.Arrays::stream).toArray(double[][]::new);
    }
    private static double[] joint(Skeleton m, double[][] at, String bone) {
        int b = m.bone(bone);
        return Skeleton.at(at[b], m.pivot[b][0], m.pivot[b][1], m.pivot[b][2]);
    }
    private static int tails(Skeleton m) {
        int n = 1;
        while (m.jointed("tail_" + (n + 1))) n++;
        return n;
    }
    private static Figure.Side side(Actor a, Take.Moment s, int way) {
        TreeMap<Integer, Double> far = new TreeMap<>();
        each(a, posed(a, s), (b, p) -> {
            if (a.model.names[b].matches("(neck|head|jaw|tail|horn|brow|eye|pupil|lid|hood|petal).*")) return;
            double[] w = a.toScene(s, p);
            far.merge((int) Math.floor(w[2] / Figure.Side.ALONG) * 1000 + (int) Math.floor(w[1] / Figure.Side.UP), w[0] * way / a.k, Math::max);
        });
        return new Figure.Side(far.keySet().stream().mapToInt(i -> i).toArray(), far.values().stream().mapToDouble(d -> d).toArray());
    }
}
