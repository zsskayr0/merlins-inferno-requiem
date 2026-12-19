package dev.zsskayr.merlins_inferno.client.paper;

import dev.zsskayr.merlins_inferno.client.MountHudConfig;

/** The curves and clock the paper screens share. Every span stretches with the HUD's motion setting; at 0 all is done at once. */
public final class PaperMotion {
    private PaperMotion() {}

    public static float weight() { return MountHudConfig.MOTION.get().floatValue(); }

    public static float unit(float x) { return Math.clamp(x, 0f, 1f); }

    /** Eases out: fast away, gentle arrival. */
    public static float out(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** 0 to 1 over a stretch that starts {@code at} milliseconds after {@code from}; all done at once with motion off. */
    public static float since(long now, long from, float at, float span) {
        float weight = weight();
        return weight == 0 ? 1 : unit((now - from - at * weight) / (span * weight));
    }
}
