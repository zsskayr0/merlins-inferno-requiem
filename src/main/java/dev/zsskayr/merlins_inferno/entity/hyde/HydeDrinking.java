package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Drinking lava the way an animal drinks water: now and then, and soon after a meal, it walks to a pool of lava or Soul
 * Lava, stands at the edge (or on it, where there is no shore), lowers its head and laps for a few seconds. A routine of
 * its own, with no meter and no effect on health or hunger.
 *
 * <p>Searches run once a second at most, a pool it could not reach is left alone for a minute, and with nothing in
 * range it forgets the wish for a while instead of looking every second.</p>
 */
public final class HydeDrinking {
    /** Degrees a tick it turns to face the pool, and how square it must be before it drinks. */
    private static final float TURN_RATE = 12, TURNED = 15;
    public static final int RANGE = 16, HEIGHT = 6, DRINK_TICKS = 80, APPROACH_TICKS = 300, REFUSE_TICKS = 1200;
    /** Ticks until the wish comes back: on its own, and after a meal. */
    public static final int IDLE_MIN = 9600, IDLE_MAX = 19200, MEAL_MIN = 200, MEAL_MAX = 900, NOTHING_NEAR = 2400;

    private final HydeEntity mob;
    /** Ticks until it wants a drink; below zero until first ticked. */
    private int due = -1;
    private boolean active;
    private BlockPos lava, stand;
    private int sip, approach, search, drinks;
    private final Map<BlockPos, Long> refused = new HashMap<>();
    private String phase = "none";

    public HydeDrinking(HydeEntity mob) { this.mob = mob; }

    public boolean active() { return active; }
    /** Head down at the pool this tick. */
    public boolean drinking() { return sip > 0; }
    public String phase() { return active ? phase : "none"; }
    public BlockPos pool() { return lava; }
    public int due() { return due; }
    /** Times it has finished a drink: tests and the debug command. */
    public int drinks() { return drinks; }

    /** A meal makes it thirsty: it goes looking for a pool shortly. */
    public void ate() {
        int soon = between(MEAL_MIN, MEAL_MAX);
        if (!active && (due < 0 || due > soon)) due = soon;
    }

    /** Debug and tests: wants a drink right now. */
    public void thirsty() {
        due = 0;
        refused.clear();
    }

    /** Hurt or called away: walk off from the pool, keep the wish. */
    public void interrupt() {
        lava = stand = null;
        sip = approach = 0;
        search = 0;
        phase = "interrupted";
    }

    /** An order or a rider: stop entirely; the wish comes back on its own. */
    public void cancel() {
        boolean was = active;
        interrupt();
        active = false;
        if (was) due = Math.max(due, MEAL_MAX);
    }

    private long now() { return mob.level().getGameTime(); }
    private int between(int min, int max) { return min + mob.getRandom().nextInt(max - min + 1); }

    /** One tick. True while drinking has the Hyde this tick; false hands it back to whatever comes next. */
    public boolean tick(HydeForaging.Host host) {
        if (due < 0) due = between(IDLE_MIN / 4, IDLE_MAX);
        if (!active) {
            if (due > 0) {
                due--;
                return false;
            }
            active = true;
            search = 0;
        }
        if (lava != null && !isLava(lava)) {
            lava = stand = null;
            sip = 0;
        }
        if (lava == null) {
            // In the air no path can be laid; looking then would only write off pools in reach.
            if (search-- > 0 || !(mob.onGround() || mob.isInFluidType())) return false;
            search = 20;
            prune();
            if (!find(host)) {
                active = false;
                due = NOTHING_NEAR;
                phase = "nothing_near";
                return false;
            }
            approach = 0;
        }
        return approachAndDrink();
    }

    private boolean approachAndDrink() {
        double reach = mob.getBbWidth() * .5 + 1.5;
        double dx = lava.getX() + .5 - mob.getX(), dz = lava.getZ() + .5 - mob.getZ();
        boolean there = dx * dx + dz * dz <= reach * reach && Math.abs(lava.getY() + 1 - mob.getY()) < 1.6;
        if (!there) {
            sip = 0;
            phase = "approach";
            if (++approach > APPROACH_TICKS) {
                giveUpOn(lava);
                return false;
            }
            BlockPos to = stand != null ? stand : lava.above();
            if (mob.getNavigation().isDone() || mob.tickCount % 20 == 0)
                mob.getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, .7);
            return true;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(lava.getX() + .5, lava.getY() + .9, lava.getZ() + .5, 30, 60);
        // The muzzle goes down ahead of the forepaws: the whole body turns to the pool before the head drops.
        float facing = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90);
        float off = net.minecraft.util.Mth.wrapDegrees(facing - mob.getYRot());
        if (sip == 0 && Math.abs(off) > TURNED && dx * dx + dz * dz > .04) {
            phase = "turn";
            float yaw = mob.getYRot() + net.minecraft.util.Mth.clamp(off, -TURN_RATE, TURN_RATE);
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            return true;
        }
        phase = "drink";
        if (++sip % 20 == 0 && mob.level() instanceof ServerLevel server) {
            boolean soul = soul(lava);
            server.sendParticles(soul ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LAVA, lava.getX() + .5, lava.getY() + 1,
                    lava.getZ() + .5, soul ? 3 : 2, .2, .02, .2, .01);
            mob.playSound(SoundEvents.GENERIC_DRINK, .8F, mob.getVoicePitch() * .6F);
        }
        if (sip < DRINK_TICKS) return true;
        drinks++;
        lava = stand = null;
        sip = 0;
        active = false;
        due = between(IDLE_MIN, IDLE_MAX);
        phase = "done";
        return false;
    }

    private void giveUpOn(BlockPos pool) {
        refused.put(pool.immutable(), now() + REFUSE_TICKS);
        lava = stand = null;
        sip = approach = 0;
        search = 0;
    }

    private void prune() {
        long time = now();
        refused.values().removeIf(until -> until < time);
    }

    // ---- finding a pool

    private boolean isLava(BlockPos pos) {
        FluidState fluid = mob.level().getFluidState(pos);
        return fluid.isSource() && (fluid.is(FluidTags.LAVA) || fluid.getFluidType() == ModFluids.SOUL_LAVA_TYPE.get());
    }

    private boolean soul(BlockPos pos) {
        return mob.level().getFluidState(pos).getFluidType() == ModFluids.SOUL_LAVA_TYPE.get();
    }

    /** A pool's surface: lava with open air above it. */
    private boolean surface(BlockPos pos) {
        return isLava(pos) && mob.level().getBlockState(pos.above()).getCollisionShape(mob.level(), pos.above()).isEmpty()
                && !isLava(pos.above());
    }

    private boolean find(HydeForaging.Host host) {
        // Already standing on a pool: it drinks where it is.
        BlockPos feet = mob.blockPosition();
        for (BlockPos under : new BlockPos[]{feet, feet.below()}) {
            if (surface(under)) {
                lava = under.immutable();
                stand = null;
                return true;
            }
        }
        List<BlockPos> pools = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-RANGE, -HEIGHT, -RANGE), feet.offset(RANGE, HEIGHT, RANGE))) {
            if (!surface(pos) || refused.containsKey(pos)) continue;
            if (!host.range().closerThan(pos, host.leash() + 4)) continue;
            pools.add(pos.immutable());
        }
        pools.sort(Comparator.comparingDouble(pos -> pos.distToCenterSqr(mob.position())));
        // A path is only asked for the few nearest.
        for (int i = 0; i < Math.min(4, pools.size()); i++) {
            BlockPos pool = pools.get(i);
            BlockPos shore = shore(pool);
            BlockPos to = shore != null ? shore : pool.above();
            Path path = mob.getNavigation().createPath(to, 1);
            if (path != null && (path.canReach() || ends(path, pool))) {
                lava = pool;
                stand = shore;
                return true;
            }
            refused.put(pool, now() + REFUSE_TICKS);
        }
        return false;
    }

    /** Dry ground beside the pool at its level, with room above: where it stands to drink, as at a bank. */
    private BlockPos shore(BlockPos pool) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos ground = pool.relative(side);
            BlockPos at = ground.above();
            if (isLava(ground) || !mob.level().getBlockState(ground).isFaceSturdy(mob.level(), ground, Direction.UP)) continue;
            if (!mob.level().getBlockState(at).getCollisionShape(mob.level(), at).isEmpty()) continue;
            if (!mob.level().getBlockState(at.above()).getCollisionShape(mob.level(), at.above()).isEmpty()) continue;
            return at;
        }
        return null;
    }

    /** A wide body's path stops a step short: close enough to lean over and drink counts as reaching it. */
    private boolean ends(Path path, BlockPos pool) {
        var end = path.getEndNode();
        if (end == null) return false;
        double reach = mob.getBbWidth() * .5 + 1.5;
        double dx = pool.getX() - end.x, dz = pool.getZ() - end.z;
        return dx * dx + dz * dz <= (reach + 1) * (reach + 1) && Math.abs(pool.getY() + 1 - end.y) <= 1;
    }
}
