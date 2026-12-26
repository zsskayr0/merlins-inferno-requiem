package dev.zsskayr.merlins_inferno.client;

/** Frame-time interpolation of server snapshots. Never predicts beyond the last received progress. */
final class PandoraAnimation {
    private long snapshotTime, completionTime = -1;
    private int completionSerial = -1;
    private boolean crafting;
    private float fromProgress, targetProgress, progress, flash;

    void update(long now, boolean active, float serverProgress, int serial) {
        if (serial != completionSerial) {
            if (completionSerial >= 0) completionTime = now;
            completionSerial = serial;
        }
        if (active) {
            if (!crafting) {
                fromProgress = 0;
                targetProgress = serverProgress;
                snapshotTime = now;
                completionTime = -1;
            } else if (serverProgress != targetProgress) {
                fromProgress = sample(now);
                targetProgress = serverProgress;
                snapshotTime = now;
            }
            progress = sample(now);
        } else progress = 0;
        crafting = active;
        flash = completionTime < 0 ? 0 : 1 - smooth((now - completionTime) / 650.0F);
    }

    private float sample(long now) {
        float t = Math.clamp((now - snapshotTime) / 50.0F, 0, 1);
        return fromProgress + (targetProgress - fromProgress) * t;
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    float progress() { return progress; }
    /** 1 when something has just been finished, then down to 0. */
    float flash() { return flash; }
}
