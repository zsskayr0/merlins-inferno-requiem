package dev.zsskayr.merlins_inferno.entity.creature;

/**
 * What the mount HUD reads from a rideable creature, beside the health every LivingEntity has. Values must be synced to
 * the client. Hyde implements it now; the Wyverns will when they exist.
 */
public interface MountVitals {
    int mountStamina();
    int mountMaxStamina();
    default CreatureBond.Friendship friendship() { return CreatureBond.Friendship.UNEASY; }
    /** Drained to zero and still recovering: the creature refuses effort until it catches its breath. */
    default boolean mountExhausted() { return false; }
}
