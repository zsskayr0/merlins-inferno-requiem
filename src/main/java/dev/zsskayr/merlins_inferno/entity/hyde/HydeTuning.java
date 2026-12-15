package dev.zsskayr.merlins_inferno.entity.hyde;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;

/**
 * One Hyde's own numbers: the species base with its traits applied. Movement, breath, the AI and the profile all read
 * them from here, so a reading on the profile is the value in play. Pure Java, no game state.
 */
public final class HydeTuning {
    /** The species base, the old Balanced build. */
    public static final double BASE_SPRINT = 24 / 20.0;
    public static final int BASE_JUMP_COST = 55, BASE_CHARGE_COST = 180, PANT_BELOW = 500;
    public static final HydeTuning BASE = new HydeTuning(StatSheet.NONE);

    private final StatSheet sheet;
    private final double sprint;
    private final int capacity, jumpCost, chargeCost;
    private final HydeLocomotion.Handling handling;

    public HydeTuning(StatSheet sheet) {
        this.sheet = sheet;
        sprint = BASE_SPRINT * sheet.multiplier(SPRINT_SPEED);
        capacity = (int)Math.round(HydeEffort.CAPACITY * sheet.multiplier(MAX_STAMINA));
        jumpCost = (int)Math.round(BASE_JUMP_COST * sheet.multiplier(LOCOMOTION_COST));
        chargeCost = (int)Math.round(BASE_CHARGE_COST * sheet.multiplier(CHARGE_COST));
        handling = new HydeLocomotion.Handling(sheet.multiplier(ACCELERATION), sheet.multiplier(BRAKING),
                sheet.multiplier(TURN_CONTROL), sheet.multiplier(MOMENTUM_RETENTION));
    }

    public StatSheet sheet() { return sheet; }

    /** Top pace at a sprint, blocks a tick. Traits move it by a few percent at most, so a party still travels together. */
    public double sprintSpeed() { return sprint; }
    /** Tenths of stamina. */
    public int capacity() { return capacity; }
    /** A full bound. Jumping is locomotion: what eases a run eases a leap. */
    public int jumpCost() { return jumpCost; }
    public int chargeCost() { return chargeCost; }
    public double locomotion() { return sheet.multiplier(LOCOMOTION_COST); }
    public double recovery() { return sheet.multiplier(STAMINA_RECOVERY); }
    public double climb() { return sheet.multiplier(CLIMB_COST); }
    public double chargeBurn() { return sheet.multiplier(CHARGE_COST); }
    public double jumpPower() { return sheet.multiplier(JUMP_POWER); }
    public double healing() { return sheet.multiplier(HEALING); }
    /** Bite and charge alike: one strength, applied once. */
    public double strength() { return sheet.multiplier(ATTACK_DAMAGE); }
    public HydeLocomotion.Handling handling() { return handling; }
    public double multiplier(CreatureStat stat) { return sheet.multiplier(stat); }

    /** Footing on poor ground: a better grip closes part of the gap to firm ground, never more. */
    public double traction(double surface) {
        return surface >= 1 ? surface : 1 - (1 - surface) / sheet.multiplier(GRIP);
    }
}
