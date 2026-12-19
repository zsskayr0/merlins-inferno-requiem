package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The Grimmorium's cuttings of Humble Pixel's Paper UI pack, one texel to a GUI pixel. Animated pieces are a vertical
 * strip of frames. Like {@link Paper}, they are made locally by scripts/import_paper_ui.py and kept out of the
 * repository; without them each piece falls back to plain shapes in the paper's own colours, or to nothing where an
 * ornament is all it was.
 *
 * <p>None of the pack's green is cut: the mod's accent is the rubricator's red.
 */
public enum PaperPiece {
    /** The Grimmorium's one wide sheet, and the darker one under it, turned a little. */
    SHEET(296, 320, 1), SHEET_BACK(310, 332, 1),
    /** The stamp at rest, then coming down, striking (frames 7-9) and lifting away. */
    STAMP(96, 96, 21),
    /** The highlighter's four red corners: top left, top right, bottom right, bottom left. */
    HIGHLIGHT(16, 16, 4),
    /** A paper cover that burns away from its middle outwards, uncovering what is written under it. */
    APPEAR(352, 80, 28);

    /** The frame of the stamp that meets the paper: its mark appears from here. */
    public static final int STAMP_STRIKE = 7;

    public final int width, height, frames;
    public final ResourceLocation texture;

    PaperPiece(int width, int height, int frames) {
        this.width = width;
        this.height = height;
        this.frames = frames;
        texture = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
                "textures/gui/grimmorium/paper/" + name().toLowerCase(Locale.ROOT) + ".png");
    }

    public boolean present() { return PaperTextures.present(texture); }

    /** One frame at its own size, its corner at x, y. */
    public void draw(GuiGraphics g, int x, int y, int frame, float opacity) {
        draw(g, x, y, width, height, frame, opacity);
    }

    /** One frame stretched over a box. */
    public void draw(GuiGraphics g, int x, int y, int w, int h, int frame, float opacity) {
        if (opacity <= .01F || w <= 0 || h <= 0) return;
        frame = Math.clamp(frame, 0, frames - 1);
        if (!present()) {
            fallback(g, x, y, w, h, frame, opacity);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        g.blit(texture, x, y, w, h, 0, frame * height, width, height, width, height * frames);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private void fallback(GuiGraphics g, int x, int y, int w, int h, int frame, float opacity) {
        int alpha = Math.round(255 * opacity) << 24;
        switch (this) {
            case SHEET, SHEET_BACK -> {
                g.fill(x, y, x + w, y + h, alpha | Paper.LINE & 0xffffff);
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, alpha | (this == SHEET ? Paper.SHEET : Paper.UNDER) & 0xffffff);
            }
            case HIGHLIGHT -> {
                int red = alpha | PaperArt.RED & 0xffffff, l = Math.min(w, h) * 7 / 16;
                boolean right = frame == 1 || frame == 2, bottom = frame >= 2;
                int cx = right ? x + w - 3 : x + 1, cy = bottom ? y + h - 3 : y + 1;
                g.fill(right ? cx + 2 - l : cx, cy, right ? cx + 2 : cx + l, cy + 2, red);
                g.fill(cx, bottom ? cy + 2 - l : cy, cx + 2, bottom ? cy + 2 : cy + l, red);
            }
            // The cover simply thins out as the frames go by.
            case APPEAR -> g.fill(x, y, x + w, y + h, Math.round(255 * opacity * (1 - frame / (float) (frames - 1))) << 24
                    | Paper.SHEET & 0xffffff);
            // The stamp itself is an ornament: without it, only its mark is set down.
            case STAMP -> {}
        }
    }

    /** The four highlighter corners around a box, sized to it, as the pack draws a choice. */
    public static void highlight(GuiGraphics g, int x, int y, int w, int h, float opacity) {
        int s = Math.min(16, Math.min(w, h) / 2);
        HIGHLIGHT.draw(g, x, y, s, s, 0, opacity);
        HIGHLIGHT.draw(g, x + w - s, y, s, s, 1, opacity);
        HIGHLIGHT.draw(g, x + w - s, y + h - s, s, s, 2, opacity);
        HIGHLIGHT.draw(g, x, y + h - s, s, s, 3, opacity);
    }
}
