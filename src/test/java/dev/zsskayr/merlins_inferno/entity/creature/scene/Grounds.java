package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;
import static dev.zsskayr.merlins_inferno.entity.creature.scene.Land.*;

import java.util.ArrayList;
import java.util.List;

/** Ground to try the scenes on, some of it hard, and two that stand about on it. */
public enum Grounds {
    FLAT, SLOPE, HILLS, TREES, HOLLOW;

    private static double chance(double i, double j, int seed) {
        double x = Math.sin((i + seed * 17.3) * 127.1 + (j - seed * 9.7) * 311.7) * 43758.5453;
        return x - Math.floor(x);
    }
    private static double noise(double x, double z, double wide, int seed) {
        x = x / wide + 50;
        z = z / wide + 50;
        double i = Math.floor(x), j = Math.floor(z), u = smooth(x - i), v = smooth(z - j);
        return lerp(lerp(chance(i, j, seed), chance(i + 1, j, seed), u), lerp(chance(i, j + 1, seed), chance(i + 1, j + 1, seed), u), v);
    }
    public Land land(int seed) {
        float[] height = new float[SIDE * SIDE], thing = new float[SIDE * SIDE];
        double turn = chance(3, 5, seed) * TAU;
        for (int j = 0; j < SIDE; j++) for (int i = 0; i < SIDE; i++) {
            double x = i - HALF + .5, z = j - HALF + .5;
            int c = j * SIDE + i;
            height[c] = switch (this) {
                case SLOPE -> Math.round((x * Math.cos(turn) + z * Math.sin(turn)) * .20 + (noise(x, z, 5, seed) - .5) * 1.1);
                case HILLS -> Math.round(noise(x, z, 13, seed) * 6.5 + noise(x + 90, z, 6, seed) * 1.6 - 4);
                case TREES -> Math.round((noise(x, z, 14, seed) - .5) * 1.6);
                default -> 0;
            };
            if (this != HOLLOW) continue;
            double a = Math.atan2(z, x), r = Math.hypot(x, z * 1.25), wide = 14.5 + (noise(Math.cos(a) * 9 + 30, Math.sin(a) * 9, 5, seed) - .5) * 6;
            if (r > wide) thing[c] = (float) Math.min(6, 2 + Math.floor((r - wide) * 1.3 + chance(i, j, seed) * 1.4));
        }
        if (this == TREES) {
            List<double[]> all = new ArrayList<>();
            for (int t = 0; t < 400 && all.size() < 34; t++) {
                double x = Math.floor(chance(t, 1, seed) * 64 - 32), z = Math.floor(chance(t, 2, seed) * 64 - 32);
                if (all.stream().anyMatch(p -> Math.hypot(p[0] - x, p[1] - z) <= 8.5)) continue;
                all.add(new double[]{x, z});
                thing[(int) (z + HALF) * SIDE + (int) x + HALF] = (float) (5 + Math.floor(chance(x, z, seed) * 3));
            }
        }
        return new Land(0, 0, 0, height, thing);
    }

    /** Two that stand there some way from each other, and their owner by them. */
    public static Scene.Cast cast(Scene scene, Land land, Figure a, Figure b, int seed) {
        boolean lies = (scene == Scene.SLEEP || scene == Scene.CONSOLE || scene == Scene.NEST || scene == Scene.TAIL) && seed % 2 == 0;
        String move = !lies ? "idle" : scene != Scene.CONSOLE ? "lie" : a.breed.moves.contains("sad_lie") ? "sad_lie" : a.breed.moves.contains("lie_chin") ? "lie_chin" : "lie";
        var one = Place.seek(0, 0, seed, 12, 400, (x, z, h) -> Place.fits(land, a, move, x, z, h, false));
        if (one.isEmpty()) return null;
        var A = one.getFirst();
        var two = Place.seek(A.x(), A.z(), seed + 3, Math.max(18, (a.length + b.length) * .75) + (scene.ordinal() > Scene.COURT.ordinal() ? 6 : 0), 500, (x, z, h) -> Math.hypot(x - A.x(), z - A.z()) < (a.length + b.length) * .5 + (scene.ordinal() > Scene.COURT.ordinal() ? 7 : 0) ? Place.NO : Place.fits(land, b, "idle", x, z, h, false));
        if (two.isEmpty()) return null;
        var B = two.get(Math.min(two.size() - 1, seed * 5));
        double[] owner = null;
        for (int i = 0; i < 60 && owner == null; i++) {
            double t = i * 2.4 + seed, r = Math.max(5, a.length * .5 + 2) + i % 4, x = A.x() + Math.sin(t) * r, z = A.z() + Math.cos(t) * r;
            if (land.room(x, z) > 1.2 && Math.hypot(x - B.x(), z - B.z()) > 4) owner = new double[]{x, z};
        }
        return new Scene.Cast(land, a, b, new double[]{A.x(), A.z(), A.h()}, new double[]{B.x(), B.z(), B.h()}, lies, owner, seed);
    }
}
