package dev.zsskayr.merlins_inferno.entity.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

import dev.zsskayr.merlins_inferno.entity.StarvedEntity;

/**
 * Vanilla melee pursuit and cadence, but the blow is started rather than dealt: {@link StarvedEntity#beginStrike}
 * plays the strike and deals the damage on its impact frame.
 */
public class StarvedStrikeGoal extends MeleeAttackGoal {
    private final StarvedEntity starved;

    public StarvedStrikeGoal(StarvedEntity starved) {
        super(starved, 1.0, true);
        this.starved = starved;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (this.canPerformAttack(target) && !this.starved.isStriking()) {
            this.resetAttackCooldown();
            this.starved.beginStrike(target);
        }
    }
}
