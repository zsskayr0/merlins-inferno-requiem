package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whether a {@link Volume} touches a hitbox. Geometry only: sight, factions and damage are the resolver's. */
public final class Contacts {
    private Contacts() {
    }

    /** The capsule from {@code a} to {@code b} with radius {@code r} against {@code box}. */
    public static boolean capsule(Vec3 a, Vec3 b, double r, AABB box) {
        AABB grown = box.inflate(r);
        return grown.contains(a) || grown.contains(b) || grown.clip(a, b).isPresent();
    }

    public static boolean sweep(Frame frame, Volume.Sweep sweep, double fromTick, double toTick, AABB box) {
        return capsule(frame.world(sweep.track().at(fromTick)), frame.world(sweep.track().at(toTick)), sweep.radius(), box);
    }

    /** Horizontal distance from {@code point} to the nearest part of {@code box}. */
    public static double near(Vec3 point, AABB box) {
        double dx = Math.clamp(point.x, box.minX, box.maxX) - point.x;
        double dz = Math.clamp(point.z, box.minZ, box.maxZ) - point.z;
        return Math.hypot(dx, dz);
    }

    /** Horizontal distance from {@code point} to the farthest corner of {@code box}. */
    public static double far(Vec3 point, AABB box) {
        double dx = Math.max(Math.abs(box.minX - point.x), Math.abs(box.maxX - point.x));
        double dz = Math.max(Math.abs(box.minZ - point.z), Math.abs(box.maxZ - point.z));
        return Math.hypot(dx, dz);
    }

    public static boolean arc(Frame frame, Volume.Arc arc, AABB box) {
        Vec3 feet = frame.feet();
        if (box.minY > feet.y + arc.height() || box.maxY < feet.y - .5) return false;
        if (near(feet, box) > arc.radius()) return false;
        if (arc.halfDeg() >= 180) return true;
        double off = Math.abs(wrap(frame.bearing(box.getCenter()) - arc.centreDeg()));
        return off <= arc.halfDeg();
    }

    public static boolean cone(Vec3 origin, Vec3 direction, Volume.Cone cone, AABB box) {
        Vec3 to = box.getCenter().subtract(origin);
        double along = to.dot(direction);
        double half = Math.max(box.getXsize(), box.getZsize()) / 2;
        if (along < -half || along > cone.length() + half) return false;
        double off = to.subtract(direction.scale(along)).length();
        // The cone's own width at that depth, plus the body it has to touch.
        return off <= Math.tan(Math.toRadians(cone.halfDeg())) * Math.max(along, 0) + half + .1;
    }

    public static boolean disc(Vec3 centre, Volume.Disc disc, AABB box) {
        return box.minY <= centre.y + disc.height() && box.maxY >= centre.y - 1 && near(centre, box) <= disc.radius();
    }

    /** The band the wave's front crossed since the last tick, against a body standing low enough to be caught. */
    public static boolean ring(Vec3 centre, Volume.Ring ring, double previousFront, double front, AABB box) {
        if (box.minY > centre.y + ring.height() || box.maxY < centre.y - 1.5) return false;
        double inner = previousFront - ring.thickness();
        return near(centre, box) <= front && far(centre, box) >= inner;
    }

    public static double wrap(double degrees) {
        double d = degrees % 360;
        if (d >= 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
