package dev.zsskayr.merlins_inferno.mark.prophet;

import java.util.EnumSet;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A rebuked demon or undead runs from the Prophet who rebuked it, for as long as the Rebuke lasts. Given to every mob of the
 * {@code merlins_inferno:rebuke_flees} tag as it joins the world ({@link ProphetHandler}); idle until {@link #flee} is called. It
 * takes the movement and the gaze, so no attack goal runs meanwhile.
 */
public final class RebukedFleeGoal extends Goal {
    private static final String UNTIL = "merlins_inferno_rebuked_until";
    private static final String FROM = "merlins_inferno_rebuked_from";
    private static final double SPEED = 1.3;

    private final PathfinderMob mob;
    @Nullable
    private Player from;

    public RebukedFleeGoal(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** Makes the mob flee {@code bearer} for {@code ticks}. */
    public static void flee(PathfinderMob mob, Player bearer, int ticks) {
        CompoundTag data = mob.getPersistentData();
        data.putLong(UNTIL, mob.level().getGameTime() + ticks);
        data.putUUID(FROM, bearer.getUUID());
        if (mob.getTarget() == bearer) {
            mob.setTarget(null);
        }
        mob.getNavigation().stop();
    }

    private boolean active() {
        CompoundTag data = this.mob.getPersistentData();
        return data.contains(UNTIL) && this.mob.level().getGameTime() < data.getLong(UNTIL) && data.hasUUID(FROM);
    }

    @Override
    public boolean canUse() {
        if (!this.active()) {
            return false;
        }
        UUID id = this.mob.getPersistentData().getUUID(FROM);
        this.from = this.mob.level().getPlayerByUUID(id);
        return this.from != null && this.from.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return this.active() && this.from != null && this.from.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (this.from == null) {
            return;
        }
        if (this.mob.getTarget() == this.from) {
            this.mob.setTarget(null);
        }
        if (this.mob.getNavigation().isDone()) {
            Vec3 away = DefaultRandomPos.getPosAway(this.mob, 16, 7, this.from.position());
            if (away != null) {
                this.mob.getNavigation().moveTo(away.x, away.y, away.z, SPEED);
            }
        }
    }

    @Override
    public void stop() {
        this.from = null;
        this.mob.getNavigation().stop();
        CompoundTag data = this.mob.getPersistentData();
        if (!this.active()) {
            data.remove(UNTIL);
            data.remove(FROM);
        }
    }
}
