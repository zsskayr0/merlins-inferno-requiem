package dev.zsskayr.merlins_inferno.client.ages;

import dev.zsskayr.merlins_inferno.client.scene.Body;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;

/** The Krandals as a scene has them, without a game about them. */
public final class KrandalBodies {
    public static final AgeRig RIG = AgeRig.read("krandal");

    public static Body body(boolean female, double days) { return AgedBody.of(AgedBody.KRANDAL, AgeForm.KRANDAL, RIG, days, female); }
    public static double leg(boolean female, double days) { return KrandalAge.stride(days, female); }
}
