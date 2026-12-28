package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.WALK;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.nest.NestBlockEntity;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * One that is due goes to a nest of its kind, lies in it for a while and gets up again, and there they are. It goes by itself
 * whatever it was told of staying, and comes back to where it was. With no nest that has room for them it holds on.
 */
final class WyvernLaying {
    /** Blocks from its place to the nest at the most, and from which it flies there. */
    static final double WITHIN = 48;
    private static final double FLIES = 26;
    /** Ticks it lies there, gives the way there and the way out, and waits before it tries again. */
    private static final int LIES = 400, GOES = 900, LEAVES = 200, AGAIN = 1200;

    private final WyvernEntity mob;
    private NestBlockEntity nest;
    private Vec3 from = Vec3.ZERO;
    private int gone, lain, left, again;

    WyvernLaying(WyvernEntity mob) { this.mob = mob; }

    boolean on() { return nest != null; }
    void stop() { nest = null; }

    /** {@code free}: nothing else wants it. */
    void tick(boolean free) {
        if (again > 0) again--;
        if (nest == null) {
            if (!free || again > 0 || (mob.tickCount + mob.getId()) % 40 != 0 || !Breeding.settled(mob) || mob.company.due().isEmpty()) return;
            nest = NestBlockEntity.free(mob.level(), mob.position(), WITHIN, mob.kind());
            again = AGAIN;
            from = mob.position();
            gone = lain = left = 0;
        } else if (!free || nest.isRemoved() || nest.standing() == null) stop();
        else if (mob.flying()) mob.behaviour().bound(at(), 0);
    }
    private Vec3 at() { return Vec3.atBottomCenterOf(nest.getBlockPos().above()); }

    Step step() {
        double yaw = mob.ground().yaw, off = Roaming.apart(mob.position(), at());
        if (left > 0) return leaves();
        if (lain > 0) return lies();
        gone++;
        // the rim of some is more than it steps over: then it lies down against that
        if (off < 1.5 || gone > 200 && off < nest.reach() + mob.bodyLength() / 4 && (mob.horizontalCollision || gone > GOES / 2)) return lies();
        if (gone > GOES) {
            stop();
            return Step.stand(yaw);
        }
        if (off > FLIES && mob.canTakeWing()) {
            mob.behaviour().bound(at(), 0);
            return new Step(yaw, 0, false, true, false, false, false);
        }
        // over the rim of the nest itself it goes straight
        return off > nest.reach() + mob.bodyLength() / 2 ? mob.goes(at(), WALK) : Step.go(mob.ground().bearing(at()), WALK);
    }
    private Step lies() {
        if (++lain > LIES) left = 1;
        return Step.rest(mob.ground().yaw, false);
    }
    /** Up and off them, and only then are they to be seen. */
    private Step leaves() {
        List<Unborn> due = mob.company.due();
        if (due.isEmpty()) {
            stop();
            return Step.stand(mob.ground().yaw);
        }
        if (nest.lays(due, mob, ++left > LEAVES)) {
            mob.company.laid(due.getFirst());
            mob.company.delivered();
            stop();
            mob.behaviour().comesBack(from);
            return Step.stand(mob.ground().yaw);
        }
        Vec3 out = Roaming.apart(from, at()) > 3 ? from : mob.position().add(mob.position().subtract(at()).multiply(1, 0, 1).normalize().scale(6));
        return Step.go(mob.ground().bearing(out), WALK);
    }
}
