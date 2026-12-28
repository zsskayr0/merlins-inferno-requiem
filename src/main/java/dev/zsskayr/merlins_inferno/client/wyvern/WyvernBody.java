package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.client.scene.Body;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;

/** A wyvern of some age as a scene has it. */
public final class WyvernBody extends Body {
    private static final String[][][] LIMBS = {{{"thigh_R", "shin_R"}, {"shin_R", "ankle_R"}}, {{"thigh_L", "shin_L"}, {"shin_L", "ankle_L"}}, {{"wing_arm_R", "wing_forearm_R"}}, {{"wing_arm_L", "wing_forearm_L"}}};
    private static final Build BUILD = new Build(new String[]{"neck_1", "neck_2", "neck_3", "neck_4", "neck_5"}, "tail_1", WyvernModel.HOLDS, LIMBS, new int[]{3, 3, 1, 1}, .40, .80,
            new double[]{0, .13, .16, .18, .18, .35}, far -> far < 1.1 ? far : Math.max(.25, 1.1 - (far - 1.1) * .55), -.9, null,
            "(tail|toe|foot|ankle|shin|thigh|horn|wing_hand).*", "head|jaw|neck_[345]", "head|jaw|neck_[45]", "(head|jaw|horn|toe|foot|ankle).*");

    public final WyvernModel body;
    private final WyvernSpecies kind;
    private final double days;

    public WyvernBody(WyvernModel body, WyvernSpecies kind, double days) {
        super(body, body.points, body.owner, body.grows(), soft(body), BUILD);
        this.body = body;
        this.kind = kind;
        this.days = days;
    }
    private static boolean[] soft(WyvernModel model) {
        boolean[] out = model.grows();
        for (int q = 0; q < out.length; q++) out[q] |= model.names[model.owner[q]].matches("(skin|finger|top|web|eye|pupil|lid|hood|petal|brow).*");
        return out;
    }
    @Override public double[][] move(String name, double t, boolean flip) {
        double age = Math.min(WyvernAge.gait(days), 2), poise = WyvernAge.poise(days);
        boolean run = name.equals("run");
        if (age < 2 && (run || name.equals("walk"))) { // the two gaits it is between, with their feet together
            double strides = t / kind.library.clip(name).seconds();
            int i = Math.min(1, (int) age);
            return WyvernModel.blend(stride(run, i, strides, flip), stride(run, i + 1, strides, flip), age - i);
        }
        var own = kind.library;
        if (poise < 1 && own.clip(name).loop() && (own.pool("stand").contains(name) || own.pool("sleep").contains(name))) // the smallest stand and sleep in their own way
            return WyvernModel.blend(drawn(name.startsWith("sleep") ? "hatch_sleep" : "hatch_idle", t, flip), drawn(name, t, flip), poise);
        return drawn(name, t, flip);
    }
    private double[][] stride(boolean run, int age, double strides, boolean flip) {
        String name = age == 2 ? run ? "run" : "walk" : (age == 1 ? "juv_" : "hatch_") + (run ? "run" : "walk");
        return drawn(name, strides / new int[]{4, 2, 1}[age] * kind.library.clip(name).seconds(), flip);
    }
    private double[][] drawn(String name, double t, boolean flip) {
        var clip = kind.library.clip(name);
        double at = clip.loop() ? WyvernAnimator.round(t, clip.seconds()) : Vec.clamp(t, 0, clip.seconds());
        return flip ? body.adult.mirrored(name, at) : body.adult.clip(name, at);
    }
    @Override public double[][] fit(double[][] L) { return body.fit(L, 1); }
}
