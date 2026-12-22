package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import net.minecraft.world.phys.Vec3;

/**
 * A body's place in the world for one tick: its feet and the yaw it faces. Body-local points are written as
 * (right, up, forward) in blocks, so a move's geometry reads the same whichever way the body is turned.
 */
public record Frame(Vec3 feet, float yaw) {
    public Vec3 forward() {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    /** The body's own right hand side. */
    public Vec3 right() {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.cos(r), 0, -Math.sin(r));
    }

    public Vec3 world(Vec3 local) {
        return feet.add(right().scale(local.x)).add(0, local.y, 0).add(forward().scale(local.z));
    }

    public Vec3 ahead(double distance) {
        return feet.add(forward().scale(distance));
    }

    /** Degrees from the facing to {@code point}, positive to the body's right, in -180..180. */
    public double bearing(Vec3 point) {
        double dx = point.x - feet.x, dz = point.z - feet.z;
        if (dx * dx + dz * dz < 1e-8) return 0;
        double to = Math.toDegrees(Math.atan2(-dx, dz));
        double d = (to - yaw) % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }

    public static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }
}
