package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.client.paper.PaperArt;

/** The Circle's seal as the Grimmorium prints it: a red double ring round the Circle's numeral. */
public final class CircleSeal {
    private static final String[] NUMERALS = {"I", "II", "III"};

    private CircleSeal() {}

    /** The seal centred on a point, in one ink, faded by the art's own opacity. */
    public static void draw(PaperArt a, int cx, int cy, int circle, int ink) {
        ring(a, cx, cy, 21, 2, ink);
        ring(a, cx, cy, 16, 1, ink);
        a.centered(NUMERALS[Math.clamp(circle, 1, 3) - 1], cx, cy - 4, 17, ink, false, 30);
    }

    /** The seal at a small size, for an index row or an entry's corner. */
    public static void small(PaperArt a, int cx, int cy, int circle, int ink) {
        ring(a, cx, cy, 9, 1, ink);
        ring(a, cx, cy, 7, 1, ink);
        a.centered(NUMERALS[Math.clamp(circle, 1, 3) - 1], cx, cy - 2, 8, ink, false, 12);
    }

    static void ring(PaperArt a, int cx, int cy, int r, int thick, int color) {
        int ink = a.tint(color);
        for (int dy = -r; dy <= r; dy++) {
            int outer = (int) Math.round(Math.sqrt(r * r - dy * dy));
            int inner = Math.abs(dy) > r - thick ? -1 : (int) Math.round(Math.sqrt(Math.pow(r - thick, 2) - dy * dy));
            if (inner < 0) a.g.fill(cx - outer, cy + dy, cx + outer + 1, cy + dy + 1, ink);
            else {
                a.g.fill(cx - outer, cy + dy, cx - inner, cy + dy + 1, ink);
                a.g.fill(cx + inner + 1, cy + dy, cx + outer + 1, cy + dy + 1, ink);
            }
        }
    }
}
