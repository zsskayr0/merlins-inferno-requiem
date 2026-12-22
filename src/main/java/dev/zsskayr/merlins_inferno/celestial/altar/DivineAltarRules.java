package dev.zsskayr.merlins_inferno.celestial.altar;

/**
 * The divine altar's rules, free of the game. One altar serves both angels: the halo laid on it says who descends. Nothing here
 * reads or writes the world's pursuit; the altar only asks whether the halo's angel already fell to it.
 */
public final class DivineAltarRules {
    private DivineAltarRules() {
    }

    /** Which angel a halo calls. */
    public enum Angel {
        /** Halo of the Messenger. */
        GEVRIEL,
        /** Halo of the Unanswered. */
        MIKHAEL
    }

    /** Why an invocation is refused, in the order it is checked; {@link #NONE} lets it through. Nothing is consumed on a refusal. */
    public enum Refusal {
        NONE,
        /** The halo's angel has not yet been defeated by this world's pursuit (so the two can never be out at once). */
        NOT_YET_DEFEATED,
        /** The altar is calling, or fighting, an angel already. */
        BUSY,
        COOLDOWN,
        NO_OFFERING,
        /** Not enough free space around the altar for the fight. */
        NO_ROOM
    }

    /** How an encounter ended. */
    public enum Outcome {
        /** The angel fell to the players: the halo goes back, the offering stays spent. */
        VICTORY,
        /** The angel ascended or died with no player's hand in it: the halo and the offering both go back. */
        FAILURE
    }

    /** Whether the world's pursuit has already defeated the halo's angel: Gevri'el for the Messenger, Mikha'el (the pursuit done) for the Unanswered. */
    public static boolean unlocked(Angel angel, boolean gevrielDefeated, boolean mikhaelDefeated) {
        return angel == Angel.GEVRIEL ? gevrielDefeated || mikhaelDefeated : mikhaelDefeated;
    }

    public static Refusal check(Angel angel, boolean gevrielDefeated, boolean mikhaelDefeated, boolean busy, long now, long readyAt,
            boolean hasOffering, boolean roomClear) {
        if (!unlocked(angel, gevrielDefeated, mikhaelDefeated)) {
            return Refusal.NOT_YET_DEFEATED;
        }
        if (busy) {
            return Refusal.BUSY;
        }
        if (now < readyAt) {
            return Refusal.COOLDOWN;
        }
        if (!hasOffering) {
            return Refusal.NO_OFFERING;
        }
        if (!roomClear) {
            return Refusal.NO_ROOM;
        }
        return Refusal.NONE;
    }

    /** The encounter is won only by an angel that died and whose death earned rewards (some player hurt it). */
    public static Outcome outcome(boolean angelDied, boolean rewardsEarned) {
        return angelDied && rewardsEarned ? Outcome.VICTORY : Outcome.FAILURE;
    }

    public static boolean returnsOffering(Outcome outcome) {
        return outcome == Outcome.FAILURE;
    }

    public static int cooldownAfter(Outcome outcome, DivineAltarSettings settings) {
        return outcome == Outcome.VICTORY ? settings.defeatCooldownTicks() : settings.failureCooldownTicks();
    }

    /** No participant has been near the altar since {@code lastPresence}, for at least the settings' abandonment time. */
    public static boolean abandoned(long lastPresence, long now, DivineAltarSettings settings) {
        return now - lastPresence >= settings.abandonTicks();
    }

    /**
     * Whether the encounter ends now because every participant has fallen: some of them are online, and every one who is,
     * is dead. Participants who are all offline are left to the abandonment clock instead.
     */
    public static boolean allFallen(int online, int dead) {
        return online > 0 && dead >= online;
    }
}
