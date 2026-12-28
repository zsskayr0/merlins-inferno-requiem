package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import java.util.ArrayList;
import java.util.List;

/** A line on the ground, measured along itself. */
final class Line {
    private final double[][] points;
    private final double[] far;
    final double length;

    Line(List<double[]> through) {
        points = through.toArray(double[][]::new);
        far = new double[points.length];
        for (int i = 1; i < points.length; i++) far[i] = far[i - 1] + Math.hypot(points[i][0] - points[i - 1][0], points[i][1] - points[i - 1][1]);
        length = far[points.length - 1];
    }
    /** The stops of a way that was found, each with the way that one walking it faces there; not those at its two ends. */
    static List<double[]> stops(List<double[]> way) {
        List<double[]> out = new ArrayList<>();
        for (int i = 1; i < way.size() - 1; i++) {
            double[] p = way.get(i), a = way.get(i - 1), b = way.get(i + 1), u = unit(of(p[0] - a[0], 0, p[1] - a[1])), v = unit(of(b[0] - p[0], 0, b[1] - p[1]));
            out.add(of(p[0], p[1], Place.headingOf(u[0] + v[0], u[2] + v[2])));
        }
        return out;
    }
    /** How far one that faces {@code heading} turns where it stands before it sets out: most of the way, if it is far. */
    static double turns(double[] from, double heading, List<double[]> way) {
        double[] next = way.get(1);
        double d = wrap(Place.headingOf(next[0] - from[0], next[1] - from[1]) - heading);
        return Math.abs(d) > .8 ? d - Math.signum(d) * .35 : 0;
    }
    /** From place to place (x, z, heading), leaving and coming to each the way that one faces. */
    static Line through(List<double[]> stops) {
        List<double[]> all = new ArrayList<>();
        for (int i = 0; i + 1 < stops.size(); i++) {
            double[] p = stops.get(i), q = stops.get(i + 1), a = heading(p[2], 0), b = heading(q[2], 0);
            double d = Math.hypot(q[0] - p[0], q[1] - p[1]);
            for (int j = i == 0 ? 0 : 1; j <= 60; j++) {
                double t = j / 60.0, t2 = t * t, t3 = t2 * t, A = 2 * t3 - 3 * t2 + 1, B = t3 - 2 * t2 + t, C = 3 * t2 - 2 * t3, D = t3 - t2;
                all.add(new double[]{A * p[0] + B * d * a[0] + C * q[0] + D * d * b[0], A * p[1] + B * d * a[2] + C * q[1] + D * d * b[2]});
            }
        }
        return new Line(all);
    }
    double[] at(double along) {
        double u = clamp(along, 0, length);
        int low = 0, high = points.length - 1;
        while (high - low > 1) {
            int mid = low + high >>> 1;
            if (far[mid] <= u) low = mid;
            else high = mid;
        }
        double all = far[high] - far[low], f = all <= 0 ? 0 : (u - far[low]) / all;
        return new double[]{lerp(points[low][0], points[high][0], f), lerp(points[low][1], points[high][1], f)};
    }
}
