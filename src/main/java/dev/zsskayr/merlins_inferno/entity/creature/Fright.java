package dev.zsskayr.merlins_inferno.entity.creature;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What a young mount that was hurt is afraid of, and for how long: a while after the last blow, or for as long as that one is close. */
public class Fright {
    /** Ticks it is afraid for after a blow, the least of them it is while that one is close, and what is left of them once that one is gone. */
    public static final int LASTS = 200, CLOSE_BY = 60, SOON_OVER = 20;
    /** Blocks: how near its owner has to be for it to run to them, how much over or under it, how close the one it fears is, and how far behind its owner it keeps. */
    public static final double OWNER = 48, STOREYS = 8, CLOSE = 10, BEHIND = 2.5;

    private final CreatureMount one;
    protected LivingEntity from;
    private int left;

    public Fright(CreatureMount one) { this.one = one; }

    public boolean scared() { return left > 0; }
    public LivingEntity from() { return from; }
    public void struck(LivingEntity by) {
        from = by;
        left = LASTS;
    }
    public void over() {
        left = 0;
        from = null;
    }
    public void tick() {
        if (left == 0) return;
        boolean about = from.isAlive() && !from.isRemoved() && from.level() == one.level();
        left = left(left, about, about ? one.distanceTo(from) : 0);
        if (left == 0) over();
    }
    public static int left(int left, boolean about, double away) {
        return about ? away < CLOSE ? Math.max(left - 1, CLOSE_BY) : left - 1 : Math.min(left - 1, SOON_OVER);
    }

    /** Whether its owner is where it can run to them. */
    public boolean sees(LivingEntity owner) {
        return owner != null && owner.isAlive() && !owner.isSpectator() && owner.level() == one.level()
                && one.distanceToSqr(owner) < OWNER * OWNER && Math.abs(owner.getY() - one.getY()) < STOREYS;
    }
    /** Where it hides: behind its owner, clear of them and of what they ride. */
    public Vec3 refuge(LivingEntity owner) {
        return behind(owner.position(), from.position(), BEHIND + (owner.getBbWidth() + one.getBbWidth()) / 2 + (owner.getVehicle() == null ? 0 : owner.getVehicle().getBbWidth() / 2));
    }
    /** The far side of its owner from what it fears. */
    public static Vec3 behind(Vec3 owner, Vec3 fears, double blocks) {
        Vec3 off = owner.subtract(fears).multiply(1, 0, 1);
        return off.lengthSqr() < 1e-4 ? owner : owner.add(off.normalize().scale(blocks));
    }
}
