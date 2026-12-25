package dev.zsskayr.merlins_inferno.client;

/** Window pixels, so both texture edges and font glyphs stay on the physical pixel grid. */
record MountHudLayout(int left, int top, int pixels) {
    /** The page, its banner's point and a ribbon all the way out. */
    static final int WIDTH = 324, HEIGHT = 97;

    /** The order whose banner lies there from the middle of the board, or -1; the room it rises into is its own too. */
    static int order(double dx, double dy) {
        if (dy < HydeOrderWheel.TOP - 14 || dy >= HydeOrderWheel.TOP + HydeOrderWheel.BANNER_H + 4) return -1;
        for (int i = 0; i < 4; i++) if (dx >= HydeOrderWheel.X[i] - 2 && dx < HydeOrderWheel.X[i] + HydeOrderWheel.BANNER_W + 2) return i;
        return -1;
    }
    /** The creature's own page, between them. */
    static boolean page(double dx, double dy) { return Math.abs(dx) <= 40 && dy >= -60 && dy < 62; }

    /** The same banners to the sides of the wyverns' sheet, clear of it: their left edges from its middle, and their top from its own. */
    static final int[] ASIDE = {92, 152, -147, -207};
    static final int ASIDE_TOP = 98, ASIDE_WIDE = 2 * 207 + 14;
    /** The one of those under the mouse, or -1; the room it rises into is its own too. */
    static int aside(double dx, double y) {
        if (y < ASIDE_TOP - 14 || y >= ASIDE_TOP + HydeOrderWheel.BANNER_H + 4) return -1;
        for (int i = 0; i < 4; i++) if (dx >= ASIDE[i] - 2 && dx < ASIDE[i] + HydeOrderWheel.BANNER_W + 2) return i;
        return -1;
    }

    static MountHudLayout place(int width, int height, double gui, double scale, int dx, int dy, int hotbarInset) {
        int clearance = (int) Math.ceil(58 * gui);
        int limit = Math.min(width / WIDTH, (height - clearance) / HEIGHT);
        double nativeScale = gui == 2 && width >= 1600 ? 2 : gui * .6;
        int pixels = Math.clamp(Math.round(nativeScale * scale), 1, Math.max(1, limit));
        int w = WIDTH * pixels, h = HEIGHT * pixels;
        int x = Math.clamp(Math.round((6 + dx) * gui), 0, Math.max(0, width - w));
        int y = Math.clamp(Math.round((4 + dy) * gui), 0, Math.max(0, height - h));
        if (x + w > width / 2 - hotbarInset * gui && x < width / 2 + 122 * gui) {
            y = Math.max(0, Math.min(y, height - clearance - h));
        }
        return new MountHudLayout(x, y, pixels);
    }
}
