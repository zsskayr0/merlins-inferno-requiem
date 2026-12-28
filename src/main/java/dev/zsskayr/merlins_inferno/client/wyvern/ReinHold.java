package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.client.HydeControls;

/**
 * A key only takes a mount out of a cruise when it is held, for as long as getting off it takes: a brush of one is nothing,
 * and neither is one after another.
 */
public final class ReinHold {
    static final int TICKS = HydeControls.HOLD_TICKS;
    private int key, ticks;

    /** Once a tick, with those such keys that are down, a bit each; true once the same one has been for long enough. */
    public boolean held(int keys) {
        if ((keys & key) == 0) {
            key = Integer.lowestOneBit(keys);
            ticks = 0;
        }
        if (key == 0) return false;
        return ++ticks >= TICKS;
    }
    public void end() { key = ticks = 0; }
    /** How far along it is, or -1 with nothing held. */
    public float progress() { return key == 0 ? -1 : Math.min(1, ticks / (float) TICKS); }
}
