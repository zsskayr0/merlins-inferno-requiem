package dev.zsskayr.merlins_inferno.celestial;

import java.util.OptionalInt;
import java.util.function.IntFunction;

/**
 * The rules for a fallen Celestial's rewards, free of the game so they can be tested on their own. The world side lives in
 * {@link CelestialRewardHandler} and {@code entity.celestial.CelestialBossEntity}.
 * <p>
 * Delivery order for a valid defeat, each step only if the one before is impossible: the reward chest where it fell; the
 * reward chest at the last safe ground the angel stood on; the loose drops moved to that ground (protected, never
 * despawning); held in custody ({@link RewardEscrow}) and handed to one of the players who fought it.
 */
public final class CelestialRewards {
    /** How far below the death the drops may fall and still count as landing safely. */
    public static final int MAX_FALL = 32;

    /** What a block in a column is, as far as falling loot cares. */
    public enum Ground {
        /** Nothing to stop a falling item. */
        AIR,
        /** Something an item rests on. */
        SOLID,
        /** Water or lava: the loot would sink, float away or be out of reach. */
        FLUID
    }

    private CelestialRewards() {
    }

    /**
     * Whether a Celestial's death earns its rewards: a player must have hurt it, and a hunter sent by the pursuit must still be
     * the pursuit's current one. A {@code /kill}, the void, or the environment alone earn nothing (and for a hunter, the
     * encounter only goes back to pending).
     */
    public static boolean earned(boolean hurtByPlayer, boolean sentByPursuit, boolean currentHunter) {
        return hurtByPlayer && (!sentByPursuit || currentHunter);
    }

    /**
     * Where loot dropped at {@code fromY} comes to rest: the y just above the first solid block within {@link #MAX_FALL} below
     * (inclusive of {@code fromY} itself), or empty if it falls into a fluid, out of the world ({@code minY}) or farther than
     * that - the cases where the death spot is not a safe place for the rewards.
     */
    public static OptionalInt landingY(IntFunction<Ground> column, int fromY, int minY) {
        for (int y = fromY; y >= minY && y >= fromY - MAX_FALL; y--) {
            Ground ground = column.apply(y);
            if (ground == Ground.FLUID) {
                return OptionalInt.empty();
            }
            if (ground == Ground.SOLID) {
                return OptionalInt.of(y + 1);
            }
        }
        return OptionalInt.empty();
    }
}
