package dev.zsskayr.merlins_inferno.entity.cinder;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

import dev.zsskayr.merlins_inferno.entity.CinderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side locomotion: swim steering in lava, the slow crawl back on land, and heading control.
 * It owns no animation state; the brain in {@link CinderEntity} picks the action, this only moves.
 *
 * <p>Vanilla navigation is used to <i>plan</i> the crawl and never to follow it: handing the path
 * to the navigator also armed the MoveControl, which turned the body up to 90 degrees a tick and
 * fired jumps the custom travel then had to absorb.
 */
public final class CinderMotor {
    private final CinderEntity cinder;
    private Vec3 roamPoint;
    private int roamTicks;
    private BlockPos column;
    private int surfaceY, room;
    private final CinderDepth depth = new CinderDepth();
    private int goalRefresh;
    private boolean goalChasing;
    private int blockedTicks;
    private double orbitOffset;
    private Path landPath;
    private BlockPos landLava;
    private int pathSearch;
    /** Turning inertia: degrees per tick, and the state before this tick's first turn. */
    private float yawVelocity, turnFromYaw, turnFromVelocity;
    private int lastTurn = Integer.MIN_VALUE;
    /** The course the body actually travels; it trails the head's yaw so the head leads each turn. */
    private float travelYaw = Float.NaN;

    public CinderMotor(CinderEntity cinder) { this.cinder = cinder; }

    /** Forget plans that belonged to another medium. */
    public void reset() {
        landPath = null; landLava = null; pathSearch = 0; column = null; goalRefresh = 0; blockedTicks = 0;
        depth.reset();
    }

    // Heading.

    /**
     * Turns the head toward {@code at}. The yaw rate eases in and out (no instant starts or stops)
     * and never exceeds {@code maxDegrees} a tick. Several calls in one tick retarget the same step.
     */
    public void face(Vec3 at, float maxDegrees) {
        Vec3 delta = at.subtract(cinder.position());
        if (delta.horizontalDistanceSqr() < 1e-6) return;
        int now = cinder.tickCount;
        if (lastTurn != now) {
            turnFromYaw = cinder.getYRot();
            turnFromVelocity = lastTurn == now - 1 ? yawVelocity : 0;
            lastTurn = now;
        }
        float error = Mth.wrapDegrees(CinderSteering.yawToward(delta) - turnFromYaw);
        float desired = Mth.clamp(error * TURN_GAIN, -maxDegrees, maxDegrees);
        yawVelocity = turnFromVelocity + Mth.clamp(desired - turnFromVelocity, -TURN_ACCEL, TURN_ACCEL);
        setHeading(turnFromYaw + yawVelocity);
    }
    /** Points head and course along a strike's path. */
    public void align(double[] direction) {
        double horizontal = Math.hypot(direction[0], direction[2]);
        if (horizontal > 1e-4) {
            // Eased onto the strike's line: the wind-up already faced it, this only takes up the last correction.
            float yaw = CinderSteering.yawToward(new Vec3(direction[0], 0, direction[2]));
            float step = Mth.clamp(Mth.wrapDegrees(yaw - cinder.getYRot()), -ALIGN_TURN, ALIGN_TURN);
            setHeading(cinder.getYRot() + step);
            travelYaw = cinder.getYRot();
        }
        yawVelocity = 0;
        pitch(-Math.toDegrees(Math.atan2(direction[1], horizontal)), STRIKE_PITCH_MAX, 12F);
    }
    /** Pitches the head toward {@code at}, for tracking prey. */
    public void look(Vec3 at, float maxPitch) {
        Vec3 d = at.subtract(cinder.getEyePosition());
        pitch(-Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), maxPitch, PITCH_FOLLOW * 2);
    }
    private void pitch(double degrees, float max, float rate) {
        cinder.setXRot(Mth.approach(cinder.getXRot(), Mth.clamp((float)degrees, -max, max), rate));
    }
    /** The body's course eases after the head's yaw. */
    private float course() {
        float yaw = cinder.getYRot();
        if (Float.isNaN(travelYaw)) travelYaw = yaw;
        // The path the body travels curves no tighter than TURN_RADIUS at the speed it is going:
        // a snake turns by moving, never on the spot, so its own body never doubles back into a hairpin.
        double speed = Math.max(TURN_MIN_SPEED, cinder.getDeltaMovement().horizontalDistance());
        float most = (float)Math.toDegrees(speed / TURN_RADIUS);
        travelYaw += Mth.clamp(Mth.wrapDegrees(yaw - travelYaw) * (float)TRAVEL_FOLLOW, -most, most);
        return travelYaw;
    }
    /** Swings the approach to the other side of the prey. */
    public void shiftOrbit(double radians) { orbitOffset += radians; goalRefresh = 0; }
    /** On land the head cannot twist past {@code max} degrees from where the body points. */
    public void limitTwist(float bodyYaw, float max) {
        float error = Mth.wrapDegrees(cinder.getYRot() - bodyYaw);
        if (Math.abs(error) <= max) return;
        // Pulled back toward the limit over a few ticks, never snapped.
        float over = Math.abs(error) - max;
        setHeading(cinder.getYRot() - Math.copySign(Math.min(over, TWIST_RETURN), error));
        yawVelocity = 0;
    }
    /** A slow crawl along the body's own course, to swing round in an arc. */
    public void creep(double speed) {
        Vec3 f = CinderSteering.forward(course()).scale(speed);
        cinder.setDeltaMovement(f.x, cinder.getDeltaMovement().y, f.z);
    }
    /** Current swimming depth under the surface, for the effects that hint at it. */
    public double depth() { return depth.depth(); }
    public float headingError(Vec3 at) { return CinderSteering.error(cinder.getYRot(), at.subtract(cinder.position())); }
    private void setHeading(float yaw) {
        cinder.setYRot(yaw);
        cinder.yBodyRot = yaw;
        cinder.setYHeadRot(yaw);
    }

    // Lava.

    /**
     * @param target  the prey, or null to roam
     * @param retreat dive deep and roam regardless of the target
     * @param lineUp  swing the head onto the target to open a strike
     */
    public void swim(ServerLevel level, LivingEntity target, boolean retreat, boolean lineUp) {
        boolean chasing = target != null && !retreat;
        if (chasing != goalChasing) { goalChasing = chasing; goalRefresh = 0; }
        if (--goalRefresh <= 0 || column == null) refreshGoal(level, chasing ? target : null);
        double prey = chasing ? target.position().subtract(cinder.position()).horizontalDistance() : Double.NaN;
        double below = depth.tick(room, prey, retreat, cinder.getRandom()::nextDouble)
                + CRUISE_BOB * Math.sin(cinder.tickCount * .025);
        Vec3 goal = new Vec3(column.getX() + .5, surfaceY + 1 - below, column.getZ() + .5);
        if (lineUp) goal = new Vec3(target.getX(), goal.y, target.getZ());

        Vec3 toward = goal.subtract(cinder.position());
        float base = lineUp ? LINE_UP_TURN : retreat ? RETREAT_TURN : SWIM_TURN;
        face(goal, CinderSteering.swimTurn(base, CinderSteering.error(cinder.getYRot(), toward)));
        double speed = retreat ? RETREAT_SPEED : chasing ? CHASE_SPEED : SWIM_SPEED;
        Vec3 desired = avoidBanks(level, CinderSteering.swimVelocity(course(), toward, speed));
        Vec3 v = cinder.getDeltaMovement().scale(1 - VELOCITY_RESPONSE).add(desired.scale(VELOCITY_RESPONSE));
        cinder.setDeltaMovement(v);
        if (lineUp) look(target.getEyePosition(), SWIM_PITCH_MAX);
        else pitch(-Math.toDegrees(Math.atan2(v.y, Math.max(.05, v.horizontalDistance()))), SWIM_PITCH_MAX, PITCH_FOLLOW);
    }

    private void refreshGoal(ServerLevel level, LivingEntity target) {
        Vec3 destination;
        if (target != null) {
            double angle = cinder.tickCount * ORBIT_RATE + cinder.getId() + orbitOffset;
            destination = target.position().add(Math.cos(angle) * ORBIT_RADIUS, 0, Math.sin(angle) * ORBIT_RADIUS);
            goalRefresh = GOAL_REFRESH_CHASE;
        } else {
            if (roamPoint == null || --roamTicks <= 0 || cinder.position().distanceToSqr(roamPoint) < 4) {
                roamTicks = ROAM_MIN_TICKS / GOAL_REFRESH_ROAM + cinder.getRandom().nextInt(ROAM_EXTRA_TICKS / GOAL_REFRESH_ROAM);
                BlockPos lava = findLava(cinder.blockPosition().offset(cinder.getRandom().nextInt(17) - 8, 0, cinder.getRandom().nextInt(17) - 8), 6, 5);
                roamPoint = lava == null ? cinder.position() : Vec3.atCenterOf(lava);
            }
            destination = roamPoint;
            goalRefresh = GOAL_REFRESH_ROAM;
        }
        BlockPos fluid = findLava(BlockPos.containing(destination), 4, 8);
        column = fluid == null ? cinder.blockPosition() : fluid;
        surfaceY = column.getY();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos(column.getX(), surfaceY + 1, column.getZ());
        while (surfaceY < column.getY() + 10 && level.hasChunkAt(probe) && level.getFluidState(probe).is(FluidTags.LAVA)) {
            surfaceY++;
            probe.setY(surfaceY + 1);
        }
        // Sound the lava under the goal: shallow rivers keep it near the surface.
        room = 0;
        probe.setY(surfaceY);
        while (room < DEPTH_SOUNDING && level.hasChunkAt(probe) && level.getFluidState(probe).is(FluidTags.LAVA)) {
            room++;
            probe.move(0, -1, 0);
        }
    }

    /** Try a little to either side before pressing the head into a bank; give up on the goal if it stays walled. */
    private Vec3 avoidBanks(ServerLevel level, Vec3 desired) {
        if (desired == Vec3.ZERO || level.noCollision(cinder, cinder.getBoundingBox().move(desired))) {
            if (blockedTicks > 0) blockedTicks--;
            return desired;
        }
        for (float angle : new float[]{35, -35, 70, -70}) {
            Vec3 side = CinderSteering.rotateY(desired, angle);
            if (level.noCollision(cinder, cinder.getBoundingBox().move(side))) {
                face(cinder.position().add(side), RETREAT_TURN);
                return side.scale(.6);
            }
        }
        if (++blockedTicks > BLOCKED_GIVE_UP) {
            blockedTicks = 0; roamPoint = null; goalRefresh = 0; orbitOffset += Math.PI / 2;
        }
        return new Vec3(0, -.1, 0);
    }

    // Land.

    /**
     * Crawl toward the nearest lava (soul lava counts): along a planned path when there is one,
     * otherwise straight at it, dragging itself over whatever is in the way. Returns false if no lava is near.
     */
    public boolean crawlToLava(double coldTicks) {
        if (--pathSearch <= 0) {
            pathSearch = PATH_SEARCH_INTERVAL;
            landLava = findLava(cinder.blockPosition(), LAVA_SEARCH_RADIUS, LAVA_SEARCH_DEPTH);
            landPath = landLava == null ? null : cinder.getNavigation().createPath(landLava.above(), 1);
            if (landPath != null && !landPath.canReach()) landPath = null;
        }
        Vec3 node;
        if (landPath != null && !landPath.isDone()) {
            node = landPath.getNextEntityPos(cinder);
            if (node.subtract(cinder.position()).horizontalDistance() < .15) { landPath.advance(); return true; }
        } else if (landLava != null) {
            node = Vec3.atCenterOf(landLava);
        } else return false;
        Vec3 toward = node.subtract(cinder.position());
        if (toward.horizontalDistance() < .15) return false;
        face(node, CRAWL_TURN);
        double speed = CRAWL_SPEED * Math.max(CRAWL_MIN_FACTOR, 1 - coldTicks / CRAWL_COLD_SLOWDOWN);
        Vec3 v = CinderSteering.crawlVelocity(course(), toward, speed);
        cinder.setDeltaMovement(v.x, cinder.getDeltaMovement().y, v.z);
        pitch(0, SWIM_PITCH_MAX, PITCH_FOLLOW);
        return true;
    }

    public BlockPos findLava(BlockPos origin, int radius, int vertical) {
        Level level = cinder.level();
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx += 2) for (int dz = -radius; dz <= radius; dz += 2) {
            for (int dy = -vertical; dy <= vertical; dy++) {
                pos.setWithOffset(origin, dx, dy, dz);
                double d = pos.distSqr(origin);
                if (d >= distance || !level.hasChunkAt(pos) || !level.getFluidState(pos).is(FluidTags.LAVA)) continue;
                best = pos.immutable();
                distance = d;
            }
        }
        return best;
    }
}
