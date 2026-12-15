package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import java.util.UUID;

/**
 * A challenge belongs to one player and one uninterrupted encounter. Never persisted as ownership. How many dodges it
 * takes and how long the young one keeps at it come from its personality.
 */
public final class HydeResolve {
    /** After the last dodge the young one waits this long for the hand. */
    public static final int SUBMIT_WINDOW = 160;
    private UUID challenger;
    private int remaining, window;
    public int remaining() { return remaining; }
    public boolean active() { return challenger != null; }
    public boolean submitted() { return active() && remaining == 0; }
    public boolean matches(UUID player) { return player != null && player.equals(challenger); }
    public boolean canAccept(UUID player) { return submitted() && matches(player); }

    public boolean begin(UUID player, boolean young, Personality personality) {
        if (!young || player == null || active()) return false;
        challenger = player;
        remaining = personality.tamingDodges;
        window = personality.tamingWindow;
        return true;
    }
    public boolean evade(UUID player) {
        if (!matches(player) || submitted()) return false;
        if (--remaining == 0) window = SUBMIT_WINDOW;
        return true;
    }
    public void tick(boolean nearby) {
        if (active() && (!nearby || --window <= 0)) cancel();
    }
    public void cancel() {
        challenger = null;
        remaining = window = 0;
    }
}
