package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** A damped spring: what gives every joint its own weight. {@code f} in Hz; {@code z} below 1 rings. */
public final class Spring {
    private final double w, z;
    public double x, v;

    public Spring(double f, double z) { this(f, z, 0); }
    public Spring(double f, double z, double x) {
        w = Vec.TAU * f;
        this.z = z;
        this.x = x;
    }
    public double step(double target, double dt) { return step(target, dt, 1); }
    public double step(double target, double dt, double stiff) {
        double k = w * stiff;
        v += (k * k * (target - x) - 2 * z * k * v) * dt;
        x += v * dt;
        return x;
    }
    public void kick(double v) { this.v += v; }
    public void rest(double x) { this.x = x; v = 0; }
}
