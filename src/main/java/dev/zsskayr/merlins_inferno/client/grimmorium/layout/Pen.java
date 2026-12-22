package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** The guide's own marks on the paper, drawn with fills in the sheet's measure: slots, links, the capital, rules. */
public final class Pen {
    /** Faded rules and the pencil of what is not yet known. */
    public static final int RULE = 0xff8f7a64, PENCIL = 0xff9a9187;
    /** Prose is written at this size, a line this tall. */
    public static final int PROSE = 11, LEADING = 14;

    private Pen() {}

    /** Lines of text at a size, each as wide as {@code widthOf} its index allows. */
    public static List<String> wrap(PaperArt a, String text, float size, boolean italic, java.util.function.IntUnaryOperator widthOf) {
        return TextWrap.wrap(text, widthOf, s -> a.width(s, size, italic));
    }

    /** A slot drawn by hand: a thin frame whose corners run a hair past each other. */
    public static void slot(PaperArt a, int x, int y, int size, int color) {
        int ink = a.tint(color), faint = a.tint((color & 0xffffff) | 0x60000000);
        a.g.fill(x + 1, y, x + size, y + 1, ink);
        a.g.fill(x, y + size - 1, x + size - 1, y + size, ink);
        a.g.fill(x, y, x + 1, y + size - 1, ink);
        a.g.fill(x + size - 1, y + 1, x + size, y + size, ink);
        a.g.fill(x - 1, y, x, y + 1, faint);
        a.g.fill(x + size, y + size - 1, x + size + 1, y + size, faint);
        a.g.fill(x + 1, y + 1, x + size - 1, y + size - 1, a.tint(0x18000000));
    }

    /** An item in a slot; under the pointer, its tooltip is asked for. */
    public static void item(PaperArt a, ItemStack stack, int x, int y, Hover hover) {
        slot(a, x, y, 18, MUTED);
        a.g.renderItem(stack, x + 1, y + 1);
        if (a.over(x, y, 18, 18)) hover.stack = stack;
    }

    /** A red, underlined word that opens another page; returns its width. */
    public static int link(PaperArt a, String s, int x, int y, float size, boolean over) {
        int w = a.width(s, size, true);
        a.text(s, x, y, size, over ? 0xff6e1512 : RED, true, 400);
        a.g.fill(x, y + Math.round(size), x + w, y + Math.round(size) + 1, a.tint(over ? 0xff6e1512 : 0x99a32a25));
        return w;
    }

    /** A rule fading out to the right, as the headings and the heading of the sheet have it. */
    public static void rule(PaperArt a, int x, int y, int w) {
        for (int i = 0; i < 8; i++) {
            int alpha = 0x90 - i * 0x10;
            a.g.fill(x + w * i / 8, y, x + w * (i + 1) / 8, y + 1, a.tint(alpha << 24 | RULE & 0xffffff));
        }
    }
}
