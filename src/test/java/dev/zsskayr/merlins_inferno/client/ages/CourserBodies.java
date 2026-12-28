package dev.zsskayr.merlins_inferno.client.ages;

import dev.zsskayr.merlins_inferno.client.scene.Body;

/** The Coursers as a scene has them, without a game about them. */
public final class CourserBodies {
    public static Body body(boolean female, double days) { return CourserBody.of(days, female); }
    /** Every age has clips drawn for its own legs. */
    public static double leg(boolean female, double days) { return 1; }
}
