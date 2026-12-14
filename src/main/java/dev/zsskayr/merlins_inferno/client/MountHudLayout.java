package dev.zsskayr.merlins_inferno.client;

/** Window pixels, so both texture edges and font glyphs stay on the physical pixel grid. */
record MountHudLayout(int left, int top, int pixels) {
    static final int WIDTH = 260, HEIGHT = 88;

    static MountHudLayout place(int width, int height, double gui, double scale, int dx, int dy, int hotbarInset) {
        int clearance = (int) Math.ceil(58 * gui);
        int limit = Math.min(width / WIDTH, (height - clearance) / HEIGHT);
        int pixels = Math.clamp(Math.round(gui * scale * .6), 1, Math.max(1, limit));
        int w = WIDTH * pixels, h = HEIGHT * pixels;
        int x = Math.clamp(Math.round((6 + dx) * gui), 0, Math.max(0, width - w));
        int y = Math.clamp(Math.round(height - h + (dy - 4) * gui), 0, Math.max(0, height - h));
        if (x + w > width / 2 - hotbarInset * gui && x < width / 2 + 122 * gui) {
            y = Math.max(0, Math.min(y, height - clearance - h));
        }
        return new MountHudLayout(x, y, pixels);
    }
}
