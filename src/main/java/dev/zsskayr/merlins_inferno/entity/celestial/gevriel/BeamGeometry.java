package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import java.util.Optional;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The beam's damage volume: a capsule of {@link GevrielTuning#BEAM_RADIUS} around the segment truncated at the first solid
 * block. Growing the target boxes by the radius would let a body standing right behind the struck face be touched by the
 * rounded end, so a body only counts when part of it lies before that face along the axis.
 */
public final class BeamGeometry {
    private BeamGeometry() {
    }

    /** Distance along the axis of the first contact with {@code box}, or NaN when the truncated beam misses it. */
    public static double contact(AABB box, Vec3 origin, Vec3 direction, double length, double radius) {
        if (length <= 0) return Double.NaN;
        if (nearestAlong(box, origin, direction) > length) return Double.NaN; // wholly behind the face that stopped it
        AABB grown = box.inflate(radius);
        if (grown.contains(origin)) return 0;
        Vec3 end = origin.add(direction.scale(length));
        Optional<Vec3> hit = grown.clip(origin, end);
        return hit.map(point -> point.subtract(origin).dot(direction)).orElse(Double.NaN);
    }

    /** The smallest projection of the box onto the axis. */
    static double nearestAlong(AABB box, Vec3 origin, Vec3 direction) {
        double x = (direction.x >= 0 ? box.minX : box.maxX) - origin.x;
        double y = (direction.y >= 0 ? box.minY : box.maxY) - origin.y;
        double z = (direction.z >= 0 ? box.minZ : box.maxZ) - origin.z;
        return x * direction.x + y * direction.y + z * direction.z;
    }
}
