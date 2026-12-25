package dev.zsskayr.merlins_inferno.entity.wyvern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.world.phys.Vec3;

/**
 * The wing a wyvern holds over somebody, as it is drawn: the pieces its skin is stretched over, three corners each, and where whoever it
 * covers stands. All of it to its right, up and to its back, from its feet, for a body of size 1; the left wing is the same, mirrored.
 */
record WingCover(double right, double back, double[][] wing) {
    static WingCover of(JsonObject json) {
        JsonArray owner = json.getAsJsonArray("owner"), pieces = json.getAsJsonArray("wing");
        double[][] wing = new double[pieces.size()][9];
        for (int i = 0; i < wing.length; i++) for (int k = 0; k < 9; k++) wing[i][k] = pieces.get(i).getAsJsonArray().get(k).getAsDouble();
        return new WingCover(owner.get(0).getAsDouble(), owner.get(1).getAsDouble(), wing);
    }

    /** A place as that body has it, which stands at {@code feet}, faces {@code yaw} and covers to its right (1) or its left (-1). */
    static double[] seen(Vec3 at, Vec3 feet, double yaw, double size, int side) {
        double x = at.x - feet.x, z = at.z - feet.z, c = Math.cos(yaw), s = Math.sin(yaw);
        return Vec.of((x * c - z * s) / size * side, (at.y - feet.y) / size, (x * s + z * c) / size);
    }
    /** Where that body is to stand for whoever is at {@code owner} to be right under its wing. */
    Vec3 stands(Vec3 owner, double yaw, double size, int side) {
        double x = right * size * side, z = back * size, c = Math.cos(yaw), s = Math.sin(yaw);
        return new Vec3(owner.x - x * c - z * s, owner.y, owner.z + x * s - z * c);
    }
    /** How high the wing is over a place, seen so; NaN where there is none. */
    double roof(double x, double z) {
        double low = Double.NaN;
        for (double[] t : wing) {
            double d = (t[5] - t[8]) * (t[0] - t[6]) + (t[6] - t[3]) * (t[2] - t[8]);
            if (Math.abs(d) < 1e-9) continue;
            double u = ((t[5] - t[8]) * (x - t[6]) + (t[6] - t[3]) * (z - t[8])) / d, v = ((t[8] - t[2]) * (x - t[6]) + (t[0] - t[6]) * (z - t[8])) / d;
            if (u < -1e-9 || v < -1e-9 || u + v > 1 + 1e-9) continue;
            double y = u * t[1] + v * t[4] + (1 - u - v) * t[7];
            if (!(low <= y)) low = y;
        }
        return low;
    }
    /** Whether somebody so tall has room there, under the wing and clear of the body. */
    boolean shelters(double[] at, double tall) { return at[0] > CLEAR && roof(at[0], at[2]) > at[1] + tall; }
    /** How far to its side somebody is clear of its flank. */
    private static final double CLEAR = 1.15;
    /** How far along the way from one place to another, seen so, it meets the wing, 0 to 1; NaN when it does not. */
    double meets(double[] from, double[] to) {
        double first = Double.NaN;
        double[] way = Vec.mad(to, from, -1);
        for (double[] t : wing) {
            double[] a = {t[0], t[1], t[2]}, b = {t[3] - t[0], t[4] - t[1], t[5] - t[2]}, c = {t[6] - t[0], t[7] - t[1], t[8] - t[2]}, p = Vec.cross(way, c);
            double d = Vec.dot(b, p);
            if (Math.abs(d) < 1e-12) continue;
            double[] s = Vec.mad(from, a, -1), q = Vec.cross(s, b);
            double u = Vec.dot(s, p) / d, v = Vec.dot(way, q) / d, at = Vec.dot(c, q) / d;
            if (u < 0 || v < 0 || u + v > 1 || at < 0 || at > 1) continue;
            if (!(first <= at)) first = at;
        }
        return first;
    }
}
