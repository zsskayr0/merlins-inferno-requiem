package dev.zsskayr.merlins_inferno.client.scene;

import static dev.zsskayr.merlins_inferno.client.scene.Skeleton.at;

import dev.zsskayr.merlins_inferno.client.scene.Actor.Solid;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernBody;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Figure;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Grounds;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Land;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Scene;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import dev.zsskayr.merlins_inferno.entity.creature.scene.WyvernBreed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Plays a scene with two of them on some ground and looks for whatever goes into something else. */
final class DuetTrial {
    record Hit(String what, double deep, double time) {}
    /** {@code into}: the deepest that one of them goes into the other, {@code wall} into what stands there and {@code floor} into the ground, each in blocks. {@code jump}: blocks a second. */
    record Found(double seconds, int bytes, long plans, long settles, Hit into, Hit wall, Hit floor, Hit jump) {}

    /** One that is in it. */
    record Who(Breed breed, boolean female, double days) {
        static Who of(String it) {
            String[] w = it.split(":");
            return new Who(Breed.of(w[0]), w[1].startsWith("f"), Double.parseDouble(w[1].substring(1)));
        }
        String called() { return (breed.id().length() > 4 ? breed.id().substring(0, 3) + " " : "") + (female ? "f" : "m") + (int) days; }
        Figure figure() { return new Figure(breed, female, days); }
        Actor actor() { return Figures.actor(breed, female, days); }
    }
    static Found run(Scene scene, WyvernSpecies one, WyvernSpecies two, Grounds ground, int seed) {
        return run(scene, new Who(WyvernBreed.of(one), true, 50), new Who(WyvernBreed.of(two), one == two || seed % 2 == 0, 50), ground, seed);
    }
    /** Null when there is no place for it. */
    static Found run(Scene scene, Who one, Who two, Grounds ground, int seed) {
        Land land = ground.land(seed);
        Scene.Cast cast = Grounds.cast(scene, land, one.figure(), two.figure(), seed);
        if (cast == null) return null;
        long t0 = System.nanoTime();
        Take took = scene.take(cast);
        long t1 = System.nanoTime();
        if (took == null) return null;
        byte[] packed = took.packed();
        Take take = Take.unpacked(packed);
        Actor a = one.actor(), b = two.actor();
        Duet duet = new Duet(take, a, b);
        long t2 = System.nanoTime();
        duet.settle();
        long t3 = System.nanoTime();
        Hit into = new Hit("", 0, 0), wall = into, floor = into, jump = into;
        for (int f = 0; f < take.frames; f += 5) {
            Take.Moment[] s = {take.at(0, f), take.at(1, f)};
            double[][][] m = new double[2][][];
            for (int i = 0; i < 2; i++) m[i] = duet.who[i].model.bones(duet.pose(i, s[i], f, null));
            // a wyvern has every face that it is told to make
            for (int i = 0; i < 2; i++) if (duet.who[i].of instanceof WyvernBody w) for (var face : s[i].faces) w.body.expression(face.what());
            Hit deep = into(duet.who, s, m, f / 20.0);
            if (deep.deep > into.deep) into = deep;
            for (int i = 0; i < 2; i++) {
                Body M = duet.who[i].of;
                for (int q = 0; q < M.owner.length; q += 3) {
                    String n = M.model.names[M.owner[q]];
                    if (M.soft[q] || n.matches("(skin|finger|top|horn|web|petal).*")) continue;
                    double[] p = duet.who[i].toScene(s[i], at(m[i][M.owner[q]], M.points[q * 12], M.points[q * 12 + 1], M.points[q * 12 + 2]));
                    double g = p[1] - land.floor(p[0], p[2]), thing = land.thing(p[0], p[2]), under = thing - g;
                    if (under <= 0) continue;
                    double x = p[0] - Math.floor(p[0]), z = p[2] - Math.floor(p[2]), d = Math.min(under, 1.5);
                    double[][] ways = {{1, 0, 1 - x}, {-1, 0, x}, {0, 1, 1 - z}, {0, -1, z}};
                    for (double[] w : ways) for (int c = 0; c < 2; c++) if (land.top(p[0] + w[0] * (c + 1), p[2] + w[1] * (c + 1)) <= Math.max(p[1], land.floor(p[0], p[2]) + .05)) {
                        d = Math.min(d, w[2] + c);
                        break;
                    }
                    if (thing > 0 && d > wall.deep) wall = new Hit(n + "AB".charAt(i), d, f / 20.0);
                    if (thing == 0 && d > floor.deep) floor = new Hit(n + "AB".charAt(i), d, f / 20.0);
                }
            }
        }
        for (int i = 0; i < 2; i++) for (int f = 1; f < take.frames; f++) {
            double fast = Math.hypot(take.number(i, Take.X, f) - take.number(i, Take.X, f - 1), take.number(i, Take.Z, f) - take.number(i, Take.Z, f - 1)) * 20;
            if (fast > jump.deep) jump = new Hit("" + "AB".charAt(i), fast, f / 20.0);
        }
        return new Found(take.frames / 20.0, packed.length, (t1 - t0) / 1_000_000, (t3 - t2) / 1_000_000, into, wall, floor, jump);
    }

    /** How deep the skin of each goes into the other, bone by bone, in blocks. */
    static Hit into(Actor[] who, Take.Moment[] s, double[][][] m, double time) {
        Hit most = new Hit("", 0, time);
        List<Map<Solid, double[]>> mids = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Map<Solid, double[]> own = new HashMap<>();
            for (Solid o : who[i].solid()) own.put(o, who[i].toScene(s[i], at(m[i][o.bone()], o.mid()[0], o.mid()[1], o.mid()[2])));
            mids.add(own);
        }
        for (int i = 0; i < 2; i++) {
            Actor a = who[i], b = who[1 - i];
            for (Solid x : a.solid()) for (Solid y : b.solid()) {
                double[] p = mids.get(i).get(x), q = mids.get(1 - i).get(y);
                if (Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2])) > x.round() * a.k + y.round() * b.k) continue;
                double[] e = m[1 - i][y.bone()];
                for (double[] v : x.skin()) {
                    double[] w = b.toOwn(s[1 - i], a.toScene(s[i], at(m[i][x.bone()], v[0], v[1], v[2])));
                    double[] g = {w[0] - e[3], w[1] - e[7], w[2] - e[11]}, l = {e[0] * g[0] + e[4] * g[1] + e[8] * g[2], e[1] * g[0] + e[5] * g[1] + e[9] * g[2], e[2] * g[0] + e[6] * g[1] + e[10] * g[2]};
                    double d = y.deep(l) * b.k;
                    if (d > most.deep) most = new Hit(x.name() + "AB".charAt(i) + "/" + y.name(), d, time);
                }
            }
        }
        return most;
    }

    /** {@code -Dseeds}: how many of each; {@code -Dscenes} and {@code -Dgrounds}: only those; {@code -Dpairs="krandal:m260+hyde:f25 ..."}: these two, or else all wyverns, or with {@code -Dhyde=true} the {@code -Dhydes}. */
    public static void main(String... args) {
        int seeds = Integer.getInteger("seeds", 1);
        String only = System.getProperty("scenes", "PLAY SLEEP CONSOLE ASK"), grounds = System.getProperty("grounds", "FLAT SLOPE HILLS TREES HOLLOW");
        record Try(Scene scene, Grounds ground, Who a, Who b, int seed) {}
        List<Try> all = new ArrayList<>();
        List<String> hydes = List.of(System.getProperty("hydes", "m25 f25 m90 f45").split(" "));
        for (Scene s : Scene.values()) if (only.contains(s.name())) for (Grounds g : Grounds.values()) if (grounds.contains(g.name())) for (int i = 1; i <= seeds; i++) {
            int seed = i;
            if (System.getProperty("pairs") != null) for (String pair : System.getProperty("pairs").split(" ")) all.add(new Try(s, g, Who.of(pair.split("\\+")[0]), Who.of(pair.split("\\+")[1]), seed));
            else if (!Boolean.getBoolean("hyde")) for (WyvernSpecies a : WyvernSpecies.values()) for (WyvernSpecies b : WyvernSpecies.values())
                all.add(new Try(s, g, new Who(WyvernBreed.of(a), true, 50), new Who(WyvernBreed.of(b), a == b || seed % 2 == 0, 50), seed));
            else for (String a : hydes) for (String b : hydes) all.add(new Try(s, g, Who.of("hyde:" + a), Who.of("hyde:" + b), seed));
        }
        Map<String, double[]> sums = new java.util.TreeMap<>();
        all.parallelStream().forEach(t -> {
            String line = t.scene + " " + t.a.called() + "+" + t.b.called() + " " + t.ground + t.seed + " ";
            Found f = null;
            try {
                f = run(t.scene, t.a, t.b, t.ground, t.seed);
                line += f == null ? "NONE" : "%.0fs %dkB plan %dms settle %dms".formatted(f.seconds, f.bytes / 1024, f.plans, f.settles) + say(" into", f.into, .15) + say(" wall", f.wall, .3) + say(" floor", f.floor, .35) + say(" jump", f.jump, 13.5);
            } catch (Throwable e) {
                line += "ERROR " + e + " " + java.util.Arrays.stream(e.getStackTrace()).limit(5).toList();
            }
            synchronized (sums) {
                double[] v = sums.computeIfAbsent(t.scene + " " + t.ground, k -> new double[7]);
                v[0]++;
                if (f != null) {
                    v[1]++;
                    v[2] = Math.max(v[2], f.into.deep);
                    if (f.into.deep > .2) v[3]++;
                    v[4] = Math.max(v[4], f.plans);
                    v[5] += f.settles;
                    v[6] = Math.max(v[6], f.bytes / 1024.0);
                }
                if (line.contains("ERROR") || line.contains("NONE") || line.contains(" into") || line.contains("wall") || line.contains("floor") || line.contains("jump") || Boolean.getBoolean("all")) System.out.println(line);
            }
        });
        sums.forEach((k, v) -> System.out.printf("%-16s %3.0f of %3.0f, into %.2f (%.0f over .2), plan %.0fms, settle %.0fms, %.0fkB%n", k, v[1], v[0], v[2], v[3], v[4], v[5] / Math.max(1, v[1]), v[6]));
    }
    private static String say(String what, Hit h, double from) { return h.deep > from ? what + " %.2f %s@%.1f".formatted(h.deep, h.what, h.time) : ""; }
}
