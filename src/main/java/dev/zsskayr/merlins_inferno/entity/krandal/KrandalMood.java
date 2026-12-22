package dev.zsskayr.merlins_inferno.entity.krandal;

/** How it holds itself when it is not going anywhere. The server decides; the client picks the loop. */
public enum KrandalMood {
    NEUTRAL(KrandalClip.IDLE), ALERT(KrandalClip.ALERT), THREAT(KrandalClip.THREAT), REST(KrandalClip.BELLY_REST),
    WATCH(KrandalClip.REST_WATCH), SUBMIT(KrandalClip.SUBMIT), TAMED(KrandalClip.TAMED_IDLE);

    /** The loop it stands in on land. */
    public final KrandalClip loop;
    KrandalMood(KrandalClip loop) { this.loop = loop; }

    private static final KrandalMood[] ALL = values();
    public static KrandalMood of(int ordinal) { return ordinal < 0 || ordinal >= ALL.length ? NEUTRAL : ALL[ordinal]; }
    /** Lying on its belly, one way or another. */
    public boolean lying() { return this == REST || this == WATCH; }

    /** The clip that carries it from one bearing to the next, or null when the loops meet as they are. */
    public static KrandalClip passage(KrandalMood from, KrandalMood to) {
        if (from == to) return null;
        if (to.lying() && !from.lying()) return KrandalClip.LIE_DOWN;
        if (from.lying() && !to.lying()) return KrandalClip.RISE;
        if (to == THREAT) return KrandalClip.THREAT_START;
        if (from == THREAT) return KrandalClip.THREAT_END;
        if (to == ALERT) return KrandalClip.NOTICE;
        if (from == ALERT && to == NEUTRAL) return KrandalClip.ALERT_END;
        return null;
    }
}
