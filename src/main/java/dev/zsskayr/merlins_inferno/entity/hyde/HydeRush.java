package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Motion;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTactics;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The charge a Hyde decides on itself: it gets clear of its foe, turns to face it, runs it down, brakes on the other
 * side and does it again, until it has had enough of that and goes in with its teeth. HydeBehaviour says whom it fights;
 * from the turn to the stand it is moved by HydeEntity#travel with what {@link #step} gives, as it is by a rider's reins.
 * Server only and never saved.
 */
public final class HydeRush {
    private enum Phase { NONE, BACK, AIM, CHARGE, BRAKE }

    /** Ticks it is given to get clear, to turn and to charge; how long it only bites after its passes, or for want of a way. */
    private static final int BACK_TICKS = 50, AIM_TICKS = 14, CHARGE_TICKS = 45, BITES = 100, NO_WAY = 40;
    /** Ticks a fight is still on after its last move, though nobody has touched anybody since. */
    private static final int STAYS_ON = 100;
    /** Within this many blocks it no longer follows them about: it goes straight through. */
    private static final double COMMITS = 4;
    /** Where it goes to get clear: these degrees round its foe from where it is, the nearest first. */
    private static final int[] ROUND = {0, 35, -35, 70, -70, 115, -115, 180};
    private static final double AWAY = 11;

    private final HydeEntity mob;
    private final HydeAttack attack;
    private final HydeEffort effort;
    private Phase phase = Phase.NONE;
    private LivingEntity target;
    private boolean worth, tended;
    private int ticks, passes, rest, bites, on;
    private float aim;

    HydeRush(HydeEntity mob, HydeAttack attack, HydeEffort effort) {
        this.mob = mob;
        this.attack = attack;
        this.effort = effort;
    }

    public LivingEntity target() { return target; }
    /** It is not its own legs' business now but this one's (see {@link #step}). */
    public boolean driving() { return phase == Phase.AIM || phase == Phase.CHARGE || phase == Phase.BRAKE; }
    /** It is in the middle of a fight with this one, however far off it has gone for its next pass. */
    boolean after(LivingEntity one) { return one != null && one == target && on > 0 && one.isAlive(); }
    String activity() { return "rush_" + phase.name().toLowerCase(java.util.Locale.ROOT); }

    /** Once a tick, after whatever it did: a fight nobody went on with is called off. */
    void settle() {
        if (!tended) cancel();
        tended = false;
    }

    void tick() {
        if (rest > 0) rest--;
        if (bites > 0) bites--;
        if (on > 0) on--;
    }

    /** Called off: what pace it has it still has to brake from. */
    void cancel() {
        if (phase == Phase.CHARGE) brake();
        else if (phase != Phase.BRAKE) phase = Phase.NONE;
    }
    /** It is somewhere else, or not its own any more: nothing of it is left. */
    public void clear() {
        if (phase == Phase.CHARGE) attack.stopCharge(); // a rider's is none of its business
        phase = Phase.NONE;
        target = null;
        passes = rest = bites = on = 0;
    }

    private void brake() {
        attack.stopCharge();
        phase = Phase.BRAKE;
        ticks = 0;
        var nerve = HydeTactics.nerve(mob.individuality());
        rest = (int)Math.round(nerve.rest());
        if (++passes >= Math.round(nerve.passes())) {
            passes = 0;
            bites = BITES;
        }
    }
    private void bite(int during) {
        phase = Phase.NONE;
        bites = Math.max(bites, during);
    }

    /**
     * One tick of a fight. {@code foe}: whom it may run over. {@code spared}: whom it must not even come near.
     * {@code provoked}: this one is worth a charge whatever its strength. Whether it is busy with a charge; if not, it is to bite.
     */
    boolean fight(LivingEntity foeAt, Predicate<LivingEntity> foe, Predicate<LivingEntity> spared, boolean provoked) {
        tended = true;
        if (foeAt != target) {
            if (phase == Phase.CHARGE) brake();
            else if (phase != Phase.BRAKE) phase = Phase.NONE;
            target = foeAt;
            if (on == 0) passes = bites = 0; // among several it goes from one to another in the same fight
            worth = worth(foe, provoked);
        } else if (phase == Phase.NONE && mob.tickCount % 20 == 0) worth = worth(foe, provoked);
        boolean busy = switch (phase) {
            case BRAKE -> true;
            case CHARGE -> charge(spared);
            case AIM -> aim(spared);
            default -> prepare(spared);
        };
        if (busy) on = STAYS_ON;
        return busy;
    }

    private boolean worth(Predicate<LivingEntity> foe, boolean provoked) {
        if (!HydeAge.charges(mob.ageTicks())) return false;
        if (provoked) return true;
        boolean mighty = WyvernTactics.mighty(target, mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
        return HydeTactics.worth(mighty, mighty ? 1 : mob.level().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(5, 2, 5), one -> one == target || foe.test(one)).size());
    }

    private boolean fit() {
        return worth && mob.onGround() && !mob.isInWater() && !mob.isLeashed() && !mob.isPassenger() && !effort.tired()
                && mob.surfaceTraction() > .7
                && HydeTactics.breath(effort.reserve(), effort.capacity(), effort.chargeCost(), HydeTactics.nerve(mob.individuality()).keeps());
    }

    private boolean prepare(Predicate<LivingEntity> spared) {
        if (bites > 0 || !fit()) {
            phase = Phase.NONE;
            return false;
        }
        double away = target.position().subtract(mob.position()).horizontalDistance();
        if (away > HydeTactics.FAR) {
            phase = Phase.NONE;
            return false;
        }
        if (away >= (phase == Phase.BACK ? HydeTactics.RUN_UP : HydeTactics.NEAR) && (mob.tickCount & 1) == 0 && way(mob.position(), spared)) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(target, 40, 40);
            phase = Phase.NONE;
            if (rest == 0 && attack.cooldown() == 0) {
                phase = Phase.AIM;
                ticks = 0;
                aim = yaw(target.position().subtract(mob.position()));
            }
            return true;
        }
        if (phase == Phase.BACK) {
            if (++ticks < BACK_TICKS && !mob.getNavigation().isDone()) return true;
            bite(NO_WAY);
            return false;
        }
        // on every other tick it has not looked yet
        if (away >= HydeTactics.NEAR && (mob.tickCount & 1) != 0) return true;
        if (getsClear(spared)) return true;
        bite(NO_WAY);
        return false;
    }

    /** To a place with a run-up and a clear way through its foe, by way of the nearest side. */
    private boolean getsClear(Predicate<LivingEntity> spared) {
        Vec3 middle = target.position(), out = mob.position().subtract(middle).multiply(1, 0, 1);
        out = out.lengthSqr() < .01 ? mob.getForward().multiply(-1, 0, -1).normalize() : out.normalize();
        for (int turn : ROUND) {
            Vec3 at = middle.add(out.yRot(turn * Mth.DEG_TO_RAD).scale(AWAY));
            double around = middle.y - mob.getY(), floor = mob.groundAt(at.x, at.z, around, 3);
            if (floor <= around - 3 + 1e-6) continue;
            Vec3 spot = new Vec3(at.x, mob.getY() + floor, at.z);
            if (!way(spot, spared) || !mob.getNavigation().moveTo(spot.x, spot.y, spot.z, Math.sqrt(HydeLocomotion.RUN_SPEED * .463) / .26)) continue;
            phase = Phase.BACK;
            ticks = 0;
            return true;
        }
        return false;
    }

    private boolean aim(Predicate<LivingEntity> spared) {
        aim = yaw(target.position().subtract(mob.position()));
        if (Math.abs(Mth.wrapDegrees(aim - mob.getYRot())) < 10) {
            if (fit() && way(mob.position(), spared) && attack.startCharge(effort)) {
                phase = Phase.CHARGE;
                ticks = 0;
                return true;
            }
        } else if (++ticks < AIM_TICKS) return true;
        bite(NO_WAY);
        return false;
    }

    private boolean charge(Predicate<LivingEntity> spared) {
        Vec3 to = target.position().subtract(mob.position()), ahead = Vec3.directionFromRotation(0, mob.getYRot());
        double left = to.dot(ahead);
        if (left > COMMITS) aim = yaw(to);
        double stops = halts() + 1;
        if (!attack.charging() || left < -1 || ++ticks > CHARGE_TICKS || effort.tired()
                || clear(mob.position(), ahead, stops) < stops || meets(mob.position(), ahead, stops, spared)) brake();
        return true;
    }

    private double halts() {
        return HydeTactics.halt(mob.getDeltaMovement().horizontalDistance(), effort.tuning().handling().braking(), mob.surfaceTraction());
    }

    // ---- the way there

    /** Whether it can charge from there through its foe and stop, with nobody in the way that it would spare. */
    private boolean way(Vec3 from, Predicate<LivingEntity> spared) {
        Vec3 to = target.position().subtract(from).multiply(1, 0, 1);
        double away = to.length();
        if (away < .1 || Math.abs(target.getY() - from.y) > Math.max(2, away * .6)) return false;
        Vec3 ahead = to.scale(1 / away);
        double most = Math.min(effort.tuning().sprintSpeed(), HydeTactics.PACE) * HydeLocomotion.CHARGE_BOOST * swiftness();
        double far = HydeTactics.way(away, most, effort.tuning().handling().braking(), mob.surfaceTraction());
        return clear(from, ahead, far) >= far && !meets(from, ahead, far, spared);
    }

    private double swiftness() { return mob.getAttributeValue(Attributes.MOVEMENT_SPEED) / .26; }

    /** Blocks of {@code far} there is firm ground and room for it, straight ahead from there. */
    double clear(Vec3 from, Vec3 ahead, double far) {
        double half = mob.getBbWidth() * .45, wide = mob.getBbWidth() / 2 - .05, step = mob.maxUpStep(), tall = Math.max(mob.getBbHeight(), step + .5);
        return HydeTactics.clear(far, half, from.y - mob.getY(),
                (aside, on, around, span) -> mob.groundAt(from.x + ahead.x * on + ahead.z * aside, from.z + ahead.z * on - ahead.x * aside, around, span),
                (on, height) -> {
                    double x = from.x + ahead.x * on, y = mob.getY() + height, z = from.z + ahead.z * on;
                    return !mob.level().getFluidState(BlockPos.containing(x, y + .1, z)).is(FluidTags.WATER)
                            && mob.level().noCollision(mob, new AABB(x - wide, y + step + .05, z - wide, x + wide, y + tall, z + wide));
                });
    }

    /** Whether one to be spared is on that stretch or right beside it. */
    private boolean meets(Vec3 from, Vec3 ahead, double far, Predicate<LivingEntity> spared) {
        double beside = mob.getBbWidth() / 2 + 1.5;
        return !mob.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(ahead.scale(far))).inflate(beside, 2.5, beside), one -> {
            if (one == mob || one == target || !one.isAlive() || one.isSpectator() || !spared.test(one)) return false;
            Vec3 to = one.position().subtract(from);
            double on = to.x * ahead.x + to.z * ahead.z;
            return on > 0 && on < far + 1 && Math.abs(to.x * ahead.z - to.z * ahead.x) < beside + one.getBbWidth() / 2;
        }).isEmpty();
    }

    private static float yaw(Vec3 to) { return (float)(Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90; }

    // ---- its legs, for HydeEntity#travel

    /** The next tick of it, by the same physics as under a rider. */
    public Motion step(Motion old, boolean grounded, double traction) {
        var tuning = effort.tuning();
        if (phase == Phase.CHARGE && !attack.charging()) brake();
        if (phase != Phase.CHARGE) return HydeLocomotion.step(old, Intent.idle(phase == Phase.AIM ? aim : old.yaw()), grounded, traction,
                swiftness(), Jump.NONE, tuning.sprintSpeed(), false, tuning.handling());
        var run = HydeLocomotion.charge(old, aim, Math.min(tuning.sprintSpeed(), HydeTactics.PACE), swiftness(), false, tuning.handling());
        return grounded ? run : new Motion(run.x(), (old.y() - .08) * .98, run.z(), run.yaw(), run.state(), false, 0);
    }
    /** Whether that would take it over an edge or into a wall. */
    public boolean brink(Vec3 movement) {
        double pace = movement.horizontalDistance();
        if (phase == Phase.AIM || pace < .05) return false;
        double far = pace + mob.getBbWidth() / 2;
        return clear(mob.position(), movement.multiply(1 / pace, 0, 1 / pace), far) < far;
    }
    /** It went that far in the tick, or into something. */
    public void moved(double speed, boolean stopped) {
        if (phase == Phase.CHARGE && stopped) brake();
        if (phase == Phase.BRAKE && (stopped || speed < .2 || ++ticks > 60)) phase = Phase.NONE;
    }
}
