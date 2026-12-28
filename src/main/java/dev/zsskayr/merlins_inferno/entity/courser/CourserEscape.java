package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeRoute;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEscape;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Quick Escape, as the Hyde has it: its owner is badly hurt and still hunted, so it runs to them, takes them on its back and carries them clear of what hunts
 * them. It is no fighter: it goes further than a Hyde would. Server only and never saved.
 */
final class CourserEscape {
    /** How far off it still comes from, how near it takes them, and how far it carries them, in blocks. */
    private static final double COMES = 48, TAKES = 2.5, AWAY = 60;
    /** Ticks it tries to get to them and carries them for at most; and those until it does it again, once done and once in vain. */
    private static final int TRIES = 200, CARRIES = 200, RESTS = 1200, FAILED = 200;
    /** The share of its breath it has to have for it. */
    private static final double KEEPS = .25;
    /** How far it looks for a way out, and how much of one it wants before it: less, and it looks again. */
    private static final double LOOKS = 20, ROOM = 9;

    private final CourserEntity mob;
    private final HydeRoute.Land land;
    private Player after;
    private boolean carries;
    private int left, again;
    private double yaw;
    private Vec3 from = Vec3.ZERO;

    CourserEscape(CourserEntity mob, HydeRoute.Land land) {
        this.mob = mob;
        this.land = land;
    }

    /** Whom it is on its way to; null when it is not. */
    Player after() { return after; }
    boolean carries() { return carries; }
    float yaw() { return Vec.toGameYaw(yaw); }

    void tick() {
        if (again > 0) again--;
        if (carries) {
            if (mob.rider() == null || --left <= 0 || mob.mountExhausted() || mob.position().subtract(from).horizontalDistance() >= AWAY) stop();
            else if (left % 5 == 0 && (mob.horizontalCollision || clear(yaw, ROOM) < ROOM)) head();
        } else if (after != null) {
            if (--left <= 0 || !needs(after)) {
                after = null;
                again = FAILED;
            } else if (mob.distanceTo(after) < TAKES + mob.getBbWidth() / 2 && mob.hasLineOfSight(after)) take();
        } else if (again == 0 && mob.tickCount % 5 == 0 && mob.escapes() && !mob.isVehicle() && mob.getOwner() instanceof Player owner && needs(owner) && ready(owner)
                && WyvernEscape.low(owner.getHealth() + owner.getAbsorptionAmount(), owner.getMaxHealth()) && !WyvernEscape.hunters(owner).isEmpty() && first(owner)) {
            after = owner;
            left = TRIES;
        }
    }
    /** Still there to be taken: on their own feet, with room over them, and not refusing. */
    private boolean needs(Player owner) {
        return owner.isAlive() && owner.level() == mob.level() && !owner.isPassenger() && !owner.isSpectator() && !owner.getAbilities().invulnerable && !owner.isShiftKeyDown() && mob.mayRide(owner)
                && owner.level().noCollision(owner, owner.getBoundingBox().expandTowards(0, 1.4 * mob.getScale(), 0));
    }
    private boolean ready(Player owner) {
        return again == 0 && after == null && !carries && mob.escapes() && mob.rideable() && !mob.down() && !mob.isVehicle() && !mob.isPassenger() && !mob.isLeashed() && !mob.mountExhausted()
                && mob.mountStamina() >= KEEPS * mob.mountMaxStamina() && mob.distanceToSqr(owner) < COMES * COMES;
    }
    /** Of all of these that would come only the nearest does, and none while another mount is at it. */
    private boolean first(Player owner) {
        for (CreatureMount other : mob.level().getEntitiesOfClass(CreatureMount.class, owner.getBoundingBox().inflate(COMES), one -> one != mob && one.escapes() && owner.getUUID().equals(one.getOwnerUUID()))) {
            if (!(other instanceof CourserEntity courser)) {
                if (other.distanceToSqr(owner) < mob.distanceToSqr(owner)) return false;
                continue;
            }
            CourserEscape its = courser.behaviour().escape();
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
        List<double[]> foes = mob.rider() == null ? List.of() : WyvernEscape.hunters(mob.rider()).stream().map(one -> new double[]{one.getX() - mob.getX(), one.getZ() - mob.getZ()}).toList();
        yaw = WyvernEscape.away(foes, yaw, way -> clear(way, LOOKS) / LOOKS);
    }
    /** Blocks of {@code far} that it can run straight that way. */
    private double clear(double way, double far) {
        double[] on = Vec.heading(way, 0);
        double y = mob.getY();
        for (int i = 1; i <= far; i++) {
            int x = (int) Math.round(mob.getX() + on[0] * i), z = (int) Math.round(mob.getZ() + on[2] * i);
            double next = land.known(x, z) ? land.stand(x, z, y) : Double.NaN;
            if (Double.isNaN(next) || y - next > 5 || land.wet(x, z, next)) return i - 1;
            y = next;
        }
        return far;
    }

    /** It is over, whatever it was at. */
    void stop() {
        if (carries || after != null) again = RESTS;
        carries = false;
        after = null;
    }
}
