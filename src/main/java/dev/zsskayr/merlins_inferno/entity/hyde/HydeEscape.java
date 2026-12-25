package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEscape;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Quick Escape on the ground: its owner is badly hurt and still hunted, so it runs to them, takes them on its back, sprints
 * clear of what hunts them and gives them the reins there. When it does is as for the wyverns (see WyvernEscape); it cannot
 * leave the ground, so it goes further. Server only and never saved.
 */
public final class HydeEscape {
    /** How far off it still comes from, how near it takes them, and how far it carries them, in blocks. */
    static final double COMES = 48, TAKES = 2.5, AWAY = 48;
    /** Ticks it tries to get to them and carries them for at most; and those until it does it again, once done and once in vain. */
    static final int TRIES = 200, CARRIES = 160, RESTS = 1200, FAILED = 200;
    /** The share of its breath it has to have for it. */
    static final double KEEPS = .25;
    /** How far it looks for a way out, and how much of one it wants before it: less, and it looks again. */
    private static final double LOOKS = 20, ROOM = 9;

    private final HydeEntity mob;
    private final HydeEffort effort;
    private Player after;
    private boolean carries;
    private int left, again;
    private double yaw;
    private Vec3 from = Vec3.ZERO;

    HydeEscape(HydeEntity mob, HydeEffort effort) {
        this.mob = mob;
        this.effort = effort;
    }

    /** Whom it is on its way to; null when it is not. */
    Player after() { return after; }
    public boolean carries() { return carries; }

    void tick() {
        if (again > 0) again--;
        if (carries) {
            if (mob.rider() == null || --left <= 0 || effort.reserve() == 0 || mob.position().subtract(from).horizontalDistance() >= AWAY) stop();
            else if (left % 5 == 0 && (mob.horizontalCollision || clear(yaw, ROOM) < ROOM)) head();
        } else if (after != null) {
            if (--left <= 0 || !needs(after)) {
                after = null;
                again = FAILED;
                mob.getNavigation().stop();
            } else if (mob.distanceTo(after) < TAKES + mob.getBbWidth() / 2 && mob.hasLineOfSight(after)) take();
        } else if (again == 0 && mob.tickCount % 5 == 0 && mob.escapes() && !mob.isVehicle() && mob.getOwner() instanceof Player owner
                && needs(owner) && ready(owner) && WyvernEscape.low(owner.getHealth() + owner.getAbsorptionAmount(), owner.getMaxHealth())
                && !WyvernEscape.hunters(owner).isEmpty() && first(owner)) {
            after = owner;
            left = TRIES;
        }
    }
    /** Still there to be taken: on their own feet, with room over them, and not refusing. */
    private boolean needs(Player owner) {
        return owner.isAlive() && owner.level() == mob.level() && !owner.isPassenger() && !owner.isSpectator() && !owner.getAbilities().invulnerable
                && !owner.isShiftKeyDown() && mob.mayRide(owner) && owner.level().noCollision(owner, owner.getBoundingBox().expandTowards(0, 1.45 * mob.getScale(), 0));
    }
    private boolean ready(Player owner) {
        return again == 0 && after == null && !carries && mob.escapes() && mob.rideable() && !mob.down() && !mob.isVehicle() && !mob.isPassenger() && !mob.isLeashed()
                && !effort.tired() && effort.reserve() >= KEEPS * effort.capacity() && mob.distanceToSqr(owner) < COMES * COMES;
    }
    /** Of all that would come only the nearest does. */
    private boolean first(Player owner) {
        for (HydeEntity other : mob.level().getEntitiesOfClass(HydeEntity.class, owner.getBoundingBox().inflate(COMES), one -> one != mob && one.owned() && owner.getUUID().equals(one.getOwnerUUID()))) {
            HydeEscape its = other.escape();
            if (its.after != null || its.carries || its.ready(owner) && other.distanceToSqr(owner) < mob.distanceToSqr(owner)) return false;
        }
        return true;
    }

    private void take() {
        Player owner = after;
        after = null;
        again = FAILED;
        if (!mob.carryOff(owner)) return;
        carries = true;
        left = CARRIES;
        from = mob.position();
        yaw = Vec.fromGameYaw(mob.getYRot());
        head();
    }
    /** Chooses the way out: from what hunts them, and where the ground goes on. */
    private void head() {
        List<double[]> foes = mob.rider() == null ? List.of() : WyvernEscape.hunters(mob.rider()).stream()
                .map(one -> new double[]{one.getX() - mob.getX(), one.getZ() - mob.getZ()}).toList();
        yaw = WyvernEscape.away(foes, yaw, way -> clear(way, LOOKS) / LOOKS);
    }
    private double clear(double way, double far) {
        double[] on = Vec.heading(way, 0);
        return mob.behaviour().rush().clear(mob.position(), new Vec3(on[0], 0, on[2]), far);
    }
    /** What its rider would be asking of it, were it them that steered. */
    public HydeInputBuffer.Sample reins() { return new HydeInputBuffer.Sample(run(Vec.toGameYaw(yaw)), false, false, Jump.NONE); }
    static Intent run(float yaw) { return new Intent(1, 0, yaw, true, false, false, false, false, true); }

    /** It is over, whatever it was at. */
    void stop() {
        if (carries || after != null) again = RESTS;
        carries = false;
        after = null;
    }
}
