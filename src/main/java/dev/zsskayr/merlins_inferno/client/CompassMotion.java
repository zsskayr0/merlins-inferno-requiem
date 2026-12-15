package dev.zsskayr.merlins_inferno.client;

/** Animation in milliseconds and quarter turns, independent of hit testing. */
final class CompassMotion {
    static final int HOLD_MS = 200;
    private final long opened;
    private long last, closed = -1;
    private float from, to, turnAge, hover;
    private int target = -1;
    private int sourceColor, targetColor;
    private float portrait, expansion, labels;

    CompassMotion(long now) {
        opened = last = now;
    }

    void close(long now) {
        if (closed < 0) closed = now;
    }

    boolean finished(long now) {
        return closed >= 0 && now - closed >= 140;
    }

    static float ease(float value) {
        float t = Math.clamp(value, 0F, 1F);
        return t * t * (3 - 2 * t);
    }

    void update(long now, int selected, int color) {
        long dt = Math.max(0, now - last);
        last = now;
        long age = (closed < 0 ? now : closed) - opened;
        float exit = closed < 0 ? 0 : now - closed;
        portrait = ease(age / 85F) * (1 - ease((exit - 45) / 95F));
        float t = Math.clamp((age - 18) / 155F, 0F, 1F);
        expansion = (1 - (1 - t) * (1 - t) * (1 - t)) * (1 - ease(exit / 120F));
        labels = ease((age - 60) / 95F) * (1 - ease(exit / 75F));
        if (closed >= 0) return;

        turnAge += dt;
        if (selected >= 0 && (target != selected || hover == 0)) {
            float current = turns();
            float delta = selected - current;
            delta -= 4 * Math.round(delta / 4);
            from = hover == 0 ? selected : current;
            to = hover == 0 ? selected : current + delta;
            sourceColor = hover == 0 ? color : tint();
            targetColor = color;
            turnAge = 0;
            target = selected;
        }
        hover = Math.clamp(hover + (selected >= 0 ? dt / 80F : -dt / 75F), 0F, 1F);
    }

    float turns() { return from + (to - from) * ease(turnAge / 145F); }
    int tint() {
        float t = ease(turnAge / 145F);
        int result = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = sourceColor >> shift & 255, b = targetColor >> shift & 255;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }
    float hover() { return ease(hover); }
    float emphasis(int sector) {
        float d = turns() - sector;
        return hover() * ease(1 - Math.abs(d - 4 * Math.round(d / 4)));
    }
    float portrait() { return portrait; }
    float expansion() { return expansion; }
    float labels() { return labels; }
}
