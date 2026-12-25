package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.ramp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * One that keeps little company knows when to leave a fight: badly hurt, it goes off by itself, rests until it is well enough
 * and comes back to where it was. The less it cares for company the sooner it goes, and the further. Never on guard, never one
 * that is all fury, and never away from an owner beside it who is hunted too.
 */
final class WyvernRetreat {
    /** From this fury on it never leaves; the share of its life it comes back with; blocks at which its owner's trouble is its own. */
    private static final double FURY = 85, WELL = .6, BESIDE = 20;
    /** Ticks after it was called back before it leaves again; those it tries to get away on its feet; and those in which a blow still counts. */
    private static final int STAYS = 600, RUNS = 300, STRUCK = 60;

    private final WyvernEntity mob;
    private boolean on, there;
    private Vec3 left = Vec3.ZERO, to = Vec3.ZERO, from = Vec3.ZERO;
    private int again, ran;
    private double way;

    WyvernRetreat(WyvernEntity mob) { this.mob = mob; }

    /** The share of its life under which it leaves a fight; 0 for one that never does. */
    static double below(double companionship, double aggression) {
        return companionship > 40 || aggression >= FURY ? 0 : ramp(companionship, 0, .4, 32, .28, 40, .2);
    }
    /** How far off it goes, in blocks. */
    static double far(double companionship) { return ramp(companionship, 0, 100, 32, 60, 40, 40); }

    boolean on() { return on; }
    /** Where it was when it left. */
    Vec3 left() { return left; }
    private double now(Scale scale) { return mob.individuality().temperament().now(scale); }

    void tick() {
        if (again > 0) again--;
        if (!on) {
            if (again == 0 && mob.tickCount % 5 == 0 && may()) {
                LivingEntity foe = foe();
                if (foe != null) leave(foe);
            }
            return;
        }
        if (mob.ridden() || mob.behaviour().order() == Order.GUARD) stop();
        else if (mob.getHealth() >= mob.getMaxHealth() * WELL) {
            on = false;
            mob.behaviour().comesBack(left);
        } else if (!there && mob.flying()) mob.behaviour().bound(to, Roaming.apart(mob.position(), to) < 60 ? 0 : 200);
    }
    private boolean may() {
        if (!mob.owned() || mob.ridden() || mob.coming() || !WyvernAge.grown(mob.ageDays()) || mob.behaviour().order() == Order.GUARD
                || mob.getHealth() >= mob.getMaxHealth() * below(now(Scale.COMPANIONSHIP), now(Scale.AGGRESSION))) return false;
        return !(mob.getOwner() instanceof Player owner && owner.level() == mob.level() && mob.distanceToSqr(owner) < BESIDE * BESIDE && !WyvernEscape.hunters(owner).isEmpty());
    }
    /** Whoever it is at odds with just now. */
    private LivingEntity foe() {
        LivingEntity foe = mob.behaviour().target();
        if (foe != null) return foe;
        foe = mob.getLastHurtByMob();
        return foe != null && foe.isAlive() && foe.level() == mob.level() && mob.tickCount - mob.getLastHurtByMobTimestamp() < STRUCK ? foe : null;
    }
    private void leave(LivingEntity foe) {
        on = true;
        left = mob.position();
        mob.voice().say(WyvernVoice.CALL);
        mob.behaviour().leavesFight();
        off(foe);
    }
    /** Off, away from all that is after it. */
    private void off(LivingEntity foe) {
        there = false;
        ran = 0;
        from = mob.position();
        List<double[]> foes = new ArrayList<>();
        foes.add(new double[]{foe.getX() - mob.getX(), foe.getZ() - mob.getZ()});
        for (Mob one : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(24), one -> one != foe && one.isAlive() && one.getTarget() == mob))
            foes.add(new double[]{one.getX() - mob.getX(), one.getZ() - mob.getZ()});
        Vec3 eye = mob.core().add(0, 3, 0);
        way = WyvernEscape.away(foes, mob.ground().yaw, yaw -> {
            double[] f = Vec.heading(yaw, 0);
            var hit = mob.level().clip(new ClipContext(eye, eye.add(f[0] * 24, 8, f[2] * 24), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
            return hit.getType() == HitResult.Type.MISS ? 1 : hit.getLocation().distanceTo(eye) / 25;
        });
        double[] f = Vec.heading(way, 0);
        to = from.add(new Vec3(f[0], 0, f[2]).scale(far(now(Scale.COMPANIONSHIP))));
        if (mob.flying()) mob.behaviour().bound(to, 200);
    }
    /** Struck while it is away: on from there. */
    void struck(LivingEntity by) { if (there) off(by); }
    /** It has come down out there. */
    void landed() { there = true; }

    Step step() {
        double yaw = mob.ground().yaw;
        if (there) return Step.rest(yaw, false);
        if (mob.canTakeWing()) {
            mob.behaviour().bound(to, 200);
            return new Step(yaw, 0, false, true, false, false, false);
        }
        if (Roaming.apart(mob.position(), from) >= far(now(Scale.COMPANIONSHIP)) || ++ran > RUNS) {
            there = true;
            // it got nowhere: then it fights after all
            if (Roaming.apart(mob.position(), from) < 8 && foe() != null) stop();
            return Step.stand(yaw);
        }
        if (mob.tickCount % 10 == 0 || mob.horizontalCollision) way = WyvernFright.way(way, one -> WyvernFright.open(mob, one));
        return Step.go(way, RUN);
    }
    /** Called, ridden or told something else: it is back with them, and does not leave again at once. */
    void stop() {
        if (on) again = STAYS;
        on = false;
    }

    void save(CompoundTag tag) {
        if (!on) return;
        ListTag at = new ListTag();
        for (double d : new double[]{left.x, left.y, left.z}) at.add(DoubleTag.valueOf(d));
        tag.put("WyvernLeft", at);
    }
    void load(CompoundTag tag) {
        ListTag at = tag.getList("WyvernLeft", Tag.TAG_DOUBLE);
        on = there = at.size() == 3;
        if (on) left = new Vec3(at.getDouble(0), at.getDouble(1), at.getDouble(2));
    }
}
