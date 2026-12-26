package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.menu.ForgePlaces.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Rect2i;

/**
 * The Hell Forge's canvas in a window: at the player's own size, smaller only where that does not fit, and what is left of
 * the window for a recipe viewer's list. A window with no room beside it, as any of 16:9, gives the forge's own place away.
 */
record ForgeRoom(int width, int height, float fit, int left, int top) {
    /** How far the ribbons hang out, how much of the canvas is really drawn on, and where the list ends over the inventory. */
    private static final int RIBBON = 86, USED = SIDE_X + SIDE_W - X + RIBBON + 3, LIST_FOOT = 170;
    /** Five items side by side: with less than that beside it a list is of no use. */
    private static final int LEAST = 96;

    static ForgeRoom of(int width, int height) {
        float fit = Math.min(1, Math.min(width / (float) USED, height / (float) HEIGHT));
        return new ForgeRoom(width, height, fit, Math.round((width - WIDTH * fit) / 2), Math.round((height - HEIGHT * fit) / 2));
    }

    int x(float canvas) { return Math.round(left + canvas * fit); }
    int y(float canvas) { return Math.round(top + canvas * fit); }

    boolean narrow() { return width - x(SIDE_X + SIDE_W) < LEAST; }

    /** What a list has to keep beside of; when it {@code shares}, only the sheet. */
    Rect2i taken(boolean shares) {
        int from = Math.max(0, x(X - RIBBON)), to = Math.min(width, x(shares ? X + W + 4 : SIDE_X + SIDE_W)), head = Math.max(0, y(Y));
        return new Rect2i(from, head, to - from, y(Y + H) - head);
    }
    /** Where a list that shares ends, above the catalysts and the inventory. */
    int listFoot() { return y(LIST_FOOT); }

    /**
     * What lies under such a list, from the bottom up in pieces that each are in the lower half of what is still free:
     * EMI keeps the larger side of every piece, whichever way its list is aligned.
     */
    List<Rect2i> under() {
        List<Rect2i> pieces = new ArrayList<>();
        Rect2i taken = taken(true);
        int from = taken.getX() + taken.getWidth();
        for (int foot = height; foot > listFoot(); ) {
            int head = Math.max(listFoot(), foot * 11 / 20);
            pieces.add(new Rect2i(from, head, width - from, foot - head));
            foot = head;
        }
        return pieces;
    }
}
