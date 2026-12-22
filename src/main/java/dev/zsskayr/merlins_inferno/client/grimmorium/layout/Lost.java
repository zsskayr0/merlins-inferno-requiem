package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.grimmorium.LostScript;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import java.util.ArrayList;
import java.util.List;

/**
 * What a Torn Note lost, as the page shows it: words struck through, left in the route's hand, and whole blocks torn
 * out of the sheet, the darker sheet under it showing through the hole.
 */
final class Lost {
    /** The sheet under the page, seen through a tear; the shadow its torn lip throws; the pale fibres of the edge. */
    private static final int UNDER = 0xffc4b296, LIP = 0x4a38271f, FIBRE = 0xfff6ecd6;
    /** Struck words are fainter than written ones; the strokes through them are the darker ink. */
    private static final int FADED = 0xa838271f, STROKE = 0xe038271f;
    /** A tear is cut into pieces no taller than this, so the paginator can still turn the page in it. */
    private static final int CHUNK = 48, SMALLEST = 16;
    /** How far into a tear its jagged edge may bite. */
    private static final int EDGE = 7;

    private Lost() {}

    // ---- struck through

    /** A block of words struck through: its title (if any) in faded red, then its words, a margin thread for a rubric. */
    static void struck(PaperArt a, String title, String text, float size, int leading, LostScript hand, boolean thread,
                       List<Piece> pieces) {
        int indent = thread ? 7 : 0, width = Piece.WIDTH - indent - (thread ? 1 : 0);
        List<List<String>> lines = new ArrayList<>();
        if (!title.isBlank()) lines.addAll(lines(a, hand.write(title), size, width, hand));
        int titled = lines.size();
        lines.addAll(lines(a, hand.write(LinkedText.plainText(text)), size, width, hand));
        for (int k = 0; k < lines.size(); k++) {
            List<String> line = lines.get(k);
            boolean red = k < titled, last = k == lines.size() - 1;
            int seed = k * 31 + text.length();
            pieces.add(new Piece() {
                @Override public int height() { return leading + (thread && last ? 8 : 0); }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    if (thread) p.g.fill(x, y, x + 1, y + leading - (last ? 1 : 0), p.tint(RED));
                    line(p, line, x + indent, y, size, hand, red, seed);
                }
            });
        }
    }

    private static List<List<String>> lines(PaperArt a, String text, float size, int width, LostScript hand) {
        List<List<String>> out = new ArrayList<>();
        List<String> line = new ArrayList<>();
        int at = 0, space = a.width(" ", hand.font, size);
        for (String word : text.split("\\s+")) {
            if (word.isEmpty()) continue;
            int w = a.width(word, hand.font, size);
            if (!line.isEmpty() && at + space + w > width) {
                out.add(line);
                line = new ArrayList<>();
                at = 0;
            }
            at += (line.isEmpty() ? 0 : space) + w;
            line.add(word);
        }
        if (!line.isEmpty()) out.add(line);
        return out;
    }

    /** One line of lost words, each with a stroke through it that wanders a little from word to word. */
    private static void line(PaperArt a, List<String> words, int x, int y, float size, LostScript hand, boolean red, int seed) {
        int at = x, space = a.width(" ", hand.font, size), middle = y + Math.round(size * .55F);
        int ink = red ? (FADED & 0xff000000) | (RED & 0xffffff) : FADED;
        for (int k = 0; k < words.size(); k++) {
            String word = words.get(k);
            int w = a.width(word, hand.font, size);
            a.text(word, hand.font, at, y, size, ink);
            int wander = Math.floorMod(hash(seed, k), 3) - 1, end = at + w + (k < words.size() - 1 ? space : 0);
            a.g.fill(at - 1, middle + wander, end, middle + wander + 1, a.tint(STROKE));
            // Now and then the pen went over a word twice.
            if (Math.floorMod(hash(seed + 7, k), 5) == 0) a.g.fill(at, middle + wander + 2, at + w, middle + wander + 3, a.tint(STROKE));
            at = end;
        }
    }

    // ---- torn away

    /** The pieces gathered in {@code hole} become one tear of the same height in {@code pieces}; the hole is emptied. */
    static void tearAway(List<Piece> hole, List<Piece> pieces) {
        if (hole.isEmpty()) return;
        int total = Math.max(SMALLEST, hole.stream().mapToInt(Piece::height).sum());
        hole.clear();
        int seed = total * 131 + pieces.size(), parts = (total + CHUNK - 1) / CHUNK;
        // Even parts, so none is too short to hold an edge.
        for (int k = 0, from = 0; k < parts; k++) {
            int h = (total * (k + 1)) / parts - from, part = from;
            boolean top = k == 0, bottom = k == parts - 1;
            pieces.add(new Piece() {
                @Override public int height() { return h; }
                @Override public void draw(PaperArt a, int x, int y, Hover hover) { tear(a, x, y, h, top, bottom, seed, part); }
            });
            from += h;
        }
    }

    /**
     * Part of a tear: the sheet under it with ragged sides, and, where the tear begins or ends, a jagged edge of the
     * page with its pale fibres and the shadow it throws on the sheet below.
     */
    private static void tear(PaperArt a, int x, int y, int h, boolean top, boolean bottom, int seed, int part) {
        int left = x - 3, right = x + Piece.WIDTH + 3, under = a.tint(UNDER), lip = a.tint(LIP), fibre = a.tint(FIBRE);
        int from = top ? EDGE : 0, to = h - (bottom ? EDGE : 0);
        for (int row = from; row < to; row += 4) {
            int band = (part + row) / 4;
            int l = left + Math.floorMod(hash(seed, band), 4), r = right - Math.floorMod(hash(seed + 3, band), 4);
            a.g.fill(l, y + row, r, y + Math.min(to, row + 4), under);
        }
        for (int cx = left + 3; cx < right - 3; cx += 3) {
            int col = (cx - left) / 3, w = Math.min(3, right - 3 - cx);
            if (top) {
                int e = jag(seed, col);
                a.g.fill(cx, y + e, cx + w, y + EDGE, under);
                a.g.fill(cx, y + e - 1, cx + w, y + e, fibre);
                a.g.fill(cx, y + e, cx + w, y + e + 2, lip);
            }
            if (bottom) {
                int e = jag(seed + 11, col);
                a.g.fill(cx, y + h - EDGE, cx + w, y + h - e, under);
                a.g.fill(cx, y + h - e, cx + w, y + h - e + 1, fibre);
            }
        }
    }

    /** How deep the edge bites at a column: a walk that never strays far, so the edge looks torn and not sawn. */
    private static int jag(int seed, int col) {
        return 2 + Math.floorMod(hash(seed, col / 2), 3) + (Math.floorMod(hash(seed + 5, col), 4) == 0 ? 2 : 0);
    }

    private static int hash(int seed, int k) {
        int h = seed * 0x9E3779B1 + k * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        return h ^ h >>> 12;
    }
}
