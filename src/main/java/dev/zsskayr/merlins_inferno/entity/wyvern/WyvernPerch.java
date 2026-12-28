package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The smallest of the young on their keeper's shoulder: put there by hand, or climbing up of themselves,
 * the more often the closer they are and the more they are one for company and play. They get down when their keeper
 * crouches, is hurt, swims, glides, sleeps or climbs on anything.
 */
final class WyvernPerch {
    /** The longest one a shoulder bears, in blocks: 2 as it is read. */
    private static final double LONGEST = 2.05;
    /** Ticks between two thoughts of climbing up, and after getting down before the next. */
    private static final int THINKS = 100, STAYS_DOWN = 2400;
    private static final double REACH = 4;

    private final WyvernEntity mob;
    private int down;

    WyvernPerch(WyvernEntity mob) { this.mob = mob; }

    private boolean small() { return mob.kind().body.length() * mob.getAttributeValue(Attributes.SCALE) < LONGEST; }

    /** Whether it can be on that one's shoulder now. */
    private boolean fits(Player owner) {
        return small() && mob.isAlive() && !mob.down() && !mob.flying() && !mob.emerging()
                && owner.isAlive() && !owner.isSpectator() && owner.level() == mob.level() && owner.getUUID().equals(mob.getOwnerUUID())
                && !owner.isShiftKeyDown() && !owner.isPassenger() && !owner.isInWater() && !owner.isInLava() && !owner.isFallFlying()
                && !owner.isSleeping() && owner.hurtTime == 0;
    }

    private boolean taken(Player owner) {
        return !mob.level().getEntitiesOfClass(WyvernEntity.class, owner.getBoundingBox().inflate(3),
                one -> one != mob && one.perchedOn() == owner.getId()).isEmpty();
    }

    /** Up, if there is room for it. */
    boolean climbs(Player owner) {
        if (mob.perched() || !fits(owner) || taken(owner)) return false;
        mob.perchedOn(owner.getId());
        mob.noPhysics = true;
        follow();
        return true;
    }

    private void leaves() {
        mob.perchedOn(0);
        mob.noPhysics = false;
        down = STAYS_DOWN;
        Player owner = mob.getOwner() instanceof Player player && player.level() == mob.level() ? player : null;
        if (owner != null) mob.moveTo(owner.getX(), owner.getY(), owner.getZ(), mob.getYRot(), 0);
    }

    /** Server, every tick. */
    void tick() {
        if (mob.perched()) {
            if (!(mob.getOwner() instanceof Player owner) || !fits(owner)) leaves();
            return;
        }
        if (down > 0) down--;
        if (down > 0 || (mob.tickCount + mob.getId()) % THINKS != 0 || !small() || !mob.owned()) return;
        if (!(mob.getOwner() instanceof Player owner) || !owner.onGround() || mob.distanceToSqr(owner) > REACH * REACH
                || mob.order() == dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order.STAY || mob.getTarget() != null) return;
        int closeness = mob.friendship().ordinal() - CreatureBond.Friendship.FRIENDS.ordinal();
        if (closeness < 0) return;
        Temperament nature = mob.individuality().temperament();
        double keen = (nature.now(Temperament.Scale.COMPANIONSHIP) + nature.now(Temperament.Scale.PLAY)) / 200;
        if (mob.getRandom().nextDouble() < .06 * (1 + closeness) * keen * keen) climbs(owner);
    }

    /** Puts it where its keeper's shoulder is. */
    void follow() {
        if (!(mob.level().getEntity(mob.perchedOn()) instanceof Player owner)) return;
        Vec3 at = shoulder(owner.position(), owner.yBodyRot);
        mob.setPos(at);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setYRot(owner.yBodyRot);
        mob.yBodyRot = mob.yHeadRot = owner.yBodyRot;
        mob.fallDistance = 0;
        mob.setOnGround(true);
    }

    static Vec3 shoulder(Vec3 feet, float yaw) {
        return feet.add(new Vec3(-.36, 1.42, 0).yRot(-yaw * ((float) Math.PI / 180)));
    }
}
