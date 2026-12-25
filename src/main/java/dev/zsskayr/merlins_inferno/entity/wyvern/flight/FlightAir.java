package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** Air at a point: a steady wind, and gusts that live in space, so each wing meets its own. */
public record FlightAir(double speed, double gust, double yaw) {
    public static final FlightAir FAIR = new FlightAir(3, 2.2, .8), RAIN = new FlightAir(8, 6, .8), STORM = new FlightAir(14, 10, 1.2), STILL = new FlightAir(0, 0, 0);

    /** The air under this sky: how hard it rains and how hard it storms, 0 to 1. */
    public static FlightAir under(double rain, double storm) {
        return new FlightAir(Vec.lerp(Vec.lerp(FAIR.speed, RAIN.speed, rain), STORM.speed, storm),
                Vec.lerp(Vec.lerp(FAIR.gust, RAIN.gust, rain), STORM.gust, storm), FAIR.yaw);
    }

    private static double wave(double a, double b) { return Math.sin(a) + .6 * Math.sin(2.3 * a + 1.7 + b) + .35 * Math.sin(5.1 * a - 1.3 * b); }

    public double[] at(double[] p, double t) {
        return Vec.of(-Math.sin(yaw) * speed + gust * wave(p[0] * .021 + t * .55, 1),
                gust * .75 * wave(p[2] * .027 + p[0] * .011 + t * .7, 2),
                -Math.cos(yaw) * speed + gust * wave(p[1] * .03 + p[2] * .014 + t * .5, 3));
    }
}
