package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the world allows a large body: sight lines, room to pass, ground to land on. Read-only; nothing here is broken or moved. */
public final class Probes {
    private Probes() {
    }

    /** The first solid thing between two points, or {@code null} when the line is clear. */
    @Nullable
    public static Vec3 clip(Entity body, Vec3 from, Vec3 to) {
        BlockHitResult result = body.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        return result.getType() == HitResult.Type.MISS ? null : result.getLocation();
    }

    public static boolean clear(Entity body, Vec3 from, Vec3 to) {
        return clip(body, from, to) == null;
    }

    /** A blow from {@code origin} reaches {@code victim}: nothing solid between it and their middle or their eyes. */
    public static boolean reaches(Entity body, Vec3 origin, LivingEntity victim) {
        return clear(body, origin, victim.getBoundingBox().getCenter()) || clear(body, origin, victim.getEyePosition());
    }

    /** The top of the ground under {@code from}, no deeper than {@code maxDrop}; {@code null} over a pit. */
    @Nullable
    public static Vec3 groundBelow(Entity body, Vec3 from, double maxDrop) {
        Vec3 hit = clip(body, from.add(0, .1, 0), from.add(0, -maxDrop, 0));
        return hit == null ? null : new Vec3(from.x, hit.y, from.z);
    }

    /** The ground a target stands on or hangs over. */
    @Nullable
    public static Vec3 groundUnder(Entity body, LivingEntity target, double maxDrop) {
        return target.onGround() ? target.position() : groundBelow(body, target.position().add(0, .5, 0), maxDrop);
    }

    /** Whether the body would fit with its feet at {@code feet}; a walker is given {@code lift} of leeway for what it steps over. */
    public static boolean fits(Entity body, Vec3 feet, double lift) {
        AABB box = body.getDimensions(body.getPose()).makeBoundingBox(feet);
        return body.level().noCollision(body, new AABB(box.minX, box.minY + lift, box.minZ, box.maxX, box.maxY, box.maxZ).deflate(.05, 0, .05));
    }

    /**
     * Whether the body can travel the straight line to {@code to}: room all the way and, for a walker, ground under every
     * stretch of it (a charge is never thrown across a pit).
     */
    public static boolean corridor(Entity body, Vec3 to, boolean flying, double lift) {
        Vec3 from = body.position();
        Vec3 line = to.subtract(from);
        double length = flying ? line.length() : line.horizontalDistance();
        if (length < .5) return true;
        Vec3 step = (flying ? line : line.multiply(1, 0, 1)).normalize();
        double y = from.y;
        for (double d = 1.5; d < length; d += 1.5) {
            Vec3 at = flying ? from.add(step.scale(d)) : new Vec3(from.x + step.x * d, y, from.z + step.z * d);
            if (!flying) {
                // Follow the ground as a stride would: up over what can be stepped on, down what can be dropped.
                Vec3 ground = groundBelow(body, at.add(0, lift + .2, 0), lift + 3.2);
                if (ground == null) return false;
                y = ground.y;
                at = ground;
            }
            if (!fits(body, at, flying ? 0 : .1)) return false;
        }
        return true;
    }

    /** Whether there is {@code height} of free air above the body. */
    public static boolean headroom(Entity body, double height) {
        AABB box = body.getBoundingBox();
        return body.level().noCollision(body, new AABB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + height, box.maxZ).deflate(.05, 0, .05));
    }

    /** Whether a step of {@code distance} along {@code direction} has room and ends on ground. */
    public static boolean stepFree(Entity body, Vec3 direction, double distance, double lift, boolean flying) {
        Vec3 end = body.position().add(direction.scale(distance));
        Vec3 half = body.position().add(direction.scale(distance / 2));
        if (flying) return fits(body, half, 0) && fits(body, end, 0);
        Vec3 ground = groundBelow(body, end.add(0, lift, 0), lift + 2.5);
        Vec3 midway = groundBelow(body, half.add(0, lift, 0), lift + 2.5);
        return ground != null && midway != null && fits(body, ground, .1) && fits(body, midway, .1);
    }

    public static boolean inWorld(Level level, Vec3 point) {
        return level.isInWorldBounds(BlockPos.containing(point));
    }
}
