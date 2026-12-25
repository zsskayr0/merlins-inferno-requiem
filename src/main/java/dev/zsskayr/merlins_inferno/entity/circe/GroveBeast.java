package dev.zsskayr.merlins_inferno.entity.circe;

import java.util.EnumSet;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/** What the wolves and the pigs of Circe's house share: they are tamer than any beast should be, and whoever hurts one answers to her. */
public interface GroveBeast {
    /** How far a hurt beast is heard by its kind, and by her. */
    double HEARD_BY_WOLVES = 24, HEARD_BY_HER = 48;

    /** Keeps it where it is for so many ticks, looking at {@code at}: she is petting it. */
    void holdStill(int ticks, @Nullable Entity at);

    int stillFor();

    @Nullable Entity watched();

    /** It has something better to do than to be petted, or to stare at a visitor. */
    boolean busy();

    /** Who a wound is really from: the owner behind a pet, else whoever dealt it. Nobody for falls, fire and the like. */
    @Nullable
    static LivingEntity culprit(DamageSource source) {
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet && pet.getOwner() != null) by = pet.getOwner();
        return by instanceof LivingEntity living && !(by instanceof GroveBeast) && !(by instanceof CirceEntity) ? living : null;
    }

    /** One of them was hurt: the wolves near it turn on whoever did it, and so does she. */
    static void cry(Mob hurt, DamageSource source) {
        LivingEntity by = culprit(source);
        if (by == null || !(hurt.level() instanceof ServerLevel level) || by instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        for (GroveWolf wolf : level.getEntitiesOfClass(GroveWolf.class, hurt.getBoundingBox().inflate(HEARD_BY_WOLVES), LivingEntity::isAlive)) wolf.sic(by);
        for (CirceEntity circe : level.getEntitiesOfClass(CirceEntity.class, hurt.getBoundingBox().inflate(HEARD_BY_HER), LivingEntity::isAlive)) circe.provoke(by);
    }

    /** Stands still, eyes on whoever pets it. */
    final class Hold extends Goal {
        private final Mob mob;

        Hold(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override public boolean canUse() { return ((GroveBeast) this.mob).stillFor() > 0; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.mob.getNavigation().stop(); }

        @Override
        public void tick() {
            Entity at = ((GroveBeast) this.mob).watched();
            if (at != null) this.mob.getLookControl().setLookAt(at, 20, 40);
        }
    }

    /** Walks up to a visitor, stops a little too close, and looks at them for a while. */
    final class Greet extends Goal {
        private static final double SEES = 10, STOPS = 2.3;
        private final Mob mob;
        private final double pace;
        @Nullable private Player visitor;
        private int left, rest;

        Greet(Mob mob, double pace) {
            this.mob = mob;
            this.pace = pace;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.rest > 0) { this.rest--; return false; }
            if (((GroveBeast) this.mob).busy() || this.mob.getRandom().nextInt(reducedTickDelay(80)) != 0) return false;
            this.visitor = this.mob.level().getNearestPlayer(this.mob, SEES);
            return this.visitor != null && !this.visitor.isSpectator() && this.mob.hasLineOfSight(this.visitor);
        }

        @Override
        public boolean canContinueToUse() {
            return this.left > 0 && this.visitor != null && this.visitor.isAlive() && !((GroveBeast) this.mob).busy() && this.mob.distanceToSqr(this.visitor) < SEES * SEES * 2;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.left = 120 + this.mob.getRandom().nextInt(120); }
        @Override public void stop() { this.visitor = null; this.rest = reducedTickDelay(200); this.mob.getNavigation().stop(); }

        @Override
        public void tick() {
            this.left--;
            this.mob.getLookControl().setLookAt(this.visitor, 20, 40);
            if (this.mob.distanceToSqr(this.visitor) <= STOPS * STOPS) this.mob.getNavigation().stop();
            else if (this.left % 10 == 0) this.mob.getNavigation().moveTo(this.visitor, this.pace);
        }
    }
}
