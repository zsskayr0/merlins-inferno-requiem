package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.Fright;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.function.DoublePredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The young do not fight. One that is hurt runs to its owner and keeps behind them, or with nobody near runs from whoever
 * did it, and is afraid for a while after the last blow, or for as long as that one is close.
 */
final class WyvernFright extends Fright {
    /** The ways it looks, in this order, off the straight one from what it fears. */
    private static final double[] WAYS = {0, .5, -.5, 1, -1, 1.6, -1.6, 2.2, -2.2};
    private static final double LOOKS = 5, DEEP = 3.5;

    private final WyvernEntity mob;
    private double way = Double.NaN;

    WyvernFright(WyvernEntity mob) {
        super(mob);
        this.mob = mob;
    }
    @Override public void over() {
        super.over();
        way = Double.NaN;
    }
    /** A place in the air, this far from what it fears. */
    Vec3 far(double blocks) {
        double[] ahead = Vec.heading(away(), 0);
        return mob.position().add(ahead[0] * blocks, 0, ahead[2] * blocks);
    }
    private double away() { return Math.atan2(from.getX() - mob.getX(), from.getZ() - mob.getZ()); }

    /** On its feet, to an owner it {@link #sees} or with null from what it fears. */
    Step step(LivingEntity owner) {
        if (owner == null) {
            if (Double.isNaN(way) || mob.tickCount % 10 == 0 || mob.horizontalCollision) way = way(away(), one -> open(mob, one));
            return Step.go(way, RUN);
        }
        Vec3 to = refuge(owner);
        double left = Math.hypot(to.x - mob.getX(), to.z - mob.getZ());
        if (left < 1.5) return Step.face(mob.ground().bearing(from.position()));
        return Step.go(mob.ground().bearing(to), left > 5 ? RUN : WALK * 1.5);
    }
    /** The first way that is open, the straighter the sooner; straight on with none. */
    static double way(double line, DoublePredicate open) {
        for (double off : WAYS) if (open.test(line + off)) return Vec.wrap(line + off);
        return Vec.wrap(line);
    }
    /** No wall that way, no drop and no water. */
    static boolean open(WyvernEntity mob, double yaw) {
        double[] ahead = Vec.heading(yaw, 0);
        Vec3 on = new Vec3(ahead[0], 0, ahead[2]).scale(LOOKS), chest = mob.position().add(0, mob.maxUpStep() + .3, 0);
        if (mob.level().clip(new ClipContext(chest, chest.add(on), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) return false;
        double x = mob.getX() + on.x, z = mob.getZ() + on.z, floor = mob.floorUnder(x, z);
        return mob.getY() - floor < DEEP && mob.level().getFluidState(BlockPos.containing(x, floor - .05, z)).isEmpty();
    }
}
