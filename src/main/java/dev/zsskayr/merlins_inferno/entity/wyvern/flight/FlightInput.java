package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** What is asked of it this tick: the gaze (engine radians), and the keys. {@code side}, {@code lift} and {@code back} are for slow flight. */
public record FlightInput(double yaw, double pitch, boolean go, boolean brake, boolean sprint, boolean dive, double side, double lift, boolean back) {
    public FlightInput(double yaw, double pitch, boolean go, boolean brake, boolean sprint, boolean dive, double side, double lift) {
        this(yaw, pitch, go, brake, sprint, dive, side, lift, false);
    }
    public static FlightInput glide(double yaw) { return new FlightInput(yaw, .04, true, false, false, false, 0, 0); }
}
