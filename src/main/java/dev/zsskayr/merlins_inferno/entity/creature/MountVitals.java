package dev.zsskayr.merlins_inferno.entity.creature;

/**
 * What the mount HUD reads from a rideable creature, beside the health every LivingEntity has. Values must be synced to
 * the client. Hyde implements it now; the Wyverns will when they exist.
 */
public interface MountVitals {
    int mountStamina();
    int mountMaxStamina();
    /** Negative hides the action. Otherwise return its normalized progress. */
    default float mountJumpProgress() { return -1; }
    /** Breath left for the charge while it runs, 0 to 1. Negative hides the action. */
    default float mountChargeProgress() { return -1; }
    /** Breath left for its fire while it blows, 0 to 1. Negative hides the action. */
    default float mountFireProgress() { return -1; }
    /** What had to rest can be used again: 0 to 1 as its ribbon comes out, then 1 for as long as it is told. Negative hides it. */
    default float mountRestedProgress() { return -1; }
    default CreatureBond.Friendship friendship() { return CreatureBond.Friendship.UNEASY; }
    /** Drained to zero and still recovering: the creature refuses effort until it catches its breath. */
    default boolean mountExhausted() { return false; }
}
