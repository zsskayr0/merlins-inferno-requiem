package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Quick Escape, on the server: its owner is badly hurt and still hunted, so it takes them on its back where they stand, carries
 * them some way off by itself, and gives them the reins there. Only where it was allowed to, and never against a sneaking owner.
 */
public final class WyvernEscape {
    /** The share of their life that is little enough; how far off it still comes from, and how near it need not fly to them. */
    static final float LOW = .3F;
    private static final double COMES = 48, BESIDE = 7;
    /** How far it carries them and how high, in blocks, and how fast at most, in blocks a second. */
    static final double AWAY = 16, UP = 10, PACE = 16;
    /** Ticks it tries to get to them and carries them for at most; and those until it does it again, once done and once in vain. */
    private static final int TRIES = 200, CARRIES = 100, RESTS = 1200, FAILED = 200;
    /** From how far off what hunts them counts, and for how many ticks a blow does. */
    private static final double HUNTED = 16;
    private static final int STRUCK = 100;

    private final WyvernEntity mob;
    private Player after;
    private boolean carries;
    private int left, again;
    private double yaw;
    private Vec3 from = Vec3.ZERO;

    WyvernEscape(WyvernEntity mob) { this.mob = mob; }

    /** Whom it is on its way to; null when it is not. */
    Player after() { return after; }
    boolean carries() { return carries; }

    void tick() {
        if (again > 0) again--;
        if (carries) {
            if (!mob.ridden() || !mob.flying() || --left <= 0 || Roaming.apart(mob.position(), from) >= AWAY) handOver();
        } else if (after != null) {
            if (--left <= 0 || !needs(after)) {
                after = null;
                again = FAILED;
            } else if (!mob.flying() && mob.distanceTo(after) < BESIDE + mob.getBbWidth() / 2 && mob.canTakeWing()) {
                mob.takeWing(4, 9);
                mob.seize(after);
            }
        } else if (again == 0 && mob.tickCount % 5 == 0 && mob.escapes() && !mob.ridden() && mob.getOwner() instanceof Player owner
                && needs(owner) && ready(owner) && low(owner.getHealth() + owner.getAbsorptionAmount(), owner.getMaxHealth()) && !hunters(owner).isEmpty() && first(owner)) {
            after = owner;
            left = TRIES;
            mob.behaviour().forgetTarget();
            mob.voice().say(WyvernVoice.CALL);
        }
    }
    public static boolean low(float life, float most) { return life <= most * LOW; }
    /** Still there to be taken: on their own feet, with room over them, and not refusing. */
    private boolean needs(Player owner) {
        return owner.isAlive() && owner.level() == mob.level() && !owner.isPassenger() && !owner.isSpectator() && !owner.getAbilities().invulnerable && !owner.isShiftKeyDown()
                && !mob.down() && mob.mayRide(owner) && owner.level().noCollision(owner, owner.getBoundingBox().expandTowards(0, 5, 0));
    }
    private boolean ready(Player owner) {
        return again == 0 && after == null && !carries && mob.escapes() && mob.rideable() && !mob.down() && !mob.ridden() && mob.distanceToSqr(owner) < COMES * COMES
                && (mob.flying() ? mob.flight().sim.stamina > 8 : mob.canTakeWing());
    }
    /** Of all that would come only the nearest does. */
    private boolean first(Player owner) {
        for (WyvernEntity other : mob.level().getEntitiesOfClass(WyvernEntity.class, owner.getBoundingBox().inflate(COMES), one -> one != mob && one.owned() && owner.getUUID().equals(one.getOwnerUUID()))) {
            WyvernEscape its = other.behaviour().escape();
            if (its.after != null || its.carries || its.ready(owner) && other.distanceToSqr(owner) < mob.distanceToSqr(owner)) return false;
        }
        return true;
    }
    public static List<LivingEntity> hunters(Player owner) {
        List<LivingEntity> all = new ArrayList<>(owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(HUNTED), one -> one.isAlive() && one.getTarget() == owner));
        LivingEntity by = owner.getLastHurtByMob();
        if (by != null && by.isAlive() && by.level() == owner.level() && owner.tickCount - owner.getLastHurtByMobTimestamp() < STRUCK && !all.contains(by)) all.add(by);
        return all;
    }

    /** It has them on its back. */
    void taken(Player owner) {
        after = null;
        carries = true;
        left = CARRIES;
        from = owner.position();
        List<double[]> foes = hunters(owner).stream().map(one -> new double[]{one.getX() - mob.getX(), one.getZ() - mob.getZ()}).toList();
        Vec3 eye = mob.core().add(0, 2, 0);
        yaw = away(foes, Vec.yawOf(mob.flight().sim.axes()[2]), way -> {
            double[] f = Vec.heading(way, 0);
            var hit = mob.level().clip(new ClipContext(eye, eye.add(f[0] * AWAY, UP * .5, f[2] * AWAY), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
            return hit.getType() == HitResult.Type.MISS ? 1 : hit.getLocation().distanceTo(eye) / AWAY;
        });
        mob.escaping(true);
    }
    /** The way out: from what hunts them, the nearer the more; where there is room; and, all else alike, on as it is headed. */
    public static double away(List<double[]> foes, double headed, DoubleUnaryOperator room) {
        double best = headed, most = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 16; i++) {
            double way = Vec.wrap(headed + i * Vec.TAU / 16), score = .3 * Math.cos(way - headed) + 3 * Math.min(1, room.applyAsDouble(way));
            double[] f = Vec.heading(way, 0);
            double off = 0, weighs = 0;
            for (double[] foe : foes) {
                double far = Math.max(1, Math.hypot(foe[0], foe[1]));
                off -= (foe[0] * f[0] + foe[1] * f[2]) / (far * far);
                weighs += 1 / far;
            }
            if (weighs > 0) score += 1.5 * off / weighs;
            if (score > most) {
                most = score;
                best = way;
            }
        }
        return best;
    }
    FlightInput steer(FlightSim sim) {
        sim.most = PACE;
        return mob.flight().own(course(yaw, from.y + UP - sim.p[1], mob.wallAhead(.7)));
    }
    static FlightInput course(double yaw, double under, boolean wall) {
        return new FlightInput(yaw, wall ? .9 : Vec.clamp(under / 14, 0, .6), true, false, false, false, 0, under > 0 || wall ? 1 : .1);
    }
    private void handOver() {
        stop();
        mob.flight().handOver();
    }
    /** It is over, whatever it was at. */
    void stop() {
        if (carries || after != null) again = RESTS;
        carries = false;
        after = null;
        mob.escaping(false);
    }
}
