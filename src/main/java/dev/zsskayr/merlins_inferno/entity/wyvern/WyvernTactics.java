package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * How a wyvern goes about a fight. What is small and weak it bites. What is big and strong it goes round on the wing, out of its
 * reach and with its face to it, and wears down with single shots; if that has not settled it in a while, it pours out all it has.
 */
public final class WyvernTactics {
    /** From this on it is too much to be bitten to death. */
    private static final double MIGHTY = 1.5;
    /** Ticks of single shots before it holds its breath on them. */
    static final int PATIENCE = 240;
    /** How far from them it goes round, and how high over them, in blocks; and how much of that further off it flies up to them. */
    static final double RING = 15, OVER = 8;
    private static final double FAR = 1.9, HASTE = 28;
    private WyvernTactics() {}

    /** By the bites it would take, how hard it strikes back and how big it is; a player is .4 or so and an iron golem over 2. */
    public static double might(double health, double armor, double damage, double wide, double tall, double bite) {
        return health * (1 + armor / 25) / (5 * Math.max(bite, 1)) + Math.min(damage / 20, .75) + Math.min(wide * wide * tall / 6, 1);
    }
    public static boolean mighty(double might) { return might >= MIGHTY; }
    public static boolean mighty(LivingEntity one, double bite) {
        double damage = one.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? one.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
        return mighty(might(one.getMaxHealth(), one.getArmorValue(), damage, one.getBbWidth(), one.getBbHeight(), bite));
    }

    /** One tick of going round {@code prey}, to the right of it or to the left, never lower than {@code least}. */
    static FlightInput round(FlightSim sim, double[] prey, double least, int side) {
        double dx = prey[0] - sim.p[0], dz = prey[2] - sim.p[2], away = Math.hypot(dx, dz), up = Math.max(prey[1] + OVER, least) - sim.p[1];
        double face = Math.atan2(-dx, -dz);
        if (away > RING * FAR) {
            sim.most = HASTE;
            return new FlightInput(face, clamp(Math.atan2(up, away), -.6, .8), true, false, false, false, 0, clamp(up / 4, -1.5, 1.5));
        }
        // too near it slips outwards, too far inwards
        double lean = clamp((away - RING) / RING * 1.6, -.8, .8) * side;
        return new FlightInput(face + lean, 0, false, true, false, false, side, clamp(up / 4, -1.5, 1.5));
    }
}
