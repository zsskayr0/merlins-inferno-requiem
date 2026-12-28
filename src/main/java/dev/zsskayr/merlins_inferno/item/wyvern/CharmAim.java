package dev.zsskayr.merlins_inferno.item.wyvern;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Whom the breath of a thing in the hand reaches, and what its bearer looks at. */
final class CharmAim {
    private CharmAim() {}

    static BlockHitResult block(Player player, double reach, ClipContext.Fluid fluid) {
        Vec3 eye = player.getEyePosition();
        return player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(reach)), ClipContext.Block.OUTLINE, fluid, player));
    }
    /** Fair game in a cone before them, out to so far, with nothing in the way. */
    static List<LivingEntity> cone(Player player, double reach, double degrees) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        double open = Math.cos(Math.toRadians(degrees));
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), one -> {
            if (!Foes.fair(player, one)) return false;
            Vec3 to = one.getBoundingBox().getCenter().subtract(eye);
            double far = to.length(), half = one.getBbWidth() / 2;
            return far - half <= reach && (far <= half + .5 || to.scale(1 / far).dot(look) >= open) && player.hasLineOfSight(one);
        });
    }
    /** The first fair one along the look, with nothing solid before it. */
    static LivingEntity along(Player player, double reach) {
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(reach));
        BlockHitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        LivingEntity found = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity one : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), one -> Foes.fair(player, one))) {
            var hit = one.getBoundingBox().inflate(.3).clip(eye, end);
            if (hit.isEmpty() || hit.get().distanceToSqr(eye) >= nearest) continue;
            nearest = hit.get().distanceToSqr(eye);
            found = one;
        }
        return found;
    }
}
