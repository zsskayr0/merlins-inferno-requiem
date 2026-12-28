package dev.zsskayr.merlins_inferno.client.scene;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Pools;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Scene;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The same for those in the lava: in lakes of any size, whether there is room, and whether one of the two goes into the other. */
final class LavaTrial {
    record Found(double seconds, int bytes, long plans, double[] size, boolean keeps, DuetTrial.Hit into, DuetTrial.Hit fast) {}

    static Found run(Scene scene, DuetTrial.Who one, DuetTrial.Who two, double wide, int deep, int rocks, int seed) {
        var cast = Pools.cast(one.figure(), two.figure(), wide, deep, rocks, seed);
        long t0 = System.nanoTime();
        Take took = scene.take(cast);
        long t1 = System.nanoTime();
        if (took == null) return null;
        byte[] packed = took.packed();
        Take take = Take.unpacked(packed);
        Duet duet = new Duet(take, one.actor(), two.actor());
        duet.settle();
        DuetTrial.Hit into = new DuetTrial.Hit("", 0, 0), fast = into;
        double[][] was = new double[2][];
        for (int f = 0; f < take.frames; f++) {
            Take.Moment[] s = {take.at(0, f), take.at(1, f)};
            for (int i = 0; i < 2; i++) {
                double[] at = {s[i].x(), s[i].y(), s[i].z()};
                if (was[i] != null) {
                    double v = Math.sqrt(Math.pow(at[0] - was[i][0], 2) + Math.pow(at[1] - was[i][1], 2) + Math.pow(at[2] - was[i][2], 2)) * 20;
                    if (v > fast.deep()) fast = new DuetTrial.Hit("" + "AB".charAt(i), v, f / 20.0);
                }
                was[i] = at;
            }
            if (Boolean.getBoolean("gap") && f % 20 == 0) {
                double[] on = dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.heading(s[0].heading(), 0);
                double x = s[1].x() - s[0].x(), z = s[1].z() - s[0].z();
                System.out.printf("%d: %.1f ahead %.1f right %.1f over, turned %.2f | ", f / 20, x * on[0] + z * on[2], -x * on[2] + z * on[0], s[1].y() - s[0].y(), dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.wrap(s[1].heading() - s[0].heading()));
            }
            if (f % 5 > 0) continue;
            double[][][] m = new double[2][][];
            for (int i = 0; i < 2; i++) m[i] = duet.who[i].model.bones(duet.pose(i, s[i], f, null));
            var deepest = DuetTrial.into(duet.who, s, m, f / 20.0);
            if (deepest.deep() > into.deep()) into = deepest;
        }
        return new Found(take.frames / 20.0, packed.length, (t1 - t0) / 1_000_000, Pools.size(took, cast), Pools.keeps(took, cast), into, fast);
    }

    /** {@code -Dtries="TAG krandal:m260+krandal:f260;..."}, {@code -Dwides}, {@code -Dseeds}, {@code -Drocks}, {@code -Ddeep}. */
    public static void main(String... args) {
        record Try(Scene scene, String pair, double wide, int seed) {}
        List<Try> all = new ArrayList<>();
        for (String line : System.getProperty("tries").split(";")) {
            String[] w = line.trim().split(" ");
            for (int i = 1; i < w.length; i++) for (String wide : System.getProperty("wides", "60").split(" ")) for (int s = 1; s <= Integer.getInteger("seeds", 1); s++) all.add(new Try(Scene.valueOf(w[0]), w[i], Double.parseDouble(wide), s));
        }
        Map<String, double[]> sums = new TreeMap<>();
        all.parallelStream().forEach(t -> {
            String line = t.scene + " " + t.pair + " " + (int) t.wide + "m " + t.seed + " ";
            Found f = null;
            try {
                f = run(t.scene, DuetTrial.Who.of(t.pair.split("\\+")[0]), DuetTrial.Who.of(t.pair.split("\\+")[1]), t.wide, Integer.getInteger("deep", 10), Integer.getInteger("rocks", 0), t.seed);
                line += f == null ? "NONE" : "%.0fs %dkB plan %dms, %.0f by %.0f m, %.1f m down, %.1f m up, into %.2f %s@%.1f, fastest %.1f %s@%.1f%s".formatted(f.seconds, f.bytes / 1024, f.plans, f.size[0], f.size[1], f.size[2], f.size[3],
                        f.into.deep(), f.into.what(), f.into.time(), f.fast.deep(), f.fast.what(), f.fast.time(), f.keeps ? "" : " OUT OF IT");
            } catch (Throwable e) {
                line += "ERROR " + e + " " + java.util.Arrays.stream(e.getStackTrace()).limit(6).toList();
            }
            synchronized (sums) {
                double[] v = sums.computeIfAbsent(t.scene + " " + t.pair + " " + (int) t.wide + "m", k -> new double[4]);
                v[0]++;
                if (f != null) {
                    v[1]++;
                    v[2] = Math.max(v[2], f.into.deep());
                    v[3] = Math.max(v[3], f.plans);
                }
                if (line.contains("ERROR") || !Boolean.getBoolean("brief")) System.out.println(line);
            }
        });
        sums.forEach((k, v) -> System.out.printf("%-34s %3.0f of %3.0f, into %.2f m, plan %.0f ms%n", k, v[1], v[0], v[2], v[3]));
    }
}
