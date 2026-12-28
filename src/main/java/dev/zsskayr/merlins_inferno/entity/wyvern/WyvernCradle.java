package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.nest.EggBirth;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * One coming out of its egg: it lies curled in it, wakes, calls and climbs out to its keeper, and does nothing else until it
 * stands there. Where it is follows from the clock of its egg alone, worked out alike on either side.
 */
final class WyvernCradle {
    /** How long it stands before it is an animal like any other. */
    private static final double STANDS = .5;
    /** How far it steps down or up out of its nest at most, and how even the ground has to be. */
    private static final double DOWN = 1.2, UP = .45, EVEN = .13;

    private final WyvernEntity mob;
    /** Ticks since its egg began to hatch, or -1 when all of that is over. */
    private int ticks = -1;
    private BlockPos egg = BlockPos.ZERO;
    private double front, bed, drop, onward;

    WyvernCradle(WyvernEntity mob) { this.mob = mob; }

    boolean lies() { return ticks >= 0; }
    /** Seconds since its egg began to hatch, or -1. */
    double born(float partial) { return ticks < 0 ? -1 : (ticks + partial) / 20.0; }
    double onward() { return onward; }

    /** Laid in its egg; gives back which way it will go, as near as can be to where its keeper is. */
    float begin(BlockPos at, boolean nested, double wanted, Player keeper, int since) {
        egg = at;
        bed = nested ? EggBirth.BED : 0;
        ticks = since;
        double far = EggBirth.near(mob.kind());
        if (keeper != null) far = Math.min(far, Math.max(EggBirth.OVER + .3, Math.sqrt(keeper.distanceToSqr(at.getX() + .5, keeper.getY(), at.getZ() + .5)) - .9));
        front = wanted;
        onward = -1;
        for (int i = 0; i < 16 && onward < 0; i++) {
            front = wanted + (i + 1) / 2 * (i % 2 == 0 ? 1 : -1) * Math.PI / 8;
            double floor = clear(far);
            if (Double.isNaN(floor)) continue;
            drop = floor - floor();
            onward = EggBirth.onward(far, pace());
        }
        if (onward < 0) front = wanted; // walled in: it stays where it is
        place(born(0));
        return (float) front;
    }
    private double floor() { return egg.getY() - (bed > 0 ? 1 : 0); }
    private double pace() { return mob.kind().library.clip("hatch_walk").speed() * mob.getScale() * EggBirth.lying(mob.kind(), mob.female())[2]; }
    /** The height of the ground it comes down on and walks over that way, or not a number when it cannot. */
    private double clear(double far) {
        double first = Double.NaN;
        var level = mob.level();
        for (double d = EggBirth.OVER; d < far + .35; d += .2) {
            Vec3 from = new Vec3(egg.getX() + .5 + Math.sin(front) * d, floor() + UP + .05, egg.getZ() + .5 + Math.cos(front) * d);
            HitResult hit = level.clip(new ClipContext(from, from.add(0, -UP - DOWN - .1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, mob));
            if (hit.getType() == HitResult.Type.MISS) return Double.NaN;
            Vec3 on = hit.getLocation();
            if (Double.isNaN(first)) first = on.y;
            AABB body = mob.getDimensions(mob.getPose()).makeBoundingBox(on.x, first + .02, on.z);
            if (Math.abs(on.y - first) > EVEN || !level.noCollision(mob, body.deflate(.02)) || level.containsAnyLiquid(body)) return Double.NaN;
        }
        return first;
    }

    /** One tick of it, on either side. False once it is over. */
    boolean tick() {
        if (ticks < 0) return false;
        double was = born(0);
        ticks++;
        double now = born(0), calls = EggBirth.calls(mob.kind());
        place(now);
        if (mob.level().isClientSide) return true;
        if (was < calls && now >= calls) mob.voice().began("hatch_squeak");
        if (now > EggBirth.rests(mob.kind(), onward) + STANDS) ticks = -1;
        return ticks >= 0;
    }
    /** Its feet are set so that all of it lies about the middle of the egg while it is curled. */
    private void place(double b) {
        double[] middle = EggBirth.lying(mob.kind(), mob.female());
        double size = mob.getScale(), along = EggBirth.far(mob.kind(), b, onward, pace()) - middle[0] * size, aside = -middle[1] * size, s = Math.sin(front), c = Math.cos(front);
        mob.setPos(egg.getX() + .5 + s * along - c * aside, floor() + EggBirth.high(mob.kind(), b, onward, bed, drop), egg.getZ() + .5 + c * along + s * aside);
        mob.setYRot((float) -Math.toDegrees(front));
        mob.yBodyRot = mob.yHeadRot = mob.getYRot();
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setOnGround(true);
        mob.fallDistance = 0;
    }

    // ---- told, and saved

    BlockPos egg() { return egg; }
    int ticks() { return ticks; }
    Quaternionf way() { return new Quaternionf((float) front, (float) bed, (float) drop, (float) onward); }
    void way(Quaternionf q) {
        front = q.x;
        bed = q.y;
        drop = q.z;
        onward = q.w;
    }
    void egg(BlockPos at) { egg = at; }
    /** A little off is left as it is. */
    void told(int since) { if (since < 0 || ticks < 0 || Math.abs(since - ticks) > 10) ticks = since; }

    void save(CompoundTag tag) {
        if (ticks < 0) return;
        CompoundTag own = new CompoundTag();
        own.putInt("Ticks", ticks);
        own.putLong("Egg", egg.asLong());
        own.putDouble("Front", front);
        own.putDouble("Bed", bed);
        own.putDouble("Drop", drop);
        own.putDouble("Onward", onward);
        tag.put("WyvernCradle", own);
    }
    void load(CompoundTag tag) {
        CompoundTag own = tag.getCompound("WyvernCradle");
        ticks = own.contains("Ticks") ? own.getInt("Ticks") : -1;
        egg = BlockPos.of(own.getLong("Egg"));
        front = own.getDouble("Front");
        bed = own.getDouble("Bed");
        drop = own.getDouble("Drop");
        onward = own.getDouble("Onward");
    }
}
