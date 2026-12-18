package dev.zsskayr.merlins_inferno.entity.celestial;

import java.util.EnumSet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

/**
 * A hunting Celestial's first and strongest wish: its own prey. While the hunted player is near and fair game it ignores
 * everyone else (a third party who hits it is only fought when the prey is out of reach).
 */
public class HuntPreyGoal extends TargetGoal {
    private final CelestialBossEntity hunter;

    public HuntPreyGoal(CelestialBossEntity hunter) {
        super(hunter, false, false);
        this.hunter = hunter;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    private ServerPlayer validPrey() {
        ServerPlayer prey = this.hunter.prey();
        if (prey == null || prey.level() != this.hunter.level() || !prey.isAlive() || prey.isSpectator() || prey.isCreative()) {
            return null;
        }
        double range = this.getFollowDistance();
        return prey.distanceToSqr(this.hunter) <= range * range ? prey : null;
    }

    @Override
    public boolean canUse() {
        ServerPlayer prey = this.validPrey();
        return prey != null && this.hunter.getTarget() != prey;
    }

    @Override
    public void start() {
        ServerPlayer prey = this.validPrey();
        if (prey != null) {
            this.mob.setTarget(prey);
            this.targetMob = prey;
        }
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer prey = this.validPrey();
        return prey != null && this.mob.getTarget() == prey;
    }
}
