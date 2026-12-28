package dev.zsskayr.merlins_inferno.client.ages;

import dev.zsskayr.merlins_inferno.client.scene.Body;

/** The Hydes as a scene has them, without a game about them. */
public final class HydeBodies {
    private static final AgeRig RIG = AgeRig.read("hyde");

    public static Body body(boolean female, double days) { return AgedBody.of(AgedBody.HYDE, AgeForm.HYDE, RIG, days, female); }
    public static double leg(boolean female, double days) {
        int step = MountAges.step(RIG, days);
        return step == 0 && !female ? 1 : new AgeBody(RIG, AgeForm.HYDE, MountAges.day(RIG, step), female).leg;
    }
}
