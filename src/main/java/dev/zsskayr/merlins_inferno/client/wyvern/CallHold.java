package dev.zsskayr.merlins_inferno.client.wyvern;

/** One key, two uses: a tap, told as it is let go, and a hold, told as soon as it is long enough and then not again until the key has been up. */
final class CallHold {
    enum Told { NOTHING, TAP, HOLD }
    private final int enough;
    private int held;
    private boolean spent;
    CallHold(int ticks) { enough = ticks; }

    /** A tick with the key as it is. {@code clicked}: it went down since the last one. {@code free}: nothing else is on the screen. */
    Told tick(boolean clicked, boolean down, boolean free) {
        if (!free) {
            if (held > 0 || clicked) spent = true;
            held = 0;
            return Told.NOTHING;
        }
        if (down) {
            if (spent) return Told.NOTHING;
            if (++held < enough) return Told.NOTHING;
            held = 0;
            spent = true;
            return Told.HOLD;
        }
        boolean tap = !spent && (held > 0 || clicked);
        held = 0;
        spent = false;
        return tap ? Told.TAP : Told.NOTHING;
    }
}
