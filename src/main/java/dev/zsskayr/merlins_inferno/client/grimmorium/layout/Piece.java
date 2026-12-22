package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import dev.zsskayr.merlins_inferno.client.paper.PaperArt;

/**
 * The smallest run of a page the paginator moves as one: a line of prose, a rubric, a row of items. Drawn at its top
 * left corner, {@link #WIDTH} wide; what the pointer is over is left in the {@link Hover}.
 */
public interface Piece {
    /** The written width of a page: the sheet's, less its margins. */
    int WIDTH = 270;

    int height();

    default boolean keepWithNext() { return false; }

    /** Whether it must start a page of its own: a lesson's step. */
    default boolean breakBefore() { return false; }

    void draw(PaperArt a, int x, int y, Hover hover);

    static Piece gap(int height) {
        return new Piece() {
            @Override public int height() { return height; }
            @Override public void draw(PaperArt a, int x, int y, Hover hover) {}
        };
    }
}
