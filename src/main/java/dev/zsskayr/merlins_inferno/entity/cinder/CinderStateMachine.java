package dev.zsskayr.merlins_inferno.entity.cinder;

import dev.zsskayr.merlins_inferno.entity.cinder.CinderAction.Kind;

/**
 * The Cinder's single behavioural state, with explicit entry rules. Server-only and free of game
 * classes, so the transition table is unit-tested. The entity decides <i>what</i> it wants; this
 * class decides whether that is allowed right now.
 *
 * <ul>
 *   <li>DEATH is terminal.</li>
 *   <li>HURT cuts in anywhere except a committed attack, at most once per reaction cooldown.</li>
 *   <li>Attacks, HURT and RISE otherwise play to the end; only {@link #abort} (the medium changed,
 *       the attack lost its aim) ends them early.</li>
 *   <li>Attacks start only from locomotion.</li>
 *   <li>Locomotion swaps wait a short dwell, so a flickering target cannot thrash the layer weights.</li>
 * </ul>
 */
public final class CinderStateMachine {
    private CinderAction current = CinderAction.SWIM;
    private int age = CinderAction.SWIM.dwell;
    /** The land pose has been raised since the serpent last left the lava. */
    private boolean risen;
    private int reactionCooldown;

    public CinderAction current() { return current; }
    public int age() { return age; }
    public boolean risen() { return risen; }
    /** A locked action that has not reached its last frame. */
    public boolean busy() { return current.locked() && current != CinderAction.DEATH && age < current.ticks; }
    public boolean finished() { return current.locked() && current != CinderAction.DEATH && age >= current.ticks; }

    public void tick() {
        age++;
        if (reactionCooldown > 0) reactionCooldown--;
    }

    public boolean canEnter(CinderAction next) {
        if (next == current || current == CinderAction.DEATH) return false;
        if (next == CinderAction.DEATH) return true;
        if (next == CinderAction.HURT) return reactionCooldown == 0 && !current.committed(age);
        if (busy()) return false;
        if (next.attacking()) return current.locomotion();
        if (next.locomotion() && current.locomotion()) return age >= current.dwell;
        return true;
    }

    /** Enters {@code next} if the rules allow it. */
    public boolean request(CinderAction next) {
        if (!canEnter(next)) return false;
        enter(next);
        return true;
    }

    /** Ends a locked action early because it can no longer continue. Never leaves DEATH. */
    public void abort(CinderAction next) {
        if (current != CinderAction.DEATH && next != current) enter(next);
    }

    public void die() { if (current != CinderAction.DEATH) enter(CinderAction.DEATH); }

    private void enter(CinderAction next) {
        current = next;
        age = 0;
        if (next == CinderAction.HURT) reactionCooldown = CinderTuning.HURT_REACTION_COOLDOWN;
    }

    // Land pose bookkeeping.
    public void leftLand() { risen = false; }
    public void markRisen() { risen = true; }

    /** The resting state for the current situation; what any finished action settles into. */
    public static CinderAction locomotionFor(boolean onLand, boolean risen, double coldTicks, boolean chasing) {
        if (onLand) return !risen ? CinderAction.RISE : coldTicks >= CinderTuning.COOLING_POSE_START ? CinderAction.COOLING : CinderAction.LAND_IDLE;
        return chasing ? CinderAction.FAST : CinderAction.SWIM;
    }

    /**
     * Loading never resumes an attack, a recoil or a death: those depend on aims and sources that are not saved.
     * Loops and the rise resume where they were, so a stranded Cinder does not replay its rise after a chunk reload.
     */
    public void restore(CinderAction saved, int savedAge, boolean savedRisen) {
        risen = savedRisen;
        CinderAction resumed = saved.kind == Kind.LOCOMOTION || saved == CinderAction.RISE ? saved
                : savedRisen ? CinderAction.LAND_IDLE : CinderAction.SWIM;
        current = resumed;
        age = resumed == saved ? Math.max(0, savedAge) : resumed.dwell;
        reactionCooldown = 0;
    }
}
