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
    /** A low banner of the same paper, for titles over the game, and the darker one under it. */
    BANNER(300, 78, 1), BANNER_BACK(302, 86, 1),
    /** A taller plate of it, for a title with a seal above, and the one under it. */
    PLATE(300, 118, 1), PLATE_BACK(304, 126, 1),
    /** The page over the world while riding, bare where the banner and the numbers lie, and the one under it. */
    MOUNT(226, 70, 1), MOUNT_BACK(228, 72, 1),
    /** A bare slip of the same, hanging from under that page. */
    MOUNT_SLIP(166, 32, 1),
    /** The same with all its edges torn, on its own, for the wings worn. */
    WINGS_SLIP(166, 28, 1),
    /** The small page in the middle of the orders, and the one under it. */
    ORDERS(78, 112, 1), ORDERS_BACK(80, 114, 1),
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

    /** A single-frame piece made smaller by taking its middle out: the four corners, moved together. Colours times {@code r, g, b}. */
    public void drawCut(GuiGraphics g, int x, int y, int w, int h, float red, float green, float blue) {
        int left = w / 2, top = h / 2;
        if (!present()) {
            fallback(g, x, y, w, h, 0, 1);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, 1);
        g.blit(texture, x, y, 0, 0, left, top, width, height);
        g.blit(texture, x + left, y, width - w + left, 0, w - left, top, width, height);
        g.blit(texture, x, y + top, 0, height - h + top, left, h - top, width, height);
        g.blit(texture, x + left, y + top, width - w + left, height - h + top, w - left, h - top, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** How much of a sheet's top and bottom stay whole when it is made shorter or taller: the corner flourishes. */
    private static final int CAP = 72;

    /**
     * A single-frame piece at its own width but any height: its top and bottom whole, and as much of its plain middle as
     * the height leaves room for, repeated when it runs taller than the piece.
     */
    public void drawTall(GuiGraphics g, int x, int y, int h, float opacity) { drawTall(g, x, y, h, 1, opacity); }

    /** The same, its colours darkened by a share (1 leaves them), as the sheet lying under another. */
    public void drawTall(GuiGraphics g, int x, int y, int h, float light, float opacity) {
        if (opacity <= .01F || h <= 0) return;
        if (!present()) {
            fallback(g, x, y, width, h, 0, opacity);
            if (light < 1) g.fill(x, y, x + width, y + h, Math.round(255 * opacity * (1 - light)) << 24);
            return;
        }
        int cap = Math.min(CAP, h / 2), middle = height - 2 * CAP;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(light, light * .97F, light * .93F, opacity);
        g.blit(texture, x, y, 0, 0, width, cap, width, height);
        for (int at = cap; at < h - cap; at += middle) {
            int rows = Math.min(middle, h - cap - at);
            g.blit(texture, x, y + at, 0, CAP, width, rows, width, height);
        }
        g.blit(texture, x, y + h - cap, 0, height - cap, width, cap, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** A single-frame piece at its own height but wider: its two sides whole, and a plain stretch of its middle, clear of the tears in its edge, as often as it takes. */
    public void drawWide(GuiGraphics g, int x, int y, int w, float opacity) {
        int side = width / 2, plain = side - 48, step = 80;
        if (opacity <= .01F || w <= 0) return;
        if (w <= width || !present()) {
            draw(g, x, y, w, height, 0, opacity);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        g.blit(texture, x, y, 0, 0, side, height, width, height);
        for (int at = side; at < w - side; at += step) g.blit(texture, x + at, y, plain, 0, Math.min(step, w - side - at), height, width, height);
        g.blit(texture, x + w - side, y, width - side, 0, side, height, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /**
     * A single-frame piece at its own width, its top whole and its foot torn off: each two-texel column ends where
     * {@code bite} (given the column's x in the piece) says, that far above {@code h}. The torn edge gets a pale line of fibres.
     */
    public void drawTorn(GuiGraphics g, int x, int y, int h, java.util.function.IntUnaryOperator bite, float opacity) {
        if (opacity <= .01F || h <= 0) return;
        boolean art = present();
        int cap = Math.min(CAP, h / 2), middle = height - 2 * CAP, alpha = Math.round(255 * opacity) << 24;
        if (art) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, opacity);
        }
        for (int cx = 0; cx < width; cx += 2) {
            int w = Math.min(2, width - cx), foot = h - bite.applyAsInt(cx);
            if (!art) {
                g.fill(x + cx, y, x + cx + w, y + foot, alpha | (cx == 0 || cx + w >= width ? Paper.LINE : Paper.SHEET) & 0xffffff);
                g.fill(x + cx, y, x + cx + w, y + 1, alpha | Paper.LINE & 0xffffff);
                continue;
            }
            g.blit(texture, x + cx, y, cx, 0, w, Math.min(cap, foot), width, height);
            for (int at = cap; at < foot; at += middle) g.blit(texture, x + cx, y + at, cx, CAP, w, Math.min(middle, foot - at), width, height);
        }
        if (art) RenderSystem.setShaderColor(1, 1, 1, 1);
        // The torn edge, inside the sheet's own margins.
        for (int cx = 6; cx < width - 6; cx += 2)
            g.fill(x + cx, y + h - bite.applyAsInt(cx) - 1, x + cx + 2, y + h - bite.applyAsInt(cx), Math.round(200 * opacity) << 24 | 0xf6ecd6);
    }

    private void fallback(GuiGraphics g, int x, int y, int w, int h, int frame, float opacity) {
        int alpha = Math.round(255 * opacity) << 24;
        switch (this) {
            case SHEET, SHEET_BACK, BANNER, BANNER_BACK, PLATE, PLATE_BACK, MOUNT, MOUNT_BACK, MOUNT_SLIP, WINGS_SLIP, ORDERS, ORDERS_BACK -> {
                g.fill(x, y, x + w, y + h, alpha | Paper.LINE & 0xffffff);
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, alpha | (this == SHEET || this == BANNER || this == PLATE || this == MOUNT || this == MOUNT_SLIP || this == WINGS_SLIP || this == ORDERS ? Paper.SHEET : Paper.UNDER) & 0xffffff);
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
