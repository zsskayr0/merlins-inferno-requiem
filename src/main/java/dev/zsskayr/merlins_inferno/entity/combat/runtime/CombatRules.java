package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import javax.annotation.Nullable;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Poise;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;

/**
 * What makes one boss's fight its own: its moves, its phases, how it carries itself between blows and what it answers
 * with. The {@link CombatBrain} runs the timelines; this decides everything that is a matter of character.
 */
public abstract class CombatRules {
    public abstract MoveSet moves();

    /** 1, 2 or 3 for the health left. */
    public abstract int phase(float health, float maxHealth);

    /**
     * The health a single blow may not take the body below: the next phase's threshold under {@code health}, so no blow
     * skips a phase. 0 when there is none left.
     */
    public abstract float phaseFloor(float health, float maxHealth);

    /** The move that announces {@code phase}, or {@code null}. */
    @Nullable
    public abstract String phaseMove(int phase);

    public abstract String staggerMove();

    public abstract DamageSource source(Mob boss, Hit.Kind kind);

    /** The same, for a blow that reaches its victim through something the boss loosed: a shield is raised against that. */
    public DamageSource source(Mob boss, Hit.Kind kind, Entity carrier) {
        return source(boss, kind);
    }

    /** Who these blows may touch. */
    public abstract boolean canStrike(Mob boss, LivingEntity living);

    /** Players take a blow as written; what other creatures take is the boss's own matter. */
    public float damageAgainst(Entity victim, float damage) {
        return damage;
    }

    /** Whether the body may go to {@code point} (an altar's leash, a border). */
    public boolean withinLeash(Mob boss, Vec3 point) {
        return true;
    }

    /** Game time before which the body does nothing but arrive. */
    public long introUntil(Mob boss) {
        return Long.MIN_VALUE;
    }

    /** Whether something outside the engine holds the body still this tick. */
    public boolean held(Mob boss) {
        return false;
    }

    /** How far the body rises for a blow from the sky: this much air must be free above it. */
    public double riseHeight() {
        return 8;
    }

    public double sidestep() {
        return 4;
    }

    public double hopBack() {
        return 6;
    }

    /** How much more the body takes while {@code move} lasts; 1 for nothing. */
    public float vulnerability(MoveDef move) {
        return 1;
    }

    /**
     * The share of the victim's armour that still counts against one of this body's blows: 1 for all of it. Armour that
     * shrugged off four fifths of every blow would leave a boss with nothing to threaten with but numbers.
     */
    public float armourKept(DamageSource source) {
        return 1;
    }

    /** How much of a blow from {@code source} reaches the body at all; 1 for all of it. */
    public float damageFrom(DamageSource source) {
        return 1;
    }

    /** The poise a blow of {@code dealt} health takes. */
    public double poiseDamage(DamageSource source, float dealt) {
        return Poise.blow(dealt);
    }

    /** A move that must begin now, before any choice is weighed: a counter, a change of stance. {@code null} for none. */
    @Nullable
    public abstract String reaction(CombatBrain brain, Situation situation, long now);

    /** Between moves: where to stand, how to close in. */
    public abstract void position(CombatBrain brain, LivingEntity target, Situation situation, long now);

    /**
     * How much the body wants {@code move} as its next opener, over what the move scored for itself: what it has been
     * doing lately, where the fight should go next. 0 forbids it.
     */
    public double weight(CombatBrain brain, MoveDef move, Situation situation, long now) {
        return 1;
    }

    /** A line for the debug status and trace: whatever the rules keep in mind between moves. */
    public String mind() {
        return "";
    }

    /** With nobody to fight. */
    public void idle(CombatBrain brain, long now) {
    }

    /** {@code move} is about to begin: the side it goes to may still be chosen. */
    public void onBegin(CombatBrain brain, MoveDef move) {
    }

    /** Every tick of {@code move} that counts, after the body has turned and been carried: what it conjures, it conjures here. */
    public void onTick(CombatBrain brain, MoveDef move, int tick) {
    }

    /** The aim of {@code move} was frozen this tick. */
    public void onLock(CombatBrain brain, MoveDef move) {
    }

    /** {@code window} opened this tick. */
    public void onWindow(CombatBrain brain, MoveDef move, Window window) {
    }

    /** {@code victim} was reached; {@code landed} when the blow went through (it was not blocked or shrugged off). */
    public void onHit(CombatBrain brain, MoveDef move, Window window, LivingEntity victim, boolean landed) {
    }

    /** The move is over. {@code chainEnded} when no link carried on from it. */
    public void onEnd(CombatBrain brain, MoveDef move, boolean chainEnded, long now) {
    }
}
