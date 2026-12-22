package dev.zsskayr.merlins_inferno.entity.cinder;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Pure steering maths. The serpent always moves along its heading: the rig cannot crab sideways, and
 * velocity pointed straight at a goal behind the head made the body slide backwards while it turned.
 */
public final class CinderSteering {
    private CinderSteering() {}

    /** Minecraft yaw that faces {@code delta}. */
    public static float yawToward(Vec3 delta) {
        return (float)(Math.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
    }
    public static Vec3 forward(float yaw) {
        double r = Math.toRadians(yaw); // Exact trig: Mth's table drifts the heading by a few thousandths of a degree.
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }
    /** Signed heading error in degrees, -180..180. */
    public static float error(float yaw, Vec3 delta) { return Mth.wrapDegrees(yawToward(delta) - yaw); }

    /** Turns faster the further behind the goal is, so a wide U-turn still closes. */
    public static float swimTurn(float base, float error) {
        float t = Mth.clamp((Math.abs(error) - 30) / 90F, 0, 1);
        return base + (Math.max(base, CinderTuning.SWIM_TURN_MAX) - base) * t;
    }

    /**
     * Desired swim velocity: horizontal along the heading, slowed while misaligned; vertical straight to the goal.
     * Magnitudes match a velocity aimed at the goal when the heading is on it.
     */
    public static Vec3 swimVelocity(float yaw, Vec3 toward, double speed) {
        if (toward.lengthSqr() <= .1) return Vec3.ZERO;
        Vec3 dir = toward.normalize();
        double horizontal = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        double align = Math.max(CinderTuning.MISALIGNED_SPEED, Math.cos(error(yaw, toward) * Mth.DEG_TO_RAD));
        Vec3 f = forward(yaw).scale(speed * horizontal * align);
        return new Vec3(f.x, dir.y * speed, f.z);
    }

    /**
     * Land crawl: forward along the course only, slowed while the goal is off to the side but never
     * stopped to pivot. A snake cannot turn in place; it curves while it moves, and the body follows.
     */
    public static Vec3 crawlVelocity(float yaw, Vec3 toward, double speed) {
        if (toward.horizontalDistanceSqr() < 1e-6) return Vec3.ZERO;
        double align = Math.max(CinderTuning.CRAWL_TURNING_SPEED, Math.cos(error(yaw, toward) * Mth.DEG_TO_RAD));
        return forward(yaw).scale(speed * align);
    }

    public static Vec3 rotateY(Vec3 v, float degrees) {
        double r = degrees * Mth.DEG_TO_RAD, c = Math.cos(r), s = Math.sin(r);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }
}
