package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * The Rebuke (Jude 1:9, Zechariah 3:2 - "The Lord rebuke thee"): the Smite's key held instead of tapped. The same cost, the same
 * target, the foe's Sanctified consumed - but no light falls: no damage, no Echo. The foe is held for
 * {@link ProphetSettings#rebukeStunTicksPerLevel} per level consumed; demons and the undead flee for as long; a boss is only
 * interrupted. Free of the game; {@link DivineSmite} carries it out.
 */
public final class Rebuke {
    private Rebuke() {
    }

    public enum Response {
        /** Held where it stands: it cannot move or strike. */
        HOLD,
        /** It runs from the bearer. */
        FLEE,
        /** A boss: its blow is broken, nothing more. */
        INTERRUPT
    }

    /** A boss is only interrupted; a demon or an undead flees if it can walk away (else it is held). */
    public static Response response(boolean boss, boolean flees, boolean canFlee) {
        if (boss) {
            return Response.INTERRUPT;
        }
        return flees && canFlee ? Response.FLEE : Response.HOLD;
    }

    /** How long the Rebuke lasts, for this many counted levels of consumed Sanctified. */
    public static int ticks(Response response, int counted, ProphetSettings s) {
        return response == Response.INTERRUPT ? s.rebukeBossTicks() : Math.max(0, counted) * s.rebukeStunTicksPerLevel();
    }
}
