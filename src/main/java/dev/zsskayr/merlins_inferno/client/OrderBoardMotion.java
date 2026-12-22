package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;

/** The order banners' timeline: how far the board is open, and how raised, coloured and named each one is. Milliseconds. */
final class OrderBoardMotion {
    /** How long use is held before the board opens. */
    static final int HOLD_MS = 200;
    /** The page comes first, the beast's banner drops on it, then the orders' beside it, the inner two leading. */
    private static final float PAGE_MS = 220, BEAST_AT = 110, BEAST_MS = 260, INNER_AT = 170, OUTER_AT = 230, DROP_MS = 240;
    static final float OPEN_MS = OUTER_AT + DROP_MS;
    /** Closing is the same backwards, faster. */
    private static final float LEAVE = 1.8F;
    /** The spring that raises a banner: quick, a hair past its place, then still. */
    private static final float STIFFNESS = 686, DAMPING = 32, STEP = .005F;
    /** A locked order only stirs. */
    private static final float STIR = .35F;

    private final float[] lift = new float[4], speed = new float[4], heat = new float[4], name = new float[4];
    private float time;
    private long last = -1;
    private boolean closing;

    void close() { closing = true; }
    boolean closing() { return closing; }
    boolean finished() { return closing && time <= 0; }

    /** @param hovered the banner under the mouse or -1, {@code locked} whether it can't be given, {@code current} the order in force or -1 */
    void update(long now, float strength, int hovered, boolean locked, int current) {
        // A stutter must not swallow the opening.
        float dt = last < 0 ? 0 : Math.clamp(now - last, 0, 100);
        last = now;
        boolean still = strength == 0;
        if (still) time = closing ? 0 : OPEN_MS;
        else time = Math.clamp(time + dt / strength * (closing ? -LEAVE : 1), 0, OPEN_MS);
        for (int i = 0; i < 4; i++) {
            boolean over = i == hovered && !closing;
            float raised = over ? locked ? STIR : 1 : 0, coloured = i == current || over && !locked ? 1 : 0;
            if (still) {
                lift[i] = raised;
                heat[i] = coloured;
                name[i] = over ? 1 : 0;
                speed[i] = 0;
                continue;
            }
            for (float left = dt / 1000 / strength; left > 0; left -= STEP) {
                float step = Math.min(left, STEP);
                speed[i] += ((raised - lift[i]) * STIFFNESS - speed[i] * DAMPING) * step;
                lift[i] += speed[i] * step;
            }
            heat[i] = approach(heat[i], coloured, dt, 70 * strength);
            name[i] = approach(name[i], over ? 1 : 0, dt, 55 * strength);
        }
    }

    private static float approach(float from, float to, float dt, float duration) {
        float at = to + (from - to) * (float) Math.exp(-dt / duration);
        return Math.abs(at - to) < .002F ? to : at;
    }

    private float span(float at, float length) { return PaperMotion.unit((time - at) / length); }

    float page() { return span(0, PAGE_MS); }
    float beast() { return span(BEAST_AT, BEAST_MS); }
    float dropped(boolean inner) { return span(inner ? INNER_AT : OUTER_AT, DROP_MS); }
    /** 0 at rest, 1 raised; a hair past 1 on the way. */
    float lift(int i) { return lift[i]; }
    float heat(int i) { return heat[i]; }
    /** The names never cross: one is gone before the next is read. */
    float name(int i) {
        float t = PaperMotion.unit(name[i] * 1.4F - .4F);
        return t * t * (3 - 2 * t) * page();
    }
}
