package dev.zsskayr.merlins_inferno.client;

/** Window pixels, so both texture edges and font glyphs stay on the physical pixel grid. */
record MountHudLayout(int left, int top, int pixels) {
    static final int WIDTH = 242, HEIGHT = 142;

    /** Clockwise from the top. The portrait at the center cancels selection. */
    static int orderSector(double dx, double dy, float scale) {
        if (Math.hypot(dx, dy) < 30 * scale) return -1;
        return Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 1 : 3) : (dy > 0 ? 2 : 0);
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
