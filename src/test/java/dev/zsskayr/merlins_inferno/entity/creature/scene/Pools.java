package dev.zsskayr.merlins_inferno.entity.creature.scene;

import java.util.Random;

/** Lakes of lava to try a scene in: the two of them anywhere in it, at any depth and facing any way. */
public final class Pools {
    private Pools() {}

    /** Round, so wide from its middle to its shore and so deep, with some rocks in it. Null when there is no place for it. */
    public static Take take(Scene scene, Figure a, Figure b, double wide, int deep, int rocks, int seed) {
        Scene.Cast cast = cast(a, b, wide, deep, rocks, seed);
        return scene.take(cast);
    }
    public static Scene.Cast cast(Figure a, Figure b, double wide, int deep, int rocks, int seed) {
        Random random = new Random(seed * 7919L + 13);
        double[][] at = new double[rocks][];
        for (int i = 0; i < rocks; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = wide * Math.sqrt(random.nextDouble());
            at[i] = new double[]{Math.cos(turn) * out, Math.sin(turn) * out, 1 + random.nextDouble() * 3};
        }
        Pool pool = Pool.of(Math.min(Pool.MOST, (int) Math.ceil(24 + 2.6 * a.length)), (x, z) -> depth(x, z, wide, deep, at), 12);
        return new Scene.Cast(Land.lava(0, 40, 0, pool), a, b, place(random, a, pool, wide * .5), place(random, b, pool, Math.min(20, wide * .8)), false, null, seed);
    }
    private static int depth(int x, int z, double wide, int deep, double[][] rocks) {
        for (double[] r : rocks) if (Math.hypot(x - r[0], z - r[1]) < r[2]) return 0;
        double in = wide - Math.hypot(x, z);
        return in < 0 ? 0 : (int) Math.min(deep, 1 + in * 1.2);
    }
    private static double[] place(Random random, Figure f, Pool pool, double wide) {
        for (int i = 0; ; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = wide * Math.sqrt(random.nextDouble()), x = Math.cos(turn) * out, z = Math.sin(turn) * out, y = -(1.45 + random.nextDouble() * 6 * random.nextDouble()) * f.scale;
            if (pool.holds(x, z, y, f.scale) || i > 500) return new double[]{x, z, random.nextDouble() * Math.PI * 2, y};
        }
    }
    public static Take alone(Scene scene, Scene.Cast cast, int less) { return LavaScenes.alone(scene, cast, less); }
    /** Whether all of both stays where there is lava, and in the open. */
    public static boolean keeps(Take take, Scene.Cast cast) { return cast.land().pool.takes(LavaScenes.room(take, cast, false)); }
    /** How far it goes from one side to the other, along and across, in blocks. */
    public static double[] size(Take take, Scene.Cast cast) {
        double[] low = {9e9, 9e9, 0, 0}, high = {-9e9, -9e9, 0, 0};
        for (double[] p : LavaScenes.room(take, cast, false)) for (int i = 0; i < 4; i++) {
            low[i] = Math.min(low[i], p[i]);
            high[i] = Math.max(high[i], p[i]);
        }
        return new double[]{high[0] - low[0] + 1, high[1] - low[1] + 1, -low[2], high[3]};
    }
}
