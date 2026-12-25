package dev.zsskayr.merlins_inferno.entity.hyde;

/**
 * The warning a grown wild Hyde gives a player before it may charge them: it growls its time out first, and it charges only
 * one who then insists. Distances are the player's, in blocks, from where it stood as it began, so that its own steps do not
 * count as theirs. Pure Java, no game state.
 */
final class HydeThreat {
    /** Ticks of growling before any charge, and how many of them a player has to take it in: what they do in those is not held against them. */
    static final int GROWLS = 40, HEEDS = 20;
    /** Coming this much closer is insisting, and so is still standing this near when the growl is over. */
    static final double CLOSER = 2, STAYS = 7;
    private int growled;
    private double farthest;
    private boolean insisted;

    void begin() {
        growled = 0;
        farthest = 0;
        insisted = false;
    }
    /** One tick with the player there. {@code growling}: it is at it now. {@code struck}: they have hit it. */
    void watch(double away, boolean growling, boolean struck) {
        if (growling) growled++;
        farthest = growled < HEEDS ? away : Math.max(farthest, away);
        if (struck || away < farthest - CLOSER || growled() && away < STAYS) insisted = true;
    }
    /** It has growled long enough for anybody to have heard. */
    boolean growled() { return growled >= GROWLS; }
    boolean charges() { return growled() && insisted; }
}
