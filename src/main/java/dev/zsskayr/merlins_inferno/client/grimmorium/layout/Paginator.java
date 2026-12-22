package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays pieces down the page in order and starts a new page when the next one will not fit. A piece marked to keep with
 * the next (a heading) goes over with it rather than ending a page alone. A piece taller than a page gets a page to itself.
 */
public final class Paginator {
    private Paginator() {}

    /** A piece's height and whether it must stay on the page of the piece after it. */
    public record Size(int height, boolean keepWithNext, boolean breakBefore) {
        public Size(int height, boolean keepWithNext) { this(height, keepWithNext, false); }
    }

    /** The pieces of each page, as {@code [first, end)} index ranges. Never empty: no pieces still make one bare page. */
    public static List<int[]> paginate(List<Size> pieces, int pageHeight) {
        List<int[]> pages = new ArrayList<>();
        int start = 0, used = 0;
        for (int i = 0; i < pieces.size(); i++) {
            int h = pieces.get(i).height();
            // What must come along: this piece and, through a run of keep-with-next pieces, the one they lead to.
            int need = h, last = i;
            while (pieces.get(last).keepWithNext() && last + 1 < pieces.size()) need += pieces.get(++last).height();
            if (used > 0 && (pieces.get(i).breakBefore() || used + Math.min(need, pageHeight) > pageHeight)) {
                pages.add(new int[] {start, i});
                start = i;
                used = 0;
            }
            used += h;
        }
        pages.add(new int[] {start, pieces.size()});
        return pages;
    }
}
